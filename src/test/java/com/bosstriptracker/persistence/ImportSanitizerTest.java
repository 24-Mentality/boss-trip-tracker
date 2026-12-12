package com.bosstriptracker.persistence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.boss.MaggotKingBoss;
import com.bosstriptracker.boss.NexBoss;
import com.bosstriptracker.model.AccountHistory;
import com.bosstriptracker.model.BossHistory;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripMath;
import com.google.common.collect.ImmutableSet;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.Test;

public class ImportSanitizerTest
{
	private final Gson gson = new Gson();

	@Test
	public void onlyHistoriesAreAccepted()
	{
		assertTrue(ImportSanitizer.isHistory(gson.fromJson("{\"schemaVersion\": 1, \"trips\": []}", JsonObject.class)));
		assertTrue(ImportSanitizer.isHistory(gson.fromJson("{\"bosses\": {}}", JsonObject.class)));
		assertFalse(ImportSanitizer.isHistory(gson.fromJson("{\"name\": \"something else\"}", JsonObject.class)));
		assertFalse(ImportSanitizer.isHistory(null));
	}

	@Test
	public void invalidEntriesAreLeftOutAndNumbersClamped()
	{
		String json = "{\"schemaVersion\": 5, \"bosses\": {"
			+ "\"" + MaggotKingBoss.ID + "\": {\"trips\": ["
			// A trip whose kills are null, with a broken kill, item lines and a death
			+ "{\"id\": \"a\", \"startedAt\": 1000, \"endedAt\": 61000, \"activeMs\": 999999999, \"kills\": null,"
			+ " \"supplies\": [{\"itemId\": 13441, \"quantity\": 2, \"priceEach\": 1600}, {\"itemId\": 0, \"quantity\": 1},"
			+ " {\"itemId\": 13441, \"quantity\": -5}, null, {\"itemId\": 385, \"quantity\": 1, \"priceEach\": 99999999999}],"
			+ " \"deaths\": [{\"at\": 5, \"reclaimFee\": -10}, null]},"
			+ "{\"id\": \"b\", \"startedAt\": 1000, \"endedAt\": 2000, \"kills\": [null, {\"killCount\": -3, \"durationMs\": -1,"
			+ " \"partySize\": 500, \"loot\": null, \"teamUniques\": null}]},"
			// No id; ends before it starts
			+ "{\"startedAt\": 1000}, {\"id\": \"c\", \"startedAt\": 5000, \"endedAt\": 1000}, null],"
			+ " \"eggPops\": [null, {\"eggItemId\": 33665, \"at\": 7}]},"
			+ "\"some_future_boss\": {\"trips\": []}}}";
		AccountHistory history = HistoryCodec.decode(gson, json).getHistory();

		int leftOut = ImportSanitizer.sanitize(history, ImmutableSet.of(MaggotKingBoss.ID));

		// The unknown boss, 3 trips, 1 kill, 3 supply lines, 1 death and 1 egg pop
		assertEquals(10, leftOut);
		assertEquals(1, history.getBosses().size());
		BossHistory boss = history.getBosses().get(MaggotKingBoss.ID);
		assertEquals(2, boss.getTrips().size());
		assertEquals(1, boss.getEggPops().size());

		Trip a = boss.getTrips().get(0);
		assertTrue(a.getKills().isEmpty());
		assertEquals(60_000, a.getActiveMs());
		assertEquals(2, a.getSupplies().size());
		assertEquals(Integer.MAX_VALUE, a.getSupplies().get(1).getPriceEach());
		assertEquals(0, a.getDeaths().get(0).getReclaimFee());
		// Every total can be worked out without an error
		TripMath.netProfit(a);

		Kill kill = boss.getTrips().get(1).getKills().get(0);
		assertNull(kill.getKillCount());
		assertNull(kill.getDurationMs());
		assertNull(kill.getPartySize());
		assertTrue(kill.getLoot().isEmpty());
		assertTrue(kill.getTeamUniques().isEmpty());
	}

	/**
	 * Schema 8's fields from a file someone else wrote: tags are trimmed, shortened and limited, impossible weapon,
	 * carried and split values are dropped, and a goal that makes no sense is removed.
	 */
	@Test
	public void lostUniquesAreCleaned()
	{
		String json = "{\"schemaVersion\": 10, \"bosses\": {\"" + MaggotKingBoss.ID + "\": {"
			+ "\"pastLostUniques\": {\"28936\": 1, \"0\": 1, \"28939\": -2, \"28933\": 5000},"
			+ " \"trips\": [{\"id\": \"a\", \"startedAt\": 1000, \"endedAt\": 61000,"
			+ " \"kills\": [{\"at\": 2000, \"lostUniques\": [28936, null, -1, 0]}]}]}}}";
		AccountHistory history = HistoryCodec.decode(gson, json).getHistory();

		ImportSanitizer.sanitize(history, ImmutableSet.of(MaggotKingBoss.ID));

		BossHistory boss = history.getBosses().get(MaggotKingBoss.ID);
		assertEquals(java.util.Collections.singletonMap(28936, 1), boss.getPastLostUniques());
		assertEquals(java.util.Collections.singletonList(28936), boss.getTrips().get(0).getKills().get(0).getLostUniques());
	}

