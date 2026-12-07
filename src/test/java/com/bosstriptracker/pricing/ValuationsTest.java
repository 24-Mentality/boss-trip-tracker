package com.bosstriptracker.pricing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import com.bosstriptracker.model.ChargeType;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripMath;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Valuation;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class ValuationsTest
{
	private final Prices prices = new Prices();

	@Test
	public void recordedIsTheSavedValue()
	{
		ItemEntry bones = new ItemEntry(ItemID.DRAGON_BONES_SUPERIOR, 2, 9_000);
		assertEquals(18_000, Valuation.RECORDED.loot(bones));
		assertEquals(18_000, Valuation.RECORDED.cost(bones));
	}

	@Test
	public void todayRepricesOrdinaryLinesAndKeepsWhatHasNoPrice()
	{
		prices.put(ItemID.DRAGON_BONES_SUPERIOR, 12_000);
		Valuation today = Valuations.today(prices);
		assertEquals(24_000, today.loot(new ItemEntry(ItemID.DRAGON_BONES_SUPERIOR, 2, 9_000)));
		assertEquals(24_000, today.cost(new ItemEntry(ItemID.DRAGON_BONES_SUPERIOR, 2, 9_000)));
		// Untradeable, or the price list isn't in yet: the recorded value stands
		assertEquals(500, today.loot(new ItemEntry(ItemID.VORKATH_HEAD, 1, 500)));

		ItemEntry pending = new ItemEntry(ItemID.DRAGON_BONES_SUPERIOR, 1, 9_000);
		pending.setPending(true);
		assertEquals(0, today.loot(pending));
	}

	@Test
	public void dosesAreAShareOfTheFullPotionToday()
	{
		prices.put(ItemID._4DOSEPRAYERRESTORE, 10_001);
		prices.doses.put(ItemID._4DOSEPRAYERRESTORE, 4);
		ItemEntry doses = new ItemEntry(ItemID._4DOSEPRAYERRESTORE, 6, 2_000);
		doses.setPerDose(true);
		// 6 doses of a potion that is 10,001 for 4
		assertEquals(15_002, Valuations.today(prices).cost(doses));
	}

	@Test
	public void chargesAreEverythingARechargeTakesToday()
	{
		prices.put(ItemID.VIAL_BLOOD, 100_000);
		prices.put(ItemID.BLOODRUNE, 250);
		ChargeType scythe = ChargeType.SCYTHE_OF_VITUR;
		ItemEntry charges = ItemEntry.charges(ItemID.SCYTHE_OF_VITUR, 50, scythe.getChargeItemId(), 120_000, 100);
		assertEquals(60_000, charges.totalValue());
		// Half of a vial and 200 blood runes
		assertEquals(75_000, Valuations.today(prices).cost(charges));

		// The page chosen in the settings is the one saved on the line, not the type's default
		prices.put(ItemID.WINT_BURNT_PAGE, 2_000);
		prices.put(ItemID.WINT_SEARING_PAGE, 40_000);
		ItemEntry tome = ItemEntry.charges(ItemID.TOME_OF_FIRE, 40, ItemID.WINT_BURNT_PAGE, 1_500, 20);
		assertEquals(4_000, Valuations.today(prices).cost(tome));

		// Nothing priced today: as recorded
		ItemEntry fury = ItemEntry.charges(ItemID.BLOOD_AMULET, 100, ItemID.BLOOD_SHARD, 9_000_000, 10_000);
		assertEquals(90_000, Valuations.today(prices).cost(fury));
	}

	@Test
	public void highAlchValuesLootOnly()
	{
		Valuation alch = Valuations.highAlch(id -> id == ItemID.DRAGON_PLATELEGS ? 162_000 : 0);
		assertEquals(324_000, alch.loot(new ItemEntry(ItemID.DRAGON_PLATELEGS, 2, 160_500)));
		assertEquals(0, alch.loot(new ItemEntry(ItemID.DRAGON_BONES_SUPERIOR, 2, 9_000)));
		assertEquals(18_000, alch.cost(new ItemEntry(ItemID.DRAGON_BONES_SUPERIOR, 2, 9_000)));
	}

	@Test
	public void aTripAddsUpUnderAValuation()
	{
		prices.put(ItemID.DRAGON_BONES_SUPERIOR, 12_000);
		prices.put(ItemID.SHARK, 900);
		Trip trip = new Trip();
		Kill kill = new Kill();
		kill.getLoot().add(new ItemEntry(ItemID.DRAGON_BONES_SUPERIOR, 2, 9_000));
		trip.getKills().add(kill);
		trip.getSupplies().add(new ItemEntry(ItemID.SHARK, 3, 800));
		trip.getDropped().add(new ItemEntry(ItemID.SHARK, 1, 800));

		assertEquals(TripMath.lootValue(trip), TripMath.lootValue(trip, Valuation.RECORDED));
		assertEquals(TripMath.totalCost(trip), TripMath.totalCost(trip, Valuation.RECORDED));
		assertEquals(TripMath.netProfit(trip), TripMath.netProfit(trip, Valuation.RECORDED));
		assertEquals(18_000 - 3_200, TripMath.netProfit(trip));

		Valuation today = Valuations.today(prices);
		assertEquals(24_000, TripMath.lootValue(trip, today));
		assertEquals(2_700, TripMath.supplyCost(trip, today));
		assertEquals(900, TripMath.droppedCost(trip, today));
		assertEquals(24_000 - 3_600, TripMath.netProfit(trip, today));
	}

	@Test
	public void repricedCopiesCarryTheValuationAndLeaveTheSavedTrip()
	{
		prices.put(ItemID.DRAGON_BONES_SUPERIOR, 12_000);
		prices.put(ItemID.VIAL_BLOOD, 100_000);
		prices.put(ItemID.BLOODRUNE, 250);
		Trip trip = new Trip();
		Kill kill = new Kill();
		kill.getLoot().add(new ItemEntry(ItemID.DRAGON_BONES_SUPERIOR, 2, 9_000));
		ItemEntry pending = new ItemEntry(ItemID.DRAGON_BONES_SUPERIOR, 1, 9_000);
		pending.setPending(true);
		kill.getLoot().add(pending);
		trip.getKills().add(kill);
		trip.getSupplies().add(ItemEntry.charges(ItemID.SCYTHE_OF_VITUR, 37, ChargeType.SCYTHE_OF_VITUR.getChargeItemId(), 120_000, 100));

		assertSame(trip, Valuations.reprice(trip, Valuation.RECORDED));
		assertSame(Collections.singletonList(trip).get(0), Valuations.reprice(Collections.singletonList(trip), Valuation.RECORDED).get(0));

		Valuation today = Valuations.today(prices);
		Trip valued = Valuations.reprice(trip, today);
		assertNotSame(trip, valued);
		// What adding the copy up plainly gives is what the valuation gives for the saved trip, to a coin a line
		assertEquals(TripMath.lootValue(trip, today), TripMath.lootValue(valued));
		assertEquals(TripMath.supplyCost(trip, today), TripMath.supplyCost(valued), 1);
		assertEquals(55_500, TripMath.supplyCost(trip, today));
		assertEquals(24_000, TripMath.lootValue(valued));
		assertEquals(9_000, valued.getKills().get(0).getLoot().get(1).getPriceEach());
		// The saved trip keeps its recorded prices
		assertEquals(9_000, trip.getKills().get(0).getLoot().get(0).getPriceEach());
		assertEquals(120_000, trip.getSupplies().get(0).getPriceEach());

		Valuation alch = Valuations.highAlch(id -> 5);
		kill.getLoot().add(new ItemEntry(ItemID.COINS, 300, 1));
		kill.getLoot().add(new ItemEntry(ItemID.PLATINUM, 2, 1_000));
		assertEquals(2 * 5 + 300 + 2_000, TripMath.lootValue(Valuations.reprice(trip, alch)));
		assertEquals(TripMath.supplyCost(trip), TripMath.supplyCost(Valuations.reprice(trip, alch)));
	}

	/**
	 * Prices for the items a test sets; everything else has none.
	 */
	private static final class Prices implements ItemInfo
	{
		final Map<Integer, Long> prices = new HashMap<>();
		final Map<Integer, Integer> doses = new HashMap<>();

		void put(int itemId, long price)
		{
			prices.put(itemId, price);
		}

		@Override
		public long price(int itemId)
		{
			return prices.getOrDefault(itemId, 0L);
		}

		@Override
		public boolean pricesLoaded()
		{
			return true;
		}

		@Override
		public String name(int itemId)
		{
			return "Item " + itemId;
		}

		@Override
		public PriceService.DoseInfo doseInfo(int itemId)
		{
			return doses.containsKey(itemId) ? new PriceService.DoseInfo("potion", doses.get(itemId)) : null;
		}

		@Override
		public PriceService.FullDose fullDose(String family, int seenItemId, int seenDoses)
		{
			return new PriceService.FullDose(seenItemId, seenDoses);
		}

		@Override
		public boolean isEquipable(int itemId)
		{
			return false;
		}

		@Override
		public boolean isStackable(int itemId)
		{
			return false;
		}

		@Override
		public boolean isFood(int itemId)
		{
			return false;
		}
	}
}
