package com.bosstriptracker.boss;

import lombok.*;
import com.bosstriptracker.Texts;
import com.google.common.collect.*;
import java.util.*;
import java.util.regex.*;
import net.runelite.api.gameval.*;

/**
 * The Forgotten Four of Desert Treasure II: Vardorvis, Duke Sucellus, the Whisperer and the Leviathan, one boss
 * each. Regions, NPCs, messages and how the fight clock runs are from the diagnostic log of 2026-10-22 (3 Vardorvis,
 * 2 Duke, 1 Whisperer and 1 Leviathan kills, no deaths), checked against tracked trips at all four on 2026-12-07;
 * rates are from the OSRS Wiki.
 *
 * <p>Each boss rolls its tradeable unique table once per kill (1 in 136, 90, 64 and 96). On it: the vestige 1/8, the
 * Soulreaper axe piece 1/8, chromium ingots 3/8, Virtus 1/8 (a third each) and 2/8 gold rings. The vestige only drops
 * on the third hit of its slot (the first two give gold rings), so per kill it averages 1 in 8 tables; luck treats
 * each kill as independent, which is why it's labelled approximate. The awakened variants roll the table three times
 * as often; their kill-count name ("Vardorvis (Awakened)") follows RuneLite's Chat Commands and is unverified.
 */
public final class ForgottenFourBoss extends BossDefinition
{
	public static final String VARDORVIS_ID = "vardorvis";
	public static final String DUKE_ID = "duke_sucellus";
	public static final String WHISPERER_ID = "whisperer";
	public static final String LEVIATHAN_ID = "leviathan";
	public static final String AWAKENED = "awakened";

	/**
	 * "Duke Sucellus awakens..." (with a "@mes_hl_mag@" colour marker in front): the fight clock starts here, exactly,
	 * on both kills in the log.
	 */
	private static final Pattern DUKE_AWAKENS = Pattern.compile("(?:^|@)Duke Sucellus awakens\\.\\.\\.$");

	private enum FightStart
	{
		/**
		 * Vardorvis: your first hitsplat on him, 0s included (exact on all 3 kills).
		 */
		FIRST_HIT,
		/**
		 * Duke Sucellus: "Duke Sucellus awakens..." (exact on both kills).
		 */
		AWAKENS_MESSAGE,
		/**
		 * The Whisperer and the Leviathan: the boss appearing. The game's clock began 6 ticks after "Disturb" on the
		 * Odd Figure, 1 tick before the first attack on the Whisperer, and 2 ticks before the first attack on the
		 * Leviathan. Exact on a kill of each on 2026-12-07, where the NPCs were logged: the Odd Figure turning into
		 * the Whisperer 263 ticks before a 2:37.80 kill, the Leviathan spawning 230 ticks before a 2:18.00 kill.
		 */
		SPAWN
	}

	private final FightStart fightStart;
	private final Set<Integer> convertedItems;
	private final Table table;

	private ForgottenFourBoss(BossData data, FightStart fightStart, Set<Integer> convertedItems, Table table)
	{
		super(data);
		this.fightStart = fightStart;
		this.convertedItems = convertedItems;
		this.table = table;
	}

	/**
	 * Vardorvis, in the ritual site under the Stranglewood. He respawns in place 10 seconds after a kill; walking back
	 * out into the Stranglewood pauses the trip.
	 */
	public static ForgottenFourBoss vardorvis()
	{
		Table table = new Table(136, ItemID.ULTOR_VESTIGE, ItemID.SOULREAPER_AXE_HEAD, ItemID.VARDORVISPET, 1 / 3_000.0,
			1 / 80.6, ItemID.BLOOD_QUARTZ, 1 / 204.0);
		return new ForgottenFourBoss(table.data(VARDORVIS_ID, "Vardorvis")
			.nameNpcId(NpcID.VARDORVIS)
			.lootCategories(table.categories(ItemID.VARDORVIS_TABLET)
				.consumables(ItemID.POTATO_TUNA_SWEETCORN, ItemID._2DOSE2COMBAT)
				.resources(ItemID.BLANKRUNE_HIGH, ItemID.SILVER_ORE, ItemID.MITHRIL_ORE, ItemID.RUNE_JAVELIN_HEAD,
					ItemID.DRAGON_DART_TIP, ItemID.RAW_SHARK)
				.runesAndAmmo(ItemID.BRONZE_JAVELIN, ItemID.MITHRIL_JAVELIN, ItemID.ADAMANT_JAVELIN,
					ItemID.XBOWS_CROSSBOW_BOLTS_RUNITE_TIPPED_ONYX_ENCHANTED, ItemID.MINDRUNE, ItemID.FIRERUNE,
					ItemID.LAVARUNE, ItemID.BLOODRUNE)
				.build())
			.build(),
			FightStart.FIRST_HIT, Collections.emptySet(), table);
	}

