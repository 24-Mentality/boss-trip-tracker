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
	 * A trip this short can't be the best by GP/hr: one lucky drop would always win.
	 */
	static final long MIN_RATE_MS = 15 * 60_000L;
	/**
	 * The detail of a {@link WrappedSection#BEST_MONTH} fact that is a month card's most profitable day.
	 */
	static final String DAY_OF_MONTH = "day";
	/**
	 * Kill counts worth a line when one is passed.
	 */
	static final int[] MILESTONES = {50, 100, 250, 500, 750, 1_000, 1_500, 2_000, 2_500, 3_000, 4_000, 5_000, 7_500, 10_000,
		15_000, 20_000, 25_000, 50_000};

	private WrappedFacts()
	{
	}

	/**
	 * @param names an item's name; may return null
	 * @param food  whether an item is food, so its use counts toward the most used food or potion
	 */
	static List<Wrapped.Fact> of(List<Wrapped.Source> sources, WrappedPeriod period, ZoneId zone, IntFunction<String> names,
		IntPredicate food)
	{
		Wrapped.Fact deathless = null;
		Wrapped.Fact biggestTrip = null;
		Wrapped.Fact bestRate = null;
		Wrapped.Fact milestone = null;
		Map<LocalDate, Long> netByDay = new TreeMap<>();
		Map<YearMonth, Long> netByMonth = new TreeMap<>();
		Map<DayOfWeek, Long> netByWeekday = new EnumMap<>(DayOfWeek.class);
		Map<Double, Integer> chances = new HashMap<>();
		int received = 0;
		// Item to {count, 1 when counted in doses}
		Map<Integer, long[]> eaten = new HashMap<>();
		Map<Integer, Long> bills = new HashMap<>();
		Map<Integer, Long> charges = new HashMap<>();
		Map<Integer, Long> weapons = new HashMap<>();
		List<long[]> slots = new ArrayList<>();

		for (Wrapped.Source source : sources)
		{
			BossDefinition boss = source.getBoss();
			Words words = Words.of(boss);
			String name = boss.getDisplayName();
			List<Trip> all = new ArrayList<>();
			source.getTrips().stream().filter(trip -> !trip.isOpen()).forEach(all::add);
			all.sort(Comparator.comparingLong(Trip::getStartedAt));

			slots.addAll(newSlots(source, all, period, zone));
			int run = 0;
			int bestRun = 0;
			int lowestKc = Integer.MAX_VALUE;
			int highestKc = 0;
			for (Trip trip : all)
			{
				LocalDate day = Wrapped.day(trip.getStartedAt(), zone);
				if (!period.contains(day))
				{
					continue;
				}
				long net = TripMath.netProfit(trip);
				int kills = trip.getKills().size();
				netByDay.merge(day, net, Long::sum);
				netByMonth.merge(YearMonth.from(day), net, Long::sum);
				netByWeekday.merge(day.getDayOfWeek(), net, Long::sum);
				if (kills > 0 && (biggestTrip == null || kills > biggestTrip.getAmount()))
				{
					biggestTrip = Wrapped.Fact.builder().section(WrappedSection.BIGGEST_TRIP).name(name).at(trip.getStartedAt())
						.amount(kills).words(words).build();
				}
				long rate = TripMath.gpPerHour(net, trip.getActiveMs());
				if (kills > 0 && trip.getActiveMs() >= MIN_RATE_MS && (bestRate == null || rate > bestRate.getAmount()))
				{
					bestRate = Wrapped.Fact.builder().section(WrappedSection.BEST_TRIP_RATE).name(name).at(trip.getStartedAt())
						.amount(rate).build();
				}

				// Kills and deaths in the order they came: a death ends a run of kills
				List<long[]> events = new ArrayList<>();
				for (Kill kill : trip.getKills())
				{
					events.add(new long[]{kill.getEndedAt(), 1});
					if (kill.getKillCount() != null && kill.getKillCount() > 0)
					{
						lowestKc = Math.min(lowestKc, kill.getKillCount());
						highestKc = Math.max(highestKc, kill.getKillCount());
					}
					double chance = rate(boss, kill);
					if (chance > 0)
					{
						chances.merge(chance, 1, Integer::sum);
						received += hasUnique(boss, kill) ? 1 : 0;
					}
				}
				trip.getDeaths().forEach(death -> events.add(new long[]{death.getAt(), 0}));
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
			// The highest round kill count a tracked kill of the period reached or passed
			for (int at : MILESTONES)
			{
				if (at >= lowestKc && at <= highestKc && (milestone == null || at > milestone.getAmount()))
				{
					milestone = Wrapped.Fact.builder().section(WrappedSection.KC_MILESTONE).name(name).amount(at).words(words).build();
				}
			}
		}

		List<Wrapped.Fact> facts = new ArrayList<>();
		add(facts, deathless);
		add(facts, milestone);
		add(facts, bestRate);
		add(facts, biggestTrip);
		Map.Entry<LocalDate, Long> bestDay = max(netByDay);
		if (bestDay != null && bestDay.getValue() > 0)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.BEST_DAY).day(bestDay.getKey()).amount(bestDay.getValue()).build());
		}
		eaten.entrySet().stream().max(Comparator.comparingLong(e -> e.getValue()[0])).ifPresent(most ->
			// Potions are counted in doses, and named without the "(4)"
			facts.add(Wrapped.Fact.builder().section(WrappedSection.MOST_USED_SUPPLY).itemId(most.getKey())
				.name(plain(names.apply(most.getKey()))).amount(most.getValue()[0]).detail(most.getValue()[1] == 1 ? "doses" : "eaten")
				.build()));
		long doses = eaten.values().stream().filter(used -> used[1] == 1).mapToLong(used -> used[0]).sum();
		long meals = eaten.values().stream().filter(used -> used[1] == 0).mapToLong(used -> used[0]).sum();
		if (doses > 0)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.POTIONS_DRUNK).amount(doses).other(meals).build());
		}
		double expected = LuckOdds.expected(chances);
		double atMost = LuckOdds.atMost(chances, received);
		double atLeast = LuckOdds.atLeast(chances, received);
		LuckTier tier = chances.isEmpty() ? LuckTier.TOO_EARLY : LuckTier.of(atMost, atLeast, expected, 0);
		if (tier != LuckTier.TOO_EARLY)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.LUCK).tier(tier).amount(received).chance(expected)
				.tail(tail(atMost, atLeast)).build());
		}
		Map.Entry<DayOfWeek, Long> bestWeekday = max(netByWeekday);
		if (netByWeekday.size() > 1 && bestWeekday.getValue() > 0)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.BEST_WEEKDAY)
				.name(bestWeekday.getKey().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + "s").amount(bestWeekday.getValue()).build());
		}
		if (!slots.isEmpty())
		{
			slots.sort(Comparator.comparingLong(slot -> slot[1]));
			List<String> items = new ArrayList<>();
			for (long[] slot : slots)
			{
				String item = names.apply((int) slot[0]);
				items.add(item == null ? "Unknown item" : item);
			}
			facts.add(Wrapped.Fact.builder().section(WrappedSection.NEW_LOG_SLOTS).names(items).amount(items.size()).build());
		}
		Map.Entry<YearMonth, Long> bestMonth = max(netByMonth);
		if (period.isYear() && netByMonth.size() > 1 && bestMonth.getValue() > 0)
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
	 * The boss's uniques and pet first received in the period, when nothing says the account had one before: each as
	 * {item id, when}. A drop counts when the account's all-time count of it (RuneLite's Loot Tracker and the
	 * Collection Log page) is no more than the tracked trips hold, so none came before tracking. Nothing when the
	 * all-time counts aren't known.
	 */
	private static List<long[]> newSlots(Wrapped.Source source, List<Trip> sorted, WrappedPeriod period, ZoneId zone)
	{
		List<long[]> slots = new ArrayList<>();
		Map<Integer, Integer> ever = source.getEverReceived();
		if (ever == null)
		{
			return slots;
		}
		BossDefinition boss = source.getBoss();
		// Item to {how many the tracked trips hold, when the first came}
		Map<Integer, long[]> tracked = new LinkedHashMap<>();
		for (Trip trip : sorted)
		{
			for (Kill kill : trip.getKills())
			{
				kill.getLoot().stream().filter(entry -> boss.isUnique(entry.getItemId())).forEach(entry ->
					tracked.computeIfAbsent(entry.getItemId(), id -> new long[]{0, trip.getStartedAt()})[0] += entry.getQuantity());
				if (kill.isPet() && boss.getPet() != null)
				{
					tracked.computeIfAbsent(boss.getPet().getItemId(), id -> new long[]{0, trip.getStartedAt()})[0]++;
				}
			}
		}
		tracked.forEach((itemId, had) ->
		{
			if (period.contains(Wrapped.day(had[1], zone)) && ever.getOrDefault(itemId, 0) <= had[0])
			{
				slots.add(new long[]{itemId, had[1]});
			}
		});
		return slots;
	}

	/**
	 * A kill's chance of any unique; 0 for one that doesn't count for luck or has no usable rate.
	 */
	static double rate(BossDefinition boss, Kill kill)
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
		return values.entrySet().stream().max(Map.Entry.comparingByValue()).orElse(null);
	}
}
