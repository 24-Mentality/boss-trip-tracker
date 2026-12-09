package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.view.RunStakeView;
import java.util.List;
import org.junit.Test;

public class RunStakeCardTest
{
	@Test
	public void atStakeTheNextWaveAndFinishing()
	{
		List<String[]> rows = RunStakeCard.rows(new RunStakeView(7, 12, 503_031, 36_105L, 3_624_591));
		assertEquals(3, rows.size());
		assertTrue(rows.get(0)[0], rows.get(0)[0].contains("At stake:") && rows.get(0)[0].contains("503K"));
		assertTrue(rows.get(1)[0], rows.get(1)[0].contains("Wave 8 loot:"));
		assertTrue(rows.get(2)[0], rows.get(2)[0].contains("If you finish:") && rows.get(2)[0].contains("3.62M"));
		assertTrue(rows.get(2)[1], rows.get(2)[1].contains("waves 9 to 12") && rows.get(2)[1].contains("Never counted as loot"));
	}

	@Test
	public void theLastWaveDoneLeavesOnlyWhatsAtStake()
	{
		List<String[]> rows = RunStakeCard.rows(new RunStakeView(12, 12, 5_000_000, null, 5_000_000));
		assertEquals(1, rows.size());
		List<String[]> beforeLast = RunStakeCard.rows(new RunStakeView(11, 12, 4_000_000, null, 6_000_000));
		assertEquals(2, beforeLast.size());
		assertTrue(beforeLast.get(1)[1], beforeLast.get(1)[1].contains("wave 12's loot on average"));
	}
}
