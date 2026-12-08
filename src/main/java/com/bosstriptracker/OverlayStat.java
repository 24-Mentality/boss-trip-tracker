package com.bosstriptracker;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Everything an overlay row can show. Goal stats are hidden while no goal is set (the kill goal's, and the account's
 * profit goal), trip stats while no trip is shown. The names are also the saved config values, so don't rename them.
 */
@Getter
@RequiredArgsConstructor
public enum OverlayStat
{
	KILLS_PER_HOUR("Kills per hour (KPH)"),
	TIME_TO_GOAL("Time to goal (TTG)"),
	KILLS_DONE("Goal kills done"),
	KILLS_LEFT("Goal kills left"),
	CURRENT_KILL("Current kill"),
	TRIP_TIME("Trip time"),
	KILLS("Kills this trip"),
	AVERAGE_KILL("Avg kill"),
	PB("Trip best (fastest kill)"),
	NET_PROFIT("Net profit"),
	NET_GP_PER_HOUR("Net GP/hr"),
	PROFIT_GOAL("Profit goal"),
	LUCK("Luck"),
	KC_TODAY("Kills today"),
	KC_THIS_WEEK("Kills this week"),
	KC_THIS_MONTH("Kills this month");

	private final String label;

	@Override
	public String toString()
	{
		return label;
	}
}
