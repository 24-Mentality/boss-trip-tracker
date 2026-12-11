package com.bosstriptracker.boss;

import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripEndReason;
import com.bosstriptracker.tracking.ChatPatterns;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntToLongFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.http.api.loottracker.LootRecordType;

/**
 * The Doom of Mokhaiotl. A trip is one delve run: it starts when you enter the burrow's lobby (or at "Delve level: 1"
 * if you're already there), each level completed is a "delve" (the trip's kill unit), and it ends when you claim your
 * rewards ("Claim and leave", which brings RuneLite's "Doom of Mokhaiotl" loot event), when you die (back to the lobby
 * with the run's loot forfeited) or when you leave. From the diagnostic log of 2026-10-23: two runs (levels 1 to 3
 * ending in a death, then 1 to 7 claimed); rates are from the OSRS Wiki.
 */
public final class DoomOfMokhaiotlBoss extends TableBoss
{
	public static final String ID = "doom_of_mokhaiotl";
	/**
	 * The lobby, where level 1 is also fought (not instanced); levels 2 to 5 and 6 to 7 were in these instanced
	 * regions. Deeper levels are kept in the trip by being instanced.
	 */
	public static final int LOBBY_REGION_ID = 5269;
	public static final int UPPER_LEVELS_REGION_ID = 13668;
	public static final int LOWER_LEVELS_REGION_ID = 14180;
	/**
	 * Level 9 and deeper ("deep delves") share one variant; past claims are counted as this many levels.
	 */
	public static final int DEEP_LEVEL = 9;
	public static final int PAST_RUN_LEVELS = 7;
	public static final String PAST_RUN = "run";
	/**
	 * The scoreboard's counts are saved with the Collection Log page's under this prefix and the level's variant.
	 */
	public static final String SCOREBOARD_LABEL = "Scoreboard ";
	/**
	 * The game's clock started 4 to 6 ticks after "Delve level: N" on all 9 levels in the log (5 on most).
	 */
	private static final long FIGHT_START_DELAY_MS = 5 * 600;

	/**
	 * A level as the game writes it: "3", or past level 8 "8+ (9)" (2026-12-09, the first level 9 logged), whose level
	 * is the number in brackets.
	 */
	private static final String LEVEL = "(?:\\d+\\+ \\((\\d+)\\)|(\\d+))";
	/**
	 * "Delve level: 3" or "Delve level: 8+ (9)" (with a "@mes_hl_red@" colour marker in front).
	 */
	private static final Pattern LEVEL_STARTED = Pattern.compile("^(?:@\\w+@)?Delve level: " + LEVEL + "$");
	/**
	 * "Delve level: 3 duration: @mes_hl_red@1:30.00. Personal best: @mes_hl_red@0:58.20", "Delve level: 7 duration:
	 * @mes_hl_red@1:09.00 (new personal best)" and "Delve level: 8+ (9) duration: @mes_hl_red@1:24.60 (new personal
	 * best)". Not "Delve level 1 - 8 duration:" (no colon after "level"), the game's time for levels 1 to 8.
	 */
	private static final Pattern LEVEL_COMPLETE = Pattern.compile("^Delve level: " + LEVEL + " duration: (?:@\\w+@)?(\\d[\\d:.]*\\d)");
	private static final Pattern TIME = Pattern.compile("^(?:(\\d+):)?(\\d+):(\\d+(?:\\.\\d+)?)$");
	public static final String LOOT_EVENT = "Doom of Mokhaiotl";

	/**
	 * Unique rates by level (OSRS Wiki): the cloth from level 2, the Eye from 3, the treads from 4, each its own roll.
	 */
	private static final double[] UNIQUE_RATES = {0, 0, 1 / 2_500.0, 1 / 2_000.0, 1 / 1_350.0, 1 / 810.0, 1 / 765.0,
		1 / 720.0, 1 / 630.0, 1 / 540.0};
	private static final double[] PET_RATES = {0, 0, 0, 0, 0, 0, 1 / 1_000.0, 1 / 750.0, 1 / 500.0, 1 / 250.0};
	private static final int CLOTH_FROM = 2;
	private static final int EYE_FROM = 3;
	private static final int TREADS_FROM = 4;
	private static final Set<Integer> UNIQUE_IDS = ImmutableSet.of(ItemID.MOKHAIOTL_CLOTH, ItemID.EYE_OF_AYAK_UNCHARGED,
		ItemID.AVERNIC_TREADS, ItemID.DOMPET);

