package com.bosstriptracker.view;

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
			new Wrapped.Source(vorkath, Arrays.asList(v1, v2, open)), new Wrapped.Source(theatre, Collections.singletonList(raid))),
			WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, "Example Name", NOW, id -> "Item " + id);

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
		Wrapped bare = card.without(java.util.EnumSet.allOf(WrappedSection.class));
		assertEquals(card.getNet(), bare.getNet());
		assertEquals(card.getDeaths(), bare.getDeaths());
		assertNull(bare.getBestBoss());
		assertNull(bare.getBestTrip());
		assertNull(bare.getBiggestDrop());
		assertNull(bare.getMostDeaths());
		assertNull(bare.getDriest());
		assertTrue(bare.getLootByBoss().isEmpty());
		// The header keeps the boss fought longest
		assertEquals(vorkath.getIconItemId(), bare.getIconItemId());
		assertTrue(bare.getTopDrops().isEmpty());
		assertEquals("Maggot King", card.without(java.util.EnumSet.of(WrappedSection.BEST_TRIP)).getBestBoss().getName());
		assertEquals(1, card.getTopDrops().size());
		assertEquals(MaggotKingBoss.FANG, card.getTopDrops().get(0).getItemId());
		assertEquals(0, card.petCount());
		// A valuable drop is listed with its name, its boss and what it was worth when it dropped
		Wrapped.Drop fang = card.getTopDrops().get(0);
		assertEquals("Item " + MaggotKingBoss.FANG, fang.getItemName());
		assertEquals("Maggot King", fang.getBossName());
		assertEquals(1, fang.getCount());
		assertEquals(40_000_000, fang.getValue());
		// Loot by boss needs no Loot Tracker record: the tracked trips' own, most first, none of it marked
		assertEquals("Maggot King", card.getLootByBoss().get(0).getName());
		assertTrue(card.getLootByBoss().stream().noneMatch(Wrapped.LootLine::hasRecordLoot));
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
		Wrapped card = Wrapped.of(Collections.singletonList(new Wrapped.Source(maggotKing, Arrays.asList(mk1, mk2, mk3))),
			WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, "Example Name", NOW, id -> "Item " + id);
		Wrapped.Fact back = fact(card, WrappedSection.RETURN_ON_SUPPLIES);
		assertEquals(600_000, back.getAmount());
		assertEquals(43_000_000, back.getOther());
		assertEquals(43_000_000 / 600_000.0, back.getChance(), 1e-9);
		// One fang isn't "most of one"
		assertNull(fact(card, WrappedSection.MOST_OF_ONE_UNIQUE));

		mk2.getKills().get(0).getLoot().add(new ItemEntry(MaggotKingBoss.FANG, 1, 41_000_000));
		card = Wrapped.of(Collections.singletonList(new Wrapped.Source(maggotKing, Arrays.asList(mk1, mk2, mk3))),
			WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, "Example Name", NOW, id -> "Item " + id);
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

	/**
	 * Ranks read from a hiscore tracker join the card's highlights in their own places.
	 */
	@Test
	public void hiscoreRanksJoinTheHighlights()
	{
		Trip mk1 = stomach(InsightsTest.trip("mk1", DEC_1 + 2 * DAY, HOUR, 10, 100_000, 200_000, 100_000L));
		Trip mk2 = stomach(InsightsTest.trip("mk2", DEC_1 + 3 * DAY, HOUR, 10, 100_000, 200_000, 100_000L));
		Trip mk3 = stomach(InsightsTest.trip("mk3", DEC_1 + 4 * DAY, HOUR, 10, 100_000, 200_000, 100_000L));
		Wrapped card = Wrapped.of(Collections.singletonList(new Wrapped.Source(maggotKing, Arrays.asList(mk1, mk2, mk3))),
			WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, "Example Name", NOW, id -> "Item " + id);
		assertEquals(LocalDate.of(2026, 12, 1), card.getFrom());
		// The first day after the month
		assertEquals(LocalDate.of(2027, 1, 1), card.getUntil());
		assertTrue(!card.isYear());
		HiscoreRanks ranks = new HiscoreRanks(Arrays.asList(
			new HiscoreRanks.Boss("maggot_king", 1_043, 1_204, 30, 1_500),
			new HiscoreRanks.Boss("vorkath", 4_342, 80_000, 0, 79_000)));
		Wrapped with = card.withFacts(ranks.facts(HiscoreRanks.namer(Collections.singletonList("Maggot King"))));
		assertEquals(296, fact(with, WrappedSection.RANK_GAINED).getAmount());
		assertEquals(1_204, fact(with, WrappedSection.BEST_RANK).getAmount());
		// In the sections' order still
		List<WrappedSection> order = new ArrayList<>();
		with.getFacts().forEach(f -> order.add(f.getSection()));
		List<WrappedSection> sorted = new ArrayList<>(order);
		Collections.sort(sorted);
		assertEquals(sorted, order);
		// Both ranks are the Maggot King's: the second gives way
		assertEquals(Collections.singletonList(WrappedSection.RANK_GAINED),
			with.listed(EnumSet.of(WrappedSection.RANK_GAINED, WrappedSection.BEST_RANK)));
		// Asked again, the new ranks replace the old
		Wrapped again = with.withFacts(new HiscoreRanks(Collections.singletonList(
			new HiscoreRanks.Boss("maggot_king", 1_050, 1_100, 37, 1_500))).facts(name -> "Maggot King"));
		assertEquals(400, fact(again, WrappedSection.RANK_GAINED).getAmount());
		assertEquals(1, again.getFacts().stream().filter(f -> f.getSection() == WrappedSection.RANK_GAINED).count());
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
			new Wrapped.Source(vorkath, Collections.singletonList(v))), WrappedPeriod.month(YearMonth.of(2026, 12)),
			ZoneOffset.UTC, null, NOW, id -> "Item " + id);
		double vorkathChance = Math.pow(1 - vorkath.anyUniqueChance(KillContext.DEFAULT), 60);
		assertEquals(vorkathChance < maggot.getChance() ? "Vorkath" : "Maggot King", card.getDriest().getBossName());
		// Tracking began on 1 December, inside the month
		assertEquals(Long.valueOf(DEC_1), card.getTrackedSince());
	}

	@Test
	public void takeEggsKillsAndBossesWithoutRatesHaveNoStreak()
	{
		Trip eggs = InsightsTest.trip("eggs", DEC_1, HOUR, 5, 1, 1, null);
		for (Kill kill : eggs.getKills())
		{
			kill.setChoice("EGGS");
		}
		assertNull(Wrapped.driest(maggotKing, Collections.singletonList(eggs)));
		assertNull(Wrapped.driest(new FracturedArchiveBoss(), Collections.singletonList(InsightsTest.trip("r", DEC_1, HOUR, 1, 1, 1, null))));
	}

	@Test
	public void tooFewTripsMakeNoCard()
	{
		List<Trip> two = Arrays.asList(InsightsTest.trip("a", DEC_1, HOUR, 1, 1, 1, null), InsightsTest.trip("b", DEC_1 + DAY, HOUR, 1, 1, 1, null));
		List<Wrapped.Source> sources = Collections.singletonList(new Wrapped.Source(vorkath, two));
		assertNull(Wrapped.of(sources, WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, null, NOW, id -> null));
		assertNull(Wrapped.of(sources, WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> null));

		List<Trip> ten = new ArrayList<>();
		for (int i = 0; i < 10; i++)
		{
			ten.add(InsightsTest.trip("t" + i, DEC_1 + i * DAY, HOUR / 4, 0, 0, 5_000, null));
		}
		// Ten trips with no kills, deaths or uniques: a card with only its totals
		Wrapped thin = Wrapped.of(Collections.singletonList(new Wrapped.Source(vorkath, ten)), WrappedPeriod.year(2026),
			ZoneOffset.UTC, null, NOW, id -> "Item " + id);
		assertNotNull(thin);
		assertEquals("2026 Wrapped", thin.getTitle());
		assertNull(thin.getBestBoss());
		assertNull(thin.getBestTrip());
		assertNull(thin.getDriest());
		assertEquals(0, thin.getUnits().size());
		assertEquals(-50_000, thin.getNet());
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
				id -> id > 20_000 ? id * 1_000L : 0L, id -> id),
			WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> null);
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
		Wrapped card = Wrapped.of(Collections.singletonList(new Wrapped.Source(maggotKing, decemberTrips())), records,
			WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> "Item " + id);

		long tracked = 100 * 100_000L + 40_000_000 + 500;
		assertEquals(tracked, card.getLoot());
		assertEquals(tracked, card.getNet());
		assertEquals(10 * HOUR, card.getActiveMs());
		long maggot = 50_000_000L + 6 * 90_000_000L + 3 * 100L;
		long kree = 400_000_000L + 1_000_000L;
		assertTrue(card.hasRecords());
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
		assertTrue(card.withDropTiles(true).isDropTiles());

		assertEquals(2, card.getLootByBoss().size());
		Wrapped.LootLine first = card.getLootByBoss().get(0);
		assertEquals("Maggot King", first.getName());
		assertEquals(tracked + maggot, first.getLoot());
		assertEquals(1_000, first.getKills());
		assertEquals(100, first.getTrackedKills());
		assertEquals(maggotKing.getIconItemId(), first.getIconItemId());
		Wrapped.LootLine second = card.getLootByBoss().get(1);
		assertEquals("Kree'arra", second.getName());
		assertEquals(kree, second.getLoot());
		assertEquals(57, second.getKills());
		assertEquals(0, second.getTrackedKills());
		// No icon of its own: its dearest drop
		assertEquals(HILT, second.getIconItemId());

		// First killed this year: the record began in it (the Yama one too, though it runs on past the year)
		Wrapped.Fact fresh = card.getFacts().stream().filter(f -> f.getSection() == WrappedSection.NEW_BOSSES).findFirst().get();
		assertEquals(Arrays.asList("Maggot King", "Kree'arra", "Yama"), fresh.getNames());
		assertEquals(3, fresh.getAmount());
		// The facts come in the sections' order, and unticking one takes it off
		List<WrappedSection> order = new ArrayList<>();
		card.getFacts().forEach(f -> order.add(f.getSection()));
		List<WrappedSection> sorted = new ArrayList<>(order);
		Collections.sort(sorted);
		assertEquals(sorted, order);
		assertTrue(card.without(EnumSet.of(WrappedSection.NEW_BOSSES)).getFacts().stream()
			.noneMatch(f -> f.getSection() == WrappedSection.NEW_BOSSES));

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
					Collections.emptyMap())), id -> 0, id -> id),
			WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> null);
		Wrapped.Fact fresh = card.getFacts().stream().filter(f -> f.getSection() == WrappedSection.NEW_BOSSES).findFirst().get();
		assertEquals(Collections.singletonList("Yama"), fresh.getNames());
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
			records(record("drops_NPC_Maggot King", "Maggot King", 80, began, NOW, 995, 8_000_000, MaggotKingBoss.FANG, 1)),
			WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> null);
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
		Wrapped plain = Wrapped.of(sources, WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> null);
		Wrapped same = Wrapped.of(sources,
			records(record("drops_NPC_Maggot King", "Maggot King", 100, DEC_1, NOW, 995, 10_000_000, MaggotKingBoss.FANG, 1, ORE, 5)),
			WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> null);
		// But for the boss now counting as first killed this year
		assertEquals(plain, same.toBuilder().facts(plain.getFacts()).build());
		// The most valuable drops are the ones worth 1M or more apiece: the fang, not the coins or the ore
		assertEquals(1, same.getTopDrops().size());
		assertEquals(MaggotKingBoss.FANG, same.getTopDrops().get(0).getItemId());
		assertTrue(same.getFacts().stream().anyMatch(f -> f.getSection() == WrappedSection.NEW_BOSSES));
		assertTrue(plain.getFacts().stream().noneMatch(f -> f.getSection() == WrappedSection.NEW_BOSSES));
		assertEquals(1, same.getLootByBoss().size());
		assertTrue(!same.getLootByBoss().get(0).hasRecordLoot());
		assertEquals(same.getLoot(), same.allLoot());

		// The record began in July: December alone can't be told apart from it
		Wrapped month = Wrapped.of(sources,
			records(record("drops_NPC_Maggot King", "Maggot King", 1_000, DEC_1 - 153 * DAY, NOW, 995, 60_000_000)),
			WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, null, NOW, id -> null);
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
			records(record(doom.getAllTimeSources().get(0).getLootTrackerKey(), "Doom of Mokhaiotl", 12, DEC_1, NOW, 995, 8_000_000)),
			WrappedPeriod.year(2026), ZoneOffset.UTC, null, NOW, id -> null);
		assertEquals(12 * 7 - 70, card.getRecordKills());
		assertEquals(1_000_000L, card.getRecordLoot());
		assertEquals("delves", card.getLootByBoss().get(0).getWords().units());
	}

	private static Trip stomach(Trip trip)
	{
		for (Kill kill : trip.getKills())
		{
			kill.setChoice("STOMACH");
		}
		return trip;
	}
}
