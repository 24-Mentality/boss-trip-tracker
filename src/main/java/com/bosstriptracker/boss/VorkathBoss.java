package com.bosstriptracker.boss;

import com.google.common.collect.*;
import java.util.*;
import net.runelite.api.gameval.*;

/**
 * Vorkath, on Ungael. Regions, messages and the fight clock are from the diagnostic log of 2026-10-23 (2 kills, KC
 * 4,339 and 4,340), checked against a tracked trip with a death on 2026-12-07 (KC 4,341 and 4,342); rates are from
 * the OSRS Wiki.
 */
public final class VorkathBoss extends BossDefinition
{
	public static final String ID = "vorkath";

	/**
	 * Torfinn, who keeps the items lost dying, at both ends of his boat trip.
	 */
	private static final Set<Integer> TORFINN = ImmutableSet.of(NpcID.TORFINN_COLLECT_RELLEKKA, NpcID.TORFINN_COLLECT_UNGAEL,
		NpcID.TORFINN_TRAVEL_RELLEKKA, NpcID.TORFINN_TRAVEL_UNGAEL);
	private static final double VISAGE_RATE = 1 / 5_000.0;

	static final BossData DATA = BossData.builder()
		.id(ID)
		.displayName("Vorkath")
		// The sleeping Vorkath is only poked; his spawn's death mustn't end the kill clock. Both all-time keys, under
		// his name, were listed on the account in the diagnostic log of 2026-12-07.
		.nameNpcId(NpcID.VORKATH)
		.drops(ImmutableList.of(
			ExpectedDrop.unique(ItemID.DRAGONBONE_NECKLACE, 1 / 1_000.0),
			ExpectedDrop.unique(ItemID.SKELETAL_VISAGE, VISAGE_RATE),
			ExpectedDrop.unique(ItemID.DRAGONFIRE_VISAGE, VISAGE_RATE),
			ExpectedDrop.pet(ItemID.VORKATHPET, 1 / 3_000.0),
			ExpectedDrop.tertiary(ItemID.JAR_OF_DECAY, 1 / 3_000.0)))
		// The OSRS Wiki's drop table groups (coins go to Coins by the generic rules)
		.lootCategories(LootCategories.builder()
			.gear(ItemID.RUNE_LONGSWORD, ItemID.RUNE_KITESHIELD, ItemID.BATTLESTAFF, ItemID.DRAGON_BATTLEAXE,
				ItemID.DRAGON_LONGSWORD, ItemID.DRAGON_PLATELEGS, ItemID.DRAGON_PLATESKIRT)
			.runesAndAmmo(ItemID.CHAOSRUNE, ItemID.DEATHRUNE, ItemID.WRATHRUNE)
			.resources(ItemID.DRAGON_BONES_SUPERIOR, ItemID.DRAGON_BONES, ItemID.DRAGONHIDE_BLUE, ItemID.DRAGONHIDE_GREEN,
				ItemID.DRAGONHIDE_RED, ItemID.DRAGONHIDE_BLACK, ItemID.SCALY_BLUEHIDE, ItemID.DRAGON_BOLTS_UNFEATHERED,
				ItemID.XBOWS_BOLT_TIPS_DRAGONSTONE, ItemID.XBOWS_BOLT_TIPS_ONYX, ItemID.XBOWS_BOLT_TIPS_DIAMOND,
				ItemID.XBOWS_BOLT_TIPS_EMERALD, ItemID.XBOWS_BOLT_TIPS_RUBY, ItemID.XBOWS_BOLT_TIPS_SAPPHIRE,
				ItemID.RUNE_DART_TIP, ItemID.DRAGON_DART_TIP, ItemID.DRAGON_ARROWHEADS, ItemID.ADAMANTITE_ORE,
				ItemID.MAGIC_LOGS, ItemID.DIAMOND, ItemID.DRAGONSTONE)
			.herbsAndSeeds(LootCategories.RARE_SEEDS)
			.other(ItemID.GRAPES, ItemID.WRATH_TALISMAN, ItemID.VORKATH_HEAD, ItemID.JAR_OF_DECAY, ItemID.KONAR_KEY)
			.build())
		.build();

	public VorkathBoss()
	{
		super(DATA);
	}

	/**
	 * The game's clock began 1 and 2 ticks after the first hitsplat on both kills, 13 and 15 ticks after "Poke" on the
	 * sleeping Vorkath: the first hit is the closest signal (within 1.2 s).
	 */
	@Override
	public boolean isFightStartOnSpawn()
	{
		return false;
	}

	@Override
	public boolean isFightStartOnFirstHit()
	{
		return true;
	}

	/**
	 * Items lost dying are kept by Torfinn for 100,000 coins. Recorded at death; the bank payment message seen when
	 * collecting from him in Rellekka ("Payment has been taken from your bank: 100,000 x Coins", 2026-12-07) would
	 * replace it if it ever differed.
	 */
	@Override
	public long getDeathFee()
	{
		return 100_000;
	}

	@Override
	public Set<Integer> getGraveHelperNpcs()
	{
		return TORFINN;
	}
}
