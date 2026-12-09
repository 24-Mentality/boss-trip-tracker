package com.bosstriptracker.view;

import com.bosstriptracker.boss.AllTimeSource;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.ExpectedDrop;
import com.bosstriptracker.boss.KillContext;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.LuckTier;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripMath;
import com.bosstriptracker.model.Valuation;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.IntToLongFunction;
import java.util.function.IntUnaryOperator;
import lombok.Builder;
import lombok.Value;

/**
 * A year or month of every boss's tracked trips on one card: time, profit, the best and worst of it. Time, costs,
 * deaths and profit are only what this plugin tracked. Loot, kills and unique counts also take in what RuneLite's Loot
 * Tracker has for a boss, tracked here or not, when that record began and ended inside the period (its loot was then
 * all earned in it; the record has no dates for single kills). Rows with nothing to say are left null or empty and not
 * drawn.
 */
@Value
@Builder(toBuilder = true)
public class Wrapped
{
	/**
	 * The bosses listed, by loot.
	 */
	public static final int TOP_BOSSES = 6;
	/**
	 * Fighting time a boss needs in the period before its GP/hr can be the best.
	 */
	public static final long MIN_BEST_BOSS_MS = 3_600_000L;
	/**
	 * A dry streak is a highlight when at most this share of players go as long without a unique.
	 */
	public static final double NOTABLE_DRY = 1 / 3.0;
	/**
	 * The most highlights a card lists: the first this many, in {@link WrappedSection}'s order, that are ticked and have
	 * something to say. More would make the image too tall to read once shared.
	 */
	public static final int MAX_HIGHLIGHTS = 8;
	/**
	 * The drops a card lists among the most valuable: an even number, so they also sit as rows of tiles.
	 */
	public static final int TOP_DROPS = 6;
	/**
	 * Doses in a full potion: what doses are counted in to say how many potions were drunk.
	 */
	public static final int DOSES = 4;
	/**
	 * A record's kills can run this far short of the kill count and the boss still be new in the period.
	 */
	private static final double NEW_BOSS_SLACK = 0.1;

	/**
	 * RuneLite's Loot Tracker records, for {@link #of}.
	 */
	@Value
	public static class Records
	{
		public static final Records NONE = new Records(Collections.emptyList(), id -> 0, id -> id);

		List<AllTimePvm.BossRecord> bosses;
		/**
		 * An item's price today; 0 for one that can't be traded.
		 */
		IntToLongFunction prices;
		/**
		 * A bank note to its item, as the records' drops already are.
		 */
		IntUnaryOperator canonical;
	}

	/**
	 * A boss's loot in the period, tracked trips and RuneLite's record together.
	 */
	@Value
	public static class LootLine
	{
		String name;
		/**
		 * The icon of a boss this plugin tracks, else the boss's dearest drop.
		 */
		int iconItemId;
		/**
		 * The boss's icon on the hiscores, drawn in place of the item's when there is one; 0 for a boss this plugin
		 * tracks or one that isn't on the hiscores.
		 */
		int iconSpriteId;
		long loot;
		int kills;
		/**
		 * How many of the kills were on tracked trips.
		 */
		int trackedKills;
		Words words;
		/**
		 * Time fighting and net profit on tracked trips; 0 for a boss with none.
		 */
		long activeMs;
		long net;

		public long gpPerHour()
		{
			return TripMath.gpPerHour(net, activeMs);
		}

		/**
		 * Some of it is from RuneLite's Loot Tracker and not from tracked trips.
		 */
		public boolean hasRecordLoot()
		{
			return trackedKills < kills;
		}
	}

	/**
	 * One of the optional highlights: what it says is in whichever fields its section uses, the rest left null or 0.
	 */
	@Value
	@Builder
	public static class Fact
	{
		WrappedSection section;
		/**
		 * The boss, item or other thing it is about.
		 */
		String name;
		/**
		 * A second name, such as the boss an item came from, or a unit ("doses").
		 */
		String detail;
		int itemId;
		Long at;
		LocalDate day;
		/**
		 * Its figure: coins, a count or milliseconds.
		 */
		long amount;
		Words words;
		/**
		 * A chance, a share or an expected count.
		 */
		double chance;
		LuckTier tier;
		List<String> names;
		/**
		 * A second figure, such as the loot a cost is set against.
		 */
		long other;
		/**
		 * For luck: the share of players this lucky or luckier, negative for the share this dry or drier; 0 in between.
		 */
		double tail;
	}