	/**
	 * Duke Sucellus, in his chamber under Ghorrock. The mushrooms picked and ground there to wake him are never
	 * supplies.
	 */
	public static ForgottenFourBoss dukeSucellus()
	{
		Table table = new Table(90, ItemID.MAGUS_VESTIGE, ItemID.SOULREAPER_AXE_EYE, ItemID.DUKESUCELLUSPET, 1 / 2_500.0,
			1 / 48.5, ItemID.ICE_QUARTZ, 1 / 206.6);
		return new ForgottenFourBoss(table.data(DUKE_ID, "Duke Sucellus")
			.nameNpcId(NpcID.DUKE_SUCELLUS_AWAKE)
			.bossNpcIds(ImmutableSet.of(NpcID.DUKE_SUCELLUS_ASLEEP, NpcID.DUKE_SUCELLUS_AWAKE, NpcID.DUKE_SUCELLUS_DEAD))
			.lootCategories(table.categories(ItemID.DUKE_SUCELLUS_TABLET)
				.consumables(ItemID.PINEAPPLE_PIZZA, ItemID._2DOSE2COMBAT)
				.gear(ItemID.BRONZE_CHAINBODY, ItemID.MITHRIL_CHAINBODY, ItemID.ADAMANT_CHAINBODY, ItemID.DRAGON_PLATELEGS)
				.resources(ItemID.BLANKRUNE_HIGH, ItemID.MITHRIL_ORE, ItemID.BRONZE_BAR, ItemID.DRAGON_ARROWHEADS,
					ItemID.RUNE_JAVELIN_HEAD, ItemID.RAW_SEATURTLE)
				.runesAndAmmo(ItemID.AIRRUNE, ItemID.MISTRUNE, ItemID.CHAOSRUNE)
				.build())
			.build(),
			// Mushrooms picked, ground and mixed in the chamber to wake him, and the pestle and mortar taken from the
			// table there and left behind: never supplies, and never a dropped item's cost
			FightStart.AWAKENS_MESSAGE, ImmutableSet.of(
				ItemID.PESTLE_AND_MORTAR,
				ItemID.DUKE_SUCELLUS_MUSHROOM_1, ItemID.DUKE_SUCELLUS_MUSHROOM_1_GROUND,
				ItemID.DUKE_SUCELLUS_MUSHROOM_2, ItemID.DUKE_SUCELLUS_MUSHROOM_2_GROUND,
				ItemID.DUKE_SUCELLUS_MUSHROOM_3, ItemID.DUKE_SUCELLUS_MUSHROOM_3_GROUND,
				ItemID.DUKE_SUCELLUS_MUSHROOM_4, ItemID.DUKE_SUCELLUS_MUSHROOM_4_GROUND,
				ItemID.DUKE_SUCELLUS_SALT, ItemID.DUKE_SUCELLUS_POTION_1_2, ItemID.DUKE_SUCELLUS_POTION_1_3,
				ItemID.DUKE_SUCELLUS_POTION_1_4, ItemID.DUKE_SUCELLUS_POTION_2_3, ItemID.DUKE_SUCELLUS_POTION_2_4,
				ItemID.DUKE_SUCELLUS_POTION_3_4),
			table);
	}

