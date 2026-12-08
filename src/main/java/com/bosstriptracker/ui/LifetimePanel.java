package com.bosstriptracker.ui;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.model.TripMath;
import com.bosstriptracker.view.CardShape;
import com.bosstriptracker.view.DrynessView;
import com.bosstriptracker.view.GreenLogView;
import com.bosstriptracker.view.InsightsView;
import com.bosstriptracker.view.ItemView;
import com.bosstriptracker.view.LifetimeView;
import com.bosstriptracker.view.LootCategory;
import com.bosstriptracker.view.OnRateView;
import com.bosstriptracker.view.Setups;
import com.bosstriptracker.view.SuppliesPlan;
import com.bosstriptracker.view.PolishView;
import com.bosstriptracker.view.SupplyCategory;
import com.bosstriptracker.view.TripTags;
import com.bosstriptracker.view.Words;
import com.bosstriptracker.view.WrappedPeriod;
import com.bosstriptracker.view.Wrapped;
import com.bosstriptracker.view.WrappedSection;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
import javax.swing.SwingConstants;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * The Lifetime tab: totals, then what they're made of (all loot and supplies), then drop chances, the boss's own
 * cards (eggs, polish results) and the data buttons.
 */
class LifetimePanel extends JPanel
{
	/**
	 * Tracked loot rather than all-time (RuneLite's Loot Tracker record, when there is one); saved in the settings.
	 */
	private boolean trackedLoot;
	private static final String TRACKED_LOOT_KEY = "lifetime.loot.tracked";

	private final ItemManager itemManager;
	private final SectionStates sectionStates;
	private final StatCell trips = new StatCell("Trips", false);
	private final StatCell kills = new StatCell("Kills", false);
	private final StatCell time = new StatCell("Time", false);
	private final StatCell averageKill = new StatCell("Avg kill", false);
	private final StatCell loot = new StatCell("Loot", false);
	private final StatCell costs = new StatCell("Costs", false);
	private final StatCell net = new StatCell("Net", true);
	private final StatCell gpPerHour = new StatCell("GP/hr", true);
	private final StatCell deaths = new StatCell("Deaths", false);
	private final JLabel details = new JLabel();
	private final JLabel todayValue = new JLabel();
	private final JLabel trackedNote = new JLabel();
	private final JPanel lootHolder = holder();
	private final JPanel suppliesHolder = holder();
	private final JLabel trackedSwitch = switchLabel("Tracked");
	private final JLabel allTimeSwitch = switchLabel("All-time");
	private final JPanel lootSwitch = new JPanel(new GridLayout(1, 2, 4, 0));
	private final DropChancesCard dropChances;
	private final InfoCard eggCard = new InfoCard("Eggs popped");
	private final InfoCard polishCard = new InfoCard("Polish results");
	private final InfoCard onRateCard = new InfoCard("GP/hr on rate");
	private final InfoCard setupsCard = new InfoCard("Setups");
	private final InfoCard plannerCard = new InfoCard("Supplies planner");
	private List<Object> shownPlan;
	/**
	 * The kills the planner is asked about; 0 plans for a typical trip.
	 */
	private int plannerKills;
	private List<Setups.Row> shownSetups;
	private final InfoCard recordsCard = new InfoCard("Records");
	private final InfoCard deathsCard = new InfoCard("Cost of dying");
	private final InfoCard greenLogCard = new InfoCard("Cost of the log");
	private final JLabel monthTitle = title("By month");
	private final MonthTrendChart monthChart = new MonthTrendChart();
	private final JButton wrappedYear = new JButton();
	private final JButton wrappedMonth = new JButton();
	private final JButton wrappedAllTime = new JButton("All-time PvM");
	private final JButton wrappedCustomise = new JButton("Customise...");
	private final PanelActions actions;
	private final Consumer<String> onShowTrip;
	private final TagFilter tagFilter;
	/**
	 * Asks how many kills to plan supplies for; empty goes back to a typical trip.
	 */
	private void promptPlannerKills(Words words, int current)
	{
		Object answer = JOptionPane.showInputDialog(this, "Plan supplies for how many " + words.units() + "?\n"
			+ "Leave empty for a typical trip.", "Supplies planner", JOptionPane.PLAIN_MESSAGE, null, null, String.valueOf(current));
		if (answer == null)
		{
			return;
		}
		Integer kills = parsePlannerKills(answer.toString());
		if (kills == null)
		{
			JOptionPane.showMessageDialog(this, "Enter a number from 1 to 9,999, or leave it empty.", "Supplies planner",
				JOptionPane.WARNING_MESSAGE);
			return;
		}
		plannerKills = kills;
		if (view != null)
		{
			updateInsights(view, words);
		}
	}