	/**
	 * Each level rolls once on the regular table with its quantities scaled by 1 + M (OSRS Wiki, read 2026-12-09), and
	 * gives a fixed number of Demon tears from level 3 (100 from level 8 on; the log of 2026-12-09 shows +50, +60, +70,
	 * +80, +90, +100 and +100 on levels 3 to 9). Index = level, 9 and deeper share the last.
	 */
	private static final double[] MULTIPLIER = {0, -0.5, -0.35, 0, 0.05, 0.10, 0.12, 0.14, 0.17, 0.20};
	private static final int[] GUARANTEED_TEARS = {0, 0, 0, 50, 60, 70, 80, 90, 100, 100};
	/**
	 * The "Estimated loot" goal: the game times levels 1 to 8 as a run ("Delve level 1 - 8 duration").
	 */
	public static final int GOAL_LEVEL = 8;
	/**
	 * The regular table's value per level before the level's multiplier, with tears and uniques left out, until you
	 * have {@link #OWN_RUNS_NEEDED} claimed runs of your own: from the nine claimed runs of 2026-11-22 to 2026-12-09
	 * (2.25M of such loot over 64.9 weighted levels; one run with four Dragon platelegs).
	 */
	static final long DEFAULT_COMMON_PER_LEVEL = 35_000;
	static final int OWN_RUNS_NEEDED = 3;

	private static final List<BossVariant> VARIANTS = levels();

	private static final List<ExpectedDrop> DROPS = ImmutableList.of(
		new ExpectedDrop(ItemID.MOKHAIOTL_CLOTH, DropKind.UNIQUE, c -> uniqueRate(c, CLOTH_FROM)),
		new ExpectedDrop(ItemID.EYE_OF_AYAK_UNCHARGED, DropKind.UNIQUE, c -> uniqueRate(c, EYE_FROM)),
		new ExpectedDrop(ItemID.AVERNIC_TREADS, DropKind.UNIQUE, c -> uniqueRate(c, TREADS_FROM)),
		new ExpectedDrop(ItemID.DOMPET, DropKind.PET, DoomOfMokhaiotlBoss::petRate));

	/**
	 * The OSRS Wiki's drop table groups.
	 */
	private static final Map<Integer, String> LOOT_CATEGORIES = LootCategories.builder()
		.put(LootCategories.UNIQUES, ItemID.MOKHAIOTL_CLOTH, ItemID.EYE_OF_AYAK_UNCHARGED, ItemID.AVERNIC_TREADS, ItemID.DOMPET)
		.put(LootCategories.GEAR, ItemID.DRAGON_MED_HELM, ItemID.DRAGON_PLATELEGS, ItemID.MYSTIC_EARTH_STAFF, ItemID.RUNE_PICKAXE)
		.put(LootCategories.RUNES_AND_AMMO, ItemID.DEATHRUNE, ItemID.CHAOSRUNE, ItemID.EARTHRUNE, ItemID.FIRERUNE,
			ItemID.MCANNONBALL, ItemID.XBOWS_CROSSBOW_BOLTS_RUNITE_TIPPED_ONYX)
		.put(LootCategories.RESOURCES, ItemID.COAL, ItemID.GOLD_ORE, ItemID.RUNITE_ORE, ItemID.DRAGON_DART_TIP,
			ItemID.RAW_SHARK, ItemID.SHARK_LURE, ItemID.SUN_KISSED_BONE)
		.put(LootCategories.HERBS_AND_SEEDS, ItemID.RANARR_SEED, ItemID.SPIRIT_TREE_SEED)
		.put(LootCategories.OTHER, ItemID.DEMON_TEAR, ItemID.DOM_TELEPORT_ITEM)
		.build();

