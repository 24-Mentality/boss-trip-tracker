package com.bosstriptracker.tracking;

import com.bosstriptracker.boss.*;
import com.bosstriptracker.model.*;
import com.bosstriptracker.pricing.*;

/**
 * The state the tracker's parts share, all on the client thread: the boss shown, the loaded history, the trip in
 * progress and where the player is.
 */
class TripSession
{
	/**
	 * The boss the panel shows. Changing it never affects tracking.
	 */
	BossDefinition selectedBoss;

	/**
	 * Variant chip selected for the shown boss; null for All.
	 */
	String selectedVariant;

	/**
	 * The tag History and Lifetime are filtered by for the shown boss; null for every trip.
	 */

	AccountHistory history;

	boolean readOnly;

	/**
	 * Where an unreadable history file was moved when this account's history was loaded, or null.
	 */
	String corruptBackup;

	/**
	 * A save couldn't be written and is being tried again; the history in memory is ahead of the files.
	 */
	boolean unsaved;

	long accountHash = -1;

	boolean loading;

	Trip currentTrip;

	/**
	 * The boss of the current trip; null when there is none.
	 */
	BossDefinition tripBoss;

	/**
	 * When the player logged out mid-trip; the trip resumes if they are back within the grace period.
	 */
	Long suspendedAt;

	Trip lastEndedTrip;

	BossDefinition lastEndedBoss;

	boolean inArea;

	/**
	 * Leagues, Deadman, beta and tournament worlds keep their own records in RuneLite, so they aren't tracked.
	 */
	boolean untrackedWorld;

	/**
	 * The boss whose area you're in; null outside.
	 */
	BossDefinition areaBoss;

	boolean dead;

	/**
	 * The tick the death was reported in, while {@link #dead} and only when the report was the death itself (the
	 * ActorDeath event, ticks before the respawn): what is eaten or used in that tick still counts
	 * ({@link DeathRules#countsSupplies}). -1 otherwise.
	 */
	int deathTick = -1;

	/**
	 * When you died, where a death ends the trip on the spot (the Doom of Mokhaiotl): the trip is closed at the end
	 * of that tick, once its container changes have been counted. Null otherwise.
	 */
	Long deathEndsTripAt;

	int ignoreDeltasUntilTick = -1;

	boolean viewDirty = true;

	boolean historyDirty = true;
	/**
	 * What loot and costs are valued at where they are shown or exported; the saved history keeps recorded prices.
	 */
	Valuation valuation = Valuation.RECORDED;

	/**
	 * Goes up whenever the history changes, so cached totals of finished trips are worked out again.
	 */
	long historyVersion;

	/**
	 * The open trip is waiting outside the lair (walked out), rather than logged out.
	 */
	boolean suspendedOutside;

	/**
	 * The saved history changed: the views and cached totals are worked out again.
	 */
	void historyChanged()
	{
		historyVersion++;
		historyDirty = true;
		viewDirty = true;
	}

	/**
	 * Clears a death: you're alive, and no death ends the trip.
	 *
	 * @param ignoreDeltasUntil container changes up to this tick are still the death's, not use; -1 for none
	 */
	void alive(int ignoreDeltasUntil)
	{
		dead = false;
		deathTick = -1;
		deathEndsTripAt = null;
		ignoreDeltasUntilTick = ignoreDeltasUntil;
	}

	/**
	 * Whether a trip is open and you're in its boss's area.
	 */
	boolean tripInArea()
	{
		return inArea && currentTrip != null;
	}

	/**
	 * @return this boss's saved data, or null when no history is loaded or the boss has none
	 */
	BossHistory bossHistory(BossDefinition boss)
	{
		return history == null ? null : history.getBosses().get(boss.getId());
	}

	/**
	 * @return this boss's saved data, or null when no history is loaded or it is read-only
	 */
	BossHistory writableHistory(BossDefinition boss)
	{
		return history == null || readOnly ? null : history.boss(boss.getId());
	}

	/**
	 * Why the clock is stopped while in the lair on a trip; null while it runs. Kills, loot and supplies still count.
	 */
	InLairPause inLairPause;

	/**
	 * Why the clock is stopped while in the boss's area on a trip.
	 */
	enum InLairPause
	{
		MANUAL,
		IDLE,
	}
}
