package com.bosstriptracker.tracking;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;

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
	 * What the screen showed.
	 */
	@Value
	public static class Reading
	{
		/**
		 * The last wave completed (0 before wave 1), or -1 if the title wasn't read.
		 */
		int wavesDone;
		/**
		 * The chest's total: lost on a death, claimed with "Claim".
		 */
		long atStake;
		/**
		 * The next wave's loot value as the game shows it, or null if it wasn't read.
		 */
		Long nextWaveValue;
	}

	/**
	 * @return what the screen's texts say, or null when there's no total (the screen isn't the between-waves one, or
	 * its texts haven't been filled in yet)
	 */
	public static Reading parse(List<String> titleTexts, List<String> leftTexts, String nextValueText)
	{
		Long total = null;
		for (String text : leftTexts)
		{
			Long value = number(TOTAL, text);
			if (value != null)
			{
				total = value;
				break;
			}
		}
		if (total == null)
		{
			return null;
		}
		int wavesDone = -1;
		for (String text : titleTexts)
		{
			if (text == null)
			{
				continue;
			}
			Matcher m = TITLE_WAVE.matcher(text.trim());
			if (m.matches())
			{
				wavesDone = Integer.parseInt(m.group(1));
				break;
			}
			if (TITLE_START.equals(text.trim()))
			{
				wavesDone = 0;
				break;
			}
		}
		return new Reading(wavesDone, total, number(VALUE, nextValueText));
	}

	private static Long number(Pattern pattern, String text)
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
	public static Reading read(Client client)
	{
		Widget root = client.getWidget(InterfaceID.ColosseumIntermission2.INFINITY);
		if (root == null || root.isHidden())
		{
			return null;
		}
		Widget nextValue = client.getWidget(InterfaceID.ColosseumIntermission2.RIGHT_LOOT_VALUE);
		return parse(texts(client.getWidget(InterfaceID.ColosseumIntermission2.FRAME)),
			texts(client.getWidget(InterfaceID.ColosseumIntermission2.LEFT)),
			nextValue == null || nextValue.isHidden() ? null : nextValue.getText());
	}

	/**
	 * The texts of a widget and everything under it.
	 */
	private static List<String> texts(Widget widget)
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
