package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.view.LogForecastView;
import com.bosstriptracker.view.Words;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;

public class LogForecastRowsTest
{
	private static final LogForecastView.Slot VISAGE = new LogForecastView.Slot(1, "Skeletal visage", 1 / 5_000.0);
	private static final LogForecastView.Slot JAR = new LogForecastView.Slot(2, "Jar of decay", 1 / 3_000.0);

	@Test
	public void uniquesThenTheWholeLog()
	{
		LogForecastView view = new LogForecastView(new LogForecastView.Forecast(Arrays.asList(VISAGE), 3_466, 11_512),
			new LogForecastView.Forecast(Arrays.asList(VISAGE, JAR), 4_800, 13_000), Arrays.asList("Vorkath's head"), true,
			false, 25, 20_000);

		List<String[]> uniques = InsightRows.logForecast(view, false, Words.KILLS);
		assertEquals(Arrays.asList("Still to get: 1 unique", "Half finish in: 3,466 kills", "9 in 10 in: 11,512 kills",
			"Hours: 139 to 460", "Supplies: 69.3M to 230M", InsightRows.FORECAST_WHOLE), text(uniques));
		assertTrue(uniques.get(0)[1].contains("Skeletal visage: 1 in 5,000"));
		assertTrue(uniques.get(1)[1].contains("About 139 h and 69.3M of supplies at your pace."));
		assertFalse(uniques.get(0)[1].contains("Collection Log"));

		List<String[]> whole = InsightRows.logForecast(view, true, Words.KILLS);
		assertEquals(Arrays.asList("Still to get: 2 slots", "Half finish in: 4,800 kills", "9 in 10 in: 13,000 kills",
			"Hours: 192 to 520", "Supplies: 96M to 260M", "No rate for: 1 slot", InsightRows.FORECAST_UNIQUES), text(whole));
		assertTrue(whole.get(5)[1].contains("Vorkath's head"));
	}

	@Test
	public void nothingMissingNoPaceAndNoPage()
	{
		LogForecastView.Forecast none = new LogForecastView.Forecast(Collections.emptyList(), 0, 0);
		LogForecastView.Forecast pet = new LogForecastView.Forecast(Arrays.asList(JAR), 2_079, 6_907);
		LogForecastView view = new LogForecastView(none, pet, Collections.emptyList(), false, true, 0, 0);

		List<String[]> uniques = InsightRows.logForecast(view, false, new Words("raid", "raid"));
		assertEquals(Arrays.asList("Still to get: nothing", InsightRows.FORECAST_WHOLE), text(uniques));
		// Without the page, what you have is a best guess
		assertTrue(uniques.get(0)[1].contains("open the boss's Collection Log page"));

		List<String[]> whole = InsightRows.logForecast(view, true, new Words("raid", "raid"));
		assertEquals(Arrays.asList("Still to get: 1 slot", "Half finish in: 2,079 raids", "9 in 10 in: 6,907 raids",
			InsightRows.FORECAST_UNIQUES), text(whole));
		assertTrue(whole.get(1)[1].contains("Approximate"));
	}

	@Test
	public void aDropTheseKillsCantGive()
	{
		LogForecastView.Forecast stuck = new LogForecastView.Forecast(
			Arrays.asList(new LogForecastView.Slot(3, "Elder venator fang", 0)), 0, 0);
		LogForecastView view = new LogForecastView(stuck, stuck, Collections.emptyList(), false, false, 20, 1_000);
		List<String[]> rows = InsightRows.logForecast(view, false, Words.KILLS);
		assertEquals(Arrays.asList("Still to get: 1 unique", "No forecast: see what's missing", InsightRows.FORECAST_WHOLE),
			text(rows));
		assertTrue(rows.get(0)[1].contains("Elder venator fang: not from these kills"));
	}

	@Test
	public void hoursStopAtALifetime()
	{
		assertEquals("99,999", InsightRows.hourCount(99_999));
		assertEquals("99,999+", InsightRows.hourCount(100_000));
	}

	private static List<String> text(List<String[]> rows)
	{
		return rows.stream().map(row -> row[0].replaceAll("<[^>]+>", "").replace("&#39;", "'")).collect(Collectors.toList());
	}
}
