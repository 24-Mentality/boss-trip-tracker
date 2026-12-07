package com.bosstriptracker.view;

import com.bosstriptracker.model.AccountHistory;
import com.bosstriptracker.model.BossHistory;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripMath;
import com.bosstriptracker.model.Valuation;
import java.util.Map;
import lombok.Value;

/**
 * The account's profit goal: a GP target, or an item to save for, against the net profit of every boss's trips
 * since it was set.
 */
@Value
public class ProfitGoalView
{
	/**
	 * The target in GP: the amount entered, or the item's price today.
	 */
	long target;
	/**
	 * The item saved for; 0 for a plain GP target.
	 */
	int itemId;
	/**
	 * Its name; null for a plain GP target.
	 */
	String itemName;
	/**
	 * Net profit of the trips started since the goal was set, at every boss, a trip in progress included.
	 */
	long earned;
	long startedAt;
	/**
	 * The shown boss's net profit per hour of fighting and per finished trip, over everything tracked there; 0
	 * when unknown or not positive (the goal is then never reached at this boss).
	 */
	long bossNetPerHour;
	long bossNetPerTrip;
	String bossName;

	public long getRemaining()
	{
		return Math.max(0, target - earned);
	}

	public boolean isReached()
	{
		return earned >= target;
	}

	/**
	 * @return progress from 0 to 1
	 */
	public double getProgress()
	{
		return target <= 0 ? 1 : Math.min(1, Math.max(0, (double) earned / target));
	}

	/**
	 * @return hours of fighting at the shown boss to earn the rest, or null when its rate is unknown or a loss
	 */
	public Double getHoursToGo()
	{
		return bossNetPerHour > 0 ? (double) getRemaining() / bossNetPerHour : null;
	}

	/**
	 * @return trips at the shown boss to earn the rest, rounded up, or null when unknown
	 */
	public Long getTripsToGo()
	{
		return bossNetPerTrip > 0 ? (getRemaining() + bossNetPerTrip - 1) / bossNetPerTrip : null;
	}

	/**
	 * Net profit of every trip that started at or after {@code since}, at every boss; trips in progress count.
	 *
	 * @param except a trip left out (the one in progress, added by the caller as it changes), or null
	 */
	public static long earned(AccountHistory history, long since, Trip except)
	{
		return earned(history, since, except, Valuation.RECORDED);
	}

	/**
	 * A trip's net profit as it is shown, given its boss's id.
	 */
	public interface Net
	{
		long of(String bossId, Trip trip);
	}

	/**
	 * @param net each trip's net profit as the panel shows it (prices chosen, splits applied)
	 */
	public static long earned(AccountHistory history, long since, Trip except, Net net)
	{
		long earned = 0;
		for (Map.Entry<String, BossHistory> boss : history.getBosses().entrySet())
		{
			for (Trip trip : boss.getValue().getTrips())
			{
				if (trip != except && trip.getStartedAt() >= since)
				{
					earned += net.of(boss.getKey(), trip);
				}
			}
		}
		return earned;
	}

	/**
	 * @param valuation what loot and costs are valued at
	 */
	public static long earned(AccountHistory history, long since, Trip except, Valuation valuation)
	{
		long earned = 0;
		for (BossHistory boss : history.getBosses().values())
		{
			for (Trip trip : boss.getTrips())
			{
				if (trip != except && trip.getStartedAt() >= since)
				{
					earned += TripMath.netProfit(trip, valuation);
				}
			}
		}
		return earned;
	}
}
