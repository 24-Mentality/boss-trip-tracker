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
 * The Fortis Colosseum. A trip is one run: it starts when you walk into the lobby (or at "Wave: 1" if you're already
 * there), each wave completed is a counted unit, and it ends when you claim the chest (RuneLite's "Fortis Colosseum"
 * loot event), when you die (back to the lobby, the run's rewards forfeited) or when you leave. From the diagnostic
 * logs of 2026-12-09 (two runs, deaths on waves 7 and 8, nothing claimed); rates and averages from the OSRS Wiki.
 * <p>
 * Unverified (not yet in a log): the claim and its loot event's items, a unique, wave 12 and its messages.
 */
public final class FortisColosseumBoss extends TableBoss
{
	public static final String ID = "fortis_colosseum";
	/**
	 * The lobby (bank chest, Minimus outside the arena door): not instanced, other players about.
	 */
	public static final int LOBBY_REGION_ID = 7316;
	/**
	 * The arena: template region 7216, instanced. Varlamore's surface outside the Colosseum is the same template
	 * region, not instanced, so only the instance tells them apart.
	 */
	public static final int ARENA_REGION_ID = 7216;
	public static final int WAVES = 12;
	public static final String PAST_RUN = "run";
	public static final String LOOT_EVENT = "Fortis Colosseum";

	/**
	 * "Wave: 3" (with a "@mes_hl_red@" colour marker in front).
	 */
	private static final Pattern WAVE_STARTED = Pattern.compile("^(?:@\\w+@)?Wave: (\\d+)$");
	/**
	 * "Wave 3 completed! Wave duration: @mes_hl_red@1:27.00". The time is exactly the ticks from "Wave: 3" (both runs).
	 * Wave 12's wording is assumed to match (unverified).
	 */
	/**
	 * Wave 12 has no "Wave: 12": Sol Heredit's fight starts with this (2026-12-11, 3 ticks before he appears).
	 */
	private static final Pattern SOL_STARTS = Pattern.compile("^(?:@\\w+@)?Sol Heredit jumps down from his seat");
	private static final Pattern WAVE_COMPLETE = Pattern.compile("^Wave (\\d+) completed! Wave duration: (?:@\\w+@)?(\\d[\\d:.]*\\d)");
;
;
;
;
;
;
;
;
;

	/**
	 * Each wave's own unique roll from wave 4 (OSRS Wiki): the echo crystal, any Sunfire fanatic piece (a third each)
	 * and, from wave 7, Tonalztics of ralos. They add up to the wiki's "any unique" per wave (1/124 at 4 to 1/12 at 12).
	 */
	private static final double[] ECHO_RATES = {0, 0, 0, 0, 1 / 310.0, 1 / 275.0, 1 / 240.0, 1 / 218.67, 1 / 181.33,
		1 / 144.0, 1 / 106.67, 1 / 69.33, 1 / 32.0};
	private static final double[] FANATIC_RATES = {0, 0, 0, 0, 1 / 206.67, 1 / 183.33, 1 / 160.0, 1 / 145.78, 1 / 120.89,
		1 / 96.0, 1 / 71.11, 1 / 46.22, 1 / 21.33};
	private static final double[] TONALZTICS_RATES = {0, 0, 0, 0, 0, 0, 0, 1 / 1_312.0, 1 / 1_088.0, 1 / 864.0, 1 / 640.0,
		1 / 416.0, 1 / 192.0};
	/**
	 * Smol heredit: a 1/200 roll on completing wave 12 (OSRS Wiki). The second roll offered for trading the quiver in is
	 * the player's choice and isn't counted.
	 */
	private static final double PET_RATE = 1 / 200.0;

	private static final List<BossVariant> VARIANTS = waves();

	private static final List<ExpectedDrop> DROPS = ImmutableList.of(
		new ExpectedDrop(ItemID.ECHO_CRYSTAL, DropKind.UNIQUE, c -> rate(c, ECHO_RATES)),
		new ExpectedDrop(ItemID.SUNFIRE_HELM, DropKind.UNIQUE, c -> rate(c, FANATIC_RATES) / 3),
		new ExpectedDrop(ItemID.SUNFIRE_BODY, DropKind.UNIQUE, c -> rate(c, FANATIC_RATES) / 3),
		new ExpectedDrop(ItemID.SUNFIRE_LEGS, DropKind.UNIQUE, c -> rate(c, FANATIC_RATES) / 3),
		new ExpectedDrop(ItemID.TONALZTICS_OF_RALOS_UNCHARGED, DropKind.UNIQUE, c -> rate(c, TONALZTICS_RATES)),
		new ExpectedDrop(ItemID.SOLHEREDITPET, DropKind.PET, FortisColosseumBoss::petRate));

	/**
	 * The OSRS Wiki's reward table groups, with what the two logged runs showed.
	 */
	private static final Map<Integer, String> LOOT_CATEGORIES = LootCategories.builder()
		.put(LootCategories.UNIQUES, ItemID.ECHO_CRYSTAL, ItemID.SUNFIRE_HELM, ItemID.SUNFIRE_BODY, ItemID.SUNFIRE_LEGS,
			ItemID.TONALZTICS_OF_RALOS_UNCHARGED, ItemID.SOLHEREDITPET, ItemID.DIZANAS_QUIVER_UNCHARGED)
		.put(LootCategories.GEAR, ItemID.RUNE_PLATEBODY, ItemID.RUNE_CHAINBODY, ItemID.RUNE_PLATELEGS,
			ItemID.RUNE_PLATESKIRT, ItemID.RUNE_FULL_HELM, ItemID.RUNE_KITESHIELD, ItemID.RUNE_2H_SWORD,
			ItemID.DRAGON_PLATELEGS)
		.put(LootCategories.RUNES_AND_AMMO, ItemID.DEATHRUNE, ItemID.CHAOSRUNE, ItemID.MCANNONBALL,
			ItemID.XBOWS_CROSSBOW_BOLTS_RUNITE_TIPPED_ONYX, ItemID.DRAGON_ARROWHEADS)
		.put(LootCategories.RESOURCES, ItemID.SUNFIRESPLINTER, ItemID.RUNITE_ORE)
		.put(LootCategories.HERBS_AND_SEEDS, ItemID.SNAPDRAGON_SEED, ItemID.RANARR_SEED, ItemID.TORSTOL_SEED)
		.build();

	/**
	 * RuneLite's Loot Tracker records each claim as one kill of the "Fortis Colosseum" event (5 claims on the account,
	 * read 2026-12-09); Chat Commands' "sol heredit" counts wave-12 completions only.
	 */
	private static final List<AllTimeSource> ALL_TIME = ImmutableList.of(
		new AllTimeSource("drops_EVENT_" + LOOT_EVENT, "sol heredit", null));

	static final BossData DATA = BossData.builder()
		.id(ID)
		.displayName("Fortis Colosseum")
		.iconItemId(ItemID.SOLHEREDITPET)
		// Minimus: the game names no kill after him, so Sol Heredit's kill-count message (if wave 12 sends one) can't
		// count wave 12 a second time on top of "Wave 12 completed!"
		.nameNpcId(NpcID.COLOSSEUM_MASTER)
		.bossNpcIds(ImmutableSet.of(NpcID.COLOSSEUM_SOL_P1))
		.variants(VARIANTS)
		.regions(ImmutableSet.of(LOBBY_REGION_ID, ARENA_REGION_ID))
		.drops(DROPS)
		.allTimeSources(ALL_TIME)
		.lootCategories(LOOT_CATEGORIES)
		.unitNoun("wave")
		.areaNoun("Colosseum")
		.emptyStateText("No runs yet. Enter the Fortis Colosseum to start one.")
		.build();

	public FortisColosseumBoss()
	{
		super(DATA);
	}

	private static List<BossVariant> waves()
	{
		ImmutableList.Builder<BossVariant> waves = ImmutableList.builder();
		for (int wave = 1; wave <= WAVES; wave++)
		{
			// Each wave has its own rates but no chip: a kill's variant only carries its wave
			waves.add(new BossVariant(variantFor(wave), "Wave " + wave, false, false));
		}
		return waves.build();
	}

	/**
	 * The variant stored on a kill for a wave: "wave1" to "wave12".
	 */
	public static String variantFor(int wave)
	{
		return "wave" + Math.max(1, Math.min(WAVES, wave));
	}

	/**
	 * @return the wave a kill's variant stands for, 0 for none
	 */
	public static int waveOf(String variant)
	{
		if (variant == null || !variant.startsWith("wave"))
		{
			return 0;
		}
		try
		{
			int wave = Integer.parseInt(variant.substring(4));
			return wave >= 1 && wave <= WAVES ? wave : 0;
		}
		catch (NumberFormatException e)
		{
			return 0;
		}
	}

	/**
	 * A past wave of unknown number, from the all-time records: the average over a full run's waves, so a claim's
	 * worth of them ({@link #recordKillUnits()}) expects what a full run would.
	 */
	private static double rate(KillContext context, double[] rates)
	{
		if (PAST_RUN.equals(context.getVariant()))
		{
			double sum = 0;
			for (int wave = 1; wave <= WAVES; wave++)
			{
				sum += rates[wave];
			}
			return sum / WAVES;
		}
		return rates[waveOf(context.getVariant())];
	}

	private static double petRate(KillContext context)
	{
		if (PAST_RUN.equals(context.getVariant()))
		{
			return PET_RATE / WAVES;
		}
		return waveOf(context.getVariant()) == WAVES ? PET_RATE : 0;
	}

	/**
	 * @return the wave "Wave: N" starts, or 0
	 */
	public static int waveStarted(String text)
	{
		Matcher m = WAVE_STARTED.matcher(text);
		return m.matches() ? Integer.parseInt(m.group(1)) : 0;
	}

	@Override
	public KillReport killReport(String text)
	{
		Matcher m = WAVE_COMPLETE.matcher(text);
		if (!m.find())
		{
			return null;
		}
		int wave = Integer.parseInt(m.group(1));
		// For wave 12 the game gives the whole run's time ("Wave 12 completed! Wave duration: 34:07.80" with
		// "Colosseum duration: 34:07.80", 2026-12-11): the plugin's own clock from Sol Heredit's entrance is used
		return new KillReport(null, variantFor(wave), wave == WAVES ? null : ChatPatterns.timeMs(m.group(2)));
	}

	@Override
	public boolean isFightStartOnSpawn()
	{
		return false;
	}

	/**
	 * The wave's clock runs from "Wave: N" itself: its duration was exactly the ticks from that message to "completed"
	 * on all 13 waves logged.
	 */
	@Override
	public Long fightStartDelayMs(String text)
	{
		return waveStarted(text) > 0 || SOL_STARTS.matcher(text).find() ? 0L : null;
	}

	@Override
	public boolean isTripStartMessage(String text)
	{
		return waveStarted(text) == 1;
	}

	/**
	 * The chest's claim (2026-12-11, a full clear): LootReceived "Fortis Colosseum", type EVENT, with every item of the
	 * run, the uncharged quiver included, in the tick of "Search" on the Rewards Chest.
	 */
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

	/**
	 * The arena's template region is also the surface outside the Colosseum: it's only the arena when instanced.
	 */
	@Override
	public boolean isInstanceRequired(int region)
	{
		return region == ARENA_REGION_ID;
	}

	@Override
	public boolean isStillInside(IntUnaryOperator varbits, int region, boolean instanced)
	{
		return false;
	}

	/**
	 * Dying sends you back to the lobby (both logged deaths), still in the area: the run ends there, and the next
	 * "Wave: 1" starts another.
	 */
	@Override
	public boolean isDeathRespawnInside()
	{
		return true;
	}

	/**
	 * An ordinary gravestone in the lobby: "Check", "Unlock", then "Payment has been taken from your bank: 422,000 x
	 * Coins" on both logged deaths. The payment message replaces the estimate made at death.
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

	@Override
	public boolean isRunAtStake()
	{
		return true;
	}

	@Override
	public RunOutlook runOutlook(long atStake, int unitsDone, Long nextUnitShown)
	{
		return new RunOutlook("Wave", unitsDone, atStake, unitsDone >= WAVES ? null : nextUnitShown);
	}

	/**
	 * A wave's variant ("wave1" to "wave12") is counted at that wave's rates; anything else is a past wave of unknown
	 * number.
	 */
	@Override
	public KillContext pastKillContext(String variant, int pastTeamSize)
	{
		return new KillContext(waveOf(variant) > 0 ? variant : PAST_RUN, null);
	}

	/**
	 * The scoreboard by the lobby's entrance ("View-stats" on the Colosseum scoreboard, interface 867): "Waves Completed"
	 * (1,039 on the user's board, 2026-12-11; with "Sol Heredit Killcount", "Deaths" and "Best Time" beside it). It
	 * counts every wave completed, runs lost to a death included, as this plugin's tracked waves do.
	 */
	public static final String SCOREBOARD_WAVES = "Scoreboard waves";

	/**
	 * Logging out mid-run ends it: on 2026-12-11 the client was closed during wave 2 and the next login was in the
	 * lobby with "Payment has been taken from your bank: 500,000 x Coins" (the gravestone fee). Before this, the
	 * plugin carried the lost run on into the next one.
	 */
	@Override
	public boolean isRunLostOnLogout()
	{
		return true;
	}

	@Override
	public int getScoreboardGroup()
	{
		return InterfaceID.COLOSSEUM_SCOREBOARD;
	}

	@Override
	public Map<String, Integer> getScoreboardCounts()
	{
		return Collections.singletonMap(SCOREBOARD_WAVES, InterfaceID.ColosseumScoreboard.PKC2_CONTENT);
	}

	/**
	 * The board's waves completed, which it doesn't split by wave: shared out like the tracked waves it already holds
	 * (most runs end early, so the first waves are the most done), or at the full-run average with none tracked.
	 */
	@Override
	public Map<String, Integer> pastKillsByVariant(Map<String, Integer> counts, List<Kill> trackedRead)
	{
		Integer waves = counts.get(SCOREBOARD_WAVES);
		if (waves == null)
		{
			return Collections.emptyMap();
		}
		int[] tracked = new int[WAVES + 1];
		int total = 0;
		for (Kill kill : trackedRead)
		{
			int wave = waveOf(kill.getVariant());
			if (wave > 0)
			{
				tracked[wave]++;
				total++;
			}
		}
		if (total == 0)
		{
			return Collections.singletonMap(PAST_RUN, waves);
		}
		return share(waves, tracked, total);
	}

	/**
	 * {@code waves} split in proportion to {@code tracked} (by wave, index 1 to 12), rounded so the parts add up.
	 */
	static Map<String, Integer> share(int waves, int[] tracked, int total)
	{
		int[] parts = new int[WAVES + 1];
		double[] remainders = new double[WAVES + 1];
		int given = 0;
		for (int wave = 1; wave <= WAVES; wave++)
		{
			double exact = (double) waves * tracked[wave] / total;
			parts[wave] = (int) Math.floor(exact);
			remainders[wave] = exact - parts[wave];
			given += parts[wave];
		}
		while (given < waves)
		{
			int best = 1;
			for (int wave = 2; wave <= WAVES; wave++)
			{
				if (remainders[wave] > remainders[best])
				{
					best = wave;
				}
			}
			parts[best]++;
			remainders[best] = -1;
			given++;
		}
		Map<String, Integer> byWave = new LinkedHashMap<>();
		for (int wave = 1; wave <= WAVES; wave++)
		{
			if (parts[wave] > 0)
			{
				byWave.put(variantFor(wave), parts[wave]);
			}
		}
		return byWave;
	}

	/**
	 * RuneLite's record counts claims, and a claim can come after any wave; each is taken as a full run of
	 * {@link #WAVES} waves (an assumption: an early claim had fewer).
	 */
	@Override
	public int recordKillUnits()
	{
		return WAVES;
	}

	/**
	 * The Collection Log page's counts aren't known yet (no page read in a log): none is used.
	 */
	@Override
	public Integer collectionLogKills(Map<String, Integer> counts, String variant)
	{
		return null;
	}

	@Override
	public boolean isLuckApproximate()
	{
		return true;
	}

	@Override
	public String getLuckNote()
	{
		return Texts.get("FortisColosseumBoss.3") + WAVES + Texts.get("FortisColosseumBoss.4");
	}

	@Override
	public String getLuckKillsName()
	{
		return "waves";
	}

	@Override
	public String getLuckKillsLabel()
	{
		return "Waves";
	}
}
