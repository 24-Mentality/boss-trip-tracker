package com.bosstriptracker.view;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;
import lombok.Value;

/**
 * The year or month a {@link Wrapped} card covers. A trip belongs to the period it started in.
 */
@Value
public class WrappedPeriod
{
	/**
	 * Trips a card needs before it says anything worth sharing.
	 */
	public static final int MIN_YEAR_TRIPS = 10;
	public static final int MIN_MONTH_TRIPS = 3;

	/**
	 * "2026" or "December 2026".
	 */
	String name;
	LocalDate from;
	/**
	 * The first day after the period.
	 */
	LocalDate until;
	int minTrips;

	public static WrappedPeriod year(int year)
	{
		return new WrappedPeriod(String.valueOf(year), LocalDate.of(year, 1, 1), LocalDate.of(year + 1, 1, 1), MIN_YEAR_TRIPS);
	}

	public static WrappedPeriod month(YearMonth month)
	{
		return new WrappedPeriod(month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.getYear(),
			month.atDay(1), month.plusMonths(1).atDay(1), MIN_MONTH_TRIPS);
	}

	/**
	 * The year to wrap up today: this one, or in January the one that just ended.
	 */
	public static WrappedPeriod yearFor(LocalDate today)
	{
		return year(today.getMonthValue() == 1 ? today.getYear() - 1 : today.getYear());
	}

	public static WrappedPeriod monthFor(LocalDate today)
	{
		return month(YearMonth.from(today));
	}

	public WrappedPeriod previous()
	{
		return isYear() ? year(from.getYear() - 1) : month(YearMonth.from(from).minusMonths(1));
	}

	public boolean isYear()
	{
		return minTrips == MIN_YEAR_TRIPS;
	}

	public boolean contains(LocalDate day)
	{
		return !day.isBefore(from) && day.isBefore(until);
	}

	public String title()
	{
		return name + " Wrapped";
	}
}
