package com.bosstriptracker.pricing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.runelite.client.game.ItemEquipmentStats;
import net.runelite.client.game.ItemStats;
import org.junit.Test;

/**
 * Item stats arrive after the plugin starts: an item asked about before they have loaded mustn't be taken as not
 * equipable, or not a melee weapon, for the rest of the session.
 */
public class PriceServiceStatsTest
{
	private static final int SCYTHE = 22325;

	private static ItemStats weapon(int slash, int range, int magic)
	{
		return new ItemStats(true, 3, 0, ItemEquipmentStats.builder().aslash(slash).arange(range).amagic(magic).build());
	}

	@Test
	public void anAnswerWithoutStatsIsFalseAndAskedAgain()
	{
		Map<Integer, Boolean> cache = new HashMap<>();
		AtomicInteger asked = new AtomicInteger();
		ItemStats[] loaded = {null};
		// Before the stats load
		assertFalse(PriceService.cachedWhenKnown(cache, SCYTHE, id ->
		{
			asked.incrementAndGet();
			return PriceService.equipable(loaded[0]);
		}));
		assertTrue(cache.isEmpty());
		// Once they have, the real answer, kept
		loaded[0] = weapon(110, 0, -6);
		assertTrue(PriceService.cachedWhenKnown(cache, SCYTHE, id ->
		{
			asked.incrementAndGet();
			return PriceService.equipable(loaded[0]);
		}));
		assertTrue(PriceService.cachedWhenKnown(cache, SCYTHE, id ->
		{
			asked.incrementAndGet();
			return PriceService.equipable(loaded[0]);
		}));
		assertEquals(2, asked.get());
	}

	@Test
	public void meleeFromTheBestAttackBonus()
	{
		assertNull(PriceService.meleeWeapon(null));
		assertTrue(PriceService.meleeWeapon(weapon(110, 0, -6)));
		assertFalse(PriceService.meleeWeapon(weapon(0, 70, 0)));
		// Worn but with no equipment stats: not a weapon
		assertFalse(PriceService.meleeWeapon(new ItemStats(true, 1, 0, null)));
		assertNull(PriceService.equipable(null));
		assertFalse(PriceService.equipable(new ItemStats(false, 0, 0, null)));
	}
}
