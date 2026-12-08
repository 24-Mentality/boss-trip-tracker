package com.bosstriptracker.ui;

import com.bosstriptracker.view.BossOption;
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
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.util.ImageUtil;

/**
 * The Home page: the account across every boss, laid out like the all-time card. The share card buttons first, then
 * the totals, the profit goal, this week and month, the newest trips, the bosses that made most, the luckiest and
 * driest boss, and every boss's icon to jump to it.
 */
class HomePanel extends JPanel
{
	private static final String NOT_READ = "-";
	/**
	 * An item icon as the game draws it, and the smaller one beside a list's line (the same shape).
	 */
	private static final int BIG_W = 36;
	private static final int BIG_H = 32;
	private static final int ICON_W = 27;
	private static final int ICON_H = 24;
	/**
	 * The bosses' own icons, six to a row at sidebar width.
	 */
	private static final int GRID_W = 30;
	private static final int GRID_H = 27;
	private static final int GRID_COLUMNS = 6;
	private static final Color CARD = ColorScheme.DARKER_GRAY_COLOR;
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

	private final ItemIcons icons;
	private final PanelActions actions;
	private final BiConsumer<String, String> onShowTrip;
	private final Consumer<String> onShowBoss;
	private final Consumer<String> onOpenBoss;
	private final JLabel status = new JLabel();
	private final JPanel content = column();
	private final IconBox headerIcon = new IconBox(BIG_W, BIG_H);
	private final JLabel trackedNote = new JLabel();
	private final StatCell time = figure("PvM time");
	private final StatCell trips = figure("Trips");
	private final StatCell deaths = figure("Deaths");
	private final StatCell net = figure("Net profit");
	private final StatCell bossKills = figure("Boss kills");
	private final StatCell allLoot = figure("All loot");
	private final ProfitGoalCard profitGoalCard;
	private final PeriodTile week = new PeriodTile("This week");
	private final PeriodTile month = new PeriodTile("This month");
	private final JPanel recentCard = card("Recent trips");
	private final JPanel recentRows = column();
	private final JPanel bossesCard = card("Top bosses by profit");
	private final JPanel bossRows = column();
	private final JPanel luckCard = card("Luck on uniques");
	private final JPanel luckRows = column();
	private final JPanel bossGrid = new JPanel(new GridLayout(0, GRID_COLUMNS, 3, 3));
	private final JLabel entryNote = new JLabel();
	private final JButton wrappedYear = new JButton();
	private final JButton wrappedMonth = new JButton();
	private final JButton wrappedAllTime = new JButton("All-time PvM");
	private final JButton wrappedCustomise = new JButton("Customise...");
	/**
	 * What the lists were last built from: rebuilding them loses a hovered tooltip.
	 */
	private HomeView shown;
	private List<BossOption> shownBosses;
	private List<BossOption> bosses = Collections.emptyList();

	/**
	 * @param icons      where item icons come from; null to draw none
	 * @param onShowTrip shows a finished trip (boss id, trip id) in its boss's History tab
	 * @param onShowBoss shows a boss (id) on its Lifetime tab
	 * @param onOpenBoss shows a boss (id) as choosing it in the dropdown would
	 */
	HomePanel(ItemIcons icons, PanelActions actions, Runnable onSetProfitGoal, BiConsumer<String, String> onShowTrip,
		Consumer<String> onShowBoss, Consumer<String> onOpenBoss)
	{
		this.icons = icons;
		this.actions = actions;
		this.onShowTrip = onShowTrip;
		this.onShowBoss = onShowBoss;
		this.onOpenBoss = onOpenBoss;
		this.profitGoalCard = new ProfitGoalCard(icons, onSetProfitGoal);
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		status.setFont(FontManager.getRunescapeSmallFont());
		status.setForeground(UiFormat.MUTED_TEXT);
		status.setBorder(BorderFactory.createEmptyBorder(0, 0, 3, 0));
		status.setAlignmentX(LEFT_ALIGNMENT);
		add(status);
		add(shareCard());
		add(spacer());
		add(content);

		content.add(header());
		content.add(spacer());
		profitGoalCard.setAlignmentX(LEFT_ALIGNMENT);
		content.add(profitGoalCard);
		content.add(spacer());

		JPanel periods = new JPanel(new GridLayout(1, 2, 4, 0));
		periods.setOpaque(false);
		periods.setAlignmentX(LEFT_ALIGNMENT);
		periods.add(week);
		periods.add(month);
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
		content.add(spacer());
		content.add(bossesCard());
	}

