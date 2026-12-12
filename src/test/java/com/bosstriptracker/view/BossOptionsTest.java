package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.boss.BossRegistry;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;

public class BossOptionsTest
{

	/**
	 * The bosses marked beta: built from logs and the wiki, not yet confirmed through a trip in game. A boss leaves
	 * this list when it has been (PROJECT_BRIEF.md, "Observed in-game").
	 */
	@Test
	public void bossesNotYetConfirmedInGameAreBeta()
	{
		List<String> beta = BossOptions.of(BossRegistry.standard().all(), boss -> false).stream()
			.filter(BossOption::isBeta)
			.map(BossOption::getName)
			.collect(Collectors.toList());
		assertEquals(List.of(), beta);
		assertFalse(BossOption.header("Bosses", false).isBeta());
	}

	@Test
	public void headersAreNotBosses()
	{
		BossOption header = BossOption.header("Raids", true);
		assertTrue(header.isHeader());
		assertTrue(header.isRaid());
		assertEquals("Raids", header.getName());
	}
}
