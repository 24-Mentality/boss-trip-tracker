package com.bosstriptracker.boss;

import com.bosstriptracker.Texts;
import com.bosstriptracker.model.*;
import com.google.common.collect.*;
import java.util.*;
import java.util.function.*;
import net.runelite.api.gameval.*;
import net.runelite.http.api.loottracker.*;

/**
 * The Theatre of Blood: one raid per trip, in Entry, Normal or Hard Mode. Regions, messages and the reward event are
 * from the Normal Mode diagnostic raid of 2026-09-29 (PROJECT_BRIEF.md, "Observed in-game"); Entry and Hard Mode
 * texts and keys follow the same pattern but are unverified. Rates are from the OSRS Wiki.
 */
public final class TheatreOfBloodBoss extends BossDefinition
{
	public static final String ID = "theatre_of_blood";
	public static final String ENTRY = "entry";
	public static final String NORMAL = "normal";
	public static final String HARD = "hard";

	/**
	 * Ver Sinhaza, where the Theatre is entered and the chest for unclaimed rewards is.
	 */
	public static final int VER_SINHAZA_REGION_ID = 14642;
	/**
	 * TOB_CLIENT_PARTYSTATUS values: 1 in a party, 2 in the raid, 3 leaving (the vault), 0 no party (diagnostic log
	 * 2026-09-29).
	 */
	private static final int PARTY_IN_RAID = 2;
	private static final int PARTY_LEAVING = 3;
	/**
	 * Used when a raid's team size isn't known.
	 */
	private static final int TYPICAL_TEAM_SIZE = 4;

	private static final Map<String, String> MODE_LABELS = ImmutableMap.of(ENTRY, "Entry", NORMAL, "Normal", HARD, "Hard");
	private static final List<Integer> TEAM_SLOTS = ImmutableList.of(
		VarbitID.TOB_CLIENT_P0, VarbitID.TOB_CLIENT_P1, VarbitID.TOB_CLIENT_P2, VarbitID.TOB_CLIENT_P3, VarbitID.TOB_CLIENT_P4);
	/**
	 * The Loot Tracker's reward event, from the vault chest or the chest by the Ver Sinhaza bank.
	 */
	private static final String LOOT_EVENT = "Theatre of Blood";

	/**
	 * Each purple's share of the purple roll, out of 19 in Normal and 18 in Hard (OSRS Wiki). Order: hilt, rapier,
	 * staff, faceguard, chestguard, legguards, scythe.
	 */
	private static final int[] PURPLES = {ItemID.INFERNAL_DEFENDER_HILT, ItemID.GHRAZI_RAPIER, ItemID.SANGUINESTI_STAFF_UNCHARGED,
		ItemID.JUSTICIAR_FACEGUARD, ItemID.JUSTICIAR_CHESTGUARD, ItemID.JUSTICIAR_LEG_GUARDS, ItemID.SCYTHE_OF_VITUR_UNCHARGED};
	private static final int[] NORMAL_WEIGHTS = {8, 2, 2, 2, 2, 2, 1};
	private static final int[] HARD_WEIGHTS = {7, 2, 2, 2, 2, 2, 1};

	private static final TripStat PURPLES_STAT = new TripStat("Purples",
		Texts.get("TheatreOfBloodBoss.1"),
		trip -> countMine(trip) + " / " + countTeam(trip));

