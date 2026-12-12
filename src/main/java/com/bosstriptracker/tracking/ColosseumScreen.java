package com.bosstriptracker.tracking;

import net.runelite.api.gameval.InterfaceID;
import java.util.*;
import java.util.regex.*;
import net.runelite.api.*;
import net.runelite.api.gameval.*;
import net.runelite.api.widgets.*;

/**
 * The Fortis Colosseum's between-waves screen (interface 865), which opens before every wave, wave 1 included: what
 * the run's chest holds ("Total:"), and the next wave's loot, already rolled, with its value. Read only to show what's
 * at stake on the Trip tab; nothing here is ever saved as loot. Texts from the diagnostic log of 2026-12-09 (run 2).
 */
public final class ColosseumScreen
{
	/**
	 * "Wave 7 Completed!" after a wave; "Fortis Colosseum" before wave 1.
	 */
	private static final Pattern TITLE_WAVE = Pattern.compile("^Wave (\\d+) Completed!$");
	private static final String TITLE_START = "Fortis Colosseum";
	/**
	 * "Total:<br>503,031 GP" (component 5.0, a child of LEFT).
	 */
	private static final Pattern TOTAL = Pattern.compile("^Total:(?:<br>|\\s)*([\\d,]+) GP$");
	/**
	 * "36,105 GP" (RIGHT_LOOT_VALUE).
	 */
	private static final Pattern VALUE = Pattern.compile("^([\\d,]+) GP$");

	private ColosseumScreen()
	{
	}

	/**
	 * @return what the screen's texts say, or null when there's no total (the screen isn't the between-waves one, or
	 * its texts haven't been filled in yet)
	 */
	public static StakeReading parse(List<String> titleTexts, List<String> leftTexts, String nextValueText)
	{
		Long total = leftTexts.stream().map(text -> number(TOTAL, text)).filter(Objects::nonNull).findFirst().orElse(null);
		if (total == null)
		{
			return null;
		}
		int wavesDone = -1;
		for (String text : titleTexts)
		{
			Long wave = number(TITLE_WAVE, text);
			if (wave != null)
			{
				wavesDone = wave.intValue();
				break;
			}
			if (text != null && TITLE_START.equals(text.trim()))
			{
				wavesDone = 0;
				break;
			}
		}
		return new StakeReading(wavesDone, total, number(VALUE, nextValueText));
	}

	/**
	 * The number in a match's group 1, commas allowed; null for no match.
	 */
	static Long number(Pattern pattern, String text)
	{
		if (text == null)
		{
			return null;
		}
		Matcher m = pattern.matcher(text.trim());
		if (!m.matches())
		{
			return null;
		}
		try
		{
			return Long.parseLong(m.group(1).replace(",", ""));
		}
		catch (NumberFormatException e)
		{
			return null;
		}
	}

	/**
	 * Reads the screen if it's open. Client thread only.
	 *
	 * @return the reading, or null if the screen isn't open or not filled in yet
	 */
	public static StakeReading read(Client client)
	{
		if (!isOpen(client, InterfaceID.ColosseumIntermission2.INFINITY))
		{
			return null;
		}
		return parse(texts(client.getWidget(InterfaceID.ColosseumIntermission2.FRAME)),
			texts(client.getWidget(InterfaceID.ColosseumIntermission2.LEFT)),
			visibleText(client.getWidget(InterfaceID.ColosseumIntermission2.RIGHT_LOOT_VALUE)));
	}

	/**
	 * The last wave's loot ("Last wave:", LEFT_LOOT) while the screen is open: item id to quantity. Null if the screen
	 * isn't open. Client thread only.
	 */
	public static Map<Integer, Integer> lastWaveItems(Client client)
	{
		return isOpen(client, InterfaceID.ColosseumIntermission2.INFINITY)
			? items(client.getWidget(InterfaceID.ColosseumIntermission2.LEFT_LOOT)) : null;
	}

	/**
	 * Whether an interface is open: its root component is there and shown.
	 */
	static boolean isOpen(Client client, int rootId)
	{
		Widget root = client.getWidget(rootId);
		return root != null && !root.isHidden();
	}

	/**
	 * A component's text, or null if it isn't there or is hidden.
	 */
	static String visibleText(Widget widget)
	{
		return widget == null || widget.isHidden() ? null : widget.getText();
	}

	/**
	 * The items shown in a widget's children: item id to quantity (the diagnostic logs show them as the children of
	 * the loot component, e.g. "8.0" to "8.x").
	 */
	static Map<Integer, Integer> items(Widget widget)
	{
		Map<Integer, Integer> items = new LinkedHashMap<>();
		if (widget == null || widget.isHidden())
		{
			return items;
		}
		for (Widget[] children : new Widget[][]{widget.getDynamicChildren(), widget.getStaticChildren()})
		{
			if (children == null)
			{
				continue;
			}
			for (Widget child : children)
			{
				if (child != null && !child.isHidden() && child.getItemId() > 0 && child.getItemQuantity() > 0)
				{
					items.merge(child.getItemId(), child.getItemQuantity(), Integer::sum);
				}
			}
		}
		return items;
	}

	/**
	 * The texts of a widget and everything under it.
	 */
	static List<String> texts(Widget widget)
	{
		List<String> out = new ArrayList<>();
		collect(widget, out, 0);
		return out;
	}

	private static void collect(Widget widget, List<String> out, int depth)
	{
		if (widget == null || widget.isHidden() || depth > 6)
		{
			return;
		}
		String text = widget.getText();
		if (text != null && !text.isEmpty())
		{
			out.add(text);
		}
		for (Widget[] children : new Widget[][]{widget.getStaticChildren(), widget.getDynamicChildren(), widget.getNestedChildren()})
		{
			if (children != null)
			{
				for (Widget child : children)
				{
					collect(child, out, depth + 1);
				}
			}
		}
	}
}
