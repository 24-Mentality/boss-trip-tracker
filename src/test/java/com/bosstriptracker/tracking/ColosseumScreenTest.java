package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

/**
 * The between-waves screen's texts as the diagnostic log of 2026-12-09 (run 2) wrote them.
 */
public class ColosseumScreenTest
{
	@Test
	public void afterAWave()
	{
		StakeReading reading = ColosseumScreen.parse(Arrays.asList("Wave 7 Completed!"),
			Arrays.asList("Last wave:", "Total:<br>503,031 GP", "160,793 GP", "Claim"), "36,105 GP");
		assertEquals(7, reading.getUnitsDone());
		assertEquals(503_031, reading.getAtStake());
		assertEquals(Long.valueOf(36_105), reading.getNextUnitValue());
	}

	@Test
	public void beforeWaveOne()
	{
		StakeReading reading = ColosseumScreen.parse(Arrays.asList("Fortis Colosseum"),
			Arrays.asList("Last wave:", "0 GP", "Claim", "Total:<br>0 GP"), "20,880 GP");
		assertEquals(0, reading.getUnitsDone());
		assertEquals(0, reading.getAtStake());
		assertEquals(Long.valueOf(20_880), reading.getNextUnitValue());
	}

	@Test
	public void partsNotFilledIn()
	{
		// No total yet: nothing read
		assertNull(ColosseumScreen.parse(Arrays.asList("Wave 2 Completed!"), Arrays.asList("Last wave:"), "17,520 GP"));
		StakeReading reading = ColosseumScreen.parse(Collections.emptyList(),
			Arrays.asList("Total:<br>59,066 GP"), null);
		assertEquals(-1, reading.getUnitsDone());
		assertEquals(59_066, reading.getAtStake());
		assertNull(reading.getNextUnitValue());
	}
}
