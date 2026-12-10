package com.bosstriptracker.view;

import com.bosstriptracker.model.LuckTier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.function.IntToLongFunction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Value;

/**
 * Every boss on one card from what RuneLite itself has kept, so it works on the day the plugin is installed: the kill
 * counts Chat Commands saved and the loot the Loot Tracker saved. Those hold totals, not dates, so the card is
 * all-time; and they hold loot only, so there is no profit, time or death on it.
 */
@Value
@Builder(toBuilder = true)
public class AllTimePvm
{
	public static final int TOP = 5;
	/**
	 * An even number, so the drops also sit as rows of tiles.
	 */
	public static final int DROPS = 6;
	/**
	 * What one of an item has to be worth to be listed among the most valuable drops: below it are supplies and
	 * resources, which add up over thousands of kills without any one of them being a drop to remember.
	 */
	public static final long NOTABLE_DROP = 1_000_000L;
	public static final String TITLE = "All-time PvM Wrapped";
	/**
	 * Kills with loot a boss needs before its loot per kill can be the most: one lucky kill would always win.
	 */
	public static final int MIN_RATED_KILLS = 20;

	/**
	 * Kill-count names that are one boss's modes: counted with the boss.
	 */
	private static final String[] MODES = {" entry mode", " hard mode", " expert mode", " challenge mode", " (awakened)"};

	/**
	 * A Loot Tracker record of an NPC or an event (never of a player or a pickpocket).
	 */
	@Value
	public static class Record
	{
		boolean event;
		String name;
		int kills;
		/**
		 * When the record's first and latest loot came; 0 if unknown.
		 */
		long first;
		long last;
		Map<Integer, Integer> drops;

		/**
		 * @return the record's key in the Loot Tracker's saved records
		 */
		public String key()
		{
			return "drops_" + (event ? "EVENT_" : "NPC_") + name;
		}
	}

	/**
	 * Everything the Loot Tracker has for one boss, its records taken together.
	 */
	@Value
	public static class BossRecord
	{
		String name;
		/**
		 * 0 unless this plugin tracks the boss.
		 */
		int iconItemId;
		/**
		 * The boss's icon on the hiscores, for one this plugin doesn't track; 0 if it isn't on them.
		 */
		int iconSpriteId;
		/**
		 * The Loot Tracker keys of the records behind it, such as "drops_NPC_Maggot King".
		 */
		Set<String> recordKeys;
		int kills;
		/**
		 * The game's own kill count, every mode together; null if Chat Commands has none.
		 */
		Integer killCount;
		/**
		 * When its first and latest loot came; 0 if unknown.
		 */
		long first;
		long last;
		Map<Integer, Integer> drops;
	}

	@Value
	public static class Boss
	{
		String name;
		/**
		 * The icon of a boss this plugin tracks, else the boss's dearest drop; 0 for none.
		 */
		int iconItemId;
		/**
		 * The boss's icon on the hiscores, drawn in place of the item's when there is one; 0 for a boss this plugin
		 * tracks or one that isn't on the hiscores.
		 */
		int iconSpriteId;
		/**
		 * The game's own kill count, every mode together; null if Chat Commands has none.
		 */
		Integer killCount;
		/**
		 * The kills whose loot the Loot Tracker has: fewer than the kill count when it wasn't on, or forgot.
		 */
		int lootKills;
		long loot;
		/**
		 * Seconds; null if none is saved.
		 */
		Double personalBest;

		public int kills()
		{
			return Math.max(killCount == null ? 0 : killCount, lootKills);
		}

		public long lootPerKill()
		{
			return lootKills <= 0 ? 0 : Math.round((double) loot / lootKills);
		}
	}

	@Value
	public static class DropLine
	{
		int itemId;
		String itemName;
		int count;
		long priceEach;
		String bossName;

		/**
		 * What all of them are worth today.
		 */
		public long total()
		{
			return count * priceEach;
		}
	}

	/**
	 * A tracked boss's all-time luck on uniques, for {@link #of}: how many it has given against how many were
	 * expected, and the chance of that few or fewer and of that many or more.
	 */
	@Value
	public static class Luck
	{
		String name;
		int received;
		double expected;
		double atMost;
		double atLeast;
	}

	/**
	 * One line of the card's highlights; what it says is in whichever fields its kind uses.
	 */
	@Value
	@AllArgsConstructor
	public static class Highlight
	{
		public enum Kind
		{
			LUCKIEST,
			DRIEST,
			LOOT_PER_KILL,
			MOST_OF_ONE,
			BEST_RANK,
		}

