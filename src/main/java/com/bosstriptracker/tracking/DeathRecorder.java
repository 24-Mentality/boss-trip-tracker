package com.bosstriptracker.tracking;

import com.bosstriptracker.model.DeathRecap;
import com.bosstriptracker.model.DeathRecap.HitKind;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.runelite.api.HitsplatID;

/**
 * Keeps the last ticks of a trip, so that a death can be looked back on afterwards: hitpoints, prayer, the hits taken
 * and what was eaten. Nothing is shown while you fight; a recap is only made when you die.
 */
class DeathRecorder
{
	private final Deque<DeathRecap.Tick> ring = new ArrayDeque<>();
	/**
	 * The tick being filled: hits and food arrive before the tick's end.
	 */
	private DeathRecap.Tick current = new DeathRecap.Tick();

	/**
	 * A hitsplat on you.
	 *
	 * @param landing   the names of the NPCs whose projectiles aimed at you land in this tick
	 * @param targeting the names of the NPCs attacking or otherwise facing you
	 */
	void hit(int hitsplatType, int amount, Collection<String> landing, Collection<String> targeting)
	{
		HitKind kind = kind(hitsplatType);
		if (kind == null)
		{
			return;
		}
		if (current.getHits() == null)
		{
			current.setHits(new ArrayList<>());
		}
		current.getHits().add(new DeathRecap.Hit(Math.max(0, amount), kind, source(kind, landing, targeting)));
	}

	/**
	 * Food eaten or a potion drunk in this tick.
	 */
	void consumed(int itemId)
	{
		if (current.getConsumed() == null)
		{
			current.setConsumed(new ArrayList<>());
		}
		current.getConsumed().add(itemId);
	}

	/**
	 * The tick is over.
	 *
	 * @param prayers the prayers on, by name; null or empty for none
	 */
	void tick(int hitpoints, int prayer, List<String> prayers)
	{
		current.setHitpoints(Math.max(0, hitpoints));
		current.setPrayer(Math.max(0, prayer));
		current.setPrayers(prayers == null || prayers.isEmpty() ? null : new ArrayList<>(prayers));
		ring.addLast(current);
		while (ring.size() > DeathRecap.MAX_TICKS)
		{
			ring.removeFirst();
		}
		current = new DeathRecap.Tick();
	}

	/**
	 * You died in the tick that just ended: the ticks kept become its recap, and the next trip starts clean.
	 *
	 * @return the recap, or null when no tick was kept
	 */
	DeathRecap build(String bossId, String tripId, long diedAt, int maxHitpoints, int maxPrayer)
	{
		if (ring.isEmpty())
		{
			return null;
		}
		DeathRecap recap = new DeathRecap();
		recap.setBossId(bossId);
		recap.setTripId(tripId);
		recap.setDiedAt(diedAt);
		recap.setMaxHitpoints(maxHitpoints);
		recap.setMaxPrayer(maxPrayer);
		recap.setTicks(new ArrayList<>(ring));
		clear();
		return recap;
	}

	void clear()
	{
		ring.clear();
		current = new DeathRecap.Tick();
	}

	boolean isEmpty()
	{
		return ring.isEmpty() && current.getHits() == null && current.getConsumed() == null;
	}

	/**
	 * @return what a hitsplat on you is, or null for one that isn't about hitpoints (prayer drain and the like)
	 */
	static HitKind kind(int hitsplatType)
	{
		switch (hitsplatType)
		{
			case HitsplatID.BLOCK_ME:
			case HitsplatID.BLOCK_OTHER:
				return HitKind.BLOCK;
			case HitsplatID.DAMAGE_ME:
			case HitsplatID.DAMAGE_OTHER:
			case HitsplatID.DAMAGE_MAX_ME:
			case HitsplatID.DAMAGE_ME_CYAN:
			case HitsplatID.DAMAGE_OTHER_CYAN:
			case HitsplatID.DAMAGE_MAX_ME_CYAN:
			case HitsplatID.DAMAGE_ME_ORANGE:
			case HitsplatID.DAMAGE_OTHER_ORANGE:
			case HitsplatID.DAMAGE_MAX_ME_ORANGE:
			case HitsplatID.DAMAGE_ME_YELLOW:
			case HitsplatID.DAMAGE_OTHER_YELLOW:
			case HitsplatID.DAMAGE_MAX_ME_YELLOW:
			case HitsplatID.DAMAGE_ME_WHITE:
			case HitsplatID.DAMAGE_OTHER_WHITE:
			case HitsplatID.DAMAGE_MAX_ME_WHITE:
			case HitsplatID.DAMAGE_ME_POISE:
			case HitsplatID.DAMAGE_OTHER_POISE:
			case HitsplatID.DAMAGE_MAX_ME_POISE:
				return HitKind.DAMAGE;
			case HitsplatID.POISON:
				return HitKind.POISON;
			case HitsplatID.VENOM:
				return HitKind.VENOM;
			case HitsplatID.DISEASE:
				return HitKind.DISEASE;
			case HitsplatID.BURN:
				return HitKind.BURN;
			case HitsplatID.BLEED:
				return HitKind.BLEED;
			case HitsplatID.DOOM:
				return HitKind.DOOM;
			case HitsplatID.CORRUPTION:
				return HitKind.CORRUPTION;
			case HitsplatID.HEAL:
				return HitKind.HEAL;
			default:
				return null;
		}
	}

	/**
	 * Where a hit likely came from: nowhere to look when the hitsplat says it (poison, a burn); else the one NPC whose
	 * projectile lands on you this tick; else, with no projectile landing, the one NPC facing you; else unknown. Two
	 * candidates are never guessed between.
	 *
	 * @return the NPC's name, or null
	 */
	static String source(HitKind kind, Collection<String> landing, Collection<String> targeting)
	{
		if (kind.isOwnSource())
		{
			return null;
		}
		Set<String> projectiles = names(landing);
		if (!projectiles.isEmpty())
		{
			return projectiles.size() == 1 ? projectiles.iterator().next() : null;
		}
		Set<String> facing = names(targeting);
		return facing.size() == 1 ? facing.iterator().next() : null;
	}

	private static Set<String> names(Collection<String> names)
	{
		Set<String> distinct = new LinkedHashSet<>();
		if (names != null)
		{
			for (String name : names)
			{
				if (name != null && !name.isEmpty() && !"null".equals(name))
				{
					distinct.add(name);
				}
			}
		}
		return distinct;
	}
}