	/**
	 * One boss's history, for {@link #of}.
	 */
	@Value
	public static class Source
	{
		BossDefinition boss;
		List<Trip> trips;
		/**
		 * How many of each followed drop the account has ever had, from RuneLite's Loot Tracker and the boss's
		 * Collection Log page; null when neither is known.
		 */
		Map<Integer, Integer> everReceived;

		public Source(BossDefinition boss, List<Trip> trips)
		{
			this(boss, trips, null);
		}

		public Source(BossDefinition boss, List<Trip> trips, Map<Integer, Integer> everReceived)
		{
			this.boss = boss;
			this.trips = trips;
			this.everReceived = everReceived;
		}
	}

	@Value
	public static class BossLine
	{
		String name;
		int iconItemId;
		long activeMs;
		int kills;
		Words words;
		long net;

		public long gpPerHour()
		{
			return TripMath.gpPerHour(net, activeMs);
		}
	}

	@Value
	public static class TripLine
	{
		String bossName;
		long startedAt;
		long net;
		LocalDate day;
	}

	/**
	 * The least likely run of kills without a unique.
	 */
	@Value
	public static class Streak
	{
		String bossName;
		int kills;
		Words words;
		/**
		 * The chance of going that many kills without a unique.
		 */
		double chance;
	}

	/**
	 * A drop or pet received in the period, every one of the item together.
	 */
	@Value
	public static class Drop
	{
		int itemId;
		/**
		 * Null when the name isn't known.
		 */
		String itemName;
		/**
		 * The boss it came from; null for a pet.
		 */
		String bossName;
		int count;
		/**
		 * What all of them were worth: at the price recorded for those on tracked trips, at today's for those only
		 * RuneLite's Loot Tracker has. 0 for a pet.
		 */
		long value;
	}

	/**
	 * The most valuable single drop of the period.
	 */
	@Value
	public static class DropLine
	{
		int itemId;
		/**
		 * Null when the name isn't known.
		 */
		String itemName;
		String bossName;
		long value;
		/**
		 * When it dropped and the kill count then, for a drop on a tracked trip; null for one only RuneLite's Loot
		 * Tracker has, which keeps no dates.
		 */
		Long at;
		Integer killCount;
	}

	/**
	 * The boss died at most.
	 */
	@Value
	public static class BossDeaths
	{
		String bossName;
		int deaths;
	}

	String title;
	/**
	 * The period covered: its first day, and the first day after it.
	 */
	LocalDate from;
	LocalDate until;
	boolean year;
	/**
	 * Null when names are turned off or unknown.
	 */
	String playerName;
	/**
	 * When tracking began, if that was inside the period (the card then covers less than all of it); else null.
	 */
	Long trackedSince;
	/**
	 * What the tracked trips' loot is valued at, as a sentence without its full stop ("Tracked loot at the GE price when
	 * it dropped"), for the footnote; null to leave it unsaid.
	 */
	String valuedAt;
	int trips;
	long activeMs;
	/**
	 * "kills" to 1,204, "raids" to 31: each boss's count under its own word, most first.
	 */
	Map<String, Integer> units;
	long loot;
	long costs;
	long net;
	int deaths;
	/**
	 * The account's combat achievement tasks done when the card was made, from the game's own count (not those done in
	 * the period: the game keeps no dates); 0 when it wasn't sent.
	 */
	int combatTasks;
	/**
	 * Loot and kills outside the tracked trips, from RuneLite's Loot Tracker records that fall wholly inside the period;
	 * the loot at today's prices. 0 when there are none.
	 */
	long recordLoot;
	int recordKills;
	/**
	 * By loot, most first: the tracked trips', and what RuneLite's records add to them.
	 */
	@Builder.Default
	List<LootLine> lootByBoss = Collections.emptyList();
	/**
	 * The optional highlights that have something to say, in {@link WrappedSection}'s order.
	 */
	@Builder.Default
	List<Fact> facts = Collections.emptyList();
	/**
	 * Highest net GP/hr among bosses with a kill and {@link #MIN_BEST_BOSS_MS} of fighting; null if none.
	 */
	BossLine bestBoss;
	TripLine bestTrip;
	DropLine biggestDrop;
	BossDeaths mostDeaths;
	Streak driest;
	/**
	 * The drops that came to most, every one of an item together, among those worth {@link AllTimePvm#NOTABLE_DROP}
	 * or more each; at most {@link #TOP_DROPS}. The all-time card's list for the period.
	 */
	@Builder.Default
	List<Drop> topDrops = Collections.emptyList();
	/**
	 * Draw the most valuable drops as tiles, not as a list.
	 */
	boolean dropTiles;
	List<Drop> pets;
	/**
	 * The icon of the boss fought longest, for the card's header; 0 for none.
	 */
	int iconItemId;
	long createdAt;