	@Test
	public void schema8FieldsAreCleaned()
	{
		String longTag = "abcdefghijklmnopqrstuvwxyz0123456789";
		String json = "{\"schemaVersion\": 8, \"profitGoal\": {\"targetGp\": 9999999999999999, \"itemId\": 4151, \"startedAt\": 5},"
			+ " \"bosses\": {\"" + MaggotKingBoss.ID + "\": {\"collectionLog\": {\"readAt\": 5, \"missing\": [31088, null, -4, 0]},"
			+ " \"trips\": ["
			+ "{\"id\": \"a\", \"startedAt\": 1000, \"endedAt\": 61000,"
			+ " \"tags\": [\"  learner  \", \"LEARNER\", null, \"\", \"<html>x\", \"" + longTag + "\","
			+ " \"3\", \"4\", \"5\", \"6\", \"7\", \"8\", \"9\", \"10\"],"
			+ " \"weaponHits\": {\"31113\": 40, \"0\": 5, \"-3\": 5, \"4151\": -2},"
			+ " \"carriedIn\": {\"13441\": 12, \"385\": 0, \"-1\": 3},"
			+ " \"splitSize\": 500,"
			+ " \"kills\": [{\"at\": 2000, \"teamDrops\": [{\"itemId\": 22486, \"quantity\": 1, \"priceEach\": 5}, {\"itemId\": 0, \"quantity\": 1}, null]},"
			+ " {\"at\": 3000, \"teamDrops\": [null]}],"
			+ " \"deaths\": [{\"at\": 5000, \"attemptSupplyCost\": -7}]},"
			+ "{\"id\": \"b\", \"startedAt\": 1000, \"endedAt\": 2000, \"tags\": [\" \"], \"weaponHits\": {\"0\": 1},"
			+ " \"carriedIn\": {}, \"splitSize\": 3}]}}}";
		AccountHistory history = HistoryCodec.decode(gson, json).getHistory();

		ImportSanitizer.sanitize(history, ImmutableSet.of(MaggotKingBoss.ID));

		assertEquals(ImportSanitizer.MAX_GOAL, history.getProfitGoal().getTargetGp());
		BossHistory boss = history.getBosses().get(MaggotKingBoss.ID);
		assertEquals(java.util.Collections.singletonList(31088), boss.getCollectionLog().getMissing());
		Trip a = boss.getTrips().get(0);
		assertEquals(ImportSanitizer.MAX_TAGS, a.getTags().size());
		assertEquals("learner", a.getTags().get(0));
		assertEquals("html x", a.getTags().get(1));
		assertEquals(longTag.substring(0, ImportSanitizer.MAX_TAG_LENGTH), a.getTags().get(2));
		assertEquals(java.util.Collections.singletonMap(31113, 40), a.getWeaponHits());
		assertEquals(java.util.Collections.singletonMap(13441, 12L), a.getCarriedIn());
		assertNull(a.getSplitSize());
		assertEquals(1, a.getKills().get(0).teamDrops().size());
		assertNull(a.getKills().get(1).getTeamDrops());
		assertEquals(Long.valueOf(0), a.getDeaths().get(0).getAttemptSupplyCost());
		Trip b = boss.getTrips().get(1);
		assertNull(b.getTags());
		assertNull(b.getWeaponHits());
		assertNull(b.getCarriedIn());
		assertEquals(Integer.valueOf(3), b.getSplitSize());

		history.getProfitGoal().setTargetGp(0);
		ImportSanitizer.sanitize(history, ImmutableSet.of(MaggotKingBoss.ID));
		assertNull(history.getProfitGoal());
	}

	@Test
	public void schema9FieldsAreCleaned()
	{
		String json = "{\"schemaVersion\": 9, \"bosses\": {\"" + NexBoss.ID + "\": {\"trips\": ["
			+ "{\"id\": \"a\", \"startedAt\": 1000, \"endedAt\": 61000, \"kills\": ["
			+ "{\"lootShare\": 0.32, \"mvp\": true}, {\"lootShare\": 0}, {\"lootShare\": 7.5, \"mvp\": false},"
			+ " {\"lootShare\": -1}, {\"lootShare\": 1}]}]}}}";
		AccountHistory history = HistoryCodec.decode(gson, json).getHistory();

		ImportSanitizer.sanitize(history, ImmutableSet.of(NexBoss.ID));

		java.util.List<com.bosstriptracker.model.Kill> kills = history.getBosses().get(NexBoss.ID).getTrips().get(0).getKills();
		assertEquals(0.32, kills.get(0).getLootShare(), 1e-12);
		assertEquals(Boolean.TRUE, kills.get(0).getMvp());
		assertNull(kills.get(1).getLootShare());
		assertNull(kills.get(2).getLootShare());
		assertEquals(Boolean.FALSE, kills.get(2).getMvp());
		assertNull(kills.get(3).getLootShare());
		assertEquals(1.0, kills.get(4).getLootShare(), 1e-12);
	}
}
