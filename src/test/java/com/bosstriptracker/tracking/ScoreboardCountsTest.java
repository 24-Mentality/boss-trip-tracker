package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.BossRegistry;
import com.bosstriptracker.boss.DoomOfMokhaiotlBoss;
import com.bosstriptracker.boss.FortisColosseumBoss;
import com.bosstriptracker.boss.KillContext;
import com.bosstriptracker.boss.MaggotKingBoss;
import com.bosstriptracker.model.AllTimeCounts;
import com.bosstriptracker.model.CollectionLogSnapshot;
import com.bosstriptracker.model.Kill;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;

public class ScoreboardCountsTest
{
	private static final String LABEL = DoomOfMokhaiotlBoss.SCOREBOARD_LABEL;
	private final BossRegistry registry = BossRegistry.standard();
	private final BossDefinition doom = registry.byId(DoomOfMokhaiotlBoss.ID);

	@Test
	public void readsTheNumbersTheBoardShows()
	{
		assertEquals(Integer.valueOf(1234), ScoreboardCounts.parse("1,234"));
		assertEquals(Integer.valueOf(57), ScoreboardCounts.parse("<col=ffffff>57</col>"));
		assertEquals(Integer.valueOf(0), ScoreboardCounts.parse(" 0 "));
		assertNull(ScoreboardCounts.parse("1:23.40"));
		assertNull(ScoreboardCounts.parse("-"));
		assertNull(ScoreboardCounts.parse(""));
		assertNull(ScoreboardCounts.parse(null));
	}

	@Test
	public void theDoomsBoardIsEveryLevelAndLevelsPastEight()
	{
		assertEquals(9, doom.getScoreboardCounts().size());
		assertTrue(doom.getScoreboardGroup() > 0);
		assertTrue(registry.byId(MaggotKingBoss.ID).getScoreboardCounts().isEmpty());
		assertEquals("level6", doom.pastKillContext("level6", 1).getVariant());
		assertEquals("deep", doom.pastKillContext("deep", 1).getVariant());
		assertEquals(DoomOfMokhaiotlBoss.PAST_RUN, doom.pastKillContext(null, 1).getVariant());
	}

	@Test
	public void pastDelvesAreEachLevelsCompletionsPlusTrackedOnesSinceTheRead()
	{
		CollectionLogSnapshot log = page(1446, board(300, 280, 250, 200, 150, 120, 90, 40, 16), 1_000_000);
		Kill before = kill("level3", 900_000_000L);
		Kill after = kill("deep", 1_100_000_000L);
		Kill afterLevel1 = kill("level1", 1_200_000_000L);
		AllTimeCounts record = new AllTimeCounts(1400, 1446, 5L, 950_000_000L, Collections.singletonMap(1, 2),
			Collections.emptyMap(), 700_000_000L);

		AllTimeCounts counts = ScoreboardCounts.apply(record, doom, log, Arrays.asList(before, after, afterLevel1));

		assertEquals(Integer.valueOf(301), counts.getVariantKillCounts().get("level1"));
		assertEquals(Integer.valueOf(250), counts.getVariantKillCounts().get("level3"));
		assertEquals(Integer.valueOf(17), counts.getVariantKillCounts().get("deep"));
		assertEquals(1446 + 2, counts.getLootKills());
		assertEquals(Integer.valueOf(1448), counts.getKillCount());
		assertEquals(Collections.singletonMap(1, 2), counts.getDrops());
		assertEquals(1_000_000_000L, counts.getLastRecordedAt());
		assertEquals(5L, counts.getFirstRecordedAt());
	}

	@Test
	public void deeperDelvesExpectMoreThanTheAverageRun()
	{
		double deep = doom.anyUniqueChance(doom.pastKillContext("deep", 1));
		double average = doom.anyUniqueChance(doom.pastKillContext(null, 1));
		assertTrue(deep > average);
		assertEquals(doom.anyUniqueChance(new KillContext("level4", null)),
			doom.anyUniqueChance(doom.pastKillContext("level4", 1)), 0);
	}

	@Test
	public void aBoardNotReadInFullChangesNothing()
	{
		Map<String, Integer> counts = new LinkedHashMap<>(board(1, 2, 3, 4, 5, 6, 7, 8, 9));
		counts.remove(LABEL + "deep");
		CollectionLogSnapshot log = page(1446, counts, 1_000_000);
		AllTimeCounts record = new AllTimeCounts(10, 10, 0, 0, Collections.emptyMap());
		assertSame(record, ScoreboardCounts.apply(record, doom, log, Collections.emptyList()));
		assertSame(record, ScoreboardCounts.apply(record, doom, null, Collections.emptyList()));

		CollectionLogSnapshot pageOnly = new CollectionLogSnapshot();
		pageOnly.getCounts().put("Total delves", 1446);
		assertSame(record, ScoreboardCounts.apply(record, doom, pageOnly, Collections.emptyList()));
	}