	public boolean hasRecords()
	{
		return recordLoot > 0 || recordKills > 0;
	}

	/**
	 * Tracked loot and the records' together.
	 */
	public long allLoot()
	{
		return loot + recordLoot;
	}

	/**
	 * Everything completed on tracked trips, whatever each boss counts in.
	 */
	public int trackedKills()
	{
		return units.values().stream().mapToInt(Integer::intValue).sum();
	}

	public int allKills()
	{
		return trackedKills() + recordKills;
	}

	public int petCount()
	{
		return pets.stream().mapToInt(Drop::getCount).sum();
	}

	/**
	 * @return this card saying what its tracked loot is valued at
	 */
	public Wrapped withValuedAt(String valuedAt)
	{
		return toBuilder().valuedAt(valuedAt).build();
	}

	public Wrapped withDropTiles(boolean tiles)
	{
		return tiles == dropTiles ? this : toBuilder().dropTiles(tiles).build();
	}

	/**
	 * @return this card with more highlights, such as hiscore ranks looked up after it was made
	 */
	public Wrapped withFacts(List<Fact> more)
	{
		if (more == null || more.isEmpty())
		{
			return this;
		}
		// One fact to a section: a newer one takes the older one's place
		List<Fact> all = new ArrayList<>(facts);
		for (Fact fact : more)
		{
			all.removeIf(had -> had.getSection() == fact.getSection());
		}
		all.addAll(more);
		all.sort(Comparator.comparing(Fact::getSection));
		return toBuilder().facts(all).build();
	}

	private Fact fact(WrappedSection section)
	{
		for (Fact fact : facts)
		{
			if (fact.getSection() == section)
			{
				return fact;
			}
		}
		return null;
	}

	/**
	 * What a highlight is about, as keys: two highlights that share one tell the same story (the trip that was the
	 * best is also the day that was the best; the supply most was spent on is also the one with most charges used).
	 */
	Set<String> stories(WrappedSection section)
	{
		Set<String> keys = new HashSet<>();
		Fact fact = fact(section);
		switch (section)
		{
			case BEST_TRIP:
				if (bestTrip != null)
				{
					keys.add("trip:" + bestTrip.getStartedAt());
					keys.add("day:" + bestTrip.getDay());
				}
				break;
			case BIGGEST_DROP:
				if (biggestDrop != null)
				{
					keys.add("unique:" + biggestDrop.getItemId());
				}
				break;
			case BEST_MONTH:
				if (fact != null && WrappedFacts.DAY_OF_MONTH.equals(fact.getDetail()))
				{
					keys.add("day:" + fact.getDay());
				}
				break;
			case BEST_DAY:
				if (fact != null)
				{
					keys.add("day:" + fact.getDay());
				}
				break;
			case BEST_TRIP_RATE:
			case BIGGEST_TRIP:
				if (fact != null)
				{
					keys.add("trip:" + fact.getAt());
				}
				break;
			case MOST_USED_SUPPLY:
			case SUPPLY_BILL:
			case CHARGES_USED:
				if (fact != null)
				{
					keys.add("item:" + fact.getItemId());
				}
				break;
			case MOST_OF_ONE_UNIQUE:
				if (fact != null)
				{
					keys.add("unique:" + fact.getItemId());
				}
				break;
			case RANK_GAINED:
			case BEST_RANK:
				if (fact != null)
				{
					keys.add("rank:" + fact.getName());
				}
				break;
			default:
				break;
		}
		return keys;
	}

