package com.bosstriptracker.view;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.KillContext;
import com.bosstriptracker.model.DeathRecord;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.LuckOdds;
import com.bosstriptracker.model.LuckTier;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripMath;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;

/**
 * The optional highlights of a {@link Wrapped} card that come from the tracked trips: one {@link Wrapped.Fact} per
 * section that has something to say. Each is a record of what happened, never advice.
 */
final class WrappedFacts
{
	/**
	 * A trip this short can't be the best by GP/hr: one lucky drop would always win.
	 */
	static final long MIN_RATE_MS = 15 * 60_000L;
	/**
	 * Kills a boss needs before its cost or loot per kill is compared with another's.
	 */
	static final int MIN_COMPARED_KILLS = 10;

	private WrappedFacts()
	{
	}

	static List<Wrapped.Fact> of(List<Wrapped.Source> sources, WrappedPeriod period, ZoneId zone, IntFunction<String> names,
		IntPredicate food)
	{
		Wrapped.Fact fastest = null;
		Wrapped.Fact deathless = null;
		Wrapped.Fact biggestTrip = null;
		Wrapped.Fact luckiest = null;
		Wrapped.Fact worstTrip = null;
		Wrapped.Fact bestRate = null;
		Wrapped.Fact cheapest = null;
		int compared = 0;
		Map<LocalDate, Long> netByDay = new TreeMap<>();
		Map<LocalDate, Long> msByDay = new TreeMap<>();
		Map<YearMonth, Long> netByMonth = new TreeMap<>();
		int[] killsByHour = new int[24];
		Map<Double, Integer> chances = new HashMap<>();
		int received = 0;
		Map<Integer, long[]> eaten = new HashMap<>();
		Map<Integer, Long> bills = new HashMap<>();
		Map<Integer, Long> charges = new HashMap<>();
		Map<Integer, Long> weapons = new HashMap<>();

		for (Wrapped.Source source : sources)
		{
			BossDefinition boss = source.getBoss();
			Words words = Words.of(boss);
			String name = boss.getDisplayName();
			List<Trip> all = new ArrayList<>();
			for (Trip trip : source.getTrips())
			{
				if (!trip.isOpen())
				{
					all.add(trip);
				}
			}
			all.sort(Comparator.comparingLong(Trip::getStartedAt));
			Wrapped.Fact early = luckiest(boss, all, period, zone, names);
			if (early != null && (luckiest == null || early.getChance() < luckiest.getChance()))
			{
				luckiest = early;
			}

			int bossKills = 0;
			long bossCost = 0;
			int run = 0;
			int bestRun = 0;
			for (Trip trip : all)
			{
				LocalDate day = day(trip.getStartedAt(), zone);
				if (!period.contains(day))
				{
					continue;
				}
				long net = TripMath.netProfit(trip);
				int kills = trip.getKills().size();
				bossKills += kills;
				bossCost += TripMath.totalCost(trip);
				netByDay.merge(day, net, Long::sum);
				netByMonth.merge(YearMonth.from(day), net, Long::sum);
				msByDay.merge(day, trip.getActiveMs(), Long::sum);
				if (kills > 0 && (biggestTrip == null || kills > biggestTrip.getAmount()))
				{
					biggestTrip = Wrapped.Fact.builder().section(WrappedSection.BIGGEST_TRIP).name(name).at(trip.getStartedAt())
						.amount(kills).words(words).build();
				}
				if (net < 0 && (worstTrip == null || net < worstTrip.getAmount()))
				{
					worstTrip = Wrapped.Fact.builder().section(WrappedSection.WORST_TRIP).name(name).at(trip.getStartedAt())
						.amount(net).build();
				}
				if (kills > 0 && trip.getActiveMs() >= MIN_RATE_MS)
				{
					long rate = TripMath.gpPerHour(net, trip.getActiveMs());
					if (bestRate == null || rate > bestRate.getAmount())
					{
						bestRate = Wrapped.Fact.builder().section(WrappedSection.BEST_TRIP_RATE).name(name).at(trip.getStartedAt())
							.amount(rate).build();
					}
				}

				// Kills and deaths in the order they came: a death ends a run of kills
				List<long[]> events = new ArrayList<>();
				for (Kill kill : trip.getKills())
				{
					events.add(new long[]{kill.getEndedAt(), 1});
					killsByHour[Instant.ofEpochMilli(kill.getEndedAt()).atZone(zone).getHour()]++;
					if (kill.getDurationMs() != null && kill.getDurationMs() > 0
						&& (fastest == null || kill.getDurationMs() < fastest.getAmount()))
					{
						fastest = Wrapped.Fact.builder().section(WrappedSection.FASTEST_KILL).name(name).at(kill.getEndedAt())
							.amount(kill.getDurationMs()).words(words).build();
					}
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
				for (DeathRecord death : trip.getDeaths())
				{
					events.add(new long[]{death.getAt(), 0});
				}
				events.sort(Comparator.<long[]>comparingLong(e -> e[0]).thenComparingLong(e -> e[1]));
				for (long[] event : events)
				{
					run = event[1] == 1 ? run + 1 : 0;
					bestRun = Math.max(bestRun, run);
				}

				for (ItemEntry entry : trip.getSupplies())
				{
					if (entry.isPending() || entry.getQuantity() <= 0)
					{
						continue;
					}
					bills.merge(entry.getItemId(), entry.totalValue(), Long::sum);
					if (entry.isCharges())
					{
						charges.merge(entry.getItemId(), entry.getQuantity(), Long::sum);
					}
					else if (entry.isPerDose() || food.test(entry.getItemId()))
					{
						long[] used = eaten.computeIfAbsent(entry.getItemId(), id -> new long[2]);
						used[0] += entry.getQuantity();
						used[1] = entry.isPerDose() ? 1 : 0;
					}
				}
				if (trip.getWeaponHits() != null)
				{
					trip.getWeaponHits().forEach((weapon, hits) -> weapons.merge(weapon, (long) hits, Long::sum));
				}
			}
			if (bestRun > 0 && (deathless == null || bestRun > deathless.getAmount()))
			{
				deathless = Wrapped.Fact.builder().section(WrappedSection.DEATHLESS_RUN).name(name).amount(bestRun).words(words).build();
			}
			if (bossKills >= MIN_COMPARED_KILLS && bossCost > 0)
			{
				compared++;
				long each = Math.round((double) bossCost / bossKills);
				if (cheapest == null || each < cheapest.getAmount())
				{
					cheapest = Wrapped.Fact.builder().section(WrappedSection.CHEAPEST_BOSS).name(name).amount(each).words(words).build();
				}
			}
		}

		List<Wrapped.Fact> facts = new ArrayList<>();
		add(facts, fastest);
		add(facts, luckiest);
		add(facts, deathless);
		Map.Entry<LocalDate, Long> bestDay = max(netByDay);
		if (bestDay != null && bestDay.getValue() > 0)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.BEST_DAY).day(bestDay.getKey()).amount(bestDay.getValue()).build());
		}
		Map.Entry<Integer, long[]> most = null;
		for (Map.Entry<Integer, long[]> e : eaten.entrySet())
		{
			if (most == null || e.getValue()[0] > most.getValue()[0])
			{
				most = e;
			}
		}
		if (most != null)
		{
			// perDose: counted in doses, and named without the "(4)"
			facts.add(Wrapped.Fact.builder().section(WrappedSection.MOST_USED_SUPPLY).itemId(most.getKey())
				.name(plain(names.apply(most.getKey()))).amount(most.getValue()[0]).detail(most.getValue()[1] == 1 ? "doses" : "eaten")
				.build());
		}
		int received0 = received;
		double expected = LuckOdds.expected(chances);
		LuckTier tier = chances.isEmpty() ? LuckTier.TOO_EARLY
			: LuckTier.of(LuckOdds.atMost(chances, received0), LuckOdds.atLeast(chances, received0), expected, 0);
		if (tier != LuckTier.TOO_EARLY)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.LUCK).tier(tier).amount(received0).chance(expected).build());
		}
		Map.Entry<YearMonth, Long> bestMonth = max(netByMonth);
		if (period.isYear() && netByMonth.size() > 1 && bestMonth != null && bestMonth.getValue() > 0)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.BEST_MONTH).day(bestMonth.getKey().atDay(1))
				.amount(bestMonth.getValue()).build());
		}
		add(facts, bestRate);
		add(facts, worstTrip);
		if (compared > 1)
		{
			add(facts, cheapest);
		}
		add(facts, biggestTrip);
		Map.Entry<Integer, Long> bill = max(bills);
		if (bill != null && bill.getValue() > 0)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.SUPPLY_BILL).itemId(bill.getKey())
				.name(plain(names.apply(bill.getKey()))).amount(bill.getValue()).build());
		}
		Map.Entry<Integer, Long> charged = max(charges);
		if (charged != null)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.CHARGES_USED).itemId(charged.getKey())
				.name(names.apply(charged.getKey())).amount(charged.getValue()).build());
		}
		Map.Entry<Integer, Long> weapon = max(weapons);
		long hits = weapons.values().stream().mapToLong(Long::longValue).sum();
		if (weapon != null && hits > 0)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.FAVOURITE_WEAPON).itemId(weapon.getKey())
				.name(names.apply(weapon.getKey())).amount(weapon.getValue()).chance((double) weapon.getValue() / hits).build());
		}
		int hour = -1;
		for (int i = 0; i < 24; i++)
		{
			if (killsByHour[i] > 0 && (hour < 0 || killsByHour[i] > killsByHour[hour]))
			{
				hour = i;
			}
		}
		if (hour >= 0)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.BUSIEST_HOUR).hour(hour).amount(killsByHour[hour]).build());
		}
		Map.Entry<LocalDate, Long> longest = max(msByDay);
		if (longest != null && longest.getValue() > 0)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.LONGEST_DAY).day(longest.getKey()).amount(longest.getValue()).build());
		}
		return facts;
	}

	/**
	 * The unique that came soonest after the one before it, against the drop rate: the first one tracked has no
	 * known start, so it never counts. Its chance is that of a unique within that many kills.
	 */
	private static Wrapped.Fact luckiest(BossDefinition boss, List<Trip> trips, WrappedPeriod period, ZoneId zone,
		IntFunction<String> names)
	{
		if (!boss.hasPublishedRates())
		{
			return null;
		}
		Wrapped.Fact best = null;
		boolean seen = false;
		int run = 0;
		double none = 1;
		for (Trip trip : trips)
		{
			for (Kill kill : trip.getKills())
			{
				double rate = rate(boss, kill);
				if (rate <= 0)
				{
					continue;
				}
				run++;
				none *= 1 - rate;
				ItemEntry unique = kill.getLoot().stream().filter(e -> boss.isUnique(e.getItemId())).findFirst().orElse(null);
				if (unique == null)
				{
					continue;
				}
				double chance = 1 - none;
				if (seen && period.contains(day(kill.getEndedAt(), zone)) && (best == null || chance < best.getChance()))
				{
					best = Wrapped.Fact.builder().section(WrappedSection.LUCKIEST_DROP).itemId(unique.getItemId())
						.name(names.apply(unique.getItemId())).detail(boss.getDisplayName()).amount(run).words(Words.of(boss))
						.chance(chance).build();
				}
				seen = true;
				run = 0;
				none = 1;
			}
		}
		return best;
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

	private static boolean hasUnique(BossDefinition boss, Kill kill)
	{
		return kill.getLoot().stream().anyMatch(e -> boss.isUnique(e.getItemId()));
	}

	/**
	 * "Prayer potion(4)" is "Prayer potion".
	 */
	static String plain(String name)
	{
		return name == null ? null : name.replaceAll("\\s*\\(\\d\\)$", "");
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
