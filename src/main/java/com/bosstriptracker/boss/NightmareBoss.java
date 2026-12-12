package com.bosstriptracker.boss;

import com.bosstriptracker.Texts;
import com.bosstriptracker.model.*;
import com.google.common.collect.*;
import java.util.*;
import net.runelite.api.gameval.*;
import net.runelite.http.api.loottracker.*;

/**
 * The Nightmare, with Phosani's Nightmare and the regular Nightmare as variants. Only Phosani's is tracked so far:
 * its regions, messages and NPCs come from the diagnostic log of 2026-09-28 (PROJECT_BRIEF.md, "Observed in-game").
 * The regular Nightmare is not verified yet, so its kills aren't recognised. Rates are from the OSRS Wiki.
 */
public final class NightmareBoss extends BossDefinition
{
	public static final String ID = "nightmare";
	public static final String PHOSANI = "phosani";
	public static final String REGULAR = "regular";

	/**
	 * The message box after "Drink-from" on the Pool of Nightmares (log of 2026-09-28); the dream loads within a few
	 * ticks of the click.
	 */
	static final String POOL_MESSAGE = "The Nightmare pulls you into Phosani's dream as you drink from the pool.";

	/**
	 * Phosani's per-kill rates (OSRS Wiki).
	 */
	public static final double INQUISITOR_PIECE_RATE = 1 / 700.0;
	public static final double MACE_RATE = 31 / 35_000.0;
	public static final double STAFF_RATE = 69 / 35_000.0;
	public static final double ORB_RATE = 1 / 1_600.0;

	/**
	 * The fight clock starts 8 ticks after "The Nightmare has awoken!" (or "…has reawoken!" for later kills in the
	 * same dream): the phase durations add up to the reported fight duration from there, on every kill in the log.
	 */
	private static final long FIGHT_START_DELAY_MS = 8 * 600;
	private static final Set<String> FIGHT_START_MESSAGES = ImmutableSet.of(
		"The Nightmare has awoken!", "The Nightmare has reawoken!");

	/**
	 * Sister Senga returns items after a death in Phosani's dream, for "Payment has been taken from your bank: 60,000 x
	 * Coins". Shura does it for the regular Nightmare (unverified).
	 */
	private static final Set<Integer> RECLAIM_NPCS = ImmutableSet.of(NpcID.NIGHTMARE_CHALLENGE_SISTER_2OP, NpcID.SHURA_2OP);

	private static final Set<Integer> STAKES = ImmutableSet.of(ItemID.BLISTERWOOD_STAKE);

