package com.bosstriptracker.boss;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import java.util.function.IntToLongFunction;
import net.runelite.api.gameval.ItemID;
import net.runelite.http.api.loottracker.LootRecordType;
import org.junit.Test;

/**
 * Against the diagnostic logs of 2026-12-09 (two runs, deaths on waves 7 and 8, nothing claimed); rates and averages
 * from the OSRS Wiki.
 */
public class FortisColosseumBossTest
{
	private final BossRegistry registry = BossRegistry.standard();
	private final BossDefinition boss = registry.byId(FortisColosseumBoss.ID);
	private static final IntToLongFunction FREE = id -> 0;

	@Test
	public void theLobbyAndTheArenaOnlyWhenInstanced()
	{
		assertSame(boss, registry.forRegion(7316));
		assertSame(boss, registry.forRegion(7216));
		// Varlamore's surface outside shares the arena's template region: only the instance is the arena
		assertTrue(boss.isInstanceRequired(7216));
		assertFalse(boss.isInstanceRequired(7316));
		assertFalse(boss.isStillInside(v -> 0, 12345, true));
		assertTrue(boss.getWaitingRegions().isEmpty());
		assertEquals("wave", boss.getUnitNoun());
		assertFalse(boss.isBeta());
		assertTrue(boss.isRunAtStake());
		assertTrue(boss.getShownVariants().isEmpty());
		assertTrue(boss.isDeathRespawnInside());
		assertTrue(boss.isGravestoneFeeEstimated());
		assertEquals(Long.valueOf(422_000), boss.reclaimFee("Payment has been taken from your bank: 422,000 x Coins"));
	}

	@Test
	public void wavesStartAndCompleteAsLogged()
	{
		// Chat text with the tags removed, as the tracker reads it
		assertEquals(1, FortisColosseumBoss.waveStarted("@mes_hl_red@Wave: 1"));
		assertEquals(8, FortisColosseumBoss.waveStarted("@mes_hl_red@Wave: 8"));
		assertEquals(0, FortisColosseumBoss.waveStarted("Wave 1 completed! Wave duration: @mes_hl_red@0:30.00"));
		assertTrue(boss.isTripStartMessage("@mes_hl_red@Wave: 1"));
		assertFalse(boss.isTripStartMessage("@mes_hl_red@Wave: 2"));
		// A wave's duration is exactly the ticks from "Wave: N"
		assertEquals(Long.valueOf(0), boss.fightStartDelayMs("@mes_hl_red@Wave: 4"));
		assertNull(boss.fightStartDelayMs("A Grand Champion approaches!"));

		KillReport report = boss.killReport("Wave 1 completed! Wave duration: @mes_hl_red@0:30.00");
		assertNull(report.getKillCount());
		assertEquals("wave1", report.getVariant());
		assertEquals(Long.valueOf(30_000), report.getDurationMs());
		assertEquals(Long.valueOf(356_400), boss.killReport("Wave 5 completed! Wave duration: @mes_hl_red@5:56.40").getDurationMs());
		assertEquals("wave12", boss.killReport("Wave 12 completed! Wave duration: @mes_hl_red@6:01.20").getVariant());
		// The game gives the whole run's time for wave 12 (34:07.80, as "Colosseum duration", 2026-12-11): the plugin
		// times it from Sol Heredit's entrance instead
		assertNull(boss.killReport("Wave 12 completed! Wave duration: @mes_hl_red@34:07.80").getDurationMs());
		assertEquals(Long.valueOf(0), boss.fightStartDelayMs("@mes_hl_red@Sol Heredit jumps down from his seat..."));
		assertNull(boss.killReport("@mes_hl_red@Wave: 3"));
		assertNull(boss.killReport("Your Vorkath kill count is: 4,339."));
	}

	@Test
	public void theClaimEndsTheRun()
	{
		assertTrue(boss.isLootEvent("Fortis Colosseum", LootRecordType.EVENT, "Minimus"));
		assertFalse(boss.isLootEvent("Fortis Colosseum", LootRecordType.NPC, "Minimus"));
		assertFalse(boss.isLootEvent("Doom of Mokhaiotl", LootRecordType.EVENT, "Minimus"));
		assertTrue(boss.isLootEventEndsTrip());
		assertEquals("drops_EVENT_Fortis Colosseum", boss.getAllTimeSources().get(0).getLootTrackerKey());
		assertEquals("sol heredit", boss.getAllTimeSources().get(0).getKillCountKey());
		assertEquals(12, boss.recordKillUnits());
	}

	@Test
	public void uniquesFromWaveFourAddUpToTheWikisChances()
	{
		assertEquals(0, boss.anyUniqueChance(wave(1)), 0);
		assertEquals(0, boss.anyUniqueChance(wave(3)), 0);
		assertEquals(1 / 124.0, boss.anyUniqueChance(wave(4)), 1e-5);
		assertEquals(1 / 82.0, boss.anyUniqueChance(wave(7)), 1e-5);
		assertEquals(1 / 12.0, boss.anyUniqueChance(wave(12)), 1e-4);

		// Over a full run, any unique about 1 in 4.96
		double none = 1;
		for (int w = 1; w <= 12; w++)
		{
			none *= 1 - boss.anyUniqueChance(wave(w));
		}
		assertEquals(1 / 4.96, 1 - none, 0.002);

		ExpectedDrop pet = boss.getPet();
		assertEquals(ItemID.SOLHEREDITPET, pet.getItemId());
		assertEquals(0, pet.chance(wave(11)), 0);
		assertEquals(1 / 200.0, pet.chance(wave(12)), 1e-12);

		// A past claim is taken as a full run: twelve past waves expect what the run's waves do
		KillContext past = boss.pastKillContext(null, 4);
		double run = 0;
		for (int w = 1; w <= 12; w++)
		{
			run += boss.anyUniqueChance(wave(w));
		}
		assertEquals(run, 12 * boss.anyUniqueChance(past), 1e-9);
		assertEquals(1 / 200.0, 12 * pet.chance(past), 1e-12);
	}

	private static KillContext wave(int wave)
	{
		return new KillContext(FortisColosseumBoss.variantFor(wave), null);
	}
}
