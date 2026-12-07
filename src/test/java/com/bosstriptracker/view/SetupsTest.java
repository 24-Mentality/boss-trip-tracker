package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.VorkathBoss;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripEndReason;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.game.ItemVariationMapping;
import org.junit.Test;

public class SetupsTest
{
	private static final int AYAK = 1;
	private static final int MAUL = 2;
	private static final int BOW = 3;
	private static final int SCYTHE = 10;
	private static final int SCYTHE_UNCHARGED = 11;
	private static final int SHADOW = 20;
	private static final long HOUR = 3_600_000L;

	private final Setups setups = new Setups(id -> id == SCYTHE_UNCHARGED ? SCYTHE : id, id ->
	{
		switch (id)
		{
			case AYAK:
				return "Eye of Ayak";
			case MAUL:
				return "Elder maul";
			case BOW:
				return "Webweaver bow";
			case SCYTHE:
				return "Scythe of vitur";
			case SHADOW:
				return "Tumeken's shadow";
			default:
				return "Item " + id;
		}
	});

	@Test
	public void aSetupIsTheWeaponsWithARealShareOfTheHits()
	{
		// 212 + 96 + 4: the bow's four hits are a special attack, not a setup
		assertEquals("Elder maul + Eye of Ayak", setups.name(trip("a", 1, AYAK, 212, MAUL, 96, BOW, 4)));
		// The same weapons the other way round read the same
		assertEquals("Elder maul + Eye of Ayak", setups.name(trip("b", 1, MAUL, 200, AYAK, 100)));
		assertEquals("Scythe of vitur + Tumeken's shadow", setups.name(trip("c", 1, SCYTHE, 310, SHADOW, 135, BOW, 5)));
		// Exactly 15% counts; just under doesn't
		assertEquals("Elder maul + Eye of Ayak", setups.name(trip("d", 1, AYAK, 85, MAUL, 15)));
		assertEquals("Eye of Ayak", setups.name(trip("e", 1, AYAK, 86, MAUL, 14)));
	}

	@Test
	public void versionsOfOneWeaponAreOneWeapon()
	{
		// The scythe ran dry halfway: still the scythe
		assertEquals("Scythe of vitur", setups.name(trip("a", 1, SCYTHE, 60, SCYTHE_UNCHARGED, 40)));
		// 10% + 10% of one weapon is 20% of it
		assertEquals("Eye of Ayak + Scythe of vitur", setups.name(trip("b", 1, AYAK, 80, SCYTHE, 10, SCYTHE_UNCHARGED, 10)));
		// RuneLite's own table, which the plugin uses: the uncharged scythe and the charged one
		assertEquals(ItemVariationMapping.map(ItemID.SCYTHE_OF_VITUR), ItemVariationMapping.map(ItemID.SCYTHE_OF_VITUR_UNCHARGED));
	}

	@Test
	public void noWeaponsRecordedIsNoSetup()
	{
		assertNull(setups.name(trip("old", 1)));
		Trip empty = trip("empty", 1);
		empty.setWeaponHits(new LinkedHashMap<>());
		assertNull(setups.name(empty));
		// Eight weapons with an eighth each: the most used stands for the trip
		assertEquals("Item 101", setups.name(trip("many", 1, 101, 13, 102, 12, 103, 12, 104, 12, 105, 12, 106, 12, 107, 12, 108, 12)));
	}

	@Test
	public void setupsWithEnoughTripsAreComparedBestFirst()
	{
		List<Trip> trips = new ArrayList<>();
		for (int i = 0; i < 5; i++)
		{
			// 5 trips of 4 kills an hour, 400k loot and 40k supplies each
			trips.add(valued(trip("ayak" + i, 4, AYAK, 100, MAUL, 50), 100_000, 40_000));
		}
		// One trip, but 30 kills: 3m of loot in the hour
		trips.add(valued(trip("scythe", 30, SCYTHE, 100), 100_000, 600_000));
		// Two trips of a setup tried twice
		trips.add(valued(trip("bow1", 2, BOW, 10), 100_000, 0));
		trips.add(valued(trip("bow2", 2, BOW, 10), 100_000, 0));
		// And one from before weapons were recorded
		trips.add(valued(trip("old", 3), 100_000, 30_000));

		List<Setups.Row> rows = setups.compare(trips);
		assertEquals(Arrays.asList("Scythe of vitur", "Elder maul + Eye of Ayak", Setups.OTHER, Setups.UNKNOWN),
			rows.stream().map(Setups.Row::getName).collect(Collectors.toList()));
		Setups.Row scythe = rows.get(0);
		assertTrue(scythe.isNamed());
		assertEquals(1, scythe.getTrips());
		assertEquals(30, scythe.getKills());
		assertEquals(2_400_000, scythe.getNetPerHour());
		assertEquals(30.0, scythe.getKillsPerHour(), 1e-9);
		assertEquals(20_000, scythe.getCostPerKill());
		Setups.Row ayak = rows.get(1);
		assertEquals(5, ayak.getTrips());
		assertEquals(360_000, ayak.getNetPerHour());
		assertEquals(4.0, ayak.getKillsPerHour(), 1e-9);
		assertEquals(10_000, ayak.getCostPerKill());
		assertFalse(rows.get(2).isNamed());
		assertEquals(2, rows.get(2).getTrips());
		assertEquals(1, rows.get(3).getTrips());
		assertEquals(3, rows.get(3).getKills());
	}

