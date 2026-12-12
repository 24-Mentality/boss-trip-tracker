package com.bosstriptracker.boss;

import com.google.common.collect.*;
import net.runelite.api.gameval.*;

/**
 * The Phantom Muspah, in its instanced cavern under Ghorrock. Regions, messages and the fight clock are from the
 * diagnostic log of 2026-10-23 (2 kills, KC 916 and 917), checked against a tracked trip on 2026-12-07 (KC 918 and
 * 919); rates are from the OSRS Wiki.
 */
public final class PhantomMuspahBoss extends BossDefinition
{
	public static final String ID = "phantom_muspah";

	/**
	 * The game's clock started 5 ticks after the cavern loaded and, for the second kill, exactly 50 ticks after the
	 * first (the wiki's respawn time): when the Muspah spawns. Exact on both kills of 2026-12-07, where the spawn was
	 * logged (230 and 213 ticks before the kill-count messages of 2:18.00 and 2:07.80). Both all-time keys, under its
	 * name, were listed on the account in the diagnostic log of 2026-12-07.
	 */
	static final BossData DATA = BossData.builder()
		.id(ID)
		.displayName("Phantom Muspah")
		.nameNpcId(NpcID.MUSPAH)
		// Its forms through the fight; a change between them doesn't restart the clock
		.bossNpcIds(ImmutableSet.of(NpcID.MUSPAH, NpcID.MUSPAH_MELEE, NpcID.MUSPAH_SOULSPLIT, NpcID.MUSPAH_FINAL,
			NpcID.MUSPAH_TELEPORT))
		.drops(ImmutableList.of(
			ExpectedDrop.unique(ItemID.VENATOR_SHARD, 1 / 100.0),
			ExpectedDrop.pet(ItemID.MUSPAHPET, 1 / 2_500.0),
			ExpectedDrop.tertiary(ItemID.ANCIENT_ICON, 2 / 100.0),
			ExpectedDrop.tertiary(ItemID.FROZEN_CACHE, 4 / 100.0)))
		// The OSRS Wiki's drop table groups
		.lootCategories(LootCategories.builder()
			.consumables(ItemID.SHARK, ItemID.SUMMER_PIE, ItemID._3DOSEANCIENTBREW, ItemID._3DOSERANGERSPOTION,
				ItemID._3DOSE2RESTORE, ItemID._3DOSEPRAYERRESTORE)
			.gear(ItemID.RUNE_KITESHIELD, ItemID.DRAGON_PLATESKIRT, ItemID.RUNE_PLATELEGS, ItemID.BLACK_DRAGONHIDE_BODY,
				ItemID.DRAGON_PLATELEGS, ItemID.RUNE_SWORD)
			.runesAndAmmo(ItemID.LAWRUNE, ItemID.SOULRUNE, ItemID.DEATHRUNE, ItemID.SMOKERUNE, ItemID.CHAOSRUNE,
				ItemID.FIRERUNE, ItemID.MCANNONBALL)
			.herbsAndSeeds(ItemID.UNIDENTIFIED_TOADFLAX, ItemID.UNIDENTIFIED_KWUARM, ItemID.UNIDENTIFIED_DWARF_WEED,
				ItemID.UNIDENTIFIED_CADANTINE, ItemID.UNIDENTIFIED_LANTADYME)
			.herbsAndSeeds(LootCategories.RARE_SEEDS)
			.resources(ItemID.ADAMANTITE_ORE, ItemID.GOLD_ORE, ItemID.PLANK_TEAK, ItemID.MOLTEN_GLASS, ItemID.BLANKRUNE_HIGH,
				ItemID.COAL, ItemID.RUNITE_ORE, ItemID.SILVER_ORE, ItemID.WATER_ORB, ItemID.DRAGON_BOLTS_UNFEATHERED,
				ItemID.LIMPWURT_ROOT, ItemID.RAW_SHARK, ItemID.SHARK_LURE, ItemID.MANTARAY)
			.other(ItemID.ANCIENT_ESSENCE, ItemID.ANCIENT_ICON, ItemID.FROZEN_CACHE, ItemID.KONAR_KEY)
			.build())
		// Dying leaves your items in a gravestone outside the instance (OSRS Wiki); the fee is estimated at death and
		// replaced by the bank payment message when the grave is checked (the message is the one seen at the Doom of
		// Mokhaiotl's grave)
		.gravestoneFeeEstimated(true)
		.build();

	public PhantomMuspahBoss()
	{
		super(DATA);
	}
}