	/**
	 * The Whisperer, in the Lassar Undercity. The shadow realm is part of the fight.
	 */
	public static ForgottenFourBoss whisperer()
	{
		Table table = new Table(64, ItemID.BELLATOR_VESTIGE, ItemID.SOULREAPER_AXE_STAFF, ItemID.WHISPERERPET, 1 / 2_000.0,
			1 / 34.5, ItemID.SHADOW_QUARTZ, 1 / 209.3);
		return new ForgottenFourBoss(table.data(WHISPERER_ID, "Whisperer")
			.nameNpcId(NpcID.WHISPERER)
			// The Odd Figure (WHISPERER_SPAWN) is left out: it turning into the Whisperer is the start of the fight
			.bossNpcIds(ImmutableSet.of(NpcID.WHISPERER, NpcID.WHISPERER_MELEE))
			.allTimeSources(ImmutableList.of(new AllTimeSource("drops_NPC_The Whisperer", "whisperer", null)))
			.lootCategories(table.categories(ItemID.WHISPERER_TABLET)
				.consumables(ItemID._2DOSEANCIENTBREW, ItemID.MANTARAY)
				.gear(ItemID.BRONZE_LONGSWORD, ItemID.MITHRIL_LONGSWORD, ItemID.ADAMANT_LONGSWORD, ItemID.BATTLESTAFF,
					ItemID.DRAGON_PLATESKIRT)
				.resources(ItemID.BLANKRUNE_HIGH, ItemID.GOLD_ORE, ItemID.MITHRIL_ORE,
					ItemID.XBOWS_CROSSBOW_BOLTS_RUNITE_UNFEATHERED, ItemID.RAW_MONKFISH)
				.runesAndAmmo(ItemID.WATERRUNE, ItemID.STEAMRUNE, ItemID.CHAOSRUNE, ItemID.DEATHRUNE)
				.build())
			.build(),
			// The Blackstone fragment the fight is done with: activating it and coming back from the shadow realm swap
			// its two forms, which is never a supply
			FightStart.SPAWN, ImmutableSet.of(ItemID.BLACKSTONE_FRAGMENT, ItemID.BLACKSTONE_FRAGMENT_ACTIVE), table);
	}

	/**
	 * The Leviathan, on its island in the Scar. The rowboat's dock is where a trip waits.
	 */
	public static ForgottenFourBoss leviathan()
	{
		Table table = new Table(96, ItemID.VENATOR_VESTIGE, ItemID.SOULREAPER_AXE_LURE, ItemID.LEVIATHANPET, 1 / 2_500.0,
			1 / 53.6, ItemID.SMOKE_QUARTZ, 1 / 206.0);
		return new ForgottenFourBoss(table.data(LEVIATHAN_ID, "Leviathan")
			.nameNpcId(NpcID.LEVIATHAN)
			.allTimeSources(ImmutableList.of(new AllTimeSource("drops_NPC_The Leviathan", "leviathan", null)))
			.lootCategories(table.categories(ItemID.LEVIATHAN_TABLET)
				.consumables(ItemID._2DOSERANGERSPOTION, ItemID.SEATURTLE)
				.resources(ItemID.SILVER_ORE, ItemID.GOLD_ORE, ItemID.DRAGON_BOLTS_UNFEATHERED, ItemID.XBOWS_BOLT_TIPS_ONYX,
					ItemID.RAW_MANTARAY, ItemID.ANGLERFISH)
				.runesAndAmmo(ItemID.BRONZE_ARROW, ItemID.MITHRIL_ARROW, ItemID.ADAMANT_ARROW, ItemID.RUNE_ARROW,
					ItemID.BODYRUNE, ItemID.EARTHRUNE, ItemID.SMOKERUNE)
				.build())
			.build(),
			FightStart.SPAWN, Collections.emptySet(), table);
	}

	/**
	 * The four together, for the registry.
	 */
	public static List<BossDefinition> all()
	{
		return ImmutableList.of(vardorvis(), dukeSucellus(), whisperer(), leviathan());
	}

	/**
	 * One boss's drop rates: the unique table's rolls per kill and what's on it, the pet and the secondary uniques
	 * that aren't one-offs.
	 */
	@AllArgsConstructor(access = AccessLevel.PACKAGE)
	private static final class Table
	{
		private final int tableDenominator;
		private final int vestige;
		private final int axePiece;
		private final int pet;
		private final double petRate;
		private final double orbRate;
		private final int quartz;
		private final double quartzRate;

		/**
		 * @param slots the item's slots of the table's 8
		 */
		private ExpectedDrop onTable(int itemId, double slots)
		{
			return new ExpectedDrop(itemId, DropKind.UNIQUE, context -> slots / 8 * tableRolls(context) / tableDenominator);
		}

		/**
		 * Awakened bosses roll the unique table three times as often (OSRS Wiki).
		 */
		private static int tableRolls(KillContext context)
		{
			return AWAKENED.equals(context.getVariant()) ? 3 : 1;
		}

