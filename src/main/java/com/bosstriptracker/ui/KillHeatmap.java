package com.bosstriptracker.ui;

import com.bosstriptracker.view.*;
import java.awt.*;
import java.awt.event.*;
import java.time.*;
import java.time.format.*;
import java.time.temporal.*;
import java.util.*;
import javax.swing.*;
import net.runelite.client.ui.*;

/**
 * The top of the History tab: a year's days as small squares, a column per week (Monday at the top), darker for more
 * tracked kills that day, with arrows to step back a year. Hovering a day shows its kills.
 */
class KillHeatmap extends JPanel
{
	/**
	 * From fewest to most kills in a day: lighter is fewer, darker is more.
	 */
	private static final Color[] SHADES = {new Color(155, 233, 168), new Color(64, 196, 99), new Color(48, 161, 78),
		new Color(33, 110, 57)};
	private static final int WEEKS = 53;
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH);

	private final JLabel title = new JLabel();
	private final JLabel next = arrow("›", 1);
	private final Grid grid = new Grid();
	private Map<LocalDate, Integer> kills = Collections.emptyMap();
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
		title.setFont(FontManager.getRunescapeSmallFont());
		title.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		JPanel top = new JPanel(new BorderLayout());
		top.setOpaque(false);
		top.add(arrow("‹", -1), BorderLayout.WEST);
		top.add(title, BorderLayout.CENTER);
		top.add(next, BorderLayout.EAST);
		title.setHorizontalAlignment(SwingConstants.CENTER);
		for (JComponent c : new JComponent[]{top, grid})
		{
			c.setAlignmentX(LEFT_ALIGNMENT);
			add(c);
		}
	}

	/**
	 * @param kills tracked kills per day for the shown boss and chip
	 */
	void update(Map<LocalDate, Integer> kills, Words words)
	{
		this.kills = kills;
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
		UiFormat.setText(title, words.unitsTitle() + " in " + year + " · " + String.format(Locale.ROOT, "%,d", total));
		next.setVisible(offset < 0);
		grid.repaint();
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

		private LocalDate firstMonday()
		{
			return LocalDate.of(year(), 1, 1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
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
				: DAY.format(day) + ": " + words.count(kills.getOrDefault(day, 0));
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
}
