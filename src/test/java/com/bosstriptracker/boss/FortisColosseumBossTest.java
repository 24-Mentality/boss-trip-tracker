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
		assertEquals(12, ((FortisColosseumBoss) boss).getRunLength());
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

	@Test
	public void finishingAddsTheNextWaveAsShownAndTheAveragesAfterIt()
	{
		IntToLongFunction splinters = id -> id == ItemID.SUNFIRESPLINTER ? 261 : 0;
		long nineToTwelve = 0;
		for (int w = 9; w <= 12; w++)
		{
			nineToTwelve += FortisColosseumBoss.expectedWaveValue(w, splinters);
		}
		// Run 2 after wave 7: 503,031 at stake, wave 8's Snapdragon seed shown at 36,105, then waves 9 to 12 on average
		assertEquals(503_031 + 36_105 + nineToTwelve, FortisColosseumBoss.ifYouFinish(503_031, 7, 36_105L, splinters));
		// The next wave not read: its average instead
		assertEquals(503_031 + FortisColosseumBoss.expectedWaveValue(8, splinters) + nineToTwelve,
			FortisColosseumBoss.ifYouFinish(503_031, 7, null, splinters));
		// After wave 11 the screen shows wave 12's 100 Onyx bolts at 1,071,400 and values the quiver at nothing: the
		// quiver is still counted, as it is before wave 12's loot is shown
		assertEquals(870_136 + 1_071_400 + 4_000 * 261, FortisColosseumBoss.ifYouFinish(870_136, 11, 1_071_400L, splinters));
		// Done: only what's at stake
		assertEquals(5_000_000, FortisColosseumBoss.ifYouFinish(5_000_000, 12, null, splinters));
	}

	/**
	 * Each wave's table adds up, and its unique lines give the same chances the luck card uses.
	 */
	@Test
	public void theTablesAddUpToTheUniqueRates()
	{
		FortisColosseumBoss boss = new FortisColosseumBoss();
		for (int w = 1; w <= 12; w++)
		{
			FortisColosseumBoss.WaveTable table = FortisColosseumBoss.TABLES[w];
			assertEquals("wave " + w, table.total, table.weights());
			double uniques = table.chance(ItemID.ECHO_CRYSTAL) + table.chance(ItemID.SUNFIRE_HELM) + table.chance(ItemID.SUNFIRE_BODY)
				+ table.chance(ItemID.SUNFIRE_LEGS) + table.chance(ItemID.TONALZTICS_OF_RALOS_UNCHARGED);
			assertEquals("wave " + w, boss.anyUniqueChance(wave(w)), uniques, 1e-5);
		}
	}

	/**
	 * A unique comes instead of a wave's common loot, so it's counted once: its chance times its price.
	 */
	@Test
	public void uniquesAreCountedOnceAndTheQuiverAsItsSplinters()
	{
		IntToLongFunction tonalztics = id -> id == ItemID.TONALZTICS_OF_RALOS_UNCHARGED ? 192_000_000L : 0;
		// 25 in 4,800 on wave 12
		assertEquals(1_000_000, FortisColosseumBoss.expectedWaveValue(12, tonalztics));
		assertEquals(0, FortisColosseumBoss.expectedWaveValue(6, tonalztics));
		IntToLongFunction helm = id -> id == ItemID.SUNFIRE_HELM ? 4_340_000L : 0;
		// 70 in 43,400 on wave 4
		assertEquals(7_000, FortisColosseumBoss.expectedWaveValue(4, helm));

		IntToLongFunction splinters = id -> id == ItemID.SUNFIRESPLINTER ? 261 : 0;
		// Wave 1 is always 80: the game's own 20,880
		assertEquals(20_880, FortisColosseumBoss.expectedWaveValue(1, splinters));
		// Wave 12: 3,500 splinters on 792 rolls in 4,800, and the quiver
		assertEquals(Math.round(3_500 * 261 * 792 / 4_800.0) + 4_000 * 261, FortisColosseumBoss.expectedWaveValue(12, splinters));
		assertEquals(0, FortisColosseumBoss.expectedWaveValue(13, splinters));
	}

	private static KillContext wave(int wave)
	{
		return new KillContext(FortisColosseumBoss.variantFor(wave), null);
	}
}
