package com.bosstriptracker.ui;

import java.util.List;
import com.bosstriptracker.view.*;
import java.awt.*;
import java.time.*;
import java.util.*;
import java.util.function.*;
import javax.swing.*;
import net.runelite.client.game.*;
import net.runelite.client.ui.*;

/**
 * The History tab: the kill charts (bars, heatmap, net profit by week, totals and best days), then the trip count and
 * net for the selected chip, then one card per completed trip, newest first.
 */
class HistoryPanel extends JPanel
{
	private final ItemManager itemManager;
	private final SectionStates sectionStates;
	private final Consumer<TripView> onDelete;
	private final TripCard.SplitMenu splitMenu;
	private final Set<String> expandedTrips = new HashSet<>();
	private final KillChartsPanel charts = new KillChartsPanel(LocalDate::now);
	private final JLabel count = new JLabel();
	private final JPanel cards = UiFormat.column();
	private List<TripView> shown;
	/**
	 * A trip to open and scroll to once its card exists.
	 */
	private String revealTrip;

	/**
	 * @param splitMenu asks for a trip's split and teammates' drops
	 */
	HistoryPanel(ItemManager itemManager, SectionStates sectionStates, Consumer<TripView> onDelete,
		TripCard.SplitMenu splitMenu)
	{
		this.splitMenu = splitMenu;
		this.itemManager = itemManager;
		this.sectionStates = sectionStates;
		this.onDelete = onDelete;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		UiFormat.muted(count).setBorder(BorderFactory.createEmptyBorder(3, 0, 6, 0));
		count.setAlignmentX(LEFT_ALIGNMENT);

		charts.setAlignmentX(LEFT_ALIGNMENT);
		add(charts);
		add(count);
		add(cards);
	}

	/**
	 * @param trips    the newest completed trips, a page at a time
	 * @param total    completed trips in all, shown or not
	 * @param lifetime the selected boss and chip's totals, for the chart and net; null before the history loads
	 */
	void update(List<TripView> trips, int total, LifetimeView lifetime)
	{
		charts.update(lifetime == null ? Collections.emptyMap() : lifetime.getKillsByDay(),
			lifetime == null ? Collections.emptyMap() : lifetime.getNetByDay(),
			lifetime == null || lifetime.getDryness() == null ? Words.KILLS : lifetime.getDryness().getWords());
		// Completed trips only, like the list (the Lifetime totals include a trip in progress)
		long net = lifetime == null ? 0 : lifetime.getNetPerTrip().stream().mapToLong(Long::longValue).sum();
		String tripCount = UiFormat.number(total) + (total == 1 ? " trip" : " trips");
		count.setText(trips.isEmpty() ? "No completed trips yet."
			: lifetime == null ? tripCount
			: UiFormat.pair(tripCount + " · Net", UiFormat.gp(net), UiFormat.profitColor(net)));
		count.setToolTipText(trips.isEmpty() ? null : UiFormat.tooltip("Every finished trip"
			+ (lifetime != null ? ", net " + UiFormat.fullGp(net) : "") + ". The newest " + PanelState.HISTORY_PAGE
			+ " are listed below. Right-click a trip to split its uniques or delete it."));

		// Rebuilding the cards loses hover and scroll state, so only when the trips changed
		if (trips != shown)
		{
			shown = trips;
			cards.removeAll();
			for (TripView trip : trips)
			{
				TripCard card = new TripCard(itemManager, sectionStates, trip, expandedTrips.contains(trip.getId()),
					this::toggled, onDelete, splitMenu);
				card.setAlignmentX(LEFT_ALIGNMENT);
				cards.add(card);
			}
		}
		revalidate();
		repaint();
		revealPending();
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