	/**
	 * @return the kills, 0 for a typical trip, or null if the text is neither
	 */
	static Integer parsePlannerKills(String text)
	{
		String digits = text.trim().replace(",", "");
		if (digits.isEmpty())
		{
			return 0;
		}
		try
		{
			int kills = Integer.parseInt(digits);
			return kills < 1 || kills > 9_999 ? null : kills;
		}
		catch (NumberFormatException e)
		{
			return null;
		}
	}

	private InsightsView shownInsights;
	private OnRateView shownOnRate;
	private List<Object> shownLog;
	/**
	 * Saved with the collapsed sections: whether the log forecast counts the pet and the page's other slots.
	 */
	private static final String FORECAST_WHOLE_LOG = "lifetime.logForecastWhole";
	private final JButton exportCsvButton = new JButton("Export CSV");
	private final JButton exportJsonButton = new JButton("Export JSON");
	private final JButton importJsonButton = new JButton("Import JSON");
	private final JButton clearButton = new JButton("Clear all");

	private LifetimeView view;
	private BossDefinition boss;
	/**
	 * What the item grids were last built from, so they're only rebuilt (losing hovered tooltips) on a change.
	 */
	private List<Object> shownLoot;
	private List<Object> shownSupplies;

	/**
	 * @param onShowTrip shows a finished trip in the History tab
	 */
	LifetimePanel(ItemManager itemManager, SectionStates sectionStates, PanelActions actions, Runnable onClear,
		Consumer<String> onShowTrip)
	{
		this.actions = actions;
		this.onShowTrip = onShowTrip;
		this.itemManager = itemManager;
		this.sectionStates = sectionStates;
		this.trackedLoot = sectionStates.isOpen(TRACKED_LOOT_KEY, false);
		this.dropChances = new DropChancesCard(itemManager, sectionStates);
		this.tagFilter = new TagFilter(actions::selectTag);
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		add(tagFilter);

		JPanel card = new JPanel(new BorderLayout(0, 3));
		card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		card.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
		card.setAlignmentX(LEFT_ALIGNMENT);

		JPanel grid = new JPanel(new GridLayout(3, 3, 4, 3));
		grid.setOpaque(false);
		for (StatCell cell : new StatCell[]{trips, kills, time, loot, costs, net, gpPerHour, averageKill, deaths})
		{
			grid.add(cell);
		}

		JPanel footer = new JPanel(new GridLayout(0, 1, 0, 0));
		footer.setOpaque(false);
		for (JLabel label : new JLabel[]{trackedNote, details, todayValue})
		{
			label.setFont(FontManager.getRunescapeSmallFont());
			label.setForeground(UiFormat.MUTED_TEXT);
			footer.add(label);
		}

		card.add(grid, BorderLayout.CENTER);
		card.add(footer, BorderLayout.SOUTH);
		add(card);

		JPanel wrapped = new JPanel(new GridLayout(2, 2, 4, 4));
		wrapped.setOpaque(false);
		wrapped.setAlignmentX(LEFT_ALIGNMENT);
		wrapped.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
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
		add(wrapped);

		add(title("Drop chances"));
		dropChances.setAlignmentX(LEFT_ALIGNMENT);
		add(dropChances);

		lootSwitch.setOpaque(false);
		lootSwitch.add(trackedSwitch);
		lootSwitch.add(allTimeSwitch);
		trackedSwitch.addMouseListener(selectLoot(true));
		allTimeSwitch.addMouseListener(selectLoot(false));
		add(lootHolder);
		add(suppliesHolder);

		for (InfoCard infoCard : new InfoCard[]{eggCard, polishCard})
		{
			add(spacer());
			add(infoCard);
		}

		for (InfoCard infoCard : new InfoCard[]{onRateCard, setupsCard, plannerCard, recordsCard, deathsCard, greenLogCard})
		{
			add(spacer());
			add(infoCard);
		}
		monthTitle.setToolTipText(UiFormat.tooltip("Each month's net profit per kill (top, green or red) and supply cost per"
			+ " kill (bottom, orange), from finished trips. Hover a month for its figures."));
		add(monthTitle);
		monthChart.setAlignmentX(LEFT_ALIGNMENT);
		add(monthChart);

		add(title("Data"));
		JPanel buttons = new JPanel(new GridLayout(0, 2, 4, 4));
		buttons.setOpaque(false);
		buttons.setAlignmentX(LEFT_ALIGNMENT);
		exportCsvButton.addActionListener(e -> actions.exportCsv());
		exportJsonButton.addActionListener(e -> actions.exportJson());
		importJsonButton.addActionListener(e -> actions.importJson());
		clearButton.setForeground(UiFormat.LOSS);
		clearButton.addActionListener(e -> onClear.run());
		for (JButton button : new JButton[]{exportCsvButton, exportJsonButton, importJsonButton, clearButton})
		{
			button.setFocusPainted(false);
			button.setFont(FontManager.getRunescapeSmallFont());
			button.setMargin(new Insets(2, 2, 2, 2));
			buttons.add(button);
		}
		add(buttons);
	}