	/**
	 * The highlights a card lists: of those with something to say, in {@link WrappedSection}'s order, the first
	 * {@link #MAX_HIGHLIGHTS} that don't tell a story an earlier one told. One that repeats gives its place to the next.
	 *
	 * @param available the highlights with something to say
	 */
	public List<WrappedSection> listed(Collection<WrappedSection> available)
	{
		List<WrappedSection> ordered = new ArrayList<>(available);
		Collections.sort(ordered);
		List<WrappedSection> listed = new ArrayList<>();
		// The drop of the period has its own place on the card: no highlight tells its story again
		Set<String> told = new HashSet<>(stories(WrappedSection.BIGGEST_DROP));
		for (WrappedSection section : ordered)
		{
			Set<String> stories = stories(section);
			if (section == WrappedSection.BIGGEST_DROP || listed.size() >= MAX_HIGHLIGHTS || !Collections.disjoint(told, stories))
			{
				continue;
			}
			told.addAll(stories);
			listed.add(section);
		}
		return listed;
	}

	/**
	 * @return this card without the sections left off
	 */
	public Wrapped without(Set<WrappedSection> hidden)
	{
		WrappedBuilder card = toBuilder();
		if (hidden.contains(WrappedSection.LOOT_BY_BOSS))
		{
			card.lootByBoss(Collections.emptyList());
		}
		List<Fact> kept = new ArrayList<>();
		for (Fact fact : facts)
		{
			if (!hidden.contains(fact.getSection()))
			{
				kept.add(fact);
			}
		}
		card.facts(kept);
		if (hidden.contains(WrappedSection.BEST_BOSS))
		{
			card.bestBoss(null);
		}
		if (hidden.contains(WrappedSection.BEST_TRIP))
		{
			card.bestTrip(null);
		}
		if (hidden.contains(WrappedSection.BIGGEST_DROP))
		{
			card.biggestDrop(null);
		}
		if (hidden.contains(WrappedSection.MOST_DEATHS))
		{
			card.mostDeaths(null);
		}
		if (hidden.contains(WrappedSection.DRIEST_STREAK))
		{
			card.driest(null);
		}
		if (hidden.contains(WrappedSection.UNIQUES))
		{
			card.topDrops(Collections.emptyList()).pets(Collections.emptyList());
		}
		return card.build();
	}

	/**
	 * @param sources   every boss with its trips
	 * @param itemNames an item's name, for the biggest drop; may return null
	 * @return the card, or null when the period has fewer finished trips than it needs
	 */
	public static Wrapped of(List<Source> sources, WrappedPeriod period, ZoneId zone, String playerName, long now,
		IntFunction<String> itemNames)
	{
		return of(sources, Records.NONE, period, zone, playerName, now, itemNames, id -> false);
	}

	public static Wrapped of(List<Source> sources, Records records, WrappedPeriod period, ZoneId zone, String playerName, long now,
		IntFunction<String> itemNames)
	{
		return of(sources, records, period, zone, playerName, now, itemNames, id -> false);
	}

