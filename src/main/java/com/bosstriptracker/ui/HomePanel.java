package com.bosstriptracker.ui;

import com.bosstriptracker.view.AllTimePvm;
import com.bosstriptracker.view.BossOption;
import com.bosstriptracker.view.CardShape;
import com.bosstriptracker.view.HomeView;
import com.bosstriptracker.view.PanelOnEntry;
import com.bosstriptracker.view.PanelState;
import com.bosstriptracker.view.Wrapped;
import com.bosstriptracker.view.WrappedPeriod;
import com.bosstriptracker.view.WrappedSection;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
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
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButton;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.plaf.basic.BasicButtonUI;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.util.ImageUtil;


/**
 * The Home page: the account across every boss, laid out like the all-time card. The share card buttons first, then
 * the totals, the profit goal, this year, week and month, the all-time card's own lists (bosses by loot and by kills,
 * the most valuable drops, highlights, pets), the luckiest and driest boss, the newest trips, and every boss's icon
 * to jump to it. Figures that only cover what this plugin tracked are marked with an asterisk.
 */
class HomePanel extends JPanel
{
	private static final String NOT_READ = "-";
	/**
	 * Marks a figure that covers tracked trips only; explained once at the foot of the page.
	 */
	static final String TRACKED = "*";
	/**
	 * An item icon as the game draws it, the smaller one beside a list's line, and the bosses' and pets' own, six
	 * to a row at sidebar width (all the same shape).
	 */
	private static final int BIG_W = 36;
	private static final int BIG_H = 32;
	private static final int ICON_W = 27;
	private static final int ICON_H = 24;
	private static final int GRID_W = 30;
	private static final int GRID_H = 27;
	private static final int GRID_COLUMNS = 6;
	private static final Color CARD = ColorScheme.DARKER_GRAY_COLOR;
	private static final Color OPENS = ColorScheme.PROGRESS_COMPLETE_COLOR;
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

	private final ItemIcons icons;
	private final PanelActions actions;
	private final BiConsumer<String, String> onShowTrip;
	private final Consumer<String> onShowBoss;
	private final JLabel status = new JLabel();
	private final JPanel content = column();
	private final IconBox headerIcon = new IconBox(BIG_W, BIG_H);
	private final JLabel playerName = new ClippedLabel();
	private final JLabel trackedNote = new JLabel();
	private final StatCell time = figure("PvM time" + TRACKED);
	private final StatCell trips = figure("Trips" + TRACKED);
	private final StatCell deaths = figure("Deaths" + TRACKED);
	private final StatCell net = figure("Net profit" + TRACKED);
	private final StatCell bossKills = figure("Boss kills");
	private final StatCell allLoot = figure("All loot");
	private final ProfitGoalCard profitGoalCard;
	private final JPanel yearCard = card(null);
	private final JLabel yearTitle = heading("This year");
	private final StatCell yearNet = figure("Net profit" + TRACKED);
	private final StatCell yearKills = figure("Kills");
	private final StatCell yearLoot = figure("All loot");
	private final StatCell yearTime = figure("PvM time" + TRACKED);
	private final StatCell yearTrips = figure("Trips" + TRACKED);
	private final StatCell yearDeaths = figure("Deaths" + TRACKED);
	private final PeriodTile week = new PeriodTile("This week" + TRACKED);
	private final PeriodTile month = new PeriodTile("This month" + TRACKED);
	private final JPanel lootCard = card("Top bosses by loot");
	private final JPanel lootRows = column();
	private final JPanel killedCard = card("Most killed");
	private final JPanel killedRows = column();
	private final JPanel bestCard = card("Best drops");
	private final JPanel bestRows = column();
	private final JPanel dropsCard = card(null);
	private final JPanel dropRows = column();
	private final JPanel dropTiles = new JPanel(new GridLayout(0, DropTiles.COLUMNS, 3, 3));
	private final JLabel dropsLayout = new JLabel();
	private final JPanel highlightsCard = card("Highlights");
	private final JPanel highlightRows = column();
	private final JPanel luckCard = card("Luck on uniques");
	private final JPanel luckRows = column();
	private final JPanel petsCard = card(null);
	private final JLabel petsTitle = heading("Pets");
	private final JPanel petGrid = new JPanel(new GridLayout(0, GRID_COLUMNS, 3, 3));
	private final JPanel recentCard = card("Recent trips" + TRACKED);
	private final JPanel recentRows = column();
	private final JPanel bossGrid = new JPanel(new GridLayout(0, GRID_COLUMNS, 3, 3));
	private final JLabel entryNote = new JLabel();
	private final JLabel trackedFoot = new JLabel();
	private final JLabel recordsFoot = new JLabel("The rest: RuneLite's all-time records");
	private final JButton wrappedYear = new CardButton();
	private final JButton wrappedMonth = new CardButton();
	private final JButton wrappedAllTime = new CardButton();
	private final JButton wrappedCustomise = new CardButton();
	/**
	 * What the lists were last built from: rebuilding them loses a hovered tooltip.
	 */
	private HomeView shown;
	private List<BossOption> shownBosses;
	private Set<String> shownOff;
	private boolean shownEnabled;
	private List<BossOption> bosses = Collections.emptyList();
	/**
	 * The month the month button makes a card of; null for the current one.
	 */
	private YearMonth chosenMonth;
	private List<YearMonth> months = Collections.emptyList();
	private boolean shownTiles;

