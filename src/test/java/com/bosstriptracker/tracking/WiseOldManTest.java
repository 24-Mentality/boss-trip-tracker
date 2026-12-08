package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import com.bosstriptracker.view.HiscoreRanks;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.Test;

/**
 * Wise Old Man's answers, cut down to the fields read, in the shape its documentation gives for "Get Player Details"
 * and "Get Player Gains" (api v2). The numbers are made up.
 */
public class WiseOldManTest
{
	private static final Gson GSON = new Gson();

	private static JsonObject json(String text)
	{
		return GSON.fromJson(text, JsonObject.class);
	}

	@Test
	public void gainsGiveARankAtEachEndOfThePeriod()
	{
		HiscoreRanks ranks = WiseOldMan.parseGained(json("{\"startsAt\":\"2026-12-01T00:00:00.000Z\",\"endsAt\":\"2026-12-07T00:00:00.000Z\","
			+ "\"data\":{\"skills\":{},\"bosses\":{"
			+ "\"maggot_king\":{\"metric\":\"maggot_king\",\"ehb\":{\"gained\":1.2,\"start\":40.1,\"end\":41.3},"
			+ "\"rank\":{\"gained\":-296,\"start\":1500,\"end\":1204},\"kills\":{\"gained\":30,\"start\":1013,\"end\":1043}},"
			+ "\"zulrah\":{\"metric\":\"zulrah\",\"ehb\":{\"gained\":0,\"start\":0,\"end\":0},"
			+ "\"rank\":{\"gained\":0,\"start\":-1,\"end\":-1},\"kills\":{\"gained\":0,\"start\":-1,\"end\":-1}}},"
			+ "\"activities\":{},\"computed\":{}}}"));
		assertEquals(2, ranks.getBosses().size());
		HiscoreRanks.Boss boss = ranks.getBosses().get(0);
		assertEquals("maggot_king", boss.getMetric());
		assertEquals(1_043, boss.getKills());
		assertEquals(1_204, boss.getRank());
		assertEquals(30, boss.getKillsGained());
		assertEquals(1_500, boss.getRankBefore());
		assertEquals(296, boss.ranksGained());
		// Unranked throughout
		assertEquals(-1, ranks.getBosses().get(1).getRank());
		assertEquals(0, ranks.getBosses().get(1).ranksGained());
	}

	@Test
	public void theLatestSnapshotGivesTheRanksNow()
	{
		HiscoreRanks ranks = WiseOldMan.parseLatest(json("{\"id\":1,\"username\":\"example\",\"latestSnapshot\":{\"id\":2,"
			+ "\"data\":{\"skills\":{},\"bosses\":{"
			+ "\"vorkath\":{\"metric\":\"vorkath\",\"kills\":4342,\"rank\":80000,\"ehb\":130.5},"
			+ "\"nex\":{\"metric\":\"nex\",\"kills\":-1,\"rank\":-1,\"ehb\":0}}}}}"));
		assertEquals(2, ranks.getBosses().size());
		assertEquals("vorkath", ranks.best().getMetric());
		assertEquals(80_000, ranks.best().getRank());
		assertEquals(4_342, ranks.best().getKills());
		assertEquals(-1, ranks.best().getRankBefore());
	}

	/**
	 * An answer without what is read gives nothing rather than failing: an account the site has no snapshot of, an
	 * error message, an empty answer.
	 */
	@Test
	public void anAnswerWithoutRanksIsNothing()
	{
		assertNull(WiseOldMan.parseLatest(json("{\"id\":1,\"username\":\"example\",\"latestSnapshot\":null}")));
		assertNull(WiseOldMan.parseLatest(json("{\"message\":\"Player not found.\"}")));
		assertNull(WiseOldMan.parseLatest(null));
		assertNull(WiseOldMan.parseGained(json("{\"message\":\"Player not found.\"}")));
		assertNull(WiseOldMan.parseGained(json("{\"data\":{\"bosses\":null}}")));
		assertNull(WiseOldMan.parseGained(null));
		// A boss with a field missing is passed over
		HiscoreRanks ranks = WiseOldMan.parseGained(json("{\"data\":{\"bosses\":{\"nex\":{\"metric\":\"nex\"},"
			+ "\"vorkath\":\"?\"}}}"));
		assertEquals(0, ranks.getBosses().size());
	}
}
