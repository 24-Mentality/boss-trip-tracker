package com.bosstriptracker.ui;

import com.bosstriptracker.view.GreenLogView;
import com.bosstriptracker.view.InsightsView;
import com.bosstriptracker.view.Words;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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
					help = "The most " + words.units() + " in a row without dying, across trips. This is the trip the run's last "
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
			"Supplies used on the attempts that ended in a death: an estimate, each trip's supplies by the share of its"
				+ " time between the kill before the death and the death."});
		if (deaths.getNetProfit() > 0)
		{
			double share = 100.0 * deaths.total() / (deaths.getNetProfit() + deaths.total());
			rows.add(new String[]{UiFormat.pair("Of profit before deaths", String.format(Locale.ROOT, share < 10 ? "%.1f%%" : "%.0f%%", share)),
				"Fees and failed attempts (" + UiFormat.fullGp(deaths.total()) + ") as a share of what the net profit would"
					+ " have been without them."});
		}
		return rows;
	}

	static List<String[]> greenLog(GreenLogView log, Words words)
	{
		List<String[]> rows = new ArrayList<>();
		rows.add(new String[]{UiFormat.pair("Uniques logged", log.getObtained() + " of " + log.getTotal()),
			log.isAllTime() ? "The uniques this plugin follows that you have, by the Collection Log page (when read), RuneLite's"
				+ " Loot Tracker record and tracked drops."
				: "The uniques this plugin follows that dropped on tracked trips. Open the boss's Collection Log page to count"
				+ " earlier ones."});
		rows.add(new String[]{UiFormat.pair("Spent so far", UiFormat.gp(log.getSpent())),
			UiFormat.fullGp(log.getSpent()) + " in supplies, items left behind and death costs over " + WrappedRenderer.hours(log.getActiveMs())
				+ " of tracked " + words.units() + "."});
		rows.add(new String[]{UiFormat.pair("Uniques' value", UiFormat.gp(log.getUniquesValue())),
			UiFormat.fullGp(log.getUniquesValue()) + ": the tracked uniques at the prices recorded when they dropped."});
		return rows;
	}
}
