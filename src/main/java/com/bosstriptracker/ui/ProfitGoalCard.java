package com.bosstriptracker.ui;

import com.bosstriptracker.view.ProfitGoalView;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.components.ProgressBar;

/**
 * The account's profit goal, under the kill goal: what the trips since it was set have made against a GP target or
 * an item's price, and how many trips and hours the rest is at the boss shown. Without a goal, one quiet line to set
 * one.
 */
class ProfitGoalCard extends JPanel
{
	private static final Color BAR_BACKGROUND = new Color(61, 56, 49);
	/**
	 * Beyond this many trips or hours the exact figure says nothing more.
	 */
	private static final long FAR = 9_999;

	private final JLabel title = new JLabel();
	private final JLabel change = link("Change");
	private final JLabel toGo = new JLabel();
	private final JLabel pace = new JLabel();
	private final ProgressBar progress = new ProgressBar();
	private final JPanel body = new JPanel(new BorderLayout(0, 3));
	private final JLabel setLink = link("Set a profit goal");

	ProfitGoalCard(Runnable onSet)
	{
		setLayout(new BorderLayout());
		setOpaque(false);
		setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));

		MouseAdapter set = new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (e.getButton() == MouseEvent.BUTTON1)
				{
					onSet.run();
				}
			}
		};
		setLink.addMouseListener(set);
		setLink.setToolTipText(UiFormat.tooltip("A GP amount, or an item to save for, counted from the net profit of"
			+ " every boss's trips from now on."));
		change.addMouseListener(set);
		change.setToolTipText(UiFormat.tooltip("Change or remove the profit goal."));

		title.setFont(FontManager.getRunescapeSmallFont());
		title.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		JPanel top = new JPanel(new BorderLayout(4, 0));
		top.setOpaque(false);
		top.add(title, BorderLayout.CENTER);
		top.add(change, BorderLayout.EAST);

		progress.setBackground(BAR_BACKGROUND);
		progress.setForeground(ColorScheme.PROGRESS_COMPLETE_COLOR);
		progress.setPreferredSize(new Dimension(0, 16));
		progress.setLeftLabel("");
		progress.setRightLabel("");

		JPanel lines = new JPanel(new GridLayout(0, 1));
		lines.setOpaque(false);
		for (JLabel label : new JLabel[]{toGo, pace})
		{
			label.setFont(FontManager.getRunescapeSmallFont());
			label.setForeground(UiFormat.MUTED_TEXT);
			lines.add(label);
		}

		body.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		body.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
		body.add(top, BorderLayout.NORTH);
		body.add(progress, BorderLayout.CENTER);
		body.add(lines, BorderLayout.SOUTH);

		add(setLink, BorderLayout.NORTH);
		add(body, BorderLayout.CENTER);
		setGoal(null);
	}

	void setGoal(ProfitGoalView goal)
	{
		setLink.setVisible(goal == null);
		body.setVisible(goal != null);
		if (goal == null)
		{
			return;
		}
		UiFormat.setText(title, title(goal));
		title.setToolTipText(UiFormat.tooltip((goal.getItemName() != null ? goal.getItemName() + " at today's price: "
			: "Profit goal: ") + UiFormat.fullGp(goal.getTarget()) + ". Counted from " + UiFormat.dateTime(goal.getStartedAt())
			+ ": the net profit (loot less supplies and death costs) of every boss's trips started since then, "
			+ UiFormat.fullGp(goal.getEarned()) + " so far."));
		progress.setMaximumValue(1000);
		progress.setValue((int) Math.round(goal.getProgress() * 1000));
		progress.setCenterLabel(String.format(Locale.ROOT, "%.1f%%", goal.getProgress() * 100));
		progress.setForeground(goal.isReached() ? ColorScheme.PROGRESS_COMPLETE_COLOR : ColorScheme.BRAND_ORANGE);
		UiFormat.setText(toGo, toGo(goal));
		toGo.setForeground(goal.isReached() ? UiFormat.PROFIT : UiFormat.MUTED_TEXT);
		String paceText = pace(goal);
		pace.setVisible(paceText != null);
		if (paceText != null)
		{
			UiFormat.setText(pace, paceText);
			pace.setToolTipText(UiFormat.tooltip("At your tracked net profit per trip and per hour of fighting at "
				+ goal.getBossName() + ". Pick another boss in the dropdown to see it there."));
		}
	}

	static String title(ProfitGoalView goal)
	{
		return UiFormat.pair(goal.getItemName() != null ? "Saving for" : "Profit goal",
			UiFormat.gp(goal.getEarned()) + " / " + UiFormat.gp(goal.getTarget()), UiFormat.profitColor(goal.getEarned()));
	}

	static String toGo(ProfitGoalView goal)
	{
		return goal.isReached() ? "Reached, by " + UiFormat.gp(goal.getEarned() - goal.getTarget())
			: UiFormat.gp(goal.getRemaining()) + " to go";
	}

	/**
	 * "About 31 trips · 42 h here"; null once reached or while the shown boss has no positive rate.
	 */
	static String pace(ProfitGoalView goal)
	{
		Long trips = goal.getTripsToGo();
		Double hours = goal.getHoursToGo();
		if (goal.isReached() || (trips == null && hours == null))
		{
			return null;
		}
		String text = "About ";
		if (trips != null)
		{
			text += (trips > FAR ? String.format(Locale.ROOT, "%,d+", FAR) : String.format(Locale.ROOT, "%,d", trips))
				+ (trips == 1 ? " trip" : " trips");
		}
		if (hours != null)
		{
			text += (trips != null ? " · " : "") + (hours > FAR ? String.format(Locale.ROOT, "%,d+", FAR)
				: hours < 10 ? String.format(Locale.ROOT, "%.1f", hours) : String.format(Locale.ROOT, "%,.0f", hours)) + " h";
		}
		return text + " here";
	}

	private static JLabel link(String text)
	{
		JLabel label = new JLabel(text);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(ColorScheme.BRAND_ORANGE);
		label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		return label;
	}

	@Override
	public Dimension getMaximumSize()
	{
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}
}
