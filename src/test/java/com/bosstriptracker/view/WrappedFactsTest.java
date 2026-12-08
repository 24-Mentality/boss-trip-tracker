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
		// One month has no best month: its most profitable day stands in that place
		Wrapped.Fact month = fact(facts, WrappedSection.BEST_MONTH);
		assertEquals(WrappedFacts.DAY_OF_MONTH, month.getDetail());
		assertEquals(bestDay.getDay(), month.getDay());
		assertEquals(bestDay.getAmount(), month.getAmount());
	}

	@Test
	public void aYearHasABestMonth()
	{
		Trip november = stomach(InsightsTest.trip("nov", DEC_1 - 5 * DAY, HOUR, 5, 100_000, 0, null));
		List<Wrapped.Fact> facts = WrappedFacts.of(
			Arrays.asList(new Wrapped.Source(maggotKing, Arrays.asList(november, first, second)), sources.get(1)),
			WrappedPeriod.year(2026), ZoneOffset.UTC, id -> null, id -> false);
		Wrapped.Fact month = fact(facts, WrappedSection.BEST_MONTH);
		assertNull(month.getDetail());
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
	}

	/**
	 * The highest round kill count a tracked kill of the period reached or passed, at whichever boss it was.
	 */
	@Test
	public void aRoundKillCountPassedIsAMilestone()
	{
		// No kill counts were read: nothing to say
		assertNull(fact(december(), WrappedSection.KC_MILESTONE));
		// The Maggot King from 995 to 1,004 and then on to 1,014; Vorkath from 40 to 59
		count(first, 995);
		count(second, 1_005);
		count(dragon, 40);
		Wrapped.Fact milestone = fact(december(), WrappedSection.KC_MILESTONE);
		assertEquals("Maggot King", milestone.getName());
		assertEquals(1_000, milestone.getAmount());
		assertEquals("kills", milestone.getWords().units());
		// Starting past the thousand, the Maggot King passes none: Vorkath's 50 is left
		count(first, 1_001);
		count(second, 1_011);
		milestone = fact(december(), WrappedSection.KC_MILESTONE);
		assertEquals("Vorkath", milestone.getName());
		assertEquals(50, milestone.getAmount());
		// A kill that lands on the number counts
		count(dragon, 31);
		assertEquals(50, fact(december(), WrappedSection.KC_MILESTONE).getAmount());
		count(dragon, 51);
		assertNull(fact(december(), WrappedSection.KC_MILESTONE));
	}

	@Test
	public void potionsAreCountedInDosesAndFoodByThePiece()
	{
		Wrapped.Fact drunk = fact(december(), WrappedSection.POTIONS_DRUNK);
		assertEquals(30, drunk.getAmount());
		assertEquals(12, drunk.getOther());
	}

	/**
	 * 2 December 2026 is a Wednesday: the first trip's two fangs beat Thursday's two trips.
	 */
	@Test
	public void theWeekdayThatMadeMost()
	{
		Wrapped.Fact weekday = fact(december(), WrappedSection.BEST_WEEKDAY);
		assertEquals("Wednesdays", weekday.getName());
		assertEquals(TripMath.netProfit(first), weekday.getAmount());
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
	 * A unique first received on a tracked trip in the period is a new Collection Log slot when the account's all-time
	 * count holds no more of it than the tracked trips do.
	 */
	@Test
	public void aUniqueNeverHadBeforeIsANewLogSlot()
	{
		// Nothing known of the account's all-time counts: nothing said
		assertNull(fact(december(), WrappedSection.NEW_LOG_SLOTS));
		Wrapped.Fact slots = fact(slots(ImmutableMap.of(MaggotKingBoss.FANG, 2), first, second), WrappedSection.NEW_LOG_SLOTS);
		assertEquals(1, slots.getAmount());
		assertEquals(Collections.singletonList("Item " + MaggotKingBoss.FANG), slots.getNames());
		// No record at all of the item counts the same
		assertEquals(1, fact(slots(Collections.emptyMap(), first, second), WrappedSection.NEW_LOG_SLOTS).getAmount());
		// A third fang somewhere before tracking: the slot was already filled
		assertNull(fact(slots(ImmutableMap.of(MaggotKingBoss.FANG, 3), first, second), WrappedSection.NEW_LOG_SLOTS));
		// The first of them came in November: not this month's slot
		Trip november = stomach(InsightsTest.trip("nov", DEC_1 - 5 * DAY, HOUR, 5, 100_000, 0, null));
		november.getKills().get(0).getLoot().add(new ItemEntry(MaggotKingBoss.FANG, 1, 40_000_000));
		assertNull(fact(slots(ImmutableMap.of(MaggotKingBoss.FANG, 3), november, first, second), WrappedSection.NEW_LOG_SLOTS));
	}

	private List<Wrapped.Fact> slots(java.util.Map<Integer, Integer> everReceived, Trip... trips)
	{
		return WrappedFacts.of(Collections.singletonList(new Wrapped.Source(maggotKing, Arrays.asList(trips), everReceived)),
			WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, id -> "Item " + id, id -> id == SHARK);
	}

	private static void count(Trip trip, int from)
	{
		for (int i = 0; i < trip.getKills().size(); i++)
		{
			trip.getKills().get(i).setKillCount(from + i);
		}
	}

	/**
	 * A fact with nothing behind it is left out: no supplies, uniques or weapons here.
	 */
	@Test
	public void nothingToSayIsLeftOut()
	{
		Trip plain = InsightsTest.trip("p", DEC_1 + DAY, HOUR, 3, 100_000, 0, null);
		List<Wrapped.Fact> facts = WrappedFacts.of(Collections.singletonList(new Wrapped.Source(vorkath, Collections.singletonList(plain))),
			WrappedPeriod.month(YearMonth.of(2026, 12)), ZoneOffset.UTC, id -> null, id -> false);
		for (WrappedSection section : new WrappedSection[]{WrappedSection.MOST_USED_SUPPLY, WrappedSection.SUPPLY_BILL,
			WrappedSection.CHARGES_USED, WrappedSection.FAVOURITE_WEAPON, WrappedSection.LUCK, WrappedSection.POTIONS_DRUNK,
			WrappedSection.BEST_WEEKDAY, WrappedSection.KC_MILESTONE, WrappedSection.NEW_LOG_SLOTS})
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
