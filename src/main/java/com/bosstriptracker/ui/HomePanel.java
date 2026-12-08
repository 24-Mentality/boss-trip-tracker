package com.bosstriptracker.ui;

import com.bosstriptracker.view.CardShape;
import com.bosstriptracker.view.HomeView;
import com.bosstriptracker.view.PanelState;
import com.bosstriptracker.view.Wrapped;
import com.bosstriptracker.view.WrappedPeriod;
import com.bosstriptracker.view.WrappedSection;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * The Home tab: the account across every boss. Totals, the profit goal, this week and month, the newest trips, the
 * bosses that made most, the luckiest and driest boss, and the buttons for the Wrapped and all-time cards.
 */
class HomePanel extends JPanel
{
	private static final String NOT_READ = "-";

	private final PanelActions actions;
	private final BiConsumer<String, String> onShowTrip;
	private final Consumer<String> onShowBoss;
	private final JLabel status = new JLabel();
	private final JPanel content = column();
	private final StatCell time = new StatCell("PvM time", false);
	private final StatCell trips = new StatCell("Trips", false);
	private final StatCell deaths = new StatCell("Deaths", false);
	private final StatCell net = new StatCell("Net profit", true);
	private final StatCell bossKills = new StatCell("Boss kills", false);
	private final StatCell allLoot = new StatCell("All loot", false);
	private final JLabel trackedNote = new JLabel();
	private final ProfitGoalCard profitGoalCard;
	private final StatCell[] week = periodCells();
	private final StatCell[] month = periodCells();
	private final JPanel recentCard = card("Recent trips");
	private final JPanel recentRows = column();
	private final JPanel bossesCard = card("Top bosses by profit");
	private final JPanel bossRows = column();
	private final JPanel luckCard = card("Luck on uniques");
	private final JPanel luckRows = column();
	private final JButton wrappedYear = new JButton();
	private final JButton wrappedMonth = new JButton();
	private final JButton wrappedAllTime = new JButton("All-time PvM");
	private final JButton wrappedCustomise = new JButton("Customise...");
	/**
	 * What the lists were last built from: rebuilding them loses a hovered tooltip.
	 */
	private HomeView shown;

	/**
	 * @param onShowTrip shows a finished trip (boss id, trip id) in the History tab
	 * @param onShowBoss shows a boss (id) in the Lifetime tab
	 */
	HomePanel(PanelActions actions, Runnable onSetProfitGoal, BiConsumer<String, String> onShowTrip, Consumer<String> onShowBoss)
	{
		this.actions = actions;
		this.onShowTrip = onShowTrip;
		this.onShowBoss = onShowBoss;
		this.profitGoalCard = new ProfitGoalCard(onSetProfitGoal);
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		status.setFont(FontManager.getRunescapeSmallFont());
		status.setForeground(UiFormat.MUTED_TEXT);
		status.setBorder(BorderFactory.createEmptyBorder(0, 0, 3, 0));
		status.setAlignmentX(LEFT_ALIGNMENT);
		add(status);
		add(content);

		JPanel totals = new JPanel(new BorderLayout(0, 3));
		totals.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		totals.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
		totals.setAlignmentX(LEFT_ALIGNMENT);
		JPanel grid = new JPanel(new GridLayout(2, 3, 4, 3));
		grid.setOpaque(false);
		for (StatCell cell : new StatCell[]{time, trips, deaths, net, bossKills, allLoot})
		{
			grid.add(cell);
		}
		time.help("Time spent fighting on every trip this plugin tracked, any boss (idle time left out).");
		trips.help("Finished trips this plugin tracked, any boss.");
		deaths.help("Deaths on tracked trips, any boss.");
		net.help("Loot less supplies, dropped items and death costs, over every tracked trip.");
		trackedNote.setFont(FontManager.getRunescapeSmallFont());
		trackedNote.setForeground(UiFormat.MUTED_TEXT);
		totals.add(grid, BorderLayout.CENTER);
		totals.add(trackedNote, BorderLayout.SOUTH);
		content.add(totals);

		profitGoalCard.setAlignmentX(LEFT_ALIGNMENT);
		content.add(profitGoalCard);

		content.add(spacer());
		JPanel periods = card("This week");
		periods.add(periodGrid(week));
		JLabel monthTitle = heading("This month");
		monthTitle.setBorder(BorderFactory.createEmptyBorder(5, 0, 0, 0));
		periods.add(monthTitle);
		periods.add(periodGrid(month));
		content.add(periods);

		content.add(spacer());
		recentCard.add(recentRows);
		content.add(recentCard);
		content.add(spacer());
		bossesCard.add(bossRows);
		content.add(bossesCard);
		content.add(spacer());
		luckCard.add(luckRows);
		content.add(luckCard);

		JLabel share = heading("Share cards");
		share.setBorder(BorderFactory.createEmptyBorder(6, 0, 2, 0));
		content.add(share);
		JPanel wrapped = new JPanel(new GridLayout(2, 2, 4, 4));
		wrapped.setOpaque(false);
		wrapped.setAlignmentX(LEFT_ALIGNMENT);
		wrappedYear.addActionListener(e -> actions.shareWrapped(true));
		wrappedMonth.addActionListener(e -> actions.shareWrapped(false));
		wrappedAllTime.addActionListener(e -> actions.shareAllTime());
		wrappedCustomise.addActionListener(e -> customiseWrapped());
		wrappedAllTime.setToolTipText(UiFormat.tooltip("Every boss on one card from what RuneLite itself has saved, so it works"
			+ " before you've tracked a trip: your kill counts, the loot the Loot Tracker has, your most valuable drops, best times"
			+ " and pets. Loot only: RuneLite keeps no supplies, time or deaths. Saved to your screenshots folder, in"
			+ " Boss Trip Tracker/Wrapped, and copied to the clipboard."));
		wrappedCustomise.setToolTipText(UiFormat.tooltip("Choose the shape of the Wrapped and all-time cards and what goes on them."));
		for (JButton button : new JButton[]{wrappedYear, wrappedMonth, wrappedAllTime, wrappedCustomise})
		{
			button.setFocusPainted(false);
			button.setFont(FontManager.getRunescapeSmallFont());
			button.setMargin(new Insets(2, 2, 2, 2));
			wrapped.add(button);
		}
		content.add(wrapped);
	}

