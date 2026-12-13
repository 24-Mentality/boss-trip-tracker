package com.bosstriptracker.boss;

import static net.runelite.api.gameval.ItemID.*;
import com.bosstriptracker.Texts;
import com.bosstriptracker.model.*;
import com.google.common.collect.*;
import java.util.*;
import java.util.function.*;
import net.runelite.api.gameval.*;
import net.runelite.http.api.loottracker.*;

/**
 * The Theatre of Blood: one raid per trip. Regions, messages and the reward event are from the Normal Mode diagnostic
 * raid of 2026-09-29; Entry and Hard Mode texts follow the same pattern but are unverified. Rates are from the OSRS
 * Wiki. Hard Mode is shelved until a Hard raid has been logged: like Entry, its raids count for profit only, with no
 * chip, rates, luck or kill count of their own.
 */
public final class TheatreOfBloodBoss extends BossDefinition {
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
	 * Each purple's share of the purple roll, out of 19 (OSRS Wiki, Normal Mode). Order: hilt, rapier,
	 * staff, faceguard, chestguard, legguards, scythe.
	 */
	private static final int[] PURPLES = {INFERNAL_DEFENDER_HILT, GHRAZI_RAPIER, SANGUINESTI_STAFF_UNCHARGED,
		JUSTICIAR_FACEGUARD, JUSTICIAR_CHESTGUARD, JUSTICIAR_LEG_GUARDS, SCYTHE_OF_VITUR_UNCHARGED};
	private static final int[] NORMAL_WEIGHTS = {8, 2, 2, 2, 2, 2, 1};

	private static final TripStat PURPLES_STAT = new TripStat("Purples",
		Texts.get("TheatreOfBloodBoss.1"),
		trip -> countMine(trip) + " / " + countTeam(trip));

	/**
	 * The Theatre of Blood's table entry. Your purple chance is the team's (by mode) shared by the team at the start of
	 * the raid; the raid's own mechanics (messages, the reward chest, free supplies, deaths) are the overrides below
	 * and the raid defaults of {@link BossDefinition}.
	 */
	static final BossData DATA = BossData.builder()
		.id(ID).displayName("Theatre of Blood")
		// No tracked raid has been checked against the game yet (one diagnostic raid, 2026-09-29)
		.beta(true).nameNpcId(NpcID.TOB_MAIDEN_100)
		// The Maiden's first form in each mode: the raid clock starts when she spawns (19:51.60 in the log against
		// 1,984 ticks from her spawn)
		.bossNpcIds(ImmutableSet.of(NpcID.TOB_MAIDEN_100, NpcID.TOB_MAIDEN_100_STORY, NpcID.TOB_MAIDEN_100_HARD))
		// Entry Mode raids have no purples and Hard Mode is shelved: they only show under All
		.variants(ImmutableList.of(new BossVariant(NORMAL, "Normal", false)))
		.tripModel(TripModel.ONE_RAID).drops(drops())
		.dropModel(DropModel.teamShare(TheatreOfBloodBoss::teamChance, context -> context.teamSize(TYPICAL_TEAM_SIZE)))
		.allTimeSources(ImmutableList.of(new AllTimeSource("drops_EVENT_Theatre of Blood", null, null,
			ImmutableMap.of(NORMAL, "theatre of blood"))))
		// The OSRS Wiki's Monumental chest groups. The Hard Mode kits and dust go with the uniques (the user's choice).
		.lootCategories(LootCategories.builder()
			.put(LootCategories.UNIQUES, TOB_HARDMODE_KIT, TOB_HARDMODE_KIT_BLOOD, TOB_HARDMODE_DUST)
			.put(LootCategories.RUNES, DEATHRUNE, BLOODRUNE)
			.resources(VIAL_BLOOD, SWAMP_TAR, COAL, GOLD_ORE, MOLTEN_GLASS,
				ADAMANTITE_ORE, RUNITE_ORE, WINE_OF_ZAMORAK, CACTUS_POTATO)
			.herbsAndSeeds(UNIDENTIFIED_CADANTINE, UNIDENTIFIED_AVANTOE, UNIDENTIFIED_TOADFLAX,
				UNIDENTIFIED_KWUARM, UNIDENTIFIED_IRIT, UNIDENTIFIED_RANARR,
				UNIDENTIFIED_SNAPDRAGON, UNIDENTIFIED_LANTADYME, UNIDENTIFIED_DWARF_WEED,
				UNIDENTIFIED_TORSTOL, PALM_TREE_SEED, YEW_SEED, MAGIC_TREE_SEED,
				MAHOGANY_SEED)
			.gear(BATTLESTAFF, RUNE_BATTLEAXE, RUNE_PLATEBODY, RUNE_CHAINBODY).other(CABBAGE).build())
		.profitCell(PURPLES_STAT).luckApproximate(true).build();

	public TheatreOfBloodBoss() {
		super(DATA);
	}

	@Override public boolean isRaidLootEvent(String name, LootRecordType type) {
		return type == LootRecordType.EVENT && LOOT_EVENT.equals(name);
	}

	@Override public boolean countsForLuck(Kill kill) { return isNormal(kill.getVariant()); }

