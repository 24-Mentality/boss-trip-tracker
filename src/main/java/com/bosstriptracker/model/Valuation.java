package com.bosstriptracker.model;

/**
 * What a saved line is worth. Every total is worked out through one of these, so the same trip can be shown at the
 * prices recorded when it happened, at today's prices or at high alchemy values.
 */
public interface Valuation
{
	/**
	 * The prices recorded on the lines themselves, when the loot dropped or the supply was used.
	 */
	Valuation RECORDED = new Valuation()
	{
		@Override
		public long loot(ItemEntry entry)
		{
			return entry.totalValue();
		}

		@Override
		public long cost(ItemEntry entry)
		{
			return entry.totalValue();
		}
	};

	/**
	 * @return the value of a line of loot
	 */
	long loot(ItemEntry entry);

	/**
	 * @return the value of a line of supplies used or left behind
	 */
	long cost(ItemEntry entry);
}
