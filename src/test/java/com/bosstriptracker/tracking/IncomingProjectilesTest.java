package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * Synthetic: no diagnostic log holds projectiles aimed at the player yet (the recorder's HITME lines will).
 */
public class IncomingProjectilesTest
{
	private final IncomingProjectiles<Object> incoming = new IncomingProjectiles<>();
	private final Map<Object, Integer> left = new HashMap<>();

	private Object flying(int cyclesLeft)
	{
		Object projectile = new Object();
		left.put(projectile, cyclesLeft);
		return projectile;
	}

	private List<Object> endOfTick(Object... flying)
	{
		List<Object> landing = incoming.endOfTick(Arrays.asList(flying), left::get);
		for (Object projectile : flying)
		{
			left.merge(projectile, -IncomingProjectiles.CYCLES_A_TICK, Integer::sum);
		}
		return landing;
	}

	@Test
	public void aProjectileLandingWithinTheTickToComeIsOffered()
	{
		Object near = flying(30);
		Object far = flying(60);
		assertEquals(Collections.singletonList(near), endOfTick(near, far));
	}

	@Test
	public void aFewCyclesOfDriftStillCount()
	{
		Object drifting = flying(IncomingProjectiles.CYCLES_A_TICK + IncomingProjectiles.LEEWAY);
		Object next = flying(IncomingProjectiles.CYCLES_A_TICK + IncomingProjectiles.LEEWAY + 1);
		assertEquals(Collections.singletonList(drifting), endOfTick(drifting, next));
	}

	@Test
	public void oneAHitWasPutDownToIsNeverOfferedAgain()
	{
		Object projectile = flying(33);
		assertEquals(Collections.singletonList(projectile), endOfTick(projectile));
		incoming.hitLanded();
		// Still in the client's list a few cycles past its tick
		assertTrue(endOfTick(projectile).isEmpty());
		assertTrue(endOfTick(projectile).isEmpty());
	}

	@Test
	public void oneNothingLandedForIsOfferedAgainWhileItFlies()
	{
		Object projectile = flying(34);
		assertEquals(Collections.singletonList(projectile), endOfTick(projectile));
		// No hit in that tick: it lands in the next
		assertEquals(Collections.singletonList(projectile), endOfTick(projectile));
		incoming.hitLanded();
		assertTrue(endOfTick(projectile).isEmpty());
	}

	@Test
	public void aHitOnlyUsesUpWhatWasOfferedForItsTick()
	{
		Object first = flying(20);
		Object second = flying(50);
		assertEquals(Collections.singletonList(first), endOfTick(first, second));
		incoming.hitLanded();
		assertEquals(Collections.singletonList(second), endOfTick(first, second));
	}

	@Test
	public void theSameProjectileListedTwiceIsOfferedOnce()
	{
		Object projectile = flying(10);
		assertEquals(Collections.singletonList(projectile), endOfTick(projectile, projectile));
	}

	@Test
	public void clearingForgetsWhatWasSpent()
	{
		Object projectile = flying(10);
		endOfTick(projectile);
		incoming.hitLanded();
		incoming.clear();
		left.put(projectile, 10);
		assertEquals(Collections.singletonList(projectile), endOfTick(projectile));
	}
}
