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
	private final DeathRecapPanel.Actions recapActions;
	private final JPanel header = new JPanel(new BorderLayout());
	private JPanel body;
	private boolean expanded;

	/**
	 * @param records the records this trip holds, e.g. "Most profitable trip"; empty for most trips
	 */
	TripCard(ItemManager itemManager, SectionStates sectionStates, TripView trip, boolean expanded,
		Consumer<TripCard> onToggle, Consumer<TripView> onDelete, List<String> records, Consumer<TripView> onEditTags,
		SplitMenu splitMenu, DeathRecapPanel.Actions recapActions)
	{
		this.recapActions = recapActions;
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
		if (!trip.getRecaps().isEmpty())
		{
			below.add(note(trip.getRecaps().size() == 1 ? "Death recap inside" : trip.getRecaps().size() + " death recaps inside",
				UiFormat.MUTED_TEXT, "Open the trip for a look back at the seconds before you died: your hitpoints and"
					+ " prayer, the hits you took and what you ate."));
		}
		if (trip.getSplitSize() > 0)
		{
			long moved = trip.getSplitFromTeam() - trip.getSplitGiven();
			below.add(note(splitLine(trip), moved < 0 ? UiFormat.LOSS : UiFormat.PROFIT,
				"This trip's uniques are split " + trip.getSplitSize() + " ways: yours count for your share ("
					+ UiFormat.fullGp(trip.getSplitGiven()) + " goes to the team) and your teammates' "
					+ trip.getTeamDrops().size() + (trip.getTeamDrops().size() == 1 ? " unique pays" : " uniques pay") + " you "
					+ UiFormat.fullGp(trip.getSplitFromTeam()) + (trip.getTeamDrops().isEmpty() ? "" : " ("
					+ String.join(", ", trip.getTeamDrops()) + ")") + ". Common loot is yours as it dropped, and luck isn't"
					+ " affected. Right-click the trip to change the split or add a teammate's drop."));
		}
		String tags = tagLine(trip, text -> getFontMetrics(FontManager.getRunescapeSmallFont()).stringWidth(text));
		if (tags != null)
		{
			JLabel tagNote = note(tags, ColorScheme.LIGHT_GRAY_COLOR, "This trip's tags"
				+ (trip.getTags().isEmpty() ? "" : ": " + String.join(", ", trip.getTags()))
				+ (trip.getAutoTags().isEmpty() ? "" : (trip.getTags().isEmpty() ? ": " : "; from the trip itself: ")
				+ String.join(", ", trip.getAutoTags()))
				+ ". Right-click the trip to change your own. The Trips dropdown above shows only the trips with one tag.");
			below.add(tagNote);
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
		JMenuItem editTags = new JMenuItem(trip.getTags().isEmpty() ? "Add tags..." : "Edit tags...");
		editTags.addActionListener(e -> onEditTags.accept(trip));
		menu.add(editTags);
		JMenuItem split = new JMenuItem(trip.getSplitSize() > 0 ? "Change split..." : "Split uniques...");
		split.addActionListener(e -> splitMenu.split(trip));
		menu.add(split);
		if (trip.getKills() > 0)
		{
			JMenuItem addDrop = new JMenuItem("Add a teammate's drop...");
			addDrop.addActionListener(e -> splitMenu.addTeamDrop(trip));
			menu.add(addDrop);
		}
		if (!trip.getTeamDrops().isEmpty())
		{
			JMenuItem removeDrop = new JMenuItem("Remove a teammate's drop...");
			removeDrop.addActionListener(e -> splitMenu.removeTeamDrop(trip));
			menu.add(removeDrop);
		}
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
	/**
	 * The widest a card's tag line may be at the default sidebar width.
	 */
	static final int TAG_LINE_WIDTH = 190;

	/**
	 * Your tags, then the trip's own (mode, team size), as many as fit on one line and "+2" for the rest (the
	 * tooltip lists them all); null without any.
	 *
	 * @param width measures a text in the line's font
	 */
	static String tagLine(TripView trip, java.util.function.ToIntFunction<String> width)
	{
		List<String> all = new java.util.ArrayList<>(trip.getTags());
		if (trip.getDetail() == null)
		{
			// A raid's line above already names its mode and team
			all.addAll(trip.getAutoTags());
		}
		if (all.isEmpty())
		{
			return null;
		}
		String line = all.get(0);
		for (int i = 1; i < all.size(); i++)
		{
			String longer = line + " · " + all.get(i);
			String rest = i + 1 < all.size() ? " +" + (all.size() - i - 1) : "";
			if (width.applyAsInt(longer + rest) > TAG_LINE_WIDTH)
			{
				return line + " +" + (all.size() - i);
			}
			line = longer;
		}
		return line;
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
			body.add(new TripDetails(itemManager, sectionStates, "history", trip, recapActions), BorderLayout.CENTER);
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
