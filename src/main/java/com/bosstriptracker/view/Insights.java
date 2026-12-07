package com.bosstriptracker.view;

import com.bosstriptracker.model.DeathRecord;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripMath;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Records, death costs and monthly figures over one boss's finished trips. Pure: reads trips, keeps nothing.
 */
public final class Insights
{
	/**
	 * Records mean little over a handful of trips: none are named until this many trips have a kill.
	 */
	public static final int MIN_RECORD_TRIPS = 3;
	/**
	 * A short trip's GP/hr is mostly its one drop: the GP/hr record needs this much fighting time.
	 */
	public static final long MIN_RATE_TRIP_MS = 15 * 60_000L;

	private Insights()
	{
	}

	/**
	 * @param trips finished trips, oldest first
	 */
	public static InsightsView of(List<Trip> trips, ZoneId zone)
	{
		return new InsightsView(records(trips), deathCosts(trips), months(trips, zone));
	}

	static List<InsightsView.Record> records(List<Trip> trips)
	{
		List<InsightsView.Record> records = new ArrayList<>();
		int withKills = 0;
		Trip profit = null;
		Trip rate = null;
		Trip cheapest = null;
		Trip most = null;
		Trip fastestTrip = null;
		long fastest = Long.MAX_VALUE;
		for (Trip trip : trips)
		{
			int kills = trip.getKills().size();
			if (kills == 0)
			{
				continue;
			}
			withKills++;
			// Strictly better only, so the earliest trip keeps a tied record
			if (profit == null || TripMath.netProfit(trip) > TripMath.netProfit(profit))
			{
				profit = trip;
			}
			if (trip.getActiveMs() >= MIN_RATE_TRIP_MS && (rate == null || gpPerHour(trip) > gpPerHour(rate)))
			{
				rate = trip;
			}
			if (cheapest == null || costPerKill(trip) < costPerKill(cheapest))
			{
				cheapest = trip;
			}
			if (most == null || kills > most.getKills().size())
			{
				most = trip;
			}
			for (Kill kill : trip.getKills())
			{
				if (kill.getDurationMs() != null && kill.getDurationMs() < fastest)
				{
					fastest = kill.getDurationMs();
					fastestTrip = trip;
				}
			}
		}
		if (withKills < MIN_RECORD_TRIPS)
		{
			return records;
		}

		records.add(record(InsightsView.RecordKind.MOST_PROFIT, profit, TripMath.netProfit(profit)));
		if (rate != null)
		{
			records.add(record(InsightsView.RecordKind.BEST_GP_HOUR, rate, gpPerHour(rate)));
		}
		records.add(record(InsightsView.RecordKind.CHEAPEST, cheapest, costPerKill(cheapest)));
		// One raid or run a trip: nothing to compare
		if (most.getKills().size() > 1)
		{
			records.add(record(InsightsView.RecordKind.MOST_KILLS, most, most.getKills().size()));
		}
		InsightsView.Record deathless = deathless(trips);
		if (deathless != null)
		{
			records.add(deathless);
		}
		if (fastestTrip != null)
		{
			records.add(record(InsightsView.RecordKind.FASTEST, fastestTrip, fastest));
		}
		return records;
	}

	private static InsightsView.Record record(InsightsView.RecordKind kind, Trip trip, long value)
	{
		return new InsightsView.Record(kind, trip.getId(), trip.getStartedAt(), value);
	}

	private static long gpPerHour(Trip trip)
	{
		return TripMath.gpPerHour(TripMath.netProfit(trip), trip.getActiveMs());
	}

	private static long costPerKill(Trip trip)
	{
		return TripMath.totalCost(trip) / trip.getKills().size();
	}

