package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class GoalCardTest
{
	/**
	 * The card drops the decimal from 10,000 so "Raids done" fits at the sidebar's width; the overlay keeps it.
	 */
	@Test
	public void theCardCountsWholeThousandsFromTenThousand()
	{
		assertEquals("9,999", GoalCard.cardCount(9_999));
		assertEquals("10K", GoalCard.cardCount(10_000));
		assertEquals("12K", GoalCard.cardCount(12_345));
		assertEquals("99K", GoalCard.cardCount(99_999));
		assertEquals("12.3K", GoalCard.count(12_345));
	}
}