		Kind kind;
		/**
		 * The boss or item it is about.
		 */
		String name;
		/**
		 * The boss an item came from; null otherwise.
		 */
		String detail;
		/**
		 * Its figure: a count, coins or a rank.
		 */
		long amount;
		/**
		 * For luck: the uniques expected, and the share of players that lucky (or that dry) or more so.
		 */
		double expected;
		double tail;
		/**
		 * The icon of what it is about, where one is known (the side panel draws it; the card doesn't): an item's,
		 * and for a boss off the hiscores its sprite there. 0 for none.
		 */
		int iconItemId;
		int iconSpriteId;

		public Highlight(Kind kind, String name, String detail, long amount, double expected, double tail)
		{
			this(kind, name, detail, amount, expected, tail, 0, 0);
		}
	}

	/**
	 * Null when names are turned off or unknown.
	 */
	String playerName;
	/**
	 * The oldest loot record's start; null if no loot is recorded.
	 */
	Long since;
	int kills;
	int bosses;
	long loot;
	int lootKills;
	List<Boss> topLoot;
	List<Boss> mostKilled;
	List<DropLine> biggestDrops;
	/**
	 * The drop of all-time: the item worth most apiece today among everything recorded; null if nothing has a price.
	 */
	DropLine topDrop;
	/**
	 * Draw the most valuable drops as tiles, not as a list.
	 */
	boolean dropTiles;
	@Builder.Default
	List<Highlight> highlights = Collections.emptyList();
	/**
	 * Pet item ids, as Chat Commands saved them from the Collection Log.
	 */
	List<Integer> pets;
	/**
	 * Each pet's name, by item id, for the tooltip on its icon; a pet whose name isn't known isn't here.
	 */
	@Builder.Default
	Map<Integer, String> petNames = Collections.emptyMap();
	long createdAt;
	/**
	 * The account's combat achievement tasks done, from the game's own count; 0 when it wasn't sent (unverified at
	 * login: the game may only send it once the Combat Achievements interface has been opened).
	 */
	int combatTasks;
	/**
	 * Collection Log slots filled and the number there are, from the game's own count; 0 when it wasn't sent
	 * (unverified at login, as above).
	 */
	int logSlots;
	int logSlotsMax;

	/**
	 * @return this card without the sections left off
	 */
	public AllTimePvm without(Set<WrappedSection> hidden)
	{
		AllTimePvmBuilder card = toBuilder();
		if (hidden.contains(WrappedSection.ALL_TIME_TOP_LOOT))
		{
			card.topLoot(Collections.emptyList());
		}
		if (hidden.contains(WrappedSection.ALL_TIME_MOST_KILLED))
		{
			card.mostKilled(Collections.emptyList());
		}
		if (hidden.contains(WrappedSection.ALL_TIME_BIGGEST_DROPS))
		{
			card.biggestDrops(Collections.emptyList());
		}
		if (hidden.contains(WrappedSection.ALL_TIME_TOP_DROP))
		{
			card.topDrop(null);
		}
		if (hidden.contains(WrappedSection.ALL_TIME_HIGHLIGHTS))
		{
			card.highlights(Collections.emptyList());
		}
		if (hidden.contains(WrappedSection.ALL_TIME_PETS))
		{
			card.pets(Collections.emptyList());
		}
		return card.build();
	}

	public AllTimePvm withDropTiles(boolean tiles)
	{
		return tiles == dropTiles ? this : toBuilder().dropTiles(tiles).build();
	}

	/**
	 * @return this card with the best hiscore rank among its highlights, looked up after it was made
	 */
	public AllTimePvm withBestRank(String boss, int rank, int kills)
	{
		List<Highlight> all = new ArrayList<>(highlights);
		all.removeIf(line -> line.getKind() == Highlight.Kind.BEST_RANK);
		all.add(new Highlight(Highlight.Kind.BEST_RANK, boss, null, rank, kills, 0));
		all.sort(Comparator.comparing(Highlight::getKind));
		return toBuilder().highlights(all).build();
	}

	/**
	 * The name a boss's kill count is saved under, from its name on the hiscores or in the Loot Tracker.
	 */
	public static String key(String name)
	{
		String key = name.toLowerCase(Locale.ROOT).replace(":", "").trim();
		return key.startsWith("the ") ? key.substring(4) : key;
	}

