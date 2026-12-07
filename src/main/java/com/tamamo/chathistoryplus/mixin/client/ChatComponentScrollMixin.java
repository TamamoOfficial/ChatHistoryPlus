package com.tamamo.chathistoryplus.mixin.client;

import com.tamamo.chathistoryplus.ChatHistoryConfig;
import com.tamamo.chathistoryplus.client.ChatScrollAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Turns the decorative vanilla chat scrollbar into a real, draggable one.
 *
 * <p>Vanilla already scrolls with the wheel and with PageUp/PageDown, and it already draws a two pixel
 * scrollbar at the end of {@code ChatComponent.render}. What it never does is map a click on that bar
 * back to a scroll position: {@code ChatScreen.mouseClicked} offers the click to
 * {@code handleChatQueueClicked} (the "release a delayed message" strip) and then to the input box.
 * With a 4000 line backlog the wheel is then the only way to move, which is unusable, so the bar gets
 * a drag handler of its own.</p>
 *
 * <p>Reimplementing {@code render} to replace the vanilla bar would mean copying ~900 bytes of drawing
 * code that changes between Minecraft versions. Instead this draws its own bar at {@code TAIL} of
 * {@code render}, on top of the vanilla one, and drives the position from a drag state. Drawing and
 * hit testing share {@link #chathistoryplus$geometry()} so they cannot drift apart.</p>
 *
 * <p><b>Coordinate space.</b> {@code render} pushes a pose, applies {@code scale(s, s, 1)} and then
 * {@code translate(4, 0, 0)}, draws, and pops the pose before returning - so at {@code TAIL} we are
 * back in GUI-scaled screen coordinates, the same space as the {@code mouseX}/{@code mouseY} arguments.
 * A local coordinate {@code L} reached the screen at {@code (L + 4) * s} on x and {@code L * s} on y.
 * The chat block is anchored at local {@code i11 = floor((guiHeight - 40) / s)} and grows upwards.</p>
 *
 * <p>The bar is only drawn while the chat screen is focused, which is also the only case where the
 * caller's pose is the identity ({@code ChatScreen.render} calls it with no translation, whereas
 * {@code Gui.renderChat} translates). That matches vanilla, which also only draws the bar when focused.</p>
 */
@Mixin(ChatComponent.class)
public abstract class ChatComponentScrollMixin implements ChatScrollAccess
{
	private static final int TRACK_ARGB = 0x30FFFFFF;
	private static final int THUMB_ARGB = 0x90FFFFFF;
	private static final int THUMB_ACTIVE_ARGB = 0xE0FFFFFF;
	private static final int BAR_WIDTH = 6;
	private static final int PICK_SLACK = 3;

	@Shadow
	@Final
	private List<GuiMessage.Line> trimmedMessages;

	@Shadow
	private int chatScrollbarPos;

	@Shadow
	public abstract int getWidth();

	@Shadow
	public abstract int getLinesPerPage();

	@Shadow
	public abstract double getScale();

	@Shadow
	public abstract void resetChatScroll();

	private boolean chathistoryplus$dragging;

	/**
	 * Bar geometry in GUI-scaled screen pixels, derived from the same numbers the vanilla drawing code
	 * uses so the replacement lands exactly where the original was.
	 *
	 * @param lines     total wrapped lines
	 * @param visibleY  height of the visible block, same units as {@code top}/{@code bottom}
	 */
	private record Geometry(int left, double top, double bottom, double visibleY, int thumb, int lines)
	{
		/** Vanilla: {@code thumbBottom = i11 - scrollbarPos * i26 / i25}, in screen pixels. */
		double thumbBottom(int pos)
		{
			return bottom - pos * visibleY / lines;
		}
	}

	/** Vanilla {@code getLineHeight()} is private; this is its exact formula. */
	private int chathistoryplus$lineHeight()
	{
		double spacing = Minecraft.getInstance().options.chatLineSpacing().get();
		return (int) (9.0 * (spacing + 1.0));
	}

	/** Raw mouse position to the GUI-scaled space that {@code render} uses. */
	private static double chathistoryplus$toGuiY(double rawY)
	{
		Minecraft mc = Minecraft.getInstance();
		return Mth.floor(rawY * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight());
	}

