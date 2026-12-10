package com.bosstriptracker.boss;

import lombok.Value;

/**
 * What a run at stake holds and what going on would bring, for the Trip tab's "If you keep going" card (the Fortis
 * Colosseum's waves, the Doom of Mokhaiotl's levels). A live figure: never saved as loot, never on share cards.
 */
@Value
public class RunOutlook
{
	/**
	 * "Wave" or "Level".
	 */
	String unitName;
	/**
	 * The last unit completed (0 before the first).
	 */
	int unitsDone;
	/**
	 * What the run holds now, as the game's screen shows it.
	 */
	long atStake;
	/**
	 * The next unit's loot: as the game shows it when {@link #nextUnitShown}, else its expected value; null if none
	 * is left.
	 */
	Long nextUnitValue;
	boolean nextUnitShown;
	/**
	 * The goal line ("If you finish", "To level 8", "One more level"), or null for none.
	 */
	String goalLabel;
	/**
	 * At stake plus what the run would bring by the goal; null with no goal.
	 */
	Long goalValue;
	/**
	 * How the goal's figure was made, for its tooltip.
	 */
	String goalNote;
}
