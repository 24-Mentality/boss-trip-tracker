package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import com.bosstriptracker.boss.TheatreOfBloodBoss;
import com.google.common.collect.ImmutableMap;
import com.google.gson.Gson;
import com.bosstriptracker.model.AllTimeCounts;
import com.bosstriptracker.model.LootTrackerRecord;
import com.bosstriptracker.view.WrappedPeriod;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Collections;
import java.util.Map;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class AllTimeRecordsTest
{
	@Test
	public void parsesLootTrackerRecord()
	{
		// Same shape as RuneLite's saved loottracker drops_NPC_Maggot King value
		String json = "{\"type\":\"NPC\",\"name\":\"Maggot King\",\"kills\":2630,\"first\":1785447588633,"
			+ "\"last\":1790544734203,\"drops\":[2971,9801,33634,6,33631,5,450,5443]}";
		LootTrackerRecord record = new Gson().fromJson(json, LootTrackerRecord.class);
		AllTimeCounts snapshot = AllTimeRecords.snapshot(record, 2636);

		assertEquals(2630, snapshot.getLootKills());
		assertEquals(Integer.valueOf(2636), snapshot.getKillCount());
		assertEquals(6, snapshot.dropped(ItemID.ELDER_VENATOR_FANG));
		assertEquals(5, snapshot.dropped(ItemID.CRIMSON_KISTEN));
		assertEquals(0, snapshot.dropped(ItemID.MAGGOTKINGPET));
		assertEquals(1790544734203L, snapshot.getLastRecordedAt());
	}

	@Test
	public void onlyOneSnapshotWhollyInsideTheCardCanReplaceMixedHistory()
	{
		Gson gson = new Gson();
		LootTrackerRecord mixed = gson.fromJson("{\"kills\":928,\"first\":1,\"last\":1787638720000}", LootTrackerRecord.class);
		LootTrackerRecord august = gson.fromJson("{\"kills\":25,\"first\":1787632414000,\"last\":1787638720000}", LootTrackerRecord.class);
		LootTrackerRecord year = gson.fromJson("{\"kills\":30,\"first\":1787632414000,\"last\":1796680000000}", LootTrackerRecord.class);
		List<LootTrackerRecord> backups = List.of(august, year, august);
		assertSame(august, PvmRecords.select(mixed, backups, WrappedPeriod.month(YearMonth.of(2026, 8)), ZoneOffset.UTC));
		assertSame(year, PvmRecords.select(mixed, backups, WrappedPeriod.year(2026), ZoneOffset.UTC));
		assertSame(year, PvmRecords.select(year, List.of(august), WrappedPeriod.year(2026), ZoneOffset.UTC));
		assertSame(mixed, PvmRecords.select(mixed, backups, WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC));
	}

	@Test
	public void noRecordMeansNoAllTimeData()
	{
		assertNull(AllTimeRecords.snapshot(null, 100));
	}

	@Test
	public void combinesRecordsOfSeveralSources()
	{
		AllTimeCounts a = new AllTimeCounts(100, 110, 5, 50, Collections.singletonMap(ItemID.ELDER_VENATOR_FANG, 1));
		AllTimeCounts b = new AllTimeCounts(50, null, 3, 40, Collections.singletonMap(ItemID.ELDER_VENATOR_FANG, 2));
		AllTimeCounts both = AllTimeRecords.combine(a, b);

		assertEquals(150, both.getLootKills());
		assertEquals(Integer.valueOf(110), both.getKillCount());
		assertEquals(3, both.getFirstRecordedAt());
		// The newest save: tracked kills after it are the ones not in any record yet
		assertEquals(50, both.getLastRecordedAt());
		assertEquals(50, AllTimeRecords.combine(b, a).getLastRecordedAt());
		assertEquals(3, both.dropped(ItemID.ELDER_VENATOR_FANG));
		assertEquals(a, AllTimeRecords.combine(a, null));
		assertEquals(b, AllTimeRecords.combine(null, b));
	}

	@Test
	public void theatreRecordCountsNormalAndHardRaidsOnly()
	{
		// The Theatre of Blood record from the diagnostic raid: 7 raids with loot, one of them Entry Mode
		String json = "{\"type\":\"EVENT\",\"name\":\"Theatre of Blood\",\"kills\":7,\"first\":1,\"last\":2,"
			+ "\"drops\":[1127,3,449,140]}";
		AllTimeCounts record = AllTimeRecords.snapshot(new Gson().fromJson(json, LootTrackerRecord.class), null);
		AllTimeCounts byMode = AllTimeRecords.byMode(record, ImmutableMap.of("normal", 6, "hard", 0));

		assertEquals(6, byMode.getLootKills());
		assertEquals(Integer.valueOf(6), byMode.getKillCount());
		assertEquals(Integer.valueOf(6), byMode.getVariantKillCounts().get("normal"));
		assertEquals(3, byMode.dropped(ItemID.RUNE_PLATEBODY));
		// Without Chat Commands' counts, the record's own total stays
		assertEquals(7, AllTimeRecords.byMode(record, Collections.emptyMap()).getLootKills());
	}

	@Test
	public void theatreRecordShowsUnderAModeWhenItsTheOnlyOneWithRaids()
	{
		Map<String, Integer> normalOnly = ImmutableMap.of(TheatreOfBloodBoss.NORMAL, 6);
		assertEquals(normalOnly, AllTimeRecords.killCountsShown(TheatreOfBloodBoss.NORMAL, normalOnly));
		// Hard Mode's count saved as 0
		assertEquals(normalOnly, AllTimeRecords.killCountsShown(TheatreOfBloodBoss.NORMAL,
			ImmutableMap.of(TheatreOfBloodBoss.NORMAL, 6, TheatreOfBloodBoss.HARD, 0)));
		assertEquals(normalOnly, AllTimeRecords.killCountsShown(null, normalOnly));

		// With raids in both modes, one record can't be split
		assertNull(AllTimeRecords.killCountsShown(TheatreOfBloodBoss.NORMAL,
			ImmutableMap.of(TheatreOfBloodBoss.NORMAL, 6, TheatreOfBloodBoss.HARD, 2)));
		assertNull(AllTimeRecords.killCountsShown(TheatreOfBloodBoss.HARD, normalOnly));
	}

	/**
	 * The Doom of Mokhaiotl's record counts claims; in the plugin's units each is a 7-level run.
	 */
	@Test
	public void aRecordOfClaimsBecomesDelves()
	{
		AllTimeCounts claims = new AllTimeCounts(10, null, 5, 50, Collections.singletonMap(1, 2));
		AllTimeCounts delves = AllTimeRecords.inUnits(claims, 7);
		assertEquals(70, delves.getLootKills());
		assertNull(delves.getKillCount());
		assertEquals(2, delves.dropped(1));
		assertEquals(50, delves.getLastRecordedAt());
		assertSame(claims, AllTimeRecords.inUnits(claims, 1));
		assertNull(AllTimeRecords.inUnits(null, 7));
	}
}
