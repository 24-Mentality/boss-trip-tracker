package com.bosstriptracker.view;

import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

/**
 * Which bosses open the side panel when their area is entered. Every boss does unless it was switched off on the
 * Home page; what is saved is the ids of the ones switched off, separated by commas, so a boss added later opens
 * like the rest.
 */
public final class PanelOnEntry
{
	private PanelOnEntry()
	{
	}

	/**
	 * @param saved the saved setting; null or empty when no boss was switched off
	 * @return the ids of the bosses that don't open the panel
	 */
	public static Set<String> parse(String saved)
	{
		Set<String> off = new TreeSet<>();
		if (saved != null)
		{
			for (String id : saved.split(","))
			{
				if (!id.trim().isEmpty())
				{
					off.add(id.trim());
				}
			}
		}
		return Collections.unmodifiableSet(off);
	}

	/**
	 * @return the setting to save; empty when every boss opens the panel
	 */
	public static String save(Set<String> off)
	{
		return String.join(",", new TreeSet<>(off));
	}

	/**
	 * @param enabled the "Open panel on entry" setting: off, no boss opens it
	 */
	public static boolean opens(boolean enabled, Set<String> off, String bossId)
	{
		return enabled && !off.contains(bossId);
	}
}
