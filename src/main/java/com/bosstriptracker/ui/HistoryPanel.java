package com.bosstriptracker.ui;

import com.bosstriptracker.view.InsightsView;
import com.bosstriptracker.view.LifetimeView;
import com.bosstriptracker.view.PanelState;
import com.bosstriptracker.view.Words;
import com.bosstriptracker.view.TripTags;
import com.bosstriptracker.view.TripView;
import java.awt.Component;
import java.awt.Insets;
import java.awt.Rectangle;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * The History tab: the profit per trip chart and the trip count and net for the selected chip, then one card per
 * completed trip, newest first.
 */
class HistoryPanel extends JPanel
{
	private final ItemManager itemManager;
	private final SectionStates sectionStates;
	private final Consumer<TripView> onDelete;
	private final Consumer<TripView> onEditTags;
	private final TripCard.SplitMenu splitMenu;
	private final DeathRecapPanel.Actions recapActions;
	private final TagFilter tagFilter;
	private final Set<String> expandedTrips = new HashSet<>();
	private final KillChartsPanel killCharts = new KillChartsPanel(LocalDate::now);
	private final JLabel chartTitle = new JLabel();
	private final ProfitTrendChart chart = new ProfitTrendChart();
	private final JLabel monthTitle = new JLabel("By month");
	private final MonthTrendChart monthChart = new MonthTrendChart();
	private final JLabel count = new JLabel();
	private final JPanel cards = new JPanel();
	private final JButton showMore = new JButton();
	private List<TripView> shown;
	/**
	 * A trip to open and scroll to once its card exists.
	 */
	private String revealTrip;

	/**
	 * @param onEditTags asks for a trip's tags
	 * @param onSelectTag limits the trips shown to a tag; null for every trip
	 * @param splitMenu asks for a trip's split and teammates' drops
	 */
	HistoryPanel(ItemManager itemManager, SectionStates sectionStates, Consumer<TripView> onDelete, Runnable onShowMore,
		Consumer<TripView> onEditTags, Consumer<String> onSelectTag, TripCard.SplitMenu splitMenu,
		DeathRecapPanel.Actions recapActions)
	{
		this.recapActions = recapActions;
		this.splitMenu = splitMenu;
		this.itemManager = itemManager;
		this.sectionStates = sectionStates;
		this.onDelete = onDelete;
		this.onEditTags = onEditTags;
		this.tagFilter = new TagFilter(onSelectTag);
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		chartTitle.setFont(FontManager.getRunescapeSmallFont());
		chartTitle.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		chartTitle.setBorder(BorderFactory.createEmptyBorder(0, 0, 2, 0));
		chartTitle.setAlignmentX(LEFT_ALIGNMENT);
		chart.setAlignmentX(LEFT_ALIGNMENT);
		monthTitle.setFont(FontManager.getRunescapeSmallFont());
		monthTitle.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		monthTitle.setBorder(BorderFactory.createEmptyBorder(6, 0, 2, 0));
		monthTitle.setAlignmentX(LEFT_ALIGNMENT);
		monthTitle.setToolTipText(UiFormat.tooltip("Each month's net profit per kill (top, green or red) and supply cost per"
			+ " kill (bottom, orange), from finished trips. Hover a month for its figures."));
		monthChart.setAlignmentX(LEFT_ALIGNMENT);
		count.setFont(FontManager.getRunescapeSmallFont());
		count.setForeground(UiFormat.MUTED_TEXT);
		count.setBorder(BorderFactory.createEmptyBorder(3, 0, 6, 0));
		count.setAlignmentX(LEFT_ALIGNMENT);
		cards.setLayout(new BoxLayout(cards, BoxLayout.Y_AXIS));
		cards.setOpaque(false);
		cards.setAlignmentX(LEFT_ALIGNMENT);

		showMore.setFont(FontManager.getRunescapeSmallFont());
		showMore.setMargin(new Insets(0, 4, 0, 4));
		showMore.setFocusPainted(false);
		showMore.setAlignmentX(LEFT_ALIGNMENT);
		showMore.setVisible(false);
		showMore.addActionListener(e -> onShowMore.run());

		killCharts.setAlignmentX(LEFT_ALIGNMENT);
		add(tagFilter);
		add(killCharts);
		add(chartTitle);
		add(chart);
		add(monthTitle);
		add(monthChart);
		add(count);
		add(cards);
		add(showMore);
	}