	/**
	 * Developer mode only: switches for the diagnostic log, which are hidden from the plugin's settings.
	 */
	void addDeveloperTools(boolean diagnosticMode, boolean logEverywhere, Consumer<Boolean> setDiagnosticMode,
		Consumer<Boolean> setLogEverywhere)
	{
		add(title("Developer"));
		JCheckBox diagnostic = developerSwitch("Diagnostic mode", diagnosticMode,
			"Append boss related game events to diagnostic.log in this plugin's data folder. Other players' names are"
				+ " replaced with PLAYER1, PLAYER2 and so on.", setDiagnosticMode);
		JCheckBox everywhere = developerSwitch("Log everywhere", logEverywhere,
			"With diagnostic mode on, record everywhere instead of only around tracked bosses. The log grows quickly;"
				+ " turn it off after the run.", setLogEverywhere);
		add(diagnostic);
		add(everywhere);
		revalidate();
	}

	private static JCheckBox developerSwitch(String text, boolean selected, String tooltip, Consumer<Boolean> onChange)
	{
		JCheckBox box = new JCheckBox(text, selected);
		box.setFont(FontManager.getRunescapeSmallFont());
		box.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		box.setOpaque(false);
		box.setFocusPainted(false);
		box.setAlignmentX(LEFT_ALIGNMENT);
		box.setToolTipText(UiFormat.tooltip(tooltip));
		box.addActionListener(e -> onChange.accept(box.isSelected()));
		return box;
	}

	private static JPanel holder()
	{
		JPanel holder = new JPanel();
		holder.setLayout(new BoxLayout(holder, BoxLayout.Y_AXIS));
		holder.setOpaque(false);
		holder.setAlignmentX(LEFT_ALIGNMENT);
		return holder;
	}

	private static JLabel title(String text)
	{
		JLabel title = new JLabel(text);
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		title.setBorder(BorderFactory.createEmptyBorder(6, 0, 2, 0));
		title.setAlignmentX(LEFT_ALIGNMENT);
		return title;
	}

	private static JPanel spacer()
	{
		JPanel spacer = new JPanel();
		spacer.setOpaque(false);
		spacer.setAlignmentX(LEFT_ALIGNMENT);
		spacer.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
		return spacer;
	}

	private static JLabel switchLabel(String text)
	{
		JLabel label = new JLabel(text, SwingConstants.CENTER);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		return label;
	}

