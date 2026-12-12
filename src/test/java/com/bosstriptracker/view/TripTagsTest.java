package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.MaggotKingBoss;
import com.bosstriptracker.model.BossHistory;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.persistence.Fixtures;
import com.bosstriptracker.persistence.HistoryCodec;
import com.bosstriptracker.pricing.PriceService;
import com.google.gson.Gson;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;

public class TripTagsTest
{
	private final BossDefinition maggot = new MaggotKingBoss();




	/**
	 * The Lifetime totals, records and charts follow the tag; luck still counts every kill.
	 */
	@Test
	public void lifetimeIgnoresTheTagAndOnlyHistorysMonthChartFollowsIt() throws Exception
	{
		BossHistory history = HistoryCodec.decode(new Gson(), Fixtures.historyV1()).getHistory().getBosses().get(MaggotKingBoss.ID);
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
		LifetimeView all = builder.lifetime(maggot, history, null, null, false, 1_790_030_000_000L);
		Trip first = history.getTrips().get(0);
		first.setTags(Collections.singletonList("fang hunt"));

		builder.setTagFilter("Fang Hunt");
		LifetimeView tagged = builder.lifetime(maggot, history, null, null, false, 1_790_030_000_000L);
		LifetimeView cached = builder.lifetime(maggot, history, null, null, false, 1_790_030_000_000L, null, 1);

		// The Lifetime tab has no tag filter: every trip, whatever History has chosen
		assertTrue(all.getTrips() > 1);
		assertEquals(all.getTrips(), tagged.getTrips());
		assertEquals(all.getKills(), tagged.getKills());
		assertEquals(all.getTrips(), cached.getTrips());
		assertEquals(all.getInsights().getRecords().size(), tagged.getInsights().getRecords().size());
		// History's month chart follows the tag: only the tagged trip's kills
		for (LifetimeView view : java.util.Arrays.asList(tagged, cached))
		{
			assertEquals(first.getKills().size(), view.getHistoryInsights().getMonths().stream().mapToInt(m -> m.getKills()).sum());
		}
		// Luck is the boss's, not the tag's
		assertEquals(all.getDryness().getKillsSinceUnique(), tagged.getDryness().getKillsSinceUnique());
		assertEquals(all.getDryness().getKillsSinceUnique(), cached.getDryness().getKillsSinceUnique());

		builder.setTagFilter(null);
		LifetimeView untagged = builder.lifetime(maggot, history, null, null, false, 1_790_030_000_000L, null, 1);
		assertEquals(all.getTrips(), untagged.getTrips());
		assertEquals(untagged.getInsights(), untagged.getHistoryInsights());
	}

	private static Trip trip(String id, List<String> tags, String variant, Integer partySize)
	{
		Trip trip = new Trip();
		trip.setId(id);
		trip.setStartedAt(1_000);
		trip.setEndedAt(2_000L);
		trip.setTags(tags);
		Kill kill = new Kill();
		kill.setVariant(variant);
		kill.setPartySize(partySize);
		trip.getKills().add(kill);
		return trip;
	}

	private static Trip open(Trip trip)
	{
		trip.setEndedAt(null);
		return trip;
	}
}
