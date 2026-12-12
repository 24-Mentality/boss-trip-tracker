package com.bosstriptracker.tracking;

import com.bosstriptracker.boss.*;
import com.bosstriptracker.model.*;
import com.google.gson.*;
import java.util.*;
import java.util.function.*;
import lombok.*;
import lombok.extern.slf4j.*;
import net.runelite.client.config.*;

/**
 * Reads all-time boss records kept by RuneLite's core plugins for the logged-in account:
 * the kill count saved by Chat Commands and the loot saved by the Loot Tracker.
 */
@Slf4j
@RequiredArgsConstructor
class AllTimeRecords
{
	static final String LOOT_TRACKER_GROUP = "loottracker";
	static final String KILL_COUNT_GROUP = "killcount";

	private final ConfigManager configManager;
	private final Gson gson;
	/**
	 * Loot Tracker key to the last JSON read and its parsed record, so unchanged records aren't parsed again.
	 */
	private final Map<String, Cached> cache = new HashMap<>();

	/**
	 * Combines the records of every source for this variant (or all of them when {@code variant} is null).
	 *
	 * @return the records, or null if the Loot Tracker has none for this boss on this account
	 */
	AllTimeCounts read(List<AllTimeSource> sources, String variant)
	{
		AllTimeCounts combined = null;
		for (AllTimeSource source : sources)
		{
			if (variant != null && source.getVariant() != null && !variant.equals(source.getVariant()))
			{
				continue;
			}
			boolean sharedByModes = !source.getVariantKillCountKeys().isEmpty();
			if (sharedByModes)
			{
				Map<String, Integer> killCounts = new LinkedHashMap<>();
				source.getVariantKillCountKeys().forEach((mode, key) ->
				{
					Integer count = killCount(key);
					if (count != null)
					{
						killCounts.put(mode, count);
					}
				});
				Map<String, Integer> shown = killCountsShown(variant, killCounts);
				if (shown == null)
				{
					continue;
				}
				combined = combine(combined, byMode(snapshot(record(source), null), shown));
				continue;
			}
			LootTrackerRecord record = record(source);
			combined = combine(combined, snapshot(record, record == null ? null : killCount(source.getKillCountKey())));
		}
		return combined;
	}

	/**
	 * A boss's records for this variant (or all of them when {@code variant} is null), in its kill units.
	 */
	AllTimeCounts read(BossDefinition boss, String variant)
	{
		return inUnits(read(boss.getAllTimeSources(), variant), boss.recordKillUnits());
	}

	private LootTrackerRecord record(AllTimeSource source)
	{
		String key = source.getLootTrackerKey();
		return parse(key, configManager.getRSProfileConfiguration(LOOT_TRACKER_GROUP, key));
	}

	/**
	 * Which modes' kill counts a record shared by several modes is shown with. Under All, every mode's. Under one mode's
	 * chip, the record can only be shown when the other modes that count for luck have no kills (a record of Normal
	 * raids only, for a player who hasn't done Hard Mode): the record can't be split by mode otherwise.
	 *
	 * @param variant    the chip selected, or null for All
	 * @param killCounts each mode's kill count from Chat Commands (modes with none saved are missing)
	 * @return the kill counts to show it with, or null if it can't be shown under this chip
	 */
	static Map<String, Integer> killCountsShown(String variant, Map<String, Integer> killCounts)
	{
		if (variant == null)
		{
			return killCounts;
		}
		if (!killCounts.containsKey(variant))
		{
			return null;
		}
		return killCounts.entrySet().stream().anyMatch(e -> !e.getKey().equals(variant) && e.getValue() > 0) ? null
			: Collections.singletonMap(variant, killCounts.get(variant));
	}

	/**
	 * A record shared by several modes, with its kill total replaced by the kill counts of the modes that count
	 * for luck (the Theatre of Blood's Normal and Hard, not Entry). Unchanged if none of them is known.
	 */
	static AllTimeCounts byMode(AllTimeCounts record, Map<String, Integer> killCounts)
	{
		if (record == null || killCounts.isEmpty())
		{
			return record;
		}
		int total = killCounts.values().stream().mapToInt(Integer::intValue).sum();
		return new AllTimeCounts(total, total, record.getFirstRecordedAt(), record.getLastRecordedAt(), record.getDrops(),
			Collections.unmodifiableMap(new LinkedHashMap<>(killCounts)));
	}

