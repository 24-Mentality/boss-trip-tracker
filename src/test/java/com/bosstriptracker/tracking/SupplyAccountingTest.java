package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.boss.ForgottenFourBoss;
import com.bosstriptracker.boss.PhantomMuspahBoss;
import com.bosstriptracker.boss.VorkathBoss;
import com.bosstriptracker.model.ItemEntry;
import com.google.common.collect.ImmutableMap;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class SupplyAccountingTest
{
	private static final Integer[] TOB_REGIONS = {12869, 12613, 13125, 13122, 13123, 12612, 12611, 12867, 13379};
	/**
	 * The Nexus, Xarth, Bork, Dreadnoth the Jellied and the inner vault.
	 */
	private static final Integer[] TFA_REGIONS = {16471, 16726, 16727, 16728, 16472};

	/**
	 * A Maggot King trip (2026-09-28, 14:35 to 15:40): every Drink and Eat click in the lair is one dose or item.
	 * One of 41 prayer potion clicks and one of 8 antidote clicks did nothing (a double click).
	 */
	@Test
	public void maggotKingTripMatchesDrinkAndEatClicks() throws Exception
	{
		SupplyReplay replay = maggotKing().run();

		assertEquals(40, replay.quantity(ItemID._4DOSEPRAYERRESTORE));
		assertEquals(7, replay.quantity(ItemID.ANTIDOTE__4));
		assertEquals(3, replay.quantity(ItemID._4DOSEDIVINECOMBAT));
		assertEquals(31, replay.quantity(ItemID.STYMPHIKE_TARTARE));
		assertEquals(1, replay.quantity(ItemID.ANGLERFISH));
		assertEquals(5, replay.used.size());
		// Dropped to make room for loot; the medals are polished, not supplies
		assertEquals(Long.valueOf(3), replay.dropped.get(ItemID.STYMPHIKE_TARTARE));
		assertEquals(Long.valueOf(15), replay.dropped.get(ItemID.VIAL_EMPTY));
	}

	/**
	 * Phosani's Nightmare (2026-09-28, 20:36 to 20:56) with a death: items lost dying are never supplies.
	 */
	@Test
	public void phosanisTripLeavesOutTheDeath() throws Exception
	{
		SupplyReplay replay = new SupplyReplay("supply-test-phosani.log", 15515)
			.recoverable(ItemID.BLISTERWOOD_STAKE).run();

		assertEquals(17, replay.quantity(ItemID._4DOSEPRAYERRESTORE));
		assertEquals(6, replay.quantity(ItemID.SANFEW_SALVE_4_DOSE));
		assertEquals(3, replay.quantity(ItemID._4DOSEDIVINECOMBAT));
		assertEquals(2, replay.quantity(ItemID.ANGLERFISH));
		assertEquals(4, replay.used.size());
	}

	/**
	 * A Normal Theatre of Blood raid (2026-09-29) with a death at Bloat, which keeps every item.
	 */
	@Test
	public void theatreOfBloodRaidCountsDoses() throws Exception
	{
		SupplyReplay replay = new SupplyReplay("supply-test-tob.log", TOB_REGIONS).deathKeepsItems().run();

		assertEquals(11, replay.quantity(ItemID._4DOSE2RESTORE));
		assertEquals(9, replay.quantity(ItemID._4DOSEPOTIONOFSARADOMIN));
		assertEquals(3, replay.quantity(ItemID._4DOSEDIVINECOMBAT));
		assertEquals(4, replay.quantity(ItemID.DRAGON_ARROW));
		assertTrue(replay.line(ItemID._4DOSE2RESTORE).isPerDose());
		// Picked up at Verzik and gone when the room ends: gear is never a supply
		assertNull(replay.line(ItemID.VERZIK_SPECIAL_WEAPON));
	}

	/**
	 * A Fractured Archive raid (2026-10-21, 22:26 to 23:09): five challenges, deaths at Dreadnoth and Ocellus, four
	 * brews, a restore and a prayer potion bought from the Quartermaster, part-used potions picked up from and dropped
	 * on the Nexus floor for teammates, and a wipe at Ocellus that put every item in a gravestone in the same tick.
	 * Only what was used is a supply: the wipe isn't, and neither is gear.
	 */
	@Test
	public void fracturedArchiveRaidLeavesOutTheWipe() throws Exception
	{
		SupplyReplay replay = new SupplyReplay("supply-test-fractured-archive.log", TFA_REGIONS)
			.wipedOn("You failed to survive the Fractured Archive.").run();

		// Arrows shot and chinchompas thrown (switching a stack to the weapon slot nets out); the 754 arrows and 23
		// chinchompas lost to the gravestone aren't counted
		assertEquals(21, replay.quantity(ItemID.DRAGON_ARROW));
		assertEquals(7, replay.quantity(ItemID.CHINCHOMPA_BLACK));
		// Potions by the dose: 31 brew doses drunk, plus the 11 in the brews dropped for teammates, match the 42 Drink
		// clicks on brews. No whole potions from the wipe.
		assertTrue(replay.line(ItemID._4DOSEPOTIONOFSARADOMIN).isPerDose());
		assertEquals(31, replay.quantity(ItemID._4DOSEPOTIONOFSARADOMIN));
		assertEquals(13, replay.quantity(ItemID._4DOSE2RESTORE));
		assertEquals(6, replay.quantity(ItemID._4DOSEPRAYERRESTORE));
		assertEquals(4, replay.quantity(ItemID._4DOSERANGERSPOTION));
		assertEquals(2, replay.quantity(ItemID._4DOSE2COMBAT));
		assertEquals(2, replay.quantity(ItemID._4DOSESTATRENEWAL));
		assertEquals(1, replay.quantity(ItemID.SANFEW_SALVE_4_DOSE));
		assertEquals(Long.valueOf(2), replay.dropped.get(ItemID._4DOSEPOTIONOFSARADOMIN));
		assertEquals(Long.valueOf(1), replay.dropped.get(ItemID._3DOSEPOTIONOFSARADOMIN));
		assertEquals(Long.valueOf(2), replay.dropped.get(ItemID._1DOSE2RESTORE));
		// What the raid gave you, in doses: Quartermaster purchases (4 brews, a restore, a prayer potion) and the
		// part-used potions picked up in the Nexus (a brew(2), restore(2) and (1), prayer potion(2))
		assertEquals(18, acquired(replay, ItemID._4DOSEPOTIONOFSARADOMIN));
		assertEquals(7, acquired(replay, ItemID._4DOSE2RESTORE));
		assertEquals(6, acquired(replay, ItemID._4DOSEPRAYERRESTORE));
		// Gear switched, worn and lost is never a supply; nor is the chugging barrel
		assertNull(replay.line(ItemID.SCYTHE_OF_VITUR));
		assertNull(replay.line(ItemID.TWISTED_BOW));
		assertNull(replay.line(ItemID.TONALZTICS_OF_RALOS_CHARGED));
		assertNull(replay.line(ItemID.TOXIC_BLOWPIPE_LOADED));
		assertNull(replay.line(ItemID.MM_PREPOT_DEVICE));
		assertEquals(9, replay.used.size());
	}

	/**
	 * Three Vardorvis kills (2026-10-22, 22:47 to 22:56), walking out to the Stranglewood and back between the first
	 * two: Drink and Eat clicks in the ritual site, and the house teleport out; the floor loot is only acquired.
	 */
	@Test
	public void vardorvisTripCountsDosesAndTheTeleportOut() throws Exception
	{
		SupplyReplay replay = new SupplyReplay("supply-test-vardorvis.log", ForgottenFourBoss.VARDORVIS_REGION_ID).run();

		assertEquals(7, replay.quantity(ItemID._4DOSEPRAYERRESTORE));
		assertEquals(2, replay.quantity(ItemID._4DOSEDIVINECOMBAT));
		assertEquals(8, replay.quantity(ItemID.SHARK));
		assertEquals(1, replay.quantity(ItemID.POH_TABLET_TELEPORTTOHOUSE));
		assertNull(replay.line(ItemID.SCYTHE_OF_VITUR));
		assertNull(replay.line(ItemID.RING_OF_SHADOWS));
		assertEquals(4, replay.used.size());
		assertTrue(replay.dropped.isEmpty());
		assertEquals(36, acquired(replay, ItemID.RUNE_JAVELIN_HEAD));
		assertEquals(200, acquired(replay, ItemID.LAVARUNE));
	}

	/**
	 * The start of a Doom of Mokhaiotl run right after a death (2026-11-22, 01:13 to 01:15). Back from the grave, the
	 * ruby bolts are wielded again and go into the Dizana's quiver's own slot ("You put the ammo into Dizana's
	 * Quiver."): 860 bolts left the inventory and were costed at 2.4m, though none was used.
	 */
	@Test
	public void ammoPutIntoTheQuiverIsNotUsedUp() throws Exception
	{
		SupplyReplay replay = new SupplyReplay("supply-test-quiver.log", 5269, 13668).run();

		assertNull(replay.line(ItemID.DRAGON_BOLTS_ENCHANTED_RUBY));
		assertEquals(6, replay.quantity(ItemID.DRAGON_ARROW));
		// A sip each of the divine ranging potion and the prayer potion (named by the fullest dose in the excerpt)
		assertEquals(1, replay.quantity(ItemID._2DOSEDIVINERANGE));
		assertEquals(1, replay.quantity(ItemID._3DOSEPRAYERRESTORE));
		assertEquals(3, replay.used.size());
		assertTrue(replay.dropped.isEmpty());
	}

	/**
	 * A death on level 4 of the Doom of Mokhaiotl (2026-12-07, 00:31). A Shark was eaten in the tick of the death: the
	 * death is reported before that tick's inventory change, and the Shark went uncounted. Everything carried leaves 7
	 * ticks later, at the respawn, and comes back from the grave: none of that is use.
	 */
	@Test
	public void foodEatenInTheTickOfADeathIsStillUsed() throws Exception
	{
		SupplyReplay replay = new SupplyReplay("supply-test-doom-death.log", 5269, 13668).run();

		assertEquals(1, replay.quantity(ItemID.SHARK));
		assertEquals(1, replay.used.size());
		assertTrue(replay.dropped.isEmpty());
	}

	/**
	 * Two Duke Sucellus kills (2026-10-22, 22:59 to 23:07): the Arder mushrooms picked in the chamber and ground into
	 * powder (16 mushrooms, 80 powder) are conversions, never supplies; food dropped to make room is picked back up.
	 */
	@Test
	public void dukeSucellusMushroomsAreNeverSupplies() throws Exception
	{
		SupplyReplay replay = new SupplyReplay("supply-test-duke.log", ForgottenFourBoss.DUKE_REGION_ID)
			.converted(ForgottenFourBoss.dukeSucellus().getConvertedItems().toArray(new Integer[0])).run();

		assertEquals(2, replay.quantity(ItemID._4DOSEPRAYERRESTORE));
		assertEquals(1, replay.quantity(ItemID._4DOSEDIVINECOMBAT));
		assertEquals(1, replay.quantity(ItemID.SHARK));
		assertEquals(1, replay.quantity(ItemID.POH_TABLET_TELEPORTTOHOUSE));
		assertNull(replay.line(ItemID.DUKE_SUCELLUS_MUSHROOM_3));
		assertNull(replay.line(ItemID.DUKE_SUCELLUS_MUSHROOM_3_GROUND));
		assertEquals(4, replay.used.size());
		assertEquals(16, acquired(replay, ItemID.DUKE_SUCELLUS_MUSHROOM_3));
		assertEquals(80, acquired(replay, ItemID.DUKE_SUCELLUS_MUSHROOM_3_GROUND));
		// Three anglerfish and a shark dropped for the mushrooms, the anglerfish picked back up before leaving
		assertEquals(Long.valueOf(3), replay.dropped.get(ItemID.ANGLERFISH));
		assertEquals(3, acquired(replay, ItemID.ANGLERFISH));
		// The pestle and mortar taken from the chamber's table and dropped before leaving isn't a dropped supply
		assertNull(replay.dropped.get(ItemID.PESTLE_AND_MORTAR));
	}

	/**
	 * Two Vorkath kills (2026-10-23, 01:03 to 01:11): potions by the dose, sharks, and the floor loot (superior
	 * dragon bones and the rest) only acquired. The bolts were shot from Dizana's quiver, which the replay doesn't
	 * follow (it reads the inventory and equipment containers only).
	 */
	@Test
	public void vorkathTripCountsDosesAndFood() throws Exception
	{
		SupplyReplay replay = new SupplyReplay("supply-test-vorkath.log", VorkathBoss.ISLAND_REGION_ID).run();

		assertEquals(5, replay.quantity(ItemID._4DOSEPRAYERRESTORE));
		assertEquals(2, replay.quantity(ItemID._4DOSEDIVINERANGE));
		assertEquals(2, replay.quantity(ItemID.ANTIVENOM_4));
		assertEquals(1, replay.quantity(ItemID._4DOSE4ANTIDRAGON));
		assertEquals(6, replay.quantity(ItemID.SHARK));
		assertNull(replay.line(ItemID.ZARYTE_XBOW));
		assertNull(replay.line(ItemID.DRAGONFIRE_SHIELD));
		assertEquals(5, replay.used.size());
		assertEquals(4, acquired(replay, ItemID.DRAGON_BONES_SUPERIOR));
		assertEquals(42, acquired(replay, ItemID.DRAGON_ARROWHEADS));
	}

	/**
	 * Two Phantom Muspah kills (2026-10-23, 01:14 to 01:20): the house teleport out counts, the essence and the rest
	 * of the floor loot are only acquired.
	 */
	@Test
	public void phantomMuspahTripCountsArrowsAndDoses() throws Exception
	{
		SupplyReplay replay = new SupplyReplay("supply-test-muspah.log", PhantomMuspahBoss.CAVERN_REGION_ID).run();

		assertEquals(7, replay.quantity(ItemID._4DOSEPRAYERRESTORE));
		assertEquals(2, replay.quantity(ItemID._4DOSEDIVINERANGE));
		assertEquals(9, replay.quantity(ItemID.DRAGON_ARROW));
		assertEquals(5, replay.quantity(ItemID.SHARK));
		assertEquals(1, replay.quantity(ItemID.POH_TABLET_TELEPORTTOHOUSE));
		assertNull(replay.line(ItemID.TUMEKENS_SHADOW));
		assertEquals(5, replay.used.size());
		assertEquals(1_563, acquired(replay, ItemID.ANCIENT_ESSENCE));
		assertTrue(replay.dropped.isEmpty());
	}

	private static long acquired(SupplyReplay replay, int itemId)
	{
		for (ItemEntry entry : replay.acquired)
		{
			if (entry.getItemId() == itemId)
			{
				return entry.getQuantity();
			}
		}
		return 0;
	}

	private final FakeItems items = new FakeItems()
		.gear(ItemID.SCYTHE_OF_VITUR, "Scythe of vitur", 1_200_000_000L)
		.gear(ItemID.SCYTHE_OF_VITUR_UNCHARGED, "Scythe of vitur (uncharged)", 1_150_000_000L)
		.gear(ItemID.TOXIC_BLOWPIPE_LOADED, "Toxic blowpipe", 6_000_000)
		.gear(ItemID.TOXIC_BLOWPIPE, "Toxic blowpipe (empty)", 5_900_000)
		.gear(ItemID.BLOOD_AMULET, "Amulet of blood fury", 3_000_000)
		.gear(ItemID.ENCHANTED_ONYX_AMULET, "Amulet of fury", 2_500_000)
		.gear(ItemID.RING_OF_RECOIL, "Ring of recoil", 6_000)
		.gear(ItemID.BARROWS_AHRIM_HEAD_100, "Ahrim's hood 100", 900_000)
		.gear(ItemID.BARROWS_AHRIM_HEAD_75, "Ahrim's hood 75", 850_000)
		.ammo(ItemID.DRAGON_ARROW, "Dragon arrow", 1_500)
		.item(ItemID.DRAGON_DART, "Dragon dart", 2_000)
		.item(ItemID.SNAKEBOSS_SCALE, "Zulrah's scales", 150)
		.item(ItemID.BLOOD_SHARD, "Blood shard", 2_500_000)
		.item(ItemID.STYMPHIKE_FEATHER, "Stymphike feather", 400)
		.item(ItemID.PIEDISH, "Pie dish", 5)
		.food(ItemID.SUMMER_PIE, "Summer pie", 1_200)
		.food(ItemID.HALF_SUMMER_PIE, "Half a summer pie", 700)
		.food(ItemID.STYMPHIKE_TARTARE, "Stymphike tartare", 3_000)
		.food(ItemID.ANGLERFISH, "Anglerfish", 1_600)
		.food(ItemID.SHARK, "Shark", 800)
		.item(ItemID._4DOSEPRAYERRESTORE, "Prayer potion(4)", 8_000)
		.item(ItemID._3DOSEPRAYERRESTORE, "Prayer potion(3)", 6_000);
	private final SupplyAccounting accounting = new SupplyAccounting(items);
	private final RecentClicks clicks = new RecentClicks();

	@Test
	public void weaponRunningDryIsNotASupply()
	{
		SupplyAccounting.Change change = change(ImmutableMap.of(ItemID.SCYTHE_OF_VITUR, -1L, ItemID.SCYTHE_OF_VITUR_UNCHARGED, 1L));
		List<ItemEntry> used = used(change);

		assertTrue(used.isEmpty());
		// The uncharged scythe isn't loot or something obtained inside either
		assertTrue(change.gained.isEmpty());
		assertTrue(accounting.acquisitions(change).isEmpty());
	}

	@Test
	public void barrowsDegradingAndBloodFuryRunningDryAreNotSupplies()
	{
		assertTrue(used(change(ImmutableMap.of(ItemID.BARROWS_AHRIM_HEAD_100, -1L, ItemID.BARROWS_AHRIM_HEAD_75, 1L))).isEmpty());
		assertTrue(used(change(ImmutableMap.of(ItemID.BLOOD_AMULET, -1L, ItemID.ENCHANTED_ONYX_AMULET, 1L))).isEmpty());
		// Gear that just disappears isn't either (left in a raid room)
		assertTrue(used(change(ImmutableMap.of(ItemID.TOXIC_BLOWPIPE_LOADED, -1L))).isEmpty());
	}

	@Test
	public void ammoAndBrokenJewelleryAreStillSupplies()
	{
		List<ItemEntry> used = used(change(ImmutableMap.of(ItemID.DRAGON_ARROW, -3L, ItemID.RING_OF_RECOIL, -1L)));

		assertEquals(3, quantity(used, ItemID.DRAGON_ARROW));
		assertEquals(1, quantity(used, ItemID.RING_OF_RECOIL));
	}

	@Test
	public void rechargingIsAConversion()
	{
		// Darts and scales into an empty blowpipe
		clicks.add(10, "Use", ItemID.DRAGON_DART);
		clicks.add(11, "Use", ItemID.TOXIC_BLOWPIPE);
		SupplyAccounting.Change change = change(ImmutableMap.of(ItemID.DRAGON_DART, -500L, ItemID.SNAKEBOSS_SCALE, -2_000L,
			ItemID.TOXIC_BLOWPIPE, -1L, ItemID.TOXIC_BLOWPIPE_LOADED, 1L));
		assertTrue(used(change, 11).isEmpty());
		assertTrue(change.gained.isEmpty());

		// A blood shard onto an amulet of fury
		clicks.clear();
		clicks.add(20, "Use", ItemID.ENCHANTED_ONYX_AMULET);
		assertTrue(used(change(ImmutableMap.of(ItemID.BLOOD_SHARD, -1L, ItemID.ENCHANTED_ONYX_AMULET, -1L,
			ItemID.BLOOD_AMULET, 1L)), 20).isEmpty());
	}

	@Test
	public void rechargeItemsUsedOtherwiseAreSupplies()
	{
		// Darts thrown from the inventory without a recharge click
		assertEquals(5, quantity(used(change(ImmutableMap.of(ItemID.DRAGON_DART, -5L))), ItemID.DRAGON_DART));
	}

	@Test
	public void splitFoodCostsOnlyThePartEaten()
	{
		clicks.add(5, "Eat", ItemID.SUMMER_PIE);
		SupplyAccounting.Change change = change(ImmutableMap.of(ItemID.SUMMER_PIE, -1L, ItemID.HALF_SUMMER_PIE, 1L));
		List<ItemEntry> used = used(change, 5);

		assertEquals(1, used.size());
		assertEquals(ItemID.SUMMER_PIE, used.get(0).getItemId());
		assertEquals(500, used.get(0).totalValue());
		assertTrue(change.gained.isEmpty());

		// The second half leaves a pie dish: the two halves add up to the whole pie, less the dish
		clicks.add(8, "Eat", ItemID.HALF_SUMMER_PIE);
		used = used(change(ImmutableMap.of(ItemID.HALF_SUMMER_PIE, -1L, ItemID.PIEDISH, 1L)), 8);
		assertEquals(695, used.get(0).totalValue());
	}

	@Test
	public void lootInTheSameTickIsNotAFoodRemainder()
	{
		clicks.add(5, "Eat", ItemID.STYMPHIKE_TARTARE);
		SupplyAccounting.Change change = change(ImmutableMap.of(ItemID.STYMPHIKE_TARTARE, -1L, ItemID.STYMPHIKE_FEATHER, 1L));
		List<ItemEntry> used = used(change, 5);

		assertEquals(3_000, used.get(0).totalValue());
		assertEquals(Long.valueOf(1), change.gained.get(ItemID.STYMPHIKE_FEATHER));
	}

	/**
	 * With the bank open, a tick's change is banking as well as use: only the item that was itself eaten or drunk
	 * counts (2026-12-07: an Anglerfish eaten two ticks after a withdrawal, before seven of that day's trips).
	 */
	@Test
	public void atTheBankOnlyWhatWasEatenOrDrunkIsUsed()
	{
		// Eaten in the tick a withdrawal and a deposit also landed
		clicks.add(5, "Eat", ItemID.ANGLERFISH);
		List<ItemEntry> used = accounting.eatenOrDrunk(change(ImmutableMap.of(ItemID.ANGLERFISH, -1L, ItemID.SHARK, 5L,
			ItemID.DRAGON_ARROW, -200L)), clicks, 5);
		assertEquals(1, used.size());
		assertEquals(1, quantity(used, ItemID.ANGLERFISH));

		// The same click doesn't explain the rest being deposited a tick later
		assertTrue(accounting.eatenOrDrunk(change(ImmutableMap.of(ItemID.ANGLERFISH, -7L)), clicks, 6).isEmpty());

		// One eaten, the others deposited in the same tick
		clicks.add(20, "Eat", ItemID.ANGLERFISH);
		used = accounting.eatenOrDrunk(change(ImmutableMap.of(ItemID.ANGLERFISH, -8L)), clicks, 21);
		assertEquals(1, quantity(used, ItemID.ANGLERFISH));

		// A dose drunk while three-dose potions were withdrawn: one dose, not a whole potion and not none
		clicks.add(40, "Drink", ItemID._4DOSEPRAYERRESTORE);
		used = accounting.eatenOrDrunk(change(ImmutableMap.of(ItemID._4DOSEPRAYERRESTORE, -1L,
			ItemID._3DOSEPRAYERRESTORE, 3L)), clicks, 40);
		assertEquals(1, used.size());
		assertEquals(1, quantity(used, ItemID._4DOSEPRAYERRESTORE));
		assertTrue(used.get(0).isPerDose());
		assertEquals(2_000, used.get(0).totalValue());
	}

	/**
	 * Eat clicked many times gives one bite per bite, and the clicks left over don't make the fish deposited two ticks
	 * later eaten: Nex's bank before the third trip of 2026-12-09 (ticks from the log; 4 eaten, 3 deposited, which
	 * was saved as 7 eaten).
	 */
	@Test
	public void atTheBankSpareEatClicksDontCountADeposit()
	{
		int eaten = 0;
		clicks.add(2367, "Eat", ItemID.ANGLERFISH);
		eaten += quantity(accounting.eatenOrDrunk(change(ImmutableMap.of(ItemID.ANGLERFISH, -1L)), clicks, 2367), ItemID.ANGLERFISH);
		for (int tick : new int[]{2371, 2371, 2372, 2372, 2372})
		{
			clicks.add(tick, "Eat", ItemID.ANGLERFISH);
		}
		eaten += quantity(accounting.eatenOrDrunk(change(ImmutableMap.of(ItemID.ANGLERFISH, -1L)), clicks, 2372), ItemID.ANGLERFISH);
		clicks.add(2378, "Eat", ItemID.ANGLERFISH);
		clicks.add(2378, "Eat", ItemID.ANGLERFISH);
		eaten += quantity(accounting.eatenOrDrunk(change(ImmutableMap.of(ItemID.ANGLERFISH, -1L, ItemID.SHARK, 5L)), clicks, 2378),
			ItemID.ANGLERFISH);
		for (int tick : new int[]{2379, 2379, 2380, 2380, 2380, 2381, 2381, 2381})
		{
			clicks.add(tick, "Eat", ItemID.ANGLERFISH);
		}
		eaten += quantity(accounting.eatenOrDrunk(change(ImmutableMap.of(ItemID.ANGLERFISH, -1L)), clicks, 2381), ItemID.ANGLERFISH);
		assertEquals(4, eaten);
		// The deposit of the other three
		assertTrue(accounting.eatenOrDrunk(change(ImmutableMap.of(ItemID.ANGLERFISH, -3L)), clicks, 2383).isEmpty());

		// A new click after the bite still counts the next bite
		clicks.add(2384, "Eat", ItemID.ANGLERFISH);
		assertEquals(1, quantity(accounting.eatenOrDrunk(change(ImmutableMap.of(ItemID.ANGLERFISH, -1L)), clicks, 2384),
			ItemID.ANGLERFISH));
	}

	@Test
	public void atTheBankNothingIsUsedWithoutAnEatOrDrinkClick()
	{
		// A deposit, a withdrawal click on the item, and a click from too long ago
		assertTrue(accounting.eatenOrDrunk(change(ImmutableMap.of(ItemID.ANGLERFISH, -5L)), clicks, 5).isEmpty());
		clicks.add(10, "Deposit-All", ItemID.ANGLERFISH);
		assertTrue(accounting.eatenOrDrunk(change(ImmutableMap.of(ItemID.ANGLERFISH, -5L)), clicks, 10).isEmpty());
		clicks.add(20, "Eat", ItemID.ANGLERFISH);
		assertTrue(accounting.eatenOrDrunk(change(ImmutableMap.of(ItemID.ANGLERFISH, -5L)), clicks,
			20 + RecentClicks.MATCH_TICKS + 1).isEmpty());
		// Eating one thing while another is deposited
		clicks.add(40, "Eat", ItemID.SHARK);
		assertTrue(accounting.eatenOrDrunk(change(ImmutableMap.of(ItemID.ANGLERFISH, -5L)), clicks, 40).isEmpty());
	}

	/**
	 * Half a pie eaten at the bank still costs only the half, and its click can't count the pies deposited next.
	 */
	@Test
	public void splitFoodAtTheBankCountsOnce()
	{
		clicks.add(5, "Eat", ItemID.SUMMER_PIE);
		SupplyAccounting.Change change = change(ImmutableMap.of(ItemID.SUMMER_PIE, -1L, ItemID.HALF_SUMMER_PIE, 1L));
		accounting.removeConversions(change, clicks, 5, Collections.emptySet());
		List<ItemEntry> used = accounting.eatenOrDrunk(change, clicks, 5);
		assertEquals(1, used.size());
		assertEquals(500, used.get(0).totalValue());

		change = change(ImmutableMap.of(ItemID.SUMMER_PIE, -3L));
		accounting.removeConversions(change, clicks, 6, Collections.emptySet());
		assertTrue(accounting.eatenOrDrunk(change, clicks, 6).isEmpty());
	}

	/**
	 * Opening Yama's Forgotten lockbox (2026-12-11, tick 2061: "Open", the lockbox gone and Dragon platelegs in the
	 * same tick) converts it: the lockbox isn't a supply, and what was inside isn't taken as obtained.
	 */
	@Test
	public void anOpenedLockboxIsNotUsedUp()
	{
		clicks.add(2061, "Open", ItemID.FORGOTTEN_LOCKBOX);
		SupplyAccounting.Change change = change(ImmutableMap.of(ItemID.FORGOTTEN_LOCKBOX, -1L, ItemID.DRAGON_PLATELEGS, 1L));
		accounting.removeConversions(change, clicks, 2061, Collections.emptySet());
		assertTrue(change.removed.isEmpty());
	}

	/**
	 * The Eldritch orb used on a Nightmare staff in the Colosseum's lobby (2026-12-11): the orb went into the Eldritch
	 * Nightmare staff, so it isn't a 73M supply; the staff made is worth what went in, so nothing is used.
	 */
	@Test
	public void gearMadeByUsingOneItemOnAnotherIsAConversion()
	{
		items.item(ItemID.ELDRITCH_ORB, "Eldritch orb", 73_280_924)
			.gear(ItemID.NIGHTMARE_STAFF, "Nightmare staff", 3_000_000)
			.gear(ItemID.NIGHTMARE_STAFF_ELDRITCH, "Eldritch nightmare staff", 76_500_000);
		clicks.add(100, "Use", ItemID.ELDRITCH_ORB);
		clicks.add(101, "Use", ItemID.NIGHTMARE_STAFF);
		clicks.add(101, "Drink", ItemID._4DOSEPRAYERRESTORE);
		SupplyAccounting.Change change = change(ImmutableMap.of(ItemID.ELDRITCH_ORB, -1L, ItemID.NIGHTMARE_STAFF, -1L,
			ItemID.NIGHTMARE_STAFF_ELDRITCH, 1L, ItemID._4DOSEPRAYERRESTORE, -1L, ItemID._3DOSEPRAYERRESTORE, 1L));
		accounting.removeConversions(change, clicks, 102, Collections.emptySet());
		assertEquals(ImmutableMap.of(ItemID._4DOSEPRAYERRESTORE, 1L), change.removed);
		assertTrue(change.usedInConversions.isEmpty());
		assertFalse(change.gained.containsKey(ItemID.NIGHTMARE_STAFF_ELDRITCH));
	}

	/**
	 * Charging a dragonfire ward with bottled dragonbreath: the ward is worth no more charged, so the dragonbreath is
	 * still a cost, at the difference.
	 */
	@Test
	public void aChargeUsedOnGearStillCostsWhatTheGearDidntGain()
	{
		items.item(ItemID.BOTTLED_DRAGONBREATH, "Bottled dragonbreath", 40_000)
			.gear(ItemID.DRAGONFIRE_WARD_UNCHARGED, "Dragonfire ward (uncharged)", 5_000_000)
			.gear(ItemID.DRAGONFIRE_WARD, "Dragonfire ward", 5_010_000);
		clicks.add(426, "Use", ItemID.DRAGONFIRE_WARD_UNCHARGED);
		SupplyAccounting.Change change = change(ImmutableMap.of(ItemID.BOTTLED_DRAGONBREATH, -1L,
			ItemID.DRAGONFIRE_WARD_UNCHARGED, -1L, ItemID.DRAGONFIRE_WARD, 1L));
		accounting.removeConversions(change, clicks, 427, Collections.emptySet());
		assertTrue(change.removed.isEmpty());
		assertEquals(1, change.usedInConversions.size());
		assertEquals(30_000, change.usedInConversions.get(0).totalValue());
	}

	/**
	 * The special attack bar's "Use" has no item: it isn't using one item on another (2026-12-11, at Sol Heredit).
	 */
	@Test
	public void theSpecialAttackBarsUseIsNoAssembly()
	{
		items.item(ItemID.ELDRITCH_ORB, "Eldritch orb", 73_280_924)
			.gear(ItemID.NIGHTMARE_STAFF_ELDRITCH, "Eldritch nightmare staff", 76_500_000);
		clicks.add(6812, "Use", -1);
		SupplyAccounting.Change change = change(ImmutableMap.of(ItemID.ELDRITCH_ORB, -1L, ItemID.NIGHTMARE_STAFF_ELDRITCH, 1L));
		accounting.removeConversions(change, clicks, 6813, Collections.emptySet());
		assertEquals(ImmutableMap.of(ItemID.ELDRITCH_ORB, 1L), change.removed);
	}

	/**
	 * Without a Use click, an item gone next to new gear (loot picked up as a potion is drunk) is no conversion.
	 */
	@Test
	public void newGearWithoutAUseClickConvertsNothing()
	{
		items.item(ItemID.ELDRITCH_ORB, "Eldritch orb", 73_280_924)
			.gear(ItemID.NIGHTMARE_STAFF_ELDRITCH, "Eldritch nightmare staff", 76_500_000);
		SupplyAccounting.Change change = change(ImmutableMap.of(ItemID.ELDRITCH_ORB, -1L, ItemID.NIGHTMARE_STAFF_ELDRITCH, 1L));
		accounting.removeConversions(change, clicks, 50, Collections.emptySet());
		assertEquals(ImmutableMap.of(ItemID.ELDRITCH_ORB, 1L), change.removed);
	}

	@Test
	public void droppedSuppliesArentJunkWhilePricesAreMissing()
	{
		items.item(ItemID.VIAL_EMPTY, "Vial", 2);
		assertTrue(accounting.droppedAsUsed(ImmutableMap.of(ItemID.VIAL_EMPTY, 3L)).isEmpty());

		items.pricesLoaded = false;
		List<ItemEntry> used = accounting.droppedAsUsed(ImmutableMap.of(ItemID.ANGLERFISH, 1L));
		assertEquals(1, used.size());
		assertEquals(0, used.get(0).getPriceEach());
	}

	@Test
	public void namesShareAWord()
	{
		assertTrue(SupplyAccounting.sharesWord("Summer pie", "Half a summer pie"));
		assertTrue(SupplyAccounting.sharesWord("Anchovy pizza", "1/2 anchovy pizza"));
		assertFalse(SupplyAccounting.sharesWord("Shark", "Half a summer pie"));
		// Short words don't count
		assertFalse(SupplyAccounting.sharesWord("Cup of tea", "Bag of salt"));
	}

	private SupplyAccounting.Change change(Map<Integer, Long> delta)
	{
		return SupplyAccounting.Change.of(delta);
	}

	private List<ItemEntry> used(SupplyAccounting.Change change)
	{
		return used(change, 100);
	}

	private List<ItemEntry> used(SupplyAccounting.Change change, int tick)
	{
		accounting.removeConversions(change, clicks, tick, Collections.emptySet());
		return accounting.consumption(change);
	}

	private static long quantity(List<ItemEntry> used, int itemId)
	{
		return used.stream().filter(e -> e.getItemId() == itemId).mapToLong(ItemEntry::getQuantity).sum();
	}

	private static SupplyReplay maggotKing() throws Exception
	{
		return new SupplyReplay("supply-test-maggot-king.log", 11645).converted(ItemID.DULL_ZAROSIAN_MEDAL);
	}

	/**
	 * What a trip starts with, kept for working out what came back unused: potions as doses of their full-dose
	 * item, food, runes and ammo by item, and no gear.
	 */
	@Test
	public void carriedCountsWhatCanBeUsedUp()
	{
		FakeItems items = new FakeItems()
			.item(ItemID._4DOSEPRAYERRESTORE, "Prayer potion(4)", 9_000)
			.item(ItemID._3DOSEPRAYERRESTORE, "Prayer potion(3)", 7_000)
			.item(ItemID._1DOSEPRAYERRESTORE, "Prayer potion(1)", 2_500)
			.food(ItemID.ANGLERFISH, "Anglerfish", 1_700)
			.item(ItemID.WRATHRUNE, "Wrath rune", 300)
			.ammo(ItemID.DRAGON_ARROW, "Dragon arrow", 1_500)
			.gear(ItemID.TUMEKENS_SHADOW, "Tumeken's shadow", 1_000_000_000)
			.gear(ItemID.TORVA_HELM, "Torva full helm", 300_000_000);
		items.stackable.add(ItemID.WRATHRUNE);
		SupplyAccounting accounting = new SupplyAccounting(items);

		Map<Integer, Long> carried = accounting.carried(ImmutableMap.<Integer, Long>builder()
			.put(ItemID._4DOSEPRAYERRESTORE, 3L).put(ItemID._3DOSEPRAYERRESTORE, 1L).put(ItemID._1DOSEPRAYERRESTORE, 2L)
			.put(ItemID.ANGLERFISH, 8L).put(ItemID.WRATHRUNE, 4_000L).put(ItemID.DRAGON_ARROW, 566L)
			.put(ItemID.TUMEKENS_SHADOW, 1L).put(ItemID.TORVA_HELM, 1L).build());

		assertEquals(ImmutableMap.of(ItemID._4DOSEPRAYERRESTORE, 17L, ItemID.ANGLERFISH, 8L, ItemID.WRATHRUNE, 4_000L,
			ItemID.DRAGON_ARROW, 566L), carried);
		assertNull(accounting.carried(ImmutableMap.of(ItemID.TORVA_HELM, 1L)));
		assertNull(accounting.carried(Collections.emptyMap()));
	}
}
