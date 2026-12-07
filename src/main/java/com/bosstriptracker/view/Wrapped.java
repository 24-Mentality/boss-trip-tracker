package com.bosstriptracker.view;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.ExpectedDrop;
import com.bosstriptracker.boss.KillContext;
import com.bosstriptracker.model.DeathRecord;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripMath;
import com.bosstriptracker.model.Valuation;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.IntFunction;
import lombok.Builder;
import lombok.Value;

/**
 * A year or month of every boss's tracked trips on one card: time, profit, the best and worst of it. Only what this
 * plugin tracked; rows with nothing to say are left null or empty and not drawn.
 */
@Value
@Builder(toBuilder = true)
public class Wrapped
{
	/**
	 * The most played bosses listed.
	 */
	public static final int TOP_BOSSES = 5;
	/**
	 * Fighting time a boss needs in the period before its GP/hr can be the best.
	 */
	public static final long MIN_BEST_BOSS_MS = 3_600_000L;
	/**
	 * A dry streak is a highlight when at most this share of players go as long without a unique.
	 */
	public static final double NOTABLE_DRY = 1 / 3.0;

	/**
	 * One boss's history, for {@link #of}.
	 */
	@Value
	public static class Source
	{
		BossDefinition boss;
		List<Trip> trips;
	}

	@Value
	public static class BossLine
	{
		String name;
		int iconItemId;
		long activeMs;
		int kills;
		Words words;
		long net;

		public long gpPerHour()
		{
			return TripMath.gpPerHour(net, activeMs);
		}
	}

	@Value
	public static class TripLine
	{
		String bossName;
		long startedAt;
		long net;
	}

	@Value
	public static class DeathLine
	{
		String bossName;
		long at;
		long cost;
	}

	/**
	 * The least likely run of kills without a unique.
	 */
	@Value
	public static class Streak
	{
		String bossName;
		int kills;
		Words words;
		/**
		 * The chance of going that many kills without a unique.
		 */
		double chance;
	}

	@Value
	public static class Drop
	{
		int itemId;
		int count;
	}

	@Value
	public static class Day
	{
		LocalDate day;
		int kills;
	}

	/**
	 * The most valuable single drop of the period.
	 */
	@Value
	public static class DropLine
	{
		int itemId;
		/**
		 * Null when the name isn't known.
		 */
		String itemName;
		String bossName;
		long value;
	}

	/**
	 * The boss died at most.
	 */
	@Value
	public static class BossDeaths
	{
		String bossName;
		int deaths;
	}

	String title;
	/**
	 * Null when names are turned off or unknown.
	 */
	String playerName;
	/**
	 * When tracking began, if that was inside the period (the card then covers less than all of it); else null.
	 */
	Long trackedSince;
	int trips;
	long activeMs;
	/**
	 * "kills" to 1,204, "raids" to 31: each boss's count under its own word, most first.
	 */
	Map<String, Integer> units;
	long loot;
	long costs;
	long net;
	int deaths;
	/**
	 * Highest net GP/hr among bosses with a kill and {@link #MIN_BEST_BOSS_MS} of fighting; null if none.
	 */
	BossLine bestBoss;
	/**
	 * By time, most first.
	 */
	List<BossLine> topBosses;
	TripLine bestTrip;
	DropLine biggestDrop;
	BossDeaths mostDeaths;
	DeathLine worstDeath;
	Streak driest;
	/**
	 * Uniques received, most valuable bosses' first as tracked; then {@link #pets}.
	 */
	List<Drop> uniques;
	List<Drop> pets;
	Day busiestDay;
	long createdAt;

	public int uniqueCount()
	{
		return uniques.stream().mapToInt(Drop::getCount).sum();
	}

	public int petCount()
	{
		return pets.stream().mapToInt(Drop::getCount).sum();
	}

