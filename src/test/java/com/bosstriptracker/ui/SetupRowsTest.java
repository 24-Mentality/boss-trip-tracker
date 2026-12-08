package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.view.Setups;
import com.bosstriptracker.view.Words;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;

public class SetupRowsTest
{
	@Test
	public void threeRowsASetup()
	{
		List<String[]> rows = InsightRows.setups(Arrays.asList(
			new Setups.Row("Elder maul + Eye of Ayak", true, 12, 310, 10 * 3_600_000L, 123_400_000, 14_260_000),
			new Setups.Row(Setups.UNKNOWN, false, 1, 3, 3_600_000L, -50_000, 90_000)), Words.KILLS, text -> text.length() * 6);
		assertEquals(Arrays.asList("Elder maul + Eye of Ayak", "Net GP/hr: 12.3M · Kills/hr: 31.0", "Costs/kill: 46K · 12 trips",
			"Not recorded", "Net GP/hr: -50K · Kills/hr: 3.0", "Costs/kill: 30K · 1 trip"),
			rows.stream().map(row -> row[0].replaceAll("<[^>]+>", "")).collect(Collectors.toList()));
		assertTrue(rows.get(0)[1].contains("12 trips, 310 kills over 10h 0m of fighting"));
		assertTrue(rows.get(0)[1].contains("Click to show only these trips."));
		assertTrue(rows.get(3)[1].startsWith("Trips from before the plugin recorded which weapons"));
	}

	@Test
	public void aLongNameIsCutToFit()
	{
		String name = "Dragon hunter crossbow + Scythe of vitur + Tumeken's shadow";
		List<String[]> rows = InsightRows.setups(Arrays.asList(new Setups.Row(name, true, 5, 30, 3_600_000L, 1, 1)),
			new Words("raid", "raid"), text -> text.length() * 6);
		String shown = rows.get(0)[0].replaceAll("<[^>]+>", "").replace("&#39;", "'");
		assertTrue(shown, shown.endsWith("...") && shown.length() * 6 <= InsightRows.SETUP_NAME_WIDTH);
		assertTrue(name.startsWith(shown.substring(0, shown.length() - 3)));
		// The whole name is in the tooltip
		assertTrue(rows.get(0)[1].startsWith(name));
		assertTrue(rows.get(1)[0].contains("Raids/hr"));
		assertTrue(rows.get(2)[0].contains("Costs/raid"));
	}
}
