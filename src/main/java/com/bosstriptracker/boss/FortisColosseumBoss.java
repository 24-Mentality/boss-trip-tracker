package com.bosstriptracker.boss;

import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.tracking.ChatPatterns;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntToLongFunction;
import java.util.function.IntUnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.http.api.loottracker.LootRecordType;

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
	 * The quiver (untradeable) can be traded to Minimus for this many Sunfire splinters (OSRS Wiki).
	 */
	public static final int QUIVER_SPLINTERS = 4_000;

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

	/**
	 * Each wave's loot table (OSRS Wiki, Rewards Chest (Fortis Colosseum), read 2026-12-11): one roll per wave, the
	 * line's weight out of the table's total, at the quantity shown. From wave 4 the uniques are lines of the same table,
	 * so a unique comes instead of that wave's common loot, never on top of it. The Varlamore token on wave 3 (varies,
	 * untradeable) is left out. Wave 1 is always 80 splinters: 20,880 on the game's own screen.
	 */
	private static final Line[] EARLY = {
		new Line(ItemID.RUNE_PLATEBODY, 1), new Line(ItemID.DEATHRUNE, 150), new Line(ItemID.CHAOSRUNE, 150),
		new Line(ItemID.SUNFIRESPLINTER, 150), new Line(ItemID.MCANNONBALL, 80), new Line(ItemID.RUNE_KITESHIELD, 4),
		new Line(ItemID.RUNE_CHAINBODY, 1)};
	private static final Line[] MID = {
		new Line(ItemID.XBOWS_CROSSBOW_BOLTS_RUNITE_TIPPED_ONYX, 30), new Line(ItemID.SNAPDRAGON_SEED, 1),
		new Line(ItemID.DRAGON_PLATELEGS, 1), new Line(ItemID.SUNFIRESPLINTER, 500), new Line(ItemID.EARTH_ORB, 80),
		new Line(ItemID.RUNE_2H_SWORD, 2), new Line(ItemID.GOLD_ORE, 150)};
	private static final Line[] LATE = {
		new Line(ItemID.DRAGON_BOLTS_UNFEATHERED, 200), new Line(ItemID.RANARR_SEED, 4),
		new Line(ItemID.SUNFIRESPLINTER, 1_100), new Line(ItemID.DRAGON_ARROWHEADS, 150),
		new Line(ItemID.ADAMANTITE_ORE, 100), new Line(ItemID.DEATHRUNE, 250)};
	private static final Line[] RICH = {
		new Line(ItemID.XBOWS_CROSSBOW_BOLTS_RUNITE_TIPPED_ONYX, 50), new Line(ItemID.DRAGON_PLATELEGS, 2),
		new Line(ItemID.SUNFIRESPLINTER, 1_750), new Line(ItemID.RUNE_KITESHIELD, 5), new Line(ItemID.RUNITE_ORE, 12),
		new Line(ItemID.DEATHRUNE, 300)};
	private static final Line[] RICHER = {
		new Line(ItemID.XBOWS_CROSSBOW_BOLTS_RUNITE_TIPPED_ONYX, 75), new Line(ItemID.SUNFIRESPLINTER, 2_500),
		new Line(ItemID.DRAGON_PLATELEGS, 3), new Line(ItemID.DEATHRUNE, 300), new Line(ItemID.RUNE_WARHAMMER, 5)};
	private static final Line[] RICHEST = {
		new Line(ItemID.XBOWS_CROSSBOW_BOLTS_RUNITE_TIPPED_ONYX, 100), new Line(ItemID.RUNE_WARHAMMER, 8),
		new Line(ItemID.DRAGON_PLATELEGS, 3), new Line(ItemID.SUNFIRESPLINTER, 3_500), new Line(ItemID.DRAGON_ARROWHEADS, 250)};
	private static final Line[] WAVE_11_RARE = {
		new Line(ItemID.MCANNONBALL, 2_000), new Line(ItemID.DRAGON_PLATESKIRT, 5), new Line(ItemID.DRAGON_ARROWHEADS, 350),
		new Line(ItemID.XBOWS_CROSSBOW_BOLTS_RUNITE_TIPPED_ONYX, 150)};
	private static final Line[] WAVE_12_RARE = {
		new Line(ItemID.UNCUT_ONYX, 1), new Line(ItemID.DRAGON_PLATESKIRT, 5), new Line(ItemID.RUNE_2H_SWORD, 9),
		new Line(ItemID.RUNITE_ORE, 35)};
	/**
	 * Index = wave. Each wave: its table's total weight, then groups of lines with the weight of each line in the group,
	 * then the unique lines' weights (one echo crystal, two or three, each Sunfire fanatic piece, Tonalztics).
	 */
	static final WaveTable[] TABLES = {
		null,
		new WaveTable(1, new Group(1, new Line(ItemID.SUNFIRESPLINTER, 80))),
		new WaveTable(7, new Group(1, EARLY)),
		new WaveTable(70, new Group(9, EARLY), new Group(1, MID)),
		new WaveTable(43_400, uniques(126, 14, 70, 0), new Group(5_535, EARLY), new Group(615, MID)),
		new WaveTable(19_250, uniques(63, 7, 35, 0), new Group(2_725, MID)),
		new WaveTable(16_800, uniques(63, 7, 35, 0), new Group(2_375, MID)),
		new WaveTable(45_920, uniques(189, 21, 105, 35), new Group(5_832, MID), new Group(756, LATE)),
		new WaveTable(114_240, uniques(567, 63, 315, 105), new Group(14_472, MID), new Group(1_876, RICH)),
		new WaveTable(21_600, uniques(135, 15, 75, 25), new Group(3_180, LATE), new Group(424, RICHER)),
		new WaveTable(16_000, uniques(135, 15, 75, 25), new Group(2_340, RICH), new Group(312, RICHEST)),
		new WaveTable(2_080, uniques(27, 3, 15, 5), new Group(360, RICHER), new Group(50, WAVE_11_RARE)),
		new WaveTable(4_800, uniques(135, 15, 75, 25), new Group(792, RICHEST), new Group(110, WAVE_12_RARE)),
	};

	/**
	 * An item at a fixed quantity (the average, where the wiki gives a range).
	 */
	static final class Line
	{
		final int itemId;
		final double quantity;

		Line(int itemId, double quantity)
		{
			this.itemId = itemId;
			this.quantity = quantity;
		}
	}

	/**
	 * Lines that share one weight.
	 */
	static final class Group
	{
		final int weight;
		final Line[] lines;

		Group(int weight, Line... lines)
		{
			this.weight = weight;
			this.lines = lines;
		}
	}

	static final class WaveTable
	{
		final int total;
		final Group[] groups;

		WaveTable(int total, Group[] uniques, Group... common)
		{
			this.total = total;
			Group[] all = new Group[uniques.length + common.length];
			System.arraycopy(uniques, 0, all, 0, uniques.length);
			System.arraycopy(common, 0, all, uniques.length, common.length);
			this.groups = all;
		}

		WaveTable(int total, Group... common)
		{
			this(total, new Group[0], common);
		}

		/**
		 * @return the table's average value at these prices
		 */
		double value(IntToLongFunction price)
		{
			double sum = 0;
			for (Group group : groups)
			{
				for (Line line : group.lines)
				{
					sum += (double) group.weight * line.quantity * price.applyAsLong(line.itemId);
				}
			}
			return sum / total;
		}

		/**
		 * @return the share of rolls that give this item
		 */
		double chance(int itemId)
		{
			double sum = 0;
			for (Group group : groups)
			{
				for (Line line : group.lines)
				{
					sum += line.itemId == itemId ? group.weight : 0;
				}
			}
			return sum / total;
		}

		int weights()
		{
			int sum = 0;
			for (Group group : groups)
			{
				sum += group.weight * group.lines.length;
			}
			return sum;
		}
	}

	/**
	 * The unique lines: one echo crystal, two or three (2.5 on average), each Sunfire fanatic piece, Tonalztics.
	 */
	private static Group[] uniques(int echo, int echoes, int eachPiece, int tonalztics)
	{
		return new Group[]{
			new Group(echo, new Line(ItemID.ECHO_CRYSTAL, 1)),
			new Group(echoes, new Line(ItemID.ECHO_CRYSTAL, 2.5)),
			new Group(eachPiece, new Line(ItemID.SUNFIRE_HELM, 1), new Line(ItemID.SUNFIRE_BODY, 1),
				new Line(ItemID.SUNFIRE_LEGS, 1)),
			new Group(tonalztics, new Line(ItemID.TONALZTICS_OF_RALOS_UNCHARGED, 1)),
		};
	}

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

	private static final List<Integer> FANATIC_PIECES = ImmutableList.of(ItemID.SUNFIRE_HELM, ItemID.SUNFIRE_BODY,
		ItemID.SUNFIRE_LEGS);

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
		return new KillReport(null, variantFor(wave), wave == WAVES ? null : DoomOfMokhaiotlBoss.timeMs(m.group(2)));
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

	/**
	 * The waves in a full run.
	 */
	public int getRunLength()
	{
		return WAVES;
	}

	@Override
	public RunOutlook runOutlook(long atStake, int unitsDone, Long nextUnitShown, IntToLongFunction price,
		List<Trip> pastTrips)
	{
		if (unitsDone >= WAVES)
		{
			return new RunOutlook("Wave", unitsDone, atStake, null, false, null, null, null);
		}
		int next = unitsDone + 1;
		Long nextValue = nextUnitShown != null ? nextUnitShown : expectedWaveValue(next, price);
		String after = next + 1 > WAVES ? ""
			: ", then the average loot of " + (next + 1 == WAVES ? "wave " + WAVES : "waves " + (next + 1) + " to " + WAVES)
			+ " from the OSRS Wiki's loot tables at today's prices (a unique comes instead of a wave's common loot)";
		String note = "At stake, plus wave " + next + "'s loot" + (nextUnitShown != null ? " as shown" : " on average")
			+ after + ", and Dizana's quiver on wave " + WAVES + " at " + String.format(java.util.Locale.ENGLISH, "%,d", QUIVER_SPLINTERS)
			+ " Sunfire splinters (it can't be sold; the pet counts as nothing). Assumes you clear wave 12. Never counted as loot.";
		return new RunOutlook("Wave", unitsDone, atStake, nextValue, nextUnitShown != null, "Upon completion",
			ifYouFinish(atStake, unitsDone, nextUnitShown, price), note);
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
		return "Each wave completed has its own rates: uniques from wave 4, more likely every wave, and Smol heredit on "
			+ "wave 12. Once you've opened the scoreboard by the "
			+ "lobby's entrance (View-stats), its waves completed are counted, shared out across waves like your tracked "
			+ "runs, plus the waves tracked since. Until then, RuneLite's record counts claims, not waves, so each past "
			+ "claim is taken as a full " + WAVES + "-wave run (an early claim had fewer waves). Waves in runs lost to a "
			+ "death count too, though their loot was forfeited. Each Sunfire fanatic piece is a third of the armour chance; "
			+ "the game gives a full set before a duplicate.";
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

	/**
	 * The expected value of completing one wave, at today's prices: its loot table, uniques included once, and on wave
	 * 12 Dizana's quiver at {@link #QUIVER_SPLINTERS} Sunfire splinters (it's untradeable). The pet counts as nothing.
	 *
	 * @param price today's price of an item
	 */
	public static long expectedWaveValue(int wave, IntToLongFunction price)
	{
		if (wave < 1 || wave > WAVES)
		{
			return 0;
		}
		return Math.round(TABLES[wave].value(price)) + (wave == WAVES ? quiverValue(price) : 0);
	}

	/**
	 * Dizana's quiver as {@link #QUIVER_SPLINTERS} Sunfire splinters. The game's screen values it at nothing.
	 */
	static long quiverValue(IntToLongFunction price)
	{
		return (long) QUIVER_SPLINTERS * price.applyAsLong(ItemID.SUNFIRESPLINTER);
	}

	/**
	 * What the run would come to once wave 12 is cleared: what's at stake, the next wave's loot as the game shows it (already
	 * rolled), and the expected value of every wave after it to {@link #WAVES}.
	 *
	 * @param atStake       the chest's total now
	 * @param wavesDone     the last wave completed (0 before wave 1)
	 * @param nextWaveValue the next wave's value from the screen, or null if it wasn't read (its expected value then)
	 */
	public static long ifYouFinish(long atStake, int wavesDone, Long nextWaveValue, IntToLongFunction price)
	{
		if (wavesDone >= WAVES)
		{
			return atStake;
		}
		int next = wavesDone + 1;
		// Wave 12's loot as shown leaves the quiver out (the game values it at nothing): it's added here as anywhere else
		long total = atStake + (nextWaveValue == null ? expectedWaveValue(next, price)
			: nextWaveValue + (next == WAVES ? quiverValue(price) : 0));
		for (int wave = wavesDone + 2; wave <= WAVES; wave++)
		{
			total += expectedWaveValue(wave, price);
		}
		return total;
	}
}
