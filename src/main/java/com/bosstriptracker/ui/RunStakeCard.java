package com.bosstriptracker.ui;

import com.bosstriptracker.boss.RunOutlook;
import java.util.ArrayList;
import java.util.List;

/**
 * The Trip tab's card for a run whose rewards are lost on a death until claimed (the Fortis Colosseum's waves, the
 * Doom of Mokhaiotl's levels): what the run holds now and what going on would bring. A live figure: never saved as
 * loot, never on share cards.
 */
class RunStakeCard extends InfoCard
{
	private RunOutlook shown;

	RunStakeCard()
	{
		super("If you keep going");
	}

	void setStake(RunOutlook stake)
	{
		setVisible(stake != null);
		if (stake == null || stake.equals(shown))
		{
			shown = stake;
			return;
		}
		shown = stake;
		setRows(rows(stake));
	}

	/**
	 * The card's lines with their explanations.
	 */
	static List<String[]> rows(RunOutlook stake)
	{
		List<String[]> rows = new ArrayList<>();
		int done = stake.getUnitsDone();
		String unit = stake.getUnitName();
		String lower = unit.toLowerCase();
		rows.add(new String[]{UiFormat.pair("At stake", UiFormat.gp(stake.getAtStake())),
			(done == 0 ? "Nothing is at stake before " + lower + " 1." : "What the run holds after " + lower + " " + done
				+ ", as the game's screen shows it.") + " Claiming takes it; dying before you claim loses all of it."});
		if (stake.getNextUnitValue() != null)
		{
			int next = done + 1;
			rows.add(new String[]{UiFormat.pair(unit + " " + next + " loot", UiFormat.gp(stake.getNextUnitValue())),
				stake.isNextUnitShown()
					? unit + " " + next + "'s loot is already rolled: the game shows it before the " + lower + "."
					: "The average loot of " + lower + " " + next + " (the game doesn't show it in advance)."});
		}
		if (stake.getGoalLabel() != null && stake.getGoalValue() != null)
		{
			rows.add(new String[]{UiFormat.pair(stake.getGoalLabel(), UiFormat.gp(stake.getGoalValue())), stake.getGoalNote()});
		}
		return rows;
	}
}
