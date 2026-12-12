package com.bosstriptracker.ui;

import com.bosstriptracker.view.*;
import java.awt.*;
import java.awt.event.*;
import java.time.*;
import java.time.temporal.*;
import java.util.*;
import javax.swing.*;
import net.runelite.client.ui.*;

/**
 * The top of the History tab: a year's days as small squares, a column per week (Monday at the top), darker for more
 * tracked kills that day, with arrows to step back a year; under it, each week's net profit as a green or red bar in
 * the same column. Hovering a day shows its kills, hovering a bar the week's net.
 */
class KillHeatmap extends JPanel
{
	/**
	 * From fewest to most kills in a day: lighter is fewer, darker is more.
	 */
	private static final Color[] SHADES = {new Color(155, 233, 168), new Color(64, 196, 99), new Color(48, 161, 78),
		new Color(33, 110, 57)};
	private static final int WEEKS = 53;

	private final JLabel title = new JLabel();
	private final JLabel next = arrow("›", 1);
	private final Grid grid = new Grid();
	private final JLabel weeksTitle = new JLabel();
	private final Weeks weeks = new Weeks();
	private Map<LocalDate, Integer> kills = Collections.emptyMap();
	private Map<LocalDate, Long> net = Collections.emptyMap();
	private Words words = Words.KILLS;
	/**
	 * Years back from this one; remembered for the session.
	 */
	private static int offset;

	KillHeatmap()
	{
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
		UiFormat.small(title, ColorScheme.LIGHT_GRAY_COLOR);
		JPanel top = UiFormat.transparent(new BorderLayout());
		top.add(arrow("‹", -1), BorderLayout.WEST);
		top.add(title, BorderLayout.CENTER);
		top.add(next, BorderLayout.EAST);
		title.setHorizontalAlignment(SwingConstants.CENTER);
		UiFormat.small(weeksTitle, ColorScheme.LIGHT_GRAY_COLOR);
		weeksTitle.setBorder(BorderFactory.createEmptyBorder(6, 0, 2, 0));
		for (JComponent c : new JComponent[]{top, grid, weeksTitle, weeks})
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
		refresh();
	}

	private int year()
	{
		return LocalDate.now().getYear() + offset;
	}

	private void refresh()
	{
		int year = year();
		int total = kills.entrySet().stream().filter(e -> e.getKey().getYear() == year).mapToInt(Map.Entry::getValue).sum();
		UiFormat.setText(title, words.unitsTitle() + " in " + year + " · " + UiFormat.number(total));
		long yearNet = net.entrySet().stream().filter(e -> e.getKey().getYear() == year).mapToLong(Map.Entry::getValue).sum();
		UiFormat.setText(weeksTitle, UiFormat.pair("Net by week · " + year, UiFormat.gp(yearNet), UiFormat.profitColor(yearNet)));
		next.setVisible(offset < 0);
		grid.repaint();
		weeks.repaint();
	}

	private JLabel arrow(String text, int step)
	{
		JLabel arrow = new JLabel(text);
		arrow.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		arrow.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
		arrow.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		arrow.setToolTipText(step < 0 ? "Earlier year" : "Later year");
		arrow.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				offset = Math.min(0, offset + step);
				refresh();
			}
		});
		return arrow;
	}

	/**
	 * The Monday of the week the shown year's first day is in: the first column of both charts.
	 */
	private LocalDate firstMonday()
	{
		return LocalDate.of(year(), 1, 1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
	}

	private class Grid extends JComponent
	{
		Grid()
		{
			ToolTipManager.sharedInstance().registerComponent(this);
		}

		private int cell()
		{
			return Math.max(2, getWidth() / WEEKS);
		}

		@Override
		public Dimension getPreferredSize()
		{
			int width = getParent() == null ? 0 : getParent().getWidth();
			return new Dimension(0, 7 * Math.max(2, width / WEEKS));
		}

		@Override
		public Dimension getMaximumSize()
		{
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}

		@Override
		public String getToolTipText(MouseEvent e)
		{
			int cell = cell();
			LocalDate day = firstMonday().plusDays(e.getX() / cell * 7L + e.getY() / cell);
			return e.getY() / cell >= 7 || day.getYear() != year() ? null
				: UiFormat.WEEKDAY.format(day) + ": " + words.count(kills.getOrDefault(day, 0));
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			int cell = cell();
			int year = year();
			int most = kills.entrySet().stream().filter(e -> e.getKey().getYear() == year).mapToInt(Map.Entry::getValue).max().orElse(0);
			LocalDate start = firstMonday();
			for (int i = 0; i < WEEKS * 7; i++)
			{
				LocalDate day = start.plusDays(i);
				if (day.getYear() == year)
				{
					int count = kills.getOrDefault(day, 0);
					// 1 (fewest) to 4 (most), relative to the year's busiest day
					g.setColor(count <= 0 ? ColorScheme.MEDIUM_GRAY_COLOR : SHADES[Math.max(1, Math.min(4, (int) Math.ceil(4.0 * count / most))) - 1]);
					g.fillRect(i / 7 * cell, i % 7 * cell, cell - 1, cell - 1);
				}
			}
		}
	}

	/**
	 * Each week's net profit (the shown year's days in it) as a bar up from the middle line in green or down in red,
	 * scaled to the year's biggest week either way.
	 */
	private class Weeks extends JComponent
	{
		private static final int HEIGHT = 36;

		Weeks()
		{
			ToolTipManager.sharedInstance().registerComponent(this);
		}

		private long week(int column)
		{
			LocalDate start = firstMonday().plusWeeks(column);
			return net.entrySet().stream().filter(e -> e.getKey().getYear() == year() && !e.getKey().isBefore(start)
				&& e.getKey().isBefore(start.plusWeeks(1))).mapToLong(Map.Entry::getValue).sum();
		}

		@Override
		public Dimension getPreferredSize()
		{
			return new Dimension(0, HEIGHT);
		}

		@Override
		public Dimension getMaximumSize()
		{
			return new Dimension(Integer.MAX_VALUE, HEIGHT);
		}

		@Override
		public String getToolTipText(MouseEvent e)
		{
			int column = e.getX() / Math.max(2, getWidth() / WEEKS);
			if (column >= WEEKS)
			{
				return null;
			}
			LocalDate start = firstMonday().plusWeeks(column);
			long value = week(column);
			return UiFormat.pair("Week of " + UiFormat.DAY.format(start), UiFormat.fullGp(value), UiFormat.profitColor(value));
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			int cell = Math.max(2, getWidth() / WEEKS);
			long[] values = new long[WEEKS];
			long most = 1;
			for (int column = 0; column < WEEKS; column++)
			{
				values[column] = week(column);
				most = Math.max(most, Math.abs(values[column]));
			}
			int middle = HEIGHT / 2;
			g.setColor(ColorScheme.MEDIUM_GRAY_COLOR);
			g.drawLine(0, middle, WEEKS * cell - 1, middle);
			for (int column = 0; column < WEEKS; column++)
			{
				int bar = (int) Math.round((double) Math.abs(values[column]) / most * (middle - 1));
				if (values[column] != 0)
				{
					g.setColor(UiFormat.profitColor(values[column]));
					g.fillRect(column * cell, values[column] > 0 ? middle - Math.max(1, bar) : middle + 1, cell - 1, Math.max(1, bar));
				}
			}
		}
	}
}
