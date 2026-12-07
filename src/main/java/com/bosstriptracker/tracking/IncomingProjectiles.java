package com.bosstriptracker.tracking;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * Which of the projectiles aimed at you are taken to land in the tick to come, for a death recap's "from" names. Read
 * at the end of each tick. A projectile a hit has been put down to is never offered again, so one that outlives its
 * tick by a few client cycles isn't blamed for the next tick's hit as well; one that nothing landed for is offered
 * again while it is still in flight.
 *
 * @param <T> the projectile (the client's own object; told apart by identity)
 */
class IncomingProjectiles<T>
{
	/**
	 * Client cycles (20 ms) in a game tick.
	 */
	static final int CYCLES_A_TICK = 30;
	/**
	 * Client cycles of leeway: the client's clock and the game's ticks drift by a few cycles.
	 */
	static final int LEEWAY = 6;

	private final Set<T> offered = Collections.newSetFromMap(new IdentityHashMap<>());
	private final Set<T> spent = Collections.newSetFromMap(new IdentityHashMap<>());

	/**
	 * The end of a tick.
	 *
	 * @param flying     the projectiles aimed at you still in flight
	 * @param cyclesLeft the client cycles until one lands; zero or less for one that just has
	 * @return those taken to land in the tick to come, in the order given
	 */
	List<T> endOfTick(Collection<T> flying, ToIntFunction<T> cyclesLeft)
	{
		Set<T> still = Collections.newSetFromMap(new IdentityHashMap<>());
		still.addAll(flying);
		spent.retainAll(still);
		offered.clear();
		List<T> landing = new ArrayList<>();
		for (T projectile : flying)
		{
			if (!spent.contains(projectile) && cyclesLeft.applyAsInt(projectile) <= CYCLES_A_TICK + LEEWAY
				&& offered.add(projectile))
			{
				landing.add(projectile);
			}
		}
		return landing;
	}

	/**
	 * A hit from outside (not poison and the like) landed on you this tick: the projectiles offered for it are done.
	 */
	void hitLanded()
	{
		spent.addAll(offered);
	}

	void clear()
	{
		offered.clear();
		spent.clear();
	}
}
