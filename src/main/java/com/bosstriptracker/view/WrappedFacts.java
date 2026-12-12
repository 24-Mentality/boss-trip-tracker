package com.bosstriptracker.view;

import com.bosstriptracker.boss.*;
import com.bosstriptracker.model.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.function.*;

/**
 * The optional highlights of a {@link Wrapped} card that come from the tracked trips: one {@link Wrapped.Fact} per
 * section that has something to say. Each is a record of what happened, never advice.
 */
final class WrappedFacts
{
	/**
	 * The detail of a {@link WrappedSection#BEST_MONTH} fact that is a month card's most profitable day.
	 */
	static final String DAY_OF_MONTH = "day";
;

	private WrappedFacts()
	{
	}

	static List<Wrapped.Fact> of(List<Wrapped.Source> sources, WrappedPeriod period, ZoneId zone)
	{
		Map<LocalDate, Long> netByDay = new TreeMap<>();
		Map<YearMonth, Long> netByMonth = new TreeMap<>();
		Map<Double, Integer> chances = new HashMap<>();
		int received = 0;

		for (Wrapped.Source source : sources)
		{
			BossDefinition boss = source.getBoss();
			for (Trip trip : source.getTrips())
			{
				LocalDate day = day(trip.getStartedAt(), zone);
				if (trip.isOpen() || !period.contains(day))
				{
					continue;
				}
				long net = TripMath.netProfit(trip);
				netByDay.merge(day, net, Long::sum);
				netByMonth.merge(YearMonth.from(day), net, Long::sum);
				for (Kill kill : trip.getKills())
				{
					double rate = rate(boss, kill);
					if (rate > 0)
					{
						chances.merge(rate, 1, Integer::sum);
						if (hasUnique(boss, kill))
						{
							received++;
						}
					}
				}
			}
		}

		List<Wrapped.Fact> facts = new ArrayList<>();
		Map.Entry<LocalDate, Long> bestDay = max(netByDay);
		double expected = LuckOdds.expected(chances);
		double atMost = LuckOdds.atMost(chances, received);
		double atLeast = LuckOdds.atLeast(chances, received);
		LuckTier tier = chances.isEmpty() ? LuckTier.TOO_EARLY : LuckTier.of(atMost, atLeast, expected, 0);
		if (tier != LuckTier.TOO_EARLY)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.LUCK).tier(tier).amount(received).chance(expected)
				.tail(tail(atMost, atLeast)).build());
		}
		Map.Entry<YearMonth, Long> bestMonth = max(netByMonth);
		if (period.isYear() && netByMonth.size() > 1 && bestMonth != null && bestMonth.getValue() > 0)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.BEST_MONTH).day(bestMonth.getKey().atDay(1))
				.amount(bestMonth.getValue()).build());
		}
		else if (!period.isYear() && bestDay != null && bestDay.getValue() > 0)
		{
			// A month has no best month: its most profitable day stands in that place
			facts.add(Wrapped.Fact.builder().section(WrappedSection.BEST_MONTH).detail(DAY_OF_MONTH).day(bestDay.getKey())
				.amount(bestDay.getValue()).build());
		}
		return facts;
	}

	/**
	 * The share of players this lucky or luckier, negative for the share this dry or drier; 0 for neither tail.
	 */
	static double tail(double atMost, double atLeast)
	{
		return atMost <= LuckTier.TAIL ? -atMost : atLeast <= LuckTier.TAIL ? atLeast : 0;
	}

	/**
	 * A kill's chance of any unique; 0 for one that doesn't count for luck or has no usable rate.
	 */
	private static double rate(BossDefinition boss, Kill kill)
	{
		if (!boss.hasPublishedRates() || !boss.countsForLuck(kill))
		{
			return 0;
		}
		double rate = boss.anyUniqueChance(KillContext.of(kill));
		return rate > 0 && rate < 1 ? rate : 0;
	}

	/**
	 * Whether the kill's loot holds one of the boss's uniques.
	 */
	static boolean hasUnique(BossDefinition boss, Kill kill)
	{
		return kill.getLoot().stream().anyMatch(e -> boss.isUnique(e.getItemId()));
	}

	private static void add(List<Wrapped.Fact> facts, Wrapped.Fact fact)
	{
		if (fact != null)
		{
			facts.add(fact);
		}
	}

	private static <K> Map.Entry<K, Long> max(Map<K, Long> values)
	{
		Map.Entry<K, Long> best = null;
		for (Map.Entry<K, Long> e : values.entrySet())
		{
			if (best == null || e.getValue() > best.getValue())
			{
				best = e;
			}
		}
		return best;
	}

	private static LocalDate day(long at, ZoneId zone)
	{
		return Instant.ofEpochMilli(at).atZone(zone).toLocalDate();
	}
}