	/**
	 * RuneLite's Loot Tracker records each claim as one kill of the "Doom of Mokhaiotl" event. No kill-count message
	 * was seen over 9 levels and a claim, so there is no Chat Commands key.
	 */
	private static final List<AllTimeSource> ALL_TIME = ImmutableList.of(
		new AllTimeSource("drops_EVENT_" + LOOT_EVENT, null, null));

	static final BossData DATA = BossData.builder()
		.id(ID)
		.displayName("Doom of Mokhaiotl")
		.iconItemId(ItemID.DOMPET)
		.nameNpcId(NpcID.DOM_BOSS)
		.bossNpcIds(ImmutableSet.of(NpcID.DOM_BOSS, NpcID.DOM_BOSS_SHIELDED, NpcID.DOM_BOSS_BURROWED))
		.variants(VARIANTS)
		.regions(ImmutableSet.of(LOBBY_REGION_ID, UPPER_LEVELS_REGION_ID, LOWER_LEVELS_REGION_ID))
		.drops(DROPS)
		.allTimeSources(ALL_TIME)
		.lootCategories(LOOT_CATEGORIES)
		.unitNoun("wave")
		.areaNoun("burrow")
		.emptyStateText("No trips yet. Descend into the Doom of Mokhaiotl's burrow to start one.")
		.build();

	public DoomOfMokhaiotlBoss()
	{
		super(DATA);
	}

	private static List<BossVariant> levels()
	{
		ImmutableList.Builder<BossVariant> levels = ImmutableList.builder();
		for (int level = 1; level < DEEP_LEVEL; level++)
		{
			// Each level has its own rates but no chip: a kill's variant only carries its level
			levels.add(new BossVariant(variantFor(level), "Level " + level, false, false));
		}
		levels.add(new BossVariant(variantFor(DEEP_LEVEL), "Deep", false, false));
		return levels.build();
	}

	/**
	 * The variant stored on a kill for a delve level: "level1" to "level8", "deep" from 9.
	 */
	public static String variantFor(int level)
	{
		return level >= DEEP_LEVEL ? "deep" : "level" + level;
	}

	/**
	 * @return the level a kill's variant stands for, 0 for none
	 */
	static int levelOf(String variant)
	{
		if (variant == null)
		{
			return 0;
		}
		if ("deep".equals(variant))
		{
			return DEEP_LEVEL;
		}
		return variant.startsWith("level") ? Integer.parseInt(variant.substring(5)) : 0;
	}

	/**
	 * A past delve of unknown level, from the all-time records: the average over the levels of a typical run, so a
	 * run's worth of them expects what the run would.
	 */
	private static double uniqueRate(KillContext context, int fromLevel)
	{
		if (PAST_RUN.equals(context.getVariant()))
		{
			double sum = 0;
			for (int level = 1; level <= PAST_RUN_LEVELS; level++)
			{
				sum += level >= fromLevel ? UNIQUE_RATES[level] : 0;
			}
			return sum / PAST_RUN_LEVELS;
		}
		int level = levelOf(context.getVariant());
		return level >= fromLevel ? UNIQUE_RATES[level] : 0;
	}

	private static double petRate(KillContext context)
	{
		if (PAST_RUN.equals(context.getVariant()))
		{
			double sum = 0;
			for (int level = 1; level <= PAST_RUN_LEVELS; level++)
			{
				sum += PET_RATES[level];
			}
			return sum / PAST_RUN_LEVELS;
		}
		return PET_RATES[levelOf(context.getVariant())];
	}

	/**
	 * @return the level "Delve level: N" starts, or 0
	 */
	public static int levelStarted(String text)
	{
		Matcher m = LEVEL_STARTED.matcher(text);
		return m.matches() ? level(m) : 0;
	}

	/**
	 * The level from a match of {@link #LEVEL}: the bracketed one past level 8, else the plain one.
	 */
	private static int level(Matcher m)
	{
		return Integer.parseInt(m.group(1) != null ? m.group(1) : m.group(2));
	}

