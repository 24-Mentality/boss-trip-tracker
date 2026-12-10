package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.boss.DoomOfMokhaiotlBoss;
import com.bosstriptracker.boss.FortisColosseumBoss;
import java.util.Collections;
import java.util.List;
import java.util.function.IntToLongFunction;
import org.junit.Test;

public class RunStakeCardTest
{
	private static final IntToLongFunction FREE = id -> 0;

	@Test
	public void atStakeTheNextWaveAndFinishing()
	{
		List<String[]> rows = RunStakeCard.rows(new FortisColosseumBoss().runOutlook(503_031, 7, 36_105L, FREE,
			Collections.emptyList()));
		assertEquals(3, rows.size());
		assertTrue(rows.get(0)[0], rows.get(0)[0].contains("At stake:") && rows.get(0)[0].contains("503K"));
		assertTrue(rows.get(1)[0], rows.get(1)[0].contains("Wave 8 loot:") && rows.get(1)[0].contains("36.1K"));
		assertTrue(rows.get(1)[1], rows.get(1)[1].contains("already rolled"));
		assertTrue(rows.get(2)[0], rows.get(2)[0].contains("If you finish:") && rows.get(2)[0].contains("3.62M"));
		assertTrue(rows.get(2)[1], rows.get(2)[1].contains("waves 9 to 12") && rows.get(2)[1].contains("Never counted as loot"));
	}

	@Test
	public void theLastWaveDoneLeavesOnlyWhatsAtStake()
	{
		FortisColosseumBoss boss = new FortisColosseumBoss();
		assertEquals(1, RunStakeCard.rows(boss.runOutlook(5_000_000, 12, null, FREE, Collections.emptyList())).size());
		List<String[]> beforeLast = RunStakeCard.rows(boss.runOutlook(4_000_000, 11, null, FREE, Collections.emptyList()));
		assertEquals(3, beforeLast.size());
		assertTrue(beforeLast.get(1)[1], beforeLast.get(1)[1].contains("average loot of wave 12"));
		assertTrue(beforeLast.get(2)[1], beforeLast.get(2)[1].contains("wave 12's loot on average"));
	}

	@Test
	public void theDoomGoesToLevelEightThenOneLevelAtATime()
	{
		DoomOfMokhaiotlBoss boss = new DoomOfMokhaiotlBoss();
		List<String[]> rows = RunStakeCard.rows(boss.runOutlook(428_858, 5, null, FREE, Collections.emptyList()));
		assertEquals(3, rows.size());
		assertTrue(rows.get(0)[1], rows.get(0)[1].contains("after level 5"));
		assertTrue(rows.get(1)[0], rows.get(1)[0].contains("Level 6 loot:"));
		assertTrue(rows.get(1)[1], rows.get(1)[1].contains("doesn't show it in advance"));
		assertTrue(rows.get(2)[0], rows.get(2)[0].contains("To level 8:"));
		assertTrue(rows.get(2)[1], rows.get(2)[1].contains("levels 6 to 8"));

		List<String[]> deep = RunStakeCard.rows(boss.runOutlook(475_103, 8, null, FREE, Collections.emptyList()));
		assertTrue(deep.get(1)[0], deep.get(1)[0].contains("Level 9 loot:"));
		assertTrue(deep.get(2)[0], deep.get(2)[0].contains("One more level:"));
	}
}
