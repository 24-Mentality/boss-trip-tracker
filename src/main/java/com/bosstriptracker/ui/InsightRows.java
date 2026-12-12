package com.bosstriptracker.ui;

import com.bosstriptracker.Texts;
import java.util.List;
import com.bosstriptracker.view.*;
import java.awt.*;
import java.util.*;
import java.util.function.*;

/**
 * The text of the Lifetime tab's Records, Deaths and Log cost cards: one line and its hover explanation per row.
 */
final class InsightRows
{
	private InsightRows()
	{
	}

	static String recordLabel(InsightsView.RecordKind kind, Words words)
	{
		return String.format(Locale.ROOT, kind.getLabel(), kind == InsightsView.RecordKind.MOST_KILLS ? words.units() : words.getUnit());
	}

	static String recordValue(InsightsView.Record record)
	{
		switch (record.getKind())
		{
			case BEST_GP_HOUR:
				return UiFormat.gp(record.getValue()) + "/hr";
			case MOST_KILLS:
			case DEATHLESS:
				return String.format(Locale.ROOT, "%,d", record.getValue());
			case FASTEST:
				return UiFormat.killTime(record.getValue());
			default:
				return UiFormat.gp(record.getValue());
		}
	}

	static List<String[]> records(InsightsView insights, Words words)
	{
		List<String[]> rows = new ArrayList<>();
		for (InsightsView.Record record : insights.getRecords())
		{
			String help;
			switch (record.getKind())
			{
				case BEST_GP_HOUR:
					help = "Net profit per hour of fighting, among trips of 15 minutes or more.";
					break;
				case CHEAPEST:
					help = "Supplies, items left behind and death costs, divided by the trip's " + words.units() + ".";
					break;
				case DEATHLESS:
					help = "The most " + words.units() + Texts.get("InsightRows.1")
						+ words.getUnit() + " was on.";
					break;
				default:
					help = "";
			}
			rows.add(new String[]{UiFormat.pair(recordLabel(record.getKind(), words), recordValue(record)),
				(help.isEmpty() ? "" : help + " ") + "Trip of " + UiFormat.dateTime(record.getTripStartedAt())
					+ ": click to show it in History."});
		}
		if (rows.isEmpty())
		{
			rows.add(new String[]{"Records show after 3 trips with a " + words.getUnit(), null});
		}
		return rows;
	}

	static List<String[]> deaths(InsightsView.DeathCosts deaths)
	{
		List<String[]> rows = new ArrayList<>();
		if (deaths == null)
		{
			rows.add(new String[]{"No deaths tracked", null});
			return rows;
		}
		rows.add(new String[]{UiFormat.pair("Deaths", String.format(Locale.ROOT, "%,d", deaths.getDeaths())), null});
		rows.add(new String[]{UiFormat.pair("Fees", UiFormat.gp(deaths.getFees())),
			UiFormat.fullGp(deaths.getFees()) + " in reclaim and gravestone fees and grave moves."});
		rows.add(new String[]{UiFormat.pair("Failed attempts", (deaths.isAttemptEstimated() ? "about " : "")
			+ UiFormat.gp(deaths.getAttemptSupplies())),
			Texts.get("InsightRows.2")
				+ (deaths.isAttemptEstimated() ? Texts.get("InsightRows.3") : "")});
		if (deaths.getNetProfit() > 0)
		{
			double share = 100.0 * deaths.total() / (deaths.getNetProfit() + deaths.total());
			rows.add(new String[]{UiFormat.pair("Of profit before deaths", String.format(Locale.ROOT, share < 10 ? "%.1f%%" : "%.0f%%", share)),
				"Fees and failed attempts (" + UiFormat.fullGp(deaths.total()) + Texts.get("InsightRows.4")});
		}
		return rows;
	}

	/**
	 * Width a setup's name may take on its card.
	 */
	static final int SETUP_NAME_WIDTH = 190;

	/**
	 * The text of the row that switches the forecast between the uniques and every slot with a rate.
	 */
	static final String FORECAST_WHOLE = "Count the pet and extras";
	static final String FORECAST_UNIQUES = "Count uniques only";
}
