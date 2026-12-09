package com.bosstriptracker.view;

import lombok.Value;

/**
 * A run whose rewards are lost on a death until claimed (the Fortis Colosseum): what's at stake now and what the run
 * would come to if finished. Shown on the Trip tab only, never saved as loot and never on share cards.
 */
@Value
public class RunStakeView
{
	/**
	 * The last wave completed (0 before the first).
	 */
	int wavesDone;
	int lastWave;
	/**
	 * What the chest holds now, as the game's screen shows it.
	 */
	long atStake;
	/**
	 * The next wave's loot, already rolled, as the game shows it; null if it wasn't read.
	 */
	Long nextWaveValue;
	/**
	 * At stake, the next wave's loot and the expected value of every wave after it to the last.
	 */
	long ifYouFinish;
}
