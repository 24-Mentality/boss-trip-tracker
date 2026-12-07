package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import com.bosstriptracker.model.DeathRecord;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import org.junit.Test;

public class AttemptCostTest
{
	private final AttemptCost attempts = new AttemptCost();

	@Test
	public void aDeathCostsWhatWasUsedSinceTheLastKill()
	{
		Trip trip = trip("a");
		use(trip, 5_000);
		attempts.tick(trip, 1);
		use(trip, 20_000);
		trip.getKills().add(new Kill());
		attempts.tick(trip, 50);
		use(trip, 7_000);
		attempts.tick(trip, 60);
		DeathRecord death = die(trip);
		// Eaten in the tick of the death, and that tick's charges, counted a tick later
		use(trip, 1_000);
		attempts.tick(trip, 70);
		assertNull(death.getAttemptSupplyCost());
		use(trip, 500);
		attempts.tick(trip, 71);

		assertEquals(Long.valueOf(8_500), death.getAttemptSupplyCost());

		// The next attempt starts from there
		use(trip, 3_000);
		attempts.tick(trip, 90);
		DeathRecord second = die(trip);
		attempts.tick(trip, 100);
		attempts.tick(trip, 101);
		assertEquals(Long.valueOf(3_000), second.getAttemptSupplyCost());
		assertEquals(Long.valueOf(8_500), death.getAttemptSupplyCost());
	}

	@Test
	public void aTripWithoutAKillCostsEverythingUsed()
	{
		Trip trip = trip("a");
		// Used in the minute before the trip, already on it when it's first seen
		use(trip, 4_000);
		attempts.tick(trip, 1);
		use(trip, 6_000);
		DeathRecord death = die(trip);
		attempts.tick(trip, 2);
		// The trip ends where you died (the Doom of Mokhaiotl), in the same tick
		attempts.finish(trip);

		assertEquals(Long.valueOf(10_000), death.getAttemptSupplyCost());
	}

	@Test
	public void aTripPickedUpAgainHasNoFigureUntilItsNextKill()
	{
		Trip trip = trip("a");
		use(trip, 50_000);
		trip.getKills().add(new Kill());
		// First seen with a kill on it: the client was closed mid-trip
		attempts.tick(trip, 1);
		use(trip, 2_000);
		DeathRecord death = die(trip);
		attempts.tick(trip, 5);
		attempts.tick(trip, 6);
		assertNull(death.getAttemptSupplyCost());

		// From that death on, the attempts are known again
		use(trip, 9_000);
		DeathRecord second = die(trip);
		attempts.tick(trip, 20);
		attempts.tick(trip, 21);
		assertEquals(Long.valueOf(9_000), second.getAttemptSupplyCost());
	}

	@Test
	public void anotherTripStartsAgain()
	{
		Trip first = trip("a");
		attempts.tick(first, 1);
		use(first, 5_000);
		attempts.finish(first);
		Trip second = trip("b");
		attempts.tick(second, 10);
		use(second, 1_200);
		DeathRecord death = die(second);
		attempts.tick(second, 11);
		attempts.tick(second, 12);

		assertEquals(Long.valueOf(1_200), death.getAttemptSupplyCost());
		// No trip: nothing to do, and nothing breaks
		attempts.tick(null, 13);
		attempts.finish(null);
	}

	private static Trip trip(String id)
	{
		Trip trip = new Trip();
		trip.setId(id);
		trip.setStartedAt(1_000);
		return trip;
	}

	private static void use(Trip trip, long value)
	{
		// A line of its own each time: lines of one item are merged at an averaged price
		trip.getSupplies().add(new ItemEntry(385 + trip.getSupplies().size(), 1, value));
	}

	private static DeathRecord die(Trip trip)
	{
		DeathRecord death = new DeathRecord();
		death.setAt(2_000);
		trip.getDeaths().add(death);
		return death;
	}
}
