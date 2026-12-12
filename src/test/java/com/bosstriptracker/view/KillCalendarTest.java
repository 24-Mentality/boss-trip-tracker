package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import com.google.common.collect.ImmutableMap;
import java.time.LocalDate;
import java.util.Map;
import org.junit.Test;

public class KillCalendarTest
{
	private static final LocalDate THU = LocalDate.of(2026, 10, 8);
	private static final Map<LocalDate, Integer> KILLS = ImmutableMap.of(
		LocalDate.of(2026, 10, 5), 10,
		LocalDate.of(2026, 10, 8), 3,
		LocalDate.of(2026, 9, 30), 7,
		LocalDate.of(2026, 10, 9), 4,
		LocalDate.of(2025, 12, 31), 2);

	/**
	 * Weeks start on Monday; a day after today (a clock change) counts in neither.
	 */
	@Test
	public void totalsForTodayThisWeekAndMonth()
	{
		KillCalendar.Totals totals = KillCalendar.totals(KILLS, THU);
		assertEquals(3, totals.getToday());
		assertEquals(13, totals.getWeek());
		assertEquals(13, totals.getMonth());
		// Sunday 4 October: that week began on Monday 28 September, and October has no kills yet
		assertEquals(7, KillCalendar.totals(KILLS, LocalDate.of(2026, 10, 4)).getWeek());
		assertEquals(0, KillCalendar.totals(KILLS, LocalDate.of(2026, 10, 4)).getMonth());
		assertEquals("Thu 8 Oct 2026", KillCalendar.dayName(THU));
	}
}