	/**
	 * @param icons      where icons come from; null to draw none
	 * @param onShowTrip shows a finished trip (boss id, trip id) in its boss's History tab
	 * @param onShowBoss shows a boss (id) on its Lifetime tab
	 */
	HomePanel(ItemIcons icons, PanelActions actions, Runnable onSetProfitGoal, BiConsumer<String, String> onShowTrip,
		Consumer<String> onShowBoss)
	{
		this.icons = icons;
		this.actions = actions;
		this.onShowTrip = onShowTrip;
		this.onShowBoss = onShowBoss;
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
		content.add(yearCard());
		content.add(spacer());

		JPanel periods = new JPanel(new GridLayout(1, 2, 4, 0))
		{
			@Override
			public Dimension getMaximumSize()
			{
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		periods.setOpaque(false);
		periods.setAlignmentX(LEFT_ALIGNMENT);
		periods.add(week);
		periods.add(month);
		content.add(periods);

		addSection(lootCard, lootRows);
		addSection(killedCard, killedRows);
		addSection(bestCard, bestRows);
		dropsCard.add(dropsHeader());
		addSection(dropsCard, dropRows);
		dropTiles.setOpaque(false);
		dropTiles.setAlignmentX(LEFT_ALIGNMENT);
		dropsCard.add(dropTiles);
		addSection(highlightsCard, highlightRows);
		addSection(luckCard, luckRows);
		petsCard.add(petsTitle);
		petsTitle.setBorder(BorderFactory.createEmptyBorder(0, 0, 3, 0));
		petGrid.setOpaque(false);
		petGrid.setAlignmentX(LEFT_ALIGNMENT);
		addSection(petsCard, petGrid);
		addSection(recentCard, recentRows);
		content.add(spacer());
		content.add(bossesCard());

		for (JLabel foot : new JLabel[]{trackedFoot, recordsFoot})
		{
			foot.setFont(FontManager.getRunescapeSmallFont());
			foot.setForeground(UiFormat.MUTED_TEXT);
			foot.setAlignmentX(LEFT_ALIGNMENT);
			foot.setToolTipText(UiFormat.tooltip("Figures marked " + TRACKED + " come from the trips this plugin tracked: only the time"
				+ " it has been installed and running while you bossed. Boss kills, All loot, the lists of bosses, drops and"
				+ " pets and the luck lines come from RuneLite's own Loot Tracker and Chat Commands records, which go back"
				+ " further, cover every client and take in bosses this plugin doesn't track. Loot is at today's prices."));
			content.add(foot);
		}
		trackedFoot.setBorder(BorderFactory.createEmptyBorder(5, 3, 0, 0));
		recordsFoot.setBorder(BorderFactory.createEmptyBorder(0, 3, 0, 0));
	}

	private void addSection(JPanel card, JPanel rows)
	{
		// The gap goes with the card: see show()
		JPanel gap = spacer();
		card.putClientProperty("gap", gap);
		card.add(rows);
		content.add(gap);
		content.add(card);
	}

	/**
	 * Shows or hides a section together with the gap above it.
	 */
	private static void show(JPanel card, boolean visible)
	{
		card.setVisible(visible);
		Object gap = card.getClientProperty("gap");
		if (gap instanceof JComponent)
		{
			((JComponent) gap).setVisible(visible);
		}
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
		JPanel buttons = new JPanel(new GridLayout(2, 2, 4, 4))
		{
			@Override
			public Dimension getMaximumSize()
			{
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		buttons.setOpaque(false);
		buttons.setAlignmentX(LEFT_ALIGNMENT);
		wrappedAllTime.setText("All-time PvM");
		wrappedCustomise.setText("Customise...");
		wrappedYear.addActionListener(e -> actions.shareWrapped(true));
		wrappedMonth.addActionListener(e ->
		{
			if (chosenMonth == null)
			{
				actions.shareWrapped(false);
			}
			else
			{
				actions.shareWrappedMonth(chosenMonth);
			}
		});
		wrappedMonth.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (e.isPopupTrigger() || e.getButton() == MouseEvent.BUTTON3)
				{
					monthMenu().show(wrappedMonth, e.getX(), e.getY());
				}
			}
		});
		wrappedAllTime.addActionListener(e -> actions.shareAllTime());
		wrappedCustomise.addActionListener(e -> customiseWrapped());
		wrappedAllTime.setToolTipText(UiFormat.tooltip("Every boss on one card from what RuneLite itself has saved, so it works"
			+ " before you've tracked a trip: your kill counts, the loot the Loot Tracker has, your most valuable drops, best times"
			+ " and pets. Loot only: RuneLite keeps no supplies, time or deaths. Saved to your screenshots folder, in"
			+ " Boss Trip Tracker/Wrapped, and copied to the clipboard."));
		wrappedCustomise.setToolTipText(UiFormat.tooltip("Choose the shape of the Wrapped and all-time cards and what goes on them."));
		for (JButton button : new JButton[]{wrappedYear, wrappedMonth, wrappedAllTime, wrappedCustomise})
		{
			buttons.add(button);
		}
		card.add(buttons);
		return card;
	}

	/**
	 * A button in the panel's own colours, whatever the look and feel draws buttons as: a dark tile with a thin
	 * outline that lightens under the mouse.
	 */
	private static class CardButton extends JButton
	{
		CardButton()
		{
			setFont(FontManager.getRunescapeSmallFont());
			setForeground(Color.WHITE);
			setBackground(ColorScheme.DARK_GRAY_COLOR);
			setOpaque(true);
			setFocusPainted(false);
			setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
				BorderFactory.createEmptyBorder(4, 2, 4, 2)));
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			addMouseListener(new MouseAdapter()
			{
				@Override
				public void mouseEntered(MouseEvent e)
				{
					setBackground(ColorScheme.DARKER_GRAY_HOVER_COLOR);
					setForeground(ColorScheme.BRAND_ORANGE);
				}

				@Override
				public void mouseExited(MouseEvent e)
				{
					setBackground(ColorScheme.DARK_GRAY_COLOR);
					setForeground(Color.WHITE);
				}
			});
		}

