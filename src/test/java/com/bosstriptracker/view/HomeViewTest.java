package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.MaggotKingBoss;
import com.bosstriptracker.boss.TheatreOfBloodBoss;
import com.bosstriptracker.boss.VorkathBoss;
import com.bosstriptracker.model.Trip;
import com.google.common.collect.ImmutableMap;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;

public class HomeViewTest
{
	private static final long HOUR = 3_600_000L;
	private static final long DAY = 24 * HOUR;
	// Tuesday 2026-12-01 00:00 UTC
	private static final long DEC_1 = 1_796_083_200_000L;
	// Wednesday 9 December, noon: the week began on Monday the 7th
	private static final long NOW = DEC_1 + 8 * DAY + 12 * HOUR;

	private final BossDefinition maggotKing = new MaggotKingBoss();
	private final BossDefinition vorkath = new VorkathBoss();
	private final BossDefinition theatre = new TheatreOfBloodBoss();

	@Test
	public void totalsTakeEveryBossesFinishedTrips()
	{
		// November: 10 kills, 1M of loot, 200k of supplies
		Trip old = InsightsTest.trip("old", DEC_1 - 5 * DAY, HOUR, 10, 100_000, 200_000, null);
		// Early December, before this week: 20 kills and a death that cost 100k
		Trip early = InsightsTest.trip("early", DEC_1 + 2 * DAY, 2 * HOUR, 20, 150_000, 400_000, null);
		InsightsTest.death(early, early.getStartedAt() + 1_000, 100_000);
		// This week: Monday at one in the morning, and a raid on Tuesday that lost money
		Trip monday = InsightsTest.trip("monday", DEC_1 + 6 * DAY + HOUR, HOUR, 5, 100_000, 50_000, null);
		Trip raid = InsightsTest.trip("raid", DEC_1 + 7 * DAY, HOUR / 2, 1, 10_000, 300_000, null);
		// In progress: left out everywhere
		Trip open = InsightsTest.trip("open", NOW - HOUR, HOUR, 3, 5_000_000, 0, null);
		open.setEndedAt(null);

		HomeView home = HomeView.of(Arrays.asList(
			new Wrapped.Source(maggotKing, Arrays.asList(old, monday, open)),
			new Wrapped.Source(vorkath, Collections.singletonList(early)),
			new Wrapped.Source(theatre, Collections.singletonList(raid))), null, null, null, ZoneOffset.UTC, NOW);

		assertEquals(4, home.getTrips());
		assertEquals(36, home.getKills());
		assertEquals(4 * HOUR + HOUR / 2, home.getActiveMs());
		assertEquals(1, home.getDeaths());
		long oldNet = 1_000_000 - 200_000;
		long earlyNet = 3_000_000 - 400_000 - 100_000;
		long mondayNet = 500_000 - 50_000;
		long raidNet = 10_000 - 300_000;
		assertEquals(oldNet + earlyNet + mondayNet + raidNet, home.getNet());
		assertEquals(Long.valueOf(old.getStartedAt()), home.getTrackedSince());

		// The week is from Monday, the month from the 1st
		assertEquals(new HomeView.Period(2, 6, mondayNet + raidNet, HOUR + HOUR / 2), home.getWeek());
		assertEquals(new HomeView.Period(3, 26, earlyNet + mondayNet + raidNet, 3 * HOUR + HOUR / 2), home.getMonth());
		assertEquals((mondayNet + raidNet) * 2 / 3, home.getWeek().gpPerHour());

		// Newest first, each with its boss and that boss's word for a kill
		assertEquals(Arrays.asList("raid", "monday", "early", "old"),
			home.getRecentTrips().stream().map(HomeView.TripLine::getTripId).collect(Collectors.toList()));
		HomeView.TripLine newest = home.getRecentTrips().get(0);
		assertEquals(theatre.getId(), newest.getBossId());
		assertEquals("1 raid", newest.getWords().count(newest.getKills()));
		assertEquals(raidNet, newest.getNet());

		// Each boss's tracked trips together, by its name: the Maggot King's two finished ones
		assertEquals(3, home.getTrackedBosses().size());
		HomeView.BossLine second = home.getTrackedBosses().get(maggotKing.getDisplayName());
		assertEquals(maggotKing.getId(), second.getBossId());
		assertEquals(2, second.getTrips());
		assertEquals(15, second.getKills());
		assertEquals(oldNet + mondayNet, second.getNet());
		assertEquals((oldNet + mondayNet) / 2, second.gpPerHour());

		assertEquals(vorkath.getId(), home.getBossIds().get(vorkath.getDisplayName()));

		// RuneLite's records couldn't be read
		assertNull(home.getAllTime());
		assertNull(home.getBossKills());
		assertNull(home.getAllLoot());
		assertNull(home.getLuckiest());
		assertNull(home.getDriest());
	}