	/**
	 * @return this card without the sections left off
	 */
	public Wrapped without(Set<WrappedSection> hidden)
	{
		WrappedBuilder card = toBuilder();
		if (hidden.contains(WrappedSection.MOST_PLAYED))
		{
			card.topBosses(Collections.emptyList());
		}
		if (hidden.contains(WrappedSection.BEST_BOSS))
		{
			card.bestBoss(null);
		}
		if (hidden.contains(WrappedSection.BEST_TRIP))
		{
			card.bestTrip(null);
		}
		if (hidden.contains(WrappedSection.BIGGEST_DROP))
		{
			card.biggestDrop(null);
		}
		if (hidden.contains(WrappedSection.MOST_DEATHS))
		{
			card.mostDeaths(null);
		}
		if (hidden.contains(WrappedSection.WORST_DEATH))
		{
			card.worstDeath(null);
		}
		if (hidden.contains(WrappedSection.DRIEST_STREAK))
		{
			card.driest(null);
		}
		if (hidden.contains(WrappedSection.BUSIEST_DAY))
		{
			card.busiestDay(null);
		}
		if (hidden.contains(WrappedSection.UNIQUES))
		{
			card.uniques(Collections.emptyList()).pets(Collections.emptyList());
		}
		return card.build();
	}

	/**
	 * @param sources   every boss with its trips
	 * @param itemNames an item's name, for the biggest drop; may return null
	 * @return the card, or null when the period has fewer finished trips than it needs
	 */
	public static Wrapped of(List<Source> sources, WrappedPeriod period, ZoneId zone, String playerName, long now,
		IntFunction<String> itemNames)
	{
		long firstEver = Long.MAX_VALUE;
		int trips = 0;
		long activeMs = 0;
		long loot = 0;
		long costs = 0;
		int deaths = 0;
		Map<String, Integer> units = new LinkedHashMap<>();
		List<BossLine> bosses = new ArrayList<>();
		TripLine bestTrip = null;
		DropLine biggestDrop = null;
		BossDeaths mostDeaths = null;
		DeathLine worstDeath = null;
		Streak driest = null;
		Map<Integer, Integer> uniques = new LinkedHashMap<>();
		Map<Integer, Integer> pets = new LinkedHashMap<>();
		Map<LocalDate, Integer> killsByDay = new TreeMap<>();

		for (Source source : sources)
		{
			BossDefinition boss = source.getBoss();
			Words words = Words.of(boss);
			List<Trip> inPeriod = new ArrayList<>();
			for (Trip trip : source.getTrips())
			{
				firstEver = Math.min(firstEver, trip.getStartedAt());
				if (!trip.isOpen() && period.contains(day(trip.getStartedAt(), zone)))
				{
					inPeriod.add(trip);
				}
			}
			if (inPeriod.isEmpty())
			{
				continue;
			}
			inPeriod.sort(Comparator.comparingLong(Trip::getStartedAt));

			long bossMs = 0;
			long bossNet = 0;
			int bossKills = 0;
			int bossDeaths = 0;
			for (Trip trip : inPeriod)
			{
				long net = TripMath.netProfit(trip);
				trips++;
				bossMs += trip.getActiveMs();
				bossNet += net;
				bossKills += trip.getKills().size();
				loot += TripMath.lootValue(trip);
				costs += TripMath.totalCost(trip);
				deaths += trip.getDeaths().size();
				bossDeaths += trip.getDeaths().size();
				if (!trip.getKills().isEmpty() && (bestTrip == null || net > bestTrip.getNet()))
				{
					bestTrip = new TripLine(boss.getDisplayName(), trip.getStartedAt(), net);
				}
				for (DeathRecord death : trip.getDeaths())
				{
					if (death.totalCost() > 0 && (worstDeath == null || death.totalCost() > worstDeath.getCost()))
					{
						worstDeath = new DeathLine(boss.getDisplayName(), death.getAt(), death.totalCost());
					}
				}
				for (Kill kill : trip.getKills())
				{
					killsByDay.merge(day(kill.getEndedAt(), zone), 1, Integer::sum);
					for (ItemEntry entry : kill.getLoot())
					{
						long value = Valuation.RECORDED.loot(entry);
						if (value > 0 && (biggestDrop == null || value > biggestDrop.getValue()))
						{
							biggestDrop = new DropLine(entry.getItemId(), itemNames.apply(entry.getItemId()),
								boss.getDisplayName(), value);
						}
						if (boss.isUnique(entry.getItemId()))
						{
							uniques.merge(entry.getItemId(), (int) entry.getQuantity(), Integer::sum);
						}
					}
					ExpectedDrop pet = boss.getPet();
					if (kill.isPet() && pet != null)
					{
						pets.merge(pet.getItemId(), 1, Integer::sum);
					}
				}
			}
			activeMs += bossMs;
			if (bossDeaths > 0 && (mostDeaths == null || bossDeaths > mostDeaths.getDeaths()))
			{
				mostDeaths = new BossDeaths(boss.getDisplayName(), bossDeaths);
			}
			if (bossKills > 0)
			{
				units.merge(words.units(), bossKills, Integer::sum);
			}
			bosses.add(new BossLine(boss.getDisplayName(), boss.getIconItemId(), bossMs, bossKills, words, bossNet));

			Streak streak = driest(boss, inPeriod);
			if (streak != null && (driest == null || streak.getChance() < driest.getChance()))
			{
				driest = streak;
			}
		}
		if (trips < period.getMinTrips())
		{
			return null;
		}

		BossLine bestBoss = null;
		for (BossLine boss : bosses)
		{
			if (boss.getKills() > 0 && boss.getActiveMs() >= MIN_BEST_BOSS_MS
				&& (bestBoss == null || boss.gpPerHour() > bestBoss.gpPerHour()))
			{
				bestBoss = boss;
			}
		}
		bosses.sort(Comparator.comparingLong(BossLine::getActiveMs).reversed());
		Day busiest = null;
		for (Map.Entry<LocalDate, Integer> e : killsByDay.entrySet())
		{
			if (busiest == null || e.getValue() > busiest.getKills())
			{
				busiest = new Day(e.getKey(), e.getValue());
			}
		}
		Map<String, Integer> sortedUnits = new LinkedHashMap<>();
		units.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
			.forEach(e -> sortedUnits.put(e.getKey(), e.getValue()));

		return Wrapped.builder()
			.title(period.title())
			.playerName(playerName)
			.trackedSince(firstEver != Long.MAX_VALUE && period.contains(day(firstEver, zone)) ? firstEver : null)
			.trips(trips)
			.activeMs(activeMs)
			.units(sortedUnits)
			.loot(loot)
			.costs(costs)
			.net(loot - costs)
			.deaths(deaths)
			.bestBoss(bestBoss)
			.topBosses(new ArrayList<>(bosses.subList(0, Math.min(TOP_BOSSES, bosses.size()))))
			.bestTrip(bestTrip)
			.biggestDrop(biggestDrop)
			.mostDeaths(mostDeaths)
			.worstDeath(worstDeath)
			.driest(driest)
			.uniques(drops(uniques))
			.pets(drops(pets))
			.busiestDay(busiest)
			.createdAt(now)
			.build();
	}

