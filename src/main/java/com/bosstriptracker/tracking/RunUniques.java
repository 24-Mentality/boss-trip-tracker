package com.bosstriptracker.tracking;

import com.bosstriptracker.model.Kill;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;

/**
 * Uniques a run's reward screen shows before they're claimed (the Fortis Colosseum's between-waves screen, the Doom of
 * Mokhaiotl's end-of-level screen), kept on the wave's or level's kill as {@link Kill#getLostUniques()}. Claiming takes
 * them off again (they're then in the loot), so what's left after the run was lost to a death. Luck counts both: the
 * drop was rolled either way.
 */
public final class RunUniques
{
	private RunUniques()
	{
	}

	/**
	 * The Colosseum's screen after a wave: the uniques in that wave's loot ("Last wave") go on its kill, replacing an
	 * earlier reading of the same screen.
	 *
	 * @param kills   the run's kills, oldest first
	 * @param variant the wave's kill variant
	 * @param uniques the uniques shown, one id per item
	 * @return whether anything changed
	 */
	public static boolean wave(List<Kill> kills, String variant, List<Integer> uniques)
	{
		for (int i = kills.size() - 1; i >= 0; i--)
		{
			Kill kill = kills.get(i);
			if (variant.equals(kill.getVariant()))
			{
				List<Integer> now = uniques.isEmpty() ? null : new ArrayList<>(uniques);
				if (now == null ? kill.getLostUniques() == null || kill.getLostUniques().isEmpty() : now.equals(kill.getLostUniques()))
				{
					return false;
				}
				kill.setLostUniques(now);
				return true;
			}
		}
		return false;
	}

	/**
	 * The Doom's screen after a level, which lists everything the run holds: uniques beyond those already on the run's
	 * kills go on its latest kill (the level just completed).
	 *
	 * @return whether anything changed
	 */
	public static boolean cumulative(List<Kill> kills, List<Integer> uniques)
	{
		if (kills.isEmpty())
		{
			return false;
		}
		Map<Integer, Integer> held = new HashMap<>();
		for (Kill kill : kills)
		{
			if (kill.getLostUniques() != null)
			{
				for (int id : kill.getLostUniques())
				{
					held.merge(id, 1, Integer::sum);
				}
			}
		}
		boolean changed = false;
		Kill latest = kills.get(kills.size() - 1);
		for (int id : uniques)
		{
			int left = held.getOrDefault(id, 0);
			if (left > 0)
			{
				held.put(id, left - 1);
				continue;
			}
			if (latest.getLostUniques() == null)
			{
				latest.setLostUniques(new ArrayList<>());
			}
			latest.getLostUniques().add(id);
			changed = true;
		}
		return changed;
	}

	/**
	 * The run's rewards claimed: each claimed unique comes off the kills, latest first, since it's now loot.
	 *
	 * @param items    the claim's items by id
	 * @param isUnique whether an item is one of the boss's uniques
	 */
	public static void claimed(List<Kill> kills, Map<Integer, Long> items, IntPredicate isUnique)
	{
		for (Map.Entry<Integer, Long> item : items.entrySet())
		{
			if (!isUnique.test(item.getKey()))
			{
				continue;
			}
			long left = item.getValue();
			for (int i = kills.size() - 1; i >= 0 && left > 0; i--)
			{
				List<Integer> lost = kills.get(i).getLostUniques();
				while (lost != null && left > 0 && lost.remove(item.getKey()))
				{
					left--;
				}
				if (lost != null && lost.isEmpty())
				{
					kills.get(i).setLostUniques(null);
				}
			}
		}
	}

	/**
	 * The uniques among a screen's items, one id per item.
	 *
	 * @param items item id to quantity, as the screen shows them
	 */
	public static List<Integer> uniques(Map<Integer, Integer> items, IntPredicate isUnique)
	{
		List<Integer> out = new ArrayList<>();
		items.forEach((id, quantity) ->
		{
			if (isUnique.test(id))
			{
				for (int i = 0; i < quantity && i < 100; i++)
				{
					out.add(id);
				}
			}
		});
		return out;
	}
}
