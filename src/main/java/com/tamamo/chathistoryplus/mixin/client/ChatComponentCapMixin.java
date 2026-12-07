package com.tamamo.chathistoryplus.mixin.client;

import com.tamamo.chathistoryplus.ChatHistoryConfig;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Raises the three independent 100-sized chat buffers.
 *
 * <p>Every vanilla site has the same shape - insert, then {@code while (size > 100) remove(last)} -
 * with {@code 100} inlined as {@code bipush 100} (verified against the 1.21.1 NeoForge-patched
 * {@code minecraft-merged-mojang-patched.jar}). Each of the three methods contains exactly one such
 * constant, so the match is unambiguous and only the threshold moves; the trimming loop itself is
 * executed by vanilla code, unchanged.</p>
 *
 * <ul>
 *   <li>{@code addMessageToQueue} - {@code allMessages}, the raw message buffer (100 messages)</li>
 *   <li>{@code addMessageToDisplayQueue} - {@code trimmedMessages}, the wrapped lines (100 lines).
 *       This is the tighter limit: one long or multi-line message can occupy several slots.</li>
 *   <li>{@code addRecentChat} - {@code recentChat}, the up-arrow input history (100 entries)</li>
 * </ul>
 *
 * <p>The {@code new ArrayListDeque(100)} in the constructor is <em>not</em> patched on purpose:
 * {@code ArrayListDeque.grow()} doubles the backing array on demand, so it is an initial capacity,
 * not a cap.</p>
 *
 * <p>Deliberately uses core Mixin rather than MixinExtras so the mod has no extra compile-time
 * dependency beyond NeoForge itself.</p>
 */
@Mixin(ChatComponent.class)
public abstract class ChatComponentCapMixin
{
	/** addMessageToQueue: while (allMessages.size() > 100) remove(last) */
	@ModifyConstant(method = "addMessageToQueue", constant = @Constant(intValue = 100), require = 1)
	private int chathistoryplus$maxMessages(int original)
	{
		return ChatHistoryConfig.maxMessages();
	}

	/** addMessageToDisplayQueue: while (trimmedMessages.size() > 100) remove(last) */
	@ModifyConstant(method = "addMessageToDisplayQueue", constant = @Constant(intValue = 100), require = 1)
	private int chathistoryplus$maxLines(int original)
	{
		return ChatHistoryConfig.maxLines();
	}

	/** addRecentChat: if (recentChat.size() < 100) append, else drop first */
	@ModifyConstant(method = "addRecentChat", constant = @Constant(intValue = 100), require = 1)
	private int chathistoryplus$maxInputHistory(int original)
	{
		return ChatHistoryConfig.maxInputHistory();
	}
}
