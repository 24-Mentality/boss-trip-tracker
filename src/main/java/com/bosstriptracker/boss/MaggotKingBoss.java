package com.bosstriptracker.boss;

import com.bosstriptracker.model.*;
import com.google.common.collect.*;
import java.util.*;
import net.runelite.api.gameval.*;

/**
 * The Maggot King in Vampyrium: a solo instanced boss with several kills per trip. Ids and messages are from the
 * diagnostic logs (PROJECT_BRIEF.md, "Observed in-game"); rates are from the OSRS Wiki.
 */
public final class MaggotKingBoss extends BossDefinition
{
	public static final String ID = "maggot_king";
	public static final int FANG = ItemID.ELDER_VENATOR_FANG;

	/**
	 * Open-stomach rolls the drop table (uniques and the kill pet); Take-eggs rolls the egg table.
	 */
	public static final LootChoice STOMACH = new LootChoice("Open-stomach", "STOMACH", "Stomach", true);
	public static final LootChoice EGGS = new LootChoice("Take-eggs", "EGGS", "Eggs", false);

	private static final Map<Integer, Double> EGG_PET = ImmutableMap.<Integer, Double>builder()
		.put(ItemID.MAGGOT_EGG, 1 / 3000.0)
		.put(ItemID.SICKLY_MAGGOT_EGG, 1 / 2500.0)
		.put(ItemID.WARM_MAGGOT_EGG, 1 / 1250.0)
		.put(ItemID.PULSATING_MAGGOT_EGG, 1 / 500.0)
		.put(ItemID.WRIGGLING_MAGGOT_EGG, 1 / 10.0)
		.put(ItemID.WRITHING_MAGGOT_EGG, 1 / 2.0)
		.build();

	private static final Set<Integer> TARNISHED = ImmutableSet.of(
		ItemID.TARNISHED_LONGSWORD,
		ItemID.TARNISHED_SPEAR,
		ItemID.TARNISHED_2H_SWORD,
		ItemID.TARNISHED_BATTLEAXE,
		ItemID.TARNISHED_HALBERD,
		ItemID.TARNISHED_RING,
		ItemID.TARNISHED_BRACELET,
		ItemID.TARNISHED_NECKLACE,
		ItemID.TARNISHED_AMULET
	);

	private static final Set<Integer> CORPSE_NPCS = ImmutableSet.of(NpcID.MAGGOT_KING_CORPSE);
	private static final List<LootChoice> CHOICES = ImmutableList.of(STOMACH, EGGS);
	/**
	 * Popping eggs and polishing tarnished items convert them rather than use them up.
	 */
	private static final Set<Integer> CONVERTED = ImmutableSet.<Integer>builder()
		.addAll(EGG_PET.keySet()).addAll(TARNISHED).build();
	/**
	 * The aranei scout variants that handle death recovery, and what they accept for moving a gravestone.
	 */
	private static final Set<Integer> ARANEI_SCOUTS = ImmutableSet.of(
		NpcID.VAMPYRIUM_ARANEI_DEATH_HELPER,
		NpcID.VAMPYRIUM_ARANEI_DEATH_HELPER_1OP,
		NpcID.VAMPYRIUM_ARANEI_DEATH_HELPER_3OP);
	private static final Set<Integer> GRAVE_PAYMENTS = ImmutableSet.of(ItemID.COINS, ItemID.VIAL_BLOOD, ItemID.STYMPHIKE_FEATHER);
	private static final List<TripStat> CSV_COLUMNS = ImmutableList.of(
		new TripStat("stomach", null, trip -> String.valueOf(TripMath.countChoice(trip, STOMACH.getKey()))),
		new TripStat("eggs", null, trip -> String.valueOf(TripMath.countChoice(trip, EGGS.getKey()))));

