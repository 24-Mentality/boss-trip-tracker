package com.bosstriptracker.tracking;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.ExpectedDrop;
import com.bosstriptracker.boss.KillContext;
import com.bosstriptracker.model.AllTimeCounts;
import com.bosstriptracker.model.CollectionLogSnapshot;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Value;

/**
 * Drops that several bosses' Collection Log pages list (the Virtus pieces and the chromium ingot of the Forgotten
 * Four) have one count in the log, for those bosses together, so {@link CollectionLogMerge} leaves each boss with what
 * the Loot Tracker recorded there. When the log holds more of such a drop than those bosses' Loot Tracker records do
 * together, the rest dropped on kills the Loot Tracker no longer has (it forgets a boss a year after its last drop).
 * It can't be known where, so the rest is put down to the boss it most likely came from: the one with the most kills
 * missing from its Loot Tracker record, weighed by its chance of the drop per kill.
 */
public final class SharedLogDrops
{
	private SharedLogDrops()
	{
	}

	/**
	 * One boss that has such drops.
	 */
	@Value
	public static class Page
	{
		BossDefinition boss;
		/**
		 * The Loot Tracker's own record of the boss, every mode together; null if it has none.
		 */
		AllTimeCounts record;
		/**
		 * The game's kill count from Chat Commands; null if unknown.
		 */
		Integer killCount;
		/**
		 * The boss's Collection Log page; null if never read.
		 */
		CollectionLogSnapshot log;

		/**
		 * Kills the Loot Tracker's record doesn't hold: the kill count (the game's or the log's) beyond its own.
		 */
		int missingKills()
		{
			int recorded = record == null ? 0 : record.getLootKills();
			int kills = killCount == null ? 0 : killCount;
			Integer logKills = log == null ? null : boss.collectionLogKills(log.getCounts(), null);
			if (logKills != null)
			{
				kills = Math.max(kills, logKills);
			}
			return Math.max(0, kills - recorded);
		}

		/**
		 * @return the boss's chance of the drop on an ordinary kill; 0 if it doesn't drop there
		 */
		double chance(int itemId)
		{
			for (ExpectedDrop drop : boss.getDrops())
			{
				if (drop.getItemId() == itemId)
				{
					return drop.chance(KillContext.DEFAULT);
				}
			}
			return 0;
		}
	}

	/**
	 * @param boss a boss
	 * @return whether any of its drops is on other bosses' pages too
	 */
	public static boolean hasShared(BossDefinition boss)
	{
		for (ExpectedDrop drop : boss.getDrops())
		{
			if (boss.isCollectionLogShared(drop.getItemId()))
			{
				return true;
			}
		}
		return false;
	}

	/**
	 * @param pages every boss with drops shared between pages
	 * @return boss id to the drops put down to it, item id to how many; bosses with none are left out
	 */
	public static Map<String, Map<Integer, Integer>> credit(List<Page> pages)
	{
		Set<Integer> items = new LinkedHashSet<>();
		for (Page page : pages)
		{
			for (ExpectedDrop drop : page.getBoss().getDrops())
			{
				if (page.getBoss().isCollectionLogShared(drop.getItemId()))
				{
					items.add(drop.getItemId());
				}
			}
		}
		Map<String, Map<Integer, Integer>> credited = new LinkedHashMap<>();
		for (int itemId : items)
		{
			List<Page> sharing = new ArrayList<>();
			for (Page page : pages)
			{
				if (page.getBoss().isCollectionLogShared(itemId) && page.chance(itemId) > 0)
				{
					sharing.add(page);
				}
			}
			// The pages were read at different times: the largest count is the newest
			int inLog = 0;
			int recorded = 0;
			for (Page page : sharing)
			{
				inLog = Math.max(inLog, page.getLog() == null ? 0 : page.getLog().count(itemId));
				recorded += page.getRecord() == null ? 0 : page.getRecord().dropped(itemId);
			}
			Page likeliest = null;
			double most = 0;
			for (Page page : sharing)
			{
				double weight = page.missingKills() * page.chance(itemId);
				if (weight > most)
				{
					most = weight;
					likeliest = page;
				}
			}
			if (sharing.size() < 2 || inLog <= recorded || likeliest == null)
			{
				continue;
			}
			credited.computeIfAbsent(likeliest.getBoss().getId(), id -> new LinkedHashMap<>()).put(itemId, inLog - recorded);
		}
		return credited;
	}

	/**
	 * @param counts   a boss's all-time records, or null
	 * @param credited the drops put down to the boss, or null
	 * @return the records with those drops added; the records themselves when there are none to add or no records
	 */
	public static AllTimeCounts add(AllTimeCounts counts, Map<Integer, Integer> credited)
	{
		if (counts == null || credited == null || credited.isEmpty())
		{
			return counts;
		}
		Map<Integer, Integer> drops = new LinkedHashMap<>(counts.getDrops());
		credited.forEach((itemId, count) -> drops.merge(itemId, count, Integer::sum));
		return new AllTimeCounts(counts.getLootKills(), counts.getKillCount(), counts.getFirstRecordedAt(), counts.getLastRecordedAt(),
			Collections.unmodifiableMap(drops), counts.getVariantKillCounts(), counts.getCollectionLogReadAt());
	}
}
