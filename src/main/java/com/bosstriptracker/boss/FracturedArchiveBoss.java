package com.bosstriptracker.boss;

import static net.runelite.api.gameval.ItemID.*;
import static net.runelite.api.gameval.VarbitID.*;

import com.bosstriptracker.model.*;
import com.google.common.collect.*;
import java.util.*;
import java.util.function.*;
import net.runelite.api.gameval.*;
import net.runelite.http.api.loottracker.*;

/**
 * The Fractured Archive (released 2026-10-20): one raid per trip, for teams of 1 to 8. Regions, NPCs and messages
 * are from 16 diagnostic raids of 2026-10-21 (PROJECT_BRIEF.md, "Observed in-game"), none of which was completed, so
 * the completion count, the reward chest and the team-size varbits are unverified. Rates are the OSRS Wiki's
 * (its chest page, "provided by Jagex", read 2026-12-14).
 */
public final class FracturedArchiveBoss extends BossDefinition {
	public static final String ID = "fractured_archive";

	/**
	 * The lobby outside the Archive Door (bank, grouping board, your gravestone after a wipe). Not instanced.
	 */
	public static final int LOBBY_REGION_ID = 16470;
	/**
	 * Health bar slots for up to 8 players (unverified: the logs didn't record them).
	 */
	private static final List<Integer> TEAM_SLOTS = ImmutableList.of(TFA_CLIENT_P0, TFA_CLIENT_P1,
		TFA_CLIENT_P2, TFA_CLIENT_P3, TFA_CLIENT_P4, TFA_CLIENT_P5,
		TFA_CLIENT_P6, TFA_CLIENT_P7);

	/**
	 * The team's chance of a unique per raid without deaths is one in this, by team size from 1 to 8 (static since
	 * the game updates of 11 and 18 November 2026).
	 */
	private static final double[] ONE_IN = {17, 17, 12.5, 10.5, 9.5, 8.5, 8, 7.5};

	static final BossData DATA = BossData.builder()
		.id(ID).displayName("Fractured Archive").nameNpcId(NpcID.TFA_OCELLUS_P1)
		// Each challenge boss's first form (hitsplat targets in the logs; the three unseen bosses are their gameval ids)
		.bossNpcIds(ImmutableSet.of(NpcID.TFA_GUARDIAN, NpcID.TFA_BORK, NpcID.TFA_JELLY_BOSS, NpcID.TFA_XARTH,
			NpcID.TFA_EZEKIEL, NpcID.TFA_MOIA, NpcID.TFA_DAGONHAI_LEADER, NpcID.TFA_OCELLUS_P1))
		.tripModel(TripModel.ONE_RAID).drops(ImmutableList.of(
			// Each unique's share of the team's one roll, out of 15: Rondache, Zorya's tome, the Horn of Bran, Ascension
			// crossbows, Obligator
			unique(RONDACHE, 5),
			unique(ZORYAS_TOME_UNCHARGED, 4),
			unique(TFA_ZEAL_REWARD, 3),
			unique(ASCENSION_CROSSBOWS, 2),
			unique(OBLIGATOR_UNCHARGED, 1),
			// Orion, Ocellus's pet: each player's own roll
			ExpectedDrop.pet(OCELLUSPET, 1 / 750.0),
			// The Archivist's folio and the four elemental fragments are tertiary; nothing is expected of them
			ExpectedDrop.tertiary(ARCHIVISTS_FOLIO_EMPTY, 0),
			ExpectedDrop.tertiary(TFA_MOTE_AIR, 0),
			ExpectedDrop.tertiary(TFA_MOTE_WATER, 0),
			ExpectedDrop.tertiary(TFA_MOTE_EARTH, 0),
			ExpectedDrop.tertiary(TFA_MOTE_FIRE, 0)))
		// A team rolls for one unique, which goes to one player by contribution
		.dropModel((uniques, context) -> chance(context))
		// RuneLite's record keys for the raid, by its Loot Tracker event name and Chat Commands' lower-cased boss name
		// (seen on the account, 2026-12-07)
		.allTimeSources(ImmutableList.of(new AllTimeSource("drops_EVENT_Fractured Archive", "fractured archive", null)))
		// The OSRS Wiki's chest table groups. The folio and the elemental fragments are tertiary drops, kept apart from
		// the uniques.
		.lootCategories(LootCategories.builder()
			.put(LootCategories.RUNES, NATURERUNE, ASTRALRUNE, BLOODRUNE, SOULRUNE, EARTHRUNE)
			.resources(SAPPHIRE, EMERALD, RUBY, DIAMOND, UNCUT_SAPPHIRE,
				UNCUT_EMERALD, UNCUT_RUBY, UNCUT_DIAMOND, IRON_ORE, ADAMANTITE_ORE,
				RUNITE_ORE, ASCENSION_SHARDS, EARTH_ORB, DESICCATED_PAGE, BLANKRUNE_HIGH,
				MAHOGANY_LOGS, RAW_SHARK, WINE_OF_ZAMORAK)
			.herbsAndSeeds(UNIDENTIFIED_HARRALANDER, UNIDENTIFIED_RANARR, UNIDENTIFIED_TOADFLAX,
				SNAPDRAGON_SEED, KWUARM_SEED, SNAPE_GRASS_SEED, YEW_SEED)
			.gear(BATTLESTAFF, DRAGON_PLATELEGS, DRAGON_PLATESKIRT, RUNE_KITESHIELD)
			.other(ARCHIVISTS_FOLIO_EMPTY, TFA_MOTE_AIR, TFA_MOTE_WATER, TFA_MOTE_EARTH,
				TFA_MOTE_FIRE, CABBAGE)
			.build())
		.luckApproximate(true).build();

