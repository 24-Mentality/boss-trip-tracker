package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripMath;
import com.bosstriptracker.pricing.PriceService;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.TheatreOfBloodBoss;
import com.bosstriptracker.model.BossHistory;
import com.bosstriptracker.model.TripEndReason;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.function.IntPredicate;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class SplitsTest
{
	private static final int SCYTHE = ItemID.SCYTHE_OF_VITUR_UNCHARGED;
	private static final int RAPIER = ItemID.GHRAZI_RAPIER;
	private static final IntPredicate UNIQUES = Set.of(SCYTHE, RAPIER)::contains;

	@Test
	public void aTripThatIsntSplitIsLeftAlone()
	{
		Trip trip = raid(4);
		assertEquals(0, Splits.size(trip));
		assertNull(Splits.share(trip, UNIQUES, id -> 0));
		assertSame(trip, Splits.apply(trip, UNIQUES, id -> 0));
		// One person isn't a split either
		trip.setSplitSize(1);
		assertSame(trip, Splits.apply(trip, UNIQUES, id -> 0));
	}

	@Test
	public void yourOwnUniqueCountsForYourShare()
	{
		Trip trip = raid(4);
		trip.setSplitSize(4);
		trip.getKills().get(0).getLoot().add(new ItemEntry(RAPIER, 1, 40_000_000));

		Splits.Share share = Splits.share(trip, UNIQUES, id -> 0);
		assertEquals(4, share.getSize());
		assertEquals(0, share.getFromTeam());
		assertEquals(30_000_000, share.getGiven());

		Trip split = Splits.apply(trip, UNIQUES, id -> 0);
		// 200k of common loot as it dropped, and a quarter of the rapier
		assertEquals(200_000 + 10_000_000, TripMath.lootValue(split));
		// The saved trip keeps the rapier whole
		assertEquals(40_200_000, TripMath.lootValue(trip));
		assertEquals(40_000_000, trip.getKills().get(0).getLoot().get(1).getPriceEach());
	}

	@Test
	public void aTeammatesUniquePaysYouYourShare()
	{
		Trip trip = raid(4);
		trip.setSplitSize(4);
		assertTrue(Splits.addTeamDrop(trip, SCYTHE, 1_000_000_000));

		Splits.Share share = Splits.share(trip, UNIQUES, id -> 0);
		assertEquals(250_000_000, share.getFromTeam());
		assertEquals(0, share.getGiven());
		assertEquals(1, Splits.teamDrops(trip.getKills().get(0), id -> 0).size());

		Trip split = Splits.apply(trip, UNIQUES, id -> 0);
		assertEquals(250_200_000, TripMath.lootValue(split));
		// It arrives as coins, as a split is paid; the scythe is never listed as yours
		Kill kill = split.getKills().get(0);
		assertTrue(kill.getLoot().stream().noneMatch(entry -> entry.getItemId() == SCYTHE));
		assertEquals(250_000_000, kill.getLoot().get(kill.getLoot().size() - 1).getQuantity());
		assertEquals(ItemID.COINS, kill.getLoot().get(kill.getLoot().size() - 1).getItemId());
		// Not split: recorded, but worth nothing to you
		trip.setSplitSize(null);
		assertEquals(200_000, TripMath.lootValue(Splits.apply(trip, UNIQUES, id -> 0)));
	}

	@Test
	public void bothWaysAndASizeOtherThanTheTeams()
	{
		Trip trip = raid(4);
		// A team of four, but one of them isn't in the split
		trip.setSplitSize(3);
		trip.getKills().get(0).getLoot().add(new ItemEntry(RAPIER, 1, 30_000_000));
		Splits.addTeamDrop(trip, SCYTHE, 900_000_000);
		Splits.Share share = Splits.share(trip, UNIQUES, id -> 0);
		assertEquals(300_000_000, share.getFromTeam());
		assertEquals(20_000_000, share.getGiven());
		assertEquals(200_000 + 10_000_000 + 300_000_000, TripMath.lootValue(Splits.apply(trip, UNIQUES, id -> 0)));
		assertEquals(4, Splits.teamSize(trip));
		assertEquals(0, Splits.teamSize(new Trip()));
	}

	@Test
	public void olderTeamUniquesAreValuedNowAndNeverTwice()
	{
		Trip trip = raid(4);
		trip.setSplitSize(4);
		Kill kill = trip.getKills().get(0);
		// From before prices were kept: an item id only
		kill.getTeamUniques().add(RAPIER);
		assertEquals(10_000_000, Splits.share(trip, UNIQUES, id -> id == RAPIER ? 40_000_000 : 0).getFromTeam());

		// One recorded with its price is in both lists, and is one drop
		Splits.addTeamDrop(trip, SCYTHE, 800_000_000);
		assertEquals(Arrays.asList(RAPIER, SCYTHE), kill.getTeamUniques());
		Splits.Share share = Splits.share(trip, UNIQUES, id -> id == RAPIER ? 40_000_000 : 999);
		assertEquals(2, Splits.teamDrops(kill, id -> 0).size());
		assertEquals(210_000_000, share.getFromTeam());
	}

	@Test
	public void teammatesDropsCanBeTakenOffAgain()
	{
		Trip trip = raid(4);
		Kill kill = trip.getKills().get(0);
		kill.getTeamUniques().add(RAPIER);
		Splits.addTeamDrop(trip, SCYTHE, 800_000_000);
		Splits.addTeamDrop(trip, SCYTHE, 800_000_001);
		// Listed: the two scythes with their prices, then the rapier from the older list
		assertEquals(Arrays.asList(SCYTHE, SCYTHE, RAPIER), ids(kill));

		assertFalse(Splits.removeTeamDrop(trip, 3));
		assertFalse(Splits.removeTeamDrop(trip, -1));
		assertTrue(Splits.removeTeamDrop(trip, 1));
		assertEquals(Arrays.asList(SCYTHE, RAPIER), ids(kill));
		assertEquals(800_000_000, kill.getTeamDrops().get(0).getPriceEach());
		assertTrue(Splits.removeTeamDrop(trip, 1));
		assertEquals(Arrays.asList(SCYTHE), ids(kill));
		assertTrue(Splits.removeTeamDrop(trip, 0));
		assertTrue(ids(kill).isEmpty());
		// Nothing left: the field is gone from the file again
		assertNull(kill.getTeamDrops());
		assertFalse(new Gson().toJson(trip).contains("teamDrops"));
	}

	@Test
	public void aDropNeedsAKillAndThereIsALimit()
	{
		assertFalse(Splits.addTeamDrop(new Trip(), SCYTHE, 1));
		Trip trip = raid(4);
		assertFalse(Splits.addTeamDrop(trip, 0, 1));
		for (int i = 0; i < Splits.MAX_TEAM_DROPS; i++)
		{
			assertTrue(Splits.addTeamDrop(trip, SCYTHE, 1));
		}
		assertFalse(Splits.addTeamDrop(trip, SCYTHE, 1));
		// What is kept of a teammate's drop: an item, a quantity and a price. No name has anywhere to go
		String json = new Gson().toJson(trip.getKills().get(0).getTeamDrops().get(0));
		assertEquals("{\"itemId\":" + SCYTHE + ",\"quantity\":1,\"priceEach\":1,\"perDose\":false,\"pending\":false,"
			+ "\"chargeItemId\":0,\"chargesPerItem\":0,\"polishedFrom\":0}", json);
	}

	/**
	 * "Split team trips by default" splits a finished team trip between its team, up to the limit, and leaves alone a
	 * trip already split, a solo trip, and every trip while the setting is off.
	 */
	@Test
	public void theDefaultSettingSplitsTeamTripsOnly()
	{
		Trip team = raid(4);
		Splits.splitByDefault(team, false);
		assertNull(team.getSplitSize());
		Splits.splitByDefault(team, true);
		assertEquals(Integer.valueOf(4), team.getSplitSize());

		Trip already = raid(4);
		already.setSplitSize(2);
		Splits.splitByDefault(already, true);
		assertEquals(Integer.valueOf(2), already.getSplitSize());

		Trip solo = raid(1);
		Splits.splitByDefault(solo, true);
		assertNull(solo.getSplitSize());

		Trip huge = raid(Splits.MAX_SIZE + 20);
		Splits.splitByDefault(huge, true);
		assertEquals(Integer.valueOf(Splits.MAX_SIZE), huge.getSplitSize());
	}

	@Test
	public void theViewsShowTheSplitAndLuckIsUntouched()
	{
		BossDefinition theatre = new TheatreOfBloodBoss();
		ViewBuilder builder = new ViewBuilder(new PriceService(null)
		{
			@Override
			public long price(int itemId)
			{
				return 0;
			}

			@Override
			public String name(int itemId)
			{
				return "Item " + itemId;
			}

			@Override
			public boolean isFood(int itemId)
			{
				return false;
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
				return false;
			}
		});
		Trip trip = raid(4);
		trip.getKills().get(0).setVariant(TheatreOfBloodBoss.NORMAL);
		trip.getKills().get(0).getLoot().add(new ItemEntry(ItemID.GHRAZI_RAPIER, 1, 40_000_000));
		Splits.addTeamDrop(trip, ItemID.SCYTHE_OF_VITUR_UNCHARGED, 1_000_000_000);
		BossHistory history = new BossHistory();
		history.getTrips().add(trip);

		LifetimeView whole = builder.lifetime(theatre, history, null, null, trip.getEndedAt());
		assertEquals(40_200_000, whole.getLootValue());
		TripView unsplit = builder.trip(theatre, trip);
		assertEquals(0, unsplit.getSplitSize());
		assertEquals(4, unsplit.getTeamSize());
		assertEquals(Arrays.asList("Item " + ItemID.SCYTHE_OF_VITUR_UNCHARGED), unsplit.getTeamDrops());

		trip.setSplitSize(4);
		TripView view = builder.trip(theatre, trip);
		assertEquals(4, view.getSplitSize());
		assertEquals(250_000_000, view.getSplitFromTeam());
		assertEquals(30_000_000, view.getSplitGiven());
		assertEquals(200_000 + 10_000_000 + 250_000_000, view.getLootValue());

		LifetimeView split = builder.lifetime(theatre, history, null, null, trip.getEndedAt());
		assertEquals(260_200_000, split.getLootValue());
		// Luck is about what dropped for you: one purple received either way
		assertEquals(whole.getDryness().getUniquesReceived(), split.getDryness().getUniquesReceived());
		assertEquals(1, split.getDryness().getUniquesReceived());
		assertEquals(whole.getDryness().getExpectedUniques(), split.getDryness().getExpectedUniques(), 0);
	}

	private static java.util.List<Integer> ids(Kill kill)
	{
		java.util.List<Integer> ids = new ArrayList<>();
		for (ItemEntry drop : Splits.teamDrops(kill, id -> 0))
		{
			ids.add(drop.getItemId());
		}
		return ids;
	}

	/**
	 * A raid with 200k of common loot.
	 */
	private static Trip raid(int team)
	{
		Trip trip = new Trip();
		trip.setId("raid");
		trip.setStartedAt(1_796_040_000_000L);
		trip.setEndedAt(trip.getStartedAt() + 1_200_000);
		trip.setEndReason(TripEndReason.COMPLETED);
		trip.setActiveMs(1_200_000);
		Kill kill = new Kill();
		kill.setEndedAt(trip.getEndedAt());
		kill.setPartySize(team);
		kill.setLoot(new ArrayList<>(Collections.singletonList(new ItemEntry(ItemID.COINS, 200_000, 1))));
		trip.getKills().add(kill);
		return trip;
	}
}
