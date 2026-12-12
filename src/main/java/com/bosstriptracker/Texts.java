package com.bosstriptracker;

import java.io.*;
import java.nio.charset.*;
import java.util.*;
import lombok.extern.slf4j.*;

/**
 * The longer texts the panel and cards show (help, tooltips, messages), kept in text.properties beside the plugin's
 * icon rather than in the code.
 */
@Slf4j
public final class Texts
{
	private static final Properties TEXT = new Properties();

	static
	{
		try (InputStream in = Texts.class.getResourceAsStream("text.properties"))
		{
			TEXT.load(new InputStreamReader(in, StandardCharsets.UTF_8));
		}
		catch (IOException | NullPointerException e)
		{
			log.warn("Couldn't read the plugin's texts", e);
		}
	}

	private Texts()
	{
	}

	public static String get(String key)
	{
		return TEXT.getProperty(key, "");
	}
}
