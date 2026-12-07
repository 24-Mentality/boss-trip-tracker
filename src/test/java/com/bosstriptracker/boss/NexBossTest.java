package com.bosstriptracker.boss;

import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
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
	public void killsWithoutATeamSizeUseTheTypicalOne()
	{
		assertEquals(NexBoss.TEAM_UNIQUE_RATE / NexBoss.TYPICAL_TEAM_SIZE, nex.anyUniqueChance(KillContext.DEFAULT), 1e-12);
		assertEquals(Integer.valueOf(NexBoss.TYPICAL_TEAM_SIZE), nex.pastKillContext(null, 2).getPartySize());
		assertNull(nex.pastKillContext(null, 2).getVariant());
		// A team size of 0 can't divide
		assertEquals(NexBoss.TEAM_UNIQUE_RATE, nex.anyUniqueChance(new KillContext(null, 0)), 1e-12);
	}

	@Test
	public void bigBonesMarkTheMvpsKills()
	{
		Kill mvp = new Kill();
		mvp.getLoot().add(new ItemEntry(ItemID.BIG_BONES, 1, 200));
		mvp.getLoot().add(new ItemEntry(ItemID.BLOODRUNE, 300, 300));
		Kill other = new Kill();
		other.getLoot().add(new ItemEntry(ItemID.BLOODRUNE, 280, 300));
		assertTrue(NexBoss.isMvp(mvp));
		assertFalse(NexBoss.isMvp(other));

		Trip trip = new Trip();
		trip.getKills().add(mvp);
		trip.getKills().add(other);
		trip.getKills().add(new Kill());
		assertEquals("1 / 3", nex.getProfitCell().valueOf(trip));
		assertEquals("MVP", nex.getProfitCell().getLabel());
	}

	@Test
	public void nexIsNotTrackedUntilAKillHasBeenLogged()
	{
		assertNull(BossRegistry.standard().byId(NexBoss.ID));
		assertNull(BossRegistry.standard().forRegion(NexBoss.PRISON_REGION_ID));
		assertEquals(LootCategories.UNIQUES, nex.lootCategory(ItemID.NIHIL_HORN, 0));
		assertEquals(LootCategories.CONSUMABLES, nex.lootCategory(ItemID.SHARK, 0));
	}
}