	/**
	 * @return a kill-count name without its mode ("theatre of blood hard mode" is the Theatre of Blood)
	 */
	static String base(String killCountKey)
	{
		String key = killCountKey.toLowerCase(Locale.ROOT);
		for (String mode : MODES)
		{
			if (key.endsWith(mode))
			{
				return key.substring(0, key.length() - mode.length());
			}
		}
		return key;
	}

	private static final class Tally
	{
		String name;
		int iconItemId;
		int iconSpriteId;
		int lootKills;
		long first = Long.MAX_VALUE;
		long last;
		final Set<String> recordKeys = new LinkedHashSet<>();
		final Map<Integer, Integer> drops = new HashMap<>();
	}

	private static Map<String, Integer> counts(Map<String, Integer> killCounts)
	{
		Map<String, Integer> counts = new LinkedHashMap<>();
		killCounts.forEach((name, count) ->
		{
			if (count != null && count > 0)
			{
				counts.merge(base(name), count, Integer::sum);
			}
		});
		return counts;
	}

	/**
	 * The Loot Tracker's records that are a boss's, by {@link #key}: one with a kill count, on the hiscores, or of a
	 * boss this plugin tracks. A boss's records are taken together.
	 */
	private static Map<String, Tally> tallies(Map<String, Integer> counts, List<Record> records, Map<String, String> hiscoreBosses,
		Map<String, Integer> hiscoreSprites, Map<String, Integer> supportedIcons)
	{
		Map<String, Tally> tallies = new LinkedHashMap<>();
		for (Record record : records)
		{
			if (record.getKills() <= 0)
			{
				continue;
			}
			String key = key(record.getName());
			boolean supported = supportedIcons.containsKey(record.key());
			if (!counts.containsKey(key) && !supported && hiscoreName(hiscoreBosses, key) == null)
			{
				// Not a boss: no kill count, not on the hiscores
				continue;
			}
			Tally tally = tallies.computeIfAbsent(key, k -> new Tally());
			if (tally.name == null || supported)
			{
				tally.name = record.getName();
			}
			if (supported)
			{
				tally.iconItemId = supportedIcons.get(record.key());
			}
			tally.iconSpriteId = hiscoreSprite(hiscoreSprites, key);
			tally.lootKills += record.getKills();
			if (record.getFirst() > 0)
			{
				tally.first = Math.min(tally.first, record.getFirst());
			}
			tally.last = Math.max(tally.last, record.getLast());
			tally.recordKeys.add(record.key());
			record.getDrops().forEach((itemId, quantity) -> tally.drops.merge(itemId, quantity, Integer::sum));
		}
		return tallies;
	}

	/**
	 * Each boss the Loot Tracker has loot for, whether or not this plugin tracks it; the arguments are {@link #of}'s.
	 */
	public static List<BossRecord> bossRecords(Map<String, Integer> killCounts, List<Record> records,
		Map<String, String> hiscoreBosses, Map<String, Integer> hiscoreSprites, Map<String, Integer> supportedIcons)
	{
		List<BossRecord> bosses = new ArrayList<>();
		Map<String, Integer> counts = counts(killCounts);
		for (Map.Entry<String, Tally> e : tallies(counts, records, hiscoreBosses, hiscoreSprites, supportedIcons).entrySet())
		{
			Tally tally = e.getValue();
			bosses.add(new BossRecord(tally.name, tally.iconItemId, tally.iconItemId > 0 ? 0 : tally.iconSpriteId,
				Collections.unmodifiableSet(tally.recordKeys), tally.lootKills,
				counts.get(e.getKey()), tally.first == Long.MAX_VALUE ? 0 : tally.first, tally.last, Collections.unmodifiableMap(tally.drops)));
		}
		return bosses;
	}

	/**
	 * @param killCounts     Chat Commands' saved counts by name: bosses, but also agility laps and the like
	 * @param personalBests  Chat Commands' saved best times in seconds, by name
	 * @param records        the Loot Tracker's NPC and event records
	 * @param hiscoreBosses  the bosses on the hiscores, {@link #key} to name: what tells a boss's count from a lap count
	 * @param hiscoreSprites those bosses' icons on the hiscores, {@link #key} to sprite: the icon of a boss this plugin
	 *                       doesn't track
	 * @param supportedIcons the icon of each boss this plugin tracks, by its Loot Tracker key; these always count
	 * @param pets           pet item ids
	 * @param prices         an item's price today; 0 for one that can't be traded
	 * @return the card, or null when RuneLite has no boss kill or loot for the account
	 */
	public static AllTimePvm of(Map<String, Integer> killCounts, Map<String, Double> personalBests, List<Record> records,
		Map<String, String> hiscoreBosses, Map<String, Integer> hiscoreSprites, Map<String, Integer> supportedIcons,
		List<Integer> pets, IntToLongFunction prices,
		IntFunction<String> names, String playerName, long now)
	{
		return of(killCounts, personalBests, records, hiscoreBosses, hiscoreSprites, supportedIcons, pets, prices, names, playerName, now,
			Collections.emptyList());
	}

