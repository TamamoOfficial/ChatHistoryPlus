package com.tamamo.chathistoryplus;

import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Chat capacity and scrolling settings.
 *
 * <p>Deliberately a plain properties file rather than a {@code ModConfigSpec}: the mixin that rewrites
 * the caps runs while {@code ChatComponent} is being constructed, which is earlier than a NeoForge
 * config file is guaranteed to be applied. Reading the file here keeps the value available at that
 * point and cannot leave the mixin with a half-initialised spec.</p>
 *
 * <p>Values are read once per game launch. Editing the file takes effect after a restart.</p>
 */
public final class ChatHistoryConfig
{
	private static final String FILE_NAME = "chathistoryplus-client.properties";

	private static final int DEFAULT_MESSAGES = 2000;
	private static final int DEFAULT_LINES = 4000;
	private static final int DEFAULT_INPUT_HISTORY = 500;

	/** Kept low enough that a typo cannot turn the chat buffer into an out-of-memory machine. */
	private static final int MIN = 100;
	private static final int MAX_MESSAGES = 20000;
	private static final int MAX_LINES = 40000;
	private static final int MAX_INPUT_HISTORY = 2000;

	private static int maxMessages = DEFAULT_MESSAGES;
	private static int maxLines = DEFAULT_LINES;
	private static int maxInputHistory = DEFAULT_INPUT_HISTORY;
	private static boolean draggableScrollbar = true;
	private static int scrollSpeed = 7;
	private static boolean keepHistoryOnDisconnect = false;
	private static boolean loaded;

	private ChatHistoryConfig()
	{
	}

	public static int maxMessages()
	{
		ensureLoaded();
		return maxMessages;
	}

	public static int maxLines()
	{
		ensureLoaded();
		return maxLines;
	}

	public static int maxInputHistory()
	{
		ensureLoaded();
		return maxInputHistory;
	}

	/** Replace the thin vanilla scrollbar with a grab-and-drag one. */
	public static boolean draggableScrollbar()
	{
		ensureLoaded();
		return draggableScrollbar;
	}

	/** Lines per wheel notch. Vanilla hardcodes 7; with a long backlog that is unusably slow. */
	public static int scrollSpeed()
	{
		ensureLoaded();
		return scrollSpeed;
	}

	/** Keep the backlog across a disconnect instead of letting {@code Gui.onDisconnected} wipe it. */
	public static boolean keepHistoryOnDisconnect()
	{
		ensureLoaded();
		return keepHistoryOnDisconnect;
	}

	private static synchronized void ensureLoaded()
	{
		if (loaded)
		{
			return;
		}
		loaded = true;
		load();
	}

	public static synchronized void load()
	{
		Path file = configFile();
		if (file == null)
		{
			return;
		}

		Properties props = new Properties();
		if (Files.isRegularFile(file))
		{
			try (InputStream in = Files.newInputStream(file))
			{
				props.load(in);
			}
			catch (IOException e)
			{
				ChatHistoryPlus.LOGGER.warn("Could not read {}, using defaults", file, e);
				return;
			}
		}
		else
		{
			writeDefault(file);
		}

		maxMessages = clamp(props.getProperty("maxMessages"), DEFAULT_MESSAGES, MAX_MESSAGES);
		maxLines = clamp(props.getProperty("maxLines"), DEFAULT_LINES, MAX_LINES);
		maxInputHistory = clamp(props.getProperty("maxInputHistory"), DEFAULT_INPUT_HISTORY, MAX_INPUT_HISTORY);
		draggableScrollbar = bool(props.getProperty("draggableScrollbar"), true);
		scrollSpeed = clamp(props.getProperty("scrollSpeed"), 7, 200);
		keepHistoryOnDisconnect = bool(props.getProperty("keepHistoryOnDisconnect"), false);
	}

	private static Path configFile()
	{
		try
		{
			return FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
		}
		catch (Throwable t)
		{
			ChatHistoryPlus.LOGGER.warn("Config directory unavailable, using built-in chat caps", t);
			return null;
		}
	}

	private static void writeDefault(Path file)
	{
		Properties props = new Properties();
		props.setProperty("maxMessages", Integer.toString(DEFAULT_MESSAGES));
		props.setProperty("maxLines", Integer.toString(DEFAULT_LINES));
		props.setProperty("maxInputHistory", Integer.toString(DEFAULT_INPUT_HISTORY));
		props.setProperty("draggableScrollbar", Boolean.toString(true));
		props.setProperty("scrollSpeed", Integer.toString(7));
		props.setProperty("keepHistoryOnDisconnect", Boolean.toString(false));
		try
		{
			Files.createDirectories(file.getParent());
			try (OutputStream out = Files.newOutputStream(file))
			{
				props.store(out, "Chat History Plus - raise the vanilla chat history caps. Restart after editing.");
			}
		}
		catch (IOException e)
		{
			ChatHistoryPlus.LOGGER.warn("Could not write default config {}", file, e);
		}
	}

	private static boolean bool(String raw, boolean fallback)
	{
		if (raw == null)
		{
			return fallback;
		}
		String trimmed = raw.trim();
		if (trimmed.isEmpty())
		{
			return fallback;
		}
		return Boolean.parseBoolean(trimmed);
	}

	private static int clamp(String raw, int fallback, int max)
	{
		if (raw == null)
		{
			return fallback;
		}
		try
		{
			int value = Integer.parseInt(raw.trim());
			if (value < MIN)
			{
				return MIN;
			}
			return Math.min(value, max);
		}
		catch (NumberFormatException e)
		{
			ChatHistoryPlus.LOGGER.warn("Invalid chat cap '{}', using {}", raw, fallback);
			return fallback;
		}
	}
}
