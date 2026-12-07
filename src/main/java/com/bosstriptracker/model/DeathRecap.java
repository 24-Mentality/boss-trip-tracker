package com.bosstriptracker.model;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/**
 * The last ticks before a death on a trip: your hitpoints and prayer, the hits you took and what you ate or drank.
 * Kept in its own file beside the history (never in it, and not exported). Sources are NPC names only: a player is
 * never named.
 */
@Data
public class DeathRecap
{
	public static final int CURRENT_VERSION = 1;
	/**
	 * The most ticks kept: 12 seconds.
	 */
	public static final int MAX_TICKS = 20;

	private int version = CURRENT_VERSION;
	private String bossId;
	private String tripId;
	/**
	 * When you died; the same time as the trip's {@link DeathRecord}.
	 */
	private long diedAt;
	/**
	 * Your Hitpoints and Prayer levels, for the graph's scale.
	 */
	private int maxHitpoints;
	private int maxPrayer;
	/**
	 * Oldest first; the last is the tick you died in.
	 */
	private List<Tick> ticks = new ArrayList<>();

	@Data
	public static class Tick
	{
		/**
		 * Hitpoints and prayer points at the end of the tick.
		 */
		private int hitpoints;
		private int prayer;
		/**
		 * The prayers on at the end of the tick, by RuneLite's names for them (PROTECT_FROM_MAGIC); null for none.
		 */
		private List<String> prayers;
		private List<Hit> hits;
		/**
		 * Item ids of what was eaten or drunk in the tick (a potion by its full-dose item); null for nothing.
		 */
		private List<Integer> consumed;
	}

	@Data
	public static class Hit
	{
		private int amount;
		private HitKind kind;
		/**
		 * The NPC it likely came from, by name; null when that isn't known or the kind says it all (poison).
		 */
		private String source;

		public Hit()
		{
		}

		public Hit(int amount, HitKind kind, String source)
		{
			this.amount = amount;
			this.kind = kind;
			this.source = source;
		}
	}

	/**
	 * What a hitsplat on you was. Saved by name: never rename one.
	 */
	public enum HitKind
	{
		DAMAGE,
		BLOCK,
		POISON,
		VENOM,
		DISEASE,
		BURN,
		BLEED,
		DOOM,
		CORRUPTION,
		HEAL;

		/**
		 * Damage whose hitsplat says where it came from, so no NPC is looked for.
		 */
		public boolean isOwnSource()
		{
			return this != DAMAGE && this != BLOCK;
		}

		public boolean isDamage()
		{
			return this != HEAL && this != BLOCK;
		}
	}
}