	/**
	 * @param records RuneLite's Loot Tracker records; those wholly inside the period add their loot, kills and uniques
	 * @param food    whether an item is food, for the most used food or potion
	 */
	public static Wrapped of(List<Source> sources, Records records, WrappedPeriod period, ZoneId zone, String playerName, long now,
		IntFunction<String> itemNames, IntPredicate food)
	{
		Map<BossDefinition, Tracked> tracked = new LinkedHashMap<>();
		long firstEver = Long.MAX_VALUE;
		int trips = 0;
		long activeMs = 0;
		long loot = 0;
		long costs = 0;
		int deaths = 0;
		Map<String, Integer> units = new LinkedHashMap<>();
		List<BossLine> bosses = new ArrayList<>();
		TripLine bestTrip = null;
		DropLine biggestDrop = null;
		BossDeaths mostDeaths = null;
		Streak driest = null;
		Map<Integer, UniqueTally> uniques = new LinkedHashMap<>();
		Map<Integer, UniqueTally> drops = new LinkedHashMap<>();
		Map<Integer, Integer> pets = new LinkedHashMap<>();

		for (Source source : sources)
		{
			BossDefinition boss = source.getBoss();
			Words words = Words.of(boss);
			List<Trip> inPeriod = new ArrayList<>();
			for (Trip trip : source.getTrips())
			{
				firstEver = Math.min(firstEver, trip.getStartedAt());
				if (!trip.isOpen() && period.contains(day(trip.getStartedAt(), zone)))
				{
					inPeriod.add(trip);
				}
			}
			Tracked mine = new Tracked(inPeriod);
			tracked.put(boss, mine);
			if (inPeriod.isEmpty())
			{
				continue;
			}
			inPeriod.sort(Comparator.comparingLong(Trip::getStartedAt));

			long bossMs = 0;
			long bossNet = 0;
			int bossKills = 0;
			int bossDeaths = 0;
			for (Trip trip : inPeriod)
			{
				long net = TripMath.netProfit(trip);
				trips++;
				bossMs += trip.getActiveMs();
				bossNet += net;
				bossKills += trip.getKills().size();
				loot += TripMath.lootValue(trip);
				mine.loot += TripMath.lootValue(trip);
				costs += TripMath.totalCost(trip);
				deaths += trip.getDeaths().size();
				bossDeaths += trip.getDeaths().size();
				if (!trip.getKills().isEmpty() && (bestTrip == null || net > bestTrip.getNet()))
				{
					bestTrip = new TripLine(boss.getDisplayName(), trip.getStartedAt(), net, day(trip.getStartedAt(), zone));
				}
				for (Kill kill : trip.getKills())
				{
					for (ItemEntry entry : kill.getLoot())
					{
						long value = Valuation.RECORDED.loot(entry);
						if (value > 0 && (biggestDrop == null || value > biggestDrop.getValue()))
						{
							biggestDrop = new DropLine(entry.getItemId(), itemNames.apply(entry.getItemId()),
								boss.getDisplayName(), value, kill.getEndedAt() > 0 ? kill.getEndedAt() : null, kill.getKillCount());
						}
						if (value > 0)
						{
							drops.computeIfAbsent(records.getCanonical().applyAsInt(entry.getItemId()), UniqueTally::new)
								.add(boss.getDisplayName(), (int) entry.getQuantity(), value);
						}
						if (boss.isUnique(entry.getItemId()))
						{
							uniques.computeIfAbsent(entry.getItemId(), UniqueTally::new)
								.add(boss.getDisplayName(), (int) entry.getQuantity(), value);
						}
					}
					ExpectedDrop pet = boss.getPet();
					if (kill.isPet() && pet != null)
					{
						pets.merge(pet.getItemId(), 1, Integer::sum);
					}
				}
			}
			mine.kills = bossKills;
			mine.activeMs = bossMs;
			mine.net = bossNet;
			activeMs += bossMs;
			if (bossDeaths > 0 && (mostDeaths == null || bossDeaths > mostDeaths.getDeaths()))
			{
				mostDeaths = new BossDeaths(boss.getDisplayName(), bossDeaths);
			}
			if (bossKills > 0)
			{
				units.merge(words.units(), bossKills, Integer::sum);
			}
			bosses.add(new BossLine(boss.getDisplayName(), boss.getIconItemId(), bossMs, bossKills, words, bossNet));

			Streak streak = driest(boss, inPeriod);
			if (streak != null && (driest == null || streak.getChance() < driest.getChance()))
			{
				driest = streak;
			}
		}
		if (trips < period.getMinTrips())
		{
			return null;
		}

		// RuneLite's records that fall wholly inside the period: what they hold beyond the tracked trips
		long recordLoot = 0;
		int recordKills = 0;
		Map<String, LootTally> lootLines = new LinkedHashMap<>();
		tracked.forEach((boss, mine) ->
		{
			if (!mine.trips.isEmpty())
			{
				LootTally line = lootLines.computeIfAbsent(boss.getDisplayName(), LootTally::new);
				line.iconItemId = boss.getIconItemId();
				line.words = Words.of(boss);
				line.loot = mine.loot;
				line.kills = mine.kills;
				line.trackedKills = mine.kills;
				line.activeMs = mine.activeMs;
				line.net = mine.net;
			}
		});
		for (AllTimePvm.BossRecord record : records.getBosses())
		{
			if (record.getFirst() <= 0 || record.getLast() <= 0 || !period.contains(day(record.getFirst(), zone))
				|| !period.contains(day(record.getLast(), zone)))
			{
				// Some of it may be from another year, and nothing says how much
				continue;
			}
			BossDefinition boss = bossOf(record, tracked.keySet());
			Tracked mine = boss == null ? null : tracked.get(boss);
			String name = boss != null ? boss.getDisplayName() : record.getName();
			LootTally line = lootLines.computeIfAbsent(name, LootTally::new);
			if (boss != null)
			{
				line.iconItemId = boss.getIconItemId();
				line.words = Words.of(boss);
				mine.since(record.getFirst(), records.getCanonical());
			}
			else
			{
				line.iconSpriteId = record.getIconSpriteId();
			}
			int inRecord = record.getKills() * (boss == null ? 1 : boss.recordKillUnits());
			int extraKills = Math.max(0, inRecord - (mine == null ? 0 : mine.poolKills));
			if (mine != null)
			{
				mine.poolKills = Math.max(0, mine.poolKills - inRecord);
			}
			long extraLoot = 0;
			long dearest = 0;
			for (Map.Entry<Integer, Integer> drop : record.getDrops().entrySet())
			{
				int itemId = drop.getKey();
				long had = mine == null ? 0 : mine.pool.getOrDefault(itemId, 0L);
				long extra = Math.max(0, drop.getValue() - had);
				if (mine != null && had > 0)
				{
					mine.pool.put(itemId, Math.max(0, had - drop.getValue()));
				}
				if (extra <= 0)
				{
					continue;
				}
				long price = records.getPrices().applyAsLong(itemId);
				extraLoot += extra * price;
				if (boss != null && boss.isUnique(itemId))
				{
					uniques.computeIfAbsent(itemId, UniqueTally::new).add(name, (int) extra, extra * price);
				}
				if (price > dearest)
				{
					dearest = price;
					if (line.iconItemId == 0 || line.fromDrop)
					{
						line.iconItemId = itemId;
						line.fromDrop = true;
					}
				}
				if (price > 0 && (biggestDrop == null || price > biggestDrop.getValue()))
				{
					biggestDrop = new DropLine(itemId, itemNames.apply(itemId), name, price, null, null);
				}
				if (price > 0)
				{
					drops.computeIfAbsent(itemId, UniqueTally::new).add(name, (int) extra, extra * price);
				}
			}
			line.loot += extraLoot;
			line.kills += extraKills;
			recordLoot += extraLoot;
			recordKills += extraKills;
		}
		List<Fact> facts = new ArrayList<>(WrappedFacts.of(sources, period, zone, itemNames, food));
		// Bosses whose record began in the period, and holds about every kill the game has counted: first killed in it
		List<AllTimePvm.BossRecord> fresh = new ArrayList<>();
		for (AllTimePvm.BossRecord record : records.getBosses())
		{
			BossDefinition boss = bossOf(record, tracked.keySet());
			int inRecord = record.getKills() * (boss == null ? 1 : boss.recordKillUnits());
			if (record.getFirst() > 0 && period.contains(day(record.getFirst(), zone))
				&& (record.getKillCount() == null || record.getKillCount() <= inRecord * (1 + NEW_BOSS_SLACK)))
			{
				fresh.add(record);
			}
		}
		if (!fresh.isEmpty())
		{
			fresh.sort(Comparator.comparingInt(AllTimePvm.BossRecord::getKills).reversed().thenComparing(AllTimePvm.BossRecord::getName));
			List<String> names = new ArrayList<>();
			for (AllTimePvm.BossRecord record : fresh)
			{
				// Under the Loot Tracker's own name: Phosani's Nightmare and The Nightmare are two records of one boss here
				names.add(record.getName());
			}
			facts.add(Fact.builder().section(WrappedSection.NEW_BOSSES).names(names).amount(names.size()).build());
		}
		if (costs > 0 && loot > 0)
		{
			facts.add(Fact.builder().section(WrappedSection.RETURN_ON_SUPPLIES).amount(costs).other(loot).chance((double) loot / costs)
				.build());
		}
		UniqueTally most = null;
		for (UniqueTally unique : uniques.values())
		{
			if (unique.count > 1 && (most == null || unique.count > most.count || unique.count == most.count && unique.value > most.value))
			{
				most = unique;
			}
		}
		if (most != null)
		{
			facts.add(Fact.builder().section(WrappedSection.MOST_OF_ONE_UNIQUE).itemId(most.itemId).name(itemNames.apply(most.itemId))
				.detail(most.bossName).amount(most.count).build());
		}
		facts.sort(Comparator.comparing(Fact::getSection));

		// One list of the bosses: what each gave, and for those on tracked trips how long it took
		List<LootLine> lootByBoss = new ArrayList<>();
		for (LootTally line : lootLines.values())
		{
			if (line.loot > 0 || line.activeMs > 0)
			{
				lootByBoss.add(new LootLine(line.name, line.iconItemId, line.iconSpriteId, line.loot, line.kills, line.trackedKills,
					line.words, line.activeMs, line.net));
			}
		}
		lootByBoss.sort(Comparator.comparingLong(LootLine::getLoot).reversed()
			.thenComparing(Comparator.comparingLong(LootLine::getActiveMs).reversed()).thenComparing(LootLine::getName));
		lootByBoss = new ArrayList<>(lootByBoss.subList(0, Math.min(TOP_BOSSES, lootByBoss.size())));

		BossLine bestBoss = null;
		for (BossLine boss : bosses)
		{
			if (boss.getKills() > 0 && boss.getActiveMs() >= MIN_BEST_BOSS_MS
				&& (bestBoss == null || boss.gpPerHour() > bestBoss.gpPerHour()))
			{
				bestBoss = boss;
			}
		}
		bosses.sort(Comparator.comparingLong(BossLine::getActiveMs).reversed());
		List<Drop> topDrops = new ArrayList<>();
		for (UniqueTally drop : drops.values())
		{
			// As the all-time card lists them: a drop worth remembering apiece, never an amount of coins or supplies
			if (drop.value >= AllTimePvm.NOTABLE_DROP * Math.max(1, drop.count))
			{
				topDrops.add(new Drop(drop.itemId, itemNames.apply(drop.itemId), drop.bossName, drop.count, drop.value));
			}
		}
		// By what all of an item came to
		topDrops.sort(Comparator.comparingLong(Drop::getValue).reversed().thenComparingInt(Drop::getItemId));
		List<Drop> petDrops = new ArrayList<>();
		pets.forEach((itemId, count) -> petDrops.add(new Drop(itemId, itemNames.apply(itemId), null, count, 0)));
		Map<String, Integer> sortedUnits = new LinkedHashMap<>();
		units.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
			.forEach(e -> sortedUnits.put(e.getKey(), e.getValue()));

		return Wrapped.builder()
			.title(period.title())
			.from(period.getFrom())
			.until(period.getUntil())
			.year(period.isYear())
			.playerName(playerName)
			.trackedSince(firstEver != Long.MAX_VALUE && period.contains(day(firstEver, zone)) ? firstEver : null)
			.trips(trips)
			.activeMs(activeMs)
			.units(sortedUnits)
			.loot(loot)
			.costs(costs)
			.net(loot - costs)
			.deaths(deaths)
			.recordLoot(recordLoot)
			.recordKills(recordKills)
			.lootByBoss(lootByBoss)
			.facts(facts)
			.bestBoss(bestBoss)
			.bestTrip(bestTrip)
			.biggestDrop(biggestDrop)
			.mostDeaths(mostDeaths)
			.driest(driest)
			.topDrops(new ArrayList<>(topDrops.subList(0, Math.min(TOP_DROPS, topDrops.size()))))
			.pets(petDrops)
			.iconItemId(bosses.isEmpty() ? 0 : bosses.get(0).getIconItemId())
			.createdAt(now)
			.build();
	}

