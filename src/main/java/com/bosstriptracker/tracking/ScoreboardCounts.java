package com.bosstriptracker.tracking;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.model.AllTimeCounts;
import com.bosstriptracker.model.CollectionLogSnapshot;
import com.bosstriptracker.model.Kill;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.runelite.client.util.Text;

/**
 * A boss's lobby scoreboard (the Doom of Mokhaiotl's: your completions of each level) as all-time kills by variant.
 * Its counts are saved with the boss's Collection Log page counts, with the time they were read, and stand in for
 * RuneLite's record and the page's single total, so each past kill is counted at its own level's rates.
 */
public final class ScoreboardCounts
{
	/**
	 * The label the scoreboard's read time is saved under, in epoch seconds.
	 */
	public static final String READ_AT = "Scoreboard read at";

	private ScoreboardCounts()
	{
	}

	/**
	 * The number a scoreboard component shows: "1,234", "<col=ffffff>1,234</col>" or "0"; null for anything else (a
	 * time, "-", or nothing).
	 */
	public static Integer parse(String text)
	{
		if (text == null)
		{
			return null;
		}
		String plain = Text.removeTags(text).replace(",", "").trim();
		if (plain.isEmpty() || plain.length() > 9 || !plain.chars().allMatch(Character::isDigit))
		{
			return null;
		}
		return Integer.parseInt(plain);
	}

	/**
	 * The saved counts with a new scoreboard reading in place of the last one. The page's own counts are kept.
	 *
	 * @param saved    the counts saved so far (the page's and an earlier scoreboard's), or null
	 * @param read     the scoreboard's counts by label
	 * @param readAtMs when they were read
	 */
	public static Map<String, Integer> withReading(Map<String, Integer> saved, Map<String, Integer> read, long readAtMs)
	{
		Map<String, Integer> counts = new LinkedHashMap<>(saved == null ? Collections.emptyMap() : saved);
		counts.putAll(read);
		counts.put(READ_AT, (int) (readAtMs / 1000));
		return counts;
	}

	/**
	 * Whether a reading differs from what's saved (the read time aside).
	 */
	public static boolean changes(Map<String, Integer> saved, Map<String, Integer> read)
	{
		for (Map.Entry<String, Integer> e : read.entrySet())
		{
			if (saved == null || !e.getValue().equals(saved.get(e.getKey())))
			{
				return true;
			}
		}
		return false;
	}

	/**
	 * The scoreboard's labels from earlier counts, to keep when the Collection Log page is read again.
	 */
	public static Map<String, Integer> kept(BossDefinition boss, Map<String, Integer> saved)
	{
		Map<String, Integer> kept = new LinkedHashMap<>();
		if (saved == null)
		{
			return kept;
		}
		for (String label : boss.getScoreboardCounts().keySet())
		{
			if (saved.containsKey(label))
			{
				kept.put(label, saved.get(label));
			}
		}
		if (!kept.isEmpty() && saved.containsKey(READ_AT))
		{
			kept.put(READ_AT, saved.get(READ_AT));
		}
		return kept;
	}

	/**
	 * All-time counts with the past kills by variant from the scoreboard, plus the tracked kills since it was read. The
	 * total stands in for the kill count. Unchanged when the scoreboard hasn't been read in full.
	 *
	 * @param counts  RuneLite's records with the page merged in, or null
	 * @param log     the boss's saved page and scoreboard counts, or null
	 * @param tracked every tracked kill of the boss
	 */
	public static AllTimeCounts apply(AllTimeCounts counts, BossDefinition boss, CollectionLogSnapshot log, List<Kill> tracked)
	{
		if (log == null || log.getCounts() == null)
		{
			return counts;
		}
		Integer readAtSeconds = log.getCounts().get(READ_AT);
		if (readAtSeconds == null)
		{
			return counts;
		}
		long readAt = readAtSeconds * 1000L;
		List<Kill> before = new ArrayList<>();
		List<Kill> since = new ArrayList<>();
		for (Kill kill : tracked)
		{
			if (boss.countsForLuck(kill))
			{
				(kill.getEndedAt() > readAt ? since : before).add(kill);
			}
		}
		Map<String, Integer> byVariant = boss.pastKillsByVariant(log.getCounts(), before);
		if (byVariant.isEmpty())
		{
			return counts;
		}
		Map<String, Integer> variants = new LinkedHashMap<>(byVariant);
		for (Kill kill : since)
		{
			// Counted at its own variant's rate when the boss has one for it
			String variant = kill.getVariant();
			if (variant != null && variant.equals(boss.pastKillContext(variant, 1).getVariant()))
			{
				variants.merge(variant, 1, Integer::sum);
			}
		}
		int total = variants.values().stream().mapToInt(Integer::intValue).sum();
		if (counts == null)
		{
			return new AllTimeCounts(total, total, 0, readAt, Collections.emptyMap(), Collections.unmodifiableMap(variants),
				log.getReadAt());
		}
		return new AllTimeCounts(total, total, counts.getFirstRecordedAt(), Math.max(counts.getLastRecordedAt(), readAt),
			counts.getDrops(), Collections.unmodifiableMap(variants), counts.getCollectionLogReadAt());
	}
}
