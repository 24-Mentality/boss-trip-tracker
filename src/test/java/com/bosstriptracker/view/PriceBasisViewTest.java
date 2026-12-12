package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.VorkathBoss;
import com.bosstriptracker.model.BossHistory;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripEndReason;
import com.bosstriptracker.model.Valuation;
import com.bosstriptracker.pricing.PriceService;
import net.runelite.api.gameval.ItemID;
import org.junit.Before;
import org.junit.Test;

/**
 * Loot and costs are shown at today's GE prices, and nothing saved is changed.
 */
public class PriceBasisViewTest
{
	private static final long NOW = 1_796_040_000_000L;
	private static final long HOUR = 3_600_000L;

	private final BossDefinition boss = new VorkathBoss();
	private final ViewBuilder builder = new ViewBuilder(new PriceService(null)
	{
		@Override
		public long price(int itemId)
		{
			// Bones have gone up since, sharks down; the head can't be traded
			return itemId == ItemID.DRAGON_BONES_SUPERIOR ? 12_000 : itemId == ItemID.SHARK ? 700
				: itemId == ItemID.DRAGON_PLATELEGS ? 160_000 : 0;
		}

		@Override
		public String name(int itemId)
		{
			return "Item " + itemId;
		}

		@Override
		public DoseInfo doseInfo(int itemId)
		{
			return null;
		}

		@Override
		public boolean isFood(int itemId)
		{
			return itemId == ItemID.SHARK;
		}

		@Override
		public int canonicalize(int itemId)
		{
			return itemId;
		}

		@Override
		public boolean isDrinkable(int itemId)
		{
			return false;
		}

		@Override
		public boolean isEquipable(int itemId)
		{
			return itemId == ItemID.DRAGON_PLATELEGS;
		}
	});
	private BossHistory history;
	private Trip closed;
	private Trip open;

	@Before
	public void trips()
	{
		// A finished trip: 2 bones at 9k, legs at 165k, a head, 1,000 coins; 4 sharks at 800 eaten, 1 left behind
		closed = trip("closed", NOW - 3 * HOUR, HOUR);
		closed.setEndedAt(NOW - 2 * HOUR);
		closed.setEndReason(TripEndReason.TELEPORT);
		open = trip("open", NOW - HOUR, HOUR / 2);
		history = new BossHistory();
		history.getTrips().add(closed);
		history.getTrips().add(open);
	}

	@Test
	public void todayRepricesLootAndCosts()
	{
		TripView view = builder.trip(boss, closed);
		// The head has no price today, so it keeps its recorded one (0); coins keep theirs
		assertEquals(24_000 + 160_000 + 1_000, view.getLootValue());
		assertEquals(2_800, view.getSupplyCost());
		assertEquals(700, view.getDroppedCost());
		assertEquals(185_000 - 3_500, view.getNetProfit());
		// The saved trip is as it was
		assertEquals(9_000, closed.getKills().get(0).getLoot().get(0).getPriceEach());
		assertEquals(800, closed.getSupplies().get(0).getPriceEach());
	}

	@Test
	public void lifetimeIsAtTodaysPricesCachedOrNot()
	{
		for (int epoch = 1; epoch <= 3; epoch++)
		{
			// The history hasn't changed (same version): new prices alone must be enough to add it up again
			builder.setPriceEpoch(epoch);
			LifetimeView cached = builder.lifetime(boss, history, null, null, NOW, open, 7);
			LifetimeView recount = builder.lifetime(boss, history, null, null, NOW);
			assertEquals(recount.getLootValue(), cached.getLootValue());
			assertEquals(recount.getSupplyCost(), cached.getSupplyCost());
			assertEquals(recount.getNetProfit(), cached.getNetProfit());
			assertEquals(2 * 185_000, cached.getLootValue());
		}
	}

	@Test
	public void lifetimeSuppliesSayWhatAKillTakes()
	{
		LifetimeView view = builder.lifetime(boss, history, null, null, NOW);
		// 8 sharks over 2 kills
		assertEquals("About 4.0 per kill", view.getSupplies().get(0).getNote());
		assertEquals(null, view.getLoot().get(0).getNote());

		ItemView charges = new ItemView(1, "Scythe", 2_500, 0, false, false, false, "Vial of blood", 100, null, "Approximate.");
		ItemView doses = new ItemView(2, "Prayer potion(4)", 3, 0, true, false, false, null, 0, null, null);
		java.util.List<ItemView> noted = ViewBuilder.perUnit(java.util.Arrays.asList(charges, doses), 20, new Words("raid", "raid"));
		assertEquals("Approximate. About 125 charges per raid.", noted.get(0).getNote());
		assertEquals("About 0.2 doses per raid", noted.get(1).getNote());
		assertEquals("Less than 0.1 doses per raid", ViewBuilder.perUnit(java.util.Arrays.asList(doses), 100, Words.KILLS).get(0).getNote()
			.replace("kill", "raid"));
		assertSame(noted, noted);
		assertEquals(java.util.Arrays.asList(doses), ViewBuilder.perUnit(java.util.Arrays.asList(doses), 0, Words.KILLS));
	}

	@Test
	public void theValuationOnlyChangesWhenItsValuesMay()
	{
		builder.setPriceEpoch(1);
		Valuation first = builder.getValuation();
		builder.setPriceEpoch(1);
		assertSame(first, builder.getValuation());
		// Ten minutes on, or the price list loaded: today's prices are read again
		builder.setPriceEpoch(2);
		assertNotSame(first, builder.getValuation());
	}

	private static Trip trip(String id, long startedAt, long activeMs)
	{
		Trip trip = new Trip();
		trip.setId(id);
		trip.setStartedAt(startedAt);
		trip.setActiveMs(activeMs);
		Kill kill = new Kill();
		kill.setEndedAt(startedAt + activeMs);
		kill.getLoot().add(new ItemEntry(ItemID.DRAGON_BONES_SUPERIOR, 2, 9_000));
		kill.getLoot().add(new ItemEntry(ItemID.DRAGON_PLATELEGS, 1, 165_000));
		kill.getLoot().add(new ItemEntry(ItemID.VORKATH_HEAD, 1, 0));
		kill.getLoot().add(new ItemEntry(ItemID.COINS, 1_000, 1));
		trip.getKills().add(kill);
		trip.getSupplies().add(new ItemEntry(ItemID.SHARK, 4, 800));
		trip.getDropped().add(new ItemEntry(ItemID.SHARK, 1, 800));
		return trip;
	}
}