	/**
	 * @param luck each tracked boss's all-time luck on uniques, for the luckiest and the driest; the others as above
	 */
	public static AllTimePvm of(Map<String, Integer> killCounts, Map<String, Double> personalBests, List<Record> records,
		Map<String, String> hiscoreBosses, Map<String, Integer> hiscoreSprites, Map<String, Integer> supportedIcons,
		List<Integer> pets, IntToLongFunction prices,
		IntFunction<String> names, String playerName, long now, List<Luck> luck)
	{
		Map<String, Integer> counts = counts(killCounts);
		Map<String, Tally> tallies = tallies(counts, records, hiscoreBosses, hiscoreSprites, supportedIcons);
		for (String key : counts.keySet())
		{
			String name = hiscoreName(hiscoreBosses, key);
			if (!tallies.containsKey(key) && name != null)
			{
				// Killed, but the Loot Tracker has nothing (it wasn't on, or the record is over a year old)
				Tally tally = new Tally();
				tally.name = name;
				tally.iconSpriteId = hiscoreSprite(hiscoreSprites, key);
				tallies.put(key, tally);
			}
		}
		if (tallies.isEmpty())
		{
			return null;
		}

		List<Boss> bosses = new ArrayList<>();
		Map<Integer, DropLine> drops = new HashMap<>();
		long since = Long.MAX_VALUE;
		long loot = 0;
		int lootKills = 0;
		int kills = 0;
		for (Map.Entry<String, Tally> e : tallies.entrySet())
		{
			Tally tally = e.getValue();
			long bossLoot = 0;
			int best = tally.iconItemId;
			long bestPrice = 0;
			for (Map.Entry<Integer, Integer> drop : tally.drops.entrySet())
			{
				long price = prices.applyAsLong(drop.getKey());
				bossLoot += price * drop.getValue();
				if (price <= 0)
				{
					continue;
				}
				if (tally.iconItemId == 0 && price > bestPrice)
				{
					best = drop.getKey();
					bestPrice = price;
				}
				DropLine seen = drops.get(drop.getKey());
				if (seen == null || drop.getValue() > seen.getCount())
				{
					// The same item from two bosses: counted together, named for the boss that gave more
					drops.put(drop.getKey(), new DropLine(drop.getKey(), names.apply(drop.getKey()),
						drop.getValue() + (seen == null ? 0 : seen.getCount()), price, tally.name));
				}
				else
				{
					drops.put(drop.getKey(), new DropLine(seen.getItemId(), seen.getItemName(), seen.getCount() + drop.getValue(),
						price, seen.getBossName()));
				}
			}
			Boss boss = new Boss(tally.name, best, tally.iconItemId > 0 ? 0 : tally.iconSpriteId, counts.get(e.getKey()), tally.lootKills,
				bossLoot, personalBests.get(e.getKey()));
			bosses.add(boss);
			since = Math.min(since, tally.first);
			loot += bossLoot;
			lootKills += tally.lootKills;
			kills += boss.kills();
		}

		List<Boss> topLoot = new ArrayList<>();
		for (Boss boss : bosses)
		{
			if (boss.getLoot() > 0)
			{
				topLoot.add(boss);
			}
		}
		topLoot.sort(Comparator.comparingLong(Boss::getLoot).reversed().thenComparing(Boss::getName));
		List<Boss> mostKilled = new ArrayList<>(bosses);
		mostKilled.sort(Comparator.comparingInt(Boss::kills).reversed().thenComparing(Boss::getName));
		// By what all of an item came to; a drop worth remembering before any amount of supplies
		List<DropLine> biggest = new ArrayList<>(drops.values());
		biggest.sort(Comparator.comparing((DropLine drop) -> drop.getPriceEach() < NOTABLE_DROP)
			.thenComparing(Comparator.comparingLong(DropLine::total).reversed())
			.thenComparing(DropLine::getItemName, Comparator.nullsLast(Comparator.naturalOrder()))
			.thenComparingInt(DropLine::getItemId));

		return AllTimePvm.builder()
			.playerName(playerName)
			.since(since == Long.MAX_VALUE ? null : since)
			.kills(kills)
			.bosses(bosses.size())
			.loot(loot)
			.lootKills(lootKills)
			.topLoot(first(topLoot, TOP))
			.mostKilled(first(mostKilled, TOP))
			.biggestDrops(first(biggest, DROPS))
			.topDrop(drops.values().stream().max(Comparator.comparingLong(DropLine::getPriceEach)
				.thenComparing(DropLine::getItemId, Comparator.reverseOrder())).orElse(null))
			.highlights(highlights(bosses, biggest, luck))
			.pets(new ArrayList<>(pets))
			.petNames(petNames(pets, names))
			.createdAt(now)
			.build();
	}

