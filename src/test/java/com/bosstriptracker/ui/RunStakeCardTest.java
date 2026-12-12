package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.boss.DoomOfMokhaiotlBoss;
import com.bosstriptracker.boss.FortisColosseumBoss;
import java.util.List;
import org.junit.Test;

public class RunStakeCardTest
{
	@Test
	public void atStakeAndTheNextWaveAsTheGameShowsIt()
	{
		List<String[]> rows = RunStakeCard.rows(new FortisColosseumBoss().runOutlook(503_031, 7, 36_105L));
		assertEquals(2, rows.size());
		assertTrue(rows.get(0)[0], rows.get(0)[0].contains("At stake:") && rows.get(0)[0].contains("503K"));
		assertTrue(rows.get(1)[0], rows.get(1)[0].contains("Wave 8 loot:") && rows.get(1)[0].contains("36.1K"));
		assertTrue(rows.get(1)[1], rows.get(1)[1].contains("already rolled"));
	}

	@Test
	public void theLastWaveAndTheDoomLeaveOnlyWhatsAtStake()
	{
		assertEquals(1, RunStakeCard.rows(new FortisColosseumBoss().runOutlook(5_000_000, 12, 1_000L)).size());
		List<String[]> doom = RunStakeCard.rows(new DoomOfMokhaiotlBoss().runOutlook(428_858, 5, null));
		assertEquals(1, doom.size());
		assertTrue(doom.get(0)[1], doom.get(0)[1].contains("after wave 5"));
	}
}
