package com.bosstriptracker.ui;

import com.bosstriptracker.Texts;
import com.bosstriptracker.model.*;
import com.bosstriptracker.view.*;
import java.awt.*;
import java.awt.event.*;
import java.util.function.*;
import lombok.*;
import javax.swing.*;
import net.runelite.client.game.*;
import net.runelite.client.ui.*;

/**
 * One completed trip in the History tab. Click to expand; right-click to split its uniques, add or remove a
 * teammate's drop, or delete it.
 */
class TripCard extends JPanel
{
	private final ItemManager itemManager;
	private final SectionStates sectionStates;
	private final TripView trip;
	private final JPanel header = new JPanel(new BorderLayout());
	private JPanel body;
	@Getter
	private boolean expanded;

	/**
	 * @param splitMenu asks for a trip's split and teammates' drops
	 */
	TripCard(ItemManager itemManager, SectionStates sectionStates, TripView trip, boolean expanded,
		Consumer<TripCard> onToggle, Consumer<TripView> onDelete, SplitMenu splitMenu)
	{
		this.itemManager = itemManager;
		this.sectionStates = sectionStates;
		this.trip = trip;
		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, ColorScheme.DARK_GRAY_COLOR));

		header.setOpaque(false);
		header.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
		header.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

		JLabel date = UiFormat.heading(UiFormat.dateTime(trip.getStartedAt()));

		JLabel net = new JLabel(UiFormat.gp(trip.getNetProfit()));
		net.setFont(FontManager.getRunescapeBoldFont());
		net.setForeground(UiFormat.profitColor(trip.getNetProfit()));
		net.setToolTipText(UiFormat.fullGp(trip.getNetProfit()));

		JLabel summary = new JLabel((trip.getDetail() != null ? trip.getDetail()
			: trip.getKills() == 0 ? "No " + trip.getWords().units() : trip.getWords().count(trip.getKills()))
			+ " · " + UiFormat.hours(trip.getActiveMs())
			// A completed raid is the usual end, so only other ends are named
			+ (trip.getEndReason() == TripEndReason.COMPLETED ? ""
			: " · " + CurrentTripPanel.endReason(trip.getEndReason(), trip.getWords())));
		UiFormat.muted(summary);

		header.add(date, BorderLayout.WEST);
		header.add(net, BorderLayout.EAST);
		JPanel below = UiFormat.transparent(new GridLayout(0, 1));
		below.add(summary);
		if (trip.getDeaths() > 0 && trip.getDeathCost() + trip.getDeathAttemptCost() > 0)
		{
			below.add(note(deathLine(trip), UiFormat.LOSS,
				Texts.get("TripCard.1")
					+ (trip.isDeathAttemptEstimated() ? Texts.get("TripCard.2") : ".")));
		}
		if (trip.getSplitSize() > 0)
		{
			long moved = trip.getSplitFromTeam() - trip.getSplitGiven();
			below.add(note(splitLine(trip), moved < 0 ? UiFormat.LOSS : UiFormat.PROFIT,
				"This trip's uniques are split " + trip.getSplitSize() + " ways: yours count for your share ("
					+ UiFormat.fullGp(trip.getSplitGiven()) + " goes to the team) and your teammates' "
					+ trip.getTeamDrops().size() + (trip.getTeamDrops().size() == 1 ? " unique pays" : " uniques pay") + " you "
					+ UiFormat.fullGp(trip.getSplitFromTeam()) + (trip.getTeamDrops().isEmpty() ? "" : " ("
					+ String.join(", ", trip.getTeamDrops()) + ")") + Texts.get("TripCard.3")));
		}
		header.add(below, BorderLayout.SOUTH);
		add(header, BorderLayout.NORTH);

		JPopupMenu menu = new JPopupMenu();
		menuItem(menu, trip.getSplitSize() > 0 ? "Change split..." : "Split uniques...", () -> splitMenu.split(trip));
		if (trip.getKills() > 0)
		{
			menuItem(menu, "Add a teammate's drop...", () -> splitMenu.addTeamDrop(trip));
		}
		if (!trip.getTeamDrops().isEmpty())
		{
			menuItem(menu, "Remove a teammate's drop...", () -> splitMenu.removeTeamDrop(trip));
		}
		menuItem(menu, "Delete trip", () -> onDelete.accept(trip));
		header.setComponentPopupMenu(menu);

		header.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (e.getButton() == MouseEvent.BUTTON1)
				{
					setExpanded(!TripCard.this.expanded);
					onToggle.accept(TripCard.this);
				}
			}

			@Override
			public void mouseEntered(MouseEvent e)
			{
				setBackground(ColorScheme.DARKER_GRAY_HOVER_COLOR);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				setBackground(ColorScheme.DARKER_GRAY_COLOR);
			}
		});

		setExpanded(expanded);
	}

	/**
	 * Adds an entry to the trip's right-click menu.
	 */
	private static void menuItem(JPopupMenu menu, String text, Runnable action)
	{
		JMenuItem item = new JMenuItem(text);
		item.addActionListener(e -> action.run());
		menu.add(item);
	}

	/**
	 * What a trip's menu asks about its split.
	 */
	interface SplitMenu
	{
		void split(TripView trip);

		void addTeamDrop(TripView trip);

		void removeTeamDrop(TripView trip);
	}

	/**
	 * "Split 4 ways: +3.0M": what the split moved, your share of the team's uniques less what you gave of yours.
	 */
	static String splitLine(TripView trip)
	{
		long moved = trip.getSplitFromTeam() - trip.getSplitGiven();
		return "Split " + trip.getSplitSize() + " ways: " + (moved > 0 ? "+" : "") + UiFormat.gp(moved);
	}

	static String deathLine(TripView trip)
	{
		return (trip.getDeaths() == 1 ? "Death cost " : "Deaths cost ") + UiFormat.gp(trip.getDeathCost())
			+ (trip.getDeathAttemptCost() > 0 ? " + " + (trip.isDeathAttemptEstimated() ? "about " : "")
			+ UiFormat.gp(trip.getDeathAttemptCost()) + " supplies" : "");
	}

	private static JLabel note(String text, Color color, String tooltip)
	{
		JLabel label = UiFormat.small(new JLabel(text), color);
		label.setToolTipText(UiFormat.tooltip(tooltip));
		return label;
	}

	/**
	 * Opens the card if it's closed.
	 */
	void expand()
	{
		if (!expanded)
		{
			setExpanded(true);
		}
	}

	String getTripId()
	{
		return trip.getId();
	}

	private void setExpanded(boolean expanded)
	{
		this.expanded = expanded;
		if (expanded && body == null)
		{
			// Built on first expand so long histories stay cheap
			body = new JPanel(new BorderLayout(0, 4));
			body.setOpaque(false);
			// No side padding: the profit card's six cells need the full width
			body.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
			TripSummaryCard card = new TripSummaryCard();
			card.setTrip(trip, System.currentTimeMillis());
			body.add(card, BorderLayout.NORTH);
			body.add(new TripDetails(itemManager, sectionStates, "history", trip), BorderLayout.CENTER);
			add(body, BorderLayout.CENTER);
		}
		if (body != null)
		{
			body.setVisible(expanded);
		}
		revalidate();
		repaint();
	}
}
