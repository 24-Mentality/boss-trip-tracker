package com.bosstriptracker.tracking;

/**
 * Which death signals count. The game reports one death twice: the ActorDeath event, then "Oh dear, you are dead!"
 * some ticks later (7 in the Doom of Mokhaiotl logs of 2026-10-23 and 2026-11-22), as you respawn.
 */
final class DeathRules
{
	private DeathRules()
	{
	}

	/**
	 * Where you respawn inside the boss's area (the Doom of Mokhaiotl's lobby), the first signal ends the trip there
	 * and then, so the second finds no trip. It must not count: it would mark you dead with nothing to clear the mark
	 * (only entering or leaving the area does), and the next run's supplies and charges would all be ignored.
	 *
	 * @param tripOpen       a trip is in progress
	 * @param respawnsInside dying puts you back inside the boss's area
	 * @return whether a death signal seen in the area, while not already marked dead, is a death to act on
	 */
	static boolean isNewDeath(boolean tripOpen, boolean respawnsInside)
	{
		return tripOpen || !respawnsInside;
	}

	/**
	 * Nothing after a death is use: the items go to a grave and come back. But the death is reported before the
	 * container changes of its own tick, so what was eaten, drunk or fired in that tick is still use (a Shark eaten
	 * in the tick of a death at the Doom of Mokhaiotl went uncounted on 2026-12-07). The items themselves only go
	 * when you respawn, ticks later (7 in every logged death).
	 *
	 * @param deathTick the tick the ActorDeath event came in; -1 if the death was only seen by its message, which
	 *                  comes with the respawn, when everything carried leaves in the same tick
	 * @return whether container changes and charges processed at the end of this tick may be supplies
	 */
	static boolean countsSupplies(boolean dead, int deathTick, int tick)
	{
		return !dead || tick == deathTick;
	}
}
