package com.bosstriptracker.ui;

import java.util.List;
import com.bosstriptracker.view.*;
import java.awt.*;
import java.awt.event.*;
import java.time.*;
import java.util.*;
import java.util.function.*;
import javax.swing.*;
import net.runelite.client.ui.*;

/**
 * The top of the History tab: Week / Month / Year tabs and arrows to step back, tracked kills per day as bars for a
 * week or a month (a bar per month for a year), a heatmap of the shown period's year, a column per week (Monday at the
 * top, darker for more kills), each of those weeks' net profit as a green or red bar in the same column, then kills
 * today, this week, this month and this year, and the most kills in one day this week, this month, this year and of all
 * time. Hovering a bar, a day or a best day shows its figures.
 */
class KillChartsPanel extends JPanel
{
	/**
	 * From fewest to most kills in a day: lighter is fewer, darker is more.
	 */
	private static final Color[] SHADES = {new Color(155, 233, 168), new Color(64, 196, 99), new Color(48, 161, 78),
		new Color(33, 110, 57)};
	private static final int WEEKS = 53;

	/**
	 * The shown period; remembered for the session.
	 */
	private static KillCalendar.Period period = KillCalendar.Period.WEEK;
	/**
	 * Periods back from the current one (0 is this week, month or year); remembered for the session.
	 */
	private static int offset;

	private final Supplier<LocalDate> today;
	private final JLabel heading = UiFormat.heading("Kills");
	private final JLabel[] tabs = new JLabel[KillCalendar.Period.values().length];
	private final JLabel title = new JLabel();
	private final JLabel next = arrow("›", 1);
	private final BarChart bars = new BarChart();
	private final JLabel gridTitle = new JLabel();
	private final Grid grid = new Grid();
	private final JLabel weeksTitle = new JLabel();
	private final Weeks weeks = new Weeks();
	/**
	 * Today, this week, this month, this year, then the best day of the week, month, year and all time.
	 */
	private final JLabel[] cells = new JLabel[8];
	private Map<LocalDate, Integer> kills = Collections.emptyMap();
	private Map<LocalDate, Long> net = Collections.emptyMap();
	private Words words = Words.KILLS;
	/**
	 * The first day of the heatmap's year, and that year's busiest day.
	 */
	private LocalDate jan1 = LocalDate.of(2000, 1, 1);
	private long most;

