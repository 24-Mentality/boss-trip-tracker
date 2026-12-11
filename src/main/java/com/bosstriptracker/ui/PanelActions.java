package com.bosstriptracker.ui;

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
	 * @return whether the "Open panel on entry" setting is on at all
	 */
	boolean openPanelOnEntry();

	/**
	 * @return the ids of the bosses that don't open the panel when their area is entered
	 */
	java.util.Set<String> panelOnEntryOff();

	void setPanelOnEntryOff(java.util.Set<String> bossIds);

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
	 * Sets the account's profit goal, counted from now: a GP amount, or an item (its price today is the target).
	 * Both 0 removes the goal.
	 */
	void setProfitGoal(long targetGp, int itemId);

	/**
	 * Replaces a trip's own tags; an empty list removes them.
	 */
	void setTripTags(String tripId, java.util.List<String> tags);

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

	/**
	 * Limits History and Lifetime to the trips with a tag; null shows every trip.
	 */
	void selectTag(String tag);

	/**
	 * Shows the next page of older trips in History.
	 */
	void showMoreHistory();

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
	 * @return whether the most valuable drops are drawn as tiles on the Wrapped and all-time cards; a list otherwise
	 */
	boolean dropsAsTiles();

	void setDropsAsTiles(boolean tiles);

	/**
	 * @return whether Home shows its most valuable drops as tiles, which it does until the list is chosen
	 */
	boolean homeDropsAsTiles();

	void setHomeDropsAsTiles(boolean tiles);

	/**
	 * Makes the year's, the month's and the all-time cards for Customize to preview, before its choices are applied and
	 * with their icons loaded. Nothing is copied, saved or looked up online.
	 *
	 * @param month the month's card to make; null for this month
	 * @param then  called on the Swing thread
	 */
	void previewCards(java.time.YearMonth month, java.util.function.Consumer<CardPreviews> then);

	/**
	 * Make the all-time card: every boss RuneLite itself has a kill count or loot for, tracked here or not.
	 */
	void shareAllTime();

	/**
	 * @return the sections left off the Wrapped and all-time cards
	 */
	java.util.Set<com.bosstriptracker.view.WrappedSection> wrappedHidden();

	void setWrappedHidden(java.util.Set<com.bosstriptracker.view.WrappedSection> hidden);

	/**
	 * @return how the Wrapped and all-time cards are laid out
	 */
	com.bosstriptracker.view.CardShape wrappedShape();

	void setWrappedShape(com.bosstriptracker.view.CardShape shape);

	/**
	 * Copies a death recap as an image and saves it to the screenshots folder.
	 */
	void shareRecap(com.bosstriptracker.view.DeathRecapView recap);

	/**
	 * Shows the folder a death's replay was saved in.
	 */
	void showReplay(com.bosstriptracker.view.DeathRecapView recap);

	/**
	 * Show a finished trip in the History tab, paging in older trips if it isn't listed yet.
	 */
	void showTrip(String tripId);

	void exportJson();

	void importJson();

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