	/**
	 * @param trips    the newest completed trips, a page at a time
	 * @param total    completed trips in all, shown or not
	 * @param lifetime the selected boss and chip's totals, for the chart and net; null before the history loads
	 */
	void update(List<TripView> trips, int total, LifetimeView lifetime, List<TripTags.Count> tags, String tag)
	{
		tagFilter.update(tags, tag);
		killCharts.update(lifetime == null ? Collections.emptyMap() : lifetime.getKillsByDay(),
			lifetime == null ? Words.KILLS : lifetime.getDryness().getWords());
		boolean charted = lifetime != null && !trips.isEmpty();
		chartTitle.setVisible(charted);
		chart.setVisible(charted);
		if (charted)
		{
			int shownTrips = Math.min(lifetime.getNetPerTrip().size(), ProfitTrendChart.MAX_TRIPS);
			chartTitle.setText("Profit per trip (last " + shownTrips + ")");
			chart.setValues(lifetime.getNetPerTrip(), lifetime.getTripPoints(), lifetime.getDryness() != null
				? lifetime.getDryness().getWords() : Words.KILLS);
		}

		// The same trips month by month, once there is more than one month to compare
		boolean months = charted && lifetime.getHistoryInsights() != null && lifetime.getHistoryInsights().getMonths().size() > 1;
		monthTitle.setVisible(months);
		monthChart.setVisible(months);
		if (months)
		{
			monthChart.setMonths(lifetime.getHistoryInsights().getMonths(), lifetime.getDryness() != null
				? lifetime.getDryness().getWords() : Words.KILLS);
		}

		// Completed trips only, like the list (the Lifetime totals include a trip in progress)
		long net = lifetime == null ? 0 : lifetime.getNetPerTrip().stream().mapToLong(Long::longValue).sum();
		String tripCount = String.format(Locale.ROOT, "%,d", total) + (total == 1 ? " trip" : " trips");
		count.setText(trips.isEmpty() ? "No completed trips yet."
			: lifetime == null ? tripCount
			: UiFormat.pair(tripCount + " · Net", UiFormat.gp(net), UiFormat.profitColor(net)));
		count.setToolTipText(trips.isEmpty() ? null : UiFormat.tooltip("Right-click a trip to tag or delete it."
			+ (lifetime != null ? " Net profit of these trips: " + UiFormat.fullGp(net) + "." : "")));

		int hidden = total - trips.size();
		showMore.setVisible(hidden > 0);
		UiFormat.setText(showMore, "Show " + Math.min(hidden, PanelState.HISTORY_PAGE) + " more ("
			+ String.format(Locale.ROOT, "%,d", hidden) + " older)");

		// Rebuilding the cards loses hover and scroll state, so only when the trips changed
		if (trips != shown)
		{
			shown = trips;
			Map<String, List<String>> records = records(lifetime);
			cards.removeAll();
			for (TripView trip : trips)
			{
				TripCard card = new TripCard(itemManager, sectionStates, trip, expandedTrips.contains(trip.getId()),
					this::toggled, onDelete, records.getOrDefault(trip.getId(), Collections.emptyList()), onEditTags, splitMenu,
					recapActions);
				card.setAlignmentX(LEFT_ALIGNMENT);
				cards.add(card);
			}
		}
		revalidate();
		repaint();
		revealPending();
	}

	/**
	 * Trip id to the records it holds, worded for the boss.
	 */
	static Map<String, List<String>> records(LifetimeView lifetime)
	{
		Map<String, List<String>> byTrip = new HashMap<>();
		if (lifetime != null)
		{
			Words words = lifetime.getDryness() != null ? lifetime.getDryness().getWords() : Words.KILLS;
			for (InsightsView.Record record : lifetime.getInsights().getRecords())
			{
				byTrip.computeIfAbsent(record.getTripId(), id -> new ArrayList<>())
					.add(InsightRows.recordLabel(record.getKind(), words));
			}
		}
		return byTrip;
	}

	/**
	 * Opens a trip's card and scrolls to it, now or once the card is there (older trips are paged in on request).
	 */
	void reveal(String tripId)
	{
		revealTrip = tripId;
		expandedTrips.add(tripId);
		revealPending();
	}

	private void revealPending()
	{
		if (revealTrip == null)
		{
			return;
		}
		for (Component component : cards.getComponents())
		{
			TripCard card = (TripCard) component;
			if (card.getTripId().equals(revealTrip))
			{
				revealTrip = null;
				card.expand();
				// After the layout has made room for the opened card
				SwingUtilities.invokeLater(() -> card.scrollRectToVisible(new Rectangle(0, 0, card.getWidth(), card.getHeight())));
				return;
			}
		}
	}

	private void toggled(TripCard card)
	{
		if (card.isExpanded())
		{
			expandedTrips.add(card.getTripId());
		}
		else
		{
			expandedTrips.remove(card.getTripId());
		}
	}
}