	/**
	 * The Nightmare's table entry; its own mechanics (the fight clock, Sister Senga's fee, blisterwood stakes) are the
	 * overrides below.
	 */
	static final BossData DATA = BossData.builder()
		.id(ID)
		.displayName("Nightmare")
		.nameNpcId(NpcID.NIGHTMARE_CHALLENGE_INITIAL)
		// Phosani's changes NPC id with each phase
		.bossNpcIds(ImmutableSet.of(
			NpcID.NIGHTMARE_CHALLENGE_INITIAL,
			NpcID.NIGHTMARE_CHALLENGE_PHASE_01, NpcID.NIGHTMARE_CHALLENGE_PHASE_02, NpcID.NIGHTMARE_CHALLENGE_PHASE_03,
			NpcID.NIGHTMARE_CHALLENGE_PHASE_04, NpcID.NIGHTMARE_CHALLENGE_PHASE_05,
			NpcID.NIGHTMARE_CHALLENGE_WEAK_PHASE_01, NpcID.NIGHTMARE_CHALLENGE_WEAK_PHASE_02,
			NpcID.NIGHTMARE_CHALLENGE_WEAK_PHASE_03, NpcID.NIGHTMARE_CHALLENGE_WEAK_PHASE_04,
			NpcID.NIGHTMARE_CHALLENGE_BLAST, NpcID.NIGHTMARE_CHALLENGE_DYING))
		.variants(ImmutableList.of(
			new BossVariant(PHOSANI, "Phosani's", false),
			// Not recognised yet (no diagnostic log of a regular kill), so it has no chip
			new BossVariant(REGULAR, "Regular", false, false)))
		.killNames(ImmutableMap.of("Phosani's Nightmare", PHOSANI))
		.drops(ImmutableList.of(
			ExpectedDrop.unique(ItemID.INQUISITORS_HELM, INQUISITOR_PIECE_RATE),
			ExpectedDrop.unique(ItemID.INQUISITORS_BODY, INQUISITOR_PIECE_RATE),
			ExpectedDrop.unique(ItemID.INQUISITORS_SKIRT, INQUISITOR_PIECE_RATE),
			ExpectedDrop.unique(ItemID.INQUISITORS_MACE, MACE_RATE),
			ExpectedDrop.unique(ItemID.NIGHTMARE_STAFF, STAFF_RATE),
			ExpectedDrop.unique(ItemID.ELDRITCH_ORB, ORB_RATE),
			ExpectedDrop.unique(ItemID.HARMONISED_ORB, ORB_RATE),
			ExpectedDrop.unique(ItemID.VOLATILE_ORB, ORB_RATE),
			ExpectedDrop.pet(ItemID.NIGHTMAREPET, 1 / 1_400.0),
			ExpectedDrop.tertiary(ItemID.JAR_OF_DREAMS, 1 / 4_000.0)))
		// Any unique: the sum of the unique rates, about 1/111 as the wiki gives
		.dropModel(DropModel.anyUniqueRate(3 * INQUISITOR_PIECE_RATE + MACE_RATE + STAFF_RATE + 3 * ORB_RATE))
		// Keys seen in the RS profile config. The regular Nightmare's ("drops_NPC_The Nightmare", "nightmare") is left
		// out until its kills are tracked: its odds depend on the team size.
		.allTimeSources(ImmutableList.of(new AllTimeSource("drops_NPC_Phosani's Nightmare", "phosani's nightmare", PHOSANI)))
		// The OSRS Wiki's Phosani's Nightmare drop table groups (the regular Nightmare drops the same items;
		// coins go to Coins by the generic rules)
		.lootCategories(LootCategories.builder()
			.runesAndAmmo(ItemID.COSMICRUNE, ItemID.NATURERUNE, ItemID.DEATHRUNE, ItemID.BLOODRUNE, ItemID.SOULRUNE,
				ItemID.MCANNONBALL, ItemID.RUNE_ARROW)
			.resources(ItemID.MITHRIL_ORE, ItemID.COAL, ItemID.GOLD_ORE, ItemID.ADAMANTITE_ORE, ItemID.RUNITE_ORE,
				ItemID.MAGIC_LOGS, ItemID.UNIDENTIFIED_CADANTINE, ItemID.UNIDENTIFIED_TORSTOL, ItemID.SNAPDRAGON_SEED,
				ItemID.UNCUT_EMERALD, ItemID.UNCUT_RUBY)
			.consumables(ItemID.BASS, ItemID.SHARK, ItemID._3DOSEPRAYERRESTORE, ItemID.SANFEW_SALVE_3_DOSE,
				ItemID._3DOSEPOTIONOFSARADOMIN, ItemID._3DOSEPOTIONOFZAMORAK)
			.other(ItemID.BIG_BONES, ItemID.JAR_OF_DREAMS)
			.build())
		.build();

	public NightmareBoss()
	{
		super(DATA);
	}

	@Override
	public boolean isLootEvent(String name, LootRecordType type, String bossName)
	{
		// Loot lands on the floor, and the Loot Tracker's event already lists all of it
		return type == LootRecordType.NPC && name != null && getKillNames().containsKey(name);
	}

	/**
	 * Only Phosani's is tracked, and a regular Nightmare fight may be in the same region: a trip starts once the pool's
	 * message or one of Phosani's own NPCs (different ids from the regular Nightmare's) has been seen.
	 */
	@Override
	public boolean isEntryEvidenceNeeded()
	{
		return true;
	}

	@Override
	public boolean isEntryMessage(String text)
	{
		return POOL_MESSAGE.equals(text);
	}

	@Override
	public boolean isFightStartOnSpawn()
	{
		return false;
	}

	@Override
	public Long fightStartDelayMs(String text)
	{
		return FIGHT_START_MESSAGES.contains(text) ? FIGHT_START_DELAY_MS : null;
	}

	/**
	 * One page for both: "Phosani's Nightmare kills: 194" and "Nightmare kills: 2".
	 */
	@Override
	public Integer collectionLogKills(Map<String, Integer> counts, String variant)
	{
		Integer phosani = counts.get("Phosani's Nightmare kills");
		Integer regular = counts.get("Nightmare kills");
		if (PHOSANI.equals(variant))
		{
			return phosani;
		}
		if (REGULAR.equals(variant))
		{
			return regular;
		}
		return sum(phosani, regular);
	}

	@Override
	public String getChargeNote(ChargeType type)
	{
		// Leaving out the thrall's hits, four Check readings (2026-09-28/29) that used 90, 52, 130 and 15 charges
		// count 95, 51, 137 and 14
		return type == ChargeType.BLOOD_FURY
			? Texts.get("NightmareBoss.1")
			: null;
	}

	@Override
	public Set<Integer> getRecoverableItems()
	{
		// Thrown at sleepwalkers: they leave the equipment, land on the floor (yours) and are picked back up
		return STAKES;
	}

	@Override
	public Set<Integer> getGraveHelperNpcs()
	{
		return RECLAIM_NPCS;
	}

	@Override
	public List<TripStat> getCsvColumns()
	{
		return ImmutableList.of(getProfitCell());
	}
}
