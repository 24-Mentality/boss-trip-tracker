package com.bosstriptracker.view;

import java.time.*;
import java.time.format.*;
import java.time.temporal.*;
import java.util.*;
import lombok.*;

/**
 * Tracked kills (or any value) by calendar day, for the History tab's charts and the overlay's today / week / month rows:
 * a week or a month as a bar per day, a year as a bar per month, and a year as a heatmap of days. Weeks start on Monday.
 * Only kills this plugin saw have a date.
 */
public final class KillCalendar
{
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH);
	private static final DateTimeFormatter SHORT_DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
	private static final DateTimeFormatter MONTH_NAME = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

	@Getter
	@RequiredArgsConstructor
	public enum Period
	{
		WEEK("Week", ChronoUnit.WEEKS),
		MONTH("Month", ChronoUnit.MONTHS),
		YEAR("Year", ChronoUnit.YEARS);

		private final String label;
		private final ChronoUnit unit;

		/**
		 * The first day of the period that contains {@code day}.
		 */
		public LocalDate start(LocalDate day)
		{
			return this == WEEK ? day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
				: this == MONTH ? day.withDayOfMonth(1) : day.withDayOfYear(1);
		}

		/**
		 * The period {@code steps} before (negative) or after the one starting at {@code start}; 1 gives the day after it.
		 */
		public LocalDate step(LocalDate start, int steps)
		{
			return start.plus(steps, unit);
		}

		/**
		 * E.g. "5 Oct - 11 Oct 2026", "October 2026" or "2026".
		 */
		public String title(LocalDate start)
		{
			LocalDate last = start.plusDays(6);
			return this == WEEK ? SHORT_DAY.format(start) + " - " + SHORT_DAY.format(last) + " " + last.getYear()
				: this == MONTH ? MONTH_NAME.format(start) : String.valueOf(start.getYear());
		}
	}

	@Value
	public static class Bar
	{
		/**
		 * Under the bar: "M" for a weekday, "8" for a day of the month (every seventh), "O" for a month; may be empty.
		 */
		String label;
		/**
		 * For the tooltip, e.g. "Thu 8 Oct 2026" or "October 2026".
		 */
		String name;
		long kills;
	}

	/**
	 * Kills today, this week, this month and this year, and the best day (most kills) of each period and of all time.
	 */
	@Value
	public static class Totals
	{
		long today;
		long week;
		long month;
		long year;
		/**
		 * Null when the period has no kills.
		 */
		BestDay bestWeek;
		BestDay bestMonth;
		BestDay bestYear;
		BestDay bestAllTime;
	}

	/**
	 * The day with the most kills in a period (the earliest, on a tie).
	 */
	@Value
	public static class BestDay
	{
		LocalDate day;
		long kills;
	}

	private KillCalendar()
	{
	}

	/**
	 * A bar per day for a week or month, a bar per month for a year.
	 */
	public static List<Bar> bars(Map<LocalDate, Integer> kills, Period period, LocalDate start)
	{
		List<Bar> bars = new ArrayList<>();
		if (period == Period.YEAR)
		{
			for (LocalDate month = start; month.getYear() == start.getYear(); month = month.plusMonths(1))
			{
				bars.add(new Bar(month.getMonth().getDisplayName(TextStyle.NARROW, Locale.ENGLISH), MONTH_NAME.format(month),
					total(kills, month, month.plusMonths(1))));
			}
			return bars;
		}
		for (LocalDate day = start; day.isBefore(period.step(start, 1)); day = day.plusDays(1))
		{
			String label = period == Period.WEEK ? day.getDayOfWeek().getDisplayName(TextStyle.NARROW, Locale.ENGLISH)
				: day.getDayOfMonth() % 7 == 1 ? String.valueOf(day.getDayOfMonth()) : "";
			bars.add(new Bar(label, DAY.format(day), kills.getOrDefault(day, 0)));
		}
		return bars;
	}

	/**
	 * The values from {@code from} up to (not including) {@code to}.
	 */
	public static long total(Map<LocalDate, ? extends Number> values, LocalDate from, LocalDate to)
	{
		return values.entrySet().stream().filter(e -> !e.getKey().isBefore(from) && e.getKey().isBefore(to))
			.mapToLong(e -> e.getValue().longValue()).sum();
	}

	/**
	 * Up to the end of today: a day after it (a clock change) counts in none of them.
	 */
	public static Totals totals(Map<LocalDate, Integer> kills, LocalDate today)
	{
		LocalDate tomorrow = today.plusDays(1);
		LocalDate week = Period.WEEK.start(today);
		LocalDate month = Period.MONTH.start(today);
		LocalDate year = Period.YEAR.start(today);
		return new Totals(kills.getOrDefault(today, 0), total(kills, week, tomorrow), total(kills, month, tomorrow),
			total(kills, year, tomorrow), best(kills, week, tomorrow), best(kills, month, tomorrow), best(kills, year, tomorrow),
			best(kills, LocalDate.MIN, LocalDate.MAX));
	}

	/**
	 * The day from {@code from} up to (not including) {@code to} with the most kills, or null if none had any.
	 */
	public static BestDay best(Map<LocalDate, Integer> kills, LocalDate from, LocalDate to)
	{
		return kills.entrySet().stream()
			.filter(e -> e.getValue() > 0 && !e.getKey().isBefore(from) && e.getKey().isBefore(to))
			.max(Comparator.<Map.Entry<LocalDate, Integer>>comparingInt(Map.Entry::getValue)
				.thenComparing(Map.Entry::getKey, Comparator.reverseOrder()))
			.map(e -> new BestDay(e.getKey(), e.getValue()))
			.orElse(null);
	}

	/**
	 * Heatmap shade for a day: 0 for no kills, else 1 (fewest) to 4 (most), relative to the busiest day shown.
	 */
	public static int level(long kills, long most)
	{
		return kills <= 0 || most <= 0 ? 0 : Math.max(1, Math.min(4, (int) Math.ceil(4.0 * kills / most)));
	}
}
