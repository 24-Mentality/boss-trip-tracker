package com.bosstriptracker.view;

import lombok.Value;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.SpriteID;

/**
 * One entry in the boss dropdown: the Home page, a boss, or a section header.
 */
@Value
public class BossOption
{
	/**
	 * The id of the Home entry, the account across every boss. No boss has it.
	 */
	public static final String HOME_ID = "home";
	/**
	 * The house of the settings tab's House Options button: the Home entry's icon.
	 */
	public static final int HOME_SPRITE = SpriteID.OptionsIcons.HOUSE_OPTIONS;

	/**
	 * The boss's id; {@link #HOME_ID} for the Home page; null for a section header ("Bosses", "Raids"), which can't
	 * be chosen.
	 */
	String id;
	String name;
	int iconItemId;
	/**
	 * A trip for this boss is in progress.
	 */
	boolean live;
	/**
	 * Listed under the Raids header.
	 */
	boolean raid;
	/**
	 * Not yet confirmed in game (BossDefinition#isBeta).
	 */
	boolean beta;

	public static BossOption header(String name, boolean raid)
	{
		return new BossOption(null, name, 0, false, raid, false);
	}

	/**
	 * The first entry of the dropdown, drawn with the House Options icon (a house teleport tablet until that sprite
	 * has loaded, or where there are no sprites).
	 */
	public static BossOption home()
	{
		return new BossOption(HOME_ID, "Home", ItemID.POH_TABLET_TELEPORTTOHOUSE, false, false, false);
	}

	/**
	 * A game sprite drawn in place of the item's icon; 0 for none.
	 */
	public int getIconSpriteId()
	{
		return isHome() ? HOME_SPRITE : 0;
	}

	public boolean isHeader()
	{
		return id == null;
	}

	public boolean isHome()
	{
		return HOME_ID.equals(id);
	}
}
