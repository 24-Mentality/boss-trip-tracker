package com.bosstriptracker.ui;

import com.bosstriptracker.view.GreenLogView;
import com.bosstriptracker.view.InsightsView;
import com.bosstriptracker.view.LogForecastView;
import com.bosstriptracker.view.OnRateView;
import com.bosstriptracker.view.Setups;
import com.bosstriptracker.view.SuppliesPlan;
import com.bosstriptracker.view.Words;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;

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
			"Supplies used on the attempts that ended in a death, from the kill before it to the death."
				+ (deaths.isAttemptEstimated() ? " Partly an estimate: for deaths from before this was recorded, the trip's"
				+ " supplies by the share of its time the attempt took." : "")});
		if (deaths.getNetProfit() > 0)
		{
			double share = 100.0 * deaths.total() / (deaths.getNetProfit() + deaths.total());
			rows.add(new String[]{UiFormat.pair("Of profit before deaths", String.format(Locale.ROOT, share < 10 ? "%.1f%%" : "%.0f%%", share)),
				"Fees and failed attempts (" + UiFormat.fullGp(deaths.total()) + ") as a share of what the net profit would"
					+ " have been without them."});
		}
		return rows;
	}

	/**
	 * GP per hour with average luck, beside what the same trips actually made.
	 */
	static List<String[]> onRate(OnRateView rate, Words words)
	{
		List<String[]> rows = new ArrayList<>();
		if (rate.getMissing() == OnRateView.Missing.NO_RATES)
		{
			rows.add(new String[]{"No rates yet", "This boss's drop rates aren't published, so there's nothing to hold your"
				+ " loot against."});
			return rows;
		}
		if (rate.getMissing() != null)
		{
			rows.add(new String[]{"Shows after " + rate.getUnitsNeeded() + " " + words.units() + " and an hour",
				"So far: " + String.format(Locale.ROOT, "%,d", rate.getUnits()) + " over " + WrappedRenderer.hours(rate.getActiveMs())
					+ " of fighting. Fewer says more about luck than about the boss."});
			return rows;
		}
		String basis = rate.isHighAlch() ? "with loot at high alchemy value and supplies at the prices recorded" : "at today's prices";
		rows.add(new String[]{UiFormat.pair("On rate", UiFormat.gp(rate.getOnRatePerHour()) + "/hr", UiFormat.profitColor(rate.getOnRatePerHour())),
			"What this boss pays you per hour of fighting with average luck, " + basis + ": per " + words.getUnit() + ", "
				+ UiFormat.fullGp(rate.getCommonPerKill()) + " of ordinary loot as you've had it, plus "
				+ UiFormat.fullGp(rate.getDropsPerKill()) + " for the uniques and tertiaries at their drop rates (for the kind"
				+ " of " + words.units() + " you did lately), less " + UiFormat.fullGp(rate.getCostPerKill())
				+ " of supplies and death costs; times " + String.format(Locale.ROOT, "%.1f", rate.getKillsPerHour()) + " "
				+ words.units() + " an hour." + (!rate.isUntradeable() ? "" : rate.isHighAlch()
				? " Drops that can't be alched count as 0." : " Drops that can't be traded count as 0.")});
		rows.add(new String[]{UiFormat.pair("Range", UiFormat.gp(rate.getLowPerHour()) + " to " + UiFormat.gp(rate.getHighPerHour())),
			"How sure the ordinary loot is after " + String.format(Locale.ROOT, "%,d", rate.getUnits()) + " " + words.units()
				+ ": 95 times in 100 the true figure is in this range. It narrows as you track more."});
		long luck = rate.getActualPerHour() - rate.getOnRatePerHour();
		rows.add(new String[]{UiFormat.pair("Actual", UiFormat.gp(rate.getActualPerHour()) + "/hr", UiFormat.profitColor(rate.getActualPerHour())),
			rate.isHighAlch() ? "What the same trips made per hour, valued the same way."
				: "What the same trips made per hour, also at today's prices (so it can differ from the GP/hr above when that"
				+ " uses the prices recorded then)."});
		rows.add(new String[]{UiFormat.pair("Luck so far", (luck >= 0 ? "+" : "") + UiFormat.gp(luck) + "/hr", UiFormat.profitColor(luck)),
			"Actual less on rate: what your drops have added or cost you per hour compared with average luck."});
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

	/**
	 * Width a setup's name may take on its card.
	 */
	static final int SETUP_NAME_WIDTH = 190;

	/**
	 * Three rows a setup: its name, then net GP/hr and kills per hour, then cost per kill and its trips.
	 *
	 * @param width the width of a text in the card's font
	 */
	static List<String[]> setups(List<Setups.Row> setups, Words words, ToIntFunction<String> width)
	{
		List<String[]> rows = new ArrayList<>();
		for (Setups.Row setup : setups)
		{
			String name = setup.getName();
			while (name.length() > 1 && width.applyAsInt(name.equals(setup.getName()) ? name : name + "...") > SETUP_NAME_WIDTH)
			{
				name = name.substring(0, name.length() - 1).trim();
			}
			String tip = (setup.isNamed() ? setup.getName() : setup.getName().equals(Setups.OTHER)
				? "Setups with fewer than " + Setups.MIN_TRIPS + " trips and " + Setups.MIN_KILLS + " " + words.units() + ", together"
				: "Trips from before the plugin recorded which weapons your hits landed with")
				+ ": " + String.format(Locale.ROOT, "%,d", setup.getTrips()) + (setup.getTrips() == 1 ? " trip, " : " trips, ")
				+ words.count(setup.getKills()) + " over " + WrappedRenderer.hours(setup.getActiveMs()) + " of fighting, "
				+ UiFormat.fullGp(setup.getNet()) + " net." + (setup.isNamed() ? " A setup is the weapons with at least 15% of a"
				+ " trip's hits. Click to show only these trips." : "");
			rows.add(new String[]{"<html><font color='#ffffff'>" + UiFormat.html(name.equals(setup.getName()) ? name : name + "...")
				+ "</font></html>", tip});
			rows.add(new String[]{"<html><font color='#a5a5a5'>GP/hr:</font> " + colored(UiFormat.gp(setup.getNetPerHour()),
				UiFormat.profitColor(setup.getNetPerHour())) + " <font color='#a5a5a5'>· " + words.unitsTitle() + "/hr:</font> "
				+ colored(String.format(Locale.ROOT, "%.1f", setup.getKillsPerHour()), Color.WHITE) + "</html>", tip});
			rows.add(new String[]{"<html><font color='#a5a5a5'>Cost/" + words.getUnit() + ":</font> "
				+ colored(UiFormat.gp(setup.getCostPerKill()), Color.WHITE) + " <font color='#a5a5a5'>· "
				+ String.format(Locale.ROOT, "%,d", setup.getTrips()) + (setup.getTrips() == 1 ? " trip" : " trips") + "</font></html>",
				tip});
		}
		return rows;
	}

	/**
	 * What to bring for a number of kills: the kills asked for (a click changes them), then a row a supply.
	 *
	 * @param kills the kills to plan for
	 * @param width the width of a text in the card's font
	 */
	static List<String[]> suppliesPlan(SuppliesPlan plan, int kills, Words words, ToIntFunction<String> width)
	{
		List<String[]> rows = new ArrayList<>();
		rows.add(new String[]{"<html><font color='#a5a5a5'>For</font> " + colored(words.count(kills), Color.WHITE)
			+ " <font color='#dc8a00'>(change)</font></html>",
			"What your own trips say to bring for this many " + words.units() + ", from " + plan.getTrips() + " trips with a "
				+ words.getUnit() + ": the first number covers a typical trip (half used this much or less per "
				+ words.getUnit() + "), the second a heavy one (nine in ten did). Potions are whole potions. Pick a tag or a"
				+ " setup in the Trips list above to plan for those trips only. Click to plan for another number."});
		for (SuppliesPlan.Line line : plan.getLines())
		{
			long typical = line.typical(kills);
			long heavy = line.heavy(kills);
			String amount = (typical == heavy ? String.format(Locale.ROOT, "%,d", heavy)
				: String.format(Locale.ROOT, "%,d to %,d", typical, heavy)) + (line.isCharges() ? " charges" : "");
			String name = line.getName();
			while (name.length() > 1 && width.applyAsInt((name.equals(line.getName()) ? name : name + "...") + ": " + amount)
				> SETUP_NAME_WIDTH)
			{
				name = name.substring(0, name.length() - 1).trim();
			}
			String unit = line.isCharges() ? " charges" : line.getDosesEach() > 1 ? " doses" : "";
			rows.add(new String[]{UiFormat.pair(name.equals(line.getName()) ? name : name + "...", amount),
				line.getName() + ": a typical trip used " + perKill(line.getTypicalPerKill()) + unit + " a " + words.getUnit()
					+ ", a heavy one " + perKill(line.getHeavyPerKill()) + "."
					+ (line.getBroughtHome() == null ? "" : " You carried in " + perKill(line.getBroughtHome()) + unit
					+ " more than you used, on average.")});
		}
		return rows;
	}

	private static String perKill(double amount)
	{
		return String.format(Locale.ROOT, amount >= 100 ? "%,.0f" : amount >= 10 ? "%,.1f" : "%,.2f", amount);
	}

	private static String colored(String text, Color color)
	{
		return String.format("<font color='#%02x%02x%02x'>", color.getRed(), color.getGreen(), color.getBlue())
			+ UiFormat.html(text) + "</font>";
	}

	/**
	 * The text of the row that switches the forecast between the uniques and every slot with a rate.
	 */
	static final String FORECAST_WHOLE = "Count the pet and extras";
	static final String FORECAST_UNIQUES = "Count uniques only";

	/**
	 * What finishing the log is likely to take, under the cost so far. The last row switches what is counted.
	 *
	 * @param wholeLog the pet and the page's other empty slots count too
	 */
	static List<String[]> logForecast(LogForecastView view, boolean wholeLog, Words words)
	{
		List<String[]> rows = new ArrayList<>();
		LogForecastView.Forecast forecast = wholeLog ? view.getWholeLog() : view.getUniques();
		String what = wholeLog ? "slot" : "unique";
		String basis = view.isPageRead() ? "" : " Going by tracked drops and RuneLite's records: open the boss's Collection Log"
			+ " page to count what those have missed" + (wholeLog ? " and its other empty slots." : ".");
		String approx = view.isApproximate() ? " Approximate: this boss's rates rest on assumptions (see the Luck card)." : "";
		if (forecast.getMissing().isEmpty())
		{
			rows.add(new String[]{UiFormat.pair("Still to get", "nothing", UiFormat.PROFIT),
				(wholeLog ? "Every drop this plugin has a rate for is logged." : "Every unique this plugin follows is logged.") + basis});
		}
		else
		{
			StringBuilder names = new StringBuilder();
			for (LogForecastView.Slot slot : forecast.getMissing())
			{
				names.append("\n").append(slot.getName()).append(": ").append(slot.getChance() > 0
					? "1 in " + String.format(Locale.ROOT, "%,d", Math.round(1 / slot.getChance())) : "not from these " + words.units());
			}
			int count = forecast.getMissing().size();
			rows.add(new String[]{UiFormat.pair("Still to get", count + " " + what + (count == 1 ? "" : "s")),
				"Your chance of each per " + words.getUnit() + ", for the kind of " + words.units() + " you did lately:" + names
					+ basis});
			if (!forecast.isPossible())
			{
				rows.add(new String[]{"No forecast: see what's missing", "One of the missing drops can't come from the "
					+ words.units() + " you've been doing, so there is no number to give."});
			}
			else
			{
				rows.add(new String[]{UiFormat.pair("Half finish in", words.count(forecast.getMedianKills())),
					"Half of players would have every missing " + what + " within this many more " + words.units() + "."
						+ pace(view, forecast.getMedianKills()) + approx});
				rows.add(new String[]{UiFormat.pair("9 in 10 in", words.count(forecast.getNinetyKills())),
					"Nine in ten would have them all within this many more; one in ten takes longer."
						+ pace(view, forecast.getNinetyKills()) + approx});
				if (view.hasPace())
				{
					rows.add(new String[]{UiFormat.pair("Hours", hourCount(view.hours(forecast.getMedianKills())) + " to "
						+ hourCount(view.hours(forecast.getNinetyKills()))),
						"Fighting time for those " + words.units() + " at your tracked pace of "
							+ String.format(Locale.ROOT, "%.1f", view.getKillsPerHour()) + " an hour."});
					rows.add(new String[]{UiFormat.pair("Supplies", UiFormat.gp(view.cost(forecast.getMedianKills())) + " to "
						+ UiFormat.gp(view.cost(forecast.getNinetyKills()))),
						"Supplies, items left behind and death costs for those " + words.units() + ", at "
							+ UiFormat.fullGp(Math.round(view.getCostPerKill())) + " a " + words.getUnit() + " as tracked. Loot isn't taken off."});
				}
			}
		}
		if (wholeLog && !view.getUnrated().isEmpty())
		{
			int count = view.getUnrated().size();
			rows.add(new String[]{UiFormat.pair("No rate for", count + " slot" + (count == 1 ? "" : "s")),
				"Empty slots on the page that this plugin has no drop rate for, so they aren't in the forecast:\n"
					+ String.join("\n", view.getUnrated())});
		}
		rows.add(new String[]{"<html><font color='#dc8a00'>" + (wholeLog ? FORECAST_UNIQUES : FORECAST_WHOLE) + "</font></html>",
			wholeLog ? "Forecast the followed uniques only."
				: "Also count the pet, and the page's other empty slots that have a drop rate (a jar, a kit), once the"
				+ " Collection Log page has been opened."});
		return rows;
	}

	private static String pace(LogForecastView view, int kills)
	{
		return view.hasPace() ? " About " + hourCount(view.hours(kills)) + " h and " + UiFormat.gp(view.cost(kills))
			+ " of supplies at your pace." : "";
	}

	/**
	 * Hours with thousands separators; past a lifetime's worth, just that it is more.
	 */
	static String hourCount(long hours)
	{
		return hours > 99_999 ? "99,999+" : String.format(Locale.ROOT, "%,d", hours);
	}
}
