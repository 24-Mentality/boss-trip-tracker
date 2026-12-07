package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripEndReason;
import com.bosstriptracker.pricing.ItemInfo;
import com.bosstriptracker.pricing.PriceService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.Test;

public class SuppliesPlanTest
{
	private static final int SHARK = 1;
	private static final int PRAYER_4 = 2;
	private static final int BOLT = 3;
	private static final int BLOWPIPE = 4;
	private static final int SCALE = 5;
	private static final int DART = 6;

	private final ItemInfo items = new PriceService(null)
	{
		@Override
		public String name(int itemId)
		{
			switch (itemId)
			{
				case SHARK:
					return "Shark";
				case PRAYER_4:
					return "Prayer potion(4)";
				case BOLT:
					return "Ruby dragon bolts (e)";
				case BLOWPIPE:
					return "Toxic blowpipe";
				default:
					return "Item " + itemId;
			}
		}

		@Override
		public DoseInfo doseInfo(int itemId)
		{
			return itemId == PRAYER_4 ? new DoseInfo("Prayer potion", 4) : null;
		}
	};

	@Test
	public void nothingUntilFiveTripsWithAKill()
	{
		List<Trip> trips = new ArrayList<>();
		for (int i = 0; i < 4; i++)
		{
			trips.add(trip("t" + i, 2, new ItemEntry(SHARK, 4, 1_000)));
		}
		// A trip with no kill, and one still open, don't count
		trips.add(trip("none", 0, new ItemEntry(SHARK, 9, 1_000)));
		Trip open = trip("open", 3, new ItemEntry(SHARK, 9, 1_000));
		open.setEndedAt(null);
		open.setEndReason(null);
		trips.add(open);
		assertNull(SuppliesPlan.of(trips, items));

		trips.add(trip("t4", 2, new ItemEntry(SHARK, 4, 1_000)));
		SuppliesPlan plan = SuppliesPlan.of(trips, items);
		assertEquals(5, plan.getTrips());
		assertEquals(2, plan.getTypicalKills());
		assertEquals(1, plan.getLines().size());
	}

	@Test
	public void aTypicalTripAndAHeavyOne()
	{
		// Sharks a kill over ten trips: 1, 1, 1, 1, 2, 2, 2, 3, 3, 5; one trip of those used none of the bolts
		long[] sharks = {5, 1, 3, 1, 2, 1, 2, 3, 1, 2};
		List<Trip> trips = new ArrayList<>();
		for (int i = 0; i < sharks.length; i++)
		{
			trips.add(trip("t" + i, 4, new ItemEntry(SHARK, sharks[i] * 4, 1_000),
				new ItemEntry(BOLT, i == 0 ? 0 : 10, 3_000)));
		}
		SuppliesPlan plan = SuppliesPlan.of(trips, items);
		assertEquals(Arrays.asList("Ruby dragon bolts (e)", "Shark"),
			plan.getLines().stream().map(SuppliesPlan.Line::getName).collect(Collectors.toList()));
		SuppliesPlan.Line shark = plan.getLines().get(1);
		// The median is the fifth of ten (2 a kill), nine in ten is the ninth (3 a kill)
		assertEquals(2.0, shark.getTypicalPerKill(), 1e-9);
		assertEquals(3.0, shark.getHeavyPerKill(), 1e-9);
		assertEquals(20, shark.typical(10));
		assertEquals(30, shark.heavy(10));
		// 2.5 bolts a kill on nine trips, none on one
		SuppliesPlan.Line bolts = plan.getLines().get(0);
		assertEquals(2.5, bolts.getTypicalPerKill(), 1e-9);
		assertEquals(3, bolts.typical(1));
		assertEquals(25, bolts.typical(10));
		assertNull(bolts.getBroughtHome());
	}

	@Test
	public void potionsAreWholePotionsRoundedUp()
	{
		List<Trip> trips = new ArrayList<>();
		for (int i = 0; i < 5; i++)
		{
			// 9 doses over 3 kills
			trips.add(trip("t" + i, 3, new ItemEntry(PRAYER_4, 9, 2_500, true, false, null, 0, 0, 0)));
		}
		SuppliesPlan.Line prayer = SuppliesPlan.of(trips, items).getLines().get(0);
		assertEquals(3.0, prayer.getTypicalPerKill(), 1e-9);
		assertEquals(4, prayer.getDosesEach());
		// 3 doses is one potion, 12 doses three, 15 doses four
		assertEquals(1, prayer.typical(1));
		assertEquals(3, prayer.typical(4));
		assertEquals(4, prayer.typical(5));
	}

