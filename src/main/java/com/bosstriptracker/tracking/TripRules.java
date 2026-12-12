package com.bosstriptracker.tracking;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.model.Trip;

/**
 * Small rules about when an open trip is over.
 */
final class TripRules
{
	private TripRules()
	{
	}

	/**
	 * Whether a trip left open by a logout is over at the next login because the logout lost the run: the boss loses
	 * runs that way (the Fortis Colosseum) and the run had begun (a wave done). A trip with nothing done yet, opened by
	 * walking into the lobby, carries on as usual.
	 *
	 * @param suspendedByLogout whether the trip was left open by a logout (not by walking out)
	 */
	static boolean runLostOnLogout(BossDefinition boss, Trip trip, boolean suspendedByLogout)
	{
		return suspendedByLogout && boss.isRunLostOnLogout() && trip != null && !trip.getKills().isEmpty();
	}
}
