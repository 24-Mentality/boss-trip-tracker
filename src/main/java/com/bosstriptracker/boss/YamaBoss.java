package com.bosstriptracker.boss;

import com.google.common.collect.*;
import java.util.*;
import net.runelite.api.gameval.*;

/**
 * Yama, in his instanced domain at the bottom of the Chasm of Fire. Regions, messages and the fight clock are from the
 * diagnostic log of 2026-12-10 (2 solo kills, success counts 177 and 178, each trip left by a house teleport); rates
 * are from the OSRS Wiki. Duos weren't logged: the wiki has each player roll their own loot at a chance scaled by
 * their share of the damage, which isn't counted here (every kill is taken as solo).
 */
public final class YamaBoss extends BossDefinition
{
	public static final String ID = "yama";

	/**
	 * The wiki's roll: 1/120 for the unique table, then 3/5 an oathplate piece (each 1/3) or 2/5 the horn.
	 */
	private static final double OATHPLATE_PIECE_RATE = 1 / 600.0;
	/**
	 * Each rolled only when the unique table missed: 1/12 for the dossier, then 1/30 the lockbox ((119 / 120) x
	 * (11 / 12) / 30, about 1/33), then 1/15 the shards (12 at a time, so they aren't followed as a drop: a count of
	 * items would read as 12 drops). The lockbox isn't followed either: once opened, its loot line becomes what was
	 * inside ({@link #getOpenedItems()}).
	 */
	public static final double DOSSIER_RATE = (119 / 120.0) / 12;

	/**
	 * Both all-time keys, under his name, were listed on the account in the diagnostic log of 2026-12-10 (the Loot
	 * Tracker's record holds 28 of the 176 kills then).
	 */
	static final BossData DATA = BossData.builder()
		.id(ID)
		.displayName("Yama")
		// Only the fighting Yama: the one on the throne (YAMA_THRONE_OCCUPIED) shares his name but reappears after
		// every kill, and the Judge of Yama appearing mid-fight mustn't restart the clock
		.nameNpcId(NpcID.YAMA)
		.drops(ImmutableList.of(
			ExpectedDrop.unique(ItemID.OATHPLATE_HELM, OATHPLATE_PIECE_RATE),
			ExpectedDrop.unique(ItemID.OATHPLATE_CHEST, OATHPLATE_PIECE_RATE),
			ExpectedDrop.unique(ItemID.OATHPLATE_LEGS, OATHPLATE_PIECE_RATE),
			ExpectedDrop.unique(ItemID.SOULFLAME_HORN, 1 / 300.0),
			ExpectedDrop.pet(ItemID.YAMAPET, 1 / 2_500.0),
			ExpectedDrop.tertiary(ItemID.YAMA_DOSSIER, DOSSIER_RATE)))
		// The OSRS Wiki's drop table groups
		.lootCategories(LootCategories.builder()
			.consumables(ItemID.PINEAPPLE_PIZZA, ItemID.WILD_PIE, ItemID._3DOSEPRAYERRESTORE, ItemID.BRUTAL_2DOSE2RESTORE,
				ItemID.BRUTAL_2DOSEPOTIONOFZAMORAK)
			.gear(ItemID.RUNE_CHAINBODY, ItemID.BATTLESTAFF, ItemID.RUNE_PLATEBODY, ItemID.DRAGON_PLATESKIRT,
				ItemID.DRAGON_PLATELEGS)
			.runesAndAmmo(ItemID.BLOODRUNE, ItemID.LAWRUNE, ItemID.SMOKERUNE, ItemID.SOULRUNE, ItemID.FIRERUNE,
				ItemID.WRATHRUNE, ItemID.XBOWS_BOLT_TIPS_ONYX)
			.resources(ItemID.EMERALD, ItemID.RUBY, ItemID.DIAMOND, ItemID.DIABOLIC_WORMS, ItemID.DEMONIC_TALLOW_BARREL_FULL)
			.other(ItemID.TELEPORTSCROLL_CHASMOFFIRE, ItemID.YAMA_DOSSIER, ItemID.FORGOTTEN_LOCKBOX, ItemID.OATHPLATE_SHARDS)
			.build())
		// Always a dangerous death: items go to a grave by the Voice of Yama, outside the instance (OSRS Wiki). The fee
		// is estimated at death and replaced by the bank payment message when the grave is checked, as at the other
		// gravestone bosses. Seen on both tracked deaths (2026-12-11): the grave by the Voice of Yama and "Payment has
		// been taken from your bank: 500,000 x Coins" replacing the estimate.
		.gravestoneFeeEstimated(true)
		.build();

	public YamaBoss()
	{
		super(DATA);
	}

	/**
	 * "You open the forgotten lockbox and find 1x dragon platelegs inside!", with the Loot Tracker's EVENT "Forgotten
	 * lockbox" listing what was inside (2026-12-11).
	 */
	@Override
	public Set<Integer> getOpenedItems()
	{
		return ImmutableSet.of(ItemID.FORGOTTEN_LOCKBOX);
	}

	/**
	 * The game's clock began exactly 3 ticks after the fighting Yama appeared on both logged kills (spawn at ticks 684
	 * and 1781, "Fight duration" of 6:56.40 and 7:25.20 ending at 1381 and 2526). "Challenge" on Yama's throne was 6
	 * and 7 ticks before the clock, so it doesn't fit.
	 */
	@Override
	public long fightStartAfterSpawnMs()
	{
		return 3 * 600L;
	}
}