	/**
	 * The longest run of kills with no death between them, across trips; the trip is the one the run's last kill was
	 * on. Null without kills.
	 */
	static InsightsView.Record deathless(List<Trip> trips)
	{
		// Kills and deaths in the order they happened: +kill, -death
		TreeMap<Long, List<Object[]>> events = new TreeMap<>();
		for (Trip trip : trips)
		{
			for (Kill kill : trip.getKills())
			{
				events.computeIfAbsent(kill.getEndedAt(), t -> new ArrayList<>()).add(new Object[]{trip, true});
			}
			for (DeathRecord death : trip.getDeaths())
			{
				events.computeIfAbsent(death.getAt(), t -> new ArrayList<>()).add(new Object[]{trip, false});
			}
		}
		int run = 0;
		int best = 0;
		Trip bestTrip = null;
		for (List<Object[]> sameTime : events.values())
		{
			for (Object[] event : sameTime)
			{
				if ((boolean) event[1])
				{
					run++;
					if (run > best)
					{
						best = run;
						bestTrip = (Trip) event[0];
					}
				}
				else
				{
					run = 0;
				}
			}
		}
		return bestTrip == null ? null : record(InsightsView.RecordKind.DEATHLESS, bestTrip, best);
	}

	static InsightsView.DeathCosts deathCosts(List<Trip> trips)
	{
		int deaths = 0;
		long fees = 0;
		long attempts = 0;
		long net = 0;
		boolean estimated = false;
		for (Trip trip : trips)
		{
			net += TripMath.netProfit(trip);
			for (int i = 0; i < trip.getDeaths().size(); i++)
			{
				DeathRecord death = trip.getDeaths().get(i);
				deaths++;
				fees += death.totalCost();
				attempts += attemptSupplyCost(trip, i);
				estimated |= death.getAttemptSupplyCost() == null;
			}
		}
		return deaths == 0 ? null : new InsightsView.DeathCosts(deaths, fees, attempts, estimated, net);
	}

	/**
	 * The supplies used on the attempt that ended in the trip's {@code index}th death: as recorded at the death, or
	 * for deaths from before that was recorded an estimate, the trip's supplies by the share of its time between
	 * the kill (or death, or start) before it and the death.
	 */
	public static long attemptSupplyCost(Trip trip, int index)
	{
		DeathRecord death = trip.getDeaths().get(index);
		if (death.getAttemptSupplyCost() != null)
		{
			return death.getAttemptSupplyCost();
		}
		long from = trip.getStartedAt();
		for (Kill kill : trip.getKills())
		{
			if (kill.getEndedAt() <= death.getAt())
			{
				from = Math.max(from, kill.getEndedAt());
			}
		}
		for (int i = 0; i < index; i++)
		{
			from = Math.max(from, trip.getDeaths().get(i).getAt());
		}
		long end = Math.max(death.getAt(), trip.getEndedAt() != null ? trip.getEndedAt() : trip.getLastActiveAt());
		long whole = end - trip.getStartedAt();
		if (whole <= 0)
		{
			return 0;
		}
		double share = Math.min(1, Math.max(0, (double) (death.getAt() - from) / whole));
		return Math.round(TripMath.supplyCost(trip) * share);
	}

	/**
	 * @return whether any of the trip's deaths has an estimated attempt cost
	 */
	public static boolean attemptEstimated(Trip trip)
	{
		return trip.getDeaths().stream().anyMatch(death -> death.getAttemptSupplyCost() == null);
	}

	/**
	 * Everything the trip's deaths cost: fees and the supplies of the attempts they ended.
	 */
	public static long deathsCost(Trip trip)
	{
		long total = TripMath.deathCost(trip);
		for (int i = 0; i < trip.getDeaths().size(); i++)
		{
			total += attemptSupplyCost(trip, i);
		}
		return total;
	}

	static List<InsightsView.Month> months(List<Trip> trips, ZoneId zone)
	{
		// month -> [kills, supplies, net]
		Map<YearMonth, long[]> byMonth = new TreeMap<>();
		for (Trip trip : trips)
		{
			long at = trip.getEndedAt() != null ? trip.getEndedAt() : trip.getStartedAt();
			long[] sums = byMonth.computeIfAbsent(YearMonth.from(Instant.ofEpochMilli(at).atZone(zone)), m -> new long[3]);
			sums[0] += trip.getKills().size();
			sums[1] += TripMath.supplyCost(trip);
			sums[2] += TripMath.netProfit(trip);
		}
		List<InsightsView.Month> months = new ArrayList<>();
		byMonth.forEach((month, sums) ->
		{
			if (sums[0] > 0)
			{
				months.add(new InsightsView.Month(month, (int) sums[0], sums[1], sums[2]));
			}
		});
		return months;
	}
}
