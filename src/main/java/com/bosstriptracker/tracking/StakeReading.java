package com.bosstriptracker.tracking;

import lombok.Value;

/**
 * What a run's between-units screen showed: the Fortis Colosseum's between-waves screen or the Doom of Mokhaiotl's
 * end-of-level screen. Read only to show what's at stake on the Trip tab; never saved as loot.
 */
@Value
public class StakeReading
{
	/**
	 * The last unit completed (0 before the first), or -1 if the title wasn't read.
	 */
	int unitsDone;
	/**
	 * What the run holds now: lost on a death, taken by claiming.
	 */
	long atStake;
	/**
	 * The next unit's loot as the game shows it (the Colosseum rolls it in advance), or null if it isn't shown.
	 */
	Long nextUnitValue;
}
