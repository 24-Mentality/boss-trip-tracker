package com.bosstriptracker.tracking;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.BossRegistry;
import com.bosstriptracker.model.BossHistory;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.pricing.PriceService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.loottracker.LootReceived;

/**
 * Drops worth what's inside them: tarnished items (Maggot King), resolved when one is polished, and opened items
 * (Yama's Forgotten lockbox), resolved when one is opened. Recorded as pending, and resolved FIFO wherever it
 * happens. Client thread only.
 */
@Slf4j
class PolishTracker
{
	static final String OPTION_POLISH = "Polish";
	static final String OPTION_OPEN = "Open";

	private final BossRegistry registry;
	private final PriceService prices;
	private final TrackerHost host;
	private final List<PendingPolish> pendingPolishes = new ArrayList<>();

	PolishTracker(BossRegistry registry, PriceService prices, TrackerHost host)
	{
		this.registry = registry;
		this.prices = prices;
		this.host = host;
	}

	boolean isTarnished(int itemId)
	{
		return registry.forTarnished(itemId) != null;
	}

	private boolean isOpened(int itemId)
	{
		BossDefinition boss = registry.forPendingDrop(itemId);
		return boss != null && boss.getOpenedItems().contains(itemId);
	}

	private boolean isPendingDrop(int itemId)
	{
		return registry.forPendingDrop(itemId) != null;
	}

	/**
	 * Forgets polishes in progress, e.g. on logout.
	 */
	void reset()
	{
		pendingPolishes.clear();
	}

	void menuClicked(String option, int itemId, int tick)
	{
		if (OPTION_POLISH.equals(option) && isTarnished(itemId) || OPTION_OPEN.equals(option) && isOpened(itemId))
		{
			pendingPolishes.add(new PendingPolish(itemId, tick));
		}
	}

	/**
	 * The Loot Tracker's polish event lists every inventory change in that tick, which can include a potion sip
	 * or gear that was just equipped. Its items are only candidates; see {@link #tick}.
	 */
	void lootEvent(LootReceived event, int tick)
	{
		int tarnishedId = tarnishedIdForName(event.getName());
		if (tarnishedId < 0)
		{
			return;
		}

		PendingPolish polish = null;
		for (PendingPolish pending : pendingPolishes)
		{
			if (pending.tarnishedId == tarnishedId && pending.eventItems.isEmpty())
			{
				polish = pending;
				break;
			}
		}
		if (polish == null)
		{
			polish = new PendingPolish(tarnishedId, tick);
			pendingPolishes.add(polish);
		}
		for (ItemStack stack : event.getItems())
		{
			if (isResultCandidate(stack.getId()))
			{
				polish.eventItems.merge(stack.getId(), (long) stack.getQuantity(), Long::sum);
			}
		}
	}

	/**
	 * Net gains across inventory, equipment and rune pouch just after a Polish click. Equipping gear in the same
	 * tick nets out here, so it can't be mistaken for the result.
	 */
	void gained(Map<Integer, Long> gained, int tick)
	{
		for (PendingPolish polish : pendingPolishes)
		{
			if (tick - polish.tick <= RecentClicks.MATCH_TICKS)
			{
				for (int itemId : gained.keySet())
				{
					if (isResultCandidate(itemId))
					{
						polish.netGains.merge(itemId, gained.get(itemId), Long::sum);
					}
				}
			}
		}
	}

	/**
	 * Resolves polishes whose results have all arrived.
	 */
	void tick(int tick)
	{
		for (Iterator<PendingPolish> it = pendingPolishes.iterator(); it.hasNext(); )
		{
			PendingPolish polish = it.next();
			if (tick - polish.tick <= RecentClicks.MATCH_TICKS + 1)
			{
				continue;
			}
			it.remove();

			Integer result = choosePolishResult(polish.eventItems.keySet(), polish.netGains.keySet());
			if (result != null)
			{
				Long quantity = polish.eventItems.containsKey(result) ? polish.eventItems.get(result) : polish.netGains.get(result);
				resolve(polish.tarnishedId, result, quantity == null || quantity < 1 ? 1 : quantity);
			}
			else if (!polish.eventItems.isEmpty() || !polish.netGains.isEmpty())
			{
				// Leave the drop pending rather than guess
				log.debug("Ambiguous polish result for {}: event {} gains {}", polish.tarnishedId, polish.eventItems, polish.netGains);
			}
		}
	}

