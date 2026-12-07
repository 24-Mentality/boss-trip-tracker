package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.view.InsightsView;
import com.bosstriptracker.view.Words;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class MonthTrendChartTest
{
	@Test
	public void showsTheLastTwelveMonthsWithTheirFigures()
	{
		List<InsightsView.Month> months = new ArrayList<>();
		for (int i = 0; i < 15; i++)
		{
			months.add(new InsightsView.Month(YearMonth.of(2025, 10).plusMonths(i), 100, 1_000_000L + i * 100_000L, (i - 5) * 2_000_000L));
		}
		MonthTrendChart chart = new MonthTrendChart();
		chart.setMonths(months, new Words("raid", "raid"));
		// The first of the twelve shown is January 2026 (the fourth month given)
		assertEquals("<html>Jan 2026 · 100 raids<br><font color='#a5a5a5'>Net per raid:</font> <font color='#ff5a5a'>-40,000 gp</font>"
			.replaceAll("<font[^>]*>|</font>", ""), chart.tooltip(0).replaceAll("<font[^>]*>|</font>", "").split("<br>Supplies")[0]);
		assertTrue(chart.tooltip(11).contains("Dec 2026"));
		assertTrue(chart.tooltip(11).contains("Supplies per raid"));
		assertTrue(chart.tooltip(11).contains("24,000 gp"));

		// Paints at sidebar width: red and green bars above, orange below
		chart.setSize(225, 64);
		BufferedImage image = new BufferedImage(225, 64, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		chart.paint(g);
		g.dispose();
		boolean orange = false;
		for (int x = 0; x < image.getWidth(); x++)
		{
			orange |= image.getRGB(x, 50) == MonthTrendChart.SUPPLY_COLOR.getRGB();
		}
		assertTrue(orange);
	}
}