	@Test
	public void withoutAnyRecordTheBoardAloneIsTheCount()
	{
		CollectionLogSnapshot log = page(null, board(5, 4, 3, 2, 1, 0, 0, 0, 0), 2_000);
		AllTimeCounts counts = ScoreboardCounts.apply(null, doom, log, Collections.emptyList());
		assertEquals(15, counts.getLootKills());
		assertTrue(counts.getDrops().isEmpty());
	}

	@Test
	public void aNewReadingReplacesTheLastAndThePageKeepsIt()
	{
		Map<String, Integer> page = new LinkedHashMap<>();
		page.put("Total delves", 1446);
		Map<String, Integer> first = ScoreboardCounts.withReading(page, board(1, 1, 1, 1, 1, 1, 1, 1, 1), 5_000);
		assertEquals(Integer.valueOf(1446), first.get("Total delves"));
		assertEquals(Integer.valueOf(5), first.get(ScoreboardCounts.READ_AT));
		assertTrue(ScoreboardCounts.changes(first, board(1, 1, 1, 1, 1, 1, 1, 1, 2)));
		assertFalse(ScoreboardCounts.changes(first, board(1, 1, 1, 1, 1, 1, 1, 1, 1)));

		Map<String, Integer> kept = ScoreboardCounts.kept(doom, first);
		assertEquals(10, kept.size());
		assertFalse(kept.containsKey("Total delves"));
		assertTrue(ScoreboardCounts.kept(doom, page).isEmpty());
	}

	@Test
	public void theColosseumsWavesAreSharedOutLikeTheTrackedRuns()
	{
		BossDefinition colosseum = registry.byId(FortisColosseumBoss.ID);
		Map<String, Integer> counts = new LinkedHashMap<>();
		// The user's board of 2026-12-11: "Waves Completed" 1,039
		counts.put(FortisColosseumBoss.SCOREBOARD_WAVES, 1039);
		counts.put(ScoreboardCounts.READ_AT, 1_000_000);
		CollectionLogSnapshot log = new CollectionLogSnapshot();
		log.setCounts(counts);

		// Two runs tracked before the read, to waves 3 and 1; one wave tracked since
		AllTimeCounts shared = ScoreboardCounts.apply(null, colosseum, log, Arrays.asList(kill("wave1", 1L), kill("wave2", 2L),
			kill("wave3", 3L), kill("wave1", 4L), kill("wave4", 2_000_000_000L)));
		assertEquals(Integer.valueOf(519), shared.getVariantKillCounts().get("wave1"));
		assertEquals(Integer.valueOf(260), shared.getVariantKillCounts().get("wave2"));
		assertEquals(Integer.valueOf(260), shared.getVariantKillCounts().get("wave3"));
		assertEquals(Integer.valueOf(1), shared.getVariantKillCounts().get("wave4"));
		assertEquals(1040, shared.getLootKills());
		assertEquals("wave7", colosseum.pastKillContext("wave7", 1).getVariant());

		// None tracked: the full-run average
		AllTimeCounts average = ScoreboardCounts.apply(null, colosseum, log, Collections.emptyList());
		assertEquals(Collections.singletonMap(FortisColosseumBoss.PAST_RUN, 1039), average.getVariantKillCounts());
	}

	private static Map<String, Integer> board(int... levels)
	{
		Map<String, Integer> counts = new LinkedHashMap<>();
		for (int level = 1; level <= 8; level++)
		{
			counts.put(LABEL + "level" + level, levels[level - 1]);
		}
		counts.put(LABEL + "deep", levels[8]);
		return counts;
	}

	private static CollectionLogSnapshot page(Integer totalDelves, Map<String, Integer> board, long boardReadAtSeconds)
	{
		CollectionLogSnapshot log = new CollectionLogSnapshot();
		log.setReadAt(700_000_000L);
		Map<String, Integer> counts = new LinkedHashMap<>();
		if (totalDelves != null)
		{
			counts.put("Total delves", totalDelves);
		}
		log.setCounts(ScoreboardCounts.withReading(counts, board, boardReadAtSeconds * 1000));
		return log;
	}

	private static Kill kill(String variant, long endedAt)
	{
		Kill kill = new Kill();
		kill.setVariant(variant);
		kill.setEndedAt(endedAt);
		return kill;
	}
}
