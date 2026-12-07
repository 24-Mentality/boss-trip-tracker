package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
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
		return WrappedFacts.of(sources, WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC,
			id -> id == PRAYER ? "Prayer potion(4)" : "Item " + id, id -> id == SHARK);
	}

	private static Wrapped.Fact fact(List<Wrapped.Fact> facts, WrappedSection section)
	{
		return facts.stream().filter(f -> f.getSection() == section).findFirst().orElse(null);
	}

	@Test
	public void speedAndStreaks()
	{
		List<Wrapped.Fact> facts = december();
		Wrapped.Fact fastest = fact(facts, WrappedSection.FASTEST_KILL);
		assertEquals("Maggot King", fastest.getName());
		assertEquals(61_200L, fastest.getAmount());
		assertEquals("kill", fastest.getWords().getUnit());
		assertEquals(Long.valueOf(first.getKills().get(7).getEndedAt()), fastest.getAt());
		// Vorkath's 20 without a death beat the Maggot King's ten and four more before one
		Wrapped.Fact deathless = fact(facts, WrappedSection.DEATHLESS_RUN);
		assertEquals("Vorkath", deathless.getName());
		assertEquals(20, deathless.getAmount());
		// A death halfway through Vorkath's trip leaves runs of ten
		InsightsTest.death(dragon, dragon.getStartedAt() + 15 * 60_000L + 1, 0);
		deathless = fact(december(), WrappedSection.DEATHLESS_RUN);
		assertEquals("Maggot King", deathless.getName());
		assertEquals(14, deathless.getAmount());
		Wrapped.Fact biggest = fact(facts, WrappedSection.BIGGEST_TRIP);
		assertEquals("Vorkath", biggest.getName());
		assertEquals(20, biggest.getAmount());
		assertEquals(Long.valueOf(dragon.getStartedAt()), biggest.getAt());
	}

	/**
	 * The second fang came three kills after the first; the first has no known start, so it can't be the luckiest.
	 */
	@Test
	public void theLuckiestDropIsTheOneSoonestAfterTheLast()
	{
		Wrapped.Fact luckiest = fact(december(), WrappedSection.LUCKIEST_DROP);
		double rate = maggotKing.anyUniqueChance(KillContext.of(first.getKills().get(0)));
		assertEquals(MaggotKingBoss.FANG, luckiest.getItemId());
		assertEquals("Maggot King", luckiest.getDetail());
		assertEquals(3, luckiest.getAmount());
		assertEquals(1 - Math.pow(1 - rate, 3), luckiest.getChance(), 1e-12);

		first.getKills().get(5).getLoot().removeIf(e -> e.getItemId() == MaggotKingBoss.FANG);
		assertNull(fact(december(), WrappedSection.LUCKIEST_DROP));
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
		Wrapped.Fact bestDay = fact(facts, WrappedSection.BEST_DAY);
		assertEquals(LocalDate.of(2026, 12, 2), bestDay.getDay());
		assertEquals(firstNet, bestDay.getAmount());
		Wrapped.Fact rate = fact(facts, WrappedSection.BEST_TRIP_RATE);
		assertEquals("Maggot King", rate.getName());
		assertEquals(firstNet, rate.getAmount());
		Wrapped.Fact worst = fact(facts, WrappedSection.WORST_TRIP);
		assertEquals("Vorkath", worst.getName());
		assertEquals(200_000L - 400_000L, worst.getAmount());
		// 113,500 over 20 kills against 400,000 over 20
		Wrapped.Fact cheapest = fact(facts, WrappedSection.CHEAPEST_BOSS);
		assertEquals("Maggot King", cheapest.getName());
		assertEquals(5_675, cheapest.getAmount());
		// One month has no best month
		assertNull(fact(facts, WrappedSection.BEST_MONTH));
	}

	@Test
	public void aYearHasABestMonth()
	{
		Trip november = stomach(InsightsTest.trip("nov", DEC_1 - 5 * DAY, HOUR, 5, 100_000, 0, null));
		List<Wrapped.Fact> facts = WrappedFacts.of(
			Arrays.asList(new Wrapped.Source(maggotKing, Arrays.asList(november, first, second)), sources.get(1)),
			WrappedPeriod.year(2026), ZoneOffset.UTC, id -> null, id -> false);
		Wrapped.Fact month = fact(facts, WrappedSection.BEST_MONTH);
		assertEquals(LocalDate.of(2026, 12, 1), month.getDay());
		assertEquals(TripMath.netProfit(first) + TripMath.netProfit(second) + TripMath.netProfit(dragon), month.getAmount());
	}

	@Test
	public void supplies()
	{
		List<Wrapped.Fact> facts = december();
		// Runes and bolts are neither food nor potion; 30 doses beat 12 sharks
		Wrapped.Fact most = fact(facts, WrappedSection.MOST_USED_SUPPLY);
		assertEquals("Prayer potion", most.getName());
		assertEquals(30, most.getAmount());
		assertEquals("doses", most.getDetail());
		Wrapped.Fact bill = fact(facts, WrappedSection.SUPPLY_BILL);
		assertEquals(BOLTS, bill.getItemId());
		assertEquals(400_000L, bill.getAmount());
		Wrapped.Fact charges = fact(facts, WrappedSection.CHARGES_USED);
		assertEquals(SCYTHE, charges.getItemId());
		assertEquals(500, charges.getAmount());
	}

	@Test
	public void habits()
	{
		List<Wrapped.Fact> facts = december();
		Wrapped.Fact weapon = fact(facts, WrappedSection.FAVOURITE_WEAPON);
		assertEquals(WHIP, weapon.getItemId());
		assertEquals(0.75, weapon.getChance(), 1e-12);
		// Vorkath's 20 kills were all between 05:00 and 06:00
		Wrapped.Fact hour = fact(facts, WrappedSection.BUSIEST_HOUR);
		assertEquals(Integer.valueOf(5), hour.getHour());
		assertEquals(20, hour.getAmount());
		// The 3rd: an hour at the Maggot King and half an hour at Vorkath
		Wrapped.Fact longest = fact(facts, WrappedSection.LONGEST_DAY);
		assertEquals(LocalDate.of(2026, 12, 3), longest.getDay());
		assertEquals(HOUR + HOUR / 2, longest.getAmount());
	}

	/**
	 * A fact with nothing behind it is left out: no supplies, deaths, uniques, weapons or kill times here, and one
	 * boss has nothing to be cheaper than.
	 */
	@Test
	public void nothingToSayIsLeftOut()
	{
		Trip plain = InsightsTest.trip("p", DEC_1 + DAY, HOUR, 3, 100_000, 0, null);
		List<Wrapped.Fact> facts = WrappedFacts.of(Collections.singletonList(new Wrapped.Source(vorkath, Collections.singletonList(plain))),
			WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, id -> null, id -> false);
		for (WrappedSection section : new WrappedSection[]{WrappedSection.FASTEST_KILL, WrappedSection.LUCKIEST_DROP,
			WrappedSection.MOST_USED_SUPPLY, WrappedSection.SUPPLY_BILL, WrappedSection.CHARGES_USED, WrappedSection.FAVOURITE_WEAPON,
			WrappedSection.WORST_TRIP, WrappedSection.CHEAPEST_BOSS, WrappedSection.BEST_MONTH, WrappedSection.LUCK})
		{
			assertNull(section.name(), fact(facts, section));
		}
		assertNotNull(fact(facts, WrappedSection.DEATHLESS_RUN));
		assertNotNull(fact(facts, WrappedSection.BEST_DAY));
		assertEquals("Prayer potion", WrappedFacts.plain("Prayer potion(4)"));
		assertEquals("Shark", WrappedFacts.plain("Shark"));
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
