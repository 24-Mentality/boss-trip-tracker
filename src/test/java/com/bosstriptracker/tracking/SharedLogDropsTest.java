package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.BossRegistry;
import com.bosstriptracker.boss.ForgottenFourBoss;
import com.bosstriptracker.boss.VorkathBoss;
import com.bosstriptracker.model.AllTimeCounts;
import com.bosstriptracker.model.CollectionLogSnapshot;
import com.google.common.collect.ImmutableMap;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

/**
 * The user's four Forgotten Four pages and Loot Tracker records of 2026-12-07: the log has 6 Virtus robe tops and 17
 * chromium ingots, the four records 4 and 16 between them.
 */
public class SharedLogDropsTest
{
	private final BossRegistry registry = BossRegistry.standard();
	private static final Map<Integer, Integer> SHARED = ImmutableMap.of(ItemID.VIRTUS_MASK, 2, ItemID.VIRTUS_TOP, 6,
		ItemID.VIRTUS_LEGS, 2, ItemID.CHROMIUM_INGOT, 17);

	private SharedLogDrops.Page page(String bossId, int recordKills, int killCount, Map<Integer, Integer> recorded, String killsLine,
		int logKills)
	{
		BossDefinition boss = registry.byId(bossId);
		CollectionLogSnapshot log = new CollectionLogSnapshot();
		log.setReadAt(1_000);
		log.getItems().putAll(SHARED);
		log.getCounts().put(killsLine, logKills);
		return new SharedLogDrops.Page(boss, recordKills == 0 ? null : new AllTimeCounts(recordKills, killCount, 100, 900, recorded),
			killCount, log);
	}

	private List<SharedLogDrops.Page> pages()
	{
		return Arrays.asList(
			page(ForgottenFourBoss.VARDORVIS_ID, 4_117, 4_177, ImmutableMap.of(ItemID.VIRTUS_MASK, 2, ItemID.VIRTUS_TOP, 4,
				ItemID.VIRTUS_LEGS, 1, ItemID.CHROMIUM_INGOT, 13), "Vardorvis kills", 4_172),
			page(ForgottenFourBoss.DUKE_ID, 1_081, 1_083, ImmutableMap.of(ItemID.VIRTUS_LEGS, 1, ItemID.CHROMIUM_INGOT, 3),
				"Duke Sucellus kills", 1_081),
			page(ForgottenFourBoss.WHISPERER_ID, 12, 141, Collections.emptyMap(), "Whisperer kills", 140),
			page(ForgottenFourBoss.LEVIATHAN_ID, 3, 154, Collections.emptyMap(), "Leviathan kills", 153));
	}

	/**
	 * Two tops and an ingot are in the log and in no record. The Leviathan's record misses the most kills (151), but
	 * the Whisperer's 129 missing kills are likelier to have dropped them: its table is rolled 1 in 64, the Leviathan's
	 * 1 in 96.
	 */
	@Test
	public void whatNoRecordHoldsGoesToTheBossItMostLikelyCameFrom()
	{
		Map<String, Map<Integer, Integer>> credited = SharedLogDrops.credit(pages());
		assertEquals(Collections.singleton(ForgottenFourBoss.WHISPERER_ID), credited.keySet());
		assertEquals(ImmutableMap.of(ItemID.VIRTUS_TOP, 2, ItemID.CHROMIUM_INGOT, 1), credited.get(ForgottenFourBoss.WHISPERER_ID));
	}

	@Test
	public void nothingIsCreditedWhenTheRecordsHoldEverything()
	{
		List<SharedLogDrops.Page> pages = pages();
		// The Whisperer's record has the tops and the ingot after all
		pages.set(2, page(ForgottenFourBoss.WHISPERER_ID, 141, 141, ImmutableMap.of(ItemID.VIRTUS_TOP, 2, ItemID.CHROMIUM_INGOT, 1),
			"Whisperer kills", 141));
		assertTrue(SharedLogDrops.credit(pages).isEmpty());
		// No record misses a kill: there is nowhere likelier than anywhere else, so nothing is guessed
		pages.set(2, page(ForgottenFourBoss.WHISPERER_ID, 141, 141, Collections.emptyMap(), "Whisperer kills", 141));
		pages.set(3, page(ForgottenFourBoss.LEVIATHAN_ID, 154, 154, Collections.emptyMap(), "Leviathan kills", 154));
		pages.set(0, page(ForgottenFourBoss.VARDORVIS_ID, 4_177, 4_177, ImmutableMap.of(ItemID.VIRTUS_TOP, 4), "Vardorvis kills", 4_177));
		pages.set(1, page(ForgottenFourBoss.DUKE_ID, 1_083, 1_083, Collections.emptyMap(), "Duke Sucellus kills", 1_083));
		assertTrue(SharedLogDrops.credit(pages).isEmpty());
		// One boss alone shares nothing
		assertTrue(SharedLogDrops.credit(pages().subList(2, 3)).isEmpty());
	}

	/**
	 * A boss the Loot Tracker has no record of at all misses its whole kill count.
	 */
	@Test
	public void aBossWithNoRecordMissesEveryKill()
	{
		List<SharedLogDrops.Page> pages = pages();
		pages.set(3, page(ForgottenFourBoss.LEVIATHAN_ID, 0, 2_000, Collections.emptyMap(), "Leviathan kills", 2_000));
		Map<String, Map<Integer, Integer>> credited = SharedLogDrops.credit(pages);
		assertEquals(Collections.singleton(ForgottenFourBoss.LEVIATHAN_ID), credited.keySet());
	}

	@Test
	public void creditedDropsAreAddedToTheBossesCounts()
	{
		AllTimeCounts counts = new AllTimeCounts(140, 141, 100, 900, ImmutableMap.of(ItemID.BELLATOR_VESTIGE, 1, ItemID.VIRTUS_TOP, 1),
			Collections.emptyMap(), 1_000);
		AllTimeCounts added = SharedLogDrops.add(counts, ImmutableMap.of(ItemID.VIRTUS_TOP, 2, ItemID.CHROMIUM_INGOT, 1));
		assertEquals(3, added.dropped(ItemID.VIRTUS_TOP));
		assertEquals(1, added.dropped(ItemID.CHROMIUM_INGOT));
		assertEquals(1, added.dropped(ItemID.BELLATOR_VESTIGE));
		assertEquals(140, added.getLootKills());
		assertEquals(Integer.valueOf(141), added.getKillCount());
		assertEquals(1_000, added.getCollectionLogReadAt());
		assertSame(counts, SharedLogDrops.add(counts, null));
		assertSame(counts, SharedLogDrops.add(counts, Collections.emptyMap()));
		assertNull(SharedLogDrops.add(null, ImmutableMap.of(ItemID.VIRTUS_TOP, 2)));
	}

	@Test
	public void onlyBossesWithSharedPagesAreRead()
	{
		assertTrue(SharedLogDrops.hasShared(registry.byId(ForgottenFourBoss.WHISPERER_ID)));
		assertTrue(!SharedLogDrops.hasShared(registry.byId(VorkathBoss.ID)));
	}
}