	private MouseAdapter selectLoot(boolean tracked)
	{
		return new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				trackedLoot = tracked;
				sectionStates.setOpen(TRACKED_LOOT_KEY, tracked);
				shownLoot = null;
				updateLoot();
				revalidate();
				repaint();
			}
		};
	}

	void update(LifetimeView view, boolean readOnly, BossDefinition boss, List<TripTags.Count> tags, String tag)
	{
		if (view == null)
		{
			setVisible(false);
			return;
		}
		setVisible(true);
		tagFilter.update(tags, tag);
		this.view = view;
		this.boss = boss;

		String area = boss.getAreaNoun();
		Words words = Words.of(boss);
		kills.setCaption(words.unitsTitle());
		averageKill.setCaption("Avg " + words.getUnit());
		eggCard.setVisible(!boss.getEggPetRates().isEmpty());
		polishCard.setVisible(!boss.getTarnishedItems().isEmpty());

		trips.setValue(String.valueOf(view.getTrips()));
		kills.setValue(String.valueOf(view.getKills()));
		time.setValue(UiFormat.duration(view.getActiveMs()), ColorScheme.LIGHT_GRAY_COLOR,
			"Time spent in the " + area + " across all trips (idle time left out).");
		averageKill.setValue(UiFormat.killTime(view.getAverageKillMs()));
		loot.setValue(UiFormat.gp(view.getLootValue()), ColorScheme.LIGHT_GRAY_COLOR,
			UiFormat.fullGp(view.getLootValue()) + " at recorded prices");

		long totalCosts = view.getSupplyCost() + view.getDroppedCost() + view.getDeathCost();
		costs.setValue(UiFormat.gp(totalCosts), ColorScheme.LIGHT_GRAY_COLOR, "<html>Supplies: " + UiFormat.fullGp(view.getSupplyCost())
			+ "<br>Dropped: " + UiFormat.fullGp(view.getDroppedCost())
			+ "<br>Deaths: " + UiFormat.fullGp(view.getDeathCost()) + "</html>");
		net.setValue(UiFormat.gp(view.getNetProfit()), UiFormat.profitColor(view.getNetProfit()), UiFormat.fullGp(view.getNetProfit()));
		long rate = TripMath.gpPerHour(view.getNetProfit(), view.getActiveMs());
		gpPerHour.setValue(UiFormat.gp(rate), UiFormat.profitColor(rate), UiFormat.fullGp(rate) + " per hour in the " + area);
		deaths.setValue(String.valueOf(view.getDeaths()));

		trackedNote.setText(trackedSince(view));
		trackedNote.setToolTipText(UiFormat.tooltip(trackedHelp(view, "These totals")));

		String pets = view.getPets() > 0 ? "Pets " + view.getPets() : "";
		details.setText(view.getChoiceSummary().isEmpty() ? pets
			: view.getChoiceSummary() + (pets.isEmpty() ? "" : " · " + pets));

		Long today = view.getLootValueToday();
		todayValue.setVisible(today != null);
		if (today != null)
		{
			todayValue.setText("Loot at today's prices: " + UiFormat.gp(today));
			todayValue.setToolTipText(UiFormat.fullGp(today));
		}

		updateLoot();
		updateSupplies();
		dropChances.update(view.getDryness(), boss);
		updateEggs(view.getDryness());
		updatePolish(view.getPolish());
		updateInsights(view, words);

		exportCsvButton.setEnabled(view.getTrips() > 0);
		exportJsonButton.setEnabled(view.getTrips() > 0);
		importJsonButton.setEnabled(!readOnly);
		clearButton.setEnabled(!readOnly && view.getTrips() > 0);
		revalidate();
		repaint();
	}

	/**
	 * All loot: RuneLite's Loot Tracker record at today's prices, or the loot of every tracked trip at the prices
	 * recorded then. Net profit stays on tracked trips (the totals above), as costs are only known for those.
	 */
	private void updateLoot()
	{
		boolean hasAllTime = view.getAllTimeLoot() != null;
		boolean allTime = hasAllTime && !trackedLoot;
		style(trackedSwitch, !allTime);
		style(allTimeSwitch, allTime);
		allTimeSwitch.setVisible(hasAllTime);
		allTimeSwitch.setToolTipText(UiFormat.tooltip("Everything RuneLite's Loot Tracker has recorded for this boss"
			+ (view.getAllTimeSince() > 0 ? " since " + UiFormat.date(view.getAllTimeSince()) : "")
			+ ", at today's prices (it doesn't keep prices)."));
		trackedSwitch.setToolTipText(UiFormat.tooltip("Loot of every trip this plugin tracked, at the prices recorded then."));

		List<ItemView> items = allTime ? view.getAllTimeLoot() : view.getLoot();
		List<LootCategory> categories = allTime ? view.getAllTimeLootCategories() : view.getLootCategories();
		List<Object> key = new ArrayList<>(items);
		key.add(allTime);
		key.add(categories);
		key.add(view.getKills());
		if (key.equals(shownLoot))
		{
			return;
		}
		shownLoot = key;

		String killsName = boss.getLuckKillsName();
		List<SectionStat> stats = new ArrayList<>();
		if (allTime)
		{
			DrynessView.AllTime record = view.getDryness().getAllTime();
			int recordKills = record == null ? 0 : record.getLootKills();
			long value = view.getAllTimeLootValue();
			stats.add(SectionStat.of("Total GP", UiFormat.gp(value),
				UiFormat.fullGp(value) + " at today's prices: everything in RuneLite's Loot Tracker record."));
			stats.add(SectionStat.of("GP/" + Words.of(boss).unitTitle(), UiFormat.gp(recordKills > 0 ? value / recordKills : 0),
				"Total GP divided by the " + String.format(Locale.ROOT, "%,d", recordKills) + " " + killsName
					+ " in the record."));
			if (view.getAllTimeSince() > 0)
			{
				stats.add(SectionStat.of("Since", UiFormat.date(view.getAllTimeSince()),
					"When RuneLite's Loot Tracker started recording this boss on this account."));
			}
		}
		else
		{
			long value = view.getLootValue();
			stats.add(SectionStat.of("Total GP", UiFormat.gp(value),
				UiFormat.fullGp(value) + " at the prices recorded when each drop came in."));
			stats.add(SectionStat.of("GP/" + Words.of(boss).unitTitle(), UiFormat.gp(view.getKills() > 0 ? value / view.getKills() : 0),
				"Total GP divided by the " + Words.of(boss).count(view.getKills()) + " tracked."));
		}
		stats.addAll(TripDetails.categoryStats(categories));

		lootHolder.removeAll();
		lootHolder.add(section(new ItemSection(itemManager, sectionStates, "lifetime.loot", true, "All loot", items,
			allTime ? "Nothing in the record yet" : "No loot tracked yet", stats, lootSwitch)));
	}

	/**
	 * Every tracked trip's supplies and items left behind. RuneLite doesn't record supplies anywhere, so these only
	 * go back to when the plugin started tracking.
	 */
	private void updateSupplies()
	{
		List<Object> key = new ArrayList<>(view.getSupplies());
		key.add(view.getSupplyCategories());
		key.addAll(view.getDropped());
		if (key.equals(shownSupplies))
		{
			return;
		}
		shownSupplies = key;

		List<SectionStat> stats = new ArrayList<>();
		stats.add(trackedStat(view));
		stats.add(SectionStat.of("Total GP", UiFormat.gp(view.getSupplyCost()),
			"Everything used up across the trips this plugin tracked (RuneLite doesn't record supplies, so there's no"
				+ " all-time count). Dropped items and death costs are counted separately under Costs."));
		for (SupplyCategory category : view.getSupplyCategories())
		{
			stats.add(SectionStat.of(category.getName(), UiFormat.gp(category.getValue()), TripDetails.categoryHelp(category.getName())));
		}
		suppliesHolder.removeAll();
		suppliesHolder.add(section(new ItemSection(itemManager, sectionStates, "lifetime.supplies", true, "All supplies",
			view.getSupplies(), "No supplies tracked yet", stats)));
		if (!view.getDropped().isEmpty())
		{
			List<SectionStat> droppedStats = Arrays.asList(trackedStat(view), SectionStat.of("Total GP",
				UiFormat.gp(view.getDroppedCost()), "Items dropped and left behind across all trips, at GE price."));
			suppliesHolder.add(section(new ItemSection(itemManager, sectionStates, "lifetime.dropped", true, "All dropped",
				view.getDropped(), null, droppedStats)));
		}
	}

	/**
	 * "Tracked since 27 Sep 2026 (KC 2,565)": this plugin only knows the kills since it was installed.
	 */
	private static String trackedSince(LifetimeView view)
	{
		if (view.getTrackedSince() <= 0)
		{
			return "Nothing tracked yet";
		}
		Integer firstKc = view.getDryness().getFirstTrackedKc();
		return "Tracked since " + UiFormat.date(view.getTrackedSince())
			+ (firstKc != null ? String.format(Locale.ROOT, " (KC %,d)", firstKc) : "");
	}

	private static String trackedHelp(LifetimeView view, String what)
	{
		Integer firstKc = view.getDryness().getFirstTrackedKc();
		String units = view.getDryness().getWords().units();
		return what + " only count " + units + " this plugin recorded after it was installed"
			+ (view.getTrackedSince() > 0 ? ", starting " + UiFormat.date(view.getTrackedSince())
			+ (firstKc != null ? String.format(Locale.ROOT, " at KC %,d", firstKc) : "") : "")
			+ ". Earlier " + units + " aren't included.";
	}

	/**
	 * The same note as a section stat, for the cards that only have tracked trips (supplies, dropped items).
	 */
	private static SectionStat trackedStat(LifetimeView view)
	{
		Integer firstKc = view.getDryness().getFirstTrackedKc();
		String value = view.getTrackedSince() <= 0 ? "-" : firstKc != null ? String.format(Locale.ROOT, "KC %,d", firstKc)
			: UiFormat.date(view.getTrackedSince());
		return SectionStat.of("From", value, trackedHelp(view, "These"));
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

	/**
	 * The Wrapped buttons' labels follow the calendar; the cards under the item grids are only rebuilt on a change
	 * (rebuilding loses their hover).
	 */
	private void updateInsights(LifetimeView view, Words words)
	{
		LocalDate today = LocalDate.now();
		UiFormat.setText(wrappedYear, WrappedPeriod.yearFor(today).title());
		UiFormat.setText(wrappedMonth, WrappedPeriod.monthFor(today).getFrom().getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH));
		String wrappedHelp = "Every boss's tracked trips in the %s on one card: time, profit, your most profitable boss and"
			+ " trip, most valuable drop, uniques. Saved to your screenshots folder, in Boss Trip Tracker/Wrapped, and copied to"
			+ " the clipboard.";
		UiFormat.setToolTip(wrappedYear, UiFormat.tooltip(String.format(Locale.ROOT, wrappedHelp, "year")));
		UiFormat.setToolTip(wrappedMonth, UiFormat.tooltip(String.format(Locale.ROOT, wrappedHelp, "month")));

		InsightsView insights = view.getInsights();
		GreenLogView greenLog = GreenLogView.of(view);
		greenLogCard.setVisible(greenLog != null && view.getTrips() > 0);
		boolean wholeLog = sectionStates.isOpen(FORECAST_WHOLE_LOG, false);
		List<Object> logShown = Arrays.asList(greenLog, view.getLogForecast(), wholeLog, words);
		if (greenLog != null && !logShown.equals(shownLog))
		{
			shownLog = logShown;
			List<String[]> logRows = InsightRows.greenLog(greenLog, words);
			List<Runnable> logClicks = new ArrayList<>();
			if (view.getLogForecast() != null)
			{
				logRows.addAll(InsightRows.logForecast(view.getLogForecast(), wholeLog, words));
				for (int i = 0; i < logRows.size() - 1; i++)
				{
					logClicks.add(null);
				}
				// The last row switches between the uniques and the whole log; the panel is drawn again with the choice
				logClicks.add(() ->
				{
					sectionStates.setOpen(FORECAST_WHOLE_LOG, !wholeLog);
					updateInsights(view, words);
				});
			}
			greenLogCard.setRows(logRows, logClicks);
		}
		setupsCard.setVisible(!view.getSetups().isEmpty());
		if (!view.getSetups().equals(shownSetups))
		{
			shownSetups = view.getSetups();
			List<Runnable> setupClicks = new ArrayList<>();
			for (Setups.Row setup : shownSetups)
			{
				// Three rows a setup; a click on any of them shows only that setup's trips (its tag)
				Runnable click = setup.isNamed() ? () -> actions.selectTag(setup.getName()) : null;
				setupClicks.addAll(Arrays.asList(click, click, click));
			}
			setupsCard.setRows(InsightRows.setups(shownSetups, words,
				getFontMetrics(FontManager.getRunescapeSmallFont())::stringWidth), setupClicks);
		}
		SuppliesPlan plan = view.getSuppliesPlan();
		plannerCard.setVisible(plan != null && !plan.getLines().isEmpty());
		List<Object> planShown = Arrays.asList(plan, plannerKills, words);
		if (plan != null && !planShown.equals(shownPlan))
		{
			shownPlan = planShown;
			int kills = plannerKills > 0 ? plannerKills : plan.getTypicalKills();
			plannerCard.setRows(InsightRows.suppliesPlan(plan, kills, words,
				getFontMetrics(FontManager.getRunescapeSmallFont())::stringWidth),
				Collections.singletonList(() -> promptPlannerKills(words, kills)));
		}
		onRateCard.setVisible(view.getOnRate() != null && view.getTrips() > 0);
		if (view.getOnRate() != null && !view.getOnRate().equals(shownOnRate))
		{
			shownOnRate = view.getOnRate();
			onRateCard.setRows(InsightRows.onRate(shownOnRate, words));
		}
		if (insights == shownInsights)
		{
			return;
		}
		shownInsights = insights;
		List<Runnable> clicks = new ArrayList<>();
		for (InsightsView.Record record : insights.getRecords())
		{
			clicks.add(() -> onShowTrip.accept(record.getTripId()));
		}
		recordsCard.setRows(InsightRows.records(insights, words), clicks);
		deathsCard.setVisible(insights.getDeaths() != null);
		deathsCard.setRows(InsightRows.deaths(insights.getDeaths()));
		boolean charted = insights.getMonths().size() > 1;
		monthTitle.setVisible(charted);
		monthChart.setVisible(charted);
		monthChart.setMonths(insights.getMonths(), words);
	}

	private static ItemSection section(ItemSection section)
	{
		section.setAlignmentX(LEFT_ALIGNMENT);
		return section;
	}

	private static void style(JLabel label, boolean selected)
	{
		label.setForeground(selected ? Color.WHITE : UiFormat.MUTED_TEXT);
		label.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, selected ? ColorScheme.BRAND_ORANGE : ColorScheme.DARKER_GRAY_COLOR));
	}

	private void updateEggs(DrynessView dryness)
	{
		List<String[]> eggRows = new ArrayList<>();
		int popped = 0;
		for (DrynessView.EggTier tier : dryness.getEggTiers())
		{
			// Only tiers you've popped, to keep the card short
			if (tier.getPopped() == 0)
			{
				continue;
			}
			popped += tier.getPopped();
			eggRows.add(new String[]{tier.getName() + ": " + String.format(Locale.ROOT, "%,d", tier.getPopped())
				+ (tier.getPets() > 0 ? " · pets " + tier.getPets() : ""),
				"Popped, with a 1/" + Math.round(1 / tier.getPetRate()) + " pet chance each."});
		}
		eggRows.add(popped == 0 ? new String[]{"No eggs popped yet", null}
			: new String[]{"Egg pet chance: " + percent(dryness.getEggPetChance())
			+ (dryness.getPetsFromEggs() > 0 ? " · pets " + dryness.getPetsFromEggs() : ""),
			"Chance of at least one pet from all the eggs popped so far."});
		eggCard.setRows(eggRows);
	}

	private void updatePolish(List<PolishView> polish)
	{
		// The type on one line, then one line per result
		List<String> rows = new ArrayList<>();
		for (PolishView polished : polish)
		{
			rows.add(polished.getTarnishedName() + " (" + polished.getTotal() + ")");
			for (ItemView outcome : polished.getOutcomes())
			{
				rows.add("  " + outcome.getName() + " x" + outcome.getQuantity());
			}
		}
		if (rows.isEmpty())
		{
			rows.add("Nothing polished yet");
		}
		polishCard.setLines(rows);
	}

	private static String percent(double chance)
	{
		double pct = chance * 100;
		return String.format(Locale.ROOT, pct < 1 ? "%.2f%%" : "%.1f%%", pct);
	}
}