	/**
	 * A record whose kills each stand for several of the boss's kill units (the Doom of Mokhaiotl's claims as 7-level
	 * runs), put in those units.
	 */
	static AllTimeCounts inUnits(AllTimeCounts record, int units)
	{
		if (record == null || units <= 1)
		{
			return record;
		}
		return new AllTimeCounts(record.getLootKills() * units,
			record.getKillCount() == null ? null : Integer.valueOf(record.getKillCount() * units),
			record.getFirstRecordedAt(), record.getLastRecordedAt(), record.getDrops(), record.getVariantKillCounts(),
			record.getCollectionLogReadAt());
	}

	/**
	 * @return a kill count Chat Commands saved, or null if there is none (or no key)
	 */
	Integer killCount(String key)
	{
		return key == null ? null : configManager.getRSProfileConfiguration(KILL_COUNT_GROUP, key, Integer.class);
	}

	/**
	 * Adds two records together. The last save is the newer one: with the older one, every tracked kill since an old,
	 * untouched record (e.g. a variant not played for months) would count as unsaved and be added twice.
	 */
	static AllTimeCounts combine(AllTimeCounts a, AllTimeCounts b)
	{
		if (a == null || b == null)
		{
			return a == null ? b : a;
		}
		Map<Integer, Integer> drops = new HashMap<>(a.getDrops());
		b.getDrops().forEach((id, quantity) -> drops.merge(id, quantity, Integer::sum));
		Integer killCount = a.getKillCount() == null ? b.getKillCount()
			: b.getKillCount() == null ? a.getKillCount() : Integer.valueOf(a.getKillCount() + b.getKillCount());
		Map<String, Integer> byMode = new LinkedHashMap<>(a.getVariantKillCounts());
		b.getVariantKillCounts().forEach((mode, count) -> byMode.merge(mode, count, Integer::sum));
		return new AllTimeCounts(a.getLootKills() + b.getLootKills(), killCount,
			Math.min(a.getFirstRecordedAt(), b.getFirstRecordedAt()),
			Math.max(a.getLastRecordedAt(), b.getLastRecordedAt()), drops, byMode);
	}

	static AllTimeCounts snapshot(LootTrackerRecord record, Integer killCount)
	{
		if (record == null || record.kills <= 0)
		{
			return null;
		}

		return new AllTimeCounts(record.kills, killCount, record.first, record.last, record.dropMap(itemId -> itemId));
	}

	private LootTrackerRecord parse(String key, String json)
	{
		if (json == null)
		{
			return null;
		}
		Cached cached = cache.get(key);
		if (cached != null && json.equals(cached.json))
		{
			return cached.record;
		}
		LootTrackerRecord record;
		try
		{
			record = gson.fromJson(json, LootTrackerRecord.class);
		}
		catch (JsonParseException e)
		{
			log.debug("Unreadable Loot Tracker record", e);
			record = null;
		}
		cache.put(key, new Cached(json, record));
		return record;
	}

	@AllArgsConstructor
	private static class Cached
	{
		final String json;
		final LootTrackerRecord record;
	}

	/**
	 * The fields of the Loot Tracker's saved record that are used here.
	 */
	static class LootTrackerRecord
	{
		int kills;
		long first;
		long last;
		/**
		 * Item id and quantity pairs.
		 */
		int[] drops;

		/**
		 * @param itemId the item a drop is counted as
		 * @return item id to quantity, a drop listed more than once added up
		 */
		Map<Integer, Integer> dropMap(IntUnaryOperator itemId)
		{
			Map<Integer, Integer> map = new HashMap<>();
			if (drops != null)
			{
				for (int i = 0; i + 1 < drops.length; i += 2)
				{
					map.merge(itemId.applyAsInt(drops[i]), drops[i + 1], Integer::sum);
				}
			}
			return map;
		}
	}
}