	@Override
	public KillReport killReport(String text)
	{
		Matcher m = LEVEL_COMPLETE.matcher(text);
		if (!m.find())
		{
			return null;
		}
		int level = level(m);
		return new KillReport(null, variantFor(level), timeMs(m.group(3)));
	}

	static Long timeMs(String time)
	{
		Matcher m = TIME.matcher(time);
		if (!m.matches())
		{
			return null;
		}
		long hours = m.group(1) != null ? Long.parseLong(m.group(1)) : 0;
		long minutes = Long.parseLong(m.group(2));
		double seconds = Double.parseDouble(m.group(3));
		return hours * 3_600_000 + minutes * 60_000 + Math.round(seconds * 1000);
	}

	@Override
	public boolean isFightStartOnSpawn()
	{
		return false;
	}

	@Override
	public Long fightStartDelayMs(String text)
	{
		return levelStarted(text) > 0 ? FIGHT_START_DELAY_MS : null;
	}

	@Override
	public boolean isTripStartMessage(String text)
	{
		return levelStarted(text) == 1;
	}

	@Override
	public boolean isLootEvent(String name, LootRecordType type, String bossName)
	{
		return type == LootRecordType.EVENT && LOOT_EVENT.equals(name);
	}

	@Override
	public boolean isLootEventEndsTrip()
	{
		return true;
	}

	@Override
	public boolean isStillInside(java.util.function.IntUnaryOperator varbits, int region, boolean instanced)
	{
		// Deeper levels than the log reached are instanced too
		return instanced;
	}

	/**
	 * Dying sends you back to the lobby (OSRS Wiki, and the death at level 3 in the log), still in the boss's area, so
	 * the trip ends there and the next "Delve level: 1" starts another.
	 */
	@Override
	public boolean isDeathRespawnInside()
	{
		return true;
	}

	/**
	 * The gravestone in the lobby: "Check", "Unlock", then "Payment has been taken from your bank: 115,000 x Coins" in
	 * the log. The estimate made at death can't know the 75% reduction the game gives until 20 delves; the payment
	 * message replaces it.
	 */
	@Override
	public boolean isGravestoneFeeEstimated()
	{
		return true;
	}

	@Override
	public Set<Integer> getGraveHelperNpcs()
	{
		return FracturedArchiveBoss.GRAVESTONES;
	}

	@Override
	public Long reclaimFee(String text)
	{
		return ChatPatterns.bankPayment(text);
	}

	/**
	 * A level's variant ("level1" to "level8", "deep") from the scoreboard is counted at that level's rates; anything
	 * else is a past claim's level of unknown depth.
	 */
	@Override
	public KillContext pastKillContext(String variant, int pastTeamSize)
	{
		return new KillContext(levelOf(variant) > 0 ? variant : PAST_RUN, null);
	}

	/**
	 * The lobby's scoreboard (interface 920, "DomScoreboard"): your completions of each level, 1 to 8, and of levels
	 * past 8 ("8+"). The value components are from RuneLite's gamevals; the text format is unverified until a board is
	 * read in a diagnostic log.
	 */
	private static final Map<String, Integer> SCOREBOARD = ImmutableMap.<String, Integer>builder()
		.put(SCOREBOARD_LABEL + "level1", InterfaceID.DomScoreboard.P_TOTAL_LEVEL_1_VAL)
		.put(SCOREBOARD_LABEL + "level2", InterfaceID.DomScoreboard.P_TOTAL_LEVEL_2_VAL)
		.put(SCOREBOARD_LABEL + "level3", InterfaceID.DomScoreboard.P_TOTAL_LEVEL_3_VAL)
		.put(SCOREBOARD_LABEL + "level4", InterfaceID.DomScoreboard.P_TOTAL_LEVEL_4_VAL)
		.put(SCOREBOARD_LABEL + "level5", InterfaceID.DomScoreboard.P_TOTAL_LEVEL_5_VAL)
		.put(SCOREBOARD_LABEL + "level6", InterfaceID.DomScoreboard.P_TOTAL_LEVEL_6_VAL)
		.put(SCOREBOARD_LABEL + "level7", InterfaceID.DomScoreboard.P_TOTAL_LEVEL_7_VAL)
		.put(SCOREBOARD_LABEL + "level8", InterfaceID.DomScoreboard.P_TOTAL_LEVEL_8_VAL)
		.put(SCOREBOARD_LABEL + "deep", InterfaceID.DomScoreboard.P_TOTAL_LEVEL_8__VAL)
		.build();