		@Override
		public void updateUI()
		{
			// Never the look and feel's own button, which is light on some systems
			setUI(new BasicButtonUI());
		}
	}

	/**
	 * The account's totals, set off by the orange bar the cards begin with.
	 */
	private JPanel header()
	{
		JPanel header = new JPanel(new BorderLayout(0, 5))
		{
			@Override
			public Dimension getMaximumSize()
			{
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		header.setBackground(CARD);
		header.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 3, 0, 0, ColorScheme.BRAND_ORANGE),
			BorderFactory.createEmptyBorder(5, 6, 6, 6)));
		header.setAlignmentX(LEFT_ALIGNMENT);
		playerName.setFont(FontManager.getRunescapeBoldFont());
		playerName.setForeground(Color.WHITE);
		trackedNote.setFont(FontManager.getRunescapeSmallFont());
		trackedNote.setForeground(UiFormat.MUTED_TEXT);
		JPanel names = new JPanel(new GridLayout(2, 1));
		names.setOpaque(false);
		names.add(playerName);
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
	 * This calendar year: what the tracked trips made, and the kills and loot with RuneLite's records added.
	 */
	private JPanel yearCard()
	{
		yearTitle.setBorder(BorderFactory.createEmptyBorder(0, 0, 3, 0));
		yearCard.add(yearTitle);
		JPanel grid = new JPanel(new GridLayout(2, 3, 4, 4));
		grid.setOpaque(false);
		grid.setAlignmentX(LEFT_ALIGNMENT);
		for (StatCell cell : new StatCell[]{yearNet, yearKills, yearLoot, yearTime, yearTrips, yearDeaths})
		{
			grid.add(cell);
		}
		yearCard.add(grid);
		return yearCard;
	}

	/**
	 * Every boss's icon, ticked when it opens the panel on entry: a click switches that.
	 */
	private JPanel bossesCard()
	{
		JPanel card = card("Bosses");
		bossGrid.setOpaque(false);
		bossGrid.setAlignmentX(LEFT_ALIGNMENT);
		card.add(bossGrid);
		entryNote.setFont(FontManager.getRunescapeSmallFont());
		entryNote.setForeground(UiFormat.MUTED_TEXT);
		entryNote.setIcon(new CheckIcon());
		entryNote.setIconTextGap(4);
		entryNote.setToolTipText(UiFormat.tooltip("A boss with the green tick opens this panel on its Trip tab when you enter its"
			+ " area. The others are still tracked: the panel is just left as it was. Click a boss to switch it."));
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
		months = home == null || home.getMonths() == null ? Collections.emptyList() : home.getMonths();
		UiFormat.setText(wrappedMonth, monthButton(chosenMonth, YearMonth.from(today)));
		String wrappedHelp = "Every boss's tracked trips in the %s on one card: time, profit, your most profitable boss and"
			+ " trip, most valuable drop, uniques. Saved to your screenshots folder, in Boss Trip Tracker/Wrapped, and copied to"
			+ " the clipboard.";
		UiFormat.setToolTip(wrappedYear, UiFormat.tooltip(String.format(Locale.ROOT, wrappedHelp, "year")));
		UiFormat.setToolTip(wrappedMonth, UiFormat.tooltip(String.format(Locale.ROOT, wrappedHelp, "month")
			+ " Right-click to pick another month."));
		if (home == null)
		{
			revalidate();
			repaint();
			return;
		}

		UiFormat.setText(playerName, state.getPlayerName() == null || state.getPlayerName().isEmpty() ? "Your PvM" : state.getPlayerName());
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
			+ ", at today's prices, before supplies and other costs. It forgets a boss a year after its last drop.");
		UiFormat.setText(trackedNote, home.getTrackedSince() == null ? "Nothing tracked yet"
			: "Tracked since " + UiFormat.date(home.getTrackedSince()));
		UiFormat.setText(trackedFoot, trackedFoot(home.getTrackedSince()));

		profitGoalCard.setGoal(state.getProfitGoal());
		updateYear(home.getYear());
		week.set(home.getWeek(), "since Monday");
		month.set(home.getMonth(), "this calendar month");

		if (!home.equals(shown))
		{
			shown = home;
			AllTimePvm allTime = home.getAllTime();
			AllTimePvm.Boss most = allTime == null ? null : AllTimePvmRenderer.headerBoss(allTime);
			// The boss killed most stands for the account, as on the all-time card
			if (most != null)
			{
				headerIcon.set(icons, most.getIconItemId(), most.getIconSpriteId(), 1);
			}
			else
			{
				boolean none = home.getTrackedBosses().isEmpty();
				headerIcon.set(icons, none ? BossOption.home().getIconItemId() : home.getTrackedBosses().values().iterator().next().getIconItemId(),
					none ? BossOption.HOME_SPRITE : 0, 1);
			}
			updateLoot(home);
			updateKilled(home);
			updateBest(home);
			updateDrops(home);
			updateHighlights(home);
			updateLuck(home);
			updatePets(home);
			updateRecent(home);
		}
		else if (actions.dropsAsTiles() != shownTiles)
		{
			updateDrops(home);
		}
		boolean enabled = actions.openPanelOnEntry();
		Set<String> off = actions.panelOnEntryOff();
		if (!bosses.equals(shownBosses) || !off.equals(shownOff) || enabled != shownEnabled)
		{
			shownBosses = bosses;
			shownOff = off;
			shownEnabled = enabled;
			updateGrid(enabled, off);
		}
		UiFormat.setText(entryNote, entryNote(enabled, off, bosses));
		revalidate();
		repaint();
	}

	/**
	 * "* Tracked trips only (since 30 Sep 2026)": what the asterisk on a figure means.
	 */
	static String trackedFoot(Long trackedSince)
	{
		return TRACKED + " Tracked trips only" + (trackedSince == null ? "" : " (since " + UiFormat.date(trackedSince) + ")");
	}

	private void updateYear(HomeView.Year year)
	{
		HomeView.Period tracked = year.getTracked();
		boolean records = year.getAllLoot() != null && year.getAllKills() != null;
		UiFormat.setText(yearTitle, "This year · " + year.getYear());
		yearNet.setValue(UiFormat.gp(tracked.getNet()), UiFormat.profitColor(tracked.getNet()), UiFormat.fullGp(tracked.getNet()));
		yearNet.help("Net profit of the trips tracked this year, any boss: " + UiFormat.gp(tracked.gpPerHour()) + " an hour of fighting.");
		// With RuneLite's records placed in the year, the kills and loot take them in; without, tracked trips alone
		yearKills.setCaption(records ? "Kills" : "Kills" + TRACKED);
		yearKills.setValue(number(records ? year.getAllKills() : tracked.getKills()));
		yearKills.help(records ? "Kills, raids and delves this year: " + number(tracked.getKills()) + " on tracked trips, and those of"
			+ " RuneLite's Loot Tracker records that began and ended inside the year (as on the year's Wrapped card)."
			: "Kills, raids and delves on the trips tracked this year.");
		yearLoot.setCaption(records ? "All loot" : "GP/hr" + TRACKED);
		if (records)
		{
			yearLoot.setValue(UiFormat.gp(year.getAllLoot()), UiFormat.profitColor(year.getAllLoot()), UiFormat.fullGp(year.getAllLoot()));
			yearLoot.help("Loot this year before costs: tracked trips, and RuneLite's Loot Tracker records that began and ended inside"
				+ " the year at today's prices (as on the year's Wrapped card). A record that began earlier adds nothing.");
		}
		else
		{
			yearLoot.setValue(UiFormat.gp(tracked.gpPerHour()), UiFormat.profitColor(tracked.gpPerHour()), UiFormat.fullGp(tracked.gpPerHour()));
			yearLoot.help("Net profit per hour of fighting on the trips tracked this year. The year's loot with RuneLite's records"
				+ " added shows here once the year has ten tracked trips and you're logged in.");
		}
		yearTime.setValue(hoursShort(tracked.getActiveMs()), ColorScheme.LIGHT_GRAY_COLOR, UiFormat.duration(tracked.getActiveMs()));
		yearTrips.setValue(number(tracked.getTrips()));
		yearDeaths.setValue(number(year.getDeaths()));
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

	/**
	 * The all-time card's "Top bosses by loot": what RuneLite's Loot Tracker has, most first.
	 */
	private void updateLoot(HomeView home)
	{
		lootRows.removeAll();
		List<AllTimePvm.Boss> top = home.getAllTime() == null ? Collections.emptyList() : home.getAllTime().getTopLoot();
		show(lootCard, !top.isEmpty());
		long most = 1;
		for (AllTimePvm.Boss boss : top)
		{
			most = Math.max(most, boss.getLoot());
		}
		for (AllTimePvm.Boss boss : top)
		{
			lootRows.add(new IconRow(bossIcon(boss), boss.getName(), true, lootDetail(boss), UiFormat.gp(boss.getLoot()),
				UiFormat.profitColor(boss.getLoot()), boss.getLoot() / (double) most, bossHelp(home, boss), bossClick(home, boss.getName())));
		}
	}

	/**
	 * "4,342 kills · 10K a kill", as the all-time card says it.
	 */
	static String lootDetail(AllTimePvm.Boss boss)
	{
		return number(boss.kills()) + (boss.kills() == 1 ? " kill" : " kills") + " · " + UiFormat.gp(boss.lootPerKill()) + " a kill";
	}

	private static String bossHelp(HomeView home, AllTimePvm.Boss boss)
	{
		String help = boss.getName() + ": " + number(boss.kills()) + (boss.kills() == 1 ? " kill" : " kills") + " all-time";
		if (boss.getLootKills() > 0)
		{
			help += ". RuneLite's Loot Tracker has the loot of " + (AllTimePvmRenderer.partial(boss) ? "only " : "")
				+ number(boss.getLootKills()) + " of them: " + UiFormat.fullGp(boss.getLoot()) + " at today's prices, before costs";
		}
		if (boss.getPersonalBest() != null)
		{
			help += ". Best time " + AllTimePvmRenderer.time(boss.getPersonalBest());
		}
		HomeView.BossLine tracked = home.getTrackedBosses().get(boss.getName());
		if (tracked != null)
		{
			help += ".\nTracked here" + TRACKED + ": " + number(tracked.getTrips()) + (tracked.getTrips() == 1 ? " trip" : " trips") + ", "
				+ tracked.getWords().count(tracked.getKills()) + ", net " + UiFormat.gp(tracked.getNet()) + " (" + UiFormat.gp(tracked.gpPerHour())
				+ " an hour)";
		}
		return help + (home.getBossIds().containsKey(boss.getName()) ? ".\nClick to show this boss." : ".\nNot a boss this plugin tracks.");
	}

	private Runnable bossClick(HomeView home, String bossName)
	{
		String id = home.getBossIds().get(bossName);
		return id == null ? null : () -> onShowBoss.accept(id);
	}

	private IconBox bossIcon(AllTimePvm.Boss boss)
	{
		IconBox icon = new IconBox(ICON_W, ICON_H);
		icon.set(icons, boss.getIconItemId(), boss.getIconSpriteId(), 1);
		return icon;
	}

	private IconBox itemIcon(int itemId)
	{
		IconBox icon = new IconBox(ICON_W, ICON_H);
		icon.set(icons, itemId, 0, 1);
		return icon;
	}

	/**
	 * The all-time card's "Most killed": the game's own kill counts, with the best time where one is saved.
	 */
	private void updateKilled(HomeView home)
	{
		killedRows.removeAll();
		List<AllTimePvm.Boss> top = home.getAllTime() == null ? Collections.emptyList() : home.getAllTime().getMostKilled();
		show(killedCard, !top.isEmpty());
		for (AllTimePvm.Boss boss : top)
		{
			killedRows.add(new IconRow(bossIcon(boss), boss.getName(), true,
				boss.getPersonalBest() == null ? "No best time saved" : "PB " + AllTimePvmRenderer.time(boss.getPersonalBest()),
				number(boss.kills()), ColorScheme.LIGHT_GRAY_COLOR, -1, bossHelp(home, boss), bossClick(home, boss.getName())));
		}
	}

	/**
	 * The drops card's heading, with a link at its end that switches between the list and the tiles.
	 */
	private JPanel dropsHeader()
	{
		JPanel header = new JPanel(new BorderLayout(4, 0))
		{
			@Override
			public Dimension getMaximumSize()
			{
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		header.setOpaque(false);
		header.setAlignmentX(LEFT_ALIGNMENT);
		header.setBorder(BorderFactory.createEmptyBorder(0, 0, 3, 0));
		header.add(heading("Most valuable drops"), BorderLayout.CENTER);
		dropsLayout.setFont(FontManager.getRunescapeSmallFont());
		dropsLayout.setForeground(ColorScheme.BRAND_ORANGE);
		dropsLayout.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		dropsLayout.setToolTipText(UiFormat.tooltip("Show the drops as a list or as tiles, here and on the Wrapped and all-time cards."));
		dropsLayout.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (e.getButton() == MouseEvent.BUTTON1)
				{
					actions.setDropsAsTiles(!actions.dropsAsTiles());
					if (shown != null)
					{
						updateDrops(shown);
						revalidate();
						repaint();
					}
				}
			}
		});
		header.add(dropsLayout, BorderLayout.EAST);
		return header;
	}

	/**
	 * The drop of the month, of the year and of all-time, as the cards close with them.
	 */
	private void updateBest(HomeView home)
	{
		bestRows.removeAll();
		addBest(home, "Drop of the month", home.getDropOfMonth(), "this calendar month");
		addBest(home, "Drop of the year", home.getDropOfYear(), "this calendar year");
		AllTimePvm.DropLine ever = home.getAllTime() == null ? null : home.getAllTime().getTopDrop();
		if (ever != null)
		{
			String name = ever.getItemName() == null ? "Item" : ever.getItemName();
			addHighlight(bestRows, AllTimePvmRenderer.TOP_DROP_CAPTION, UiFormat.gp(ever.getPriceEach()), UiFormat.profitColor(ever.getPriceEach()),
				itemIcon(ever.getItemId()), name, AllTimePvmRenderer.topDropDetail(ever),
				name + ": the drop worth most apiece today among everything RuneLite's Loot Tracker has recorded for you, "
					+ UiFormat.fullGp(ever.getPriceEach()) + ". From " + ever.getBossName() + ".", bossClick(home, ever.getBossName()));
		}
		show(bestCard, bestRows.getComponentCount() > 0);
	}

	private void addBest(HomeView home, String caption, Wrapped.DropLine drop, String when)
	{
		if (drop == null)
		{
			return;
		}
		String name = drop.getItemName() == null ? "Item" : drop.getItemName();
		addHighlight(bestRows, caption, UiFormat.gp(drop.getValue()), UiFormat.profitColor(drop.getValue()), itemIcon(drop.getItemId()),
			name, bestDetail(drop),
			name + ": your most valuable single drop " + when + ", " + UiFormat.fullGp(drop.getValue())
				+ (drop.getAt() != null ? " at the GE price when it dropped, on a tracked trip."
				: " at today's price. RuneLite's Loot Tracker recorded it outside this plugin's tracked trips, so there is no date."),
			drop.getBossName() == null ? null : bossClick(home, drop.getBossName()));
	}

	/**
	 * "Maggot King · KC 1,043 · 7 Dec"; the boss alone for a drop RuneLite's Loot Tracker has no date for.
	 */
	static String bestDetail(Wrapped.DropLine drop)
	{
		return (drop.getBossName() == null ? "" : drop.getBossName())
			+ (drop.getKillCount() != null ? " · KC " + number(drop.getKillCount()) : "")
			+ (drop.getAt() != null ? " · " + DAY.format(Instant.ofEpochMilli(drop.getAt()).atZone(ZoneId.systemDefault())) : "");
	}

	/**
	 * The all-time card's "Most valuable drops": by what all of an item came to, at today's prices; as a list or as
	 * tiles.
	 */
	private void updateDrops(HomeView home)
	{
		dropRows.removeAll();
		dropTiles.removeAll();
		List<AllTimePvm.DropLine> drops = home.getAllTime() == null ? Collections.emptyList() : home.getAllTime().getBiggestDrops();
		show(dropsCard, !drops.isEmpty());
		boolean tiles = actions.dropsAsTiles();
		shownTiles = tiles;
		dropRows.setVisible(!tiles);
		dropTiles.setVisible(tiles);
		UiFormat.setText(dropsLayout, tiles ? "List" : "Tiles");
		for (AllTimePvm.DropLine drop : drops)
		{
			String name = drop.getItemName() == null ? "Item" : drop.getItemName();
			String help = name + (drop.getCount() > 1 ? " x" + number(drop.getCount()) + ", " + UiFormat.fullGp(drop.getPriceEach()) + " each" : "")
				+ ": " + UiFormat.fullGp(drop.total()) + " at today's prices. From " + drop.getBossName()
				+ ", by RuneLite's Loot Tracker.";
			if (tiles)
			{
				dropTiles.add(new DropTile(icons, drop.getItemId(), drop.getCount(), drop.total(), name, help, bossClick(home, drop.getBossName())));
			}
			else
			{
				dropRows.add(new IconRow(itemIcon(drop.getItemId()), name, true, dropDetail(drop), UiFormat.gp(drop.total()),
					UiFormat.profitColor(drop.total()), -1, help, bossClick(home, drop.getBossName())));
			}
		}
	}

	/**
	 * "x6 · 92M each · Maggot King", or the boss alone for a single drop.
	 */
	static String dropDetail(AllTimePvm.DropLine drop)
	{
		return (drop.getCount() > 1 ? "x" + number(drop.getCount()) + " · " + UiFormat.gp(drop.getPriceEach()) + " each · " : "")
			+ drop.getBossName();
	}

	/**
	 * The all-time card's highlights other than luck, which has its own card below.
	 */
	private void updateHighlights(HomeView home)
	{
		highlightRows.removeAll();
		if (home.getAllTime() != null)
		{
			for (AllTimePvm.Highlight line : home.getAllTime().getHighlights())
			{
				if (line.getKind() == AllTimePvm.Highlight.Kind.LUCKIEST || line.getKind() == AllTimePvm.Highlight.Kind.DRIEST)
				{
					continue;
				}
				IconBox icon = new IconBox(ICON_W, ICON_H);
				icon.set(icons, line.getIconItemId(), line.getIconSpriteId(), 1);
				String name = line.getName() == null ? "Item" : line.getName();
				String boss = line.getKind() == AllTimePvm.Highlight.Kind.MOST_OF_ONE ? line.getDetail() : line.getName();
				addHighlight(highlightRows, AllTimePvmRenderer.caption(line), AllTimePvmRenderer.value(line), AllTimePvmRenderer.color(line),
					icon, name, null, highlightHelp(line), boss == null ? null : bossClick(home, boss));
			}
		}
		show(highlightsCard, highlightRows.getComponentCount() > 0);
	}

	private static String highlightHelp(AllTimePvm.Highlight line)
	{
		switch (line.getKind())
		{
			case LOOT_PER_KILL:
				return line.getName() + " gave the most loot a kill, " + UiFormat.fullGp(line.getAmount()) + " at today's prices, among bosses"
					+ " RuneLite's Loot Tracker has at least " + AllTimePvm.MIN_RATED_KILLS + " kills of.";
			case MOST_OF_ONE:
				return "The drop worth 1M or more that you've had most often, by RuneLite's Loot Tracker: "
					+ number(line.getAmount()) + " of them" + (line.getDetail() == null ? "" : ", from " + line.getDetail()) + ".";
			default:
				return null;
		}
	}

	/**
	 * One highlight as the cards draw theirs: its caption in orange with the figure beside it, then what it is about.
	 */
	private void addHighlight(JPanel rows, String caption, String figure, Color color, IconBox icon, String name, String detail,
		String help, Runnable click)
	{
		JLabel label = new ClippedLabel();
		label.setText(caption);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(ColorScheme.BRAND_ORANGE);
		JLabel value = new JLabel(figure);
		value.setFont(FontManager.getRunescapeFont());
		value.setForeground(color);
		String tooltip = help == null ? null : UiFormat.tooltip(help);
		label.setToolTipText(tooltip);
		value.setToolTipText(tooltip);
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
		top.setBorder(BorderFactory.createEmptyBorder(rows.getComponentCount() == 0 ? 0 : 4, 0, 0, 0));
		top.add(label, BorderLayout.CENTER);
		top.add(value, BorderLayout.EAST);
		rows.add(top);
		rows.add(new IconRow(icon, name, true, detail, null, color, -1, help, click));
	}

	private void updateLuck(HomeView home)
	{
		luckRows.removeAll();
		show(luckCard, home.getLuckiest() != null || home.getDriest() != null);
		addLuck("Luckiest boss", home.getLuckiest(), "Top", UiFormat.PROFIT, "lucky or luckier");
		addLuck("Driest boss", home.getDriest(), "Driest", UiFormat.LOSS, "dry or drier");
	}

	private void addLuck(String caption, HomeView.Luck luck, String end, Color color, String than)
	{
		if (luck == null)
		{
			return;
		}
		addHighlight(luckRows, caption, share(end, luck), color, itemIcon(luck.getIconItemId()), luck.getBossName(), luckDetail(luck),
			luckHelp(luck, than), luck.getBossId() == null ? null : () -> onShowBoss.accept(luck.getBossId()));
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

	/**
	 * The all-time card's pets: the ones Chat Commands has saved from your Collection Log.
	 */
	private void updatePets(HomeView home)
	{
		petGrid.removeAll();
		List<Integer> pets = home.getAllTime() == null ? Collections.emptyList() : home.getAllTime().getPets();
		show(petsCard, !pets.isEmpty());
		UiFormat.setText(petsTitle, "Pets " + number(pets.size()));
		UiFormat.setToolTip(petsTitle, UiFormat.tooltip("The pets RuneLite's Chat Commands has saved from your Collection Log (open the"
			+ " log's pets page in game to bring it up to date)."));
		for (int pet : pets)
		{
			IconBox icon = new IconBox(GRID_W, GRID_H);
			icon.set(icons, pet, 0, 1);
			petGrid.add(icon);
		}
	}

	private void updateRecent(HomeView home)
	{
		recentRows.removeAll();
		show(recentCard, !home.getRecentTrips().isEmpty());
		for (HomeView.TripLine trip : home.getRecentTrips())
		{
			String day = DAY.format(Instant.ofEpochMilli(trip.getStartedAt()).atZone(ZoneId.systemDefault()));
			recentRows.add(new IconRow(itemIcon(trip.getIconItemId()), trip.getBossName(), false, day + " · " + tripDetail(trip),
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

	private void updateGrid(boolean enabled, Set<String> off)
	{
		bossGrid.removeAll();
		for (BossOption boss : bosses)
		{
			boolean opens = PanelOnEntry.opens(enabled, off, boss.getId());
			IconBox icon = new IconBox(GRID_W, GRID_H);
			icon.live = boss.isLive();
			icon.opens = opens;
			icon.set(icons, boss.getIconItemId(), 0, 1);
			icon.setToolTipText(UiFormat.tooltip(bossTip(boss, enabled, opens)));
			if (enabled)
			{
				icon.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			}
			icon.addMouseListener(new MouseAdapter()
			{
				@Override
				public void mousePressed(MouseEvent e)
				{
					// With the setting off no boss opens the panel: there is nothing to switch
					if (e.getButton() == MouseEvent.BUTTON1 && actions.openPanelOnEntry())
					{
						Set<String> changed = new TreeSet<>(actions.panelOnEntryOff());
						if (!changed.remove(boss.getId()))
						{
							changed.add(boss.getId());
						}
						setEntryOff(changed);
					}
				}
			});
			bossGrid.add(icon);
		}
	}

	/**
	 * What hovering a boss's icon says: its name, whether a trip is running, whether it opens the panel, and what a
	 * click does.
	 */
	static String bossTip(BossOption boss, boolean enabled, boolean opens)
	{
		return boss.getName() + (boss.isBeta() ? " (beta)" : "") + (boss.isLive() ? "\nTrip in progress." : "")
			+ "\n" + (opens ? "Opens this panel on its Trip tab when you enter its area.\nClick to stop it opening the panel."
			: enabled ? "Doesn't open this panel when you enter its area (still tracked).\nClick to have it open the panel."
			: "Doesn't open this panel on entry: \"Open panel on entry\" is off in the settings.");
	}

	/**
	 * The month button's months to pick from: this one, and every other with enough finished trips for a card.
	 */
	private JPopupMenu monthMenu()
	{
		JPopupMenu menu = new JPopupMenu();
		YearMonth current = YearMonth.now();
		ButtonGroup group = new ButtonGroup();
		JRadioButtonMenuItem now = new JRadioButtonMenuItem("This month (" + monthName(current, current) + ")", chosenMonth == null);
		now.addActionListener(e -> chooseMonth(null));
		group.add(now);
		menu.add(now);
		int others = 0;
		for (YearMonth month : months)
		{
			if (month.equals(current))
			{
				continue;
			}
			JRadioButtonMenuItem item = new JRadioButtonMenuItem(monthName(month, null), month.equals(chosenMonth));
			item.addActionListener(e -> chooseMonth(month));
			group.add(item);
			menu.add(item);
			others++;
		}
		if (others == 0)
		{
			JMenuItem none = new JMenuItem("No other month has " + WrappedPeriod.MIN_MONTH_TRIPS + " finished trips");
			none.setEnabled(false);
			menu.add(none);
		}
		return menu;
	}

	private void chooseMonth(YearMonth month)
	{
		chosenMonth = month;
		UiFormat.setText(wrappedMonth, monthButton(chosenMonth, YearMonth.now()));
	}

	/**
	 * What the month button reads: "December", or "November 2025" for a chosen month of another year.
	 */
	static String monthButton(YearMonth chosen, YearMonth current)
	{
		return monthName(chosen == null ? current : chosen, current);
	}

	/**
	 * @param current the month whose year needn't be said; null to always say the year
	 */
	private static String monthName(YearMonth month, YearMonth current)
	{
		String name = month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
		return current != null && current.getYear() == month.getYear() ? name : name + " " + month.getYear();
	}

	private void setEntryOff(Set<String> off)
	{
		actions.setPanelOnEntryOff(off);
		boolean enabled = actions.openPanelOnEntry();
		shownOff = off;
		shownEnabled = enabled;
		updateGrid(enabled, off);
		UiFormat.setText(entryNote, entryNote(enabled, off, bosses));
		bossGrid.revalidate();
		bossGrid.repaint();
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
	 * A stretch of days as one tile: what it made, over how many kills and at what rate.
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
	 * A label for text that may not fit (an item's name, a boss this plugin doesn't track): it asks for little
	 * room and is cut with an ellipsis where it runs out, as the cards cut theirs.
	 */
	static class ClippedLabel extends JLabel
	{
		private static final int ASKED = 20;

		@Override
		public Dimension getPreferredSize()
		{
			Dimension size = super.getPreferredSize();
			return new Dimension(Math.min(size.width, ASKED), size.height);
		}

		@Override
		public Dimension getMinimumSize()
		{
			return getPreferredSize();
		}
	}

	/**
	 * Room for an icon, kept whether or not it has loaded: an item's, or a hiscore sprite. On a boss's it can carry
	 * a green dot (a trip in progress) and a green tick (opens the panel on entry).
	 */
	static class IconBox extends JLabel
	{
		private final int width;
		private final int height;
		private boolean live;
		private boolean opens;
		private long shownKey = -1;

		IconBox(int width, int height)
		{
			this.width = width;
			this.height = height;
			setHorizontalAlignment(CENTER);
		}

		/**
		 * @param spriteId the hiscore sprite drawn in place of the item's icon when there is one; 0 for none
		 */
		void set(ItemIcons icons, int itemId, int spriteId, int quantity)
		{
			long key = spriteId > 0 ? -2L - spriteId : itemId;
			if (key == shownKey)
			{
				return;
			}
			shownKey = key;
			setIcon(null);
			if (icons == null)
			{
				return;
			}
			if (itemId > 0)
			{
				icons.load(itemId, quantity, image -> show(key, image, false));
			}
			if (spriteId > 0)
			{
				icons.loadSprite(spriteId, image -> show(key, image, true));
			}
		}

		private void show(long key, BufferedImage image, boolean sprite)
		{
			if (shownKey != key || image == null || image.getWidth() <= 0 || image.getHeight() <= 0)
			{
				return;
			}
			// A sprite that has arrived is never replaced by the item's icon loading after it
			if (!sprite && Boolean.TRUE.equals(getClientProperty("sprite")))
			{
				return;
			}
			putClientProperty("sprite", sprite);
			double scale = Math.min(1, Math.min(width / (double) image.getWidth(), height / (double) image.getHeight()));
			int w = Math.max(1, (int) Math.round(image.getWidth() * scale));
			int h = Math.max(1, (int) Math.round(image.getHeight() * scale));
			setIcon(new ImageIcon(w == image.getWidth() && h == image.getHeight() ? image : ImageUtil.resizeImage(image, w, h)));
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
			if (!live && !opens)
			{
				return;
			}
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			if (live)
			{
				g2.setColor(ColorScheme.PROGRESS_COMPLETE_COLOR);
				g2.fillOval(getWidth() - 9, 1, 7, 7);
			}
			if (opens)
			{
				CheckIcon.paint(g2, getWidth() - CheckIcon.SIZE - 1, getHeight() - CheckIcon.SIZE - 1);
			}
			g2.dispose();
		}
	}

	/**
	 * One of the most valuable drops as a tile: how many in the corner, the icon, what they came to and the item's
	 * name on up to two lines, cut where it still runs out (the tooltip has it whole).
	 */
	private static class DropTile extends JComponent
	{
		private static final int HEIGHT = 70;
		private final String count;
		private final String value;
		private final Color valueColor;
		private final String name;
		private transient BufferedImage image;

		DropTile(ItemIcons icons, int itemId, int count, long value, String name, String help, Runnable click)
		{
			this.count = count > 1 ? "x" + number(count) : null;
			this.value = UiFormat.gp(value);
			this.valueColor = UiFormat.profitColor(value);
			this.name = name;
			setToolTipText(UiFormat.tooltip(help));
			if (icons != null)
			{
				icons.load(itemId, 1, loaded ->
				{
					image = loaded;
					repaint();
				});
			}
			if (click != null)
			{
				setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
				addMouseListener(new MouseAdapter()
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

		@Override
		public Dimension getPreferredSize()
		{
			return new Dimension(0, HEIGHT);
		}

		@Override
		public Dimension getMinimumSize()
		{
			return getPreferredSize();
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			g.setColor(ColorScheme.DARK_GRAY_COLOR);
			g.fillRect(0, 0, getWidth(), getHeight());
			if (image != null && image.getWidth() > 0 && image.getHeight() > 0)
			{
				double scale = Math.min(1, Math.min(30.0 / image.getWidth(), 26.0 / image.getHeight()));
				int w = Math.max(1, (int) Math.round(image.getWidth() * scale));
				int h = Math.max(1, (int) Math.round(image.getHeight() * scale));
				g.drawImage(image, (getWidth() - w) / 2, 5 + (26 - h) / 2, w, h, null);
			}
			g.setFont(FontManager.getRunescapeSmallFont());
			if (count != null)
			{
				g.setColor(UiFormat.UNIQUE_BORDER);
				g.drawString(count, 3, 11);
			}
			FontMetrics small = g.getFontMetrics();
			String[] lines = DropTiles.wrap(small, name, getWidth() - 4);
			g.setColor(Color.WHITE);
			for (int line = 0; line < lines.length; line++)
			{
				g.drawString(lines[line], (getWidth() - small.stringWidth(lines[line])) / 2, 56 + line * 11);
			}
			g.setFont(FontManager.getRunescapeFont());
			g.setColor(valueColor);
			g.drawString(value, (getWidth() - g.getFontMetrics().stringWidth(value)) / 2, 45);
		}
	}

	/**
	 * The green tick of a boss that opens the panel on entry, with a dark edge so it reads on any icon.
	 */
	private static class CheckIcon implements Icon
	{
		static final int SIZE = 9;

		static void paint(Graphics2D g, int x, int y)
		{
			int[] xs = {x + 1, x + 3, x + 8};
			int[] ys = {y + 5, y + 7, y + 1};
			g.setStroke(new BasicStroke(3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.setColor(new Color(0, 0, 0, 200));
			g.drawPolyline(xs, ys, 3);
			g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.setColor(OPENS);
			g.drawPolyline(xs, ys, 3);
		}

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y)
		{
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			paint(g2, x, y);
			g2.dispose();
		}

		@Override
		public int getIconWidth()
		{
			return SIZE;
		}

		@Override
		public int getIconHeight()
		{
			return SIZE;
		}
	}

	/**
	 * One line of a list, as the cards draw theirs: an icon, a name over a quieter line of detail, and a figure on
	 * the right; under the top bosses, a bar for how each compares with the first.
	 */
	private static class IconRow extends JPanel
	{
		/**
		 * @param clip   whether the name and detail are cut where they run out (names that aren't this plugin's own)
		 * @param detail the quieter line under the name; null for none
		 * @param value  the figure on the right; null for none
		 * @param share  how long the bar under the line is, from 0 to 1; negative for no bar
		 * @param click  what a click does; null for a line that isn't a link
		 */
		IconRow(IconBox icon, String name, boolean clip, String detail, String value, Color valueColor, double share,
			String tooltip, Runnable click)
		{
			super(new BorderLayout(5, 0));
			setBackground(CARD);
			setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
			setAlignmentX(LEFT_ALIGNMENT);
			JLabel nameLabel = clip ? new ClippedLabel() : new JLabel();
			nameLabel.setText(name);
			nameLabel.setFont(FontManager.getRunescapeFont());
			nameLabel.setForeground(Color.WHITE);
			JLabel valueLabel = new JLabel(value == null ? "" : value);
			valueLabel.setFont(FontManager.getRunescapeFont());
			valueLabel.setForeground(valueColor);
			JLabel detailLabel = clip ? new ClippedLabel() : new JLabel();
			detailLabel.setText(detail == null ? "" : detail);
			detailLabel.setFont(FontManager.getRunescapeSmallFont());
			detailLabel.setForeground(UiFormat.MUTED_TEXT);
			JPanel top = new JPanel(new BorderLayout(6, 0));
			top.setOpaque(false);
			top.add(nameLabel, BorderLayout.CENTER);
			top.add(valueLabel, BorderLayout.EAST);
			JPanel text = new JPanel(new BorderLayout());
			text.setOpaque(false);
			text.add(top, detail == null ? BorderLayout.CENTER : BorderLayout.NORTH);
			if (detail != null)
			{
				text.add(detailLabel, BorderLayout.CENTER);
			}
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
	 * A thin bar under a boss's line: its loot against the largest in the list.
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
		JLabel shapeHeading = new JLabel("Shape and drops");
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
		JCheckBox tiles = new JCheckBox("Most valuable drops as tiles, on the cards and on Home", actions.dropsAsTiles());
		tiles.setAlignmentX(LEFT_ALIGNMENT);
		list.add(tiles);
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
		if (tiles.isSelected() != actions.dropsAsTiles())
		{
			actions.setDropsAsTiles(tiles.isSelected());
			if (shown != null)
			{
				updateDrops(shown);
				revalidate();
				repaint();
			}
		}
	}
}
