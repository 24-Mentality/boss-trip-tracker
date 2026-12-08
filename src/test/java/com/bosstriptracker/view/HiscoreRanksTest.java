package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.UnaryOperator;
import org.junit.Test;

/**
 * The account's own hiscore ranks as a tracking site reports them, and the two highlights made of them.
 */
public class HiscoreRanksTest
{
	private static final UnaryOperator<String> NAMES = HiscoreRanks.namer(Arrays.asList("Maggot King", "Phosani's Nightmare",
		"The Whisperer", "Theatre of Blood: Hard Mode", "Kree'arra"));

	@Test
	public void theSitesNamesAreTheGamesWhereTheyMatch()
	{
		assertEquals("Maggot King", NAMES.apply("maggot_king"));
		assertEquals("Phosani's Nightmare", NAMES.apply("phosanis_nightmare"));
		assertEquals("The Whisperer", NAMES.apply("the_whisperer"));
		assertEquals("Theatre of Blood: Hard Mode", NAMES.apply("theatre_of_blood_hard_mode"));
		assertEquals("Kree'arra", NAMES.apply("kreearra"));
		// One nobody listed is spelled out from the site's own
		assertEquals("Tombs of Amascut Expert", NAMES.apply("tombs_of_amascut_expert"));
		assertEquals("The Fractured Archive", NAMES.apply("the_fractured_archive"));
		assertEquals("Vorkath", NAMES.apply("vorkath"));
	}

	@Test
	public void placesClimbedNeedARankAtBothEnds()
	{
		assertEquals(296, new HiscoreRanks.Boss("maggot_king", 1_043, 1_204, 30, 1_500).ranksGained());
		// Fell back, wasn't ranked at the start, isn't ranked now
		assertEquals(0, new HiscoreRanks.Boss("vorkath", 4_342, 80_000, 2, 79_000).ranksGained());
		assertEquals(0, new HiscoreRanks.Boss("nex", 60, 150_000, 60, -1).ranksGained());
		assertEquals(0, new HiscoreRanks.Boss("zulrah", -1, -1, 0, -1).ranksGained());
	}

	@Test
	public void aPeriodsHighlightsAreTheBestRankAtABossKilledInItAndTheMostPlacesClimbed()
	{
		HiscoreRanks ranks = new HiscoreRanks(Arrays.asList(
			new HiscoreRanks.Boss("maggot_king", 1_043, 1_204, 30, 1_500),
			// Ranked higher, but not killed in the period
			new HiscoreRanks.Boss("kreearra", 57, 900, 0, 880),
			new HiscoreRanks.Boss("phosanis_nightmare", 196, 30_000, 60, 41_000),
			new HiscoreRanks.Boss("zulrah", -1, -1, 0, -1)));
		List<Wrapped.Fact> facts = ranks.facts(NAMES);
		assertEquals(2, facts.size());
		Wrapped.Fact climbed = facts.get(0);
		assertEquals(WrappedSection.RANK_GAINED, climbed.getSection());
		assertEquals("Phosani's Nightmare", climbed.getName());
		assertEquals(11_000, climbed.getAmount());
		assertEquals(30_000, climbed.getOther());
		Wrapped.Fact best = facts.get(1);
		assertEquals(WrappedSection.BEST_RANK, best.getSection());
		assertEquals("Maggot King", best.getName());
		assertEquals(1_204, best.getAmount());
		assertEquals(1_043, best.getOther());
		// All-time, the best rank is the best of all
		assertEquals("kreearra", ranks.best().getMetric());
	}

	@Test
	public void nothingRankedSaysNothing()
	{
		HiscoreRanks none = new HiscoreRanks(Collections.singletonList(new HiscoreRanks.Boss("zulrah", -1, -1, 0, -1)));
		assertTrue(none.facts(NAMES).isEmpty());
		assertNull(none.best());
	}
}
