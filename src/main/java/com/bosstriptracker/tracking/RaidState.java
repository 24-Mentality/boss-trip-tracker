package com.bosstriptracker.tracking;

import com.bosstriptracker.model.*;
import java.util.*;
import lombok.*;

/**
 * The raid in progress (Theatre of Blood, Fractured Archive): its mode, team size, your deaths and how it ended. No
 * client calls, so it can be tested.
 */
@Getter
class RaidState
{
	/**
	 * A death is reported twice (the actor death and the game message, some ticks apart).
	 */
	private static final int SAME_DEATH_TICKS = 20;

	/**
	 * Variant id of the mode, or null until a message names it.
	 */
	@Setter
	private String mode;
	/**
	 * Players in the team at the start: the most seen before the first room was cleared. Null if never seen.
	 */
	private Integer teamSize;
	@Setter
	private boolean completed;
	/**
	 * The game said the whole team died (the Fractured Archive's "You failed to survive").
	 */
	@Setter
	private boolean wiped;
	/**
	 * You gave the raid up (the Fractured Archive's abandon option).
	 */
	@Setter
	private boolean abandoned;
	/**
	 * The game's total time for the raid, from the message just before the completion count.
	 */
	@Setter
	private Long raidTimeMs;
	/**
	 * Purples broadcast before the completion was recorded.
	 */
	private final List<Integer> teamUniques = new ArrayList<>();
	private boolean firstRoomCleared;
	private boolean diedInCurrentRoom;
	private int lastDeathTick = -SAME_DEATH_TICKS - 1;

	/**
	 * A new raid.
	 *
	 * @param mode the mode from the entry message, if seen; null otherwise
	 */
	void start(String mode)
	{
		this.mode = mode;
		teamSize = null;
		completed = false;
		wiped = false;
		abandoned = false;
		raidTimeMs = null;
		teamUniques.clear();
		firstRoomCleared = false;
		diedInCurrentRoom = false;
		lastDeathTick = -SAME_DEATH_TICKS - 1;
	}

	/**
	 * @param players team members whose slot is set this tick
	 */
	void teamSeen(int players)
	{
		if (!firstRoomCleared && players > 0 && (teamSize == null || players > teamSize))
		{
			teamSize = players;
		}
	}

	void roomCleared()
	{
		firstRoomCleared = true;
		diedInCurrentRoom = false;
	}

	/**
	 * @return whether this is a new death, not the same one reported again
	 */
	boolean died(int tick)
	{
		if (tick - lastDeathTick <= SAME_DEATH_TICKS)
		{
			return false;
		}
		lastDeathTick = tick;
		diedInCurrentRoom = true;
		return true;
	}

	/**
	 * Whether a reward from the raid's chest shows the raid was completed although no completion message was
	 * recognised. A chest only has a reward after a completion, so only a raid the game ended another way can't be.
	 */
	boolean rewardCompletes()
	{
		return !completed && !wiped && !abandoned;
	}

	/**
	 * How the raid ended when you left it: completed; wiped when the game said so, or if you had died in the room you
	 * left from (the team is sent out once everyone has died); null for leaving any other way, abandoning included.
	 */
	TripEndReason endReason()
	{
		if (completed)
		{
			return TripEndReason.COMPLETED;
		}
		if (wiped)
		{
			return TripEndReason.WIPED;
		}
		if (abandoned)
		{
			// "You abandon the raid and leave the Fractured Archive." (2026-12-11): you walked out of it; before this
			// the region change that follows named it a teleport
			return TripEndReason.WALKED_OUT;
		}
		return diedInCurrentRoom ? TripEndReason.WIPED : null;
	}
}
