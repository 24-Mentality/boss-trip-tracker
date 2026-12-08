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
import com.bosstriptracker.pricing.PriceBasis;
import com.bosstriptracker.pricing.PriceService;
import net.runelite.api.gameval.ItemID;
import org.junit.Before;
import org.junit.Test;

/**
 * The Value items at setting changes what the views show and nothing that is saved.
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
		public long alchPrice(int itemId)
		{
			return itemId == ItemID.DRAGON_PLATELEGS ? 162_000 : itemId == ItemID.VORKATH_HEAD ? 100 : 0;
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
	public void recordedIsTheSavedPrices()
	{
		TripView view = builder.trip(boss, closed);
		assertEquals(18_000 + 165_000 + 1_000, view.getLootValue());
		assertEquals(3_200, view.getSupplyCost());
		assertEquals(800, view.getDroppedCost());
		assertEquals(184_000 - 4_000, view.getNetProfit());
		assertSame(Valuation.RECORDED, builder.getValuation());
	}

	@Test
	public void todayRepricesLootAndCosts()
	{
		builder.setPriceBasis(PriceBasis.TODAY, 1);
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
	public void highAlchValuesLootAndLeavesCosts()
	{
		builder.setPriceBasis(PriceBasis.HIGH_ALCH, 0);
		TripView view = builder.trip(boss, closed);
		// Bones can't be alched; the legs and the head can; coins are coins
		assertEquals(162_000 + 100 + 1_000, view.getLootValue());
		assertEquals(3_200, view.getSupplyCost());
		assertEquals(800, view.getDroppedCost());
	}

	@Test
	public void lifetimeFollowsTheBasisCachedOrNot()
	{
		for (PriceBasis basis : new PriceBasis[]{PriceBasis.RECORDED, PriceBasis.TODAY, PriceBasis.HIGH_ALCH, PriceBasis.RECORDED})
		{
			// The history hasn't changed (same version): the basis alone must be enough to add it up again
			builder.setPriceBasis(basis, 0);
			LifetimeView cached = builder.lifetime(boss, history, null, null, false, NOW, open, 7);
			LifetimeView recount = builder.lifetime(boss, history, null, null, false, NOW);
			assertEquals(basis.name(), recount.getLootValue(), cached.getLootValue());
			assertEquals(basis.name(), recount.getSupplyCost(), cached.getSupplyCost());
			assertEquals(basis.name(), recount.getNetProfit(), cached.getNetProfit());
			long each = basis == PriceBasis.TODAY ? 185_000 : basis == PriceBasis.HIGH_ALCH ? 163_100 : 184_000;
			assertEquals(basis.name(), 2 * each, cached.getLootValue());
		}
	}

	@Test
	public void lifetimeSuppliesSayWhatAKillTakes()
	{
		LifetimeView view = builder.lifetime(boss, history, null, null, false, NOW);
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
		builder.setPriceBasis(PriceBasis.TODAY, 1);
		Valuation first = builder.getValuation();
		builder.setPriceBasis(PriceBasis.TODAY, 1);
		assertSame(first, builder.getValuation());
		// Ten minutes on: today's prices are read again
		builder.setPriceBasis(PriceBasis.TODAY, 2);
		assertNotSame(first, builder.getValuation());
	}

	@Test
	public void automaticIsHighAlchOnAnIronman()
	{
		assertEquals(PriceBasis.RECORDED, PriceBasis.AUTOMATIC.resolve(0));
		for (int ironman = 1; ironman <= 6; ironman++)
		{
			assertEquals(PriceBasis.HIGH_ALCH, PriceBasis.AUTOMATIC.resolve(ironman));
		}
		assertEquals(PriceBasis.TODAY, PriceBasis.TODAY.resolve(1));
		assertEquals(PriceBasis.RECORDED, PriceBasis.RECORDED.resolve(1));
		assertEquals(null, PriceBasis.RECORDED.note());
		assertEquals("Loot", PriceBasis.RECORDED.lootCaption());
		// A Wrapped card always says what its tracked loot is valued at: it sits beside loot at today's prices
		assertEquals("Tracked loot at the GE price when it dropped", PriceBasis.RECORDED.wrappedNote());
		assertEquals("Tracked loot at today's GE prices", PriceBasis.TODAY.wrappedNote());
		assertEquals("Tracked loot at its high alchemy value", PriceBasis.HIGH_ALCH.wrappedNote());
		assertEquals("Loot (alch)", PriceBasis.HIGH_ALCH.lootCaption());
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
