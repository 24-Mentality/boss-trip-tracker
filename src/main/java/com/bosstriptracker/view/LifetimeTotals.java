package com.bosstriptracker.view;

import lombok.*;
import com.bosstriptracker.model.*;
import java.time.*;
import java.util.*;

/**
 * Running totals over trips for the Lifetime tab. The totals of finished trips are kept and the trip in progress is
 * added on top of a copy, so the whole history isn't added up again on every update.
 */
@RequiredArgsConstructor
final class LifetimeTotals
{
	int trips;
	int kills;
	int deaths;
	int pets;
	long activeMs;
	long loot;
	long supplies;
	long dropped;
	long deathCost;
	long firstStartedAt = Long.MAX_VALUE;
	/**
	 * Net profit of each finished trip, oldest first.
	 */
	final List<Long> netPerTrip = new ArrayList<>();
	final Map<String, Integer> choices = new HashMap<>();
	long killMsTotal;
	int killMsCount;
	final ItemTotals lootItems = new ItemTotals();
	final ItemTotals supplyItems = new ItemTotals();
	final ItemTotals droppedItems = new ItemTotals();
	/**
	 * Kills per calendar day, in {@link #zone}.
	 */
	final Map<LocalDate, Integer> killsByDay = new TreeMap<>();
	/**
	 * Net profit of finished trips by the calendar day each started, in {@link #zone}.
	 */
	final Map<LocalDate, Long> netByDay = new TreeMap<>();
	private final ZoneId zone;

	/**
	 * @param now current time, for the running segment of an open trip
	 */
	void add(Trip trip, long now)
	{
		trips++;
		kills += trip.getKills().size();
		deaths += trip.getDeaths().size();
		activeMs += trip.activeMsAt(now);
		loot += TripMath.lootValue(trip);
		supplies += TripMath.supplyCost(trip);
		dropped += TripMath.droppedCost(trip);
		deathCost += TripMath.deathCost(trip);
		firstStartedAt = Math.min(firstStartedAt, trip.getStartedAt());
		supplyItems.addAll(trip.getSupplies());
		droppedItems.addAll(trip.getDropped());
		for (Kill kill : trip.getKills())
		{
			lootItems.addAll(kill.getLoot());
			if (kill.isPet())
			{
				pets++;
			}
			if (kill.getChoice() != null)
			{
				choices.merge(kill.getChoice(), 1, Integer::sum);
			}
			killsByDay.merge(Wrapped.day(kill.getEndedAt(), zone), 1, Integer::sum);
			if (kill.getDurationMs() != null)
			{
				killMsTotal += kill.getDurationMs();
				killMsCount++;
			}
		}
		if (!trip.isOpen())
		{
			long net = TripMath.netProfit(trip);
			netPerTrip.add(net);
			netByDay.merge(Wrapped.day(trip.getStartedAt(), zone), net, Long::sum);
		}
	}

	LifetimeTotals copy()
	{
		LifetimeTotals copy = new LifetimeTotals(zone);
		copy.trips = trips;
		copy.kills = kills;
		copy.deaths = deaths;
		copy.pets = pets;
		copy.activeMs = activeMs;
		copy.loot = loot;
		copy.supplies = supplies;
		copy.dropped = dropped;
		copy.deathCost = deathCost;
		copy.firstStartedAt = firstStartedAt;
		copy.netPerTrip.addAll(netPerTrip);
		copy.choices.putAll(choices);
		copy.killMsTotal = killMsTotal;
		copy.killMsCount = killMsCount;
		copy.lootItems.addAll(lootItems);
		copy.supplyItems.addAll(supplyItems);
		copy.droppedItems.addAll(droppedItems);
		copy.killsByDay.putAll(killsByDay);
		copy.netByDay.putAll(netByDay);
		return copy;
	}

	Long averageKillMs()
	{
		return killMsCount == 0 ? null : killMsTotal / killMsCount;
	}

	long trackedSince()
	{
		return trips == 0 ? 0 : firstStartedAt;
	}
}
