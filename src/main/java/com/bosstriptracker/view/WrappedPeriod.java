package com.bosstriptracker.view;

import java.time.*;
import java.time.format.*;
import java.util.*;
import lombok.*;

/**
 * The year or month a {@link Wrapped} card covers. A trip belongs to the period it started in.
 */
@Value
public class WrappedPeriod {
	/**
	 * Trips a card needs before it says anything worth sharing.
	 */
	public static final int MIN_YEAR_TRIPS = 10;
	public static final int MIN_MONTH_TRIPS = 3;
	/**
	 * Or as many kills from RuneLite's records or the player's screenshots, with fewer tracked trips.
	 */
	static final int MIN_YEAR_KILLS = 20;
	static final int MIN_MONTH_KILLS = 5;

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

	public static WrappedPeriod year(int year) {
		return new WrappedPeriod(String.valueOf(year), LocalDate.of(year, 1, 1), LocalDate.of(year + 1, 1, 1), MIN_YEAR_TRIPS);
	}

	public int minKills() {
		return isYear() ? MIN_YEAR_KILLS : MIN_MONTH_KILLS;
	}

	public static WrappedPeriod month(YearMonth month) {
		return new WrappedPeriod(month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.getYear(),
			month.atDay(1), month.plusMonths(1).atDay(1), MIN_MONTH_TRIPS);
	}

	/**
	 * The year to wrap up today: this one, or in January the one that just ended.
	 */
	public static WrappedPeriod yearFor(LocalDate today) {
		return year(today.getMonthValue() == 1 ? today.getYear() - 1 : today.getYear());
	}

	public static WrappedPeriod monthFor(LocalDate today) {
		return month(YearMonth.from(today));
	}

	public WrappedPeriod previous() {
		return isYear() ? year(from.getYear() - 1) : month(YearMonth.from(from).minusMonths(1));
	}

	public boolean isYear() {
		return minTrips == MIN_YEAR_TRIPS;
	}

	public boolean covers(long first, long last, ZoneId zone) {
		return first > 0 && last >= first && contains(Wrapped.day(first, zone)) && contains(Wrapped.day(last, zone));
	}

	public boolean contains(LocalDate day) {
		return !day.isBefore(from) && day.isBefore(until);
	}

	public String title() {
		return name + " Wrapped";
	}
}
