package com.bosstriptracker.view;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.DropKind;
import com.bosstriptracker.boss.ExpectedDrop;
import com.bosstriptracker.boss.KillContext;
import com.bosstriptracker.boss.TripModel;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripMath;
import com.bosstriptracker.model.Valuation;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntToLongFunction;
import lombok.Value;

/**
 * What a boss pays per hour with average luck, from your own trips: your common loot per kill as it has been, the
 * followed drops (uniques and tertiaries) at their drop rates rather than as you happened to get them, less your
 * supplies and death costs per kill, times your kills per hour. Everything at today's prices, so the difference from
 * the actual figure beside it is luck and not prices moving.
 */
@Value
public class OnRateView
{
	public static final int MIN_KILLS = 30;
	public static final int MIN_RAIDS = 10;
	public static final long MIN_ACTIVE_MS = 3_600_000L;
	/**
	 * The kills whose mode, team size and loot choice give your chance of each drop.
	 */
	public static final int RECENT_KILLS = 100;
	/**
	 * Standard errors either side of the common loot for the range shown: 95 times in 100.
	 */
	static final double RANGE = 1.96;

	/**
	 * Why there is no figure, or null when there is one.
	 */
	public enum Missing
	{
		/**
		 * The boss's drop rates aren't published.
		 */
		NO_RATES,
		/**
		 * Not enough kills or time tracked yet.
		 */
		TOO_FEW,
	}

	Missing missing;
	/**
	 * Kills (raids, runs) and fighting time behind the figures, and how many are needed.
	 */
	int units;
	int unitsNeeded;
	long activeMs;
	long onRatePerHour;
	long lowPerHour;
	long highPerHour;
	/**
	 * What the same trips actually made per hour, at today's prices.
	 */
	long actualPerHour;
	long commonPerKill;
	long dropsPerKill;
	long costPerKill;
	double killsPerHour;
	/**
	 * A followed drop has no price (untradeable): it counts as 0.
	 */
	boolean untradeable;
	/**
	 * Loot is at high alchemy values (and costs as recorded) rather than everything at today's prices.
	 */
	boolean highAlch;

	/**
	 * @param trips      the finished trips to go by, oldest first
	 * @param today      values lines at today's prices
	 * @param priceToday an item's price today; 0 when it can't be traded
	 */
	public static OnRateView of(BossDefinition boss, List<Trip> trips, Valuation today, IntToLongFunction priceToday)
	{
		return of(boss, trips, today, priceToday, false);
	}

	/**
	 * @param highAlch the trips are already valued at high alchemy, and priceToday gives alch values
	 */
	public static OnRateView of(BossDefinition boss, List<Trip> trips, Valuation today, IntToLongFunction priceToday,
		boolean highAlch)
	{
		boolean perTrip = boss.isLootEventEndsTrip();
		int needed = perTrip || boss.getTripModel() == TripModel.ONE_RAID ? MIN_RAIDS : MIN_KILLS;
		List<Kill> kills = new ArrayList<>();
		long activeMs = 0;
		int finished = 0;
		for (Trip trip : trips)
		{
			if (trip.isOpen())
			{
				continue;
			}
			finished++;
			activeMs += trip.getActiveMs();
			kills.addAll(trip.getKills());
		}
		int units = perTrip ? finished : kills.size();
		if (!boss.hasPublishedRates())
		{
			return missing(Missing.NO_RATES, units, needed, activeMs);
		}
		if (units < needed || kills.isEmpty() || activeMs < MIN_ACTIVE_MS)
		{
			return missing(Missing.TOO_FEW, units, needed, activeMs);
		}

		Set<Integer> followed = new HashSet<>();
		for (ExpectedDrop drop : boss.getDrops())
		{
			followed.add(drop.getItemId());
		}

		// Common loot per kill, and how sure that mean is
		int n = kills.size();
		double commonTotal = 0;
		long costs = 0;
		long actual = 0;
		List<double[]> perTripCommon = new ArrayList<>();
		List<Double> perKillCommon = new ArrayList<>();
		for (Trip trip : trips)
		{
			if (trip.isOpen())
			{
				continue;
			}
			double tripCommon = 0;
			for (Kill kill : trip.getKills())
			{
				double common = 0;
				for (ItemEntry entry : kill.getLoot())
				{
					if (!followed.contains(entry.getItemId()))
					{
						common += today.loot(entry);
					}
				}
				perKillCommon.add(common);
				tripCommon += common;
			}
			perTripCommon.add(new double[]{tripCommon, trip.getKills().size()});
			commonTotal += tripCommon;
			costs += TripMath.totalCost(trip, today);
			actual += TripMath.netProfit(trip, today);
		}
		double common = commonTotal / n;
		double standardError = perTrip ? ratioError(perTripCommon, common, n) : meanError(perKillCommon, common);

		// The followed drops at their rates, for the kind of kills you've been doing lately
		List<Kill> recent = kills.subList(Math.max(0, n - RECENT_KILLS), n);
		double drops = 0;
		boolean untradeable = false;
		for (ExpectedDrop drop : boss.getDrops())
		{
			if (drop.getKind() == DropKind.PET)
			{
				continue;
			}
			double chance = 0;
			for (Kill kill : recent)
			{
				chance += boss.countsForLuck(kill) ? drop.chance(KillContext.of(kill)) : 0;
			}
			chance /= recent.size();
			long price = priceToday.applyAsLong(drop.getItemId());
			untradeable |= price <= 0 && chance > 0;
			drops += chance * Math.max(0, price);
		}

		double cost = (double) costs / n;
		double hours = activeMs / 3_600_000.0;
		double killsPerHour = n / hours;
		double perKill = common + drops - cost;
		return new OnRateView(null, units, needed, activeMs, Math.round(perKill * killsPerHour),
			Math.round((perKill - RANGE * standardError) * killsPerHour),
			Math.round((perKill + RANGE * standardError) * killsPerHour), Math.round(actual / hours),
			Math.round(common), Math.round(drops), Math.round(cost), killsPerHour, untradeable, highAlch);
	}

	private static OnRateView missing(Missing why, int units, int needed, long activeMs)
	{
		return new OnRateView(why, units, needed, activeMs, 0, 0, 0, 0, 0, 0, 0, 0, false, false);
	}

	/**
	 * The standard error of the mean of values.
	 */
	static double meanError(List<Double> values, double mean)
	{
		int n = values.size();
		if (n < 2)
		{
			return 0;
		}
		double squares = 0;
		for (double value : values)
		{
			squares += (value - mean) * (value - mean);
		}
		return Math.sqrt(squares / (n - 1) / n);
	}

	/**
	 * The standard error of a per-kill mean when the loot is only known per trip (a claim covers a whole run): the
	 * trips are the sample, each with its own number of kills.
	 *
	 * @param trips each trip's {total, kills}
	 */
	static double ratioError(List<double[]> trips, double perKill, int kills)
	{
		int m = trips.size();
		if (m < 2 || kills == 0)
		{
			return 0;
		}
		double squares = 0;
		for (double[] trip : trips)
		{
			double off = trip[0] - perKill * trip[1];
			squares += off * off;
		}
		double meanKills = (double) kills / m;
		return Math.sqrt(squares / (m - 1) / m) / meanKills;
	}
}
