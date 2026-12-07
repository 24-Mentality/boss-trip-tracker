package com.bosstriptracker.ui;

import com.bosstriptracker.model.TripEndReason;
import com.bosstriptracker.view.TripView;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * One completed trip in the History tab. Click to expand; right-click to delete.
 */
class TripCard extends JPanel
{
	private final ItemManager itemManager;
	private final SectionStates sectionStates;
	private final TripView trip;
	private final JPanel header = new JPanel(new BorderLayout());
	private JPanel body;
	private boolean expanded;

	/**
	 * @param records the records this trip holds, e.g. "Most profitable trip"; empty for most trips
	 */
	TripCard(ItemManager itemManager, SectionStates sectionStates, TripView trip, boolean expanded,
		Consumer<TripCard> onToggle, Consumer<TripView> onDelete, List<String> records)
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

		JLabel date = new JLabel(UiFormat.dateTime(trip.getStartedAt()));
		date.setFont(FontManager.getRunescapeBoldFont());
		date.setForeground(ColorScheme.LIGHT_GRAY_COLOR);

		JLabel net = new JLabel(UiFormat.gp(trip.getNetProfit()));
		net.setFont(FontManager.getRunescapeBoldFont());
		net.setForeground(UiFormat.profitColor(trip.getNetProfit()));
		net.setToolTipText(UiFormat.fullGp(trip.getNetProfit()));

		JLabel summary = new JLabel((trip.getDetail() != null ? trip.getDetail()
			: trip.getKills() == 0 ? "No " + trip.getWords().units() : trip.getWords().count(trip.getKills()))
			+ " · " + UiFormat.duration(trip.getActiveMs())
			// A completed raid is the usual end, so only other ends are named
			+ (trip.getEndReason() == TripEndReason.COMPLETED ? ""
			: " · " + CurrentTripPanel.endReason(trip.getEndReason(), trip.getWords())));
		summary.setFont(FontManager.getRunescapeSmallFont());
		summary.setForeground(UiFormat.MUTED_TEXT);

		header.add(date, BorderLayout.WEST);
		header.add(net, BorderLayout.EAST);
		JPanel below = new JPanel(new GridLayout(0, 1));
		below.setOpaque(false);
		below.add(summary);
		if (trip.getDeaths() > 0 && trip.getDeathCost() + trip.getDeathAttemptCost() > 0)
		{
			below.add(note(deathLine(trip), UiFormat.LOSS,
				"What dying on this trip cost: the fees paid, and the supplies used on the attempts that ended in a death"
					+ (trip.isDeathAttemptEstimated() ? " (an estimate for deaths from before this was recorded: the"
					+ " trip's supplies by the share of its time those attempts took)." : ".")));
		}
		if (!records.isEmpty())
		{
			below.add(note(records.size() == 1 ? "Record: " + records.get(0).toLowerCase(Locale.ROOT)
				: "Holds " + records.size() + " records", UiFormat.UNIQUE_BORDER,
				"This trip's records for the boss (see Records on the Lifetime tab): "
					+ String.join(", ", records).toLowerCase(Locale.ROOT) + "."));
		}
		header.add(below, BorderLayout.SOUTH);
		add(header, BorderLayout.NORTH);

		JPopupMenu menu = new JPopupMenu();
		JMenuItem delete = new JMenuItem("Delete trip");
		delete.addActionListener(e -> onDelete.accept(trip));
		menu.add(delete);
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
	 * E.g. "Deaths cost 124K + about 85K supplies".
	 */
	static String deathLine(TripView trip)
	{
		return (trip.getDeaths() == 1 ? "Death cost " : "Deaths cost ") + UiFormat.gp(trip.getDeathCost())
			+ (trip.getDeathAttemptCost() > 0 ? " + " + (trip.isDeathAttemptEstimated() ? "about " : "")
			+ UiFormat.gp(trip.getDeathAttemptCost()) + " supplies" : "");
	}

	private static JLabel note(String text, Color color, String tooltip)
	{
		JLabel label = new JLabel(text);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(color);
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

	boolean isExpanded()
	{
		return expanded;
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