	/**
	 * The pets' names as the game names their items, in the pets' order.
	 */
	static Map<Integer, String> petNames(List<Integer> pets, IntFunction<String> names)
	{
		Map<Integer, String> named = new LinkedHashMap<>();
		for (int pet : pets)
		{
			String name = names.apply(pet);
			if (name != null && !name.isEmpty() && !"null".equalsIgnoreCase(name))
			{
				named.put(pet, name);
			}
		}
		return named;
	}

	/**
	 * What stands out over everything RuneLite has kept: the boss luck was best and worst at, the one that gave most a
	 * kill, and the drop had most often. Each only when there is one worth a line.
	 */
	private static List<Highlight> highlights(List<Boss> bosses, List<DropLine> drops, List<Luck> luck)
	{
		List<Highlight> lines = new ArrayList<>();
		Luck luckiest = null;
		Luck driest = null;
		for (Luck boss : luck)
		{
			LuckTier tier = LuckTier.of(boss.getAtMost(), boss.getAtLeast(), boss.getExpected(), 0);
			if ((tier == LuckTier.LUCKY || tier == LuckTier.LUCKY_AS_RUCK) && (luckiest == null || boss.getAtLeast() < luckiest.getAtLeast()))
			{
				luckiest = boss;
			}
			if ((tier == LuckTier.DRY || tier == LuckTier.DRY_AS_RUCK) && (driest == null || boss.getAtMost() < driest.getAtMost()))
			{
				driest = boss;
			}
		}
		if (luckiest != null)
		{
			lines.add(new Highlight(Highlight.Kind.LUCKIEST, luckiest.getName(), null, luckiest.getReceived(), luckiest.getExpected(),
				luckiest.getAtLeast()));
		}
		if (driest != null)
		{
			lines.add(new Highlight(Highlight.Kind.DRIEST, driest.getName(), null, driest.getReceived(), driest.getExpected(),
				driest.getAtMost()));
		}
		Boss richest = null;
		for (Boss boss : bosses)
		{
			if (boss.getLootKills() >= MIN_RATED_KILLS && boss.lootPerKill() > 0
				&& (richest == null || boss.lootPerKill() > richest.lootPerKill()))
			{
				richest = boss;
			}
		}
		if (richest != null)
		{
			lines.add(new Highlight(Highlight.Kind.LOOT_PER_KILL, richest.getName(), null, richest.lootPerKill(), 0, 0,
				richest.getIconItemId(), richest.getIconSpriteId()));
		}
		DropLine most = null;
		for (DropLine drop : drops)
		{
			if (drop.getPriceEach() >= NOTABLE_DROP && drop.getCount() > 1
				&& (most == null || drop.getCount() > most.getCount() || drop.getCount() == most.getCount() && drop.total() > most.total()))
			{
				most = drop;
			}
		}
		if (most != null)
		{
			lines.add(new Highlight(Highlight.Kind.MOST_OF_ONE, most.getItemName(), most.getBossName(), most.getCount(), 0, 0,
				most.getItemId(), 0));
		}
		return lines;
	}

	/**
	 * The hiscores list "Lunar Chests" where the kill count is saved as "lunar chest".
	 */
	private static String hiscoreName(Map<String, String> hiscoreBosses, String key)
	{
		String name = hiscoreBosses.get(key);
		return name != null ? name : hiscoreBosses.get(key + "s");
	}

	private static int hiscoreSprite(Map<String, Integer> hiscoreSprites, String key)
	{
		Integer sprite = hiscoreSprites.get(key);
		if (sprite == null)
		{
			sprite = hiscoreSprites.get(key + "s");
		}
		return sprite == null ? 0 : Math.max(0, sprite);
	}

	private static <T> List<T> first(List<T> list, int n)
	{
		return new ArrayList<>(list.subList(0, Math.min(n, list.size())));
	}
}
