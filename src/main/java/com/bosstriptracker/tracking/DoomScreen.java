package com.bosstriptracker.tracking;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;

/**
 * The Doom of Mokhaiotl's end-of-level screen (interface 919, DomEndLevelUi), which opens at the burrow hole after
 * each level: "Level 8 Complete!" (in FRAME), the run's loot so far and its value ("Value: 428,858 GP", LOOT_VALUE),
 * "Claim & Leave" and "Descend". Unlike the Colosseum it doesn't show the next level's loot. Texts from the diagnostic
 * log of 2026-12-09 (five runs, levels 1 to 9). Read only to show what's at stake; never saved as loot.
 */
public final class DoomScreen
{
	private static final Pattern TITLE = Pattern.compile("^Level (\\d+) Complete!$");
	private static final Pattern VALUE = Pattern.compile("^Value: ([\\d,]+) GP$");

	private DoomScreen()
	{
	}

	/**
	 * @return what the screen's texts say, or null without a value (not this screen, or not filled in yet)
	 */
	public static StakeReading parse(List<String> titleTexts, String valueText)
	{
		Long value = number(VALUE, valueText);
		if (value == null)
		{
			return null;
		}
		int levelsDone = -1;
		for (String text : titleTexts)
		{
			Long level = number(TITLE, text);
			if (level != null)
			{
				levelsDone = level.intValue();
				break;
			}
		}
		return new StakeReading(levelsDone, value, null);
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
	 * Everything the run holds (LOOT_CONTENTS) while the end-of-level screen is open: item id to quantity. Null if the
	 * screen isn't open. Client thread only.
	 */
	public static Map<Integer, Integer> loot(Client client)
	{
		Widget root = client.getWidget(InterfaceID.DomEndLevelUi.UNIVERSE);
		if (root == null || root.isHidden())
		{
			return null;
		}
		return ColosseumScreen.items(client.getWidget(InterfaceID.DomEndLevelUi.LOOT_CONTENTS));
	}

	/**
	 * Reads the screen if it's open. Client thread only.
	 *
	 * @return the reading, or null if the screen isn't open or not filled in yet
	 */
	public static StakeReading read(Client client)
	{
		Widget root = client.getWidget(InterfaceID.DomEndLevelUi.UNIVERSE);
		if (root == null || root.isHidden())
		{
			return null;
		}
		Widget value = client.getWidget(InterfaceID.DomEndLevelUi.LOOT_VALUE);
		return parse(ColosseumScreen.texts(client.getWidget(InterfaceID.DomEndLevelUi.FRAME)),
			value == null || value.isHidden() ? null : value.getText());
	}
}
