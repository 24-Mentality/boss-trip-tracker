package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.boss.BossDefinition;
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
import java.util.List;
import org.junit.Test;

public class WrappedTest
{
	private static final long HOUR = 3_600_000L;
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

		// By time: Vorkath, the Maggot King, the Theatre. The best GP/hr needs an hour: the Maggot King's fang wins
		assertEquals(Arrays.asList("Vorkath", "Maggot King", "Theatre of Blood"),
			Arrays.asList(card.getTopBosses().get(0).getName(), card.getTopBosses().get(1).getName(), card.getTopBosses().get(2).getName()));
		assertEquals("Maggot King", card.getBestBoss().getName());
		assertEquals((42_000_000 - 400_000) / 2, card.getBestBoss().gpPerHour());
		assertEquals("Maggot King", card.getBestTrip().getBossName());
		assertEquals(mk1.getStartedAt(), card.getBestTrip().getStartedAt());
		assertEquals("Vorkath", card.getWorstDeath().getBossName());
		assertEquals(100_000, card.getWorstDeath().getCost());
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
		assertTrue(bare.getTopBosses().isEmpty());
		assertNull(bare.getBestBoss());
		assertNull(bare.getBestTrip());
		assertNull(bare.getBiggestDrop());
		assertNull(bare.getMostDeaths());
		assertNull(bare.getWorstDeath());
		assertNull(bare.getDriest());
		assertNull(bare.getBusiestDay());
		assertEquals(0, bare.uniqueCount());
		assertEquals("Maggot King", card.without(java.util.EnumSet.of(WrappedSection.BEST_TRIP)).getBestBoss().getName());
		assertEquals(1, card.uniqueCount());
		assertEquals(MaggotKingBoss.FANG, card.getUniques().get(0).getItemId());
		assertEquals(0, card.petCount());
		// Vorkath's 60 kills on the 5th
		assertEquals(LocalDate.of(2026, 12, 5), card.getBusiestDay().getDay());
		assertEquals(60, card.getBusiestDay().getKills());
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
		assertNull(thin.getWorstDeath());
		assertNull(thin.getDriest());
		assertNull(thin.getBusiestDay());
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

	private static Trip stomach(Trip trip)
	{
		for (Kill kill : trip.getKills())
		{
			kill.setChoice("STOMACH");
		}
		return trip;
	}
}
