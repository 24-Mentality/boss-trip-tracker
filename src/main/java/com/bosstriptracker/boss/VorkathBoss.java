package com.bosstriptracker.boss;

import static net.runelite.api.gameval.ItemID.*;
import com.google.common.collect.*;
import java.util.*;
import net.runelite.api.gameval.*;

/**
 * Vorkath, on Ungael. Regions, messages and the fight clock are from the diagnostic log of 2026-10-23 (2 kills, KC
 * 4,339 and 4,340), checked against a tracked trip with a death on 2026-12-07 (KC 4,341 and 4,342); rates are from
 * the OSRS Wiki.
 */
public final class VorkathBoss extends BossDefinition {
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
			ExpectedDrop.unique(DRAGONBONE_NECKLACE, 1 / 1_000.0),
			ExpectedDrop.unique(SKELETAL_VISAGE, VISAGE_RATE),
			ExpectedDrop.unique(DRAGONFIRE_VISAGE, VISAGE_RATE),
			ExpectedDrop.pet(VORKATHPET, 1 / 3_000.0),
			ExpectedDrop.tertiary(JAR_OF_DECAY, 1 / 3_000.0)))
		// The OSRS Wiki's drop table groups (coins go to Coins by the generic rules)
		.lootCategories(LootCategories.builder()
			.gear(RUNE_LONGSWORD, RUNE_KITESHIELD, BATTLESTAFF, DRAGON_BATTLEAXE,
				DRAGON_LONGSWORD, DRAGON_PLATELEGS, DRAGON_PLATESKIRT)
			.runesAndAmmo(CHAOSRUNE, DEATHRUNE, WRATHRUNE)
			.resources(DRAGON_BONES_SUPERIOR, DRAGON_BONES, DRAGONHIDE_BLUE, DRAGONHIDE_GREEN,
				DRAGONHIDE_RED, DRAGONHIDE_BLACK, SCALY_BLUEHIDE, DRAGON_BOLTS_UNFEATHERED,
				XBOWS_BOLT_TIPS_DRAGONSTONE, XBOWS_BOLT_TIPS_ONYX, XBOWS_BOLT_TIPS_DIAMOND,
				XBOWS_BOLT_TIPS_EMERALD, XBOWS_BOLT_TIPS_RUBY, XBOWS_BOLT_TIPS_SAPPHIRE,
				RUNE_DART_TIP, DRAGON_DART_TIP, DRAGON_ARROWHEADS, ADAMANTITE_ORE,
				MAGIC_LOGS, DIAMOND, DRAGONSTONE)
			.herbsAndSeeds(LootCategories.RARE_SEEDS)
			.other(GRAPES, WRATH_TALISMAN, VORKATH_HEAD, JAR_OF_DECAY, KONAR_KEY)
			.build())
		.build();

	public VorkathBoss() {
		super(DATA);
	}

	/**
	 * The game's clock began 1 and 2 ticks after the first hitsplat on both kills, 13 and 15 ticks after "Poke" on the
	 * sleeping Vorkath: the first hit is the closest signal (within 1.2 s).
	 */
	@Override
	public boolean isFightStartOnSpawn() {
		return false;
	}

	@Override
	public boolean isFightStartOnFirstHit() {
		return true;
	}

	/**
	 * Items lost dying are kept by Torfinn for 100,000 coins. Recorded at death; the bank payment message seen when
	 * collecting from him in Rellekka ("Payment has been taken from your bank: 100,000 x Coins", 2026-12-07) would
	 * replace it if it ever differed.
	 */
	@Override
	public long getDeathFee() {
		return 100_000;
	}

	@Override
	public Set<Integer> getGraveHelperNpcs() {
		return TORFINN;
	}
}
