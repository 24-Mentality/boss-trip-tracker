package com.bosstriptracker.view;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.DropKind;
import com.bosstriptracker.boss.ExpectedDrop;
import com.bosstriptracker.boss.KillContext;
import com.bosstriptracker.model.CollectionLogSnapshot;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripMath;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import lombok.Value;

/**
 * How many more kills finishing a boss's log is likely to take: for the drops still missing, the number of kills by
 * which half of players would have them all, and the number by which nine in ten would. Each missing drop is taken
 * on its own (the chance of having them all by a kill is the product of each one's), at your chance per kill for
 * the kind of kills you've been doing lately.
 */
@Value
public class LogForecastView
{
	/**
	 * Kills tracked before hours and supplies are worked out from your own pace.
	 */
	public static final int MIN_KILLS_FOR_PACE = 10;
	static final int MAX_KILLS = 1_000_000_000;

	/**
	 * A drop still missing, with your chance of it per kill.
	 */
	@Value
	public static class Slot
	{
		int itemId;
		String name;
		double chance;
	}

	/**
	 * The forecast for one set of missing drops.
	 */
	@Value
	public static class Forecast
	{
		List<Slot> missing;
		/**
		 * Kills by which half, and nine in ten, would have every missing drop; 0 when nothing is missing or a missing
		 * drop can't come from the kills you do (a chance of 0).
		 */
		int medianKills;
		int ninetyKills;

		public boolean isPossible()
		{
			return missing.isEmpty() || medianKills > 0;
		}
	}

	/**
	 * The followed uniques only, and those with the pet and the page's other empty slots that have a rate.
	 */
	Forecast uniques;
	Forecast wholeLog;
	/**
	 * The page's empty slots this plugin has no rate for: named, never forecast.
	 */
	List<String> unrated;
	/**
	 * The Collection Log page has been read with its empty slots (schema 8); otherwise what you have is taken from
	 * tracked drops and RuneLite's records.
	 */
	boolean pageRead;
	boolean approximate;
	/**
	 * Your tracked pace, or 0 with fewer than {@link #MIN_KILLS_FOR_PACE} kills tracked.
	 */
	double killsPerHour;
	double costPerKill;

	public long hours(int kills)
	{
		return killsPerHour <= 0 ? 0 : Math.round(kills / killsPerHour);
	}

	public long cost(int kills)
	{
		return Math.round(kills * costPerKill);
	}

	public boolean hasPace()
	{
		return killsPerHour > 0;
	}

