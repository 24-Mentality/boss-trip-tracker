package com.bosstriptracker.boss;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.tracking.ChatPatterns;
import java.util.Collections;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.http.api.loottracker.LootRecordType;
import org.junit.Test;

/**
 * Against the diagnostic log of 2026-12-10 (2 solo kills, success counts 177 and 178) and the OSRS Wiki's rates.
 */
public class YamaBossTest
{
	private final BossRegistry registry = BossRegistry.standard();
	private final BossDefinition boss = registry.byId(YamaBoss.ID);

	@Test
	public void theDomainAndTheChasm()
	{
		assertSame(boss, registry.forRegion(6045));
		assertNull(registry.forRegion(5789));
		assertEquals(Collections.singleton(5789), boss.getWaitingRegions());
		assertSame(boss, registry.forBossNpc(NpcID.YAMA));
		// The Yama on his throne and the Judge of Yama mustn't start (or restart) the fight clock
		assertNull(registry.forBossNpc(NpcID.YAMA_THRONE_OCCUPIED));
		assertNull(registry.forBossNpc(NpcID.YAMA_JUDGE_OF_YAMA));
		assertTrue(boss.isLootEvent("Yama", LootRecordType.NPC, "Yama"));
		assertFalse(boss.isBeta());
	}

	@Test
	public void theSuccessCountIsAKillCount()
	{
		ChatPatterns.KillCount kc = ChatPatterns.killCount("Your Yama success count is: <col=ff0000>177</col>.");
		assertEquals("Yama", kc.getName());
		assertEquals(177, kc.getCount());
		assertEquals(new ChatPatterns.KillCount("Yama", 1_234), ChatPatterns.killCount("Your Yama success count is: 1,234."));
		// Everyone else's still reads
		assertEquals(new ChatPatterns.KillCount("Vorkath", 4_342),
			ChatPatterns.killCount("Your Vorkath kill count is: <col=ff0000>4,342</col>."));
		assertNull(ChatPatterns.killCount("Your Yama failure count is: 3."));
	}

	@Test
	public void theClockStartsThreeTicksAfterYamaAppears()
	{
		assertTrue(boss.isFightStartOnSpawn());
		assertFalse(boss.isFightStartOnFirstHit());
		// Spawns at ticks 684 and 1781; the game's 6:56.40 and 7:25.20 ended at 1381 and 2526
		assertEquals((1381 - 684) * 600L - boss.fightStartAfterSpawnMs(), 6 * 60_000 + 56_400);
		assertEquals((2526 - 1781) * 600L - boss.fightStartAfterSpawnMs(), 7 * 60_000 + 25_200);
	}

	@Test
	public void ratesAndTheGrave()
	{
		assertEquals(1 / 120.0, boss.anyUniqueChance(KillContext.DEFAULT), 1e-12);
		assertTrue(boss.isUnique(ItemID.OATHPLATE_HELM));
		assertTrue(boss.isUnique(ItemID.SOULFLAME_HORN));
		assertFalse(boss.isUnique(ItemID.YAMA_DOSSIER));
		assertFalse(boss.isUnique(ItemID.OATHPLATE_SHARDS));
		assertEquals(ItemID.YAMAPET, boss.getPet().getItemId());
		assertEquals(1 / 2_500.0, boss.getPet().chance(KillContext.DEFAULT), 1e-12);
		// The wiki's per-kill figures: dossier 1/12.1, lockbox 1/33 (not followed: it turns into its contents)
		assertEquals(12.1, 1 / YamaBoss.DOSSIER_RATE, 0.01);
		assertEquals(33.0, 1 / YamaBoss.LOCKBOX_RATE, 0.05);
		// The lockbox is worth what's inside: pending until opened
		assertTrue(boss.isPendingDrop(ItemID.FORGOTTEN_LOCKBOX));
		assertFalse(boss.isPendingDrop(ItemID.YAMA_DOSSIER));
		assertTrue(boss.getDrops().stream().noneMatch(d -> d.getItemId() == ItemID.FORGOTTEN_LOCKBOX));
		assertSame(boss, registry.forPendingDrop(ItemID.FORGOTTEN_LOCKBOX));
		assertNull(registry.forTarnished(ItemID.FORGOTTEN_LOCKBOX));
		assertTrue(boss.isGravestoneFeeEstimated());
		assertTrue(boss.getGraveHelperNpcs().contains(NpcID.GRAVESTONE_DEFAULT));
		assertEquals(Long.valueOf(200_000), boss.reclaimFee("Payment has been taken from your bank: 200,000 x Coins"));
		assertEquals(LootCategories.RUNES_AND_AMMO, boss.lootCategory(ItemID.SOULRUNE, 0));
		assertEquals(LootCategories.OTHER, boss.lootCategory(ItemID.TELEPORTSCROLL_CHASMOFFIRE, 0));
		assertEquals("drops_NPC_Yama", boss.getAllTimeSources().get(0).getLootTrackerKey());
		assertEquals("yama", boss.getAllTimeSources().get(0).getKillCountKey());
	}
}
