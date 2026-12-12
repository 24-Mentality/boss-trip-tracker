package com.bosstriptracker.boss;

import lombok.*;

/**
 * A run whose loot is lost on a death until claimed: what it holds now, and the next wave's loot when the game shows it.
 */
@Value
public class RunOutlook
{
	String unitName;
	int unitsDone;
	long atStake;
	/**
	 * The next wave's loot as the game shows it; null when it doesn't.
	 */
	Long nextUnitValue;
}
