package com.bosstriptracker.tracking;

import java.util.Map;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import org.junit.Test;

public class TeamLootShareTest
{
	/**
	 * The two kills of 2026-12-09: the pile from "Nex dropped: ..." and your drop from the Loot Tracker's event.
	 */
	@Test
	public void yourShareIsTakenOverTheWholePile()
	{
		assertEquals((4_258 + 209) / (double) (13_407 + 659), TeamLootShare.share(
			Map.of("air rune", 13_407L, "blood rune", 659L),
			Map.of("Air rune", 4_258L, "Blood rune", 209L)), 1e-12);
		assertEquals(33 / 103.0, TeamLootShare.share(
			Map.of("saradomin brew(4)", 14L, "super restore(4)", 7L, "nihil shard", 82L),
			Map.of("Saradomin brew(4)", 4L, "Super restore(4)", 2L, "Nihil shard", 27L)), 1e-12);
		// As MVP (KC 3,061): the Big bones aren't in the pile, and the MVP's larger share shows (37.5%)
		assertEquals((810 + 269) / (double) (2_158 + 716), TeamLootShare.share(
			Map.of("steel cannonball", 2_158L, "death rune", 716L),
			Map.of("Big bones", 1L, "Steel cannonball", 810L, "Death rune", 269L)), 1e-12);
	}

	@Test
	public void onlyThePilesItemsCount()
	{
		// A unique (or anything) that isn't in the pile doesn't move the share; none of the pile is none
		assertEquals(0.5, TeamLootShare.share(Map.of("air rune", 100L), Map.of("Air rune", 50L, "Nihil horn", 1L)), 1e-12);
		assertNull(TeamLootShare.share(Map.of("air rune", 100L), Map.of("Nihil horn", 1L)));
		assertNull(TeamLootShare.share(Map.of(), Map.of("Air rune", 50L)));
		assertNull(TeamLootShare.share(null, Map.of("Air rune", 50L)));
		// More than the pile (a solo kill rounded up) is the whole pile
		assertEquals(1.0, TeamLootShare.share(Map.of("air rune", 100L), Map.of("Air rune", 120L)), 1e-12);
	}
}