	private Geometry chathistoryplus$geometry()
	{
		Minecraft mc = Minecraft.getInstance();
		double s = getScale();
		int lines = trimmedMessages.size();
		int lineHeight = chathistoryplus$lineHeight();
		int chatWidthLocal = Mth.ceil(getWidth() / (float) s);
		int bottomLocal = Mth.floor((mc.getWindow().getGuiScaledHeight() - 40) / (float) s);
		int visibleLocal = Math.min(lines, getLinesPerPage()) * lineHeight;

		double bottomY = bottomLocal * s;
		double visibleY = visibleLocal * s;
		double totalY = (double) lines * lineHeight * s;
		int thumb = (int) Math.max(2, Math.round(visibleY * visibleY / totalY));
		// Local x of the vanilla fills is i9 + 4, and the pose adds another 4 before scaling.
		int left = (int) Math.round((chatWidthLocal + 8) * s);
		return new Geometry(left, bottomY - visibleY, bottomY, visibleY, thumb, lines);
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void chathistoryplus$drawScrollbar(GuiGraphics graphics, int tickCount, int mouseX, int mouseY,
			boolean focused, CallbackInfo ci)
	{
		if (!focused || !ChatHistoryConfig.draggableScrollbar() || trimmedMessages.isEmpty())
		{
			chathistoryplus$dragging = false;
			return;
		}

		Geometry g = chathistoryplus$geometry();
		// Everything fits: nothing to scroll, and vanilla's own bar is skipped too.
		if (g.lines() <= getLinesPerPage())
		{
			chathistoryplus$dragging = false;
			return;
		}

		// Polled drag. ChatScreen does not override mouseReleased, so rather than injecting a
		// synthetic override this simply follows the live button state each frame.
		if (chathistoryplus$dragging)
		{
			Minecraft mc = Minecraft.getInstance();
			if (mc.mouseHandler.isLeftPressed())
			{
				chathistoryplus$dragToGuiY(chathistoryplus$toGuiY(mc.mouseHandler.ypos()));
			}
			else
			{
				chathistoryplus$dragging = false;
			}
		}

		int thumbBottom = (int) Math.round(g.thumbBottom(chatScrollbarPos));
		int thumbTop = thumbBottom - g.thumb();
		int x0 = g.left();
		int x1 = x0 + BAR_WIDTH;

		graphics.fill(x0, (int) Math.round(g.top()), x1, (int) Math.round(g.bottom()), TRACK_ARGB);
		graphics.fill(x0, thumbTop, x1, thumbBottom, chathistoryplus$dragging ? THUMB_ACTIVE_ARGB : THUMB_ARGB);
	}

	@Override
	public boolean chathistoryplus$isOverScrollbar(double rawX, double rawY)
	{
		if (!ChatHistoryConfig.draggableScrollbar() || trimmedMessages.isEmpty())
		{
			return false;
		}
		Geometry g = chathistoryplus$geometry();
		if (g.lines() <= getLinesPerPage())
		{
			return false;
		}
		Minecraft mc = Minecraft.getInstance();
		double x = Mth.floor(rawX * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth());
		double y = chathistoryplus$toGuiY(rawY);
		return x >= g.left() - PICK_SLACK && x <= g.left() + BAR_WIDTH + PICK_SLACK
				&& y >= g.top() && y <= g.bottom();
	}

	@Override
	public boolean chathistoryplus$isDragging()
	{
		return chathistoryplus$dragging;
	}

	@Override
	public void chathistoryplus$setDragging(boolean dragging)
	{
		chathistoryplus$dragging = dragging;
	}

	@Override
	public void chathistoryplus$dragTo(double rawY)
	{
		chathistoryplus$dragToGuiY(chathistoryplus$toGuiY(rawY));
	}

	private void chathistoryplus$dragToGuiY(double guiY)
	{
		Geometry g = chathistoryplus$geometry();
		int linesPerPage = getLinesPerPage();
		int range = g.lines() - linesPerPage;
		double travel = g.visibleY() - g.thumb();
		if (range <= 0 || travel <= 0)
		{
			return;
		}
		// Grab the thumb by its middle: the cursor tracks the thumb centre, so the top of the
		// track maps to the oldest line instead of overshooting by half a thumb.
		double pos = range - (guiY - g.top() - g.thumb() / 2.0) * range / travel;
		chathistoryplus$scrollTo((int) Math.round(pos));
	}

	@Override
	public void chathistoryplus$scrollTo(int pos)
	{
		int range = Math.max(0, trimmedMessages.size() - getLinesPerPage());
		chatScrollbarPos = Mth.clamp(pos, 0, range);
		if (chatScrollbarPos == 0)
		{
			// Reaching the bottom is vanilla's definition of "caught up"; it also clears the
			// new-message marker so incoming chat stops trying to yank the view back.
			resetChatScroll();
		}
	}

	@Override
	public void chathistoryplus$scrollBy(int amount)
	{
		chathistoryplus$scrollTo(chatScrollbarPos + amount);
	}
}
