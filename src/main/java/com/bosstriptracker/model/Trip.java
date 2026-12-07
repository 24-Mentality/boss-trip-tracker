package com.bosstriptracker.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Data;

@Data
public class Trip
{
	private String id;
	private long startedAt;
	/**
	 * Null while the trip is in progress (or paused by a logout within the grace period).
	 */
	private Long endedAt;
	private TripEndReason endReason;
	/**
	 * Time spent inside the lair, excluding the current segment.
	 */
	private long activeMs;
	/**
	 * Start of the current in-lair segment, or null when outside the lair.
	 */
	private Long segmentStartedAt;
	/**
	 * Last time the trip was known to be active; used to close trips left open by a client exit.
	 */
	private long lastActiveAt;
	private List<Kill> kills = new ArrayList<>();
	private List<ItemEntry> supplies = new ArrayList<>();
	/**
	 * Items dropped in the lair and not picked back up.
	 */
	private List<ItemEntry> dropped = new ArrayList<>();
	private List<DeathRecord> deaths = new ArrayList<>();
	// The fields below were added in schema 8. They stay null (and so out of the file) until they hold something,
	// so a trip from an older file is written back exactly as it was.
	/**
	 * Your own labels for the trip; null for none.
	 */
	private List<String> tags;
	/**
	 * Weapon item id (as worn) to the number of ticks in which your hits landed with it worn; null for trips from
	 * before this was recorded (the setup is then unknown).
	 */
	private Map<Integer, Integer> weaponHits;
	/**
	 * What was carried at the start that can be used up: food, runes and ammo by item id and count, potions by their
	 * full-dose item id and doses (as supply lines count them). Null for trips from before this was recorded.
	 */
	private Map<Integer, Long> carriedIn;
	/**
	 * The number of players the uniques are split between; null when the trip isn't split.
	 */
	private Integer splitSize;

	/**
	 * @return the tags, never null (and not to be changed: use {@link #setTags})
	 */
	public List<String> tags()
	{
		return tags == null ? Collections.emptyList() : tags;
	}

	public boolean isOpen()
	{
		return endedAt == null;
	}

	public long activeMsAt(long now)
	{
		return activeMs + (segmentStartedAt != null ? Math.max(0, now - segmentStartedAt) : 0);
	}

	/**
	 * A deep copy. Finished trips are never changed in place (the history is written from another thread), so a change
	 * to one is made to a copy that replaces it.
	 */
	public Trip copy()
	{
		Trip copy = new Trip();
		copy.id = id;
		copy.startedAt = startedAt;
		copy.endedAt = endedAt;
		copy.endReason = endReason;
		copy.activeMs = activeMs;
		copy.segmentStartedAt = segmentStartedAt;
		copy.lastActiveAt = lastActiveAt;
		for (Kill kill : kills)
		{
			copy.kills.add(kill.copy());
		}
		copy.supplies = Kill.copies(supplies);
		copy.dropped = Kill.copies(dropped);
		for (DeathRecord death : deaths)
		{
			copy.deaths.add(death.copy());
		}
		copy.tags = tags == null ? null : new ArrayList<>(tags);
		copy.weaponHits = weaponHits == null ? null : new LinkedHashMap<>(weaponHits);
		copy.carriedIn = carriedIn == null ? null : new LinkedHashMap<>(carriedIn);
		copy.splitSize = splitSize;
		return copy;
	}
}
