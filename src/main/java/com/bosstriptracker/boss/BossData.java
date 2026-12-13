package com.bosstriptracker.boss;

import com.google.common.collect.*;
import java.util.*;
import lombok.*;

/**
 * One boss as data: everything that isn't a mechanic of its own. A boss made only of this is a plain
 * {@link BossDefinition}; bosses with mechanics (a corpse choice, polishing, raid messages) add them as overrides.
 * Texts and regions are in text.properties under the boss's id (see {@link BossDefinition#text}); the icon is the
 * pet's.
 */
@Value
@Builder
public class BossData {
	String id;
	String displayName;
	/**
	 * Built from game logs and the OSRS Wiki but not yet checked through a whole trip in game: marked "beta" in the
	 * boss dropdown.
	 */
	boolean beta;
	/**
	 * NPC whose name the game uses in kill-count messages and Loot Tracker events.
	 */
	int nameNpcId;
	/**
	 * The boss's NPCs (any of its forms); empty for just {@link #nameNpcId}.
	 */
	@Builder.Default
	Set<Integer> bossNpcIds = ImmutableSet.of();
	/**
	 * Modes of the boss (e.g. Phosani's and the regular Nightmare); empty for none.
	 */
	@Builder.Default
	List<BossVariant> variants = ImmutableList.of();
	/**
	 * Names the game's kill-count message uses, to the variant each is ("Phosani's Nightmare" to Phosani's); empty to
	 * use the boss NPC's name.
	 */
	@Builder.Default
	Map<String, String> killNames = ImmutableMap.of();
	/**
	 * Several kills in an instance per trip, or one raid per trip.
	 */
	@Builder.Default
	TripModel tripModel = TripModel.INSTANCE_KILLS;
	/**
	 * Uniques, the pet and tertiaries followed by the luck numbers, each with your chance per kill.
	 */
	@Builder.Default
	List<ExpectedDrop> drops = ImmutableList.of();
	@Builder.Default
	DropModel dropModel = DropModel.SUM_OF_UNIQUES;
	/**
	 * Where RuneLite keeps its all-time records for the boss; empty for the Loot Tracker's and Chat Commands' keys
	 * by the display name ("drops_NPC_Vorkath", "vorkath").
	 */
	@Builder.Default
	List<AllTimeSource> allTimeSources = ImmutableList.of();
	/**
	 * Item to loot box category (the OSRS Wiki's drop table groups). Uniques and the pet are filed under
	 * {@link LootCategories#UNIQUES} unless listed.
	 */
	@Builder.Default
	Map<Integer, String> lootCategories = ImmutableMap.of();
	/**
	 * The third cell of the profit card; null for the uniques this trip.
	 */
	TripStat profitCell;
	/**
	 * See {@link BossDefinition#isLuckApproximate()}.
	 */
	boolean luckApproximate;
	/**
	 * See {@link BossDefinition#isGravestoneFeeEstimated()}.
	 */
	boolean gravestoneFeeEstimated;
}
