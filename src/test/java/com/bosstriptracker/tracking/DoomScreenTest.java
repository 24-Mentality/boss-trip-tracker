package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

/**
 * The Doom of Mokhaiotl's end-of-level screen, as the diagnostic log of 2026-12-09 shows it.
 */
public class DoomScreenTest
{
	@Test
	public void theLevelAndTheValueAtStake()
	{
		StakeReading reading = DoomScreen.parse(Arrays.asList("", "Level 8 Complete!"), "Value: 428,858 GP");
		assertEquals(8, reading.getUnitsDone());
		assertEquals(428_858, reading.getAtStake());
		assertNull(reading.getNextUnitValue());

		assertEquals(1, DoomScreen.parse(Collections.singletonList("Level 1 Complete!"), "Value: 20,000 GP").getUnitsDone());
	}

	@Test
	public void noValueIsNoReading()
	{
		assertNull(DoomScreen.parse(Collections.singletonList("Level 8 Complete!"), null));
		assertNull(DoomScreen.parse(Collections.singletonList("Level 8 Complete!"), "Earned Loot"));
		// A title not read: the tracker falls back to the delves counted
		assertEquals(-1, DoomScreen.parse(Collections.emptyList(), "Value: 0 GP").getUnitsDone());
	}
}