	public FracturedArchiveBoss() {
		super(DATA);
	}

	/**
	 * RuneLite's Loot Tracker names the reward chest's event "Fractured Archive" (its 1.13.3 build); the type is
	 * taken to be EVENT like the Theatre of Blood's (unverified: no raid was completed).
	 */
	@Override
	public boolean isRaidLootEvent(String name, LootRecordType type) { return "Fractured Archive".equals(name); }

	/**
	 * Your chance of a unique on a raid: the team's divided by the team size (a team of 4 when unknown), which
	 * assumes equal contribution and no deaths.
	 */
	private static double chance(KillContext context) {
		int team = Math.min(context.teamSize(4), 8);
		return 1 / ONE_IN[team - 1] / team;
	}

	private static ExpectedDrop unique(int itemId, int weight) {
		return new ExpectedDrop(itemId, DropKind.UNIQUE, context -> chance(context) * weight / 15);
	}

	@Override public KillContext pastKillContext(String variant, int pastTeamSize) {
		return new KillContext(null, pastTeamSize);
	}

	@Override public boolean isFightStartOnSpawn() { return false; }

	/**
	 * Each challenge's clock starts at "Challenge started: ...".
	 */
	@Override
	public Long fightStartDelayMs(String text) { return TfaMessages.challengeStarted(text) != null ? 0L : null; }

	@Override public boolean isRaidRoomComplete(String text) { return TfaMessages.challengeComplete(text) != null; }

	@Override public RaidCompletion raidCompletion(String text) { return TfaMessages.completion(text); }

	@Override public Long raidTimeMs(String text) { return TfaMessages.totalTimeMs(text); }

	@Override public boolean isOwnRaidDeath(String text) { return TfaMessages.isOwnDeath(text); }

	@Override public boolean isRaidFailed(String text) { return TfaMessages.isWipe(text); }

	@Override public boolean isRaidAbandoned(String text) { return TfaMessages.isAbandon(text); }

	/**
	 * After a wipe you're put in the lobby with your items in a gravestone: "Check" on it, then Unlock, takes the fee
	 * from the bank ("Payment has been taken from your bank: 125,000 x Coins" on every wipe logged, under 5
	 * completions).
	 */
	@Override public Set<Integer> getGraveHelperNpcs() { return GRAVESTONES; }

	/**
	 * Every room is an instance and the only ways out lead to the lobby, so an instance that isn't the lobby is still
	 * the raid (the three unseen bosses' rooms).
	 */
	@Override public boolean isStillInside(IntUnaryOperator varbits, int region, boolean instanced) {
		return instanced && region != LOBBY_REGION_ID;
	}

	/**
	 * "Spectate" on the lobby's Strategy board puts you in a raid's rooms with the party status at 0; in your own raid
	 * it's 1 in the party and 2 once the raid starts (log of 2026-10-23).
	 */
	@Override public boolean isParticipant(IntUnaryOperator varbits) {
		return varbits.applyAsInt(TFA_CLIENT_PARTYSTATUS) != 0;
	}

	@Override public List<Integer> getTeamSlotVarbits() { return TEAM_SLOTS; }

	@Override public List<TripStat> getCsvColumns() { return ImmutableList.of(TEAM, getProfitCell()); }

	@Override public String tripDetail(Trip trip) {
		Integer team = first(trip, Kill::getPartySize);
		if (team == null) {
			return null;
		}
		return "Raid · " + (team == 1 ? "solo" : "team of " + team);
	}
}
