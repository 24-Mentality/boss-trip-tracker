package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.KillContext;
import com.bosstriptracker.boss.MaggotKingBoss;
import com.bosstriptracker.boss.VorkathBoss;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.LuckTier;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripMath;
import com.google.common.collect.ImmutableMap;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Before;
import org.junit.Test;

/**
 * The optional highlights, each worked out by hand from three trips: two at the Maggot King on 2 and 3 December and
 * one at Vorkath on the 3rd.
 */
public class WrappedFactsTest
{
	private static final long HOUR = 3_600_000L;
	private static final long DAY = 24 * HOUR;
	// 2026-12-01 00:00 UTC
	private static final long DEC_1 = 1_796_083_200_000L;
	private static final int SHARK = 385;
	private static final int PRAYER = 2434;
	private static final int AIR = 556;
	private static final int SCYTHE = 22325;
	private static final int BOLTS = 9244;
	private static final int WHIP = 4151;
	private static final int GODSWORD = 11802;

	private final BossDefinition maggotKing = new MaggotKingBoss();
	private final BossDefinition vorkath = new VorkathBoss();
	private Trip first;
	private Trip second;
	private Trip dragon;
	private List<Wrapped.Source> sources;

	@Before
	public void trips()
	{
		// An hour, a kill every 6 minutes from 00:06; fangs on the 3rd and 6th kills; the 8th kill the quickest
		first = stomach(InsightsTest.trip("mk1", DEC_1 + DAY, HOUR, 10, 100_000, 0, 90_000L));
		first.getKills().get(2).getLoot().add(new ItemEntry(MaggotKingBoss.FANG, 1, 40_000_000));
		first.getKills().get(5).getLoot().add(new ItemEntry(MaggotKingBoss.FANG, 1, 40_000_000));
		first.getKills().get(7).setDurationMs(61_200L);
		first.getSupplies().add(new ItemEntry(SHARK, 12, 1_000));
		ItemEntry doses = new ItemEntry(PRAYER, 30, 2_500);
		doses.setPerDose(true);
		first.getSupplies().add(doses);
		first.getSupplies().add(new ItemEntry(AIR, 5_000, 5));
		first.getSupplies().add(ItemEntry.charges(SCYTHE, 500, 565, 300, 100));
		first.setWeaponHits(ImmutableMap.of(WHIP, 300, GODSWORD, 100));
		// The next day: a death between the 4th and 5th kills
		second = stomach(InsightsTest.trip("mk2", DEC_1 + 2 * DAY, HOUR, 10, 100_000, 0, 90_000L));
		InsightsTest.death(second, second.getStartedAt() + 27 * 60_000L, 0);
		// Vorkath that morning at 05:00: 20 kills in half an hour, at a loss
		dragon = InsightsTest.trip("v1", DEC_1 + 2 * DAY + 5 * HOUR, HOUR / 2, 20, 10_000, 0, 80_000L);
		dragon.getSupplies().add(new ItemEntry(BOLTS, 100, 4_000));
		sources = Arrays.asList(new Wrapped.Source(maggotKing, Arrays.asList(first, second)),
			new Wrapped.Source(vorkath, Collections.singletonList(dragon)));
	}

	private List<Wrapped.Fact> december()
	{
		return WrappedFacts.of(sources, WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC);
	}

	private static Wrapped.Fact fact(List<Wrapped.Fact> facts, WrappedSection section)
	{
		return facts.stream().filter(f -> f.getSection() == section).findFirst().orElse(null);
	}


	@Test
	public void luckIsTheUniquesAgainstTheKillsOwnRates()
	{
		Wrapped.Fact luck = fact(december(), WrappedSection.LUCK);
		double expected = 20 * maggotKing.anyUniqueChance(KillContext.of(first.getKills().get(0)))
			+ 20 * vorkath.anyUniqueChance(KillContext.of(dragon.getKills().get(0)));
		assertEquals(2, luck.getAmount());
		assertEquals(expected, luck.getChance(), 1e-9);
		// Two uniques with a fraction of one expected
		assertEquals(LuckTier.LUCKY_AS_RUCK, luck.getTier());
	}

	@Test
	public void money()
	{
		List<Wrapped.Fact> facts = december();
		long firstNet = TripMath.netProfit(first);
		assertEquals(81_000_000L - 12_000 - 75_000 - 25_000 - 1_500, firstNet);
		// One month has no best month: its most profitable day stands in that place
		Wrapped.Fact month = fact(facts, WrappedSection.BEST_MONTH);
		assertEquals(WrappedFacts.DAY_OF_MONTH, month.getDetail());
		assertEquals(LocalDate.of(2026, 12, 2), month.getDay());
		assertEquals(firstNet, month.getAmount());
	}

	@Test
	public void aYearHasABestMonth()
	{
		Trip november = stomach(InsightsTest.trip("nov", DEC_1 - 5 * DAY, HOUR, 5, 100_000, 0, null));
		List<Wrapped.Fact> facts = WrappedFacts.of(
			Arrays.asList(new Wrapped.Source(maggotKing, Arrays.asList(november, first, second)), sources.get(1)),
			WrappedPeriod.year(2026), ZoneOffset.UTC);
		Wrapped.Fact month = fact(facts, WrappedSection.BEST_MONTH);
		assertNull(month.getDetail());
		assertEquals(LocalDate.of(2026, 12, 1), month.getDay());
		assertEquals(TripMath.netProfit(first) + TripMath.netProfit(second) + TripMath.netProfit(dragon), month.getAmount());
	}

	@Test
	public void luckSaysWhichTailItIsIn()
	{
		assertEquals(-0.02, WrappedFacts.tail(0.02, 0.99), 1e-12);
		assertEquals(0.03, WrappedFacts.tail(0.99, 0.03), 1e-12);
		assertEquals(0, WrappedFacts.tail(0.5, 0.6), 1e-12);
		// Two fangs in twenty kills: among the luckiest
		double tail = fact(december(), WrappedSection.LUCK).getTail();
		assertTrue(tail > 0 && tail < 0.01);
	}

	/**
	 * A fact with nothing behind it is left out: no supplies, uniques or weapons here.
	 */
	@Test
	public void nothingToSayIsLeftOut()
	{
		Trip plain = InsightsTest.trip("p", DEC_1 + DAY, HOUR, 3, 100_000, 0, null);
		List<Wrapped.Fact> facts = WrappedFacts.of(Collections.singletonList(new Wrapped.Source(vorkath, Collections.singletonList(plain))),
			WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC);
		// Too few kills to say anything about luck; the month's best day is there
		assertNull(fact(facts, WrappedSection.LUCK));
		assertNotNull(fact(facts, WrappedSection.BEST_MONTH));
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