	/**
	 * The Theatre of Blood's table entry. Your purple chance is the team's (by mode) shared by the team at the start of
	 * the raid; the raid's own mechanics (messages, the reward chest, free supplies, deaths) are the overrides below
	 * and the raid defaults of {@link BossDefinition}.
	 */
	static final BossData DATA = BossData.builder()
		.id(ID)
		.displayName("Theatre of Blood")
		// No tracked raid has been checked against the game yet (one diagnostic raid, 2026-09-29)
		.beta(true)
		.nameNpcId(NpcID.TOB_MAIDEN_100)
		// The Maiden's first form in each mode: the raid clock starts when she spawns (19:51.60 in the log against
		// 1,984 ticks from her spawn)
		.bossNpcIds(ImmutableSet.of(NpcID.TOB_MAIDEN_100, NpcID.TOB_MAIDEN_100_STORY, NpcID.TOB_MAIDEN_100_HARD))
		// Entry Mode raids have no purples: they only show under All
		.variants(ImmutableList.of(
			new BossVariant(NORMAL, "Normal", false),
			// No Hard Mode raid has been logged yet
			new BossVariant(HARD, "Hard", true)))
		.tripModel(TripModel.ONE_RAID)
		.drops(drops())
		.dropModel(DropModel.teamShare(TheatreOfBloodBoss::teamChance, context -> context.teamSize(TYPICAL_TEAM_SIZE)))
		.allTimeSources(ImmutableList.of(new AllTimeSource("drops_EVENT_Theatre of Blood", null, null,
			// Hard Mode's key follows Chat Commands' naming (unverified)
			ImmutableMap.of(NORMAL, "theatre of blood", HARD, "theatre of blood hard mode"))))
		// The OSRS Wiki's Monumental chest groups. The Hard Mode kits and dust go with the uniques (the user's choice).
		.lootCategories(LootCategories.builder()
			.put(LootCategories.UNIQUES, ItemID.TOB_HARDMODE_KIT, ItemID.TOB_HARDMODE_KIT_BLOOD, ItemID.TOB_HARDMODE_DUST)
			.put(LootCategories.RUNES, ItemID.DEATHRUNE, ItemID.BLOODRUNE)
			.resources(ItemID.VIAL_BLOOD, ItemID.SWAMP_TAR, ItemID.COAL, ItemID.GOLD_ORE, ItemID.MOLTEN_GLASS,
				ItemID.ADAMANTITE_ORE, ItemID.RUNITE_ORE, ItemID.WINE_OF_ZAMORAK, ItemID.CACTUS_POTATO)
			.herbsAndSeeds(ItemID.UNIDENTIFIED_CADANTINE, ItemID.UNIDENTIFIED_AVANTOE, ItemID.UNIDENTIFIED_TOADFLAX,
				ItemID.UNIDENTIFIED_KWUARM, ItemID.UNIDENTIFIED_IRIT, ItemID.UNIDENTIFIED_RANARR,
				ItemID.UNIDENTIFIED_SNAPDRAGON, ItemID.UNIDENTIFIED_LANTADYME, ItemID.UNIDENTIFIED_DWARF_WEED,
				ItemID.UNIDENTIFIED_TORSTOL, ItemID.PALM_TREE_SEED, ItemID.YEW_SEED, ItemID.MAGIC_TREE_SEED,
				ItemID.MAHOGANY_SEED)
			.gear(ItemID.BATTLESTAFF, ItemID.RUNE_BATTLEAXE, ItemID.RUNE_PLATEBODY, ItemID.RUNE_CHAINBODY)
			.other(ItemID.CABBAGE)
			.build())
		.profitCell(PURPLES_STAT)
		.luckApproximate(true)
		.build();

	public TheatreOfBloodBoss()
	{
		super(DATA);
	}

	@Override
	public boolean isRaidLootEvent(String name, LootRecordType type)
	{
		return type == LootRecordType.EVENT && LOOT_EVENT.equals(name);
	}

	@Override
	public boolean countsForLuck(Kill kill)
	{
		return !ENTRY.equals(kill.getVariant());
	}

	@Override
	public boolean countsTowardKillCount(Kill kill)
	{
		return !ENTRY.equals(kill.getVariant());
	}

	@Override
	public KillContext pastKillContext(String variant, int pastTeamSize)
	{
		return new KillContext(variant == null ? NORMAL : variant, pastTeamSize);
	}

	@Override
	public String raidMode(String text)
	{
		return TobMessages.mode(text);
	}

	@Override
	public boolean isRaidRoomComplete(String text)
	{
		return TobMessages.isRoomComplete(text);
	}

	@Override
	public RaidCompletion raidCompletion(String text)
	{
		return TobMessages.completion(text);
	}

	@Override
	public Integer raidKillCount(RaidCompletion completion, Function<String, Integer> killCounts)
	{
		// Normal and Hard raids on one scale, like the all-time kill count; Entry Mode has its own
		if (ENTRY.equals(completion.getVariant()))
		{
			return null;
		}
		String other = HARD.equals(completion.getVariant()) ? NORMAL : HARD;
		Integer otherCount = killCounts.apply(getAllTimeSources().get(0).getVariantKillCountKeys().get(other));
		return completion.getCount() + (otherCount == null ? 0 : otherCount);
	}

	@Override
	public Long raidTimeMs(String text)
	{
		return TobMessages.totalTimeMs(text);
	}

	@Override
	public boolean isOwnRaidDeath(String text)
	{
		return TobMessages.isOwnDeath(text);
	}

	@Override
	public String teamUniqueName(String text)
	{
		return TobMessages.specialLootItem(text);
	}

	@Override
	public Integer gameDryStreak(String text)
	{
		return TobMessages.dryStreak(text);
	}

	@Override
	public Integer gameTeamDryStreak(String text)
	{
		return TobMessages.teamDryStreak(text);
	}

	@Override
	public boolean hasTeamDryStreak()
	{
		return true;
	}

	/**
	 * Items are reclaimed from the chest for 100,000 coins after a wipe (OSRS Wiki; no wipe logged yet).
	 */
	@Override
	public long getWipeFee()
	{
		return 100_000;
	}

