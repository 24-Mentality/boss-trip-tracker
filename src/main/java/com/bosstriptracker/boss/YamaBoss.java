package com.bosstriptracker.boss;

import com.bosstriptracker.tracking.ChatPatterns;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;

/**
 * Yama, in his instanced domain at the bottom of the Chasm of Fire. Regions, messages and the fight clock are from the
 * diagnostic log of 2026-12-10 (2 solo kills, success counts 177 and 178, each trip left by a house teleport); rates
 * are from the OSRS Wiki. Duos weren't logged: the wiki has each player roll their own loot at a chance scaled by
 * their share of the damage, which isn't counted here (every kill is taken as solo).
 */
public final class YamaBoss extends TableBoss
{
	public static final String ID = "yama";
	/**
	 * Yama's domain ("You enter Yama's Domain.", instanced), entered by "Travel" on the Voice of Yama in the Chasm of
	 * Fire, which is where you respawn and where the grave is (OSRS Wiki).
	 */
	public static final int DOMAIN_REGION_ID = 6045;
	public static final int CHASM_REGION_ID = 5789;
	/**
	 * The game's clock began exactly 3 ticks after the fighting Yama appeared on both logged kills (spawn at ticks 684
	 * and 1781, "Fight duration" of 6:56.40 and 7:25.20 ending at 1381 and 2526). "Challenge" on Yama's throne was 6
	 * and 7 ticks before the clock, so it doesn't fit.
	 */
	static final long FIGHT_START_AFTER_SPAWN_MS = 3 * 600L;

	/**
	 * The wiki's roll: 1/120 for the unique table, then 3/5 an oathplate piece (each 1/3) or 2/5 the horn.
	 */
	public static final double OATHPLATE_PIECE_RATE = 1 / 600.0;
	public static final double SOULFLAME_HORN_RATE = 1 / 300.0;
	/**
	 * Each rolled only when the unique table missed: 1/12 for the dossier, then 1/30 the lockbox, then 1/15 the shards
	 * (12 at a time, so they aren't followed as a drop: a count of items would read as 12 drops). The lockbox isn't
	 * followed either: once opened, its loot line becomes what was inside ({@link #getOpenedItems()}).
	 */
	public static final double DOSSIER_RATE = (119 / 120.0) / 12;
	public static final double LOCKBOX_RATE = (119 / 120.0) * (11 / 12.0) / 30;
	public static final double PET_RATE = 1 / 2_500.0;

	private static final List<ExpectedDrop> DROPS = ImmutableList.of(
		ExpectedDrop.fixed(ItemID.OATHPLATE_HELM, DropKind.UNIQUE, OATHPLATE_PIECE_RATE),
		ExpectedDrop.fixed(ItemID.OATHPLATE_CHEST, DropKind.UNIQUE, OATHPLATE_PIECE_RATE),
		ExpectedDrop.fixed(ItemID.OATHPLATE_LEGS, DropKind.UNIQUE, OATHPLATE_PIECE_RATE),
		ExpectedDrop.fixed(ItemID.SOULFLAME_HORN, DropKind.UNIQUE, SOULFLAME_HORN_RATE),
		ExpectedDrop.fixed(ItemID.YAMAPET, DropKind.PET, PET_RATE),
		ExpectedDrop.fixed(ItemID.YAMA_DOSSIER, DropKind.TERTIARY, DOSSIER_RATE));

	/**
	 * The OSRS Wiki's drop table groups.
	 */
	private static final Map<Integer, String> LOOT_CATEGORIES = LootCategories.builder()
		.put(LootCategories.UNIQUES, ItemID.OATHPLATE_HELM, ItemID.OATHPLATE_CHEST, ItemID.OATHPLATE_LEGS,
			ItemID.SOULFLAME_HORN, ItemID.YAMAPET)
		.put(LootCategories.CONSUMABLES, ItemID.PINEAPPLE_PIZZA, ItemID.WILD_PIE, ItemID._3DOSEPRAYERRESTORE,
			ItemID.BRUTAL_2DOSE2RESTORE, ItemID.BRUTAL_2DOSEPOTIONOFZAMORAK)
		.put(LootCategories.GEAR, ItemID.RUNE_CHAINBODY, ItemID.BATTLESTAFF, ItemID.RUNE_PLATEBODY,
			ItemID.DRAGON_PLATESKIRT, ItemID.DRAGON_PLATELEGS)
		.put(LootCategories.RUNES_AND_AMMO, ItemID.BLOODRUNE, ItemID.LAWRUNE, ItemID.SMOKERUNE, ItemID.SOULRUNE,
			ItemID.FIRERUNE, ItemID.WRATHRUNE, ItemID.XBOWS_BOLT_TIPS_ONYX)
		.put(LootCategories.RESOURCES, ItemID.EMERALD, ItemID.RUBY, ItemID.DIAMOND, ItemID.DIABOLIC_WORMS,
			ItemID.DEMONIC_TALLOW_BARREL_FULL)
		.put(LootCategories.OTHER, ItemID.TELEPORTSCROLL_CHASMOFFIRE, ItemID.YAMA_DOSSIER, ItemID.FORGOTTEN_LOCKBOX,
			ItemID.OATHPLATE_SHARDS)
		.build();

	/**
	 * Both keys were listed on the account in the diagnostic log of 2026-12-10 (the Loot Tracker's record holds 28 of
	 * the 176 kills then).
	 */
	private static final List<AllTimeSource> ALL_TIME = ImmutableList.of(new AllTimeSource("drops_NPC_Yama", "yama", null));

	static final BossData DATA = BossData.builder()
		.id(ID)
		.displayName("Yama")
		.iconItemId(ItemID.YAMAPET)
		.nameNpcId(NpcID.YAMA)
		// Only the fighting Yama: the one on the throne (YAMA_THRONE_OCCUPIED) shares his name but reappears after
		// every kill, and the Judge of Yama appearing mid-fight mustn't restart the clock
		.bossNpcIds(ImmutableSet.of(NpcID.YAMA))
		.regions(ImmutableSet.of(DOMAIN_REGION_ID))
		.waitingRegions(ImmutableSet.of(CHASM_REGION_ID))
		.drops(DROPS)
		.allTimeSources(ALL_TIME)
		.lootCategories(LOOT_CATEGORIES)
		.areaNoun("domain")
		.emptyStateText("No trips yet. Enter Yama's domain to start one.")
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

	@Override
	public long fightStartAfterSpawnMs()
	{
		return FIGHT_START_AFTER_SPAWN_MS;
	}

	/**
	 * Always a dangerous death: items go to a grave by the Voice of Yama, outside the instance (OSRS Wiki). The fee is
	 * estimated at death and replaced by the bank payment message when the grave is checked, as at the other
	 * gravestone bosses. Seen on both tracked deaths (2026-12-11): the grave by the Voice of Yama and "Payment has
	 * been taken from your bank: 500,000 x Coins" replacing the estimate.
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
}
