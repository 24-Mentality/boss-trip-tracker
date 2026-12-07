package com.bosstriptracker.boss;

import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;

/**
 * Nex, in the Ancient Prison. Rates and the drop table are from the OSRS Wiki; the region is the one RuneLite's
 * Discord plugin lists for Nex; the record keys are the ones seen on the account (PROJECT_BRIEF.md).
 * <p>
 * Not in {@link BossRegistry} yet: no Nex kill has been logged, so nothing about the fight itself is known. The
 * bank lobby is thought to share the chamber's region, which would make a trip of standing at the bank; how a team's
 * size shows, where you respawn and how the reclaim chest's payment reads are unknown too. One diagnostic trip with
 * "log everywhere" on settles all of it.
 */
public final class NexBoss extends TableBoss
{
	public static final String ID = "nex";
	/**
	 * Unverified in game: from RuneLite's Discord plugin.
	 */
	public static final int PRISON_REGION_ID = 11601;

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
	 * Team size assumed for kills that don't carry one.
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
		.dropModel(DropModel.teamShare(variant -> TEAM_UNIQUE_RATE, NexBoss::teamSize))
		.allTimeSources(ALL_TIME)
		.lootCategories(LOOT_CATEGORIES)
		.areaNoun("chamber")
		.emptyStateText("No trips yet. Fight Nex to start one.")
		.profitCell(new TripStat("MVP", "Kills where you were the most valuable player (your drop had big bones), out of"
			+ " this trip's kills.", trip -> mvpKills(trip.getKills()) + " / " + trip.getKills().size()))
		.build();

	public NexBoss()
	{
		super(DATA);
	}

	@Override
	public String getLuckNote()
	{
		return "Your chance per kill is the team's (1/43 for any unique) divided by the team size, which assumes equal"
			+ " contribution; the MVP's 10% higher chance isn't counted. The pet is taken as shared the same way.";
	}

	@Override
	public KillContext pastKillContext(String variant, int pastTeamSize)
	{
		return new KillContext(null, TYPICAL_TEAM_SIZE);
	}

	/**
	 * Only the most valuable player's drop has big bones (OSRS Wiki).
	 */
	static boolean isMvp(Kill kill)
	{
		for (ItemEntry entry : kill.getLoot())
		{
			if (entry.getItemId() == ItemID.BIG_BONES)
			{
				return true;
			}
		}
		return false;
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

	private static ExpectedDrop shared(int itemId, DropKind kind, double teamRate)
	{
		return new ExpectedDrop(itemId, kind, context -> teamRate / teamSize(context));
	}
}