	/**
	 * @param trips  the finished trips to take the pace and the kind of kills from, oldest first
	 * @param have   whether a followed unique or the pet has been received, by any record
	 * @param page   the Collection Log page as last read, or null
	 * @param names  item names
	 * @return null for a boss without published rates or followed uniques
	 */
	public static LogForecastView of(BossDefinition boss, List<Trip> trips, IntPredicate have, CollectionLogSnapshot page,
		IntFunction<String> names)
	{
		if (!boss.hasPublishedRates())
		{
			return null;
		}
		List<Kill> kills = new ArrayList<>();
		long activeMs = 0;
		long costs = 0;
		Set<Integer> lootedSincePage = new HashSet<>();
		for (Trip trip : trips)
		{
			if (trip.isOpen())
			{
				continue;
			}
			activeMs += trip.getActiveMs();
			costs += TripMath.totalCost(trip);
			kills.addAll(trip.getKills());
			if (page != null && trip.getEndedAt() != null && trip.getEndedAt() > page.getReadAt())
			{
				for (Kill kill : trip.getKills())
				{
					for (ItemEntry entry : kill.getLoot())
					{
						lootedSincePage.add(entry.getItemId());
					}
				}
			}
		}
		List<Kill> recent = kills.subList(Math.max(0, kills.size() - OnRateView.RECENT_KILLS), kills.size());
		boolean slotsKnown = page != null && page.getMissing() != null;

		List<Slot> uniques = new ArrayList<>();
		List<Slot> whole = new ArrayList<>();
		Set<Integer> followed = new HashSet<>();
		boolean anyUnique = false;
		for (ExpectedDrop drop : boss.getDrops())
		{
			followed.add(drop.getItemId());
			anyUnique |= drop.getKind() == DropKind.UNIQUE;
			boolean missing;
			if (drop.getKind() == DropKind.UNIQUE || drop.getKind() == DropKind.PET)
			{
				missing = !have.test(drop.getItemId());
			}
			else
			{
				// A tertiary counts only when the page lists it as an empty slot (an elite clue isn't a slot)
				missing = slotsKnown && page.getMissing().contains(drop.getItemId())
					&& !lootedSincePage.contains(drop.getItemId());
			}
			if (!missing)
			{
				continue;
			}
			Slot slot = new Slot(drop.getItemId(), names.apply(drop.getItemId()), chance(boss, drop, recent));
			whole.add(slot);
			if (drop.getKind() == DropKind.UNIQUE)
			{
				uniques.add(slot);
			}
		}
		if (!anyUnique)
		{
			return null;
		}

		List<String> unrated = new ArrayList<>();
		if (slotsKnown)
		{
			for (int itemId : page.getMissing())
			{
				if (!followed.contains(itemId) && !lootedSincePage.contains(itemId))
				{
					unrated.add(names.apply(itemId));
				}
			}
		}

		boolean paced = kills.size() >= MIN_KILLS_FOR_PACE && activeMs > 0;
		return new LogForecastView(forecast(uniques), forecast(whole), unrated, slotsKnown, boss.isLuckApproximate(),
			paced ? kills.size() / (activeMs / 3_600_000.0) : 0, paced ? (double) costs / kills.size() : 0);
	}

	/**
	 * Your chance of a drop per kill: its average over the recent kills, or its plain rate with none tracked.
	 */
	private static double chance(BossDefinition boss, ExpectedDrop drop, List<Kill> recent)
	{
		if (recent.isEmpty())
		{
			return drop.chance(KillContext.DEFAULT);
		}
		double chance = 0;
		for (Kill kill : recent)
		{
			chance += boss.countsForLuck(kill) ? drop.chance(KillContext.of(kill)) : 0;
		}
		return chance / recent.size();
	}

	static Forecast forecast(List<Slot> missing)
	{
		double[] chances = new double[missing.size()];
		for (int i = 0; i < chances.length; i++)
		{
			chances[i] = missing.get(i).getChance();
		}
		return new Forecast(missing, killsFor(chances, 0.5), killsFor(chances, 0.9));
	}

	/**
	 * The chance of having every drop within a number of kills, each drop taken on its own.
	 */
	static double chanceDoneBy(double[] chances, int kills)
	{
		double done = 1;
		for (double chance : chances)
		{
			done *= 1 - Math.pow(1 - chance, kills);
		}
		return done;
	}

	/**
	 * The smallest number of kills by which the chance of having every drop reaches a target.
	 *
	 * @return 0 when there are no drops, or one of them has no chance
	 */
	static int killsFor(double[] chances, double target)
	{
		if (chances.length == 0)
		{
			return 0;
		}
		for (double chance : chances)
		{
			if (!(chance > 0))
			{
				return 0;
			}
		}
		int high = 1;
		while (chanceDoneBy(chances, high) < target)
		{
			if (high >= MAX_KILLS)
			{
				return MAX_KILLS;
			}
			high = (int) Math.min(MAX_KILLS, high * 2L);
		}
		int low = high / 2;
		// chanceDoneBy(low) < target <= chanceDoneBy(high), unless high is 1
		while (high - low > 1)
		{
			int middle = low + (high - low) / 2;
			if (chanceDoneBy(chances, middle) >= target)
			{
				high = middle;
			}
			else
			{
				low = middle;
			}
		}
		return high;
	}
}