	/**
	 * A boss's tracked trips in the period, and what of them a Loot Tracker record already holds.
	 */
	private static final class Tracked
	{
		final List<Trip> trips;
		long loot;
		int kills;
		long activeMs;
		long net;
		/**
		 * The tracked kills and loot (by item, notes as their items) not yet set against a record; null until one is.
		 */
		Map<Integer, Long> pool;
		int poolKills;

		Tracked(List<Trip> trips)
		{
			this.trips = trips;
		}

		/**
		 * Fills the pool with the tracked kills since a record began: those are the ones the record also has.
		 */
		void since(long first, IntUnaryOperator canonical)
		{
			if (pool != null)
			{
				return;
			}
			pool = new HashMap<>();
			for (Trip trip : trips)
			{
				for (Kill kill : trip.getKills())
				{
					if (kill.getEndedAt() < first)
					{
						continue;
					}
					poolKills++;
					for (ItemEntry entry : kill.getLoot())
					{
						pool.merge(canonical.applyAsInt(entry.getItemId()), entry.getQuantity(), Long::sum);
					}
				}
			}
		}
	}

	/**
	 * One unique's count and worth in the period, from whichever bosses gave it.
	 */
	private static final class UniqueTally
	{
		final int itemId;
		String bossName;
		int count;
		long value;