	KillChartsPanel(Supplier<LocalDate> today)
	{
		this.today = today;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));

		JPanel tabRow = UiFormat.transparent(new GridLayout(1, 0, 4, 0));
		for (KillCalendar.Period p : KillCalendar.Period.values())
		{
			JLabel tab = UiFormat.muted(new JLabel(p.getLabel(), SwingConstants.CENTER));
			UiFormat.onClick(tab, () ->
			{
				period = p;
				offset = 0;
				refresh();
			});
			tabs[p.ordinal()] = tab;
			tabRow.add(tab);
		}
		JPanel top = UiFormat.transparent(new BorderLayout(6, 0));
		top.add(heading, BorderLayout.WEST);
		top.add(tabRow, BorderLayout.EAST);

		UiFormat.small(title, ColorScheme.LIGHT_GRAY_COLOR).setHorizontalAlignment(SwingConstants.CENTER);
		JPanel nav = UiFormat.transparent(new BorderLayout());
		nav.add(arrow("‹", -1), BorderLayout.WEST);
		nav.add(title, BorderLayout.CENTER);
		nav.add(next, BorderLayout.EAST);

		UiFormat.small(gridTitle, ColorScheme.LIGHT_GRAY_COLOR).setBorder(BorderFactory.createEmptyBorder(6, 0, 2, 0));
		UiFormat.small(weeksTitle, ColorScheme.LIGHT_GRAY_COLOR).setBorder(BorderFactory.createEmptyBorder(6, 0, 2, 0));
		JPanel totals = UiFormat.transparent(new GridLayout(4, 2, 4, 0));
		totals.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
		for (int i = 0; i < cells.length; i++)
		{
			cells[i] = UiFormat.muted(new JLabel());
			totals.add(cells[i]);
		}
		for (JComponent c : new JComponent[]{top, nav, bars, gridTitle, grid, weeksTitle, weeks, totals})
		{
			c.setAlignmentX(LEFT_ALIGNMENT);
			add(c);
		}
	}

	/**
	 * @param kills tracked kills per day for the shown boss and chip
	 * @param net   net profit of finished trips by the day each started
	 */
	void update(Map<LocalDate, Integer> kills, Map<LocalDate, Long> net, Words words)
	{
		this.kills = kills;
		this.net = net;
		this.words = words;
		UiFormat.setText(heading, words.unitsTitle());
		refresh();
	}

	private void refresh()
	{
		LocalDate now = today.get();
		LocalDate start = period.step(period.start(now), offset);
		for (KillCalendar.Period p : KillCalendar.Period.values())
		{
			UiFormat.setForeground(tabs[p.ordinal()], p == period ? Color.WHITE : UiFormat.MUTED_TEXT);
		}
		bars.shown = KillCalendar.bars(kills, period, start);
		UiFormat.setText(title, period.title(start) + " · " + UiFormat.number(bars.shown.stream().mapToLong(KillCalendar.Bar::getKills).sum()));
		next.setVisible(offset < 0);

		jan1 = KillCalendar.Period.YEAR.start(start);
		LocalDate nextYear = jan1.plusYears(1);
		KillCalendar.BestDay busiest = KillCalendar.best(kills, jan1, nextYear);
		most = busiest == null ? 0 : busiest.getKills();
		UiFormat.setText(gridTitle, words.unitsTitle() + " in " + jan1.getYear() + " · " + UiFormat.number(KillCalendar.total(kills, jan1, nextYear)));
		long yearNet = KillCalendar.total(net, jan1, nextYear);
		UiFormat.setText(weeksTitle, UiFormat.pair("Net by week · " + jan1.getYear(), UiFormat.gp(yearNet), UiFormat.profitColor(yearNet)));

		KillCalendar.Totals totals = KillCalendar.totals(kills, now);
		UiFormat.setText(cells[0], UiFormat.pair("Today", UiFormat.number(totals.getToday())));
		UiFormat.setText(cells[1], UiFormat.pair("This week", UiFormat.number(totals.getWeek())));
		UiFormat.setText(cells[2], UiFormat.pair("This month", UiFormat.number(totals.getMonth())));
		UiFormat.setText(cells[3], UiFormat.pair("This year", UiFormat.number(totals.getYear())));
		setBest(cells[4], "week", "this week", totals.getBestWeek());
		setBest(cells[5], "month", "this month", totals.getBestMonth());
		setBest(cells[6], "year", "this year", totals.getBestYear());
		setBest(cells[7], "all", "of all time", totals.getBestAllTime());
		repaint();
	}

	/**
	 * E.g. "Best day (week): 200": the most in one day, with the day in the tooltip.
	 */
	private void setBest(JLabel cell, String period, String periodWords, KillCalendar.BestDay best)
	{
		UiFormat.setText(cell, UiFormat.pair("Best day (" + period + ")", best == null ? "-" : UiFormat.number(best.getKills())));
		UiFormat.setToolTip(cell, UiFormat.tooltip(best == null
			? "No tracked " + words.units() + " " + periodWords + " yet."
			: "Most " + words.units() + " in one day " + periodWords + ": " + words.count(best.getKills()) + ", on "
				+ UiFormat.WEEKDAY.format(best.getDay()) + "."));
	}

	private JLabel arrow(String text, int step)
	{
		JLabel arrow = new JLabel(text);
		arrow.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		arrow.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
		arrow.setToolTipText(step < 0 ? "Earlier" : "Later");
		UiFormat.onClick(arrow, () ->
		{
			offset = Math.min(0, offset + step);
			refresh();
		});
		return arrow;
	}

	/**
	 * The Monday of the week the heatmap's first day is in: the first column of the heatmap and the weekly bars.
	 */
	private LocalDate firstMonday()
	{
		return KillCalendar.Period.WEEK.start(jan1);
	}

	/**
	 * A heatmap or weekly bar column's width for a chart this wide.
	 */
	private static int cell(int width)
	{
		return Math.max(2, width / WEEKS);
	}

	/**
	 * A chart as wide as the panel, showing a tooltip where it is hovered.
	 */
	private abstract static class Chart extends JComponent
	{
		Chart(int height)
		{
			setPreferredSize(new Dimension(0, height));
			ToolTipManager.sharedInstance().registerComponent(this);
		}

		@Override
		public Dimension getMaximumSize()
		{
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}

	/**
	 * Bars with their labels underneath and the scale top right; hovering a bar shows its day (or month) and kills.
	 */
	private class BarChart extends Chart
	{
		private static final int LABEL = 11;
		private List<KillCalendar.Bar> shown = Collections.emptyList();

		BarChart()
		{
			super(64);
			setFont(FontManager.getRunescapeSmallFont());
		}

		@Override
		public String getToolTipText(MouseEvent e)
		{
			int i = getWidth() <= 0 ? -1 : e.getX() * shown.size() / getWidth();
			return i < 0 || i >= shown.size() ? null : shown.get(i).getName() + ": " + words.count(shown.get(i).getKills());
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g2.setFont(getFont());
			FontMetrics metrics = g2.getFontMetrics();
			int w = getWidth();
			int chartHeight = getHeight() - LABEL - 1;
			long top = Math.max(1, shown.stream().mapToLong(KillCalendar.Bar::getKills).max().orElse(0));
			g2.setColor(ColorScheme.DARKER_GRAY_COLOR);
			g2.fillRect(0, 0, w, chartHeight);
			int n = shown.size();
			for (int i = 0; i < n; i++)
			{
				int x0 = i * w / n;
				int x1 = (i + 1) * w / n;
				int gap = x1 - x0 > 3 ? 1 : 0;
				KillCalendar.Bar bar = shown.get(i);
				int h = (int) Math.round((chartHeight - 2) * (double) bar.getKills() / top);
				g2.setColor(UiFormat.PROFIT);
				g2.fillRect(x0 + gap, chartHeight - h, Math.max(1, x1 - x0 - 2 * gap), h);
				int labelWidth = metrics.stringWidth(bar.getLabel());
				g2.setColor(UiFormat.MUTED_TEXT);
				g2.drawString(bar.getLabel(), Math.max(0, Math.min(w - labelWidth, x0 + (x1 - x0 - labelWidth) / 2)), getHeight() - 1);
			}
			String scale = UiFormat.number(top);
			g2.drawString(scale, w - metrics.stringWidth(scale) - 2, metrics.getAscent());
			g2.dispose();
		}
	}

	/**
	 * The heatmap year's days as small squares, a column per week, Monday at the top.
	 */
	private class Grid extends Chart
	{
		Grid()
		{
			super(0);
		}

		@Override
		public Dimension getPreferredSize()
		{
			return new Dimension(0, 7 * cell(getParent() == null ? 0 : getParent().getWidth()));
		}

		@Override
		public String getToolTipText(MouseEvent e)
		{
			int cell = cell(getWidth());
			LocalDate day = firstMonday().plusDays(e.getX() / cell * 7L + e.getY() / cell);
			return e.getY() / cell >= 7 || day.getYear() != jan1.getYear() ? null
				: UiFormat.WEEKDAY.format(day) + ": " + words.count(kills.getOrDefault(day, 0));
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			int cell = cell(getWidth());
			LocalDate start = firstMonday();
			for (int i = 0; i < WEEKS * 7; i++)
			{
				LocalDate day = start.plusDays(i);
				if (day.getYear() == jan1.getYear())
				{
					int level = KillCalendar.level(kills.getOrDefault(day, 0), most);
					g.setColor(level == 0 ? ColorScheme.MEDIUM_GRAY_COLOR : SHADES[level - 1]);
					g.fillRect(i / 7 * cell, i % 7 * cell, cell - 1, cell - 1);
				}
			}
		}
	}

	/**
	 * Each heatmap column's net profit (the heatmap year's days in it) as a bar up from the middle line in green or down
	 * in red, scaled to the year's biggest week either way.
	 */
	private class Weeks extends Chart
	{
		private static final int HEIGHT = 36;

		Weeks()
		{
			super(HEIGHT);
		}

		private long week(int column)
		{
			LocalDate start = firstMonday().plusWeeks(column);
			LocalDate end = start.plusWeeks(1);
			return KillCalendar.total(net, start.isBefore(jan1) ? jan1 : start, end.isAfter(jan1.plusYears(1)) ? jan1.plusYears(1) : end);
		}

		@Override
		public String getToolTipText(MouseEvent e)
		{
			int column = e.getX() / cell(getWidth());
			if (column >= WEEKS)
			{
				return null;
			}
			long value = week(column);
			return UiFormat.pair("Week of " + UiFormat.DAY.format(firstMonday().plusWeeks(column)), UiFormat.fullGp(value),
				UiFormat.profitColor(value));
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			int cell = cell(getWidth());
			long[] values = new long[WEEKS];
			long top = 1;
			for (int column = 0; column < WEEKS; column++)
			{
				values[column] = week(column);
				top = Math.max(top, Math.abs(values[column]));
			}
			int middle = HEIGHT / 2;
			g.setColor(ColorScheme.MEDIUM_GRAY_COLOR);
			g.drawLine(0, middle, WEEKS * cell - 1, middle);
			for (int column = 0; column < WEEKS; column++)
			{
				int bar = Math.max(1, (int) Math.round((double) Math.abs(values[column]) / top * (middle - 1)));
				if (values[column] != 0)
				{
					g.setColor(UiFormat.profitColor(values[column]));
					g.fillRect(column * cell, values[column] > 0 ? middle - bar : middle + 1, cell - 1, bar);
				}
			}
		}
	}
}
