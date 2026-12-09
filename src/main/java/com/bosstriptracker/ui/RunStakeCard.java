package com.bosstriptracker.ui;

import com.bosstriptracker.view.RunStakeView;
import java.util.ArrayList;
import java.util.List;

/**
 * The Trip tab's card for a run whose rewards are lost on a death until claimed (the Fortis Colosseum): what the chest
 * holds now and what the run would come to if you finish it. A live figure: never saved as loot, never on share cards.
 */
class RunStakeCard extends InfoCard
{
	private RunStakeView shown;

	RunStakeCard()
	{
		super("If you keep going");
	}

	void setStake(RunStakeView stake)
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
	static List<String[]> rows(RunStakeView stake)
	{
		List<String[]> rows = new ArrayList<>();
		int done = stake.getWavesDone();
		int last = stake.getLastWave();
		rows.add(new String[]{UiFormat.pair("At stake", UiFormat.gp(stake.getAtStake())),
			(done == 0 ? "Nothing is in the chest before wave 1." : "What the chest holds after wave " + done
				+ ", as the game's screen shows it.") + " Claiming takes it; dying before you claim loses all of it."});
		if (done >= last)
		{
			return rows;
		}
		int next = done + 1;
		if (stake.getNextWaveValue() != null)
		{
			rows.add(new String[]{UiFormat.pair("Wave " + next + " loot", UiFormat.gp(stake.getNextWaveValue())),
				"Wave " + next + "'s loot is already rolled: the game shows it before the wave."});
		}
		String after = next + 1 > last ? ""
			: ", then the average loot of " + (next + 1 == last ? "wave " + last : "waves " + (next + 1) + " to " + last)
			+ " from the OSRS Wiki with each unique's chance at today's prices";
		rows.add(new String[]{UiFormat.pair("If you finish", UiFormat.gp(stake.getIfYouFinish())),
			"At stake, plus wave " + next + "'s loot" + (stake.getNextWaveValue() != null ? " as shown" : " on average")
				+ after + ", and Dizana's quiver on wave " + last + " at 4,000 Sunfire splinters (it can't be sold; the"
				+ " pet counts as nothing). Assumes you finish. Never counted as loot."});
		return rows;
	}
}