		UniqueTally(int itemId)
		{
			this.itemId = itemId;
		}

		void add(String boss, int quantity, long worth)
		{
			count += quantity;
			value += worth;
			if (bossName == null)
			{
				bossName = boss;
			}
		}
	}

	private static final class LootTally
	{
		final String name;
		int iconItemId;
		int iconSpriteId;
		/**
		 * The icon is the dearest drop, for a boss this plugin has no icon for.
		 */
		boolean fromDrop;
		Words words = Words.KILLS;
		long loot;
		int kills;
		int trackedKills;
		long activeMs;
		long net;

		LootTally(String name)
		{
			this.name = name;
		}
	}

	/**
	 * @return the tracked boss a Loot Tracker record belongs to, or null for a boss this plugin doesn't track
	 */
	private static BossDefinition bossOf(AllTimePvm.BossRecord record, Set<BossDefinition> bosses)
	{
		for (BossDefinition boss : bosses)
		{
			for (AllTimeSource source : boss.getAllTimeSources())
			{
				if (record.getRecordKeys().contains(source.getLootTrackerKey()))
				{
					return boss;
				}
			}
		}
		return null;
	}

	/**
	 * The boss's least likely run of kills that could give a unique and didn't, among these trips; a run still going
	 * at the end counts. Null when the boss has no published rates or nothing went dry.
	 */
	static Streak driest(BossDefinition boss, List<Trip> trips)
	{
		if (!boss.hasPublishedRates())
		{
			return null;
		}
		int run = 0;
		double chance = 1;
		int worstRun = 0;
		double worstChance = 1;
		for (Trip trip : trips)
		{
			for (Kill kill : trip.getKills())
			{
				double rate = boss.countsForLuck(kill) ? boss.anyUniqueChance(KillContext.of(kill)) : 0;
				if (rate <= 0 || rate >= 1)
				{
					continue;
				}
				if (kill.getLoot().stream().anyMatch(e -> boss.isUnique(e.getItemId())))
				{
					run = 0;
					chance = 1;
					continue;
				}
				run++;
				chance *= 1 - rate;
				if (chance < worstChance)
				{
					worstChance = chance;
					worstRun = run;
				}
			}
		}
		return worstRun == 0 ? null : new Streak(boss.getDisplayName(), worstRun, Words.of(boss), worstChance);
	}

	private static LocalDate day(long at, ZoneId zone)
	{
		return Instant.ofEpochMilli(at).atZone(zone).toLocalDate();
	}
}