	@Override public boolean countsTowardKillCount(Kill kill) { return isNormal(kill.getVariant()); }

	/**
	 * A raid whose mode wasn't read is taken as Normal.
	 */
	private static boolean isNormal(String variant) { return variant == null || NORMAL.equals(variant); }

	@Override public KillContext pastKillContext(String variant, int pastTeamSize) {
		return new KillContext(variant == null ? NORMAL : variant, pastTeamSize);
	}

	@Override public String raidMode(String text) { return TobMessages.mode(text); }

	@Override public boolean isRaidRoomComplete(String text) { return TobMessages.isRoomComplete(text); }

	@Override public RaidCompletion raidCompletion(String text) { return TobMessages.completion(text); }

	@Override public Integer raidKillCount(RaidCompletion completion, Function<String, Integer> killCounts) {
		// Entry and Hard Mode have their own counts
		return isNormal(completion.getVariant()) ? completion.getCount() : null;
	}

	@Override public Long raidTimeMs(String text) { return TobMessages.totalTimeMs(text); }

	@Override public boolean isOwnRaidDeath(String text) { return TobMessages.isOwnDeath(text); }

	@Override public String teamUniqueName(String text) { return TobMessages.specialLootItem(text); }

	@Override public Integer gameDryStreak(String text) { return TobMessages.dryStreak(text); }

	@Override public Integer gameTeamDryStreak(String text) { return TobMessages.teamDryStreak(text); }

	@Override public boolean hasTeamDryStreak() { return true; }

	/**
	 * Items are reclaimed from the chest for 100,000 coins after a wipe (OSRS Wiki; no wipe logged yet).
	 */
	@Override public long getWipeFee() { return 100_000; }

	/**
	 * In a raid while the party status is 2 (entered: seen from entry to the vault on one raid, 2026-09-29) or 3
	 * (leaving: seen in the vault), in an instance outside Ver Sinhaza. Unverified while dead or after a wipe.
	 */
	@Override public boolean isStillInside(IntUnaryOperator varbits, int region, boolean instanced) {
		int status = varbits.applyAsInt(VarbitID.TOB_CLIENT_PARTYSTATUS);
		return instanced && region != VER_SINHAZA_REGION_ID && (status == PARTY_IN_RAID || status == PARTY_LEAVING);
	}

	@Override public List<Integer> getTeamSlotVarbits() { return TEAM_SLOTS; }

	@Override public List<TripStat> getCsvColumns() {
		return ImmutableList.of(
			new TripStat("Mode", "Raid mode.", trip -> mode(trip) == null ? "" : MODE_LABELS.get(mode(trip))),
			TEAM,
			PURPLES_STAT);
	}

	@Override public String tripDetail(Trip trip) {
		List<String> parts = new ArrayList<>();
		String mode = mode(trip);
		parts.add(mode == null ? "Raid" : MODE_LABELS.getOrDefault(mode, mode));
		Integer team = first(trip, Kill::getPartySize);
		if (team != null) {
			parts.add(team == 1 ? "solo" : "team of " + team);
		}
		// Deaths are in the card's Deaths cell: with them this line wouldn't fit the sidebar
		return String.join(" · ", parts);
	}

	/**
	 * The team's chance of a purple per Normal raid without deaths, whatever the team size (OSRS Wiki); none counted
	 * in the other modes.
	 */
	static double teamChance(String variant) { return isNormal(variant) ? 1 / 9.1 : 0; }

	private static List<ExpectedDrop> drops() {
		ImmutableList.Builder<ExpectedDrop> drops = ImmutableList.builder();
		for (int i = 0; i < PURPLES.length; i++) {
			double share = NORMAL_WEIGHTS[i] / 19.0;
			drops.add(new ExpectedDrop(PURPLES[i], DropKind.UNIQUE,
				context -> teamChance(context.getVariant()) * share / context.teamSize(TYPICAL_TEAM_SIZE)));
		}
		// Lil' Zik
		drops.add(new ExpectedDrop(VERZIKPET, DropKind.PET, context -> isNormal(context.getVariant()) ? 1 / 650.0 : 0));
		return drops.build();
	}

	private static String mode(Trip trip) { return first(trip, Kill::getVariant); }

	private static int countMine(Trip trip) {
		return (int) trip.getKills().stream().flatMap(kill -> kill.getLoot().stream())
			.filter(entry -> Arrays.stream(PURPLES).anyMatch(purple -> purple == entry.getItemId()))
			.mapToLong(ItemEntry::getQuantity).sum();
	}

	private static int countTeam(Trip trip) {
		int team = trip.getKills().stream().mapToInt(kill -> kill.getTeamUniques() == null ? 0 : kill.getTeamUniques().size()).sum();
		// A missed broadcast still leaves your own
		return Math.max(team, countMine(trip));
	}

	/**
	 * One page for every mode: "Theatre of Blood completions" is Normal Mode's line, the only one counted.
	 */
	@Override public Integer collectionLogKills(Map<String, Integer> counts, String variant) {
		return isNormal(variant) ? counts.get("Theatre of Blood completions") : null;
	}
}
