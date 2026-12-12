package com.bosstriptracker.ui;

import com.bosstriptracker.Texts;
import com.bosstriptracker.model.*;
import com.bosstriptracker.view.*;
import java.awt.*;
import lombok.*;
import javax.swing.*;
import net.runelite.client.ui.*;

/**
 * Headline numbers for one trip: a time card (time, kills and the current kill; average and fastest kill) and a profit card
 * (net, GP/hr, a boss-specific cell, loot, costs, deaths). For a trip in progress, {@link #tick(long)} keeps the timer
 * and GP/hr live.
 */
class TripSummaryCard extends JPanel
{
	private final StatCell time = new StatCell("Trip time", false)
		.help(Texts.get("TripSummaryCard.1"));
	private final StatCell kills = new StatCell("Kills", false)
		.help("Kills this trip, from the game's kill-count message.");
	private final StatCell averageKill = new StatCell("Avg kill", false)
		.help(Texts.get("TripSummaryCard.2"));
	private final StatCell fastestKill = new StatCell("Trip best", false)
		.help(Texts.get("TripSummaryCard.3"));
	/**
	 * Live timer for the kill in progress, or the last kill's time between kills.
	 */
	private final StatCell currentKill = new StatCell("Current", false);

	private final StatCell net = new StatCell("Net profit", true)
		.help(Texts.get("TripSummaryCard.4"));
	private final StatCell gpPerHour = new StatCell("Net GP/hr", true)
		.help(Texts.get("TripSummaryCard.5"));
	private final StatCell loot = new StatCell("Loot", false)
		.help(Texts.get("TripSummaryCard.6"));
	private final StatCell costs = new StatCell("Costs", false)
		.help(Texts.get("TripSummaryCard.7"));
	/**
	 * Boss-specific: for the Maggot King, Stom / Eggs.
	 */
	private final StatCell bossStat = new StatCell("", false);
	private final StatCell deaths = new StatCell("Deaths", false)
		.help("Deaths in the lair this trip.");

	private final JPanel timeCard;
	private final JPanel profitCard;
	private final JPanel eyeHolder = UiFormat.transparent(new BorderLayout());
	/**
	 * Where the profit card's collapsed state is saved; null to keep it for the session (History cards).
	 */
	private SectionStates states;
	private final JPanel profitGrid = UiFormat.transparent(new FlowLayout());
	private final JLabel eye = new JLabel();
	/**
	 * Collapsed with the eye icon.
	 */
	private boolean profitCollapsed;
	private static final String PROFIT_STATE = "trip.profit";
	private TripView trip;
	private Words words;
	/**
	 * Greys the timer while the trip is paused with the Pause button.
	 */
	@Setter
	private boolean paused;
	/**
	 * When the boss you're fighting spawned; null between kills.
	 */
	@Setter
	private Long killStartedAt;

	TripSummaryCard()
	{
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);

		// Two rows in the profit card's three columns: five cells in one row cut off their captions at sidebar width
		// with longer units ("Avg wave", "Waves")
		JPanel timeCells = UiFormat.transparent(new GridLayout(2, 3, 4, 3));
		for (JPanel cell : new JPanel[]{time, kills, currentKill, averageKill, fastestKill, UiFormat.transparent(new FlowLayout())})
		{
			timeCells.add(cell);
		}
		timeCard = UiFormat.card(new JPanel(new BorderLayout(3, 0)));
		timeCard.add(timeCells, BorderLayout.CENTER);

		// The profit card collapses with the eye icon to just net profit and net GP/hr
		eye.setBorder(BorderFactory.createEmptyBorder(0, 3, 0, 0));
		UiFormat.onClick(eye, () ->
		{
			profitCollapsed = !profitCollapsed;
			if (states != null)
			{
				states.setOpen(PROFIT_STATE, !profitCollapsed);
			}
			layoutProfit();
		});
		eyeHolder.add(eye, BorderLayout.NORTH);
		profitCard = UiFormat.card(new JPanel(new BorderLayout()));
		profitCard.add(profitGrid, BorderLayout.CENTER);
		profitCard.add(eyeHolder, BorderLayout.EAST);
		layoutProfit();

