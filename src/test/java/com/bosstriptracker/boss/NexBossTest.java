package com.bosstriptracker.boss;

import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import java.util.Map;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class NexBossTest
{
	private final NexBoss nex = new NexBoss();

	@Test
	public void theTeamsUniquesAddUpToOneInFortyThree()
	{
		double team = 0;
		for (ExpectedDrop drop : nex.getDrops())
		{
			if (drop.getKind() == DropKind.UNIQUE)
			{
				team += drop.chance(new KillContext(null, 1));
			}
		}
		assertEquals(NexBoss.TEAM_UNIQUE_RATE, team, 1e-12);
		assertEquals(NexBoss.TEAM_UNIQUE_RATE, nex.anyUniqueChance(new KillContext(null, 1)), 1e-12);
	}

	@Test
	public void yourChanceIsTheTeamsDividedByTheTeamSize()
	{
		for (int team = 1; team <= 60; team++)
		{
			KillContext context = new KillContext(null, team);
			double uniques = 0;
			for (ExpectedDrop drop : nex.getDrops())
			{
				double chance = drop.chance(context);
				assertTrue(chance > 0 && chance < 1);
				if (drop.getKind() == DropKind.UNIQUE)
				{
					uniques += chance;
				}
			}
			assertEquals(NexBoss.TEAM_UNIQUE_RATE / team, nex.anyUniqueChance(context), 1e-12);
			assertEquals(nex.anyUniqueChance(context), uniques, 1e-12);
		}
		ExpectedDrop pet = nex.getDrops().stream().filter(d -> d.getKind() == DropKind.PET).findFirst().get();
		assertEquals(1 / 2_000.0, pet.chance(new KillContext(null, 4)), 1e-12);
	}

	@Test
	public void killsWithoutAShareOrTeamSizeUseTheTypicalTeam()
	{
		assertEquals(NexBoss.TEAM_UNIQUE_RATE / NexBoss.TYPICAL_TEAM_SIZE, nex.anyUniqueChance(KillContext.DEFAULT), 1e-12);
		// Past kills take the "Typical team size for past kills" setting
		assertEquals(Integer.valueOf(3), nex.pastKillContext(null, 3).getPartySize());
		assertEquals(Integer.valueOf(1), nex.pastKillContext(null, 0).getPartySize());
		assertNull(nex.pastKillContext(null, 3).getVariant());
		assertNull(nex.pastKillContext(null, 3).getLootShare());
		// A team size of 0 can't divide
		assertEquals(NexBoss.TEAM_UNIQUE_RATE, nex.anyUniqueChance(new KillContext(null, 0)), 1e-12);
	}

	/**
	 * Your chance is the team's times your share of the kill's loot (32% on the second kill of 2026-12-09), whatever
	 * the team's size; a share outside 0 to 1 falls back to the team size.
	 */
	@Test
	public void yourShareOfTheLootSetsYourChance()
	{
		KillContext context = new KillContext(null, 3, 33 / 103.0);
		assertEquals(NexBoss.TEAM_UNIQUE_RATE * 33 / 103.0, nex.anyUniqueChance(context), 1e-12);
		double uniques = 0;
		for (ExpectedDrop drop : nex.getDrops())
		{
			if (drop.getKind() == DropKind.UNIQUE)
			{
				uniques += drop.chance(context);
			}
		}
		assertEquals(nex.anyUniqueChance(context), uniques, 1e-12);
		ExpectedDrop pet = nex.getDrops().stream().filter(d -> d.getKind() == DropKind.PET).findFirst().get();
		assertEquals(NexBoss.TEAM_PET_RATE * 33 / 103.0, pet.chance(context), 1e-12);
		assertEquals(NexBoss.TEAM_UNIQUE_RATE / 3, nex.anyUniqueChance(new KillContext(null, 3, 0.0)), 1e-12);
		assertEquals(NexBoss.TEAM_UNIQUE_RATE / 3, nex.anyUniqueChance(new KillContext(null, 3, 1.5)), 1e-12);
		assertEquals(NexBoss.TEAM_UNIQUE_RATE, nex.anyUniqueChance(new KillContext(null, 3, 1.0)), 1e-12);

		Kill kill = new Kill();
		kill.setPartySize(3);
		kill.setLootShare(0.32);
		assertEquals(0.32, KillContext.of(kill).getLootShare(), 1e-12);
	}

	@Test
	public void theMvpCellCountsKillsTheGameNamedYou()
	{
		Kill mvp = new Kill();
		mvp.setMvp(true);
		Kill other = new Kill();
		other.setMvp(false);
		assertTrue(NexBoss.isMvp(mvp));
		assertFalse(NexBoss.isMvp(other));
		assertFalse(NexBoss.isMvp(new Kill()));

		Trip trip = new Trip();
		trip.getKills().add(mvp);
		trip.getKills().add(other);
		trip.getKills().add(new Kill());
		assertEquals("1 / 3", nex.getProfitCell().valueOf(trip));
		assertEquals("MVP", nex.getProfitCell().getLabel());
	}

	/**
	 * The messages of the 2026-12-09 log, without their colour tags.
	 */
	@Test
	public void readsTheGamesMessages()
	{
		Map<String, Long> first = nex.teamLootPile("Nex dropped: 13,407 x Air rune, 659 x Blood rune");
		assertEquals(Map.of("air rune", 13_407L, "blood rune", 659L), first);
		Map<String, Long> second = nex.teamLootPile("Nex dropped: 14 x Saradomin brew(4), 7 x Super restore(4), 82 x Nihil shard");
		assertEquals(Map.of("air rune", 14_248L, "ecumenical key shard", 53L),
			nex.teamLootPile("Nex dropped: 14,248 x Air rune, 53 x Ecumenical key shard"));
		assertEquals(Map.of("saradomin brew(4)", 14L, "super restore(4)", 7L, "nihil shard", 82L), second);
		assertNull(nex.teamLootPile("You dealt 605 (22%) damage to Nex in 3m 18s"));
		assertNull(nex.teamLootPile("PLAYER1 received a drop: 4,258 x Air rune (Nex)"));

		// Someone else, you by name, and the game's own line for you (KC 3,061)
		assertEquals(Boolean.FALSE, nex.youWereMvp("The MVP for this fight was: PLAYER8.", "Some Name"));
		assertEquals(Boolean.TRUE, nex.youWereMvp("The MVP for this fight was: Some\u00A0name.", "Some Name"));
		assertEquals(Boolean.TRUE, nex.youWereMvp("You were the MVP for this fight!", "Some Name"));
		assertEquals(Boolean.TRUE, nex.youWereMvp("You were the MVP for this fight!", null));
		assertNull(nex.youWereMvp("The MVP for this fight was: PLAYER8.", null));
		assertNull(nex.youWereMvp("Your Nex kill count is: 3,059.", "Some Name"));
		assertNull(new VorkathBoss().youWereMvp("You were the MVP for this fight!", "Some Name"));

		assertEquals(new EntryCost(ItemID.ANCIENT_ESSENCE, 35), nex.entryCost("The door devours 35 Ancient essence as it opens."));
		assertEquals(new EntryCost(ItemID.ANCIENT_ESSENCE, 1_200), nex.entryCost("The door devours 1,200 Ancient essence as it opens."));
		assertNull(nex.entryCost("You climb down the rope."));
		// Other bosses read none of them
		assertNull(new VorkathBoss().teamLootPile("Nex dropped: 14 x Saradomin brew(4)"));
		assertNull(new VorkathBoss().entryCost("The door devours 35 Ancient essence as it opens."));
	}

	/**
	 * The bank lobby and the chamber are one region, split by the Ancient Barrier: positions from the log.
	 */
	@Test
	public void theChamberIsPastTheBarrier()
	{
		BossRegistry registry = BossRegistry.standard();
		assertSame(registry.byId(NexBoss.ID), registry.forRegion(NexBoss.PRISON_REGION_ID));
		assertFalse(nex.isInsideArea(2888, 5208, 0));
		assertFalse(nex.isInsideArea(2898, 5203, 0));
		assertFalse(nex.isInsideArea(2907, 5204, 0));
		assertTrue(nex.isInsideArea(2914, 5194, 0));
		assertTrue(nex.isInsideArea(2930, 5203, 0));
		assertTrue(nex.isInsideArea(2937, 5201, 0));
		assertTrue(nex.isTeamCountedInArea());
		// Every other boss's region is its area
		assertTrue(new VorkathBoss().isInsideArea(0, 0, 0));
		assertFalse(new VorkathBoss().isTeamCountedInArea());
	}

	/**
	 * The fight clock: Nex appeared at tick 13524 and 14238, the kill-count messages came at 14108 and 14816 with
	 * fight durations of 5:33.60 (556 ticks) and 5:30.00 (550).
	 */
	@Test
	public void theFightClockStartsTwentyEightTicksAfterNexAppears()
	{
		// And the three kills after them: 15304 to 15880 (5:28.80), 16038 to 16591 (5:15.00), 16675 to 17287 (5:50.40)
		assertEquals((15880 - 15304 - 548) * 600L, nex.fightStartAfterSpawnMs());
		assertEquals((16591 - 16038 - 525) * 600L, nex.fightStartAfterSpawnMs());
		assertEquals((17287 - 16675 - 584) * 600L, nex.fightStartAfterSpawnMs());
		assertEquals((14108 - 13524 - 556) * 600L, nex.fightStartAfterSpawnMs());
		assertEquals((14816 - 14238 - 550) * 600L, nex.fightStartAfterSpawnMs());
		assertEquals(0, new VorkathBoss().fightStartAfterSpawnMs());
		assertTrue(nex.isFightStartOnSpawn());
	}

	@Test
	public void nexIsTrackedAsBeta()
	{
		assertSame(BossRegistry.standard().byId(NexBoss.ID).getClass(), NexBoss.class);
		assertTrue(nex.isBeta());
		assertTrue(nex.isLuckApproximate());
		assertEquals(NexBoss.RECLAIM_FEE, nex.getDeathFee());
		assertEquals(LootCategories.UNIQUES, nex.lootCategory(ItemID.NIHIL_HORN, 0));
		assertEquals(LootCategories.CONSUMABLES, nex.lootCategory(ItemID.SHARK, 0));
	}
}
