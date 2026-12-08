package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class GreenLogViewTest
{
	private static final List<DrynessView.Drop> TRACKED = Arrays.asList(drop(1, 1), drop(2, 0), drop(3, 0));

	@Test
	public void countsFollowedUniquesFromTheLargerOfTrackedAndAllTime()
	{
		LifetimeView.LifetimeViewBuilder view = LifetimeView.builder()
			.supplyCost(1_000_000).droppedCost(50_000).deathCost(200_000).activeMs(7_200_000L)
			.loot(Arrays.asList(item(1, 40_000_000, true), item(9, 5_000_000, false)));

		// Tracked only: one of three
		GreenLogView tracked = GreenLogView.of(view.dryness(DrynessView.builder().uniques(TRACKED).build()).build());
		assertEquals(1, tracked.getObtained());
		assertEquals(3, tracked.getTotal());
		assertFalse(tracked.isAllTime());
		assertEquals(1_250_000, tracked.getSpent());
		assertEquals(40_000_000, tracked.getUniquesValue());
		assertFalse(tracked.isComplete());

		// The Collection Log page has the other two
		DrynessView.AllTime allTime = DrynessView.AllTime.builder().uniques(Arrays.asList(drop(1, 0), drop(2, 2), drop(3, 1))).build();
		GreenLogView merged = GreenLogView.of(view.dryness(DrynessView.builder().uniques(TRACKED).allTime(allTime).build()).build());
		assertEquals(3, merged.getObtained());
		assertTrue(merged.isAllTime());
		assertTrue(merged.isComplete());

		// A slot the log has filled counts though no record gives this boss the drop (the Virtus pieces are on four pages)
		GreenLogView shared = GreenLogView.of(view.dryness(DrynessView.builder().uniques(TRACKED).build())
			.logSlots(Collections.singleton(2)).build());
		assertEquals(2, shared.getObtained());
	}

	@Test
	public void noCardForABossWithoutUniques()
	{
		assertNull(GreenLogView.of(LifetimeView.builder()
			.dryness(DrynessView.builder().uniques(Collections.emptyList()).build()).loot(Collections.emptyList()).build()));
	}

	private static DrynessView.Drop drop(int itemId, int received)
	{
		return new DrynessView.Drop(itemId, "Item " + itemId, 0.01, 1, received, Collections.emptyList());
	}

	private static ItemView item(int itemId, long value, boolean unique)
	{
		return new ItemView(itemId, "Item " + itemId, 1, value, false, unique, false, null, 0, null, null);
	}
}