	@Test
	public void onlyTheNewestFiveTripsAndTheTopFiveBosses()
	{
		List<Trip> trips = new ArrayList<>();
		for (int i = 0; i < 8; i++)
		{
			trips.add(InsightsTest.trip("t" + i, DEC_1 + i * HOUR, HOUR / 2, 1, 1_000, 0, null));
		}
		HomeView home = HomeView.of(Collections.singletonList(new Wrapped.Source(maggotKing, trips)), null, null, null, ZoneOffset.UTC, NOW);
		assertEquals(Arrays.asList("t7", "t6", "t5", "t4", "t3"),
			home.getRecentTrips().stream().map(HomeView.TripLine::getTripId).collect(Collectors.toList()));
		assertEquals(8, home.getTrips());
		assertEquals(1, home.getTrackedBosses().size());
	}

	/**
	 * The months a Wrapped card can be made of are the ones with three finished trips, latest first; the drops of the
	 * month and of the year are their cards', and only this month's and this year's.
	 */
	@Test
	public void theMonthsToPickFromAndTheDropsOfTheMonthAndYear()
	{
		List<Trip> trips = new ArrayList<>();
		for (int i = 0; i < 3; i++)
		{
			trips.add(InsightsTest.trip("dec" + i, DEC_1 + i * DAY, HOUR, 1, 100_000, 0, null));
		}
		for (int i = 0; i < 4; i++)
		{
			trips.add(InsightsTest.trip("nov" + i, DEC_1 - (10 + i) * DAY, HOUR, 1, 100_000, 0, null));
		}
		for (int i = 0; i < 2; i++)
		{
			trips.add(InsightsTest.trip("oct" + i, DEC_1 - (40 + i) * DAY, HOUR, 1, 100_000, 0, null));
		}
		// A trip still open isn't one of October's three
		Trip open = InsightsTest.trip("open", DEC_1 - 42 * DAY, HOUR, 1, 100_000, 0, null);
		open.setEndedAt(null);
		open.setEndReason(null);
		trips.add(open);
		List<Wrapped.Source> sources = Collections.singletonList(new Wrapped.Source(maggotKing, trips));
		Wrapped.DropLine ofYear = new Wrapped.DropLine(1, "Elder venator fang", "Maggot King", 92_000_000L, DEC_1 - 10 * DAY, 1_043);
		Wrapped.DropLine ofMonth = new Wrapped.DropLine(2, "Crimson kisten", "Maggot King", 30_000_000L, null, null);
		Wrapped year = Wrapped.builder().year(true).from(LocalDate.of(2026, 1, 1)).until(LocalDate.of(2027, 1, 1))
			.units(ImmutableMap.of("kills", 9)).biggestDrop(ofYear).build();
		Wrapped month = Wrapped.builder().year(false).from(LocalDate.of(2026, 12, 1)).until(LocalDate.of(2027, 1, 1))
			.units(ImmutableMap.of("kills", 3)).biggestDrop(ofMonth).build();

		HomeView home = HomeView.of(sources, null, year, month, ZoneOffset.UTC, NOW);
		assertEquals(Arrays.asList(YearMonth.of(2026, 12), YearMonth.of(2026, 11)), home.getMonths());
		assertEquals(ofYear, home.getDropOfYear());
		assertEquals(ofMonth, home.getDropOfMonth());

		// Another month's card, or none, leaves the month without a drop; the year likewise
		Wrapped november = month.toBuilder().from(LocalDate.of(2026, 11, 1)).until(LocalDate.of(2026, 12, 1)).build();
		assertNull(HomeView.of(sources, null, year, november, ZoneOffset.UTC, NOW).getDropOfMonth());
		assertNull(HomeView.of(sources, null, year, null, ZoneOffset.UTC, NOW).getDropOfMonth());
		assertNull(HomeView.of(sources, null, null, month, ZoneOffset.UTC, NOW).getDropOfYear());
		assertEquals(ofMonth, HomeView.of(sources, null, null, month, ZoneOffset.UTC, NOW).getDropOfMonth());
	}