	/**
	 * The Maggot King's table entry; its own mechanics (the corpse choice, eggs, tarnished items, the aranei scout)
	 * are the overrides below.
	 */
	static final BossData DATA = BossData.builder()
		.id(ID)
		.displayName("Maggot King")
		// Its all-time records are under its name ("drops_NPC_Maggot King", "maggot king"), both seen in the RS
		// profile config (PROJECT_BRIEF.md, 2026-09-27)
		.nameNpcId(NpcID.MAGGOT_KING)
		.drops(ImmutableList.of(
			ExpectedDrop.unique(FANG, 1 / 340.0),
			ExpectedDrop.unique(ItemID.CRIMSON_KISTEN, 1 / 520.0),
			ExpectedDrop.pet(ItemID.MAGGOTKINGPET, 1 / 3500.0)))
		// The OSRS Wiki's "any unique 1/205.6"
		.dropModel(DropModel.anyUniqueRate(1 / 205.6))
		.lootCategories(LootCategories.builder()
			// The OSRS Wiki drop table groups. Tarnished items are filed by type, and a polished drop with the
			// tarnished item it came from (see lootCategory)
			.put(LootCategories.JEWELLERY, ItemID.TARNISHED_RING, ItemID.TARNISHED_BRACELET, ItemID.TARNISHED_NECKLACE,
				ItemID.TARNISHED_AMULET)
			.put(LootCategories.WEAPONS, ItemID.TARNISHED_SPEAR, ItemID.TARNISHED_BATTLEAXE, ItemID.TARNISHED_LONGSWORD,
				ItemID.TARNISHED_HALBERD, ItemID.TARNISHED_2H_SWORD)
			.resources(ItemID.UNCUT_RUBY, ItemID.MORTMYREMUSHROOM, ItemID.STYMPHIKE_FEATHER, ItemID.LETVEK,
				ItemID.ADAMANTITE_ORE, ItemID.RUNITE_ORE, ItemID.GOLD_ORE, ItemID.MITHRIL_ORE, ItemID.BLOOD_SAC,
				ItemID.ORIKALKUM_GRAVEL, ItemID.VENATOR_FANG, ItemID.VENATOR_TOOTH)
			.put(LootCategories.EGGS, ItemID.MAGGOT_EGG, ItemID.SICKLY_MAGGOT_EGG, ItemID.WARM_MAGGOT_EGG,
				ItemID.PULSATING_MAGGOT_EGG, ItemID.WRIGGLING_MAGGOT_EGG, ItemID.WRITHING_MAGGOT_EGG)
			.other(ItemID.STYMPHIKE_TARTARE, ItemID.DULL_ZAROSIAN_MEDAL, ItemID.KONAR_KEY)
			.build())
		.profitCell(new TripStat("Stom / Eggs", "Kills where you chose Open-stomach / Take-eggs on the corpse.",
			trip -> TripMath.countChoice(trip, STOMACH.getKey()) + " / " + TripMath.countChoice(trip, EGGS.getKey())))
		.build();

	public MaggotKingBoss()
	{
		super(DATA);
	}

	@Override
	public Set<Integer> getLootTriggerNpcs()
	{
		return CORPSE_NPCS;
	}

	@Override
	public List<LootChoice> getLootChoices()
	{
		return CHOICES;
	}

	@Override
	public boolean isGroundOverflowLoot()
	{
		return true;
	}

	@Override
	public Map<Integer, Double> getEggPetRates()
	{
		return EGG_PET;
	}

	@Override
	public Set<Integer> getTarnishedItems()
	{
		return TARNISHED;
	}

	@Override
	public Set<Integer> getConvertedItems()
	{
		return CONVERTED;
	}

	@Override
	public Set<Integer> getGraveHelperNpcs()
	{
		return ARANEI_SCOUTS;
	}

	/**
	 * Moving the grave costs coins, blood vials or feathers handed to the scout (see {@link #getGravePaymentItems()}),
	 * never a bank payment.
	 */
	@Override
	public Long reclaimFee(String text)
	{
		return null;
	}

	@Override
	public Set<Integer> getGravePaymentItems()
	{
		return GRAVE_PAYMENTS;
	}

	@Override
	public List<TripStat> getCsvColumns()
	{
		return CSV_COLUMNS;
	}

	/**
	 * The page counts every kill ("Maggot King kills"), Take-eggs included, but luck is counted over Open-stomach kills
	 * only, so the page's count isn't used; its items still are.
	 */
	@Override
	public Integer collectionLogKills(Map<String, Integer> counts, String variant)
	{
		return null;
	}
}
