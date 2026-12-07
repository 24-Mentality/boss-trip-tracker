package com.bosstriptracker.tracking;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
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
}