	/**
	 * Picks the polished item: one the Loot Tracker reported that is also a real net gain; otherwise the only
	 * net gain; otherwise the only reported item if nothing was gained. Returns null when ambiguous.
	 */
	static Integer choosePolishResult(Set<Integer> eventItems, Set<Integer> netGains)
	{
		for (int itemId : eventItems)
		{
			if (netGains.contains(itemId))
			{
				return itemId;
			}
		}
		if (netGains.size() == 1)
		{
			return netGains.iterator().next();
		}
		if (netGains.isEmpty() && eventItems.size() == 1)
		{
			return eventItems.iterator().next();
		}
		return null;
	}

	/**
	 * Gives the oldest pending drop of this type its real item, quantity and value; a polish's outcome is also
	 * tallied (a tarnished item always polishes into one item).
	 */
	private void resolve(int tarnishedId, int resultId, long quantity)
	{
		BossDefinition boss = registry.forPendingDrop(tarnishedId);
		BossHistory history = boss == null ? null : host.writableHistory(boss);
		if (history == null)
		{
			return;
		}

		boolean polished = boss.getTarnishedItems().contains(tarnishedId);
		if (polished)
		{
			history.getPolishOutcomes().computeIfAbsent(tarnishedId, k -> new HashMap<>()).merge(resultId, 1, Integer::sum);
		}

		ItemEntry pending = oldestPending(history, tarnishedId);
		if (pending != null)
		{
			long count = polished ? 1 : quantity;
			pending.setItemId(resultId);
			pending.setQuantity(count);
			pending.setPriceEach(prices.price(resultId));
			pending.setPending(false);
			pending.setPolishedFrom(tarnishedId);
			host.alertForDrop(boss, resultId, count);
		}
		host.historyChanged();
	}

	/**
	 * The oldest unpolished drop of this type, in a trip that may be changed (a finished trip is replaced by a copy).
	 */
	private ItemEntry oldestPending(BossHistory history, int tarnishedId)
	{
		for (Trip trip : history.getTrips())
		{
			for (int k = 0; k < trip.getKills().size(); k++)
			{
				List<ItemEntry> loot = trip.getKills().get(k).getLoot();
				for (int i = 0; i < loot.size(); i++)
				{
					if (loot.get(i).isPending() && loot.get(i).getItemId() == tarnishedId)
					{
						Trip editable = host.editable(trip);
						return editable == null ? null : editable.getKills().get(k).getLoot().get(i);
					}
				}
			}
		}
		return null;
	}

	private int tarnishedIdForName(String name)
	{
		for (BossDefinition boss : registry.all())
		{
			for (Set<Integer> ids : Arrays.asList(boss.getTarnishedItems(), boss.getOpenedItems()))
			{
				for (int id : ids)
				{
					if (prices.name(id).equalsIgnoreCase(name))
					{
						return id;
					}
				}
			}
		}
		return -1;
	}

	private boolean isResultCandidate(int itemId)
	{
		return itemId != ItemID.VIAL_EMPTY && itemId != ItemID.COINS && !isPendingDrop(itemId)
			&& prices.doseInfo(itemId) == null;
	}

	private static class PendingPolish
	{
		final int tarnishedId;
		final int tick;
		final Map<Integer, Long> eventItems = new LinkedHashMap<>();
		final Map<Integer, Long> netGains = new LinkedHashMap<>();

		PendingPolish(int tarnishedId, int tick)
		{
			this.tarnishedId = tarnishedId;
			this.tick = tick;
		}
	}
}
