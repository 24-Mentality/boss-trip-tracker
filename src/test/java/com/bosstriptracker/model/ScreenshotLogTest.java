package com.bosstriptracker.model;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.junit.Test;

public class ScreenshotLogTest
{
	private static final Predicate<LocalDate> YEAR_2026 = day -> day.getYear() == 2026;

	private static ScreenshotLog log()
	{
		ScreenshotLog log = new ScreenshotLog();
		// Names as RuneLite's Screenshot plugin writes them (from a real screenshots folder)
		log.add("Boss Kills", "Vorkath(4342) 2026-12-07_13-05-22.png");
		log.add("Boss Kills", "Vorkath(4341) 2026-12-07_13-02-10.png");
		log.add("Boss Kills", "Vorkath(4,100) 2025-12-31_23-59-59.png");
		log.add("Boss Kills", "Duke Sucellus(1001) 2026-06-28_00-51-19.png");
		log.add("Boss Kills", "The Fractured Archive(4) 2026-12-11_20-48-00.png");
		log.add("Collection Log", "Collection log (Venator fang) 2026-07-08_18-00-24.png");
		log.add("Collection Log", "Collection log (Scythe of vitur (uncharged)) 2026-01-01_00-00-01.png");
		log.add("Collection Log", "Collection log (Goblin champion scroll) 2023-06-21_15-25-18 copy.png");
		log.add("Combat Achievements", "Combat task (Budget Setup) 2026-06-27_18-59-51.png");
		log.add("Pets", "Pet 2026-09-21_16-22-56.png");
		log.add("Pets", "Pet 2025-09-21_16-22-56.png");
		// Other players' deaths carry their names: never read
		log.add("Deaths", "Death PLAYER1 2026-07-01_10-00-00.png");
		log.add("Deaths", "Death 2026-07-01_10-00-00.png");
		log.add("Boss Kills", "Vorkath 2026-12-07_13-05-22.png");
		log.add("Valuable Drops", "Valuable drop Uncut onyx (2,139,981 coins) 2026-12-12_00-22-00.png");
		return log;
	}

	@Test
	public void readsKillsByBossWithTheirKillCounts()
	{
		Map<String, int[]> kills = log().killsIn(YEAR_2026);
		assertEquals(3, kills.size());
		assertArrayEquals(new int[]{2, 4341, 4342}, kills.get("Vorkath"));
		assertArrayEquals(new int[]{1, 1001, 1001}, kills.get("Duke Sucellus"));
		assertArrayEquals(new int[]{1, 4, 4}, kills.get("The Fractured Archive"));
		// A comma in the kill count, and the year before
		assertArrayEquals(new int[]{1, 4100, 4100}, log().killsIn(day -> day.getYear() == 2025).get("Vorkath"));
	}

	@Test
	public void readsLogSlotsTasksAndPetsByDay()
	{
		ScreenshotLog log = log();
		log.finish();
		// In time order, and the Venator fang with the boss kill screenshotted just before it
		assertEquals(Arrays.asList("Scythe of vitur (uncharged)", "Venator fang"),
			log.slotsIn(YEAR_2026).stream().map(ScreenshotLog.Slot::getItem).collect(Collectors.toList()));
		log.add("Boss Kills", "Maggot King(833) 2026-07-08_17-59-50.png");
		log.add("Collection Log", "Collection log (Elder venator fang) 2026-07-08_18-00-24.png");
		log.add("Collection Log", "Collection log (Beaver) 2026-07-08_19-00-00.png");
		log.finish();
		ScreenshotLog.Slot fang = log.slotsIn(day -> true).stream().filter(slot -> slot.getItem().equals("Elder venator fang"))
			.findFirst().get();
		assertEquals("Maggot King", fang.getBoss());
		assertEquals(Integer.valueOf(833), fang.getKc());
		// An hour after any kill: none
		assertEquals(null, log.slotsIn(day -> true).get(3).getKc());
		assertEquals(1, ScreenshotLog.countIn(log.getTasks(), YEAR_2026));
		assertEquals(1, ScreenshotLog.countIn(log.getPets(), YEAR_2026));
		assertEquals(2, ScreenshotLog.countIn(log.getPets(), day -> true));
		assertTrue(log.slotsIn(day -> day.getYear() == 2023).isEmpty());
	}

	@Test
	public void leavesOutDeathsAndOtherPlayers()
	{
		String json = new Gson().toJson(log());
		assertTrue(!json.contains("PLAYER1") && !json.contains("Death"));
	}

	@Test
	public void valuableDropsKeepTheStackValueAndTheNearestRecentKill()
	{
		ScreenshotLog log = log();
		log.add("Valuable Drops", "Valuable drop 1,500 x Ore (noted) (2,147,483,648 coins) 2026-12-07_13-05-26.png");
		log.add("Valuable Drops", "Valuable drop Onyx (2,000,000 coins) 2025-12-31_23-59-58.png");
		log.finish();
		assertEquals(2, log.dropsIn(YEAR_2026).size());
		ScreenshotLog.Slot first = log.dropsIn(YEAR_2026).get(0);
		assertEquals("Ore (noted)", first.getItem());
		assertEquals(1500, first.getCount());
		assertEquals(2_147_483_648L, first.getValue());
		assertEquals("Vorkath", first.getBoss());
		assertEquals(Integer.valueOf(4342), first.getKc());
		assertEquals(null, log.dropsIn(YEAR_2026).get(1).getBoss());
	}

	@Test
	public void survivesASaveAndLoad()
	{
		Gson gson = new Gson();
		ScreenshotLog back = gson.fromJson(gson.toJson(log()), ScreenshotLog.class);
		assertEquals(ScreenshotLog.VERSION, back.getVersion());
		assertArrayEquals(new int[]{2, 4341, 4342}, back.killsIn(YEAR_2026).get("Vorkath"));
		assertEquals(2, back.slotsIn(YEAR_2026).size());
	}
}
