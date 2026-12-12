package com.bosstriptracker.ui;

import com.bosstriptracker.Texts;
import java.util.List;
import com.bosstriptracker.boss.*;
import com.bosstriptracker.model.*;
import com.bosstriptracker.view.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.function.*;
import javax.swing.*;
import net.runelite.client.game.*;
import net.runelite.client.ui.*;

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
	private final StatCell time = new StatCell("PvM time", false);
	private final StatCell averageKill = new StatCell("Avg kill", false);
	private final StatCell loot = new StatCell("Loot", false);
	private final StatCell costs = new StatCell("Costs", false);
	private final StatCell net = new StatCell("Net profit", true);
	private final StatCell gpPerHour = new StatCell("Net GP/hr", true);
	private final StatCell deaths = new StatCell("Deaths", false);
	private final JLabel details = new JLabel();
	private final JLabel trackedNote = new JLabel();
	private final JLabel allTimeNote = new JLabel();
	private final JPanel lootHolder = UiFormat.column();
	private final JPanel suppliesHolder = UiFormat.column();
	private final JLabel trackedSwitch = switchLabel("Tracked");
	private final JLabel allTimeSwitch = switchLabel("All-time");
	private final JPanel lootSwitch = UiFormat.transparent(new GridLayout(1, 2, 4, 0));
	private final DropChancesCard dropChances;
	private final InfoCard eggCard = new InfoCard("Eggs popped");
	private final InfoCard polishCard = new InfoCard("Polish results");
	private final InfoCard recordsCard = new InfoCard("Records");
	private final InfoCard deathsCard = new InfoCard("Cost of dying");
	private final PanelActions actions;
	private final Consumer<String> onShowTrip;
	private InsightsView shownInsights;
	private final JButton exportCsvButton = new JButton("Export CSV...");
	private final JButton clearButton = new JButton("Clear all...");

	private LifetimeView view;
	private BossDefinition boss;
	/**
	 * What the item grids were last built from, so they're only rebuilt (losing hovered tooltips) on a change.
	 */
	private List<Object> shownLoot;
	private List<Object> shownSupplies;

	/**
	 * @param onShowTrip  shows a finished trip in the History tab
	 * @param onShowSetup shows History with only one setup's trips (its tag)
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
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		JPanel card = UiFormat.card(new JPanel(new BorderLayout(0, 3)));

		JPanel grid = UiFormat.transparent(new GridLayout(3, 3, 4, 3));
		for (StatCell cell : new StatCell[]{trips, kills, time, loot, costs, net, gpPerHour, averageKill, deaths})
		{
			grid.add(cell);
		}

		JPanel footer = UiFormat.transparent(new GridLayout(0, 1, 0, 0));
		for (JLabel label : new JLabel[]{trackedNote, allTimeNote, details})
		{
			footer.add(UiFormat.small(label, UiFormat.MUTED_TEXT));
		}

		card.add(grid, BorderLayout.CENTER);
		card.add(footer, BorderLayout.SOUTH);
		add(card);

		add(title("Drop chances"));
		dropChances.setAlignmentX(LEFT_ALIGNMENT);
		add(dropChances);

		lootSwitch.add(trackedSwitch);
		lootSwitch.add(allTimeSwitch);
		trackedSwitch.addMouseListener(selectLoot(true));
		allTimeSwitch.addMouseListener(selectLoot(false));
		add(lootHolder);
		add(suppliesHolder);

		for (InfoCard infoCard : new InfoCard[]{eggCard, polishCard, recordsCard, deathsCard})
		{
			add(UiFormat.spacer(2));
			add(infoCard);
		}

		add(title("Data"));
		JPanel buttons = UiFormat.transparent(new GridLayout(0, 2, 4, 4));
		buttons.setAlignmentX(LEFT_ALIGNMENT);
		exportCsvButton.addActionListener(e -> actions.exportCsv());
		clearButton.setForeground(UiFormat.LOSS);
		clearButton.addActionListener(e -> onClear.run());
		for (JButton button : new JButton[]{exportCsvButton, clearButton})
		{
			button.setFocusPainted(false);
			button.setFont(FontManager.getRunescapeSmallFont());
			button.setMargin(new Insets(2, 2, 2, 2));
			buttons.add(button);
		}
		add(buttons);
	}

	private static JLabel title(String text)
	{
		JLabel title = UiFormat.heading(text);
		title.setBorder(BorderFactory.createEmptyBorder(6, 0, 2, 0));
		return title;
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

	void update(LifetimeView view, boolean readOnly, BossDefinition boss)
	{
		if (view == null)
		{
			setVisible(false);
			return;
		}
		setVisible(true);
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
		time.setValue(UiFormat.hoursShort(view.getActiveMs()), ColorScheme.LIGHT_GRAY_COLOR,
			"Time spent in the " + area + " across all trips (idle time left out).");
		averageKill.setValue(UiFormat.killTime(view.getAverageKillMs()));
		loot.setValue(UiFormat.gp(view.getLootValue()), ColorScheme.LIGHT_GRAY_COLOR,
			UiFormat.fullGp(view.getLootValue()) + " at recorded prices");

		long totalCosts = view.getSupplyCost() + view.getDroppedCost() + view.getDeathCost();
		costs.setValue(UiFormat.gp(totalCosts), ColorScheme.LIGHT_GRAY_COLOR,
			UiFormat.costsHelp(view.getSupplyCost(), view.getDroppedCost(), view.getDeathCost()));
		net.setValue(UiFormat.gp(view.getNetProfit()), UiFormat.profitColor(view.getNetProfit()), UiFormat.fullGp(view.getNetProfit()));
		long rate = TripMath.gpPerHour(view.getNetProfit(), view.getActiveMs());
		gpPerHour.setValue(UiFormat.gp(rate), UiFormat.profitColor(rate), UiFormat.fullGp(rate) + " per hour in the " + area);
		deaths.setValue(String.valueOf(view.getDeaths()));

		trackedNote.setText(trackedSince(view));
		trackedNote.setToolTipText(UiFormat.tooltip(trackedHelp(view, "These totals")));

		String allTime = allTime(view);
		allTimeNote.setVisible(allTime != null);
		if (allTime != null)
		{
			allTimeNote.setText(allTime);
			allTimeNote.setToolTipText(UiFormat.tooltip(allTimeHelp(view, words)));
		}

		String pets = view.getPets() > 0 ? "Pets: " + view.getPets() : "";
		details.setText(view.getChoiceSummary().isEmpty() ? pets
			: view.getChoiceSummary() + (pets.isEmpty() ? "" : " · " + pets));


		updateLoot();
		updateSupplies();
		dropChances.update(view.getDryness(), boss);
		updateEggs(view.getDryness());
		updatePolish(view.getPolish());
		updateInsights(view, words);

		exportCsvButton.setEnabled(view.getTrips() > 0);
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
			stats.add(SectionStat.of("All loot", UiFormat.gp(value),
				UiFormat.fullGp(value) + " at today's prices: everything in RuneLite's Loot Tracker record."));
			stats.add(SectionStat.of("GP/" + Words.of(boss).getUnit(), UiFormat.gp(recordKills > 0 ? value / recordKills : 0),
				"All loot divided by the " + UiFormat.number(recordKills) + " " + killsName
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
			stats.add(SectionStat.of("Loot", UiFormat.gp(value),
				UiFormat.fullGp(value) + " at the prices recorded when each drop came in."));
			stats.add(SectionStat.of("GP/" + Words.of(boss).getUnit(), UiFormat.gp(view.getKills() > 0 ? value / view.getKills() : 0),
				"Loot divided by the " + Words.of(boss).count(view.getKills()) + " tracked."));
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
		stats.add(SectionStat.of("Supplies", UiFormat.gp(view.getSupplyCost()),
			Texts.get("LifetimePanel.1")));
		for (SupplyCategory category : view.getSupplyCategories())
		{
			stats.add(SectionStat.of(category.getName(), UiFormat.gp(category.getValue()), TripDetails.categoryHelp(category.getName())));
		}
		suppliesHolder.removeAll();
		suppliesHolder.add(section(new ItemSection(itemManager, sectionStates, "lifetime.supplies", true, "All supplies",
			view.getSupplies(), "No supplies tracked yet", stats)));
		if (!view.getDropped().isEmpty())
		{
			List<SectionStat> droppedStats = Arrays.asList(trackedStat(view), SectionStat.of("Dropped",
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
			+ (firstKc != null ? " (KC " + UiFormat.number(firstKc) + ")" : "");
	}

	/**
	 * "All-time: KC 2 · 1.24M loot": what RuneLite's own records have for the boss, which count every kill on the
	 * account, tracked here or not. Null when it has none.
	 */
	static String allTime(LifetimeView view)
	{
		DrynessView.AllTime record = view.getDryness().getAllTime();
		if (record == null || (record.getKillCount() == null && record.getLootKills() <= 0))
		{
			return null;
		}
		int kills = record.getKillCount() != null ? Math.max(record.getKillCount(), record.getLootKills()) : record.getLootKills();
		return "All-time: KC " + UiFormat.number(kills)
			+ (view.getAllTimeLoot() != null ? " · " + UiFormat.gp(view.getAllTimeLootValue()) + " loot" : "");
	}

	private static String allTimeHelp(LifetimeView view, Words words)
	{
		DrynessView.AllTime record = view.getDryness().getAllTime();
		return "From RuneLite's own records for this account, which count every " + words.getUnit() + Texts.get("LifetimePanel.2")
			+ (record.getKillCount() != null ? " (" + UiFormat.number(record.getKillCount()) + ", Chat Commands)" : "")
			+ " and the loot of " + UiFormat.number(record.getLootKills()) + " " + view.getDryness().getWords().units()
			+ " in the Loot Tracker at today's prices"
			+ (record.getCollectionLogReadAt() != null ? ", with your Collection Log page" : "")
			+ ". The totals above only count the trips this plugin tracked.";
	}

	private static String trackedHelp(LifetimeView view, String what)
	{
		Integer firstKc = view.getDryness().getFirstTrackedKc();
		String units = view.getDryness().getWords().units();
		return what + " only count " + units + " this plugin recorded after it was installed"
			+ (view.getTrackedSince() > 0 ? ", starting " + UiFormat.date(view.getTrackedSince())
			+ (firstKc != null ? " at KC " + UiFormat.number(firstKc) : "") : "")
			+ ". Earlier " + units + " aren't included.";
	}

	/**
	 * The same note as a section stat, for the cards that only have tracked trips (supplies, dropped items).
	 */
	private static SectionStat trackedStat(LifetimeView view)
	{
		Integer firstKc = view.getDryness().getFirstTrackedKc();
		String value = view.getTrackedSince() <= 0 ? "-" : firstKc != null ? "KC " + UiFormat.number(firstKc)
			: UiFormat.date(view.getTrackedSince());
		return SectionStat.of("From", value, trackedHelp(view, "These"));
	}

	/**
	 * The cards under the item grids are only rebuilt on a change (rebuilding loses their hover).
	 */
	private void updateInsights(LifetimeView view, Words words)
	{
		InsightsView insights = view.getInsights();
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
			eggRows.add(new String[]{tier.getName() + ": " + UiFormat.number(tier.getPopped())
				+ (tier.getPets() > 0 ? " · pets: " + tier.getPets() : ""),
				"Popped, with a 1/" + Math.round(1 / tier.getPetRate()) + " pet chance each."});
		}
		eggRows.add(popped == 0 ? new String[]{"No eggs popped yet", null}
			: new String[]{"Egg pet chance: " + DropChancesCard.percent(dryness.getEggPetChance())
			+ (dryness.getPetsFromEggs() > 0 ? " · pets: " + dryness.getPetsFromEggs() : ""),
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
}
