package com.bosstriptracker.view;

import lombok.Value;

/**
 * What finishing a boss's log has cost so far: the followed uniques obtained, what the tracked trips spent and the
 * hours they took, against the value of the uniques those trips gave.
 */
@Value
public class GreenLogView
{
	int obtained;
	int total;
	/**
	 * The obtained count includes the Collection Log page or RuneLite's all-time record, not only tracked drops.
	 */
	boolean allTime;
	/**
	 * Supplies, items left behind and death costs of the tracked trips.
	 */
	long spent;
	long activeMs;
	/**
	 * Tracked uniques at the prices recorded when they dropped.
	 */
	long uniquesValue;

	public boolean isComplete()
	{
		return total > 0 && obtained >= total;
	}

	/**
	 * @return null for a boss without followed uniques
	 */
	public static GreenLogView of(LifetimeView view)
	{
		DrynessView dryness = view.getDryness();
		if (dryness == null || dryness.getUniques() == null || dryness.getUniques().isEmpty())
		{
			return null;
		}
		boolean allTime = dryness.getAllTime() != null && dryness.getAllTime().getUniques() != null;
		int obtained = 0;
		for (int i = 0; i < dryness.getUniques().size(); i++)
		{
			DrynessView.Drop tracked = dryness.getUniques().get(i);
			int received = tracked.getReceived();
			if (allTime)
			{
				for (DrynessView.Drop drop : dryness.getAllTime().getUniques())
				{
					if (drop.getItemId() == tracked.getItemId())
					{
						received = Math.max(received, drop.getReceived());
					}
				}
			}
			if (received > 0 || view.getLogSlots().contains(tracked.getItemId()))
			{
				obtained++;
			}
		}
		long value = 0;
		for (ItemView item : view.getLoot())
		{
			if (item.isUnique())
			{
				value += item.getTotalValue();
			}
		}
		return new GreenLogView(obtained, dryness.getUniques().size(), allTime,
			view.getSupplyCost() + view.getDroppedCost() + view.getDeathCost(), view.getActiveMs(), value);
	}
}
