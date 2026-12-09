package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.model.ItemEntry;
import java.util.Arrays;
import java.util.List;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class SupplyRecorderTest
{
	@Test
	public void suppliesUsedOutsideAnAreaMayBelongToTheNextTrip()
	{
		assertTrue(SupplyRecorder.isBeforeTrip(false, false, false));
		// A trip left open outside (the grace period) with nothing else claiming the use
		assertTrue(SupplyRecorder.isBeforeTrip(false, true, false));
	}

	@Test
	public void suppliesUsedInTheLobbyBetweenRunsMayBelongToTheNextRun()
	{
		// The Doom of Mokhaiotl's lobby after a death or a claim: in the area, no trip until "Delve level: 1"
		assertTrue(SupplyRecorder.isBeforeTrip(true, false, false));
	}

	@Test
	public void changesNextToTheBankAreOnlyWhatWasClicked()
	{
		// 2026-12-09 at the Fortis Colosseum's lobby, inside the trip's area: the Saturated heart deposited in the
		// bank's own tick was costed at 67.7M
		assertTrue(SupplyRecorder.isNearBank(133, 133));
		assertTrue(SupplyRecorder.isNearBank(136, 133));
		assertFalse(SupplyRecorder.isNearBank(137, 133));
		assertFalse(SupplyRecorder.isNearBank(500, -100));
	}

	@Test
	public void aTripInProgressTakesItsOwnSupplies()
	{
		assertFalse(SupplyRecorder.isBeforeTrip(true, true, false));
	}

	@Test
	public void nothingCountsWhileDead()
	{
		assertFalse(SupplyRecorder.isBeforeTrip(true, false, true));
		assertFalse(SupplyRecorder.isBeforeTrip(false, false, true));
		assertFalse(SupplyRecorder.isBeforeTrip(true, true, true));
	}

	/**
	 * What a death recap lists as eaten: food and potion doses, not runes, ammo or a weapon's charges. Taken from a
	 * tick's use before a raid's free supplies are left out of the cost.
	 */
	@Test
	public void foodAndDosesAreEatenRunesAndChargesAreNot()
	{
		ItemEntry dose = new ItemEntry(ItemID._4DOSEPOTIONOFSARADOMIN, 1, 2_000);
		dose.setPerDose(true);
		List<ItemEntry> used = Arrays.asList(
			new ItemEntry(ItemID.ANGLERFISH, 1, 1_500),
			dose,
			new ItemEntry(ItemID.DRAGON_ARROW, 3, 1_000),
			ItemEntry.charges(ItemID.SCYTHE_OF_VITUR, 2, ItemID.BLOODRUNE, 200, 1));
		assertEquals(Arrays.asList(ItemID.ANGLERFISH, ItemID._4DOSEPOTIONOFSARADOMIN),
			SupplyRecorder.eaten(used, id -> id == ItemID.ANGLERFISH));
	}
}