	@Override
	public int getScoreboardGroup()
	{
		return InterfaceID.DOM_SCOREBOARD;
	}

	@Override
	public Map<String, Integer> getScoreboardCounts()
	{
		return SCOREBOARD;
	}

	/**
	 * Every level's completions from the scoreboard, when all of them have been read.
	 */
	@Override
	public Map<String, Integer> pastKillsByVariant(Map<String, Integer> counts, List<Kill> trackedRead)
	{
		Map<String, Integer> byLevel = new LinkedHashMap<>();
		for (String label : SCOREBOARD.keySet())
		{
			Integer count = counts.get(label);
			if (count == null)
			{
				return Collections.emptyMap();
			}
			byLevel.put(label.substring(SCOREBOARD_LABEL.length()), count);
		}
		return byLevel;
	}

	/**
	 * RuneLite's record counts claims; each is taken as a run of {@link #PAST_RUN_LEVELS} delves, the kill unit the
	 * Collection Log's "Total delves" and this plugin's kills use.
	 */
	@Override
	public int recordKillUnits()
	{
		return PAST_RUN_LEVELS;
	}

	/**
	 * The page counts "Total delves: 1,446" (every level completed, this boss's kill unit), "Deep delves" and
	 * "Deepest delve".
	 */
	@Override
	public Integer collectionLogKills(Map<String, Integer> counts, String variant)
	{
		return counts.get("Total delves");
	}

	@Override
	public boolean isLuckApproximate()
	{
		return true;
	}

	@Override
	public String getLuckNote()
	{
		return "Each level completed is a delve with its own rates: the Mokhaiotl cloth from level 2, the Eye of Ayak "
			+ "from 3, the Avernic treads from 4, and Dom from 6, all rarer the shallower the level. Once you've opened the "
			+ "scoreboard in the lobby, each level's completions there are counted at that level's rates. Until then, "
			+ "RuneLite's record counts claims, not levels, so each past claim is taken as a " + PAST_RUN_LEVELS
			+ "-level run, and the Collection Log's total delves at the average of levels 1 to " + PAST_RUN_LEVELS + ".";
	}

	@Override
	public String getLuckKillsName()
	{
		return "delves";
	}

	@Override
	public String getLuckKillsLabel()
	{
		return "Delves";
	}

	@Override
	public boolean isRunAtStake()
	{
		return true;
	}

	/**
	 * The burrow's loot so far is lost on a death until claimed: what it holds (the end-of-level screen's value), the
	 * next level's expected loot, and the expected total by level {@link #GOAL_LEVEL} (one more level past it).
	 */
	@Override
	public RunOutlook runOutlook(long atStake, int unitsDone, Long nextUnitShown, IntToLongFunction price,
		List<Trip> pastTrips)
	{
		CommonLoot common = commonPerLevel(pastTrips);
		int next = unitsDone + 1;
		long nextValue = expectedLevelValue(next, common.perLevel, price);
		String source = common.runs >= OWN_RUNS_NEEDED
			? "your " + common.runs + " claimed runs"
			: "a sample of claimed runs (yours from " + OWN_RUNS_NEEDED + " claims)";
		String how = "Common loot from " + source + ": about " + String.format(Locale.ENGLISH, "%,d", common.perLevel)
			+ " gp a level, scaled by each level's multiplier from the OSRS Wiki; plus the level's guaranteed Demon tears"
			+ " and each unique's chance at today's prices (the pet counts as nothing). Dying loses everything at stake."
			+ " Never counted as loot.";
		if (next <= GOAL_LEVEL)
		{
			long total = atStake;
			for (int level = next; level <= GOAL_LEVEL; level++)
			{
				total += expectedLevelValue(level, common.perLevel, price);
			}
			String levels = next == GOAL_LEVEL ? "wave " + GOAL_LEVEL : "waves " + next + " to " + GOAL_LEVEL;
			return new RunOutlook("Wave", unitsDone, atStake, nextValue, false, "To wave " + GOAL_LEVEL, total,
				"At stake, plus the average loot of " + levels + " (the game's delve levels). " + how);
		}
		return new RunOutlook("Wave", unitsDone, atStake, nextValue, false, "One more wave", atStake + nextValue,
			"At stake, plus the average loot of wave " + next + " (delve level " + next + "). " + how);
	}

