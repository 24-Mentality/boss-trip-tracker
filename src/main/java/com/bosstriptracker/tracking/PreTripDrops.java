package com.bosstriptracker.tracking;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Items dropped inside a boss's area while no trip is open, in the minute before one starts there: at the Fortis
 * Colosseum a potion is dropped in the arena a few seconds before "Wave: 1" opens the run (2026-12-09, 19:13), and
 * at the Doom of Mokhaiotl the lobby is where a run starts. A run that starts within the window takes them on as its
 * own drops (settled like any other: picked back up, or left on the floor); otherwise they're forgotten.
 */
final class PreTripDrops
{
	static final long WINDOW_MS = 60_000;

	private static final class Drop
	{
		final long at;
		final int itemId;
		long quantity;

		Drop(long at, int itemId, long quantity)
		{
			this.at = at;
			this.itemId = itemId;
			this.quantity = quantity;
		}
	}

	private final Deque<Drop> drops = new ArrayDeque<>();

	void dropped(long at, Map<Integer, Long> items)
	{
		items.forEach((itemId, quantity) ->
		{
			if (quantity > 0)
			{
				drops.addLast(new Drop(at, itemId, quantity));
			}
		});
	}

	/**
	 * Picked back up before the run started: the newest drops of the item first.
	 */
	void pickedUp(int itemId, long quantity)
	{
		long left = quantity;
		Iterator<Drop> it = drops.descendingIterator();
		while (left > 0 && it.hasNext())
		{
			Drop drop = it.next();
			if (drop.itemId == itemId)
			{
				long taken = Math.min(left, drop.quantity);
				drop.quantity -= taken;
				left -= taken;
				if (drop.quantity == 0)
				{
					it.remove();
				}
			}
		}
	}

	/**
	 * A run starts: what was dropped in the window before it, by item. Empties the list.
	 */
	Map<Integer, Long> take(long now)
	{
		Map<Integer, Long> taken = new HashMap<>();
		for (Drop drop : drops)
		{
			if (now - drop.at <= WINDOW_MS)
			{
				taken.merge(drop.itemId, drop.quantity, Long::sum);
			}
		}
		drops.clear();
		return taken;
	}

	void prune(long now)
	{
		while (!drops.isEmpty() && now - drops.peekFirst().at > WINDOW_MS)
		{
			drops.removeFirst();
		}
	}

	void clear()
	{
		drops.clear();
	}

	boolean isEmpty()
	{
		return drops.isEmpty();
	}
}