	@Test
	public void nothingToCompareIsNoCard()
	{
		List<Trip> one = new ArrayList<>();
		for (int i = 0; i < 6; i++)
		{
			one.add(valued(trip("t" + i, 4, AYAK, 100), 100_000, 0));
		}
		// One setup and nothing else
		assertTrue(setups.compare(one).isEmpty());
		// A second one without enough trips still gives something to hold the first against
		one.add(valued(trip("bow", 1, BOW, 10), 100_000, 0));
		assertEquals(2, setups.compare(one).size());
		// No setup with enough trips: nothing
		assertTrue(setups.compare(one.subList(4, 7)).isEmpty());
		assertTrue(setups.compare(new ArrayList<>()).isEmpty());
	}

	@Test
	public void theSetupIsATagOfItsOwn()
	{
		BossDefinition boss = new VorkathBoss();
		Trip ayak = trip("a", 1, AYAK, 100, MAUL, 50);
		Trip scythe = trip("s", 1, SCYTHE, 100);
		Trip old = trip("old", 1);
		assertEquals(Arrays.asList("Elder maul + Eye of Ayak"), TripTags.automatic(boss, ayak, setups));
		assertTrue(TripTags.automatic(boss, old, setups).isEmpty());
		// Without the helper, as before
		assertTrue(TripTags.automatic(boss, ayak).isEmpty());
		assertTrue(TripTags.matches(boss, ayak, "elder maul + eye of ayak", setups));
		assertFalse(TripTags.matches(boss, scythe, "Elder maul + Eye of Ayak", setups));
		assertFalse(TripTags.matches(boss, ayak, "Elder maul + Eye of Ayak"));

		List<TripTags.Count> tags = TripTags.inUse(boss, Arrays.asList(ayak, scythe, old, trip("a2", 1, AYAK, 9, MAUL, 9)), setups);
		assertEquals(Arrays.asList("Elder maul + Eye of Ayak", "Scythe of vitur"),
			tags.stream().map(TripTags.Count::getTag).collect(Collectors.toList()));
		assertEquals(2, tags.get(0).getTrips());
		assertTrue(tags.get(0).isAutomatic());
	}

	/**
	 * @param weaponHits weapon item id, hit ticks, ...
	 */
	private static Trip trip(String id, int kills, int... weaponHits)
	{
		Trip trip = new Trip();
		trip.setId(id);
		trip.setStartedAt(1_796_040_000_000L);
		trip.setEndedAt(trip.getStartedAt() + HOUR);
		trip.setEndReason(TripEndReason.TELEPORT);
		trip.setActiveMs(HOUR);
		for (int i = 0; i < kills; i++)
		{
			Kill kill = new Kill();
			kill.setEndedAt(trip.getStartedAt() + i);
			trip.getKills().add(kill);
		}
		if (weaponHits.length > 0)
		{
			Map<Integer, Integer> hits = new LinkedHashMap<>();
			for (int i = 0; i < weaponHits.length; i += 2)
			{
				hits.put(weaponHits[i], weaponHits[i + 1]);
			}
			trip.setWeaponHits(hits);
		}
		return trip;
	}

	private static Trip valued(Trip trip, long lootEach, long supplies)
	{
		for (Kill kill : trip.getKills())
		{
			kill.getLoot().add(new ItemEntry(ItemID.COINS, lootEach, 1));
		}
		if (supplies > 0)
		{
			trip.getSupplies().add(new ItemEntry(ItemID.SHARK, supplies, 1));
		}
		return trip;
	}
}
