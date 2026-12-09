package com.bosstriptracker.boss;

import com.bosstriptracker.model.Kill;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;

/**
 * Nex, in the Ancient Prison. Rates and the drop table are from the OSRS Wiki; the area, messages, fight clock and
 * record keys are from the diagnostic log of 2026-12-09 (2 kills with a team of 3 on a free-for-all world,
 * PROJECT_BRIEF.md "Observed in-game").
 * <p>
 * A trip runs from passing the Ancient Barrier into the chamber until leaving it: the bank lobby is the same region,
 * so going back to bank ends it (one trip = one inventory). Unverified: a death (the reclaim chest's fee is the
 * wiki's), a private instance's fee, a unique, and being MVP.
 */
public final class NexBoss extends TableBoss
{
	public static final String ID = "nex";
	/**
	 * The bank lobby, the way to it from the door and Nex's chamber (2026-12-09).
	 */
	public static final int PRISON_REGION_ID = 11601;
	/**
	 * The chamber is east of the Ancient Barrier: the player stood at x 2904 to 2907 to pass it and at 2914 and beyond
	 * inside (2026-12-09); the barrier itself is in between.
	 */
	static final int CHAMBER_MIN_X = 2909;
	/**
	 * The game's fight clock starts 28 ticks after Nex appears (exact on both logged kills: 5:33.60 and 5:30.00).
	 */
	static final long FIGHT_START_AFTER_SPAWN_MS = 28 * 600L;
	/**
	 * The OSRS Wiki's reclaim fee at the chest in the bank lobby; unverified (no death logged).
	 */
	public static final long RECLAIM_FEE = 100_000;

	private static final Pattern PILE = Pattern.compile("^Nex dropped: (.+?)\\.?$");
	private static final Pattern STACK = Pattern.compile("^([\\d,]+) x (.+)$");
	private static final Pattern MVP = Pattern.compile("^The MVP for this fight was: (.+?)\\.?$");
	/**
	 * When you are the MVP the game doesn't name you (2026-12-09, KC 3,061, with Big bones in your drop).
	 */
	private static final String YOU_WERE_MVP = "You were the MVP for this fight!";
	private static final Pattern DOOR = Pattern.compile("^The door devours ([\\d,]+) Ancient essence as it opens\\.$");

	@Override
	public boolean isFoughtAlone()
	{
		return false;
	}

	/**
	 * The team's chance per kill of the unique table (OSRS Wiki: "an effective 1 in 43"), and each item's share of it.
	 */
	public static final double TEAM_UNIQUE_RATE = 1 / 43.0;
	public static final double TEAM_TORVA_PIECE_RATE = 1 / 258.0;
	public static final double TEAM_NIHIL_HORN_RATE = 1 / 258.0;
	public static final double TEAM_VAMBRACES_RATE = 1 / 172.0;
	public static final double TEAM_HILT_RATE = 1 / 516.0;
	/**
	 * The wiki doesn't say how the pet is shared: taken as split like the uniques.
	 */
	public static final double TEAM_PET_RATE = 1 / 500.0;
	/**
	 * Team size assumed for kills that don't carry one, unless the setting says otherwise.
	 */
	public static final int TYPICAL_TEAM_SIZE = 4;

	private static final List<ExpectedDrop> DROPS = ImmutableList.of(
		shared(ItemID.BROKEN_TORVA_HELM, DropKind.UNIQUE, TEAM_TORVA_PIECE_RATE),
		shared(ItemID.BROKEN_TORVA_CHEST, DropKind.UNIQUE, TEAM_TORVA_PIECE_RATE),
		shared(ItemID.BROKEN_TORVA_LEGS, DropKind.UNIQUE, TEAM_TORVA_PIECE_RATE),
		shared(ItemID.NIHIL_HORN, DropKind.UNIQUE, TEAM_NIHIL_HORN_RATE),
		shared(ItemID.ZARYTE_VAMBRACES, DropKind.UNIQUE, TEAM_VAMBRACES_RATE),
		shared(ItemID.GODWARS_GODSWORD_HILT_ANCIENT, DropKind.UNIQUE, TEAM_HILT_RATE),
		shared(ItemID.NEXPET, DropKind.PET, TEAM_PET_RATE));

	/**
	 * The OSRS Wiki's drop table groups.
	 */
	private static final Map<Integer, String> LOOT_CATEGORIES = LootCategories.builder()
		.put(LootCategories.UNIQUES, ItemID.BROKEN_TORVA_HELM, ItemID.BROKEN_TORVA_CHEST, ItemID.BROKEN_TORVA_LEGS,
			ItemID.NIHIL_HORN, ItemID.ZARYTE_VAMBRACES, ItemID.GODWARS_GODSWORD_HILT_ANCIENT, ItemID.NEXPET)
		.put(LootCategories.GEAR, ItemID.RUNE_SWORD)
		.put(LootCategories.RUNES_AND_AMMO, ItemID.AIRRUNE, ItemID.FIRERUNE, ItemID.WATERRUNE, ItemID.BLOODRUNE,
			ItemID.DEATHRUNE, ItemID.SOULRUNE, ItemID.DRAGON_BOLTS_UNFEATHERED,
			ItemID.XBOWS_CROSSBOW_BOLTS_RUNITE_TIPPED_ONYX_ENCHANTED, ItemID.MCANNONBALL)
		.put(LootCategories.RESOURCES, ItemID.AIR_ORB, ItemID.COAL, ItemID.RUNITE_ORE, ItemID.UNCUT_RUBY,
			ItemID.UNCUT_DIAMOND, ItemID.WINE_OF_ZAMORAK, ItemID.BIG_BONES)
		.put(LootCategories.COINS, ItemID.COINS)
		.put(LootCategories.CONSUMABLES, ItemID.SHARK, ItemID._4DOSEPRAYERRESTORE, ItemID._4DOSEPOTIONOFSARADOMIN,
			ItemID._4DOSE2RESTORE)
		.put(LootCategories.OTHER, ItemID.BLOOD_ESSENCE_INACTIVE, ItemID.ECUMENICAL_KEY_SHARD, ItemID.NIHIL_SHARD)
		.build();