	/**
	 * The boss's least likely run of kills that could give a unique and didn't, among these trips; a run still going
	 * at the end counts. Null when the boss has no published rates or nothing went dry.
	 */
	static Streak driest(BossDefinition boss, List<Trip> trips)
	{
		if (!boss.hasPublishedRates())
		{
			return null;
		}
		int run = 0;
		double chance = 1;
		int worstRun = 0;
		double worstChance = 1;
		for (Trip trip : trips)
		{
			for (Kill kill : trip.getKills())
			{
				double rate = boss.countsForLuck(kill) ? boss.anyUniqueChance(KillContext.of(kill)) : 0;
				if (rate <= 0 || rate >= 1)
				{
					continue;
				}
				if (kill.getLoot().stream().anyMatch(e -> boss.isUnique(e.getItemId())))
				{
					run = 0;
					chance = 1;
					continue;
				}
				run++;
				chance *= 1 - rate;
				if (chance < worstChance)
				{
					worstChance = chance;
					worstRun = run;
				}
			}
		}
		return worstRun == 0 ? null : new Streak(boss.getDisplayName(), worstRun, Words.of(boss), worstChance);
	}

	private static List<Drop> drops(Map<Integer, Integer> counts)
	{
		List<Drop> drops = new ArrayList<>();
		counts.forEach((itemId, count) -> drops.add(new Drop(itemId, count)));
		return drops;
	}

	private static LocalDate day(long at, ZoneId zone)
	{
		return Instant.ofEpochMilli(at).atZone(zone).toLocalDate();
	}
}
