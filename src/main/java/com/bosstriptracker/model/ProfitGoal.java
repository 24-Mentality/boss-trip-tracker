package com.bosstriptracker.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A profit target for the account: an amount of coins, or an item whose price today is the amount. Progress is the
 * net profit of every boss's trips since it was set. Added in schema 8.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProfitGoal
{
	/**
	 * Coins to make; for an item goal, its price when the goal was set (the price today is used when it's known).
	 */
	private long targetGp;
	/**
	 * The item being saved for; 0 for a plain amount.
	 */
	private int itemId;
	private long startedAt;

	public ProfitGoal copy()
	{
		return new ProfitGoal(targetGp, itemId, startedAt);
	}
}