	/**
	 * Both keys are on the account ("drops_NPC_Nex", "nex").
	 */
	private static final List<AllTimeSource> ALL_TIME = ImmutableList.of(new AllTimeSource("drops_NPC_Nex", "nex", null));

	static final BossData DATA = BossData.builder()
		.id(ID)
		.displayName("Nex")
		.beta(true)
		.iconItemId(ItemID.NEXPET)
		.nameNpcId(NpcID.NEX)
		.bossNpcIds(ImmutableSet.of(NpcID.NEX, NpcID.NEX_SPAWNING, NpcID.NEX_SOULSPLIT, NpcID.NEX_DEFLECT, NpcID.NEX_DYING))
		.regions(ImmutableSet.of(PRISON_REGION_ID))
		.drops(DROPS)
		.dropModel((uniques, context) -> TEAM_UNIQUE_RATE * yourShare(context))
		.allTimeSources(ALL_TIME)
		.lootCategories(LOOT_CATEGORIES)
		.areaNoun("chamber")
		.emptyStateText("No trips yet. Fight Nex to start one.")
		.profitCell(new TripStat("MVP", "Kills where the game named you the fight's MVP, out of this trip's kills.",
			trip -> mvpKills(trip.getKills()) + " / " + trip.getKills().size()))
		.build();

	public NexBoss()
	{
		super(DATA);
	}

	@Override
	public boolean isInsideArea(int x, int y, int plane)
	{
		return x >= CHAMBER_MIN_X;
	}

	@Override
	public long fightStartAfterSpawnMs()
	{
		return FIGHT_START_AFTER_SPAWN_MS;
	}

	@Override
	public boolean isTeamCountedInArea()
	{
		return true;
	}

	@Override
	public Map<String, Long> teamLootPile(String text)
	{
		Matcher m = PILE.matcher(text.trim());
		if (!m.matches())
		{
			return null;
		}
		Map<String, Long> pile = new LinkedHashMap<>();
		// "13,407 x Air rune, 659 x Blood rune": a comma inside a number has no space after it
		for (String part : m.group(1).split(", (?=\\d)"))
		{
			Matcher stack = STACK.matcher(part.trim());
			if (stack.matches())
			{
				pile.merge(stack.group(2).trim().toLowerCase(Locale.ROOT), number(stack.group(1)), Long::sum);
			}
		}
		return pile.isEmpty() ? null : pile;
	}

	@Override
	public Boolean youWereMvp(String text, String yourName)
	{
		String trimmed = text.trim();
		if (trimmed.equals(YOU_WERE_MVP))
		{
			return true;
		}
		Matcher m = MVP.matcher(trimmed);
		if (!m.matches())
		{
			return null;
		}
		return yourName == null ? null : normalName(m.group(1)).equalsIgnoreCase(normalName(yourName));
	}

	/**
	 * Names in chat may carry a non-breaking space where the name has a space.
	 */
	private static String normalName(String name)
	{
		return name.replace('\u00A0', ' ').trim();
	}

	@Override
	public EntryCost entryCost(String text)
	{
		Matcher m = DOOR.matcher(text.trim());
		return m.matches() ? new EntryCost(ItemID.ANCIENT_ESSENCE, number(m.group(1))) : null;
	}

	@Override
	public long getDeathFee()
	{
		return RECLAIM_FEE;
	}

	@Override
	public boolean isLuckApproximate()
	{
		return true;
	}

	@Override
	public String getLuckNote()
	{
		return "Your chance per kill is the team's (1/43 for any unique) times your share of that kill's loot, which the"
			+ " game splits by contribution as it does the uniques (the MVP's extra share included). Kills without a share"
			+ " use the team size, as if everyone did the same. The pet is taken as shared the same way.";
	}

	@Override
	public KillContext pastKillContext(String variant, int pastTeamSize)
	{
		return new KillContext(null, Math.max(1, pastTeamSize));
	}

	/**
	 * Whether the game named you this kill's MVP.
	 */
	static boolean isMvp(Kill kill)
	{
		return Boolean.TRUE.equals(kill.getMvp());
	}

	static int mvpKills(List<Kill> kills)
	{
		int mvp = 0;
		for (Kill kill : kills)
		{
			if (isMvp(kill))
			{
				mvp++;
			}
		}
		return mvp;
	}

	static int teamSize(KillContext context)
	{
		return context.getPartySize() == null ? TYPICAL_TEAM_SIZE : Math.max(1, context.getPartySize());
	}

	/**
	 * Your part of the team's chance: your share of the kill's loot where it's known, else an equal part of the team.
	 */
	static double yourShare(KillContext context)
	{
		Double share = context.getLootShare();
		return share != null && share > 0 && share <= 1 ? share : 1.0 / teamSize(context);
	}

	private static long number(String digits)
	{
		try
		{
			return Long.parseLong(digits.replace(",", ""));
		}
		catch (NumberFormatException e)
		{
			return 0;
		}
	}

	private static ExpectedDrop shared(int itemId, DropKind kind, double teamRate)
	{
		return new ExpectedDrop(itemId, kind, context -> teamRate * yourShare(context));
	}
}
