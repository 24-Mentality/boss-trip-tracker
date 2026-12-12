package com.bosstriptracker.tracking;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.bosstriptracker.boss.BossRegistry;
import com.bosstriptracker.boss.DoomOfMokhaiotlBoss;
import com.bosstriptracker.boss.FortisColosseumBoss;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import org.junit.Test;

public class TripRulesTest
{
	private final BossRegistry registry = BossRegistry.standard();

	/**
	 * 2026-12-11: the client closed during wave 2 at the Colosseum; the next login was in the lobby with the gravestone
	 * fee paid, and the plugin had carried the lost run on into the next one.
	 */
	@Test
	public void aColosseumRunWithWavesDoneIsLostByALogout()
	{
		Trip run = new Trip();
		run.getKills().add(new Kill());
		assertTrue(TripRules.runLostOnLogout(registry.byId(FortisColosseumBoss.ID), run, true));
		// Walked out, nothing done yet, or a boss whose runs survive a logout
		assertFalse(TripRules.runLostOnLogout(registry.byId(FortisColosseumBoss.ID), run, false));
		assertFalse(TripRules.runLostOnLogout(registry.byId(FortisColosseumBoss.ID), new Trip(), true));
		assertFalse(TripRules.runLostOnLogout(registry.byId(DoomOfMokhaiotlBoss.ID), run, true));
		assertFalse(TripRules.runLostOnLogout(registry.byId(FortisColosseumBoss.ID), null, true));
	}
}