	void update(PanelState state)
	{
		HomeView home = state.getHome();
		UiFormat.setText(status, statusText(state));
		if (status.isVisible() != !status.getText().isEmpty())
		{
			status.setVisible(!status.getText().isEmpty());
		}
		if (content.isVisible() != (home != null))
		{
			content.setVisible(home != null);
		}
		if (home == null)
		{
			revalidate();
			repaint();
			return;
		}

		time.setValue(hours(home.getActiveMs()), ColorScheme.LIGHT_GRAY_COLOR, UiFormat.duration(home.getActiveMs()));
		trips.setValue(number(home.getTrips()));
		deaths.setValue(number(home.getDeaths()));
		net.setValue(UiFormat.gp(home.getNet()), UiFormat.profitColor(home.getNet()), UiFormat.fullGp(home.getNet()));
		boolean read = home.getBossKills() != null;
		String unread = "Read from RuneLite's own records once you're logged in and its prices have loaded.";
		bossKills.setValue(read ? number(home.getBossKills()) : NOT_READ);
		bossKills.help(!read ? unread : "Every boss's kill count together, " + number(home.getBosses()) + (home.getBosses() == 1 ? " boss" : " bosses")
			+ ": what RuneLite's Chat Commands and Loot Tracker have saved for this account, on any client and from before this"
			+ " plugin was installed. " + number(home.getKills()) + " of them were on tracked trips.");
		allLoot.setValue(read ? UiFormat.gp(home.getAllLoot()) : NOT_READ, ColorScheme.LIGHT_GRAY_COLOR,
			read ? UiFormat.fullGp(home.getAllLoot()) : null);
		allLoot.help(!read ? unread : "Everything RuneLite's Loot Tracker has recorded from those bosses"
			+ (home.getLootSince() != null ? " since " + UiFormat.date(home.getLootSince()) : "")
			+ ", at today's prices. It forgets a boss a year after its last drop.");
		UiFormat.setText(trackedNote, home.getTrackedSince() == null ? "Nothing tracked yet"
			: "Tracked since " + UiFormat.date(home.getTrackedSince()));

		profitGoalCard.setGoal(state.getProfitGoal());
		setPeriod(week, home.getWeek(), "since Monday");
		setPeriod(month, home.getMonth(), "this calendar month");

		LocalDate today = LocalDate.now();
		UiFormat.setText(wrappedYear, WrappedPeriod.yearFor(today).title());
		UiFormat.setText(wrappedMonth, WrappedPeriod.monthFor(today).getFrom().getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH));
		String wrappedHelp = "Every boss's tracked trips in the %s on one card: time, profit, your most profitable boss and"
			+ " trip, most valuable drop, uniques. Saved to your screenshots folder, in Boss Trip Tracker/Wrapped, and copied to"
			+ " the clipboard.";
		UiFormat.setToolTip(wrappedYear, UiFormat.tooltip(String.format(Locale.ROOT, wrappedHelp, "year")));
		UiFormat.setToolTip(wrappedMonth, UiFormat.tooltip(String.format(Locale.ROOT, wrappedHelp, "month")));

