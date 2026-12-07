package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.BossRegistry;
import com.bosstriptracker.boss.FracturedArchiveBoss;
import com.bosstriptracker.boss.MaggotKingBoss;
import com.bosstriptracker.boss.TheatreOfBloodBoss;
import com.bosstriptracker.boss.VorkathBoss;
import com.bosstriptracker.model.CollectionLogSnapshot;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripEndReason;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class LogForecastViewTest
{
	private static final long HOUR = 3_600_000L;
	private static final long T0 = 1_796_040_000_000L;

	private final BossRegistry registry = BossRegistry.standard();

	@Test
	public void oneMissingDropIsAGeometricWait()
	{
		BossDefinition vorkath = registry.byId(VorkathBoss.ID);
		// Everything but the necklace (1 in 1,000)
		LogForecastView view = LogForecastView.of(vorkath, Collections.emptyList(), id -> id != ItemID.DRAGONBONE_NECKLACE,
			null, id -> "Item " + id);
		LogForecastView.Forecast forecast = view.getUniques();
		assertEquals(1, forecast.getMissing().size());
		assertEquals(ItemID.DRAGONBONE_NECKLACE, forecast.getMissing().get(0).getItemId());
		assertEquals(1 / 1_000.0, forecast.getMissing().get(0).getChance(), 1e-12);
		// ln 2 / p and ln 10 / p, to the kill
		assertEquals(693, forecast.getMedianKills());
		assertEquals(2_302, forecast.getNinetyKills());
		assertEquals(Math.log(2) * 1_000, forecast.getMedianKills(), 1);
		assertTrue(LogForecastView.chanceDoneBy(new double[]{0.001}, 693) >= 0.5);
		assertTrue(LogForecastView.chanceDoneBy(new double[]{0.001}, 692) < 0.5);
		// The pet wasn't asked about with the uniques, and the whole log counts it; no page, so no extras
		assertEquals(forecast, view.getWholeLog());
		assertFalse(view.isPageRead());
		assertTrue(view.getUnrated().isEmpty());
		assertFalse(view.hasPace());
	}

	@Test
	public void vorkathsUniquesAgreeWithInclusionExclusion()
	{
		BossDefinition vorkath = registry.byId(VorkathBoss.ID);
		LogForecastView view = LogForecastView.of(vorkath, Collections.emptyList(), id -> false, null, id -> "Item " + id);
		assertEquals(3, view.getUniques().getMissing().size());
		// With the pet
		assertEquals(4, view.getWholeLog().getMissing().size());
		assertWithinOnePercent(view.getUniques());
		assertWithinOnePercent(view.getWholeLog());
		assertTrue(view.getWholeLog().getMedianKills() > view.getUniques().getMedianKills());
	}

	@Test
	public void theTheatresPurplesAgreeWithInclusionExclusion()
	{
		BossDefinition theatre = registry.byId(TheatreOfBloodBoss.ID);
		List<Trip> raids = new ArrayList<>();
		for (int i = 0; i < 12; i++)
		{
			Trip raid = trip("r" + i, T0 + i * HOUR, HOUR / 3, 1, 150_000);
			raid.getKills().get(0).setVariant(TheatreOfBloodBoss.NORMAL);
			raid.getKills().get(0).setPartySize(4);
			raids.add(raid);
		}
		LogForecastView view = LogForecastView.of(theatre, raids, id -> false, null, id -> "Item " + id);
		assertTrue(view.getUniques().getMissing().size() >= 7);
		double any = view.getUniques().getMissing().stream().mapToDouble(LogForecastView.Slot::getChance).sum();
		// A team of four's share of 1 in 9.1
		assertEquals(TheatreOfBloodBoss.NORMAL_TEAM_CHANCE / 4, any, 1e-9);
		assertWithinOnePercent(view.getUniques());
		assertTrue(view.isApproximate());

		// 12 raids in 4 hours at 150k each
		assertTrue(view.hasPace());
		assertEquals(3.0, view.getKillsPerHour(), 1e-9);
		assertEquals(150_000, view.getCostPerKill(), 1e-9);
		assertEquals(100, view.hours(300));
		assertEquals(45_000_000, view.cost(300));
	}

	@Test
	public void nothingMissingNeedsNothing()
	{
		LogForecastView view = LogForecastView.of(registry.byId(VorkathBoss.ID), Collections.emptyList(), id -> true, null,
			id -> "Item " + id);
		assertTrue(view.getUniques().getMissing().isEmpty());
		assertEquals(0, view.getUniques().getMedianKills());
		assertEquals(0, view.getUniques().getNinetyKills());
		assertTrue(view.getUniques().isPossible());
	}

	@Test
	public void thePagesEmptySlotsAddTheJarAndNameWhatHasNoRate()
	{
		BossDefinition vorkath = registry.byId(VorkathBoss.ID);
		CollectionLogSnapshot page = new CollectionLogSnapshot();
		page.setReadAt(T0);
		page.setMissing(Arrays.asList(ItemID.DRAGONFIRE_VISAGE, ItemID.JAR_OF_DECAY, ItemID.VORKATH_HEAD));
		List<Trip> before = Arrays.asList(trip("a", T0 - 2 * HOUR, HOUR, 5, 0));

		LogForecastView view = LogForecastView.of(vorkath, before, id -> id != ItemID.DRAGONFIRE_VISAGE, page, id -> "Item " + id);
		assertTrue(view.isPageRead());
		assertEquals(Arrays.asList(ItemID.DRAGONFIRE_VISAGE), ids(view.getUniques()));
		assertEquals(Arrays.asList(ItemID.DRAGONFIRE_VISAGE, ItemID.JAR_OF_DECAY), ids(view.getWholeLog()));
		assertEquals(Arrays.asList("Item " + ItemID.VORKATH_HEAD), view.getUnrated());
		// 5 kills: no pace yet
		assertFalse(view.hasPace());

		// A head and a jar looted on a trip since the page was read are no longer missing
		Trip since = trip("b", T0 + HOUR, HOUR, 5, 0);
		since.getKills().get(0).getLoot().add(new ItemEntry(ItemID.VORKATH_HEAD, 1, 0));
		since.getKills().get(1).getLoot().add(new ItemEntry(ItemID.JAR_OF_DECAY, 1, 0));
		view = LogForecastView.of(vorkath, Arrays.asList(before.get(0), since), id -> id != ItemID.DRAGONFIRE_VISAGE, page,
			id -> "Item " + id);
		assertEquals(Arrays.asList(ItemID.DRAGONFIRE_VISAGE), ids(view.getWholeLog()));
		assertTrue(view.getUnrated().isEmpty());
		assertTrue(view.hasPace());

		// A page read before its empty slots were kept: as with no page
		page.setMissing(null);
		view = LogForecastView.of(vorkath, before, id -> id != ItemID.DRAGONFIRE_VISAGE, page, id -> "Item " + id);
		assertFalse(view.isPageRead());
		assertEquals(Arrays.asList(ItemID.DRAGONFIRE_VISAGE), ids(view.getWholeLog()));
	}

	@Test
	public void killsThatCantDropItGiveNoForecast()
	{
		BossDefinition maggot = registry.byId(MaggotKingBoss.ID);
		Trip eggs = trip("eggs", T0, HOUR, 12, 0);
		eggs.getKills().forEach(kill -> kill.setChoice(MaggotKingBoss.EGGS.getKey()));
		LogForecastView view = LogForecastView.of(maggot, Arrays.asList(eggs), id -> false, null, id -> "Item " + id);
		assertEquals(2, view.getUniques().getMissing().size());
		assertEquals(0, view.getUniques().getMissing().get(0).getChance(), 0);
		assertFalse(view.getUniques().isPossible());
		assertEquals(0, view.getUniques().getMedianKills());

		// Half and half: each unique at half its rate
		for (int i = 0; i < 6; i++)
		{
			eggs.getKills().get(i).setChoice(MaggotKingBoss.STOMACH.getKey());
		}
		view = LogForecastView.of(maggot, Arrays.asList(eggs), id -> id == MaggotKingBoss.KISTEN, null, id -> "Item " + id);
		assertEquals(MaggotKingBoss.FANG_RATE / 2, view.getUniques().getMissing().get(0).getChance(), 1e-12);
		assertTrue(view.getUniques().isPossible());
	}

	@Test
	public void noForecastWithoutRates()
	{
		assertNull(LogForecastView.of(registry.byId(FracturedArchiveBoss.ID), Collections.emptyList(), id -> false, null,
			id -> "Item " + id));
	}

	@Test
	public void killsForATarget()
	{
		assertEquals(0, LogForecastView.killsFor(new double[0], 0.5));
		assertEquals(0, LogForecastView.killsFor(new double[]{0.1, 0}, 0.5));
		assertEquals(1, LogForecastView.killsFor(new double[]{1}, 0.9));
		assertEquals(1, LogForecastView.killsFor(new double[]{0.5}, 0.5));
		assertEquals(4, LogForecastView.killsFor(new double[]{0.5}, 0.9));
		// Too rare to count: capped, not looped on
		assertEquals(LogForecastView.MAX_KILLS, LogForecastView.killsFor(new double[]{1e-15}, 0.9));
	}

	/**
	 * The plugin takes each drop on its own; when they share one roll (at most one a kill) the exact answer is by
	 * inclusion and exclusion. The two must agree within 1%.
	 */
	private static void assertWithinOnePercent(LogForecastView.Forecast forecast)
	{
		double[] chances = forecast.getMissing().stream().mapToDouble(LogForecastView.Slot::getChance).toArray();
		assertEquals(exactKills(chances, 0.5), forecast.getMedianKills(), exactKills(chances, 0.5) * 0.01);
		assertEquals(exactKills(chances, 0.9), forecast.getNinetyKills(), exactKills(chances, 0.9) * 0.01);
	}

	private static int exactKills(double[] chances, double target)
	{
		int kills = 1;
		while (exactDoneBy(chances, kills) < target)
		{
			kills++;
		}
		return kills;
	}

	private static double exactDoneBy(double[] chances, int kills)
	{
		double done = 0;
		for (int subset = 0; subset < 1 << chances.length; subset++)
		{
			double none = 1;
			for (int i = 0; i < chances.length; i++)
			{
				if ((subset & 1 << i) != 0)
				{
					none -= chances[i];
				}
			}
			done += (Integer.bitCount(subset) % 2 == 0 ? 1 : -1) * Math.pow(none, kills);
		}
		return done;
	}

	private static List<Integer> ids(LogForecastView.Forecast forecast)
	{
		return forecast.getMissing().stream().map(LogForecastView.Slot::getItemId).collect(Collectors.toList());
	}

	private static Trip trip(String id, long startedAt, long activeMs, int kills, long supplies)
	{
		Trip trip = new Trip();
		trip.setId(id);
		trip.setStartedAt(startedAt);
		trip.setEndedAt(startedAt + activeMs);
		trip.setEndReason(TripEndReason.TELEPORT);
		trip.setActiveMs(activeMs);
		for (int i = 0; i < kills; i++)
		{
			Kill kill = new Kill();
			kill.setEndedAt(startedAt + activeMs * (i + 1) / kills);
			trip.getKills().add(kill);
		}
		if (supplies > 0)
		{
			trip.getSupplies().add(new ItemEntry(ItemID.SHARK, supplies, 1));
		}
		return trip;
	}
}
