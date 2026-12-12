package com.bosstriptracker.boss;

import lombok.*;
import com.bosstriptracker.Texts;
import com.bosstriptracker.model.*;
import com.bosstriptracker.tracking.*;
import com.google.common.collect.*;
import java.util.*;
import java.util.function.*;
import java.util.regex.*;
import net.runelite.api.gameval.*;
import net.runelite.http.api.loottracker.*;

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
;
;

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
		return new KillReport(null, variantFor(level), ChatPatterns.timeMs(m.group(3)));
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
		return Texts.get("DoomOfMokhaiotlBoss.1") + PAST_RUN_LEVELS
			+ Texts.get("DoomOfMokhaiotlBoss.2") + PAST_RUN_LEVELS + ".";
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
	public RunOutlook runOutlook(long atStake, int unitsDone, Long nextUnitShown)
	{
		return new RunOutlook("Wave", unitsDone, atStake, null);
	}
}
