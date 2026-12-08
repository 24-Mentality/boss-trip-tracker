package com.bosstriptracker.pricing;

/**
 * What loot and costs are valued at in the panel, on share cards, the overlay and CSV exports. The saved history
 * always keeps the Grand Exchange price recorded at the time; this only changes what is shown. The names are saved
 * in the settings and never change.
 */
public enum PriceBasis
{
	/**
	 * The recorded price, or high alchemy value on an ironman.
	 */
	AUTOMATIC("Automatic"),
	RECORDED("GE price then"),
	TODAY("GE price today"),
	/**
	 * Loot at its high alchemy value; costs stay at the recorded price.
	 */
	HIGH_ALCH("High alchemy");

	private final String label;

	PriceBasis(String label)
	{
		this.label = label;
	}

	/**
	 * The basis used, with Automatic settled by the kind of account.
	 *
	 * @param accountType the IRONMAN varbit: 0 for a normal account, anything else for a kind of ironman
	 */
	public PriceBasis resolve(int accountType)
	{
		return this != AUTOMATIC ? this : accountType != 0 ? HIGH_ALCH : RECORDED;
	}

	/**
	 * A short note for the panel and share cards, or null when values are as recorded.
	 */
	public String note()
	{
		switch (this)
		{
			case TODAY:
				return "Values at today's GE prices";
			case HIGH_ALCH:
				return "Loot at high alchemy value";
			default:
				return null;
		}
	}

	/**
	 * The caption of a loot figure on a share card, which travels without the settings beside it.
	 */
	public String lootCaption()
	{
		return this == TODAY ? "Loot (today)" : this == HIGH_ALCH ? "Loot (alch)" : "Loot";
	}

	/**
	 * What a Wrapped card's tracked loot is valued at, for its footnote; a sentence without its full stop.
	 */
	public String wrappedNote()
	{
		switch (this)
		{
			case TODAY:
				return "Tracked loot at today's GE prices";
			case HIGH_ALCH:
				return "Tracked loot at its high alchemy value";
			default:
				return "Tracked loot at the GE price when it dropped";
		}
	}

	@Override
	public String toString()
	{
		return label;
	}
}