		/**
		 * What the four bosses' entries share: the drops, the variants and kill names, luck labelled approximate and
		 * a gravestone fee estimated at death.
		 */
		BossData.BossDataBuilder data(String id, String name)
		{
			// The kill-count message's names: the boss's for a normal kill (no variant) and, unverified, "<name>
			// (Awakened)" for the awakened one, as RuneLite's Chat Commands keys them
			Map<String, String> killNames = new LinkedHashMap<>();
			killNames.put(name, null);
			killNames.put(name + " (Awakened)", AWAKENED);
			return BossData.builder()
				.id(id)
				.displayName(name)
				// Unverified: no awakened kill in the logs, so there is no chip until one is recognised
				.variants(ImmutableList.of(new BossVariant(AWAKENED, "Awakened", true, false)))
				.killNames(Collections.unmodifiableMap(killNames))
				.drops(ImmutableList.of(
					onTable(vestige, 1),
					onTable(axePiece, 1),
					onTable(ItemID.VIRTUS_MASK, 1 / 3.0),
					onTable(ItemID.VIRTUS_TOP, 1 / 3.0),
					onTable(ItemID.VIRTUS_LEGS, 1 / 3.0),
					onTable(ItemID.CHROMIUM_INGOT, 3),
					ExpectedDrop.pet(pet, petRate),
					ExpectedDrop.tertiary(ItemID.DT2_AWAKENERS_ORB, orbRate),
					ExpectedDrop.tertiary(quartz, quartzRate)))
				.luckApproximate(true)
				// Dying puts your items in a gravestone outside the instance (OSRS Wiki). The fee is estimated from what
				// you carried, by the gravestone's brackets, the moment you die. Unverified: no death in the logs, so the
				// grave's options and payment message are assumed to match the Fractured Archive's ("Check", then
				// "Payment has been taken from your bank: ... x Coins"), which replaces the estimate.
				.gravestoneFeeEstimated(true);
		}

		/**
		 * The OSRS Wiki's drop table groups the four bosses share; each adds its own.
		 */
		LootCategories.Builder categories(int tablet)
		{
			return LootCategories.builder()
				.put(LootCategories.SECONDARY_UNIQUES, tablet, ItemID.DT2_AWAKENERS_ORB, quartz)
				.consumables(ItemID._3DOSEPRAYERRESTORE)
				.resources(ItemID.IRON_ORE, ItemID.COAL, ItemID.ADAMANTITE_ORE, ItemID.RUNITE_ORE, ItemID.SAPPHIRE,
					ItemID.EMERALD, ItemID.RUBY, ItemID.UNCUT_RUBY, ItemID.UNCUT_DIAMOND, ItemID.DRAGON_JAVELIN_HEAD)
				.runesAndAmmo(ItemID.SOULRUNE)
				.other(ItemID.GOLD_RING, ItemID.KONAR_KEY, ItemID.DT2_SANGUINE_TORVA_KIT);
		}
	}

	/**
	 * The Virtus pieces and the chromium ingot drop from all four bosses and are on all four pages: the log's count of
	 * each is the four bosses' together (seen on an account's pages: the same 2, 6, 2 and 17 on every one).
	 */
	@Override
	public boolean isCollectionLogShared(int itemId)
	{
		return itemId == ItemID.VIRTUS_MASK || itemId == ItemID.VIRTUS_TOP || itemId == ItemID.VIRTUS_LEGS
			|| itemId == ItemID.CHROMIUM_INGOT;
	}

	@Override
	public boolean isFightStartOnSpawn()
	{
		return fightStart == FightStart.SPAWN;
	}

	@Override
	public boolean isFightStartOnFirstHit()
	{
		return fightStart == FightStart.FIRST_HIT;
	}

	@Override
	public Long fightStartDelayMs(String text)
	{
		return fightStart == FightStart.AWAKENS_MESSAGE && DUKE_AWAKENS.matcher(text).find() ? 0L : null;
	}

	@Override
	public Set<Integer> getConvertedItems()
	{
		return convertedItems;
	}

	/**
	 * The unique table's rate, from the table, and its vestige's name ("&lt;id&gt;.vestige" in text.properties) in the
	 * four bosses' shared note.
	 */
	@Override
	public String getLuckNote()
	{
		return String.format(Texts.get("forgotten_four.luckNote"), table.tableDenominator, text("vestige", ""));
	}
}