		add(timeCard);
		add(UiFormat.spacer(1));
		add(profitCard);
	}

	void setProfitCollapsed(boolean collapsed)
	{
		profitCollapsed = collapsed;
		layoutProfit();
	}

	/**
	 * All six cells, or collapsed just net profit and net GP/hr, which keep their green / red colours.
	 */
	private void layoutProfit()
	{
		profitGrid.removeAll();
		if (profitCollapsed)
		{
			profitGrid.setLayout(new GridLayout(1, 2, 4, 0));
			profitGrid.add(net);
			profitGrid.add(gpPerHour);
		}
		else
		{
			profitGrid.setLayout(new GridLayout(2, 3, 4, 3));
			for (StatCell cell : new StatCell[]{net, gpPerHour, bossStat, loot, costs, deaths})
			{
				profitGrid.add(cell);
			}
		}
		eye.setIcon(new EyeIcon(profitCollapsed));
		eye.setToolTipText(profitCollapsed ? "Show loot, costs and deaths" : "Show only net profit and net GP/hr");
		revalidate();
		repaint();
	}

	void setTrip(TripView trip, long now)
	{
		this.trip = trip;
		setWords(trip.getWords());
		kills.setValue(String.valueOf(trip.getKills()));
		averageKill.setValue(UiFormat.killTime(trip.getAverageKillMs()));
		fastestKill.setValue(UiFormat.killTime(trip.getFastestKillMs()));

		net.setValue(UiFormat.gp(trip.getNetProfit()), UiFormat.profitColor(trip.getNetProfit()), UiFormat.fullGp(trip.getNetProfit()));
		loot.setValue(UiFormat.gp(trip.getLootValue()), ColorScheme.LIGHT_GRAY_COLOR, UiFormat.fullGp(trip.getLootValue()));
		long totalCosts = trip.getSupplyCost() + trip.getDroppedCost() + trip.getDeathCost();
		costs.setValue(UiFormat.gp(totalCosts), ColorScheme.LIGHT_GRAY_COLOR,
			UiFormat.costsHelp(trip.getSupplyCost(), trip.getDroppedCost(), trip.getDeathCost()));
		bossStat.setCaption(trip.getBossStat().getLabel());
		bossStat.help(trip.getBossStat().getHelp());
		bossStat.setValue(trip.getBossStat().getValue());
		deaths.setValue(trip.getDeaths() + (trip.isPet() ? " · Pet!" : ""));
		tick(now);
	}

	/**
	 * The Trip tab's card: the profit card's collapsed state is saved in the settings.
	 */
	void attachStates(SectionStates states)
	{
		this.states = states;
		setProfitCollapsed(!states.isOpen(PROFIT_STATE, true));
	}

	/**
	 * "Kills" or "Raids", and where the fight is, in the captions and explanations.
	 */
	private void setWords(Words words)
	{
		if (words.equals(this.words))
		{
			return;
		}
		this.words = words;
		String area = words.getArea();
		time.help("Time spent inside the " + area + Texts.get("TripSummaryCard.8"));
		kills.setCaption(words.unitsTitle());
		kills.help(words.unitsTitle() + " this trip, from the game's " + ("kill".equals(words.getUnit()) ? "kill-count"
			: "completion-count") + " message.");
		averageKill.setCaption("Avg " + words.getUnit());
		averageKill.help("Average time of this trip's " + words.units() + ", from the game's own timer.");
		fastestKill.help("This trip's fastest " + words.getUnit() + ", not your all-time personal best.");
		deaths.help("Deaths in the " + area + " this trip.");
	}

	void tick(long now)
	{
		if (trip == null)
		{
			return;
		}
		long activeMs = trip.activeMsAt(now);
		time.setValue(UiFormat.duration(activeMs), paused ? UiFormat.MUTED_TEXT : ColorScheme.LIGHT_GRAY_COLOR,
			paused ? Texts.get("TripSummaryCard.9") : null);
		long rate = TripMath.gpPerHour(trip.getNetProfit(), activeMs);
		gpPerHour.setValue(UiFormat.gp(rate), UiFormat.profitColor(rate), UiFormat.fullGp(rate) + " net per hour in the "
			+ words.getArea());

		if (killStartedAt != null)
		{
			// Counts from the boss spawning, like the game's Fight duration
			currentKill.setCaption("Current");
			currentKill.help("kill".equals(words.getUnit())
				? Texts.get("TripSummaryCard.10")
				: "Time since this " + words.getUnit() + " began, by the game's own timer. It stops when the " + words.getUnit()
				+ " is completed.");
			currentKill.setValue(UiFormat.duration(now - killStartedAt), ColorScheme.LIGHT_GRAY_COLOR, null);
		}
		else
		{
			currentKill.setCaption("Last");
			currentKill.help("The time of this trip's last " + words.getUnit() + ", by the game's own timer. During a "
				+ words.getUnit() + " this shows a live timer.");
			currentKill.setValue(UiFormat.killTime(trip.getLastKillMs()), UiFormat.MUTED_TEXT, null);
		}
	}
}
