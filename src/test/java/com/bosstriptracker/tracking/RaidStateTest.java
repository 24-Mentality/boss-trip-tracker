package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.model.TripEndReason;
import org.junit.Test;

/**
 * The raid of 2026-09-29: a team of 4, a death at Bloat (reported at ticks 912 and 920), completed.
 */
public class RaidStateTest
{
	@Test
	public void deathInAClearedRoomIsNotAWipe()
	{
		RaidState raid = new RaidState();
		raid.start("normal");
		raid.teamSeen(4);
		raid.roomCleared();
		// Someone leaves later: the team size stays what it was at the start
		raid.teamSeen(3);
		assertTrue(raid.died(912));
		// The same death, reported again by the message
		assertFalse(raid.died(920));
		raid.roomCleared();
		raid.setCompleted(true);

		assertEquals(Integer.valueOf(4), raid.getTeamSize());
		assertEquals(TripEndReason.COMPLETED, raid.endReason());
	}

	@Test
	public void leavingAfterDyingInTheRoomIsAWipe()
	{
		RaidState raid = new RaidState();
		raid.start(null);
		raid.teamSeen(2);
		raid.roomCleared();
		assertTrue(raid.died(1_500));
		assertEquals(TripEndReason.WIPED, raid.endReason());

		// Teleporting out alive is neither
		raid.start("hard");
		assertNull(raid.endReason());
		assertNull(raid.getTeamSize());
		assertEquals("hard", raid.getMode());
		// A second death much later is a new one
		assertTrue(raid.died(100));
		assertTrue(raid.died(500));
	}

	/**
	 * The Fractured Archive says when the team has wiped, and lets you give the raid up.
	 */
	@Test
	public void theGamesOwnWipeAndAbandonMessagesDecide()
	{
		RaidState raid = new RaidState();
		raid.start(null);
		raid.teamSeen(5);
		raid.roomCleared();
		raid.roomCleared();
		// Died at Dreadnoth, respawned when the challenge was won, then the team fell at Xarth without you dying again
		assertTrue(raid.died(28_772));
		raid.roomCleared();
		assertNull(raid.endReason());
		raid.setWiped(true);
		assertEquals(TripEndReason.WIPED, raid.endReason());
		assertTrue(raid.isWiped());

		// Abandoning after a death in the room isn't a wipe: you walked out (2026-12-11, the abandon was saved as a teleport)
		raid.start(null);
		assertTrue(raid.died(100));
		raid.setAbandoned(true);
		assertEquals(TripEndReason.WALKED_OUT, raid.endReason());
		assertTrue(raid.isAbandoned());

		// The next raid starts clean
		raid.start(null);
		assertFalse(raid.isWiped());
		assertFalse(raid.isAbandoned());
		assertNull(raid.endReason());
	}

	/**
	 * A chest only has a reward after a completion, so a reward shows the raid was completed when no completion
	 * message was recognised (the Fractured Archive's has never been seen).
	 */
	@Test
	public void aRewardCompletesARaidWithNoEndingSeen()
	{
		RaidState raid = new RaidState();
		raid.start(null);
		raid.roomCleared();
		// Dying in the last room doesn't stop the team finishing it
		raid.died(2_000);
		assertTrue(raid.rewardCompletes());

		// Already recorded from its message: the reward is just its loot
		raid.setCompleted(true);
		assertFalse(raid.rewardCompletes());

		raid.start(null);
		raid.setWiped(true);
		assertFalse(raid.rewardCompletes());

		raid.start(null);
		raid.setAbandoned(true);
		assertFalse(raid.rewardCompletes());
	}
}