	@Test
	public void roundingDoesNotAddOneToAWholeNumber()
	{
		List<Trip> trips = new ArrayList<>();
		for (int i = 0; i < 5; i++)
		{
			trips.add(trip("t" + i, 10, new ItemEntry(SHARK, 1, 1_000)));
		}
		SuppliesPlan.Line shark = SuppliesPlan.of(trips, items).getLines().get(0);
		// 0.1 a kill: 1 for 10 kills, 2 for 11
		assertEquals(1, shark.typical(10));
		assertEquals(2, shark.typical(11));
		assertEquals(1, shark.typical(1));
	}

	@Test
	public void aChargedItemsLinesCountTheSameAttacksOnce()
	{
		List<Trip> trips = new ArrayList<>();
		for (int i = 0; i < 5; i++)
		{
			trips.add(trip("t" + i, 2, ItemEntry.charges(BLOWPIPE, 60, SCALE, 200, 3), ItemEntry.charges(BLOWPIPE, 60, DART, 900, 25)));
		}
		SuppliesPlan plan = SuppliesPlan.of(trips, items);
		assertEquals(1, plan.getLines().size());
		SuppliesPlan.Line blowpipe = plan.getLines().get(0);
		assertTrue(blowpipe.isCharges());
		assertEquals(30.0, blowpipe.getHeavyPerKill(), 1e-9);
		assertEquals(300, blowpipe.heavy(10));
	}

	@Test
	public void whatCameBackUnused()
	{
		List<Trip> trips = new ArrayList<>();
		for (int i = 0; i < 6; i++)
		{
			Trip trip = trip("t" + i, 2, new ItemEntry(SHARK, i == 5 ? 0 : 6, 1_000),
				new ItemEntry(PRAYER_4, 8, 2_500, true, false, null, 0, 0, 0));
			if (i >= 2)
			{
				// Carried 10 sharks: 4 came back on three trips, all 10 on the trip that ate none. No potions recorded
				Map<Integer, Long> carried = new LinkedHashMap<>();
				carried.put(SHARK, 10L);
				trip.setCarriedIn(carried);
			}
			trips.add(trip);
		}
		SuppliesPlan plan = SuppliesPlan.of(trips, items);
		SuppliesPlan.Line shark = plan.getLines().stream().filter(line -> line.getItemId() == SHARK).findFirst().get();
		assertEquals((4 + 4 + 4 + 10) / 4.0, shark.getBroughtHome(), 1e-9);
		SuppliesPlan.Line prayer = plan.getLines().stream().filter(line -> line.getItemId() == PRAYER_4).findFirst().get();
		assertNull(prayer.getBroughtHome());
	}

	@Test
	public void theCostliestSuppliesFirstAndNoMoreThanFit()
	{
		List<Trip> trips = new ArrayList<>();
		for (int i = 0; i < 5; i++)
		{
			ItemEntry[] supplies = new ItemEntry[SuppliesPlan.MAX_LINES + 3];
			for (int item = 0; item < supplies.length; item++)
			{
				supplies[item] = new ItemEntry(100 + item, 2, 10 * (item + 1));
			}
			trips.add(trip("t" + i, 1, supplies));
		}
		SuppliesPlan plan = SuppliesPlan.of(trips, items);
		assertEquals(SuppliesPlan.MAX_LINES, plan.getLines().size());
		assertEquals(100 + SuppliesPlan.MAX_LINES + 2, plan.getLines().get(0).getItemId());
		assertFalse(plan.getLines().stream().anyMatch(line -> line.getItemId() == 100));
	}

	@Test
	public void percentiles()
	{
		double[] five = {1, 2, 3, 4, 5};
		assertEquals(3, SuppliesPlan.percentile(five, 0.5), 0);
		assertEquals(5, SuppliesPlan.percentile(five, 0.9), 0);
		double[] ten = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10};
		assertEquals(5, SuppliesPlan.percentile(ten, 0.5), 0);
		assertEquals(9, SuppliesPlan.percentile(ten, 0.9), 0);
		assertEquals(0, SuppliesPlan.percentile(new double[0], 0.5), 0);
	}

	private static Trip trip(String id, int kills, ItemEntry... supplies)
	{
		Trip trip = new Trip();
		trip.setId(id);
		trip.setStartedAt(1_796_040_000_000L);
		trip.setEndedAt(trip.getStartedAt() + 3_600_000L);
		trip.setEndReason(TripEndReason.TELEPORT);
		for (int i = 0; i < kills; i++)
		{
			trip.getKills().add(new Kill());
		}
		for (ItemEntry supply : supplies)
		{
			if (supply.getQuantity() > 0)
			{
				trip.getSupplies().add(supply);
			}
		}
		return trip;
	}
}
