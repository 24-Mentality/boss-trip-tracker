package com.bosstriptracker.view;

import com.bosstriptracker.model.ScreenshotLog;
import com.google.gson.Gson;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.DoomOfMokhaiotlBoss;
import com.bosstriptracker.boss.FracturedArchiveBoss;
import com.bosstriptracker.boss.KillContext;
import com.bosstriptracker.boss.MaggotKingBoss;
import com.bosstriptracker.boss.TheatreOfBloodBoss;
import com.bosstriptracker.boss.VorkathBoss;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class WrappedTest
{
	private static final long HOUR = 3_600_000L;
	/**
	 * The hiscore icon of a boss this plugin doesn't track.
	 */
	private static final int SPRITE = 4_321;
	private static final long DAY = 24 * HOUR;
	// 2026-12-01 00:00 UTC
	private static final long DEC_1 = 1_796_083_200_000L;
	private static final long NOW = DEC_1 + 20 * DAY;

	private final BossDefinition maggotKing = new MaggotKingBoss();
	private final BossDefinition vorkath = new VorkathBoss();
	private final BossDefinition theatre = new TheatreOfBloodBoss();

	@Test
	public void aMonthAddsUpEveryBoss()
	{
		// Maggot King: 2 hours, 20 kills, a fang on the first trip. Vorkath: 3 hours, 60 kills, a death.
		// The Theatre: one 25-minute raid
		Trip mk1 = stomach(InsightsTest.trip("mk1", DEC_1 + 2 * DAY, HOUR, 10, 100_000, 200_000, 100_000L));
		mk1.getKills().get(3).getLoot().add(new ItemEntry(MaggotKingBoss.FANG, 1, 40_000_000));
		Trip mk2 = stomach(InsightsTest.trip("mk2", DEC_1 + 3 * DAY, HOUR, 10, 100_000, 200_000, 100_000L));
		Trip v1 = InsightsTest.trip("v1", DEC_1 + 4 * DAY, 2 * HOUR, 40, 150_000, 800_000, 110_000L);
		Trip v2 = InsightsTest.trip("v2", DEC_1 + 4 * DAY + 5 * HOUR, HOUR, 20, 150_000, 400_000, 110_000L);
		InsightsTest.death(v2, v2.getStartedAt() + 1_000, 100_000);
		Trip raid = InsightsTest.trip("r1", DEC_1 + 6 * DAY, 25 * 60_000L, 1, 300_000, 150_000, null);
		// November and an open trip don't count
		Trip november = InsightsTest.trip("old", DEC_1 - 5 * DAY, HOUR, 5, 1_000_000, 0, null);
		Trip open = InsightsTest.trip("open", DEC_1 + 7 * DAY, HOUR, 5, 1_000_000, 0, null);
		open.setEndedAt(null);

		Wrapped card = Wrapped.of(Arrays.asList(new Wrapped.Source(maggotKing, Arrays.asList(november, mk1, mk2)),
			new Wrapped.Source(vorkath, Arrays.asList(v1, v2, open)), new Wrapped.Source(theatre, Collections.singletonList(raid))), Wrapped.Records.NONE, null,
			WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, "Example Name", NOW, id -> "Item " + id, id -> false);

		assertEquals("December 2026 Wrapped", card.getTitle());
		assertEquals(5, card.getTrips());
		assertEquals(5 * HOUR + 25 * 60_000L, card.getActiveMs());
		assertEquals(Arrays.asList("kills", "raids"), new ArrayList<>(card.getUnits().keySet()));
		assertEquals(Integer.valueOf(80), card.getUnits().get("kills"));
		assertEquals(Integer.valueOf(1), card.getUnits().get("raids"));
		long loot = 2_000_000 + 40_000_000 + 9_000_000 + 300_000;
		long costs = 400_000 + 1_200_000 + 100_000 + 150_000;
		assertEquals(loot, card.getLoot());
		assertEquals(costs, card.getCosts());
		assertEquals(loot - costs, card.getNet());
		assertEquals(1, card.getDeaths());
		// Tracking began in November: not inside the month
		assertNull(card.getTrackedSince());

		// One list of bosses, by loot: the Maggot King, Vorkath, the Theatre, each with its time and net
		assertEquals(Arrays.asList("Maggot King", "Vorkath", "Theatre of Blood"),
			Arrays.asList(card.getLootByBoss().get(0).getName(), card.getLootByBoss().get(1).getName(),
				card.getLootByBoss().get(2).getName()));
		assertEquals(2 * HOUR, card.getLootByBoss().get(0).getActiveMs());
		assertEquals((42_000_000 - 400_000) / 2, card.getLootByBoss().get(0).gpPerHour());
		assertEquals(25 * 60_000L, card.getLootByBoss().get(2).getActiveMs());
		// The best GP/hr needs an hour: the Maggot King's fang wins
		assertEquals("Maggot King", card.getBestBoss().getName());
		assertEquals((42_000_000 - 400_000) / 2, card.getBestBoss().gpPerHour());
		assertEquals("Maggot King", card.getBestTrip().getBossName());
		assertEquals(mk1.getStartedAt(), card.getBestTrip().getStartedAt());
		// The fang is the one drop worth most; the only death was at Vorkath
		assertEquals(MaggotKingBoss.FANG, card.getBiggestDrop().getItemId());
		assertEquals("Item " + MaggotKingBoss.FANG, card.getBiggestDrop().getItemName());
		assertEquals("Maggot King", card.getBiggestDrop().getBossName());
		assertEquals(40_000_000, card.getBiggestDrop().getValue());
		assertEquals("Vorkath", card.getMostDeaths().getBossName());
		assertEquals(1, card.getMostDeaths().getDeaths());

		// Sections left off: the totals stay, the rest goes
		Wrapped bare = card.without(EnumSet.allOf(WrappedSection.class));
		assertEquals(card.getNet(), bare.getNet());
		assertEquals(card.getDeaths(), bare.getDeaths());
		assertNull(bare.getBestBoss());
		assertNull(bare.getBestTrip());
		assertNull(bare.getBiggestDrop());
		assertNull(bare.getMostDeaths());
		assertNull(bare.getDriest());
		assertTrue(bare.getLootByBoss().isEmpty());
		assertTrue(bare.getFacts().isEmpty());
		// The header keeps the boss fought longest
		assertEquals(vorkath.getIconItemId(), bare.getIconItemId());
		assertTrue(bare.getTopDrops().isEmpty());
		assertEquals("Maggot King", card.without(EnumSet.of(WrappedSection.BEST_TRIP)).getBestBoss().getName());
		assertEquals(1, card.getTopDrops().size());
		assertEquals(MaggotKingBoss.FANG, card.getTopDrops().get(0).getItemId());
		assertEquals(0, card.petCount());
		// A valuable drop is listed with its name, its boss and what it was worth when it dropped
		Wrapped.Drop fang = card.getTopDrops().get(0);
		assertEquals("Item " + MaggotKingBoss.FANG, fang.getItemName());
		assertEquals("Maggot King", fang.getBossName());
		assertEquals(1, fang.getCount());
		assertEquals(40_000_000, fang.getValue());
		// Loot by boss needs no Loot Tracker record: the tracked trips' own, most first
		assertEquals("Maggot King", card.getLootByBoss().get(0).getName());
		assertEquals(0, card.getRecordKills());
		assertEquals(card.getLoot(), card.getLootByBoss().stream().mapToLong(Wrapped.LootLine::getLoot).sum());
		// Kills and raids are one count in the header
		assertEquals(card.getUnits().values().stream().mapToInt(Integer::intValue).sum(), card.trackedKills());
	}

	/**
	 * What the loot came to for each GP spent, and the unique received most often when one came more than once.
	 */
	@Test
	public void theReturnOnSuppliesAndTheUniqueReceivedMost()
	{
		Trip mk1 = stomach(InsightsTest.trip("mk1", DEC_1 + 2 * DAY, HOUR, 10, 100_000, 200_000, 100_000L));
		mk1.getKills().get(3).getLoot().add(new ItemEntry(MaggotKingBoss.FANG, 1, 40_000_000));
		Trip mk2 = stomach(InsightsTest.trip("mk2", DEC_1 + 3 * DAY, HOUR, 10, 100_000, 200_000, 100_000L));
		Trip mk3 = stomach(InsightsTest.trip("mk3", DEC_1 + 4 * DAY, HOUR, 10, 100_000, 200_000, 100_000L));
		Wrapped card = Wrapped.of(Collections.singletonList(new Wrapped.Source(maggotKing, Arrays.asList(mk1, mk2, mk3))), Wrapped.Records.NONE, null,
			WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, "Example Name", NOW, id -> "Item " + id, id -> false);
		Wrapped.Fact back = fact(card, WrappedSection.RETURN_ON_SUPPLIES);
		assertEquals(600_000, back.getAmount());
		assertEquals(43_000_000, back.getOther());
		assertEquals(43_000_000 / 600_000.0, back.getChance(), 1e-9);
		// One fang isn't "most of one"
		assertNull(fact(card, WrappedSection.MOST_OF_ONE_UNIQUE));

		mk2.getKills().get(0).getLoot().add(new ItemEntry(MaggotKingBoss.FANG, 1, 41_000_000));
		card = Wrapped.of(Collections.singletonList(new Wrapped.Source(maggotKing, Arrays.asList(mk1, mk2, mk3))), Wrapped.Records.NONE, null,
			WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, "Example Name", NOW, id -> "Item " + id, id -> false);
		Wrapped.Fact most = fact(card, WrappedSection.MOST_OF_ONE_UNIQUE);
		assertEquals(MaggotKingBoss.FANG, most.getItemId());
		assertEquals("Item " + MaggotKingBoss.FANG, most.getName());
		assertEquals("Maggot King", most.getDetail());
		assertEquals(2, most.getAmount());
		// It tells the story of the drop of the month over again, which closes the card on a strip of its own: no
		// highlight repeats it, and the drop itself is never one of the highlights
		List<WrappedSection> listed = card.listed(EnumSet.of(WrappedSection.BIGGEST_DROP, WrappedSection.MOST_OF_ONE_UNIQUE,
			WrappedSection.RETURN_ON_SUPPLIES));
		assertEquals(Collections.singletonList(WrappedSection.RETURN_ON_SUPPLIES), listed);
		assertEquals(MaggotKingBoss.FANG, card.getBiggestDrop().getItemId());
		// Dated and numbered, as a drop on a tracked trip is
		assertNotNull(card.getBiggestDrop().getAt());
	}

	private static Wrapped.Fact fact(Wrapped card, WrappedSection section)
	{
		return card.getFacts().stream().filter(f -> f.getSection() == section).findFirst().orElse(null);
	}

	@Test
	public void theDriestStreakIsTheLeastLikelyOne()
	{
		// 16 Maggot King kills after a fang at 1/205.6 against 60 Vorkath kills with nothing
		Trip mk = stomach(InsightsTest.trip("mk", DEC_1, HOUR, 20, 1, 1, null));
		mk.getKills().get(3).getLoot().add(new ItemEntry(MaggotKingBoss.FANG, 1, 1));
		Trip v = InsightsTest.trip("v", DEC_1 + DAY, HOUR, 60, 1, 1, null);
		Trip mk2 = stomach(InsightsTest.trip("mk2", DEC_1 + 2 * DAY, HOUR, 1, 1, 1, null));

		Wrapped.Streak maggot = Wrapped.driest(maggotKing, Arrays.asList(mk, mk2));
		assertEquals(17, maggot.getKills());
		assertEquals(Math.pow(1 - maggotKing.anyUniqueChance(KillContext.DEFAULT), 17), maggot.getChance(), 1e-12);

		Wrapped card = Wrapped.of(Arrays.asList(new Wrapped.Source(maggotKing, Arrays.asList(mk, mk2)),
			new Wrapped.Source(vorkath, Collections.singletonList(v))), Wrapped.Records.NONE, null, WrappedPeriod.month(YearMonth.of(2026, 12)),
			ZoneOffset.UTC, null, NOW, id -> "Item " + id, id -> false);
		double vorkathChance = Math.pow(1 - vorkath.anyUniqueChance(KillContext.DEFAULT), 60);
		assertEquals(vorkathChance < maggot.getChance() ? "Vorkath" : "Maggot King", card.getDriest().getBossName());
		// Tracking began on 1 December, inside the month
		assertEquals(Long.valueOf(DEC_1), card.getTrackedSince());
	}

	@Test
	public void takeEggsKillsHaveNoStreakAndArchiveRaidsDo()
	{
		Trip eggs = InsightsTest.trip("eggs", DEC_1, HOUR, 5, 1, 1, null);
		for (Kill kill : eggs.getKills())
		{
			kill.setChoice("EGGS");
		}
		assertNull(Wrapped.driest(maggotKing, Collections.singletonList(eggs)));
		// A raid without a unique, now that the Archive has rates
		assertEquals(1, Wrapped.driest(new FracturedArchiveBoss(),
			Collections.singletonList(InsightsTest.trip("r", DEC_1, HOUR, 1, 1, 1, null))).getKills());
	}

	@Test
	public void tooFewTripsMakeNoCard()
	{
		List<Trip> two = Arrays.asList(InsightsTest.trip("a", DEC_1, HOUR, 1, 1, 1, null), InsightsTest.trip("b", DEC_1 + DAY, HOUR, 1, 1, 1, null));
		List<Wrapped.Source> sources = Collections.singletonList(new Wrapped.Source(vorkath, two));
		assertNull(Wrapped.of(sources, Wrapped.Records.NONE, null, WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, null, NOW, id -> null, id -> false));
		assertNull(Wrapped.of(sources, Wrapped.Records.NONE, null, WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> null, id -> false));

		List<Trip> ten = new ArrayList<>();
		for (int i = 0; i < 10; i++)
		{
			ten.add(InsightsTest.trip("t" + i, DEC_1 + i * DAY, HOUR / 4, 0, 0, 5_000, null));
		}
		// Ten trips with no kills, deaths or uniques: a card with only its totals
		Wrapped thin = Wrapped.of(Collections.singletonList(new Wrapped.Source(vorkath, ten)), Wrapped.Records.NONE, null, WrappedPeriod.year(2026),
			ZoneOffset.UTC, null, NOW, id -> "Item " + id, id -> false);
		assertNotNull(thin);
		assertEquals("2026 Wrapped", thin.getTitle());
		assertNull(thin.getBestBoss());
		assertNull(thin.getBestTrip());
		assertNull(thin.getDriest());
		assertEquals(0, thin.getUnits().size());
		assertEquals(-50_000, thin.getNet());
	}

	private static ScreenshotLog shots(String boss, int fromKc, int kills, String day)
	{
		ScreenshotLog log = new ScreenshotLog();
		for (int i = 0; i < kills; i++)
		{
			log.add("Boss Kills", boss + "(" + (fromKc + i) + ") " + day + "_12-00-00.png");
		}
		return log;
	}

	@Test
	public void screenshotsMakeACardWithoutTrackedTrips()
	{
		List<Wrapped.Source> none = Collections.singletonList(new Wrapped.Source(vorkath, Collections.emptyList()));
		ScreenshotLog log = shots("Vorkath", 995, 25, "2026-12-07");
		log.add("Boss Kills", "Kree'arra(10) 2026-03-01_10-00-00.png");
		log.add("Collection Log", "Collection log (Vorkath's head) 2026-12-07_12-30-00.png");
		log.add("Combat Achievements", "Combat task (Budget Setup) 2026-06-27_18-59-51.png");
		log.add("Pets", "Pet 2026-09-21_16-22-56.png");

		Wrapped year = Wrapped.of(none, Wrapped.Records.NONE, log, WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> null, id -> false);
		assertNotNull(year);
		assertEquals(26, year.allKills());
		assertEquals(26, year.getScreenshotKills());
		assertEquals(1, year.petCount());
		assertEquals(1, year.getTasksGained());
		assertEquals("Vorkath", year.getLootByBoss().get(0).getName());
		assertEquals(25, year.getLootByBoss().get(0).getKills());
		assertEquals("Kree'arra", year.getLootByBoss().get(1).getName());
		assertEquals(1_000, fact(year, WrappedSection.KC_MILESTONE).getAmount());

		// Too few kills for a month: no card, as with too few trips
		assertNull(Wrapped.of(none, Wrapped.Records.NONE, shots("Vorkath", 1, 4, "2026-12-07"), WrappedPeriod.month(YearMonth.of(2026, 12)),
			ZoneOffset.UTC, null, NOW, id -> null, id -> false));
	}

	@Test
	public void newLogSlotsComeInOrderOfWhatTheyTookToGet()
	{
		ScreenshotLog log = shots("Vorkath", 1, 25, "2026-12-07");
		for (String slot : new String[]{"Venator tooth", "Lil' Zik", "Twisted bow", "Infernal cape", "Beaver", "Gem bag",
			"Dizana's quiver (uncharged)", "Unknown thing"})
		{
			log.add("Collection Log", "Collection log (" + slot + ") 2026-07-29_19-30-00.png");
		}
		log.add("Collection Log", "Collection log (Ancient blood ornament kit) 2025-01-01_10-00-00.png");
		log.add("Pets", "Pet 2026-07-29_19-29-58.png");
		Map<Integer, String> names = new HashMap<>();
		names.put(22473, "Lil' zik");
		names.put(13322, "Beaver");
		names.put(net.runelite.api.gameval.ItemID.INFERNAL_CAPE, "Infernal cape");
		names.put(net.runelite.api.gameval.ItemID.DIZANAS_QUIVER_UNCHARGED, "Dizana's quiver (uncharged)");
		Map<String, Integer> tradeable = new HashMap<>();
		tradeable.put("Venator tooth", 1);
		tradeable.put("Twisted bow", 2);
		tradeable.put("Gem bag", 3);
		Map<Integer, Long> prices = new HashMap<>();
		prices.put(1, 6_000_000L);
		prices.put(2, 1_500_000_000L);
		prices.put(3, 300_000L);

		WrappedPeriod year = WrappedPeriod.year(2026);
		Wrapped card = Wrapped.of(Collections.singletonList(new Wrapped.Source(vorkath, Collections.emptyList())), Wrapped.Records.NONE, log,
			year, ZoneOffset.UTC, null, NOW, id -> null, id -> false)
			.withLog(log, year, new int[]{22473, 13322}, names::get, slot -> tradeable.getOrDefault(slot, 0), id -> prices.getOrDefault(id, 0L));
		// The megarare, then the hardest-won, the pets, then by price; the unknown item is counted but has no tile
		assertEquals(Arrays.asList("Twisted bow", "Infernal cape", "Dizana's quiver (uncharged)", "Lil' Zik", "Beaver", "Venator tooth"),
			card.getLogSlots().stream().map(Wrapped.Drop::getItemName).collect(Collectors.toList()));
		assertEquals(8, card.getLogSlotCount());
		// Each with the day it came, and the section takes the highlight's place
		// End-game items name their boss and skilling pets their skill, in place of a KC
		assertEquals("29 Jul\nTzKal-Zuk", card.getLogSlots().get(1).getBossName());
		assertEquals("29 Jul\nWoodcutting", card.getLogSlots().get(4).getBossName());
		// The pets go to the pets too
		assertEquals(2, card.getPets().size());
		assertNull(fact(card, WrappedSection.NEW_LOG_SLOTS));
		assertTrue(card.without(Collections.singleton(WrappedSection.NEW_LOG_SLOTS)).getLogSlots().isEmpty());
		assertEquals(card, card.withLog(null, year, null, id -> null, slot -> 0, id -> 0));
	}

	@Test
	public void screenshotKillsAreNeverCountedTwice()
	{
		List<Trip> ten = new ArrayList<>();
		for (int i = 0; i < 10; i++)
		{
			ten.add(InsightsTest.trip("t" + i, DEC_1 + i * DAY, HOUR / 4, 1, 0, 5_000, null));
		}
		List<Wrapped.Source> sources = Collections.singletonList(new Wrapped.Source(vorkath, ten));
		WrappedPeriod year = WrappedPeriod.year(2026);
		// Twelve screenshots: the ten tracked kills and two more
		Wrapped card = Wrapped.of(sources, Wrapped.Records.NONE, shots("Vorkath", 100, 12, "2026-12-02"), year, ZoneOffset.UTC, null, NOW,
			id -> null, id -> false);
		assertEquals(12, card.allKills());
		assertEquals(2, card.getScreenshotKills());

		// RuneLite's record for the year already adds five: the screenshots add none of their own
		Wrapped.Records records = records(record("drops_NPC_Vorkath", "Vorkath", 15, DEC_1, DEC_1 + 15 * DAY));
		card = Wrapped.of(sources, records, shots("Vorkath", 100, 12, "2026-12-02"), year, ZoneOffset.UTC, null, NOW, id -> null, id -> false);
		assertEquals(15, card.allKills());
		assertEquals(0, card.getScreenshotKills());
		assertEquals(15, card.getLootByBoss().get(0).getKills());
	}

	private static void logged(ScreenshotLog log, String name, int kc, String date, int id, long quantity)
	{
		String json = "{\"name\":\"" + name + "\",\"killCount\":" + kc + ",\"date\":\"" + date
			+ ", 1:08:28 PM\",\"drops\":[{\"id\":" + id + ",\"quantity\":" + quantity + ",\"price\":100}]}";
		log.addLoot(new Gson().fromJson(json, ScreenshotLog.LoggedKill.class));
	}

	@Test
	public void splitRewardsKeepTheirItemsButOnlyOnePositiveKc()
	{
		ScreenshotLog log = new ScreenshotLog();
		logged(log, "Vorkath", 90, "Sep 8, 2026", ORE, 50);
		logged(log, "Vorkath", 90, "Sep 8, 2026", HILT, 1);
		logged(log, "Vorkath", 90, "Sep 8, 2026", HILT, 1);
		logged(log, "Vorkath", -1, "Sep 9, 2026", ORE, 1);
		logged(log, "Vorkath", -1, "Sep 10, 2026", ORE, 1);
		logged(log, "Yama", 90, "Sep 8, 2026", ORE, 1);
		ScreenshotLog.Loot loot = log.getLoot().get("Vorkath").get("2026-09");
		assertEquals(3, loot.getKills());
		assertEquals(52, loot.getItems().get(ORE).getQuantity());
		assertEquals(1, loot.getItems().get(HILT).getQuantity());
		assertEquals(1, log.getLoot().get("Yama").get("2026-09").getKills());
	}

	private static Wrapped replay(ScreenshotLog log, Wrapped.Records records, WrappedPeriod period)
	{
		return Wrapped.of(List.of(), records, log, period, ZoneOffset.UTC, null, NOW, id -> "Item", id -> false);
	}

	@Test
	public void aGapWithinOneMonthQualifiesTheMonthAndAddsNoInventedDrops()
	{
		ScreenshotLog log = shots("Vorkath", 101, 1, "2026-07-01");
		logged(log, "Vorkath", 101, "Jul 1, 2026", ORE, 1);
		logged(log, "Vorkath", 106, "Jul 20, 2026", ORE, 1);
		logged(log, "Vorkath", 130, "Aug 1, 2026", ORE, 1);
		logged(log, "Vorkath", 50, "Dec 1, 2025", ORE, 1);
		log = new Gson().fromJson(new Gson().toJson(log), ScreenshotLog.class);
		YearMonth july = YearMonth.of(2026, 7);
		assertEquals(List.of(july), HomeView.of(List.of(), null, null, null, ZoneOffset.UTC, NOW, log).getMonths());
		Wrapped month = replay(log, records(), WrappedPeriod.month(july));
		assertEquals(6, month.allKills());
		assertEquals(4, month.getInferredKills());
		assertEquals(200, month.allLoot());
		assertNull(replay(log, records(), WrappedPeriod.month(july.plusMonths(1))));
		Wrapped year = replay(log, records(), WrappedPeriod.year(2026));
		assertEquals(30, year.allKills());
		assertEquals(27, year.getInferredKills());
		assertEquals(300, year.allLoot());
	}

	@Test
	public void aFallingCounterDoesNotGenerateHundredsOfKills()
	{
		ScreenshotLog log = shots("Vorkath", 800, 1, "2026-12-01");
		log.add("Boss Kills", "Vorkath(1) 2026-12-03_12-00-00.png");
		assertNull(replay(log, records(), WrappedPeriod.month(YearMonth.of(2026, 12))));
	}

	@Test
	public void sameDayResetSurvivesOutOfOrderImportAndReload()
	{
		ScreenshotLog log = new ScreenshotLog();
		log.add("Boss Kills", "Vorkath(1) 2026-12-01_13-00-00.png");
		log.add("Boss Kills", "Vorkath(800) 2026-12-01_12-00-00.png");
		log.add("Boss Kills", "Vorkath(801) 2026-12-02_12-00-00.png");
		log.finish();
		log = new Gson().fromJson(new Gson().toJson(log), ScreenshotLog.class);
		assertNull(replay(log, records(), WrappedPeriod.month(YearMonth.of(2026, 12))));
		assertNull(replay(log, records(), WrappedPeriod.year(2026)));
		assertTrue(HomeView.of(List.of(), null, null, null, ZoneOffset.UTC, NOW, log).getMonths().isEmpty());
	}

	@Test
	public void aResetAcrossTwoSourcesDoesNotInventKillsOrMilestones()
	{
		ScreenshotLog log = shots("Vorkath", 800, 1, "2026-12-01");
		logged(log, "Vorkath", 1, "Dec 1, 2026", ORE, 1);
		logged(log, "Vorkath", 2, "Dec 2, 2026", ORE, 1);
		log.finish();
		assertNull(replay(log, records(), WrappedPeriod.month(YearMonth.of(2026, 12))));
		assertEquals(2, log.getLoot().get("Vorkath").get("2026-12").getKills());
	}

	@Test
	public void pickerRejectsDuplicateAndMixedMonthSnapshots()
	{
		var small = new AllTimePvm.Record(false, "Vorkath", 3, DEC_1, NOW, Map.of());
		var mixed = new AllTimePvm.Record(true, "Vorkath", 25, DEC_1 - DAY, NOW, Map.of());
		var cow = new AllTimePvm.Record(false, "Cow", 5, DEC_1, NOW, Map.of());
		var log = shots("Vorkath", 1, 3, "2026-12-02");
		for (var input : List.of(List.of(small, small, cow), List.of(small, mixed)))
		{
			var data = new Wrapped.Records(AllTimePvm.bossRecords(Map.of("vorkath", 3), input,
				Map.of(), Map.of(), Map.of()), id -> 1, id -> id);
			assertTrue(HomeView.of(List.of(), null, null, null, ZoneOffset.UTC, NOW, log, data).getMonths().isEmpty());
			assertNull(replay(log, data, WrappedPeriod.month(YearMonth.of(2026, 12))));
		}
	}

	@Test
	public void corroboratedKcBoundsAnInflatedAnnualRecordWithoutRemovingLoot()
	{
		ScreenshotLog log = shots("Vorkath", 1, 20, "2026-12-02");
		var boss = new AllTimePvm.BossRecord("Vorkath", 0, SPRITE, Collections.singleton("drops_NPC_Vorkath"),
			22, 20, DEC_1, NOW, Map.of(ORE, 250));
		Wrapped year = replay(log, records(boss), WrappedPeriod.year(2026));
		assertEquals(20, year.allKills());
		assertEquals(20, year.getRecordKills());
		assertEquals(0, year.getScreenshotKills());
		assertEquals(0, year.getInferredKills());
		assertEquals(25_000, year.allLoot());
	}

	@Test
	public void aLifetimeCountAloneNeverBecomesTheYearsActivity()
	{
		ScreenshotLog log = shots("Vorkath", 4201, 20, "2026-12-02");
		var boss = new AllTimePvm.BossRecord("Vorkath", 0, SPRITE, Collections.singleton("drops_NPC_Vorkath"),
			25, 4500, DEC_1, NOW, Map.of());
		Wrapped year = replay(log, records(boss), WrappedPeriod.year(2026));
		assertEquals(25, year.allKills());
		assertEquals(0, year.getInferredKills());
	}

	@Test
	public void aCappedCounterNeverSubtractsATrackedKill()
	{
		var boss = new AllTimePvm.BossRecord("Maggot King", 0, SPRITE, Collections.singleton("drops_NPC_Maggot King"),
			102, 98, DEC_1, NOW, Map.of());
		Wrapped year = Wrapped.of(List.of(new Wrapped.Source(maggotKing, decemberTrips())), records(boss),
			shots("Maggot King", 1, 98, "2026-12-02"), WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> "Item", id -> false);
		assertEquals(100, year.trackedKills());
		assertEquals(100, year.allKills());
		assertEquals(0, year.getRecordKills());
		assertEquals(0, year.getScreenshotKills());
	}

	@Test
	public void aPreviousMonthCanCapExtraClaimsButCannotFillAMonthlyGap()
	{
		ScreenshotLog log = shots("The Fractured Archive", 1, 2, "2026-11-25");
		log.add("Boss Kills", "The Fractured Archive(3) 2026-12-11_12-00-00.png");
		log.add("Boss Kills", "The Fractured Archive(4) 2026-12-11_13-00-00.png");
		for (int i = 1; i <= 3; i++)
		{
			logged(log, "Fractured Archive", -1, "Dec " + i + ", 2026", ORE, 1);
			logged(log, "Vorkath", 50 + i, "Dec " + i + ", 2026", ORE, 1);
		}
		var boss = new AllTimePvm.BossRecord("Fractured Archive", 0, SPRITE, Collections.singleton("drops_EVENT_Fractured Archive"),
			5, 4, DEC_1 - 6 * DAY, NOW, Map.of());
		Wrapped month = replay(log, records(boss), WrappedPeriod.month(YearMonth.of(2026, 12)));
		assertEquals(5, month.allKills());
		assertEquals(600, month.allLoot());
		assertEquals(0, month.getInferredKills());
	}

	@Test
	public void loggedKillsReplaceMissingDatesWithoutCountingDropsOrKillsTwice()
	{
		ScreenshotLog log = shots("Kree'arra", 56, 5, "2026-08-23");
		log.add("Valuable Drops", "Valuable drop Hilt (390,000,000 coins) 2026-08-23_12-00-01.png");
		logged(log, "Kree'arra", 56, "Aug 23, 2026", HILT, 1);
		for (int kc = 57; kc <= 61; kc++)
		{
			logged(log, "Kree'arra", kc, "Aug 23, 2026", kc == 61 ? ORE_NOTE : ORE, 2);
		}
		logged(log, "Kree'arra", 62, "Sep 1, 2026", HILT, 1);
		logged(log, "Cow", 1, "Aug 23, 2026", HILT, 10);
		log.finish();
		Wrapped.Records base = records(record("drops_NPC_Kree'arra", "Kree'arra", 300, DEC_1 - 400 * DAY, NOW, HILT, 9));
		Wrapped.Records r = new Wrapped.Records(base.getBosses(), base.getPrices(), base.getCanonical(), name -> HILT);
		Wrapped card = Wrapped.of(List.of(), r, log, WrappedPeriod.month(YearMonth.of(2026, 8)), ZoneOffset.UTC,
			null, NOW, id -> "Hilt", id -> false);
		assertEquals(List.of(YearMonth.of(2026, 8)), HomeView.of(List.of(), null, null, null, ZoneOffset.UTC, NOW, log).getMonths());
		assertEquals(6, card.allKills());
		assertEquals(400_001_000L, card.allLoot());
		assertEquals(1, card.getLootByBoss().size());
		assertEquals(card.allLoot(), card.getLootByBoss().get(0).getLoot());
		assertEquals(1, card.getTopDrops().get(0).getCount());
		assertEquals("Kree'arra", card.getBiggestDrop().getBossName());
		assertEquals(Integer.valueOf(56), card.getBiggestDrop().getKillCount());
		assertEquals(LocalDate.of(2026, 8, 23), Wrapped.day(card.getBiggestDrop().getAt(), ZoneOffset.UTC));
		assertEquals(0, card.getNet());
	}

	@Test
	public void monthPickerIncludesSnapshotOnlyAndWaveOnlyMonthsOnFreshInstall()
	{
		var log = new ScreenshotLog();
		logged(log, "Fortis Colosseum", -1, "Jul 5, 2026", ORE, 1);
		var sources = List.of(new Wrapped.Source(new com.bosstriptracker.boss.FortisColosseumBoss(), List.of()));
		var snapshots = records(record("drops_NPC_General Graardor", "General Graardor", 25, DEC_1, NOW));
		var home = HomeView.of(sources, null, null, null, ZoneOffset.UTC, NOW, log, snapshots);
		assertEquals(List.of(YearMonth.of(2026, 12), YearMonth.of(2026, 7)), home.getMonths());
		assertEquals(0, home.getTrips());
		Wrapped card = Wrapped.of(sources, records(), log, WrappedPeriod.month(YearMonth.of(2026, 7)), ZoneOffset.UTC,
			null, NOW, id -> "Ore", id -> false);
		assertEquals(12, card.getEstimatedWaves());
		assertEquals(100, card.allLoot());
	}

	@Test
	public void monthPickerCountsEachImportedKillOnceEvenOnTrackedTrips()
	{
		ScreenshotLog log = shots("Vorkath", 1, 4, "2026-12-02");
		List<Wrapped.Source> sources = List.of(new Wrapped.Source(vorkath, List.of(InsightsTest.trip("v", DEC_1, HOUR, 5, 100, 0, null))));
		for (int i = 1; i <= 4; i++)
		{
			logged(log, "Vorkath", i, "Dec 2, 2026", ORE, 1);
			logged(log, "Cow", i, "Dec 2, 2026", HILT, 1);
		}
		assertTrue(HomeView.of(sources, null, null, null, ZoneOffset.UTC, NOW, log).getMonths().isEmpty());
		logged(log, "Vorkath", 5, "Dec 2, 2026", ORE, 1);
		YearMonth month = YearMonth.of(2026, 12);
		assertEquals(List.of(month), HomeView.of(sources, null, null, null, ZoneOffset.UTC, NOW, log).getMonths());
		Wrapped card = Wrapped.of(sources, records(), log, WrappedPeriod.month(month), ZoneOffset.UTC, null, NOW, id -> "Ore", id -> false);
		assertEquals(5, card.allKills());
	}

	@Test
	public void loggerAloneRecognizesBossesAndDoesNotLoseAnItemSharedByTwoBosses()
	{
		ScreenshotLog log = new ScreenshotLog();
		for (int i = 1; i <= 10; i++)
		{
			logged(log, "Kree'arra", i, "Jul 1, 2026", HILT, 1);
			logged(log, "Vorkath", i, "Aug 1, 2026", HILT, 1);
		}
		Wrapped card = Wrapped.of(List.of(), records(), log, WrappedPeriod.year(2026), ZoneOffset.UTC,
			null, NOW, id -> "Hilt", id -> false);
		assertEquals(20, card.allKills());
		assertEquals(20, card.getTopDrops().get(0).getCount());
		assertEquals(8_000_000_000L, card.allLoot());
	}

	@Test
	public void anEarlyRecordCannotConsumeLaterTripsInTheSameMonth()
	{
		var early = records(record("drops_NPC_Vorkath", "Vorkath", 10, DEC_1, DEC_1 + HOUR, 995, 1000));
		var trips = List.of(InsightsTest.trip("later", DEC_1 + 10 * DAY, HOUR, 5, 100, 0, null));
		Wrapped card = Wrapped.of(List.of(new Wrapped.Source(vorkath, trips)), early, null,
			WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, null, NOW, id -> "Coins", id -> false);
		assertEquals(15, card.allKills());
		assertEquals(1500, card.allLoot());
	}

	@Test
	public void monthlyEvidenceSurvivesAnAnnualRecordAndOverlappingScreenshots()
	{
		ScreenshotLog log = shots("Vorkath", 1, 10, "2026-08-02");
		for (int i = 1; i <= 10; i++)
		{
			logged(log, "Vorkath", i, "Aug 2, 2026", ORE_NOTE, 2);
			logged(log, "Vorkath", 10 + i, "Sep 2, 2026", ORE, 1);
		}
		Wrapped.Records r = records(record("drops_NPC_Vorkath", "Vorkath", 22, DEC_1 - 125 * DAY,
			DEC_1 - 62 * DAY, ORE, 31));
		List<Wrapped.Source> sources = List.of(new Wrapped.Source(vorkath, decemberTrips().subList(0, 1)));
		Wrapped card = Wrapped.of(sources, r, log, WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> "Ore", id -> false);
		assertEquals(32, card.allKills());
		assertEquals(3100, card.getRecordLoot());
		assertEquals(0, card.getScreenshotKills());
		assertEquals(0, card.getEstimatedWaves());
	}

	@Test
	public void onlyClaimsOutsideTrackedMonthsAddEstimatedWaves()
	{
		ScreenshotLog log = new ScreenshotLog();
		for (int i = 1; i <= 4; i++)
		{
			logged(log, "Doom of Mokhaiotl", i, "Oct 2, 2026", ORE, 1);
			logged(log, "Doom of Mokhaiotl", i + 4, "Dec 2, 2026", ORE, 1);
		}
		Wrapped.Source source = new Wrapped.Source(new DoomOfMokhaiotlBoss(),
			List.of(InsightsTest.trip("d", DEC_1, HOUR, 35, 0, 0, null)));
		Wrapped card = Wrapped.of(List.of(source), records(), log, WrappedPeriod.year(2026), ZoneOffset.UTC,
			null, NOW, id -> "Ore", id -> false);
		assertEquals(63, card.allKills());
		assertEquals(28, card.getEstimatedWaves());
		assertEquals(800, card.getRecordLoot());
	}

	@Test
	public void overlappingRecordAndScreenshotsCannotQualifyAMonthTwice()
	{
		ScreenshotLog log = shots("Vorkath", 1, 4, "2026-12-02");
		assertNull(Wrapped.of(List.of(), records(record("drops_NPC_Vorkath", "Vorkath", 4, DEC_1, NOW)),
			log, WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, null, NOW, id -> null, id -> false));
	}

	@Test
	public void screenshotValuesFillOnlyWhatTheTrackedTripsRecordsAndLogsLack()
	{
		ScreenshotLog log = shots("Maggot King", 1, 100, "2026-12-02");
		logged(log, "Maggot King", 1, "Dec 2, 2026", MaggotKingBoss.FANG, 1);
		logged(log, "Maggot King", 2, "Dec 2, 2026", ORE_NOTE, 8);
		log.add("Valuable Drops", "Valuable drop Fang (90,000,000 coins) 2026-12-02_12-00-02.png");
		log.add("Valuable Drops", "Valuable drop Rare (150,000,000 coins) 2026-12-02_12-00-03.png");
		log.finish();
		Wrapped.Records base = records(record("drops_NPC_Maggot King", "Maggot King", 100, DEC_1, NOW,
			MaggotKingBoss.FANG, 1, ORE, 7));
		Wrapped.Records r = new Wrapped.Records(base.getBosses(), base.getPrices(), base.getCanonical(),
			name -> name.equals("Fang") ? MaggotKingBoss.FANG : HILT);
		Wrapped card = Wrapped.of(List.of(new Wrapped.Source(maggotKing, decemberTrips())), r, log, WrappedPeriod.year(2026),
			ZoneOffset.UTC, null, NOW, id -> "Item", id -> false);
		assertEquals(100, card.allKills());
		assertEquals(400_000_300L, card.getRecordLoot());
		assertEquals(2, card.getTopDrops().size());
		assertEquals(1, card.getTopDrops().get(1).getCount());
		assertEquals(card.getLoot(), card.getNet());
		assertEquals(400_000_000L, card.getBiggestDrop().getValue());
	}

	@Test
	public void screenshotWithoutBossOrPriceUsesItsRecordedValueOnlyOnce()
	{
		ScreenshotLog log = shots("Vorkath", 1, 20, "2026-12-02");
		log.add("Valuable Drops", "Valuable drop 2 x Rare (5,000,000 coins) 2026-12-03_12-00-03.png");
		log.finish();
		Wrapped.Records r = new Wrapped.Records(List.of(), id -> 0, id -> id, name -> HILT);
		Wrapped card = Wrapped.of(List.of(), r, log, WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> "Rare", id -> false);
		assertEquals(5_000_000L, card.allLoot());
		assertEquals(0, card.getLootByBoss().get(0).getLoot());
		assertNull(card.getBiggestDrop().getBossName());
		assertEquals(2_500_000L, card.getBiggestDrop().getValue());
	}

	@Test
	public void periodsFollowTheCalendar()
	{
		assertEquals("2026 Wrapped", WrappedPeriod.yearFor(LocalDate.of(2026, 12, 7)).title());
		// In January the year that just ended is the one to wrap up
		assertEquals("2026 Wrapped", WrappedPeriod.yearFor(LocalDate.of(2027, 1, 20)).title());
		assertEquals("2027 Wrapped", WrappedPeriod.yearFor(LocalDate.of(2027, 2, 1)).title());
		WrappedPeriod december = WrappedPeriod.monthFor(LocalDate.of(2026, 12, 7));
		assertEquals("December 2026 Wrapped", december.title());
		assertEquals(true, december.contains(LocalDate.of(2026, 12, 31)));
		assertEquals(false, december.contains(LocalDate.of(2027, 1, 1)));
		assertEquals("November 2026 Wrapped", december.previous().title());
		assertEquals("2025 Wrapped", WrappedPeriod.year(2026).previous().title());
		// A trip that starts before midnight on the 31st belongs to December, whenever it ends
		assertEquals(true, december.contains(LocalDate.of(2026, 12, 31)));
	}

	private static final int HILT = 9_001;
	private static final int ORE = 9_002;
	private static final int ORE_NOTE = 9_003;

	private static Wrapped.Records records(AllTimePvm.BossRecord... bosses)
	{
		return new Wrapped.Records(Arrays.asList(bosses),
			id -> id == MaggotKingBoss.FANG ? 90_000_000L : id == HILT ? 400_000_000L : id == ORE ? 100L : id == 995 ? 1L : 0L,
			id -> id == ORE_NOTE ? ORE : id);
	}

	private static AllTimePvm.BossRecord record(String key, String name, int kills, long first, long last, Object... drops)
	{
		Map<Integer, Integer> items = new HashMap<>();
		for (int i = 0; i < drops.length; i += 2)
		{
			items.put((Integer) drops[i], (Integer) drops[i + 1]);
		}
		return new AllTimePvm.BossRecord(name, 0, SPRITE, Collections.singleton(key), kills, null, first, last, items);
	}

	/**
	 * Ten Maggot King trips in December (100 kills, 100,000 coins a kill, a fang, 5 noted ores), as a year needs.
	 */
	private List<Trip> decemberTrips()
	{
		List<Trip> trips = new ArrayList<>();
		for (int i = 0; i < 10; i++)
		{
			trips.add(stomach(InsightsTest.trip("mk" + i, DEC_1 + i * DAY, HOUR, 10, 100_000, 0, null)));
		}
		trips.get(0).getKills().get(0).getLoot().add(new ItemEntry(MaggotKingBoss.FANG, 1, 40_000_000));
		trips.get(0).getKills().get(1).getLoot().add(new ItemEntry(ORE_NOTE, 5, 100));
		return trips;
	}

	/**
	 * A card lists six of the most valuable drops, the ones that came to most.
	 */
	@Test
	public void theSixMostValuableDropsAreListed()
	{
		long july = DEC_1 - 153 * DAY;
		Wrapped card = Wrapped.of(Collections.singletonList(new Wrapped.Source(maggotKing, decemberTrips())),
			new Wrapped.Records(Collections.singletonList(record("drops_NPC_Kree'arra", "Kree'arra", 57, july, july + 60 * DAY,
				20_001, 1, 20_002, 1, 20_003, 1, 20_004, 1, 20_005, 1, 20_006, 1, 20_007, 1, 20_008, 1)),
				id -> id > 20_000 ? id * 1_000L : 0L, id -> id), null,
			WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> null, id -> false);
		assertEquals(6, Wrapped.TOP_DROPS);
		List<Integer> ids = new ArrayList<>();
		card.getTopDrops().forEach(drop -> ids.add(drop.getItemId()));
		// The tracked fang (40M), then the dearest of the record's eight
		assertEquals(Arrays.asList(MaggotKingBoss.FANG, 20_008, 20_007, 20_006, 20_005, 20_004), ids);
		// The drop of the year is the tracked fang, with the day it dropped
		assertEquals(MaggotKingBoss.FANG, card.getBiggestDrop().getItemId());
		assertNotNull(card.getBiggestDrop().getAt());
	}

	/**
	 * The boss came out this year, so RuneLite's record of it is all this year's: the card takes the 900 kills, the six
	 * fangs and the loot it has beyond the tracked trips, at today's prices. A boss this plugin doesn't track counts
	 * too. Time, costs and net profit stay the tracked trips'.
	 */
	@Test
	public void aRecordInsideTheYearAddsWhatWasNotTracked()
	{
		long july = DEC_1 - 153 * DAY;
		Wrapped.Records records = records(
			record("drops_NPC_Maggot King", "Maggot King", 1_000, july, NOW, 995, 60_000_000, MaggotKingBoss.FANG, 7, ORE, 8),
			record("drops_NPC_Kree'arra", "Kree'arra", 57, july + 30 * DAY, july + 60 * DAY, HILT, 1, 995, 1_000_000),
			// Began last year, or ran on into the next: nothing says how much of it is this year's
			record("drops_NPC_Zulrah", "Zulrah", 500, DEC_1 - 400 * DAY, NOW, HILT, 3),
			record("drops_NPC_Yama", "Yama", 28, july, DEC_1 + 40 * DAY, HILT, 3));
		Wrapped card = Wrapped.of(Collections.singletonList(new Wrapped.Source(maggotKing, decemberTrips())), records, null,
			WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> "Item " + id, id -> false);

		long tracked = 100 * 100_000L + 40_000_000 + 500;
		assertEquals(tracked, card.getLoot());
		assertEquals(tracked, card.getNet());
		assertEquals(10 * HOUR, card.getActiveMs());
		long maggot = 50_000_000L + 6 * 90_000_000L + 3 * 100L;
		long kree = 400_000_000L + 1_000_000L;
		assertEquals(maggot + kree, card.getRecordLoot());
		assertEquals(900 + 57, card.getRecordKills());
		assertEquals(tracked + maggot + kree, card.allLoot());
		assertEquals(100 + 900 + 57, card.allKills());

		// Seven fangs: the one tracked, at the price recorded for it, and the six before at today's
		assertEquals("Maggot King", card.getTopDrops().get(0).getBossName());
		// The dearest single item of the year, tracked or not
		assertEquals(HILT, card.getBiggestDrop().getItemId());
		assertEquals("Kree'arra", card.getBiggestDrop().getBossName());
		assertEquals(400_000_000L, card.getBiggestDrop().getValue());
		// RuneLite's Loot Tracker keeps no date or kill count for a drop
		assertNull(card.getBiggestDrop().getAt());
		assertNull(card.getBiggestDrop().getKillCount());
		assertNull(card.without(EnumSet.of(WrappedSection.BIGGEST_DROP)).getBiggestDrop());
		// The most valuable drops, as the all-time card lists them: every one of an item together, for items worth 1M
		// or more each. Seven fangs come to more than the one hilt; the coins and the ore aren't on it
		assertEquals(2, card.getTopDrops().size());
		assertEquals(MaggotKingBoss.FANG, card.getTopDrops().get(0).getItemId());
		assertEquals(7, card.getTopDrops().get(0).getCount());
		assertEquals(40_000_000L + 6 * 90_000_000L, card.getTopDrops().get(0).getValue());
		assertEquals(HILT, card.getTopDrops().get(1).getItemId());
		assertTrue(card.without(EnumSet.of(WrappedSection.UNIQUES)).getTopDrops().isEmpty());

		assertEquals(2, card.getLootByBoss().size());
		Wrapped.LootLine first = card.getLootByBoss().get(0);
		assertEquals("Maggot King", first.getName());
		assertEquals(tracked + maggot, first.getLoot());
		assertEquals(1_000, first.getKills());
		// The row's time covers the tracked trips' kills only, and the line says how many those were
		assertEquals(100, first.getTracked());
		assertEquals(10 * HOUR, first.getActiveMs());
		assertEquals(maggotKing.getIconItemId(), first.getIconItemId());
		Wrapped.LootLine second = card.getLootByBoss().get(1);
		assertEquals("Kree'arra", second.getName());
		assertEquals(kree, second.getLoot());
		assertEquals(57, second.getKills());
		// No icon of its own: its dearest drop
		assertEquals(HILT, second.getIconItemId());

		// First killed this year: the record began in it (the Yama one too, though it runs on past the year)
		Wrapped.Fact fresh = fact(card, WrappedSection.NEW_BOSSES);
		assertEquals(Arrays.asList("Maggot King", "Kree'arra", "Yama"), fresh.getNames());
		assertEquals(3, fresh.getAmount());
		// The facts come in the sections' order, and unticking one takes it off
		List<WrappedSection> order = new ArrayList<>();
		card.getFacts().forEach(f -> order.add(f.getSection()));
		List<WrappedSection> sorted = new ArrayList<>(order);
		Collections.sort(sorted);
		assertEquals(sorted, order);
		assertNull(fact(card.without(EnumSet.of(WrappedSection.NEW_BOSSES)), WrappedSection.NEW_BOSSES));

		assertTrue(card.without(EnumSet.of(WrappedSection.LOOT_BY_BOSS)).getLootByBoss().isEmpty());
		assertEquals(card.getRecordLoot(), card.without(EnumSet.of(WrappedSection.LOOT_BY_BOSS)).getRecordLoot());
	}

	/**
	 * The Loot Tracker forgets a boss a year after its last drop and starts again: a record that began this year with
	 * 35 kills, at a boss the game counts 4,342 kills for, is no new boss.
	 */
	@Test
	public void aBossIsNewOnlyWhenItsRecordHoldsAboutEveryKill()
	{
		long july = DEC_1 - 153 * DAY;
		Wrapped card = Wrapped.of(Collections.singletonList(new Wrapped.Source(maggotKing, decemberTrips())),
			new Wrapped.Records(Arrays.asList(
				new AllTimePvm.BossRecord("Vorkath", 0, SPRITE, Collections.singleton("drops_NPC_Vorkath"), 35, 4_342, july, NOW,
					Collections.emptyMap()),
				new AllTimePvm.BossRecord("Yama", 0, SPRITE, Collections.singleton("drops_NPC_Yama"), 28, 30, july, NOW,
					Collections.emptyMap())), id -> 0, id -> id), null,
			WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> null, id -> false);
		assertEquals(Collections.singletonList("Yama"), fact(card, WrappedSection.NEW_BOSSES).getNames());
	}

	/**
	 * A record that began mid-December holds only the kills since: the tracked ones from before it are not taken off.
	 */
	@Test
	public void trackedKillsFromBeforeARecordBeganAreNotInIt()
	{
		// Trips 0 to 4 end before the record begins; 5 to 9 (50 kills, 5,000,000 coins) are in it
		long began = DEC_1 + 4 * DAY + 2 * HOUR;
		Wrapped card = Wrapped.of(Collections.singletonList(new Wrapped.Source(maggotKing, decemberTrips())),
			records(record("drops_NPC_Maggot King", "Maggot King", 80, began, NOW, 995, 8_000_000, MaggotKingBoss.FANG, 1)), null,
			WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> null, id -> false);
		assertEquals(30, card.getRecordKills());
		// The record's fang isn't the tracked one (that came before it began)
		assertEquals(3_000_000L + 90_000_000L, card.getRecordLoot());
		assertEquals(2, card.getTopDrops().get(0).getCount());
	}

	/**
	 * A record that holds nothing beyond the tracked trips, and a month the record doesn't fit in, change nothing.
	 */
	@Test
	public void aRecordWithNothingNewLeavesTheCardAsItWas()
	{
		List<Wrapped.Source> sources = Collections.singletonList(new Wrapped.Source(maggotKing, decemberTrips()));
		Wrapped plain = Wrapped.of(sources, Wrapped.Records.NONE, null, WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> null, id -> false);
		Wrapped same = Wrapped.of(sources,
			records(record("drops_NPC_Maggot King", "Maggot King", 100, DEC_1, NOW, 995, 10_000_000, MaggotKingBoss.FANG, 1, ORE, 5)), null,
			WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> null, id -> false);
		// But for the boss now counting as first killed this year
		assertEquals(plain, same.toBuilder().facts(plain.getFacts()).build());
		assertNotNull(fact(same, WrappedSection.NEW_BOSSES));
		assertNull(fact(plain, WrappedSection.NEW_BOSSES));
		// The most valuable drops are the ones worth 1M or more apiece: the fang, not the coins or the ore
		assertEquals(1, same.getTopDrops().size());
		assertEquals(MaggotKingBoss.FANG, same.getTopDrops().get(0).getItemId());
		assertEquals(1, same.getLootByBoss().size());
		assertEquals(0, same.getRecordKills());
		assertEquals(same.getLoot(), same.allLoot());

		// The record began in July: December alone can't be told apart from it
		Wrapped month = Wrapped.of(sources,
			records(record("drops_NPC_Maggot King", "Maggot King", 1_000, DEC_1 - 153 * DAY, NOW, 995, 60_000_000)), null,
			WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, null, NOW, id -> null, id -> false);
		assertEquals(0, month.getRecordLoot());
		assertEquals(0, month.getRecordKills());
	}

	/**
	 * The Doom's record counts claims and its trips count levels: a claim is taken as a 7-level run, as on the Luck card.
	 */
	@Test
	public void aRecordsKillsAreInTheBossesOwnUnit()
	{
		BossDefinition doom = new DoomOfMokhaiotlBoss();
		List<Trip> runs = new ArrayList<>();
		for (int i = 0; i < 10; i++)
		{
			runs.add(InsightsTest.trip("d" + i, DEC_1 + i * DAY, HOUR, 7, 100_000, 0, null));
		}
		Wrapped card = Wrapped.of(Collections.singletonList(new Wrapped.Source(doom, runs)),
			records(record(doom.getAllTimeSources().get(0).getLootTrackerKey(), "Doom of Mokhaiotl", 12, DEC_1, NOW, 995, 8_000_000)), null,
			WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> null, id -> false);
		assertEquals(12 * 7 - 70, card.getRecordKills());
		assertEquals(1_000_000L, card.getRecordLoot());
		assertEquals("waves", card.getLootByBoss().get(0).getWords().units());
	}

	private static Trip stomach(Trip trip)
	{
		for (Kill kill : trip.getKills())
		{
			kill.setChoice("STOMACH");
		}
		return trip;
	}

	@Test
	public void reviewLateMonthRecords()
	{
		ScreenshotLog log = new ScreenshotLog();
		for (int i = 1; i <= 5; i++)
		{
			logged(log, "Vorkath", 100 + i, "Dec " + (10 + i) + ", 2026", ORE, 1);
		}
		log.finish();
		var rec = records(record("drops_NPC_Vorkath", "Vorkath", 10, DEC_1, DEC_1 + HOUR, ORE, 10));
		var result = replay(log, rec, WrappedPeriod.month(YearMonth.of(2026, 12)));
		assertEquals(15, result.allKills());
		assertEquals(1500, result.allLoot());
	}

	@Test
	public void snapshotOnlyAbsorbsTheMiddleOfTheDayAfterReload()
	{
		var log = new ScreenshotLog();
		for (int hour : new int[]{9, 13, 18})
		{
			String time = hour == 9 ? "09" : String.valueOf(hour);
			log.add("Boss Kills", "Vorkath(" + hour + ") 2026-12-01_" + time + "-08-28.png");
			log.add("Valuable Drops", "Valuable drop Ore (100 coins) 2026-12-01_" + time + "-08-28.png");
		}
		logged(log, "Vorkath", 13, "Dec 1, 2026", ORE_NOTE, 1);
		// The same late kill appears in both sources.
		log.addLoot(new Gson().fromJson("{name:'Vorkath',killCount:18,date:'Dec 1, 2026, 6:08:28 PM',"
			+ "drops:[{id:" + ORE + ",quantity:1,price:100}]}", ScreenshotLog.LoggedKill.class));
		log.finish();
		log = new Gson().fromJson(new Gson().toJson(log), ScreenshotLog.class);
		long start = DEC_1 + 13 * HOUR + 508_999;
		var rec = records(record("drops_NPC_Vorkath", "Vorkath", 25, start, start + HOUR, ORE, 25));
		var r = new Wrapped.Records(rec.getBosses(), rec.getPrices(), rec.getCanonical(), name -> ORE);
		for (var period : List.of(WrappedPeriod.month(YearMonth.of(2026, 12)), WrappedPeriod.year(2026)))
		{
			var card = replay(log, r, period);
			assertEquals(27, card.allKills());
			assertEquals(2700, card.allLoot());
		}
	}

	/**
	 * The Loot Tracker stamps a record when it first saves it, minutes after the kill: tracked kills from just before
	 * that stamp are the record's own.
	 */
	@Test
	public void trackedKillsJustBeforeARecordsFirstSaveAreInIt()
	{
		Trip trip = InsightsTest.trip("t", DEC_1 + HOUR, HOUR, 10, 100, 0, null);
		trip.getKills().get(0).getLoot().add(new ItemEntry(HILT, 1, 400_000_000L));
		long firstKill = trip.getKills().get(0).getEndedAt();
		var rec = records(record("drops_NPC_Vorkath", "Vorkath", 10, firstKill + 120_000, DEC_1 + 2 * HOUR + 60_000,
			995, 1000, HILT, 1));
		List<Trip> trips = List.of(trip, InsightsTest.trip("a", DEC_1 + 5 * DAY, HOUR, 0, 0, 0, null),
			InsightsTest.trip("b", DEC_1 + 6 * DAY, HOUR, 0, 0, 0, null));
		Wrapped card = Wrapped.of(List.of(new Wrapped.Source(vorkath, trips)), rec, null,
			WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, null, NOW, id -> "Item", id -> false);
		assertEquals(10, card.allKills());
		assertEquals(400_001_000L, card.allLoot());
		assertEquals(1, card.getTopDrops().get(0).getCount());
	}

	/**
	 * The save runs five minutes after the last one finished, so the first kill can be a little over five minutes old.
	 */
	@Test
	public void aFirstSaveJustOverFiveMinutesAfterTheKillStillCoversIt()
	{
		var log = new ScreenshotLog();
		for (int i = 0; i < 5; i++)
		{
			log.addLoot(new Gson().fromJson("{name:'Vorkath',killCount:" + (1 + i) + ",date:'Dec 1, 2026, 1:0" + i
				+ (i == 0 ? ":00" : ":30") + " PM',drops:[{id:" + (i == 0 ? HILT : ORE) + ",quantity:1,price:100}]}",
				ScreenshotLog.LoggedKill.class));
		}
		log.finish();
		long first = DEC_1 + 13 * HOUR + 301_000;
		var rec = records(record("drops_NPC_Vorkath", "Vorkath", 6, first, first + HOUR, ORE, 5, HILT, 1));
		var card = replay(log, rec, WrappedPeriod.month(YearMonth.of(2026, 12)));
		assertEquals(6, card.allKills());
		assertEquals(400_000_500L, card.allLoot());
	}

	@Test
	public void npcAndEventKeysShareOneWindowForPickerAndExport()
	{
		var npc = new AllTimePvm.Record(false, "Vorkath", 3, DEC_1, DEC_1 + HOUR, Map.of(995, 300));
		var event = new AllTimePvm.Record(true, "Vorkath", 2, NOW - HOUR, NOW, Map.of(995, 200));
		var data = new Wrapped.Records(AllTimePvm.bossRecords(Map.of("vorkath", 5), List.of(npc, event, npc),
			Map.of(), Map.of(), Map.of()), id -> 1, id -> id);
		var month = YearMonth.of(2026, 12);
		assertEquals(List.of(month), HomeView.of(List.of(), null, null, null, ZoneOffset.UTC, NOW, null, data).getMonths());
		var card = replay(null, data, WrappedPeriod.month(month));
		assertEquals(5, card.allKills());
		assertEquals(500, card.allLoot());
	}

	private static ScreenshotLog earlyBatch(int kills, boolean reset, boolean later)
	{
		var log = new ScreenshotLog();
		for (int i = 0; i < kills; i++)
		{
			int kc = reset && i == kills - 1 ? 1 : i + 1;
			log.addLoot(new Gson().fromJson("{name:'Vorkath',killCount:" + kc + ",date:'Dec 1, 2026, 1:0" + i
				+ ":00 PM',drops:[{id:" + (i == 0 ? HILT : ORE_NOTE) + ",quantity:1,price:100}]}", ScreenshotLog.LoggedKill.class));
		}
		if (later)
		{
			log.addLoot(new Gson().fromJson("{name:'Vorkath',killCount:7,date:'Dec 1, 2026, 6:00:00 PM',"
				+ "drops:[{id:" + ORE + ",quantity:1,price:100}]}", ScreenshotLog.LoggedKill.class));
		}
		log.finish();
		return new Gson().fromJson(new Gson().toJson(log), ScreenshotLog.class);
	}

	@Test
	public void partialClockShiftCountsTheUniqueOnceAndKeepsLaterKills()
	{
		long first = DEC_1 + 16 * HOUR;
		var data = records(record("drops_NPC_Vorkath", "Vorkath", 10, first, first + HOUR, ORE, 9, HILT, 1));
		var dec = WrappedPeriod.month(YearMonth.of(2026, 12));
		for (boolean later : new boolean[]{false, true})
		{
			var card = replay(earlyBatch(6, false, later), data, dec);
			assertTrue(card.isClockOverlap());
			assertEquals(later ? 11 : 10, card.allKills());
			assertEquals(later ? 400_001_000L : 400_000_900L, card.allLoot());
			assertEquals(1, card.getTopDrops().get(0).getCount());
		}
	}

	@Test
	public void fullLedgerCanSpanAnEarlierZoneAndLaterLocalSessions()
	{
		var log = new ScreenshotLog();
		logged(log, "Vorkath", 1, "Dec 1, 2026", HILT, 1);
		for (int i = 2; i <= 5; i++)
		{
			logged(log, "Vorkath", i, "Dec " + i + ", 2026", ORE, 1);
		}
		log.finish();
		long first = DEC_1 + 16 * HOUR + 600_000;
		var data = records(record("drops_NPC_Vorkath", "Vorkath", 5, first, NOW, ORE, 4, HILT, 1));
		var card = replay(log, data, WrappedPeriod.month(YearMonth.of(2026, 12)));
		assertTrue(card.isClockOverlap());
		assertEquals(5, card.allKills());
		assertEquals(400_000_400L, card.allLoot());
	}

	@Test
	public void partialSingleItemLogAlsoUsesTheClockWindow()
	{
		var log = new ScreenshotLog();
		for (int i = 1; i <= 6; i++)
		{
			logged(log, "Vorkath", i, "Dec 1, 2026", ORE, 1);
		}
		log.finish();
		long first = DEC_1 + 16 * HOUR + 600_000;
		var data = records(record("drops_NPC_Vorkath", "Vorkath", 10, first, first + HOUR, ORE, 10));
		var card = replay(log, data, WrappedPeriod.month(YearMonth.of(2026, 12)));
		assertTrue(card.isClockOverlap());
		assertEquals(10, card.allKills());
		assertEquals(1_000, card.allLoot());
	}

	@Test
	public void shiftedCountsRespectResetsDistinctSessionsAndDifferentRewards()
	{
		long first = DEC_1 + 16 * HOUR;
		var data = records(record("drops_NPC_Vorkath", "Vorkath", 10, first, first + HOUR, ORE, 9, HILT, 1));
		var dec = WrappedPeriod.month(YearMonth.of(2026, 12));
		assertEquals(16, replay(earlyBatch(6, true, false), data, dec).allKills());
		var different = records(record("drops_NPC_Vorkath", "Vorkath", 10, first, first + HOUR, ORE, 10));
		assertEquals(400_001_500L, replay(earlyBatch(6, false, false), different, dec).allLoot());
		var shortWindow = records(record("drops_NPC_Vorkath", "Vorkath", 10, first, first + 60_000, ORE, 9, HILT, 1));
		assertEquals(16, replay(earlyBatch(6, false, false), shortWindow, dec).allKills());
		for (int lag : new int[]{300, 301, 330, 360, 361})
		{
			var same = records(record("drops_NPC_Vorkath", "Vorkath", 5, first + lag * 1000L, first + HOUR, ORE, 4, HILT, 1));
			assertEquals(lag == 300 ? 5 : 10, replay(earlyBatch(5, false, false), same, dec).allKills());
		}
	}

	@Test
	public void partialClockShiftCannotQualifyThePickerWithDuplicateKills()
	{
		long first = DEC_1 + 16 * HOUR;
		var data = records(record("drops_NPC_Vorkath", "Vorkath", 4, first, first + HOUR, ORE, 3, HILT, 1));
		var log = earlyBatch(3, false, false);
		assertTrue(Wrapped.months(List.of(), log, data, ZoneOffset.UTC).isEmpty());
		assertNull(replay(log, data, WrappedPeriod.month(YearMonth.of(2026, 12))));
	}

	@Test
	public void firstSaveBoundaryAppliesToTrackedAndLoggedKills()
	{
		var dec = WrappedPeriod.month(YearMonth.of(2026, 12));
		for (int lag : new int[]{360, 361})
		{
			long first = DEC_1 + 13 * HOUR + lag * 1000L;
			var data = records(record("drops_NPC_Vorkath", "Vorkath", 5, first, first + HOUR, 995, 500, HILT, 1));
			var trip = InsightsTest.trip("x", DEC_1 + 12 * HOUR, HOUR, 1, 100, 0, null);
			var tracked = Wrapped.of(List.of(new Wrapped.Source(vorkath, List.of(trip))), data, null, dec, ZoneOffset.UTC,
				null, NOW, id -> "Item", id -> false);
			assertEquals(lag == 360 ? 5 : 6, tracked.allKills());
			assertEquals(lag == 360 ? 5 : 6, replay(earlyBatch(1, false, false), data, dec).allKills());
		}
	}

	@Test
	public void matchingLedgerAllowsLocalClockSkewButStillCountsLaterKills()
	{
		var log = new ScreenshotLog();
		for (int i = 1; i <= 5; i++)
		{
			logged(log, "Vorkath", i, "Dec 1, 2026", i == 1 ? HILT : ORE, 1);
		}
		log.finish();
		var dec = WrappedPeriod.month(YearMonth.of(2026, 12));
		long start = DEC_1 + 16 * HOUR + 600_000;
		var rec = records(record("drops_NPC_Vorkath", "Vorkath", 5, start, start + HOUR, ORE, 4, HILT, 1));
		var card = replay(log, rec, dec);
		assertEquals(5, card.allKills());
		assertEquals(400_000_400L, card.allLoot());
		var earlier = records(record("drops_NPC_Vorkath", "Vorkath", 5, DEC_1, DEC_1 + HOUR, ORE, 4, HILT, 1));
		assertEquals(10, replay(log, earlier, dec).allKills());
	}

	@Test
	public void reviewRepeatedKC()
	{
		var log = new ScreenshotLog();
		int[] counters = {1, 2, 3, 1, 2};
		for (int i : new int[]{5, 1, 4, 3, 2})
		{
			int kc = counters[i - 1];
			logged(log, "Vorkath", kc, "Dec " + i + ", 2026", ORE, 1);
			log.add("Boss Kills", "Vorkath(" + kc + ") 2026-12-0" + i + "_13-08-28.png");
		}
		log.finish();
		log = new Gson().fromJson(new Gson().toJson(log), ScreenshotLog.class);
		var range = log.ranges(false).get("Vorkath").get("2026-12");
		assertEquals(5, range.pictured);
		assertEquals(5, range.logged);
		assertTrue(log.resetIn("Vorkath", "2026-12"));
		assertTrue(log.resetIn("Vorkath", "2026"));
		var card = replay(log, records(), WrappedPeriod.month(YearMonth.of(2026, 12)));
		assertEquals(5, card.allKills());
		assertEquals(500, card.allLoot());
		assertEquals(0, card.getInferredKills());
	}

	@Test
	public void splitRewardsAcrossSecondsKeepAllItemsOncePerRun()
	{
		var log = new ScreenshotLog();
		for (int second : new int[]{4, 2, 3, 1, 2})
		{
			int kc = second == 3 ? 6 : 5;
			log.addLoot(new Gson().fromJson("{name:'Vorkath',killCount:" + kc + ",date:'Dec 1, 2026, 1:00:0"
				+ second + " PM',drops:[{id:" + ORE + ",quantity:1,price:100}]}", ScreenshotLog.LoggedKill.class));
			log.add("Boss Kills", "Vorkath(" + kc + ") 2026-12-01_13-00-0" + second + ".png");
		}
		log.finish();
		var range = log.ranges(false).get("Vorkath").get("2026-12");
		assertEquals(3, range.pictured);
		assertEquals(3, range.logged);
		assertEquals(4, log.getLoot().get("Vorkath").get("2026-12").getItems().get(ORE).getQuantity());
		assertTrue(log.resetIn("Vorkath", "2026-12"));
	}

	@Test
	public void reviewPickerAfterCap()
	{
		var log = new ScreenshotLog();
		for (int i = 1; i <= 5; i++)
		{
			logged(log, "Vorkath", -1, "Dec " + i + ", 2026", ORE, 1);
		}
		log.add("Boss Kills", "Vorkath(2) 2026-11-30_10-00-00.png");
		log.add("Boss Kills", "Vorkath(3) 2026-12-01_10-00-00.png");
		log.add("Boss Kills", "Vorkath(4) 2026-12-02_10-00-00.png");
		log.finish();
		var dec = YearMonth.of(2026, 12);
		for (int lifetime : new int[]{4, 5})
		{
			var data = records(new AllTimePvm.BossRecord("Vorkath", 0, SPRITE, Collections.singleton("drops_NPC_Vorkath"),
				5, lifetime, DEC_1 - DAY, NOW, Map.of()));
			boolean picked = HomeView.of(List.of(), null, null, null, ZoneOffset.UTC, NOW, log, data).getMonths().contains(dec);
			boolean available = replay(log, data, WrappedPeriod.month(dec)) != null;
			assertEquals(lifetime != 4, available);
			assertEquals(available, picked);
		}
	}

	@Test
	public void pickerIncludesSmallSnapshotWithSeparateLaterKills()
	{
		var data = records(record("drops_NPC_Vorkath", "Vorkath", 3, DEC_1, DEC_1 + HOUR));
		var log = shots("Vorkath", 4, 2, "2026-12-01");
		log.finish();
		var month = YearMonth.of(2026, 12);
		assertEquals(List.of(month), HomeView.of(List.of(), null, null, null, ZoneOffset.UTC, NOW, log, data).getMonths());
		assertEquals(5, replay(log, data, WrappedPeriod.month(month)).allKills());
	}
}
