package com.bosstriptracker.tracking;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import net.runelite.api.gameval.ItemID;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class PreTripDropsTest
{
	private static final int RESTORE = ItemID._4DOSE2RESTORE;
	private static final int BREW = ItemID._4DOSEPOTIONOFSARADOMIN;

	@Test
	public void aDropSecondsBeforeTheRunIsTheRunsOwn()
	{
		// 2026-12-09: Super restore(4) dropped in the arena at 19:13:00, "Wave: 1" at 19:13:08, never picked up
		PreTripDrops drops = new PreTripDrops();
		drops.dropped(0, ImmutableMap.of(RESTORE, 1L));
		Map<Integer, Long> taken = drops.take(8_000);
		assertEquals(ImmutableMap.of(RESTORE, 1L), taken);
		// Taken once: still in the window, but gone
		assertTrue(drops.take(8_000).isEmpty());
	}

	@Test
	public void dropsOlderThanAMinuteAreForgotten()
	{
		PreTripDrops drops = new PreTripDrops();
		drops.dropped(0, ImmutableMap.of(RESTORE, 1L));
		drops.dropped(50_000, ImmutableMap.of(BREW, 2L));
		assertEquals(ImmutableMap.of(BREW, 2L), drops.take(PreTripDrops.WINDOW_MS + 1));

		drops.dropped(0, ImmutableMap.of(RESTORE, 1L));
		drops.prune(PreTripDrops.WINDOW_MS + 1);
		// Pruned: taking it at its own time finds nothing
		assertTrue(drops.take(0).isEmpty());
	}

	@Test
	public void pickingUpCancelsTheNewestDropsFirst()
	{
		PreTripDrops drops = new PreTripDrops();
		drops.dropped(0, ImmutableMap.of(RESTORE, 1L));
		drops.dropped(30_000, ImmutableMap.of(RESTORE, 2L, BREW, 1L));
		drops.pickedUp(RESTORE, 2);
		drops.pickedUp(BREW, 5);
		// The older drop is past the window by the time the run starts; the newer was picked up
		assertEquals(ImmutableMap.of(), drops.take(70_000));
	}

	@Test
	public void emptyQuantitiesAreIgnored()
	{
		PreTripDrops drops = new PreTripDrops();
		drops.dropped(0, ImmutableMap.of(RESTORE, 0L));
		assertTrue(drops.take(0).isEmpty());
		drops.dropped(0, ImmutableMap.of(RESTORE, 1L));
		drops.clear();
		assertTrue(drops.take(0).isEmpty());
	}

	@Test
	public void onlyAliveInTheAreaWithNoRunOpen()
	{
		assertTrue(SupplyRecorder.isDropBeforeRun(true, false, false));
		assertFalse(SupplyRecorder.isDropBeforeRun(true, true, false));
		assertFalse(SupplyRecorder.isDropBeforeRun(false, false, false));
		assertFalse(SupplyRecorder.isDropBeforeRun(true, false, true));
	}
}