		if (!home.equals(shown))
		{
			shown = home;
			updateRecent(home);
			updateBosses(home);
			updateLuck(home);
		}
		revalidate();
		repaint();
	}

	private static String statusText(PanelState state)
	{
		switch (state.getStatus())
		{
			case LOGGED_OUT:
				return "Log in to see your account.";
			case LOADING:
				return "Loading history...";
			case UNTRACKED_WORLD:
				return "Not tracked on this world type";
			default:
				return "";
		}
	}

	private void updateRecent(HomeView home)
	{
		recentRows.removeAll();
		recentCard.setVisible(!home.getRecentTrips().isEmpty());
		for (HomeView.TripLine trip : home.getRecentTrips())
		{
			recentRows.add(row(trip.getBossName(), recentValue(trip), ColorScheme.LIGHT_GRAY_COLOR,
				UiFormat.dateTime(trip.getStartedAt()) + " · " + trip.getWords().count(trip.getKills()) + " in "
					+ UiFormat.duration(trip.getActiveMs()) + " · net " + UiFormat.fullGp(trip.getNet())
					+ ". Click to open it in History.",
				() -> onShowTrip.accept(trip.getBossId(), trip.getTripId())));
		}
	}

	/**
	 * "3 kills: 1.25M", the count in grey and the net profit in its colour.
	 */
	static String recentValue(HomeView.TripLine trip)
	{
		return UiFormat.pair(trip.getWords().count(trip.getKills()), UiFormat.gp(trip.getNet()), UiFormat.profitColor(trip.getNet()));
	}

	private void updateBosses(HomeView home)
	{
		bossRows.removeAll();
		bossesCard.setVisible(!home.getTopBosses().isEmpty());
		for (HomeView.BossLine boss : home.getTopBosses())
		{
			bossRows.add(row(boss.getName(), bossValue(boss), UiFormat.profitColor(boss.getNet()),
				number(boss.getTrips()) + (boss.getTrips() == 1 ? " trip" : " trips") + " · " + boss.getWords().count(boss.getKills())
					+ " · " + hours(boss.getActiveMs()) + " · net " + UiFormat.fullGp(boss.getNet()) + " ("
					+ UiFormat.gp(boss.gpPerHour()) + " an hour), on tracked trips. Click to show this boss.",
				() -> onShowBoss.accept(boss.getBossId())));
		}
	}

	/**
	 * "467M · 21.4M/hr".
	 */
	static String bossValue(HomeView.BossLine boss)
	{
		return UiFormat.gp(boss.getNet()) + " · " + UiFormat.gp(boss.gpPerHour()) + "/hr";
	}

	private void updateLuck(HomeView home)
	{
		luckRows.removeAll();
		luckCard.setVisible(home.getLuckiest() != null || home.getDriest() != null);
		if (home.getLuckiest() != null)
		{
			luckRows.add(row("Luckiest: " + home.getLuckiest().getBossName(), share("Top", home.getLuckiest()), UiFormat.PROFIT,
				luckHelp(home.getLuckiest(), "lucky or luckier"), null));
		}
		if (home.getDriest() != null)
		{
			luckRows.add(row("Driest: " + home.getDriest().getBossName(), share("Driest", home.getDriest()), UiFormat.LOSS,
				luckHelp(home.getDriest(), "dry or drier"), null));
		}
	}

	/**
	 * "Top 8%": the share of players with that luck or more of it, never shown as less than 1%.
	 */
	static String share(String end, HomeView.Luck luck)
	{
		return String.format(Locale.ROOT, "%s %d%%", end, Math.max(1, Math.round(luck.getTail() * 100)));
	}

	private static String luckHelp(HomeView.Luck luck, String than)
	{
		return String.format(Locale.ROOT, "%,d %s all-time against %.1f expected at the drop rates, from RuneLite's records and your"
				+ " Collection Log page where it was read. About %d%% of players would be this %s. Only bosses this plugin tracks.",
			luck.getReceived(), luck.getReceived() == 1 ? "unique" : "uniques", luck.getExpected(),
			Math.max(1, Math.round(luck.getTail() * 100)), than);
	}

	private void setPeriod(StatCell[] cells, HomeView.Period period, String when)
	{
		cells[0].setValue(number(period.getKills()), ColorScheme.LIGHT_GRAY_COLOR,
			UiFormat.tooltip("Kills, raids and delves on the " + number(period.getTrips()) + (period.getTrips() == 1 ? " trip" : " trips")
				+ " tracked " + when + ", any boss."));
		cells[1].setValue(UiFormat.gp(period.getNet()), UiFormat.profitColor(period.getNet()), UiFormat.fullGp(period.getNet()));
		cells[2].setValue(UiFormat.gp(period.gpPerHour()), UiFormat.profitColor(period.gpPerHour()),
			UiFormat.fullGp(period.gpPerHour()) + " per hour of fighting (" + hours(period.getActiveMs()) + ")");
	}

	private static StatCell[] periodCells()
	{
		return new StatCell[]{new StatCell("Kills", false), new StatCell("Net profit", false), new StatCell("Net GP/hr", false)};
	}

	private static JPanel periodGrid(StatCell[] cells)
	{
		JPanel grid = new JPanel(new GridLayout(1, 3, 4, 0));
		grid.setOpaque(false);
		grid.setAlignmentX(LEFT_ALIGNMENT);
		for (StatCell cell : cells)
		{
			grid.add(cell);
		}
		return grid;
	}

	/**
	 * "23h 19m", or "48m" under an hour.
	 */
	static String hours(long ms)
	{
		long minutes = Math.max(0, ms / 60_000);
		return minutes >= 60 ? String.format(Locale.ROOT, "%,dh %dm", minutes / 60, minutes % 60) : minutes + "m";
	}

	private static String number(long n)
	{
		return String.format(Locale.ROOT, "%,d", n);
	}

	/**
	 * One line of a list: what it is on the left, its figure on the right.
	 */
	private static JPanel row(String left, String right, Color rightColor, String tooltip, Runnable click)
	{
		JPanel row = new JPanel(new BorderLayout(6, 0))
		{
			@Override
			public Dimension getMaximumSize()
			{
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		row.setOpaque(false);
		row.setAlignmentX(LEFT_ALIGNMENT);
		JLabel name = new JLabel(left);
		name.setFont(FontManager.getRunescapeSmallFont());
		name.setForeground(UiFormat.MUTED_TEXT.brighter());
		JLabel value = new JLabel(right);
		value.setFont(FontManager.getRunescapeSmallFont());
		value.setForeground(rightColor);
		row.add(name, BorderLayout.CENTER);
		row.add(value, BorderLayout.EAST);
		String help = tooltip == null ? null : UiFormat.tooltip(tooltip);
		for (JLabel label : new JLabel[]{name, value})
		{
			label.setToolTipText(help);
			if (click != null)
			{
				label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
				label.addMouseListener(new MouseAdapter()
				{
					@Override
					public void mousePressed(MouseEvent e)
					{
						if (e.getButton() == MouseEvent.BUTTON1)
						{
							click.run();
						}
					}
				});
			}
		}
		return row;
	}

	private static JPanel card(String title)
	{
		JPanel card = new JPanel();
		card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
		card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		card.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
		card.setAlignmentX(LEFT_ALIGNMENT);
		JLabel heading = heading(title);
		heading.setBorder(BorderFactory.createEmptyBorder(0, 0, 2, 0));
		card.add(heading);
		return card;
	}

	private static JLabel heading(String text)
	{
		JLabel title = new JLabel(text);
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		title.setAlignmentX(LEFT_ALIGNMENT);
		return title;
	}

	private static JPanel column()
	{
		JPanel column = new JPanel();
		column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
		column.setOpaque(false);
		column.setAlignmentX(LEFT_ALIGNMENT);
		return column;
	}

	private static JPanel spacer()
	{
		JPanel spacer = new JPanel();
		spacer.setOpaque(false);
		spacer.setAlignmentX(LEFT_ALIGNMENT);
		spacer.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
		return spacer;
	}

	/**
	 * A list of the cards' sections to tick or untick; the choice is kept.
	 */
	private void customiseWrapped()
	{
		Set<WrappedSection> hidden = actions.wrappedHidden();
		JPanel list = new JPanel();
		list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
		JLabel shapeHeading = new JLabel("Shape");
		shapeHeading.setFont(FontManager.getRunescapeBoldFont());
		shapeHeading.setBorder(BorderFactory.createEmptyBorder(0, 0, 2, 0));
		shapeHeading.setAlignmentX(LEFT_ALIGNMENT);
		list.add(shapeHeading);
		JRadioButton wide = new JRadioButton("Wide: sections side by side, to read in a chat's preview",
			actions.wrappedShape() == CardShape.WIDE);
		JRadioButton tall = new JRadioButton("Tall: one long column, as a phone shows it", actions.wrappedShape() == CardShape.TALL);
		ButtonGroup shapes = new ButtonGroup();
		for (JRadioButton shape : new JRadioButton[]{wide, tall})
		{
			shapes.add(shape);
			shape.setAlignmentX(LEFT_ALIGNMENT);
			list.add(shape);
		}
		Map<WrappedSection, JCheckBox> boxes = new EnumMap<>(WrappedSection.class);
		for (WrappedSection.Kind kind : WrappedSection.Kind.values())
		{
			String title = kind == WrappedSection.Kind.SECTION ? "Year and month cards"
				: kind == WrappedSection.Kind.HIGHLIGHT ? "Their highlights" : "All-time card";
			JLabel heading = new JLabel(title);
			heading.setFont(FontManager.getRunescapeBoldFont());
			heading.setBorder(BorderFactory.createEmptyBorder(8, 0, 2, 0));
			heading.setAlignmentX(LEFT_ALIGNMENT);
			list.add(heading);
			if (kind == WrappedSection.Kind.HIGHLIGHT)
			{
				JLabel note = new JLabel("A card lists the first " + Wrapped.MAX_HIGHLIGHTS + " ticked that have something new to show.");
				note.setFont(FontManager.getRunescapeSmallFont());
				note.setAlignmentX(LEFT_ALIGNMENT);
				list.add(note);
			}
			// The highlights are many: two columns, read down the first and then the second
			List<JCheckBox> group = new ArrayList<>();
			for (WrappedSection section : WrappedSection.values())
			{
				if (section.getKind() == kind)
				{
					JCheckBox box = new JCheckBox(section.getLabel(), !hidden.contains(section));
					boxes.put(section, box);
					group.add(box);
				}
			}
			int columns = kind == WrappedSection.Kind.HIGHLIGHT ? 2 : 1;
			int rows = (group.size() + columns - 1) / columns;
			JPanel grid = new JPanel(new GridLayout(rows, columns, 8, 0));
			grid.setAlignmentX(LEFT_ALIGNMENT);
			for (int row = 0; row < rows; row++)
			{
				for (int column = 0; column < columns; column++)
				{
					int index = column * rows + row;
					grid.add(index < group.size() ? group.get(index) : new JLabel());
				}
			}
			list.add(grid);
		}
		int answer = JOptionPane.showConfirmDialog(this, list, "What goes on the cards", JOptionPane.OK_CANCEL_OPTION,
			JOptionPane.PLAIN_MESSAGE);
		if (answer != JOptionPane.OK_OPTION)
		{
			return;
		}
		Set<WrappedSection> chosen = EnumSet.noneOf(WrappedSection.class);
		boxes.forEach((section, box) ->
		{
			if (!box.isSelected())
			{
				chosen.add(section);
			}
		});
		actions.setWrappedHidden(chosen);
		actions.setWrappedShape(tall.isSelected() ? CardShape.TALL : CardShape.WIDE);
	}
}
