package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.model.DeathRecord;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripEndReason;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class InsightsTest
{
	private static final long HOUR = 3_600_000L;
	// 2026-11-30 12:00 UTC
	private static final long T0 = 1_796_040_000_000L;

	@Test
	public void recordsNameTheTripThatHoldsEach()
	{
		// a: 3 kills, 300k loot, 30k supplies, 1 hour. b: 5 kills, 250k loot, 20k supplies, half an hour (fastest kill).
		// c: 1 kill, 900k loot, 60k supplies, 5 minutes: too short for the GP/hr record
		Trip a = trip("a", T0, HOUR, 3, 100_000, 30_000, 120_000L);
		Trip b = trip("b", T0 + 2 * HOUR, HOUR / 2, 5, 50_000, 20_000, 90_000L);
		Trip c = trip("c", T0 + 4 * HOUR, HOUR / 12, 1, 900_000, 60_000, 100_000L);
		List<InsightsView.Record> records = Insights.records(Arrays.asList(a, b, c));

		assertEquals("c", record(records, InsightsView.RecordKind.MOST_PROFIT).getTripId());
		assertEquals(840_000, record(records, InsightsView.RecordKind.MOST_PROFIT).getValue());
		assertEquals("b", record(records, InsightsView.RecordKind.BEST_GP_HOUR).getTripId());
		assertEquals(460_000, record(records, InsightsView.RecordKind.BEST_GP_HOUR).getValue());
		assertEquals("b", record(records, InsightsView.RecordKind.CHEAPEST).getTripId());
		assertEquals(4_000, record(records, InsightsView.RecordKind.CHEAPEST).getValue());
		assertEquals("b", record(records, InsightsView.RecordKind.MOST_KILLS).getTripId());
		assertEquals("b", record(records, InsightsView.RecordKind.FASTEST).getTripId());
		assertEquals(90_000, record(records, InsightsView.RecordKind.FASTEST).getValue());
		// Nobody died: every kill is one run, ending on the last trip
		assertEquals(9, record(records, InsightsView.RecordKind.DEATHLESS).getValue());
		assertEquals("c", record(records, InsightsView.RecordKind.DEATHLESS).getTripId());
	}

	@Test
	public void tiesGoToTheEarlierTripAndNoKillTripsAreLeftOut()
	{
		Trip a = trip("a", T0, HOUR, 2, 100_000, 10_000, 100_000L);
		Trip b = trip("b", T0 + 2 * HOUR, HOUR, 2, 100_000, 10_000, 100_000L);
		// Supplies but no kill: cheapest and most profitable of nothing
		Trip none = trip("none", T0 + 3 * HOUR, HOUR, 0, 0, 500, null);
		Trip c = trip("c", T0 + 4 * HOUR, HOUR, 2, 100_000, 10_000, 100_000L);
		List<InsightsView.Record> records = Insights.records(Arrays.asList(a, b, none, c));
		for (InsightsView.RecordKind kind : new InsightsView.RecordKind[]{InsightsView.RecordKind.MOST_PROFIT,
			InsightsView.RecordKind.BEST_GP_HOUR, InsightsView.RecordKind.CHEAPEST, InsightsView.RecordKind.MOST_KILLS,
			InsightsView.RecordKind.FASTEST})
		{
			assertEquals(kind.name(), "a", record(records, kind).getTripId());
		}
	}

	@Test
	public void noRecordsUntilThreeTripsHaveAKillAndNoMostKillsForRaids()
	{
		Trip a = trip("a", T0, HOUR, 2, 100_000, 10_000, 100_000L);
		Trip b = trip("b", T0 + 2 * HOUR, HOUR, 1, 100_000, 10_000, 100_000L);
		assertTrue(Insights.records(Arrays.asList(a, b)).isEmpty());

		// One raid a trip
		List<InsightsView.Record> raids = Insights.records(Arrays.asList(
			trip("r1", T0, HOUR, 1, 1, 1, null), trip("r2", T0 + HOUR, HOUR, 1, 2, 1, null),
			trip("r3", T0 + 2 * HOUR, HOUR, 1, 3, 1, null)));
		assertNull(record(raids, InsightsView.RecordKind.MOST_KILLS));
		assertNull(record(raids, InsightsView.RecordKind.FASTEST));
		assertEquals("r3", record(raids, InsightsView.RecordKind.MOST_PROFIT).getTripId());
	}

	@Test
	public void aDeathEndsTheRunOfKills()
	{
		Trip a = trip("a", T0, HOUR, 4, 1, 1, null);
		// Dies after its second kill
		Trip b = trip("b", T0 + 2 * HOUR, HOUR, 3, 1, 1, null);
		death(b, b.getKills().get(1).getEndedAt() + 1_000, 60_000);
		Trip c = trip("c", T0 + 4 * HOUR, HOUR, 2, 1, 1, null);
		InsightsView.Record run = Insights.deathless(Arrays.asList(a, b, c));
		// a's four and b's first two
		assertEquals(6, run.getValue());
		assertEquals("b", run.getTripId());
	}

	@Test
	public void deathCostIsFeesAndTheAttemptsShareOfSupplies()
	{
		// An hour long, kills at 20, 40 and 60 minutes, 30k of supplies; a death at 50 minutes
		Trip trip = trip("a", T0, HOUR, 3, 100_000, 30_000, null);
		death(trip, T0 + 50 * 60_000L, 60_000);
		// From the kill at 40 minutes to the death: a sixth of the trip
		assertEquals(5_000, Insights.attemptSupplyCost(trip, 0));
		assertEquals(65_000, Insights.deathsCost(trip));

		// A second death two minutes after the first counts from the first
		death(trip, T0 + 52 * 60_000L, 0);
		assertEquals(1_000, Insights.attemptSupplyCost(trip, 1));

		InsightsView.DeathCosts costs = Insights.deathCosts(Arrays.asList(trip, trip("b", T0 + 2 * HOUR, HOUR, 1, 50_000, 0, null)));
		assertEquals(2, costs.getDeaths());
		assertEquals(60_000, costs.getFees());
		assertEquals(6_000, costs.getAttemptSupplies());
		assertEquals(66_000, costs.total());
		assertEquals(300_000 - 30_000 - 60_000 + 50_000, costs.getNetProfit());
		assertNull(Insights.deathCosts(Arrays.asList(trip("c", T0, HOUR, 1, 1, 1, null))));
		assertTrue(costs.isAttemptEstimated());
		assertTrue(Insights.attemptEstimated(trip));
	}

	/**
	 * A death recorded with what its attempt used (schema 8) shows that figure, and nothing is called an estimate
	 * unless a death without one is in the total.
	 */
	@Test
	public void aRecordedAttemptCostIsUsedAsItIs()
	{
		Trip trip = trip("a", T0, HOUR, 3, 100_000, 30_000, null);
		death(trip, T0 + 50 * 60_000L, 60_000);
		trip.getDeaths().get(0).setAttemptSupplyCost(7_777L);

		assertEquals(7_777, Insights.attemptSupplyCost(trip, 0));
		assertEquals(67_777, Insights.deathsCost(trip));
		assertFalse(Insights.attemptEstimated(trip));
		InsightsView.DeathCosts costs = Insights.deathCosts(Arrays.asList(trip));
		assertEquals(7_777, costs.getAttemptSupplies());
		assertFalse(costs.isAttemptEstimated());

		// One older death beside it: the total is partly an estimate again
		death(trip, T0 + 52 * 60_000L, 0);
		assertTrue(Insights.deathCosts(Arrays.asList(trip)).isAttemptEstimated());
	}

	@Test
	public void aDeathBeforeAnyKillCostsTheSuppliesUpToIt()
	{
		Trip trip = trip("a", T0, HOUR, 0, 0, 12_000, null);
		trip.setEndedAt(T0 + 10 * 60_000L);
		death(trip, T0 + 10 * 60_000L, 100_000);
		assertEquals(12_000, Insights.attemptSupplyCost(trip, 0));
	}

	@Test
	public void monthsAddUpKillsSuppliesAndNet()
	{
		// T0 is 30 November: the second trip ends on 1 December
		Trip november = trip("a", T0, HOUR, 4, 100_000, 40_000, null);
		Trip december = trip("b", T0 + 30 * HOUR, HOUR, 2, 50_000, 10_000, null);
		Trip decemberToo = trip("c", T0 + 40 * HOUR, HOUR, 3, 50_000, 5_000, null);
		Trip noKills = trip("d", T0 + 24 * 40 * HOUR, HOUR, 0, 0, 5_000, null);
		List<InsightsView.Month> months = Insights.months(Arrays.asList(november, december, decemberToo, noKills), ZoneOffset.UTC);
		assertEquals(2, months.size());
		assertEquals(YearMonth.of(2026, 11), months.get(0).getMonth());
		assertEquals(10_000, months.get(0).supplyPerKill());
		assertEquals(90_000, months.get(0).netPerKill());
		assertEquals(YearMonth.of(2026, 12), months.get(1).getMonth());
		assertEquals(5, months.get(1).getKills());
		assertEquals(3_000, months.get(1).supplyPerKill());
		assertEquals((250_000 - 15_000) / 5, months.get(1).netPerKill());
	}

	private static InsightsView.Record record(List<InsightsView.Record> records, InsightsView.RecordKind kind)
	{
		return records.stream().filter(r -> r.getKind() == kind).findFirst().orElse(null);
	}

	/**
	 * A finished trip with its kills spread evenly over its time, each with the same loot.
	 */
	static Trip trip(String id, long startedAt, long activeMs, int kills, long lootEach, long supplies, Long killMs)
	{
		Trip trip = new Trip();
		trip.setId(id);
		trip.setStartedAt(startedAt);
		trip.setEndedAt(startedAt + activeMs);
		trip.setEndReason(TripEndReason.TELEPORT);
		trip.setActiveMs(activeMs);
		for (int i = 1; i <= kills; i++)
		{
			Kill kill = new Kill();
			kill.setEndedAt(startedAt + activeMs * i / kills);
			kill.setDurationMs(killMs);
			kill.setLoot(new ArrayList<>(Arrays.asList(new ItemEntry(995, lootEach, 1))));
			trip.getKills().add(kill);
		}
		if (supplies > 0)
		{
			trip.getSupplies().add(new ItemEntry(385, supplies, 1));
		}
		return trip;
	}

	static void death(Trip trip, long at, long fee)
	{
		DeathRecord death = new DeathRecord();
		death.setAt(at);
		death.setReclaimFee(fee);
		trip.getDeaths().add(death);
	}
}
