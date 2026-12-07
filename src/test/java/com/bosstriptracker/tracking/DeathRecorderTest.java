package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.model.DeathRecap;
import com.bosstriptracker.model.DeathRecap.HitKind;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.runelite.api.HitsplatID;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class DeathRecorderTest
{
	private static final List<String> NONE = Collections.emptyList();

	@Test
	public void theLastTwentyTicksAreKept()
	{
		DeathRecorder recorder = new DeathRecorder();
		for (int tick = 1; tick <= 30; tick++)
		{
			recorder.tick(100 - tick, 50, NONE);
		}
		DeathRecap recap = recorder.build("vorkath", "trip-1", 1_000L, 99, 77);
		assertEquals(DeathRecap.MAX_TICKS, recap.getTicks().size());
		// Ticks 11 to 30
		assertEquals(89, recap.getTicks().get(0).getHitpoints());
		assertEquals(70, recap.getTicks().get(19).getHitpoints());
		assertEquals("vorkath", recap.getBossId());
		assertEquals("trip-1", recap.getTripId());
		assertEquals(1_000L, recap.getDiedAt());
		assertEquals(99, recap.getMaxHitpoints());
		assertEquals(77, recap.getMaxPrayer());
		assertEquals(DeathRecap.CURRENT_VERSION, recap.getVersion());
		// The next trip starts clean
		assertTrue(recorder.isEmpty());
		assertNull(recorder.build("vorkath", "trip-2", 2_000L, 99, 77));
	}

	@Test
	public void hitsAndFoodBelongToTheTickTheyCameIn()
	{
		DeathRecorder recorder = new DeathRecorder();
		recorder.tick(80, 40, Arrays.asList("PROTECT_FROM_MAGIC", "RIGOUR"));
		recorder.hit(HitsplatID.DAMAGE_ME, 31, Arrays.asList("Vorkath"), NONE);
		recorder.consumed(ItemID.SHARK);
		recorder.tick(69, 39, Arrays.asList("PROTECT_FROM_MAGIC"));
		recorder.hit(HitsplatID.DAMAGE_MAX_ME, 69, NONE, Arrays.asList("Vorkath"));
		recorder.tick(0, 39, NONE);

		DeathRecap recap = recorder.build("vorkath", "t", 5L, 99, 77);
		assertEquals(3, recap.getTicks().size());
		DeathRecap.Tick first = recap.getTicks().get(0);
		assertNull(first.getHits());
		assertNull(first.getConsumed());
		assertEquals(Arrays.asList("PROTECT_FROM_MAGIC", "RIGOUR"), first.getPrayers());
		DeathRecap.Tick second = recap.getTicks().get(1);
		assertEquals(Arrays.asList(new DeathRecap.Hit(31, HitKind.DAMAGE, "Vorkath")), second.getHits());
		assertEquals(Arrays.asList(ItemID.SHARK), second.getConsumed());
		DeathRecap.Tick last = recap.getTicks().get(2);
		assertEquals(0, last.getHitpoints());
		assertEquals(Arrays.asList(new DeathRecap.Hit(69, HitKind.DAMAGE, "Vorkath")), last.getHits());
		// No prayers on is no list, so the file stays small
		assertNull(last.getPrayers());
	}

	/**
	 * The Doom of Mokhaiotl death of 2026-11-22 (supply-test-doom-death.log): a Shark was eaten in the tick of the
	 * death (3010), and the death event comes before that tick's inventory change. The log holds no hits on the
	 * player (the recorder didn't write them then), so only the order is taken from it.
	 */
	@Test
	public void foodEatenInTheTickOfTheDeathIsOnItsLastTick()
	{
		DeathRecorder recorder = new DeathRecorder();
		recorder.tick(41, 30, Arrays.asList("PROTECT_FROM_MAGIC"));
		// Tick 3010: the hit that kills, the death, then the inventory change, then the end of the tick
		recorder.hit(HitsplatID.DAMAGE_ME, 41, NONE, Arrays.asList("Doom of Mokhaiotl"));
		recorder.consumed(ItemID.SHARK);
		recorder.tick(0, 30, Arrays.asList("PROTECT_FROM_MAGIC"));
		DeathRecap recap = recorder.build("doom_of_mokhaiotl", "t", 1L, 99, 99);
		DeathRecap.Tick last = recap.getTicks().get(recap.getTicks().size() - 1);
		assertEquals(Arrays.asList(ItemID.SHARK), last.getConsumed());
		assertEquals("Doom of Mokhaiotl", last.getHits().get(0).getSource());
	}

	@Test
	public void whereAHitCameFrom()
	{
		// The hitsplat says it: nothing is looked for
		assertNull(DeathRecorder.source(HitKind.POISON, Arrays.asList("Vorkath"), Arrays.asList("Vorkath")));
		assertNull(DeathRecorder.source(HitKind.BURN, NONE, Arrays.asList("Vorkath")));
		// One NPC's projectile lands this tick, whoever else is attacking
		assertEquals("Demonic range larva", DeathRecorder.source(HitKind.DAMAGE, Arrays.asList("Demonic range larva"),
			Arrays.asList("Doom of Mokhaiotl", "Demonic melee larva")));
		// Two projectiles of the same NPC, or of two NPCs with one name, are one source
		assertEquals("Vorkath", DeathRecorder.source(HitKind.DAMAGE, Arrays.asList("Vorkath", "Vorkath"), NONE));
		// Projectiles from two different NPCs: not guessed, and not settled by who is attacking
		assertNull(DeathRecorder.source(HitKind.DAMAGE, Arrays.asList("Sotetseg", "Nylocas Hagios"), Arrays.asList("Sotetseg")));
		// No projectile: the only NPC attacking you
		assertEquals("Vardorvis", DeathRecorder.source(HitKind.DAMAGE, NONE, Arrays.asList("Vardorvis")));
		assertEquals("Vardorvis", DeathRecorder.source(HitKind.BLOCK, null, Arrays.asList("Vardorvis", "Vardorvis")));
		// Two attackers, or none: unknown
		assertNull(DeathRecorder.source(HitKind.DAMAGE, NONE, Arrays.asList("Nylocas Ischyros", "Nylocas Toxobolos")));
		assertNull(DeathRecorder.source(HitKind.DAMAGE, NONE, NONE));
		assertNull(DeathRecorder.source(HitKind.DAMAGE, null, null));
		// An NPC without a name is no source
		assertNull(DeathRecorder.source(HitKind.DAMAGE, Arrays.asList((String) null), Arrays.asList("", "null")));
	}

	@Test
	public void theKindsOfHitsplat()
	{
		assertEquals(HitKind.DAMAGE, DeathRecorder.kind(HitsplatID.DAMAGE_ME));
		assertEquals(HitKind.DAMAGE, DeathRecorder.kind(HitsplatID.DAMAGE_MAX_ME));
		assertEquals(HitKind.DAMAGE, DeathRecorder.kind(HitsplatID.DAMAGE_OTHER));
		assertEquals(HitKind.DAMAGE, DeathRecorder.kind(HitsplatID.DAMAGE_ME_CYAN));
		assertEquals(HitKind.BLOCK, DeathRecorder.kind(HitsplatID.BLOCK_ME));
		assertEquals(HitKind.POISON, DeathRecorder.kind(HitsplatID.POISON));
		assertEquals(HitKind.VENOM, DeathRecorder.kind(HitsplatID.VENOM));
		assertEquals(HitKind.BURN, DeathRecorder.kind(HitsplatID.BURN));
		assertEquals(HitKind.BLEED, DeathRecorder.kind(HitsplatID.BLEED));
		assertEquals(HitKind.DOOM, DeathRecorder.kind(HitsplatID.DOOM));
		assertEquals(HitKind.HEAL, DeathRecorder.kind(HitsplatID.HEAL));
		// Not about hitpoints: left out
		assertNull(DeathRecorder.kind(HitsplatID.PRAYER_DRAIN));
		assertNull(DeathRecorder.kind(HitsplatID.SANITY_DRAIN));

		DeathRecorder recorder = new DeathRecorder();
		recorder.hit(HitsplatID.PRAYER_DRAIN, 5, NONE, NONE);
		assertTrue(recorder.isEmpty());
		recorder.hit(HitsplatID.POISON, 6, NONE, Arrays.asList("Vorkath"));
		assertFalse(recorder.isEmpty());
		recorder.tick(10, 10, NONE);
		DeathRecap.Hit hit = recorder.build("b", "t", 1L, 99, 99).getTicks().get(0).getHits().get(0);
		assertEquals(new DeathRecap.Hit(6, HitKind.POISON, null), hit);
	}

	@Test
	public void clearingForgetsTheTrip()
	{
		DeathRecorder recorder = new DeathRecorder();
		recorder.hit(HitsplatID.DAMAGE_ME, 10, NONE, NONE);
		recorder.tick(50, 50, NONE);
		recorder.consumed(ItemID.SHARK);
		recorder.clear();
		assertTrue(recorder.isEmpty());
		recorder.tick(99, 99, NONE);
		DeathRecap recap = recorder.build("b", "t", 1L, 99, 99);
		assertEquals(1, recap.getTicks().size());
		assertNull(recap.getTicks().get(0).getConsumed());
	}
}