	@Test
	public void nothingTrackedYet()
	{
		// A boss with no trips, and one with only a trip in progress, aren't listed
		Trip open = InsightsTest.trip("open", NOW - HOUR, HOUR, 3, 5_000, 0, null);
		open.setEndedAt(null);
		HomeView home = HomeView.of(Arrays.asList(new Wrapped.Source(maggotKing, Collections.emptyList()),
			new Wrapped.Source(vorkath, Collections.singletonList(open))), null, null, null, ZoneOffset.UTC, NOW);
		assertEquals(0, home.getTrips());
		assertNull(home.getTrackedSince());
		assertEquals(Collections.emptyList(), home.getRecentTrips());
		assertEquals(Collections.emptyMap(), home.getTrackedBosses());
		assertEquals(new HomeView.Period(0, 0, 0, 0), home.getWeek());
		assertEquals(0, home.getMonth().gpPerHour());
	}

	/**
	 * Boss kills and loot are RuneLite's own, which count kills on any client: two raids done where this plugin
	 * wasn't running are still there, though no trip was tracked.
	 */
	@Test
	public void bossKillsAndLootComeFromRuneLitesRecords()
	{
		int fang = 101;
		List<AllTimePvm.Luck> luck = Arrays.asList(
			new AllTimePvm.Luck("Vorkath", 3, 0.6, 0.997, 0.03, false),
			new AllTimePvm.Luck("Maggot King", 2, 5.2, 0.04, 0.99, false));
		AllTimePvm records = AllTimePvm.of(ImmutableMap.of("vorkath", 40, "fractured archive", 2), Collections.emptyMap(),
			Arrays.asList(new AllTimePvm.Record(false, "Vorkath", 40, 5_000, 9_000, ImmutableMap.of(fang, 3)),
				new AllTimePvm.Record(true, "Fractured Archive", 2, 7_000, 8_000, ImmutableMap.of(fang, 1))),
			ImmutableMap.of("vorkath", "Vorkath"), Collections.emptyMap(), ImmutableMap.of("drops_EVENT_Fractured Archive", 555),
			Collections.emptyList(), id -> 1_000_000L, id -> "Item " + id, null, NOW, luck);

		// Vorkath is tracked here, with no trip yet; the Maggot King isn't among the bosses given
		HomeView home = HomeView.of(Collections.singletonList(new Wrapped.Source(vorkath, Collections.emptyList())), records, null, null,
			ZoneOffset.UTC, NOW);
		assertEquals(0, home.getTrips());
		assertEquals(Integer.valueOf(42), home.getBossKills());
		assertEquals(Integer.valueOf(2), home.getBosses());
		assertEquals(Long.valueOf(4_000_000), home.getAllLoot());
		assertEquals(Long.valueOf(5_000), home.getLootSince());
		// The all-time card itself is handed on: its lists are the Home page's
		assertEquals(records, home.getAllTime());
		assertEquals("Vorkath", home.getAllTime().getTopLoot().get(0).getName());
		// A luck line knows its boss, for the icon and the click, when it is one tracked here
		assertEquals(new HomeView.Luck(vorkath.getId(), "Vorkath", vorkath.getIconItemId(), 3, 0.6, 0.03), home.getLuckiest());
		assertEquals(new HomeView.Luck(null, "Maggot King", 0, 2, 5.2, 0.04), home.getDriest());
	}
}
