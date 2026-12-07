package com.bosstriptracker.tracking;

import com.bosstriptracker.model.DeathRecord;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripMath;

/**
 * What each death cost in supplies: the value used between the kill (or death, or start of the trip) before it and
 * the death, saved on the death as {@link DeathRecord#getAttemptSupplyCost()}. Watches the trip rather than being
 * told, so every way a kill or a death is recorded is covered. Holds no client state.
 */
class AttemptCost
{
	private String tripId;
	/**
	 * The trip's supply cost at the last kill, death or start; null when that isn't known (a trip picked up again
	 * after the client was closed, until its next kill).
	 */
	private Long base;
	private int kills;
	private int deaths;
	/**
	 * The tick the newest deaths were first seen in; they are settled a tick later, once the charges of the tick
	 * you died in have been counted.
	 */
	private int unsettledSince = -1;
	private int unsettledFrom = -1;

	void reset()
	{
		tripId = null;
		base = null;
		unsettledSince = -1;
		unsettledFrom = -1;
	}

	/**
	 * Called at the end of every tick's accounting while a trip is open.
	 */
	void tick(Trip trip, int tick)
	{
		if (trip == null)
		{
			reset();
			return;
		}
		if (!trip.getId().equals(tripId))
		{
			reset();
			tripId = trip.getId();
			kills = trip.getKills().size();
			deaths = trip.getDeaths().size();
			// Seen from its start, everything so far belongs to the first attempt
			base = kills == 0 && deaths == 0 ? Long.valueOf(0) : null;
			return;
		}
		if (unsettledSince >= 0 && tick > unsettledSince)
		{
			settle(trip);
		}
		if (trip.getDeaths().size() < deaths)
		{
			// A death was removed
			deaths = trip.getDeaths().size();
			unsettledSince = -1;
		}
		if (trip.getKills().size() != kills)
		{
			kills = trip.getKills().size();
			if (unsettledSince < 0)
			{
				base = TripMath.supplyCost(trip);
			}
		}
		if (trip.getDeaths().size() > deaths && unsettledSince < 0)
		{
			unsettledFrom = deaths;
			unsettledSince = tick;
		}
	}

	/**
	 * The trip is ending: a death still waiting is settled with what has been counted so far.
	 */
	void finish(Trip trip)
	{
		if (trip != null && trip.getId().equals(tripId))
		{
			if (trip.getDeaths().size() > deaths && unsettledSince < 0)
			{
				unsettledFrom = deaths;
				unsettledSince = 0;
			}
			if (unsettledSince >= 0)
			{
				settle(trip);
			}
		}
		reset();
	}

	private void settle(Trip trip)
	{
		long cost = TripMath.supplyCost(trip);
		for (int i = Math.max(0, unsettledFrom); i < trip.getDeaths().size(); i++)
		{
			DeathRecord death = trip.getDeaths().get(i);
			if (death.getAttemptSupplyCost() == null && base != null)
			{
				// Deaths recorded in the same tick share one attempt: the first carries it
				death.setAttemptSupplyCost(i == Math.max(0, unsettledFrom) ? Math.max(0, cost - base) : 0L);
			}
		}
		deaths = trip.getDeaths().size();
		base = cost;
		unsettledSince = -1;
		unsettledFrom = -1;
	}
}
