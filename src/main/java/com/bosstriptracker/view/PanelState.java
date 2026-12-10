package com.bosstriptracker.view;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.RunOutlook;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

@Value
@Builder(toBuilder = true)
public class PanelState
{
	public enum Status
	{
		LOGGED_OUT,
		LOADING,
		IN_TRIP,
		/**
		 * Logged out mid-trip, within the grace period.
		 */
		PAUSED,
		/**
		 * Paused in the boss's area (Pause button or idle), or waiting just outside it.
		 */
		AFK_PAUSED,
		IDLE,
		/**
		 * On a Leagues, Deadman, beta or tournament world, where nothing is tracked.
		 */
		UNTRACKED_WORLD,
	}

	/**
	 * History cards shown at first, and added by each "Show more".
	 */
	public static final int HISTORY_PAGE = 50;

	/**
	 * The boss shown in all three tabs.
	 */
	BossDefinition boss;
	/**
	 * Every boss in the dropdown, with which one has a trip in progress.
	 */
	List<BossOption> bosses;
	/**
	 * Selected variant chip; null for All.
	 */
	String variant;
	/**
	 * The tags on the shown boss's trips, and the one History and Lifetime are filtered by (null for every trip).
	 */
	List<TripTags.Count> tags;
	String tagFilter;
	/**
	 * Status of the shown boss: a trip for another boss keeps tracking but shows here as IDLE.
	 */
	Status status;
	/**
	 * The shown boss's trip in progress, or its most recent completed trip when idle; null if there are none.
	 */
	TripView currentTrip;
	/**
	 * The newest completed trips (a page at a time), newest first.
	 */
	List<TripView> history;
	/**
	 * Completed trips for the selected chip, including those not in {@link #history} yet.
	 */
	int historyTotal;
	LifetimeView lifetime;
	/**
	 * Null when no goal is set.
	 */
	GoalView goal;
	/**
	 * The account's profit goal; null when none is set.
	 */
	ProfitGoalView profitGoal;
	/**
	 * The Home page: the account across every boss; null while no history is loaded.
	 */
	HomeView home;
	/**
	 * How items are valued when not at the recorded price, for a note under the boss dropdown; else null.
	 */
	String valueNote;
	/**
	 * The shown boss's uniques, item id to name: what a teammate's drop is picked from.
	 */
	@Builder.Default
	Map<Integer, String> uniqueNames = Collections.emptyMap();
	/**
	 * The caption for loot on a share card: it says so when loot isn't at the recorded price.
	 */
	@Builder.Default
	String lootCaption = "Loot";
	/**
	 * Why the open trip's clock is stopped, e.g. "Trip paused (idle)"; null while it runs.
	 */
	String pauseText;
	/**
	 * The clock is paused in the boss's area, so the Pause button reads Resume.
	 */
	boolean pausedInLair;
	/**
	 * Pausing is possible: in the shown boss's area on an open trip.
	 */
	boolean canPause;
	/**
	 * The file an unreadable history was moved to when a new one was started, or null.
	 */
	String corruptBackup;
	boolean readOnly;
	/**
	 * A save couldn't be written and is being tried again.
	 */
	boolean unsaved;
	/**
	 * When the boss you're fighting spawned, for the live kill timer (the game's Fight duration counts from the
	 * spawn); null between kills or when the shown boss has no trip running.
	 */
	Long killStartedAt;
	/**
	 * The shown boss's run at stake (the Fortis Colosseum, the Doom of Mokhaiotl): what it holds and what going on
	 * would bring; null when there's none to show.
	 */
	RunOutlook runStake;
	/**
	 * Your display name, for share cards; null if unknown.
	 */
	String playerName;
}