	/**
	 * The expected loot of completing one level at today's prices.
	 *
	 * @param commonPerLevel the regular table's value per level before the level's multiplier
	 */
	public static long expectedLevelValue(int level, long commonPerLevel, IntToLongFunction price)
	{
		if (level < 1)
		{
			return 0;
		}
		int at = Math.min(level, DEEP_LEVEL);
		double value = commonPerLevel * (1 + MULTIPLIER[at])
			+ (double) GUARANTEED_TEARS[at] * price.applyAsLong(ItemID.DEMON_TEAR);
		double unique = UNIQUE_RATES[at];
		value += (level >= CLOTH_FROM ? unique * price.applyAsLong(ItemID.MOKHAIOTL_CLOTH) : 0)
			+ (level >= EYE_FROM ? unique * price.applyAsLong(ItemID.EYE_OF_AYAK_UNCHARGED) : 0)
			+ (level >= TREADS_FROM ? unique * price.applyAsLong(ItemID.AVERNIC_TREADS) : 0);
		return Math.round(value);
	}

	static final class CommonLoot
	{
		final long perLevel;
		final int runs;

		CommonLoot(long perLevel, int runs)
		{
			this.perLevel = perLevel;
			this.runs = runs;
		}
	}

	/**
	 * The regular table's value per level before each level's multiplier, from claimed runs (each claim's loot is on
	 * its last delve): their loot at the prices recorded, less the uniques and the guaranteed Demon tears, over the
	 * sum of 1 + M of their levels. {@link #DEFAULT_COMMON_PER_LEVEL} with fewer than {@link #OWN_RUNS_NEEDED} runs.
	 */
	static CommonLoot commonPerLevel(List<Trip> trips)
	{
		double value = 0;
		double weight = 0;
		int runs = 0;
		for (Trip trip : trips == null ? Collections.<Trip>emptyList() : trips)
		{
			if (trip.isOpen() || trip.getEndReason() != TripEndReason.COMPLETED || trip.getKills().isEmpty())
			{
				continue;
			}
			double tripWeight = 0;
			long guaranteedTears = 0;
			long loot = 0;
			long tearsPrice = 0;
			long tearsHeld = 0;
			for (Kill kill : trip.getKills())
			{
				int level = levelOf(kill.getVariant());
				if (level > 0)
				{
					int at = Math.min(level, DEEP_LEVEL);
					tripWeight += 1 + MULTIPLIER[at];
					guaranteedTears += GUARANTEED_TEARS[at];
				}
				for (ItemEntry item : kill.getLoot())
				{
					if (UNIQUE_IDS.contains(item.getItemId()))
					{
						continue;
					}
					loot += item.totalValue();
					if (item.getItemId() == ItemID.DEMON_TEAR)
					{
						tearsHeld += item.getQuantity();
						tearsPrice = item.getPriceEach();
					}
				}
			}
			if (tripWeight <= 0 || loot <= 0)
			{
				continue;
			}
			value += loot - Math.min(guaranteedTears, tearsHeld) * tearsPrice;
			weight += tripWeight;
			runs++;
		}
		if (runs < OWN_RUNS_NEEDED || weight <= 0)
		{
			return new CommonLoot(DEFAULT_COMMON_PER_LEVEL, runs);
		}
		return new CommonLoot(Math.max(0, Math.round(value / weight)), runs);
	}
}
