package com.bosstriptracker.boss;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripEndReason;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.IntToLongFunction;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

/**
 * The Doom of Mokhaiotl's "If you keep going" figures: the common loot per level from claimed runs, each level's
 * multiplier and guaranteed Demon tears, and the uniques' chances.
 */
public class DoomOutlookTest
{
	private static final IntToLongFunction FREE = id -> 0;
	private final DoomOfMokhaiotlBoss boss = new DoomOfMokhaiotlBoss();

	@Test
	public void eachLevelScalesTheCommonLootAndAddsItsTears()
	{
		long base = DoomOfMokhaiotlBoss.DEFAULT_COMMON_PER_LEVEL;
		assertEquals(Math.round(base * 0.5), DoomOfMokhaiotlBoss.expectedLevelValue(1, base, FREE));
		assertEquals(Math.round(base * 1.14), DoomOfMokhaiotlBoss.expectedLevelValue(7, base, FREE));
		// Level 9 and deeper share the last multiplier
		assertEquals(DoomOfMokhaiotlBoss.expectedLevelValue(9, base, FREE), DoomOfMokhaiotlBoss.expectedLevelValue(14, base, FREE));
		assertEquals(0, DoomOfMokhaiotlBoss.expectedLevelValue(0, base, FREE));

		IntToLongFunction tears = id -> id == ItemID.DEMON_TEAR ? 280 : 0;
		assertEquals(base + 50 * 280, DoomOfMokhaiotlBoss.expectedLevelValue(3, base, tears));
		assertEquals(Math.round(base * 1.17) + 100 * 280, DoomOfMokhaiotlBoss.expectedLevelValue(8, base, tears));

		// The Eye of Ayak (30.6M on 2026-12-09) from level 3, at 1 in 2,000 there; nothing from it on level 2
		IntToLongFunction eye = id -> id == ItemID.EYE_OF_AYAK_UNCHARGED ? 30_600_000 : 0;
		assertEquals(base + 15_300, DoomOfMokhaiotlBoss.expectedLevelValue(3, base, eye));
		assertEquals(Math.round(base * 0.65), DoomOfMokhaiotlBoss.expectedLevelValue(2, base, eye));
	}

	@Test
	public void commonLootComesFromYourClaimedRunsLessTearsAndUniques()
	{
		// Levels 1 to 7 weigh 6.56 together; 350 tears are guaranteed over them (50 to 90)
		List<Trip> runs = new ArrayList<>();
		for (int i = 0; i < 3; i++)
		{
			runs.add(claimed(7, new ItemEntry(ItemID.DEMON_TEAR, 350, 280), new ItemEntry(ItemID.COINS, 656_000, 1)));
		}
		// A unique on one of them doesn't count as common loot
		runs.get(0).getKills().get(6).getLoot().add(new ItemEntry(ItemID.EYE_OF_AYAK_UNCHARGED, 1, 30_600_000));
		// Neither do a run that died, nor one still open
		Trip died = claimed(7, new ItemEntry(ItemID.COINS, 99_000_000, 1));
		died.setEndReason(TripEndReason.DEATH);
		runs.add(died);
		Trip open = claimed(7, new ItemEntry(ItemID.COINS, 99_000_000, 1));
		open.setEndedAt(null);
		runs.add(open);

		DoomOfMokhaiotlBoss.CommonLoot common = DoomOfMokhaiotlBoss.commonPerLevel(runs);
		assertEquals(3, common.runs);
		assertEquals(100_000, common.perLevel);

		// Fewer than three claims: the sample's figure
		DoomOfMokhaiotlBoss.CommonLoot few = DoomOfMokhaiotlBoss.commonPerLevel(runs.subList(0, 2));
		assertEquals(DoomOfMokhaiotlBoss.DEFAULT_COMMON_PER_LEVEL, few.perLevel);
		assertEquals(DoomOfMokhaiotlBoss.DEFAULT_COMMON_PER_LEVEL, DoomOfMokhaiotlBoss.commonPerLevel(null).perLevel);
	}

	@Test
	public void toLevelEightThenOneLevelAtATime()
	{
		long base = DoomOfMokhaiotlBoss.DEFAULT_COMMON_PER_LEVEL;
		RunOutlook six = boss.runOutlook(428_858, 6, null, FREE, Collections.emptyList());
		assertEquals("Level", six.getUnitName());
		assertEquals(Long.valueOf(Math.round(base * 1.14)), six.getNextUnitValue());
		assertFalse(six.isNextUnitShown());
		assertEquals("To level 8", six.getGoalLabel());
		assertEquals(Long.valueOf(428_858 + Math.round(base * 1.14) + Math.round(base * 1.17)), six.getGoalValue());

		RunOutlook eight = boss.runOutlook(475_103, 8, null, FREE, Collections.emptyList());
		assertEquals("One more level", eight.getGoalLabel());
		assertEquals(Long.valueOf(475_103 + Math.round(base * 1.2)), eight.getGoalValue());

		assertNull(new VorkathBoss().runOutlook(1, 1, null, FREE, Collections.emptyList()));
	}

	private static Trip claimed(int levels, ItemEntry... loot)
	{
		Trip trip = new Trip();
		trip.setEndedAt(1L);
		trip.setEndReason(TripEndReason.COMPLETED);
		for (int level = 1; level <= levels; level++)
		{
			Kill kill = new Kill();
			kill.setVariant(DoomOfMokhaiotlBoss.variantFor(level));
			trip.getKills().add(kill);
		}
		trip.getKills().get(levels - 1).getLoot().addAll(Arrays.asList(loot));
		return trip;
	}
}
