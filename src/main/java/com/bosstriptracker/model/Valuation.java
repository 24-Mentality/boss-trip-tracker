package com.bosstriptracker.model;

/**
 * What a saved line is worth. Every total is worked out through one of these: the views use today's GE prices, and
 * the saved prices (recorded when the loot dropped or the supply was used) stay for when an item has no price today.
 */
public interface Valuation
{
	/**
	 * The prices recorded on the lines themselves, when the loot dropped or the supply was used.
	 */
	Valuation RECORDED = ItemEntry::totalValue;

	/**
	 * @return the value of a line of loot
	 */
	long loot(ItemEntry entry);

	/**
	 * @return the value of a line of supplies used or left behind; by default, as for loot
	 */
	default long cost(ItemEntry entry)
	{
		return loot(entry);
	}
}
