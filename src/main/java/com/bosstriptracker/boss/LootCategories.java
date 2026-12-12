package com.bosstriptracker.boss;

import com.google.common.collect.*;
import java.util.*;
import net.runelite.api.gameval.*;

/**
 * Names of the loot box categories, and a builder for a boss's item-to-category map. Categories are worked out
 * when the view is built and never saved, so they can be renamed freely.
 */
public final class LootCategories
{
	public static final String UNIQUES = "Uniques";
	/**
	 * The Forgotten Four's tablets, Awakener's orbs and quartz, rolled before the main table.
	 */
	public static final String SECONDARY_UNIQUES = "Secondary uniques";
	public static final String JEWELLERY = "Jewellery";
	public static final String WEAPONS = "Weapons";
	public static final String RESOURCES = "Resources";
	public static final String EGGS = "Eggs";
	public static final String RUNES = "Runes";
	public static final String RUNES_AND_AMMO = "Runes & ammo";
	public static final String CONSUMABLES = "Consumables";
	public static final String COINS = "Coins";
	public static final String HERBS_AND_SEEDS = "Herbs & seeds";
	public static final String GEAR = "Gear";
	public static final String OTHER = "Other";

	/**
	 * The rare seed drop table (OSRS Wiki), shared by Vorkath and the Phantom Muspah.
	 */
	static final int[] RARE_SEEDS = {ItemID.RANARR_SEED, ItemID.SNAPDRAGON_SEED, ItemID.TORSTOL_SEED, ItemID.WATERMELON_SEED,
		ItemID.WILLOW_SEED, ItemID.MAHOGANY_SEED, ItemID.MAPLE_SEED, ItemID.TEAK_SEED, ItemID.YEW_SEED,
		ItemID.PAPAYA_TREE_SEED, ItemID.MAGIC_TREE_SEED, ItemID.PALM_TREE_SEED, ItemID.SPIRIT_TREE_SEED,
		ItemID.DRAGONFRUIT_TREE_SEED, ItemID.REDWOOD_TREE_SEED};

	private LootCategories()
	{
	}

	static Builder builder()
	{
		return new Builder();
	}

	static final class Builder
	{
		private final ImmutableMap.Builder<Integer, String> map = ImmutableMap.builder();

		/**
		 * @param itemIds unnoted item ids; noted drops are canonicalised before the lookup
		 */
		Builder put(String category, int... itemIds)
		{
			for (int itemId : itemIds)
			{
				map.put(itemId, category);
			}
			return this;
		}

		Builder gear(int... itemIds)
		{
			return put(GEAR, itemIds);
		}

		Builder resources(int... itemIds)
		{
			return put(RESOURCES, itemIds);
		}

		Builder runesAndAmmo(int... itemIds)
		{
			return put(RUNES_AND_AMMO, itemIds);
		}

		Builder consumables(int... itemIds)
		{
			return put(CONSUMABLES, itemIds);
		}

		Builder herbsAndSeeds(int... itemIds)
		{
			return put(HERBS_AND_SEEDS, itemIds);
		}

		Builder other(int... itemIds)
		{
			return put(OTHER, itemIds);
		}

		/**
		 * @throws IllegalArgumentException if an item was put in two categories
		 */
		Map<Integer, String> build()
		{
			return map.build();
		}
	}
}
