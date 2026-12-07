package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.view.SuppliesPlan;
import com.bosstriptracker.view.Words;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;

public class SuppliesPlanRowsTest
{
	@Test
	public void aRowASupplyForTheKillsAskedFor()
	{
		SuppliesPlan plan = new SuppliesPlan(12, 6, Arrays.asList(
			new SuppliesPlan.Line(1, "Anglerfish", 0.5, 1.25, 1, false, 3.5),
			new SuppliesPlan.Line(2, "Prayer potion(4)", 3, 3, 4, false, null),
			new SuppliesPlan.Line(3, "Scythe of vitur", 31, 44.4, 1, true, null)));
		List<String[]> rows = InsightRows.suppliesPlan(plan, 10, Words.KILLS, text -> text.length() * 5);
		assertEquals(Arrays.asList("For 10 kills (change)", "Anglerfish: 5 to 13", "Prayer potion(4): 8", "Scythe of vitur: 310 to 444 charges"),
			rows.stream().map(row -> row[0].replaceAll("<[^>]+>", "")).collect(Collectors.toList()));
		assertTrue(rows.get(0)[1].contains("from 12 trips with a kill"));
		assertTrue(rows.get(1)[1], rows.get(1)[1].startsWith("Anglerfish: a typical trip used 0.50 a kill, a heavy one 1.25."));
		assertTrue(rows.get(1)[1].endsWith("You carried in 3.50 more than you used, on average."));
		assertTrue(rows.get(2)[1], rows.get(2)[1].contains("3.00 doses a kill"));
		assertTrue(rows.get(3)[1], rows.get(3)[1].contains("31.0 charges a kill, a heavy one 44.4."));
	}

	@Test
	public void aLongNameIsCutToFitAndRaidsAreRaids()
	{
		String name = "Extended super antifire potion(4)";
		SuppliesPlan plan = new SuppliesPlan(5, 1, Arrays.asList(new SuppliesPlan.Line(1, name, 0.125, 0.985, 1, true, null)));
		List<String[]> rows = InsightRows.suppliesPlan(plan, 9_999, new Words("raid", "raid"), text -> text.length() * 6);
		assertTrue(rows.get(0)[0].replaceAll("<[^>]+>", "").startsWith("For 9,999 raids"));
		String shown = rows.get(1)[0].replaceAll("<[^>]+>", "");
		assertTrue(shown, shown.contains("...: ") && shown.length() * 6 <= InsightRows.SETUP_NAME_WIDTH);
		assertTrue(rows.get(1)[1].startsWith(name));
	}

	@Test
	public void theKillsAskedFor()
	{
		assertEquals(Integer.valueOf(0), LifetimePanel.parsePlannerKills("  "));
		assertEquals(Integer.valueOf(25), LifetimePanel.parsePlannerKills(" 25 "));
		assertEquals(Integer.valueOf(1_000), LifetimePanel.parsePlannerKills("1,000"));
		assertNull(LifetimePanel.parsePlannerKills("0"));
		assertNull(LifetimePanel.parsePlannerKills("10000"));
		assertNull(LifetimePanel.parsePlannerKills("ten"));
		assertNull(LifetimePanel.parsePlannerKills("-3"));
	}
}