	/**
	 * The Wrapped and all-time cards, first on the page.
	 */
	private JPanel shareCard()
	{
		JPanel card = card(null);
		JLabel title = heading("Share cards");
		title.setIcon(new CameraIcon(ColorScheme.LIGHT_GRAY_COLOR));
		title.setIconTextGap(6);
		title.setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));
		card.add(title);
		JPanel buttons = new JPanel(new GridLayout(2, 2, 4, 4));
		buttons.setOpaque(false);
		buttons.setAlignmentX(LEFT_ALIGNMENT);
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
			buttons.add(button);
		}
		card.add(buttons);
		return card;
	}

	/**
	 * The account's totals, set off by the orange bar the cards begin with.
	 */
	private JPanel header()
	{
		JPanel header = new JPanel(new BorderLayout(0, 5));
		header.setBackground(CARD);
		header.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 3, 0, 0, ColorScheme.BRAND_ORANGE),
			BorderFactory.createEmptyBorder(5, 6, 6, 6)));
		header.setAlignmentX(LEFT_ALIGNMENT);
		JLabel title = new JLabel("Your PvM");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		trackedNote.setFont(FontManager.getRunescapeSmallFont());
		trackedNote.setForeground(UiFormat.MUTED_TEXT);
		JPanel names = new JPanel(new GridLayout(2, 1));
		names.setOpaque(false);
		names.add(title);
		names.add(trackedNote);
		JPanel top = new JPanel(new BorderLayout(6, 0));
		top.setOpaque(false);
		top.add(headerIcon, BorderLayout.WEST);
		top.add(names, BorderLayout.CENTER);
		JPanel grid = new JPanel(new GridLayout(2, 3, 4, 4));
		grid.setOpaque(false);
		for (StatCell cell : new StatCell[]{time, trips, deaths, net, bossKills, allLoot})
		{
			grid.add(cell);
		}
		time.help("Time spent fighting on every trip this plugin tracked, any boss (idle time left out).");
		trips.help("Finished trips this plugin tracked, any boss.");
		deaths.help("Deaths on tracked trips, any boss.");
		net.help("Loot less supplies, dropped items and death costs, over every tracked trip.");
		header.add(top, BorderLayout.NORTH);
		header.add(grid, BorderLayout.CENTER);
		return header;
	}

	/**
	 * Every boss's icon, to jump to it, and which of them open the panel on entry.
	 */
	private JPanel bossesCard()
	{
		JPanel card = card("Bosses");
		bossGrid.setOpaque(false);
		bossGrid.setAlignmentX(LEFT_ALIGNMENT);
		card.add(bossGrid);
		entryNote.setFont(FontManager.getRunescapeSmallFont());
		entryNote.setForeground(UiFormat.MUTED_TEXT);
		JLabel change = new JLabel("Change");
		change.setFont(FontManager.getRunescapeSmallFont());
		change.setForeground(ColorScheme.BRAND_ORANGE);
		change.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		change.setToolTipText(UiFormat.tooltip("Choose which bosses open this panel on their Trip tab when you enter their area."));
		change.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (e.getButton() == MouseEvent.BUTTON1)
				{
					chooseEntryBosses();
				}
			}
		});
		JPanel entry = new JPanel(new BorderLayout(4, 0))
		{
			@Override
			public Dimension getMaximumSize()
			{
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		entry.setOpaque(false);
		entry.setAlignmentX(LEFT_ALIGNMENT);
		entry.setBorder(BorderFactory.createEmptyBorder(5, 0, 0, 0));
		entry.add(entryNote, BorderLayout.CENTER);
		entry.add(change, BorderLayout.EAST);
		card.add(entry);
		return card;
	}

	void update(PanelState state)
	{
		HomeView home = state.getHome();
		bosses = state.getBosses() == null ? Collections.emptyList() : state.getBosses();
		UiFormat.setText(status, statusText(state));
		if (status.isVisible() != !status.getText().isEmpty())
		{
			status.setVisible(!status.getText().isEmpty());
		}
		if (content.isVisible() != (home != null))
		{
			content.setVisible(home != null);
		}

		LocalDate today = LocalDate.now();
		UiFormat.setText(wrappedYear, WrappedPeriod.yearFor(today).title());
		UiFormat.setText(wrappedMonth, WrappedPeriod.monthFor(today).getFrom().getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH));
		String wrappedHelp = "Every boss's tracked trips in the %s on one card: time, profit, your most profitable boss and"
			+ " trip, most valuable drop, uniques. Saved to your screenshots folder, in Boss Trip Tracker/Wrapped, and copied to"
			+ " the clipboard.";
		UiFormat.setToolTip(wrappedYear, UiFormat.tooltip(String.format(Locale.ROOT, wrappedHelp, "year")));
		UiFormat.setToolTip(wrappedMonth, UiFormat.tooltip(String.format(Locale.ROOT, wrappedHelp, "month")));
		if (home == null)
		{
			revalidate();
			repaint();
			return;
		}

		time.setValue(hoursShort(home.getActiveMs()), ColorScheme.LIGHT_GRAY_COLOR, UiFormat.duration(home.getActiveMs()));
		trips.setValue(number(home.getTrips()));
		deaths.setValue(number(home.getDeaths()));
		net.setValue(UiFormat.gp(home.getNet()), UiFormat.profitColor(home.getNet()), UiFormat.fullGp(home.getNet()));
		boolean read = home.getBossKills() != null;
		String unread = "Read from RuneLite's own records once you're logged in and its prices have loaded.";
		bossKills.setValue(read ? number(home.getBossKills()) : NOT_READ);
		bossKills.help(!read ? unread : "Every boss's kill count together, " + number(home.getBosses()) + (home.getBosses() == 1 ? " boss" : " bosses")
			+ ": what RuneLite's Chat Commands and Loot Tracker have saved for this account, on any client and from before this"
			+ " plugin was installed. " + number(home.getKills()) + " of them were on tracked trips.");
		allLoot.setValue(read ? UiFormat.gp(home.getAllLoot()) : NOT_READ, read ? UiFormat.PROFIT : ColorScheme.LIGHT_GRAY_COLOR,
			read ? UiFormat.fullGp(home.getAllLoot()) : null);
		allLoot.help(!read ? unread : "Everything RuneLite's Loot Tracker has recorded from those bosses"
			+ (home.getLootSince() != null ? " since " + UiFormat.date(home.getLootSince()) : "")
			+ ", at today's prices. It forgets a boss a year after its last drop.");
		UiFormat.setText(trackedNote, home.getTrackedSince() == null ? "Nothing tracked yet"
			: "Tracked since " + UiFormat.date(home.getTrackedSince()));

		profitGoalCard.setGoal(state.getProfitGoal());
		week.set(home.getWeek(), "since Monday");
		month.set(home.getMonth(), "this calendar month");

		if (!home.equals(shown))
		{
			shown = home;
			// The boss that made most stands for the account, as the most played one does on the cards
			headerIcon.set(icons, home.getTopBosses().isEmpty() ? BossOption.home().getIconItemId()
				: home.getTopBosses().get(0).getIconItemId(), 1);
			updateRecent(home);
			updateBosses(home);
			updateLuck(home);
		}
		if (!bosses.equals(shownBosses))
		{
			shownBosses = bosses;
			updateGrid();
		}
		UiFormat.setText(entryNote, entryNote(actions.openPanelOnEntry(), actions.panelOnEntryOff(), bosses));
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
			String day = DAY.format(Instant.ofEpochMilli(trip.getStartedAt()).atZone(ZoneId.systemDefault()));
			recentRows.add(new IconRow(icons, trip.getIconItemId(), trip.getBossName(), day + " · " + tripDetail(trip),
				UiFormat.gp(trip.getNet()), UiFormat.profitColor(trip.getNet()), -1,
				UiFormat.dateTime(trip.getStartedAt()) + " · " + trip.getWords().count(trip.getKills()) + " in "
					+ UiFormat.duration(trip.getActiveMs()) + " · net " + UiFormat.fullGp(trip.getNet())
					+ ". Click to open it in History.",
				() -> onShowTrip.accept(trip.getBossId(), trip.getTripId())));
		}
	}

	/**
	 * "3 kills · 25m": what a trip was, under its boss's name.
	 */
	static String tripDetail(HomeView.TripLine trip)
	{
		return trip.getWords().count(trip.getKills()) + " · " + hours(trip.getActiveMs());
	}

	private void updateBosses(HomeView home)
	{
		bossRows.removeAll();
		bossesCard.setVisible(!home.getTopBosses().isEmpty());
		long most = 1;
		for (HomeView.BossLine boss : home.getTopBosses())
		{
			most = Math.max(most, Math.abs(boss.getNet()));
		}
		for (HomeView.BossLine boss : home.getTopBosses())
		{
			bossRows.add(new IconRow(icons, boss.getIconItemId(), boss.getName(), bossDetail(boss), UiFormat.gp(boss.getNet()),
				UiFormat.profitColor(boss.getNet()), Math.abs(boss.getNet()) / (double) most,
				number(boss.getTrips()) + (boss.getTrips() == 1 ? " trip" : " trips") + " · " + boss.getWords().count(boss.getKills())
					+ " · " + hours(boss.getActiveMs()) + " · net " + UiFormat.fullGp(boss.getNet()) + " ("
					+ UiFormat.gp(boss.gpPerHour()) + " an hour), on tracked trips. Click to show this boss.",
				() -> onShowBoss.accept(boss.getBossId())));
		}
	}

	/**
	 * "92 trips · 21.4M/hr": how often and how well, under a boss's name.
	 */
	static String bossDetail(HomeView.BossLine boss)
	{
		return number(boss.getTrips()) + (boss.getTrips() == 1 ? " trip" : " trips") + " · " + UiFormat.gp(boss.gpPerHour()) + "/hr";
	}

	private void updateLuck(HomeView home)
	{
		luckRows.removeAll();
		luckCard.setVisible(home.getLuckiest() != null || home.getDriest() != null);
		addLuck("Luckiest boss", home.getLuckiest(), "Top", UiFormat.PROFIT, "lucky or luckier");
		addLuck("Driest boss", home.getDriest(), "Driest", UiFormat.LOSS, "dry or drier");
	}

	private void addLuck(String caption, HomeView.Luck luck, String end, Color color, String than)
	{
		if (luck == null)
		{
			return;
		}
		// As the cards draw a highlight: its caption in orange with the figure beside it, then what it is about
		JLabel label = new JLabel(caption);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(ColorScheme.BRAND_ORANGE);
		JLabel value = new JLabel(share(end, luck));
		value.setFont(FontManager.getRunescapeFont());
		value.setForeground(color);
		value.setToolTipText(UiFormat.tooltip(luckHelp(luck, than)));
		JPanel top = new JPanel(new BorderLayout(6, 0))
		{
			@Override
			public Dimension getMaximumSize()
			{
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		top.setOpaque(false);
		top.setAlignmentX(LEFT_ALIGNMENT);
		top.setBorder(BorderFactory.createEmptyBorder(luckRows.getComponentCount() == 0 ? 0 : 4, 0, 0, 0));
		top.add(label, BorderLayout.CENTER);
		top.add(value, BorderLayout.EAST);
		luckRows.add(top);
		luckRows.add(new IconRow(icons, luck.getIconItemId(), luck.getBossName(), luckDetail(luck), null, color, -1,
			luckHelp(luck, than), luck.getBossId() == null ? null : () -> onShowBoss.accept(luck.getBossId())));
	}

	/**
	 * "4 uniques, 1.6 expected".
	 */
	static String luckDetail(HomeView.Luck luck)
	{
		return String.format(Locale.ROOT, "%,d %s, %.1f expected", luck.getReceived(), luck.getReceived() == 1 ? "unique" : "uniques",
			luck.getExpected());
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

	private void updateGrid()
	{
		bossGrid.removeAll();
		for (BossOption boss : bosses)
		{
			IconBox icon = new IconBox(GRID_W, GRID_H);
			icon.live = boss.isLive();
			icon.set(icons, boss.getIconItemId(), 1);
			icon.setHorizontalAlignment(JLabel.CENTER);
			icon.setToolTipText(UiFormat.tooltip(boss.getName() + (boss.isLive() ? ": trip in progress" : "") + ". Click to show it."));
			icon.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			icon.addMouseListener(new MouseAdapter()
			{
				@Override
				public void mousePressed(MouseEvent e)
				{
					if (e.getButton() == MouseEvent.BUTTON1)
					{
						onOpenBoss.accept(boss.getId());
					}
				}
			});
			bossGrid.add(icon);
		}
	}

	/**
	 * "Opens on entry: 12 of 13": how many bosses open the panel when their area is entered.
	 */
	static String entryNote(boolean enabled, Set<String> off, List<BossOption> bosses)
	{
		if (!enabled)
		{
			return "Opens on entry: off";
		}
		int open = 0;
		for (BossOption boss : bosses)
		{
			open += off.contains(boss.getId()) ? 0 : 1;
		}
		return "Opens on entry: " + (open == bosses.size() ? "every boss" : open + " of " + bosses.size());
	}

	/**
	 * A list of the bosses to tick: the ones whose Trip tab opens in the side panel when their area is entered.
	 */
	private void chooseEntryBosses()
	{
		Set<String> off = actions.panelOnEntryOff();
		JPanel list = new JPanel();
		list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
		JLabel intro = new JLabel("<html>Tick the bosses that should open this panel on their Trip tab when you enter"
			+ " their area.<br>The others are still tracked: the panel just stays as you left it.</html>");
		intro.setAlignmentX(LEFT_ALIGNMENT);
		intro.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
		list.add(intro);
		if (!actions.openPanelOnEntry())
		{
			JLabel disabled = new JLabel("\"Open panel on entry\" is off in the plugin's settings: no boss opens it until it's on.");
			disabled.setForeground(UiFormat.LOSS);
			disabled.setAlignmentX(LEFT_ALIGNMENT);
			disabled.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
			list.add(disabled);
		}
		Map<String, JCheckBox> boxes = new LinkedHashMap<>();
		JPanel grid = new JPanel(new GridLayout(0, 2, 12, 0));
		grid.setAlignmentX(LEFT_ALIGNMENT);
		for (BossOption boss : bosses)
		{
			JCheckBox box = new JCheckBox(boss.getName(), !off.contains(boss.getId()));
			boxes.put(boss.getId(), box);
			IconBox icon = new IconBox(ICON_W, ICON_H);
			icon.set(icons, boss.getIconItemId(), 1);
			JPanel line = new JPanel(new BorderLayout(4, 0));
			line.add(icon, BorderLayout.WEST);
			line.add(box, BorderLayout.CENTER);
			grid.add(line);
		}
		list.add(grid);
		int answer = JOptionPane.showConfirmDialog(this, list, "Open the panel on entry", JOptionPane.OK_CANCEL_OPTION,
			JOptionPane.PLAIN_MESSAGE);
		if (answer != JOptionPane.OK_OPTION)
		{
			return;
		}
		// A boss not listed here keeps whatever it was set to
		Set<String> chosen = new TreeSet<>(off);
		boxes.forEach((id, box) ->
		{
			if (box.isSelected())
			{
				chosen.remove(id);
			}
			else
			{
				chosen.add(id);
			}
		});
		actions.setPanelOnEntryOff(chosen);
		UiFormat.setText(entryNote, entryNote(actions.openPanelOnEntry(), chosen, bosses));
	}

	/**
	 * "23h 19m", or "48m" under an hour.
	 */
	static String hours(long ms)
	{
		long minutes = Math.max(0, ms / 60_000);
		return minutes >= 60 ? String.format(Locale.ROOT, "%,dh %dm", minutes / 60, minutes % 60) : minutes + "m";
	}

	/**
	 * The same for the header's figure, which has less room: from a hundred hours on, the hours alone ("1,234h").
	 */
	static String hoursShort(long ms)
	{
		long wholeHours = Math.max(0, ms / 3_600_000);
		return wholeHours >= 100 ? String.format(Locale.ROOT, "%,dh", wholeHours) : hours(ms);
	}

	private static String number(long n)
	{
		return String.format(Locale.ROOT, "%,d", n);
	}

	/**
	 * A caption over a figure at the size the cards draw their totals.
	 */
	private static StatCell figure(String caption)
	{
		return new StatCell(caption, FontManager.getRunescapeFont());
	}

	/**
	 * A stretch of days as one tile: what it made, large, over how many kills and at what rate.
	 */
	private static class PeriodTile extends JPanel
	{
		private final JLabel net = new JLabel();
		private final JLabel kills = new JLabel();
		private final JLabel rate = new JLabel();

		PeriodTile(String title)
		{
			setLayout(new GridLayout(0, 1));
			setBackground(CARD);
			setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
			JLabel heading = new JLabel(title);
			heading.setFont(FontManager.getRunescapeSmallFont());
			heading.setForeground(UiFormat.MUTED_TEXT);
			net.setFont(FontManager.getRunescapeFont());
			for (JLabel label : new JLabel[]{kills, rate})
			{
				label.setFont(FontManager.getRunescapeSmallFont());
				label.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			}
			add(heading);
			add(net);
			add(kills);
			add(rate);
		}

		void set(HomeView.Period period, String when)
		{
			UiFormat.setText(net, UiFormat.gp(period.getNet()));
			UiFormat.setForeground(net, UiFormat.profitColor(period.getNet()));
			UiFormat.setToolTip(net, UiFormat.tooltip("Net profit of the " + number(period.getTrips())
				+ (period.getTrips() == 1 ? " trip" : " trips") + " tracked " + when + ", any boss: " + UiFormat.fullGp(period.getNet()) + "."));
			UiFormat.setText(kills, number(period.getKills()) + (period.getKills() == 1 ? " kill" : " kills"));
			UiFormat.setToolTip(kills, UiFormat.tooltip("Kills, raids and delves on those trips."));
			UiFormat.setText(rate, UiFormat.gp(period.gpPerHour()) + "/hr");
			UiFormat.setForeground(rate, UiFormat.profitColor(period.gpPerHour()));
			UiFormat.setToolTip(rate, UiFormat.tooltip(UiFormat.fullGp(period.gpPerHour()) + " net per hour of fighting ("
				+ hours(period.getActiveMs()) + ")."));
		}
	}

	/**
	 * Room for an item's icon, kept whether or not it has loaded, with a green dot on it for a trip in progress.
	 */
	static class IconBox extends JLabel
	{
		private final int width;
		private final int height;
		private boolean live;
		private int shownItem;

		IconBox(int width, int height)
		{
			this.width = width;
			this.height = height;
		}

		void set(ItemIcons icons, int itemId, int quantity)
		{
			if (itemId == shownItem)
			{
				return;
			}
			shownItem = itemId;
			setIcon(null);
			if (icons != null && itemId > 0)
			{
				icons.load(itemId, quantity, image ->
				{
					if (shownItem == itemId)
					{
						setIcon(new ImageIcon(image.getWidth() == width ? image : ImageUtil.resizeImage(image, width, height)));
					}
				});
			}
		}

		@Override
		public Dimension getPreferredSize()
		{
			return new Dimension(width, height);
		}

		@Override
		public Dimension getMinimumSize()
		{
			return getPreferredSize();
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			super.paintComponent(g);
			if (live)
			{
				Graphics2D g2 = (Graphics2D) g.create();
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setColor(ColorScheme.PROGRESS_COMPLETE_COLOR);
				g2.fillOval(getWidth() - 9, 1, 7, 7);
				g2.dispose();
			}
		}
	}

	/**
	 * One line of a list, as the cards draw theirs: the boss's icon, its name over a quieter line of detail, and
	 * its figure on the right; under the top bosses, a bar for how it compares with the first.
	 */
	private static class IconRow extends JPanel
	{
		/**
		 * @param value the figure on the right; null for none
		 * @param share how long the bar under the line is, from 0 to 1; negative for no bar
		 * @param click what a click does; null for a line that isn't a link
		 */
		IconRow(ItemIcons icons, int itemId, String name, String detail, String value, Color valueColor, double share,
			String tooltip, Runnable click)
		{
			super(new BorderLayout(5, 0));
			setBackground(CARD);
			setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
			setAlignmentX(LEFT_ALIGNMENT);
			IconBox icon = new IconBox(ICON_W, ICON_H);
			icon.set(icons, itemId, 1);
			JLabel nameLabel = new JLabel(name);
			nameLabel.setFont(FontManager.getRunescapeFont());
			nameLabel.setForeground(Color.WHITE);
			// No figure of its own: nothing beside the name
			JLabel valueLabel = new JLabel(value == null ? "" : value);
			valueLabel.setFont(FontManager.getRunescapeFont());
			valueLabel.setForeground(valueColor);
			JLabel detailLabel = new JLabel(detail);
			detailLabel.setFont(FontManager.getRunescapeSmallFont());
			detailLabel.setForeground(UiFormat.MUTED_TEXT);
			JPanel top = new JPanel(new BorderLayout(6, 0));
			top.setOpaque(false);
			top.add(nameLabel, BorderLayout.CENTER);
			top.add(valueLabel, BorderLayout.EAST);
			JPanel text = new JPanel(new BorderLayout());
			text.setOpaque(false);
			text.add(top, BorderLayout.NORTH);
			text.add(detailLabel, BorderLayout.CENTER);
			if (share >= 0)
			{
				text.add(new ShareBar(share, valueColor), BorderLayout.SOUTH);
			}
			add(icon, BorderLayout.WEST);
			add(text, BorderLayout.CENTER);

			String help = tooltip == null ? null : UiFormat.tooltip(tooltip);
			MouseAdapter mouse = new MouseAdapter()
			{
				@Override
				public void mousePressed(MouseEvent e)
				{
					if (click != null && e.getButton() == MouseEvent.BUTTON1)
					{
						click.run();
					}
				}

				@Override
				public void mouseEntered(MouseEvent e)
				{
					if (click != null)
					{
						setBackground(ColorScheme.DARK_GRAY_HOVER_COLOR);
					}
				}

				@Override
				public void mouseExited(MouseEvent e)
				{
					setBackground(CARD);
				}
			};
			// Each part has the tooltip, so each takes the mouse itself: the same listener on all of them
			for (JComponent part : new JComponent[]{this, icon, nameLabel, valueLabel, detailLabel})
			{
				part.setToolTipText(help);
				part.addMouseListener(mouse);
				if (click != null)
				{
					part.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
				}
			}
		}

		@Override
		public Dimension getMaximumSize()
		{
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}

	/**
	 * A thin bar under a boss's line: its profit (or loss) against the largest in the list.
	 */
	private static class ShareBar extends JComponent
	{
		private final double share;
		private final Color color;

		ShareBar(double share, Color color)
		{
			this.share = Math.max(0, Math.min(1, share));
			this.color = color;
		}

		@Override
		public Dimension getPreferredSize()
		{
			return new Dimension(0, 5);
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			g.setColor(ColorScheme.DARK_GRAY_COLOR);
			g.fillRect(0, 2, getWidth(), 3);
			g.setColor(color);
			g.fillRect(0, 2, (int) Math.round(getWidth() * share), 3);
		}
	}

	/**
	 * @param title the card's heading; null for none
	 */
	private static JPanel card(String title)
	{
		JPanel card = new JPanel()
		{
			@Override
			public Dimension getMaximumSize()
			{
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
		card.setBackground(CARD);
		card.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
		card.setAlignmentX(LEFT_ALIGNMENT);
		if (title != null)
		{
			JLabel heading = heading(title);
			heading.setBorder(BorderFactory.createEmptyBorder(0, 0, 3, 0));
			card.add(heading);
		}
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
