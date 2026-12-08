package com.bosstriptracker.view;

import java.time.YearMonth;
import java.util.Collections;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Value;

/**
 * What the finished trips of one boss add up to beyond the totals: the record trips, what dying has cost, and supply
 * cost and profit per kill by month. Worked out by {@link Insights}.
 */
@Value
public class InsightsView
{
	public static final InsightsView EMPTY = new InsightsView(Collections.emptyList(), null, Collections.emptyList());

	@Getter
	@RequiredArgsConstructor
	public enum RecordKind
	{
		MOST_PROFIT("Most profitable trip"),
		BEST_GP_HOUR("Highest net GP/hr on a trip"),
		CHEAPEST("Cheapest per %s"),
		MOST_KILLS("Most %s in one trip"),
		DEATHLESS("Longest run without dying"),
		FASTEST("Fastest %s");

		private final String label;
	}

	/**
	 * A record and the trip that holds it.
	 */
	@Value
	public static class Record
	{
		RecordKind kind;
		String tripId;
		long tripStartedAt;
		/**
		 * Coins, coins per hour, coins per kill, kills, kills, or milliseconds, by {@link #kind}.
		 */
		long value;
	}

	/**
	 * What dying has cost over the trips: fees paid, and the supplies used on the attempts that ended in a death.
	 */
	@Value
	public static class DeathCosts
	{
		int deaths;
		/**
		 * Reclaim and gravestone fees and grave moves.
		 */
		long fees;
		/**
		 * Supplies used between the kill before each death and the death. An estimate for deaths recorded without it:
		 * the trip's supplies by the share of its time that attempt took.
		 */
		long attemptSupplies;
		boolean attemptEstimated;
		/**
		 * Net profit of every trip, deaths included, to set the cost against.
		 */
		long netProfit;

		public long total()
		{
			return fees + attemptSupplies;
		}
	}

	/**
	 * One calendar month of finished trips.
	 */
	@Value
	public static class Month
	{
		YearMonth month;
		int kills;
		long supplyCost;
		long netProfit;

		public long supplyPerKill()
		{
			return kills == 0 ? 0 : supplyCost / kills;
		}

		public long netPerKill()
		{
			return kills == 0 ? 0 : netProfit / kills;
		}
	}

	/**
	 * Empty until there are {@link Insights#MIN_RECORD_TRIPS} trips with a kill.
	 */
	List<Record> records;
	/**
	 * Null without deaths.
	 */
	DeathCosts deaths;
	/**
	 * Months with a kill, oldest first.
	 */
	List<Month> months;
}
