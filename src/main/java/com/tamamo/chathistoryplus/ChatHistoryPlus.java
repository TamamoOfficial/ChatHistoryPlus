package com.tamamo.chathistoryplus;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Chat History Plus: raises the vanilla chat history caps.
 *
 * <p>Vanilla {@code ChatComponent} keeps three independent 100-sized buffers:</p>
 * <ul>
 *   <li>{@code allMessages} - raw {@code GuiMessage} list, capped in {@code addMessageToQueue}</li>
 *   <li>{@code trimmedMessages} - wrapped display lines, capped in {@code addMessageToDisplayQueue}</li>
 *   <li>{@code recentChat} - the input history behind the up arrow, capped in {@code addRecentChat}</li>
 * </ul>
 *
 * <p>The third one is usually what "chat history" means to a player, but the second one is the
 * tighter limit: it counts wrapped lines, not messages, so a single multi-line system message can
 * eat three or four slots. Both are raised here.</p>
 */
@Mod(value = ChatHistoryPlus.MOD_ID, dist = Dist.CLIENT)
public class ChatHistoryPlus
{
	public static final String MOD_ID = "chathistoryplus";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public ChatHistoryPlus(IEventBus modBus, ModContainer container)
	{
		ChatHistoryConfig.load();
		LOGGER.info("Chat history caps: messages={} lines={} inputHistory={}",
				ChatHistoryConfig.maxMessages(), ChatHistoryConfig.maxLines(), ChatHistoryConfig.maxInputHistory());
	}
}
