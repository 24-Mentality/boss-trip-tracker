package com.bosstriptracker.view;

import java.time.*;
import java.time.format.*;
import java.time.temporal.*;
import java.util.*;
import lombok.*;

/**
 * Tracked kills by calendar day, for the overlay's today / week / month rows. Weeks start on Monday. Only kills this
 * plugin saw have a date.
 */
public final class KillCalendar
{
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH);

	/**
	 * Kills today, this week and this month.
	 */
	@Value
	public static class Totals
	{
		int today;
		int week;
		int month;
	}

	private KillCalendar()
	{
	}

	public static Totals totals(Map<LocalDate, Integer> kills, LocalDate today)
	{
		LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
		LocalDate first = today.withDayOfMonth(1);
		int week = 0;
		int month = 0;
		for (Map.Entry<LocalDate, Integer> e : kills.entrySet())
		{
			LocalDate day = e.getKey();
			if (!day.isAfter(today))
			{
				week += day.isBefore(monday) ? 0 : e.getValue();
				month += day.isBefore(first) ? 0 : e.getValue();
			}
		}
		return new Totals(kills.getOrDefault(today, 0), week, month);
	}

	/**
	 * For a day's tooltip, e.g. "Mon 6 Oct 2026".
	 */
	public static String dayName(LocalDate day)
	{
		return DAY.format(day);
	}
}
