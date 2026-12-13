package com.bosstriptracker.boss;

import static net.runelite.api.gameval.ItemID.*;

import com.google.common.collect.*;
import java.util.*;
import net.runelite.api.gameval.*;

/**
 * Names of the loot box categories, and a builder for a boss's item-to-category map. Categories are worked out
 * when the view is built and never saved, so they can be renamed freely.
 */
public final class LootCategories {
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
	static final int[] RARE_SEEDS = {RANARR_SEED, SNAPDRAGON_SEED, TORSTOL_SEED, WATERMELON_SEED,
		WILLOW_SEED, MAHOGANY_SEED, MAPLE_SEED, TEAK_SEED, YEW_SEED,
		PAPAYA_TREE_SEED, MAGIC_TREE_SEED, PALM_TREE_SEED, SPIRIT_TREE_SEED,
		DRAGONFRUIT_TREE_SEED, REDWOOD_TREE_SEED};

	private LootCategories() {
	}

	static Builder builder() {
		return new Builder();
	}

	static final class Builder {
		private final ImmutableMap.Builder<Integer, String> map = ImmutableMap.builder();

		/**
		 * @param itemIds unnoted item ids; noted drops are canonicalised before the lookup
		 */
		Builder put(String category, int... itemIds) {
			for (int itemId : itemIds) {
				map.put(itemId, category);
			}
			return this;
		}

		Builder gear(int... itemIds) {
			return put(GEAR, itemIds);
		}

		Builder resources(int... itemIds) {
			return put(RESOURCES, itemIds);
		}

		Builder runesAndAmmo(int... itemIds) {
			return put(RUNES_AND_AMMO, itemIds);
		}

		Builder consumables(int... itemIds) {
			return put(CONSUMABLES, itemIds);
		}

		Builder herbsAndSeeds(int... itemIds) {
			return put(HERBS_AND_SEEDS, itemIds);
		}

		Builder other(int... itemIds) {
			return put(OTHER, itemIds);
		}

		/**
		 * @throws IllegalArgumentException if an item was put in two categories
		 */
		Map<Integer, String> build() {
			return map.build();
		}
	}
}