	/**
	 * In a raid while the party status is 2 (entered: seen from entry to the vault on one raid, 2026-09-29) or 3
	 * (leaving: seen in the vault), in an instance outside Ver Sinhaza. Unverified while dead or after a wipe.
	 */
	@Override
	public boolean isStillInside(IntUnaryOperator varbits, int region, boolean instanced)
	{
		int status = varbits.applyAsInt(VarbitID.TOB_CLIENT_PARTYSTATUS);
		return instanced && region != VER_SINHAZA_REGION_ID && (status == PARTY_IN_RAID || status == PARTY_LEAVING);
	}

	@Override
	public List<Integer> getTeamSlotVarbits()
	{
		return TEAM_SLOTS;
	}

	@Override
	public List<TripStat> getCsvColumns()
	{
		return ImmutableList.of(
			new TripStat("Mode", "Raid mode.", trip -> mode(trip) == null ? "" : MODE_LABELS.get(mode(trip))),
			TEAM,
			PURPLES_STAT);
	}

	@Override
	public String tripDetail(Trip trip)
	{
		List<String> parts = new ArrayList<>();
		String mode = mode(trip);
		parts.add(mode == null ? "Raid" : MODE_LABELS.getOrDefault(mode, mode));
		Integer team = first(trip, Kill::getPartySize);
		if (team != null)
		{
			parts.add(team == 1 ? "solo" : "team of " + team);
		}
		// Deaths are in the card's Deaths cell: with them this line wouldn't fit the sidebar
		return String.join(" · ", parts);
	}

	/**
	 * The team's chance of a purple per raid without deaths, whatever the team size (OSRS Wiki); none in Entry Mode.
	 */
	static double teamChance(String variant)
	{
		if (ENTRY.equals(variant))
		{
			return 0;
		}
		return HARD.equals(variant) ? 1 / 7.7 : 1 / 9.1;
	}

	private static List<ExpectedDrop> drops()
	{
		ImmutableList.Builder<ExpectedDrop> drops = ImmutableList.builder();
		for (int i = 0; i < PURPLES.length; i++)
		{
			int normalWeight = NORMAL_WEIGHTS[i];
			int hardWeight = HARD_WEIGHTS[i];
			drops.add(new ExpectedDrop(PURPLES[i], DropKind.UNIQUE, context ->
			{
				double share = HARD.equals(context.getVariant()) ? hardWeight / 18.0 : normalWeight / 19.0;
				return teamChance(context.getVariant()) * share / context.teamSize(TYPICAL_TEAM_SIZE);
			}));
		}
		// Lil' Zik
		drops.add(new ExpectedDrop(ItemID.VERZIKPET, DropKind.PET, context ->
			ENTRY.equals(context.getVariant()) ? 0 : HARD.equals(context.getVariant()) ? 1 / 500.0 : 1 / 650.0));
		// Hard Mode only
		drops.add(hardOnly(ItemID.TOB_HARDMODE_KIT, 1 / 100.0));
		drops.add(hardOnly(ItemID.TOB_HARDMODE_KIT_BLOOD, 1 / 150.0));
		drops.add(hardOnly(ItemID.TOB_HARDMODE_DUST, 1 / 275.0));
		return drops.build();
	}

	private static ExpectedDrop hardOnly(int itemId, double rate)
	{
		return new ExpectedDrop(itemId, DropKind.TERTIARY, context -> HARD.equals(context.getVariant()) ? rate : 0);
	}

	private static String mode(Trip trip)
	{
		return first(trip, Kill::getVariant);
	}

	private static int countMine(Trip trip)
	{
		return (int) trip.getKills().stream().flatMap(kill -> kill.getLoot().stream())
			.filter(entry -> Arrays.stream(PURPLES).anyMatch(purple -> purple == entry.getItemId()))
			.mapToLong(ItemEntry::getQuantity).sum();
	}

	private static int countTeam(Trip trip)
	{
		int team = trip.getKills().stream().mapToInt(kill -> kill.getTeamUniques() == null ? 0 : kill.getTeamUniques().size()).sum();
		// A missed broadcast still leaves your own
		return Math.max(team, countMine(trip));
	}

	/**
	 * One page for every mode: "Theatre of Blood completions" (Normal), "Theatre of Blood (Entry) completions" and
	 * "Theatre of Blood (Hard) completions". Entry raids have no uniques, so they never count.
	 */
	@Override
	public Integer collectionLogKills(Map<String, Integer> counts, String variant)
	{
		Integer normal = counts.get("Theatre of Blood completions");
		Integer hard = counts.get("Theatre of Blood (Hard) completions");
		if (NORMAL.equals(variant))
		{
			return normal;
		}
		if (HARD.equals(variant))
		{
			return hard;
		}
		if (ENTRY.equals(variant))
		{
			return null;
		}
		return sum(normal, hard);
	}
}
