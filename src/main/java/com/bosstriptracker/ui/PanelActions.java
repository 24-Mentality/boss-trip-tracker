package com.bosstriptracker.ui;

import com.bosstriptracker.view.*;
import java.util.*;

/**
 * What the panel's buttons do. Called on the Swing thread.
 */
public interface PanelActions
{
	/**
	 * Show this boss in all three tabs.
	 */
	void selectBoss(String bossId);

	/**
	 * @param variant variant id, or null for All
	 */
	void selectVariant(String variant);

	/**
	 * @param killCount kill count of your last unique from before tracking; null clears it
	 */
	void setLastUniqueKc(Integer killCount);

	/**
	 * Uniques a run's reward screen showed and a death took, from runs before tracking: added to the shown boss's.
	 */
	default void addPastLostUnique(int itemId, int count)
	{
	}

	/**
	 * Forgets the shown boss's uniques entered as lost before tracking.
	 */
	default void clearPastLostUniques()
	{
	}

	void deleteTrip(String tripId);

	/**
	 * Splits a trip's uniques between this many people; fewer than two removes the split.
	 */
	void setTripSplit(String tripId, int size);

	/**
	 * Adds one of the boss's uniques to a trip as a teammate's drop.
	 */
	void addTeamDrop(String tripId, int itemId);

	/**
	 * Removes a teammate's drop from a trip, by its place in the trip's list of them.
	 */
	void removeTeamDrop(String tripId, int index);

	void clearHistory();

	void exportCsv();

	/**
	 * Make a share card for the shown boss: copy it to the clipboard and save it as a screenshot.
	 */
	void shareCard();

	/**
	 * Make a Wrapped card of every boss's trips this year (in January, last year) or this month.
	 */
	void shareWrapped(boolean year);

	/**
	 * Make a Wrapped card of every boss's trips in one month, picked from those with enough of them.
	 */
	void shareWrappedMonth(java.time.YearMonth month);

	/**
	 * Make the all-time card: every boss RuneLite itself has a kill count or loot for, tracked here or not.
	 */
	void shareAllTime();

	/**
	 * @return the sections left off the Wrapped and all-time cards
	 */
	Set<WrappedSection> wrappedHidden();

	void setWrappedHidden(Set<WrappedSection> hidden);

	/**
	 * Ask for the player's RuneLite screenshots folder and read its names, for the Wrapped cards.
	 */
	default void readScreenshots(java.awt.Component parent)
	{
	}

	/**
	 * Show a finished trip in the History tab, paging in older trips if it isn't listed yet.
	 */
	void showTrip(String tripId);

	/**
	 * @param target kills; 0 removes the goal
	 * @param countFrom when the count starts (now, or a trip's start); null keeps a running goal's count, and starts
	 *                  a new one from the trip in progress, or else now
	 */
	void setGoal(int target, Long countFrom);

	/**
	 * Restarts the shown boss's goal count from {@code countFrom} (now, or a trip's start).
	 */
	void restartGoalFrom(long countFrom);

	/**
	 * Pause or resume the trip and goal clocks.
	 */
	void togglePause();
}
