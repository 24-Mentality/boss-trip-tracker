package com.bosstriptracker.ui;

import com.bosstriptracker.view.ProfitGoalView;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * The account's profit goal on the Home page, kept small: a pile of coins or the item saved for beside its heading,
 * a bar with what the trips since it was set have made of the target, and one line for what is left and how many
 * trips and hours that is at the boss last shown. Without a goal, a link to set one.
 */
class ProfitGoalCard extends JPanel
{
	private static final Color BAR_BACKGROUND = new Color(61, 56, 49);
	/**
	 * Beyond this many trips or hours the exact figure says nothing more.
	 */
	private static final long FAR = 9_999;
	/**
	 * How many coins the icon of a plain GP goal shows: the largest pile the game draws.
	 */
	private static final int COIN_PILE = 10_000;

	private final ItemIcons icons;
	private final HomePanel.IconBox icon = new HomePanel.IconBox(18, 16);
	private final JLabel heading = new JLabel("Profit goal");
	private final JLabel change = link("Change");
	private final JLabel left = new JLabel();
	private final GoalBar progress = new GoalBar();
	private final JPanel details = new JPanel(new BorderLayout(0, 2));
	private final JLabel setLink = link("Set a goal");
	private final JPanel links = new JPanel(new BorderLayout(5, 0));
	private boolean hasGoal;
	private boolean folded;

	ProfitGoalCard(ItemIcons icons, Runnable onSet)
	{
		this.icons = icons;
		setLayout(new BorderLayout(0, 3));
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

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

		heading.setFont(FontManager.getRunescapeBoldFont());
		heading.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		links.setOpaque(false);
		links.add(setLink, BorderLayout.WEST);
		links.add(change, BorderLayout.CENTER);
		JPanel top = new JPanel(new BorderLayout(5, 0));
		top.setOpaque(false);
		top.add(icon, BorderLayout.WEST);
		top.add(heading, BorderLayout.CENTER);
		top.add(links, BorderLayout.EAST);


		left.setFont(FontManager.getRunescapeSmallFont());
		left.setForeground(UiFormat.MUTED_TEXT);

		details.setOpaque(false);
		details.add(progress, BorderLayout.NORTH);
		details.add(left, BorderLayout.CENTER);

		add(top, BorderLayout.NORTH);
		add(details, BorderLayout.CENTER);
		setGoal(null);
	}

	/**
	 * @param eye what folds the card away, put at the end of its heading as the page's other sections have theirs
	 */
	void setFold(JComponent eye)
	{
		links.add(eye, BorderLayout.EAST);
	}

	/**
	 * Folded away, the card is its heading alone.
	 */
	void setFolded(boolean open)
	{
		folded = !open;
		details.setVisible(hasGoal && !folded);
	}

	void setGoal(ProfitGoalView goal)
	{
		hasGoal = goal != null;
		setLink.setVisible(goal == null);
		change.setVisible(goal != null);
		details.setVisible(goal != null && !folded);
		icon.set(icons, goal == null || goal.getItemId() <= 0 ? ItemID.COINS : goal.getItemId(), 0,
			goal == null || goal.getItemId() <= 0 ? COIN_PILE : 1);
		UiFormat.setText(heading, heading(goal));
		if (goal == null)
		{
			UiFormat.setToolTip(heading, null);
			UiFormat.setToolTip(icon, null);
			return;
		}
		String help = UiFormat.tooltip((goal.getItemName() != null ? goal.getItemName() + " at today's price: "
			: "Profit goal: ") + UiFormat.fullGp(goal.getTarget()) + ". Counted from " + UiFormat.dateTime(goal.getStartedAt())
			+ ": the net profit (loot less supplies and death costs) of every boss's trips started since then, "
			+ UiFormat.fullGp(goal.getEarned()) + " so far.");
		UiFormat.setToolTip(heading, help);
		UiFormat.setToolTip(icon, help);
		progress.set(goal.getProgress(), barText(goal), goal.isReached() ? ColorScheme.PROGRESS_COMPLETE_COLOR : ColorScheme.BRAND_ORANGE);
		UiFormat.setToolTip(progress, help);
		UiFormat.setText(left, summary(goal));
		left.setForeground(goal.isReached() ? UiFormat.PROFIT : UiFormat.MUTED_TEXT);
		UiFormat.setToolTip(left, pace(goal) == null ? null : UiFormat.tooltip("About that many trips and hours of fighting, at your"
			+ " tracked net profit per trip and per hour at " + goal.getBossName() + ", the boss last shown. Pick another in the"
			+ " dropdown, then come back Home, to see it at that one's."));
	}

	/**
	 * "Profit goal", or "Saving for" when the goal is an item.
	 */
	static String heading(ProfitGoalView goal)
	{
		return goal != null && goal.getItemName() != null ? "Saving for" : "Profit goal";
	}

	/**
	 * "132M / 1B": what has been made of the target.
	 */
	static String figure(ProfitGoalView goal)
	{
		return UiFormat.gp(goal.getEarned()) + " / " + UiFormat.gp(goal.getTarget());
	}

	/**
	 * "132M / 1B · 13.2%": what the bar says.
	 */
	static String barText(ProfitGoalView goal)
	{
		return figure(goal) + " · " + UiFormat.percent(goal.getProgress());
	}

	/**
	 * "868M to go · 124 trips · 41h": what is left, and about how long that is at the boss last shown.
	 */
	static String summary(ProfitGoalView goal)
	{
		String pace = pace(goal);
		return toGo(goal) + (pace == null ? "" : " · " + pace.substring("About ".length()));
	}

	static String toGo(ProfitGoalView goal)
	{
		return goal.isReached() ? "Reached, by " + UiFormat.gp(goal.getEarned() - goal.getTarget())
			: UiFormat.gp(goal.getRemaining()) + " to go";
	}

	/**
	 * "About 31 trips · 42h"; null once reached or while the shown boss has no positive rate.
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
				: hours < 10 ? String.format(Locale.ROOT, "%.1f", hours) : String.format(Locale.ROOT, "%,.0f", hours)) + "h";
		}
		return text;
	}

	/**
	 * The goal's bar, with what has been made of the target written across it (RuneLite's own bar gives its
	 * middle label a third of the width, too little for the two amounts).
	 */
	private static class GoalBar extends JComponent
	{
		private double share;
		private String text = "";
		private Color fill = ColorScheme.BRAND_ORANGE;

		void set(double share, String text, Color fill)
		{
			this.share = Math.max(0, Math.min(1, share));
			this.text = text;
			this.fill = fill;
			repaint();
		}

		@Override
		public Dimension getPreferredSize()
		{
			return new Dimension(0, 14);
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			g.setColor(BAR_BACKGROUND);
			g.fillRect(0, 0, getWidth(), getHeight());
			g.setColor(fill);
			g.fillRect(0, 0, (int) Math.round(getWidth() * share), getHeight());
			g.setFont(FontManager.getRunescapeSmallFont());
			FontMetrics metrics = g.getFontMetrics();
			int x = (getWidth() - metrics.stringWidth(text)) / 2;
			int y = (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent();
			g.setColor(Color.BLACK);
			g.drawString(text, x + 1, y + 1);
			g.setColor(Color.WHITE);
			g.drawString(text, x, y);
		}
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
