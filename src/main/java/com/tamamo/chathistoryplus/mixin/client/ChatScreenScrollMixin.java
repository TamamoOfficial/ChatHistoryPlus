package com.tamamo.chathistoryplus.mixin.client;

import com.tamamo.chathistoryplus.ChatHistoryConfig;
import com.tamamo.chathistoryplus.client.ChatScrollAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Routes clicks on the scrollbar to the drag handler before vanilla interprets them as a message click
 * or as input-box focus.
 *
 * <p>Injected at {@code HEAD} of {@code mouseClicked}: if the press lands on the bar, remember the
 * drag and consume the event so nothing else reacts. The drag itself is polled in
 * {@code ChatComponent.render} (see {@code ChatComponentScrollMixin}), because {@code ChatScreen} does
 * not override {@code mouseReleased} and synthesising one through a mixin would be version fragile.</p>
 */
@Mixin(ChatScreen.class)
public abstract class ChatScreenScrollMixin
{
	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void chathistoryplus$onMouseClicked(double mouseX, double mouseY, int button,
			CallbackInfoReturnable<Boolean> cir)
	{
		if (button != 0)
		{
			return;
		}
		ChatScrollAccess access = (ChatScrollAccess) Minecraft.getInstance().gui.getChat();
		if (access.chathistoryplus$isOverScrollbar(mouseX, mouseY))
		{
			access.chathistoryplus$setDragging(true);
			access.chathistoryplus$dragTo(mouseY);
			cir.setReturnValue(true);
		}
	}

	/**
	 * Larger wheel steps. Vanilla hardcodes {@code delta * 7} in {@code ChatScreen.mouseScrolled},
	 * which is fine for a 100 line buffer and painful for a 4000 line one.
	 */
	@Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
	private void chathistoryplus$fastScroll(double mouseX, double mouseY, double deltaX, double deltaY,
			CallbackInfoReturnable<Boolean> cir)
	{
		int speed = ChatHistoryConfig.scrollSpeed();
		if (speed == 7)
		{
			return;
		}
		// Shift means "one line at a time" in vanilla; leave that path to the original method.
		if (net.minecraft.client.gui.screens.Screen.hasShiftDown())
		{
			return;
		}
		double delta = Mth.clamp(deltaY, -1.0, 1.0);
		if (delta == 0.0)
		{
			return;
		}
		ChatScrollAccess access = (ChatScrollAccess) Minecraft.getInstance().gui.getChat();
		access.chathistoryplus$scrollBy((int) (delta * speed));
		cir.setReturnValue(true);
	}
}
