package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.BossRegistry;
import com.bosstriptracker.boss.DoomOfMokhaiotlBoss;
import com.bosstriptracker.boss.FracturedArchiveBoss;
import com.bosstriptracker.boss.MaggotKingBoss;
import com.bosstriptracker.boss.TheatreOfBloodBoss;
import com.bosstriptracker.boss.VorkathBoss;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripEndReason;
import com.bosstriptracker.model.Valuation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntToLongFunction;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class OnRateViewTest
{
	private static final long HOUR = 3_600_000L;
	private static final long T0 = 1_796_040_000_000L;
	private static final int COMMON = ItemID.DRAGON_BONES_SUPERIOR;

	private final BossRegistry registry = BossRegistry.standard();

	@Test
	public void commonLootAsItWasAndTheDropsAtTheirRates()
	{
		BossDefinition vorkath = registry.byId(VorkathBoss.ID);
		// 4 trips of 10 kills and half an hour: 100k of bones a kill, 200k of supplies a trip
		List<Trip> trips = trips(4, 10, HOUR / 2, 100_000, 200_000);
		IntToLongFunction prices = id -> id == ItemID.DRAGONBONE_NECKLACE ? 2_000_000 : id == ItemID.SKELETAL_VISAGE ? 10_000_000
			: id == ItemID.DRAGONFIRE_VISAGE ? 5_000_000 : id == ItemID.JAR_OF_DECAY ? 3_000_000 : 0;

		OnRateView before = OnRateView.of(vorkath, trips, Valuation.RECORDED, prices);
		assertNull(before.getMissing());
		assertEquals(40, before.getUnits());
		assertEquals(100_000, before.getCommonPerKill());
		// 2m / 1,000 + 10m / 5,000 + 5m / 5,000 + 3m / 3,000; the pet is worth nothing
		assertEquals(6_000, before.getDropsPerKill());
		assertEquals(20_000, before.getCostPerKill());
		assertEquals(20.0, before.getKillsPerHour(), 1e-9);
		assertEquals(86_000 * 20, before.getOnRatePerHour());
		assertEquals(80_000 * 20, before.getActualPerHour());
		// Every kill paid the same: nothing to be unsure of
		assertEquals(before.getOnRatePerHour(), before.getLowPerHour());
		assertEquals(before.getOnRatePerHour(), before.getHighPerHour());
		assertFalse(before.isUntradeable());

		// A visage in the loot is luck: the actual figure moves, the on-rate one doesn't
		trips.get(0).getKills().get(0).getLoot().add(new ItemEntry(ItemID.SKELETAL_VISAGE, 1, 10_000_000));
		OnRateView after = OnRateView.of(vorkath, trips, Valuation.RECORDED, prices);
		assertEquals(before.getOnRatePerHour(), after.getOnRatePerHour());
		assertEquals(before.getCommonPerKill(), after.getCommonPerKill());
		assertEquals(before.getActualPerHour() + 10_000_000 / 2, after.getActualPerHour());
	}

	@Test
	public void theRangeWidensWithUnevenLoot()
	{
		BossDefinition vorkath = registry.byId(VorkathBoss.ID);
		List<Trip> trips = trips(4, 10, HOUR / 2, 100_000, 0);
		// Every other kill pays nothing
		for (Trip trip : trips)
		{
			for (int i = 0; i < trip.getKills().size(); i += 2)
			{
				trip.getKills().get(i).getLoot().clear();
			}
		}
		OnRateView view = OnRateView.of(vorkath, trips, Valuation.RECORDED, id -> 0);
		assertEquals(50_000, view.getCommonPerKill());
		// Standard error of 40 values of 0 or 100k: 50,637 / sqrt(40) = 8,006; 1.96 of them at 20 kills an hour
		double error = Math.sqrt(40 * 50_000.0 * 50_000.0 / 39 / 40);
		assertEquals(Math.round((50_000 - 1.96 * error) * 20), view.getLowPerHour());
		assertEquals(Math.round((50_000 + 1.96 * error) * 20), view.getHighPerHour());
		assertTrue(view.getLowPerHour() < view.getOnRatePerHour() && view.getOnRatePerHour() < view.getHighPerHour());
		// No drop has a price: they count as nothing, and the card says so
		assertTrue(view.isUntradeable());
		assertEquals(0, view.getDropsPerKill());
	}

	@Test
	public void nothingUntilThirtyKillsAndAnHour()
	{
		BossDefinition vorkath = registry.byId(VorkathBoss.ID);
		OnRateView few = OnRateView.of(vorkath, trips(1, 29, 2 * HOUR, 100_000, 0), Valuation.RECORDED, id -> 1);
		assertEquals(OnRateView.Missing.TOO_FEW, few.getMissing());
		assertEquals(29, few.getUnits());
		assertEquals(30, few.getUnitsNeeded());
		assertEquals(0, few.getOnRatePerHour());

		OnRateView quick = OnRateView.of(vorkath, trips(1, 40, HOUR - 1, 100_000, 0), Valuation.RECORDED, id -> 1);
		assertEquals(OnRateView.Missing.TOO_FEW, quick.getMissing());

		assertNull(OnRateView.of(vorkath, trips(1, 30, HOUR, 100_000, 0), Valuation.RECORDED, id -> 1).getMissing());

		// An open trip isn't counted
		List<Trip> open = trips(2, 15, HOUR, 100_000, 0);
		open.get(1).setEndedAt(null);
		assertEquals(15, OnRateView.of(vorkath, open, Valuation.RECORDED, id -> 1).getUnits());
	}

	@Test
	public void noFigureWithoutPublishedRates()
	{
		OnRateView view = OnRateView.of(registry.byId(FracturedArchiveBoss.ID), trips(20, 1, HOUR, 100_000, 0),
			Valuation.RECORDED, id -> 1);
		assertEquals(OnRateView.Missing.NO_RATES, view.getMissing());
	}

	@Test
	public void takeEggsKillsRollNoUniques()
	{
		BossDefinition maggot = registry.byId(MaggotKingBoss.ID);
		IntToLongFunction prices = id -> id == MaggotKingBoss.FANG ? 34_000_000 : id == MaggotKingBoss.KISTEN ? 52_000_000 : 0;
		List<Trip> stomach = trips(2, 20, HOUR, 10_000, 0);
		stomach.forEach(trip -> trip.getKills().forEach(kill -> kill.setChoice(MaggotKingBoss.STOMACH.getKey())));
		long all = OnRateView.of(maggot, stomach, Valuation.RECORDED, prices).getDropsPerKill();
		// 34m / 340 + 52m / 520, plus whatever the tertiaries are worth (nothing here)
		assertEquals(200_000, all);

		List<Trip> half = trips(2, 20, HOUR, 10_000, 0);
		for (Trip trip : half)
		{
			for (int i = 0; i < trip.getKills().size(); i++)
			{
				trip.getKills().get(i).setChoice((i % 2 == 0 ? MaggotKingBoss.STOMACH : MaggotKingBoss.EGGS).getKey());
			}
		}
		assertEquals(100_000, OnRateView.of(maggot, half, Valuation.RECORDED, prices).getDropsPerKill());
	}

	@Test
	public void aTeamSharesTheDropsAndRaidsNeedTen()
	{
		BossDefinition theatre = registry.byId(TheatreOfBloodBoss.ID);
		IntToLongFunction prices = id -> 19_000_000;
		long duo = OnRateView.of(theatre, raids(10, 2), Valuation.RECORDED, prices).getDropsPerKill();
		long four = OnRateView.of(theatre, raids(10, 4), Valuation.RECORDED, prices).getDropsPerKill();
		assertTrue(duo > 0);
		assertEquals(duo / 2.0, four, 2);
		assertEquals(OnRateView.Missing.TOO_FEW, OnRateView.of(theatre, raids(9, 4), Valuation.RECORDED, prices).getMissing());
		assertEquals(10, OnRateView.of(theatre, raids(9, 4), Valuation.RECORDED, prices).getUnitsNeeded());

		// The last 100 kills set the chance: 100 duo raids after 50 in a four give the duo figure
		List<Trip> mixed = new ArrayList<>(raids(50, 4));
		mixed.addAll(raids(100, 2));
		assertEquals(duo, OnRateView.of(theatre, mixed, Valuation.RECORDED, prices).getDropsPerKill());
	}

	@Test
	public void aRunThatEndsInAClaimCountsByRun()
	{
		BossDefinition doom = registry.byId(DoomOfMokhaiotlBoss.ID);
		assertTrue(doom.isLootEventEndsTrip());
		// 10 runs of 7 delves, the claim's loot on the last
		List<Trip> runs = new ArrayList<>();
		for (int i = 0; i < 10; i++)
		{
			Trip run = trips(1, 7, HOUR / 4, 0, 50_000).get(0);
			run.setId("run" + i);
			run.getKills().get(6).getLoot().add(new ItemEntry(ItemID.DEATHRUNE, 700_000 + i * 70_000L, 1));
			runs.add(run);
		}
		OnRateView view = OnRateView.of(doom, runs, Valuation.RECORDED, id -> 0);
		assertNull(view.getMissing());
		assertEquals(10, view.getUnits());
		assertEquals(10, view.getUnitsNeeded());
		// (700k + ... + 1,330k) / 70 delves
		assertEquals(145_000, view.getCommonPerKill());
		// The spread is between runs (30,277 a delve over 10 runs), not between a run's six empty delves and its last
		double error = OnRateView.ratioError(Arrays.asList(new double[]{700_000, 7}, new double[]{1_330_000, 7}), 145_000, 14);
		assertEquals(45_000, error, 1e-6);
		assertTrue(view.getHighPerHour() - view.getLowPerHour() < 2 * 1.96 * 40_000 * view.getKillsPerHour());
	}

	@Test
	public void errorsOfAMean()
	{
		assertEquals(0, OnRateView.meanError(Arrays.asList(5.0), 5), 0);
		// 1, 2, 3: variance 1, over 3 values
		assertEquals(Math.sqrt(1 / 3.0), OnRateView.meanError(Arrays.asList(1.0, 2.0, 3.0), 2), 1e-12);
		assertEquals(0, OnRateView.ratioError(Arrays.asList(new double[]{10, 2}), 5, 2), 0);
		// Trips that pay exactly the same per kill, whatever their length
		assertEquals(0, OnRateView.ratioError(Arrays.asList(new double[]{10, 2}, new double[]{30, 6}), 5, 8), 1e-12);
	}

	private static List<Trip> trips(int count, int kills, long activeMs, long lootEach, long supplies)
	{
		List<Trip> trips = new ArrayList<>();
		for (int t = 0; t < count; t++)
		{
			long startedAt = T0 + t * 3 * HOUR;
			Trip trip = new Trip();
			trip.setId("t" + t);
			trip.setStartedAt(startedAt);
			trip.setEndedAt(startedAt + activeMs);
			trip.setEndReason(TripEndReason.TELEPORT);
			trip.setActiveMs(activeMs);
			for (int i = 1; i <= kills; i++)
			{
				Kill kill = new Kill();
				kill.setEndedAt(startedAt + activeMs * i / kills);
				kill.setLoot(new ArrayList<>());
				if (lootEach > 0)
				{
					kill.getLoot().add(new ItemEntry(COMMON, 1, lootEach));
				}
				trip.getKills().add(kill);
			}
			if (supplies > 0)
			{
				trip.getSupplies().add(new ItemEntry(ItemID.SHARK, supplies, 1));
			}
			trips.add(trip);
		}
		return trips;
	}

	private static List<Trip> raids(int count, int teamSize)
	{
		List<Trip> raids = trips(count, 1, HOUR / 3, 200_000, 0);
		for (Trip raid : raids)
		{
			raid.getKills().get(0).setVariant(TheatreOfBloodBoss.NORMAL);
			raid.getKills().get(0).setPartySize(teamSize);
		}
		return raids;
	}
}
