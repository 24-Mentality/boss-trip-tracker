package com.bosstriptracker.tracking;

import java.util.Locale;
import java.util.Map;

/**
 * Your share of a loot pile the game splits between the team by contribution (Nex). Each stack in the pile is split
 * by the same share, rounded, so the share is taken over every item together: the big stacks (thousands of runes)
 * set it, and the rounding of a stack of 7 potions barely moves it. Seen on 2026-12-09: 4,258 of 13,407 air and 209
 * of 659 blood runes (31.8%); 4 of 14 brews, 2 of 7 restores and 27 of 82 Nihil shards (32.0%).
 */
final class TeamLootShare
{
	private TeamLootShare()
	{
	}

	/**
	 * @param pile the whole pile by item name in lower case
	 * @param yours your drop by item name, in any case
	 * @return your share, from more than 0 to 1, or null if nothing of yours is in the pile
	 */
	static Double share(Map<String, Long> pile, Map<String, Long> yours)
	{
		if (pile == null || pile.isEmpty() || yours == null)
		{
			return null;
		}
		long total = 0;
		long got = 0;
		for (Map.Entry<String, Long> e : pile.entrySet())
		{
			if (e.getValue() == null || e.getValue() <= 0)
			{
				continue;
			}
			total += e.getValue();
			got += Math.min(e.getValue(), quantity(yours, e.getKey()));
		}
		if (total <= 0 || got <= 0)
		{
			return null;
		}
		return Math.min(1.0, (double) got / total);
	}

	private static long quantity(Map<String, Long> yours, String name)
	{
		long sum = 0;
		for (Map.Entry<String, Long> e : yours.entrySet())
		{
			if (e.getKey() != null && e.getKey().toLowerCase(Locale.ROOT).equals(name) && e.getValue() != null)
			{
				sum += e.getValue();
			}
		}
		return sum;
	}
}
