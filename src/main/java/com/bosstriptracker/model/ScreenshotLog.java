package com.bosstriptracker.model;

import java.time.*;
import java.util.*;
import java.util.function.*;
import java.util.regex.*;
import lombok.*;

/**
 * What the file names in a player's RuneLite screenshots folder say happened and when, for the Wrapped cards of
 * players with few tracked trips. Only names are read, never the pictures. Kept beside the history, not in it, as
 * screenshots-&lt;accountHash&gt;.json (its own version), and read again from scratch each time the player picks the folder.
 */
@Data
public class ScreenshotLog
{
	public static final int VERSION = 1;
	/**
	 * RuneLite's Screenshot plugin ends every name with the computer's local date and time.
	 */
	private static final Pattern NAME = Pattern.compile("(.+) (\\d{4}-\\d{2}-\\d{2})_\\d{2}-\\d{2}-\\d{2}\\.png");
	private static final Pattern KILL = Pattern.compile("(.+)\\((\\d[\\d,]*)\\)");
	private static final Pattern SLOT = Pattern.compile("Collection log \\((.+)\\)");

	private int version = VERSION;
	private long readAt;
	/**
	 * Boss kill screenshots by the boss's name as the game gives it, then by day: {kills, lowest KC, highest KC}.
	 */
	private Map<String, Map<String, int[]>> kills = new TreeMap<>();
	/**
	 * New Collection Log slots by day: the items' names.
	 */
	private Map<String, List<String>> slots = new TreeMap<>();
	private Map<String, Integer> tasks = new TreeMap<>();
	private Map<String, Integer> pets = new TreeMap<>();

	/**
	 * Takes in one screenshot by the name of its folder and its own name; anything else is left out. "Death &lt;name&gt;"
	 * and the like, which name other players, are never read.
	 */
	public void add(String folder, String file)
	{
		Matcher name = NAME.matcher(file);
		if (!name.matches())
		{
			return;
		}
		String what = name.group(1);
		String day = name.group(2);
		Matcher m;
		if (folder.equals("Boss Kills") && (m = KILL.matcher(what)).matches())
		{
			int kc = Integer.parseInt(m.group(2).replace(",", ""));
			kills.computeIfAbsent(m.group(1).trim(), k -> new TreeMap<>())
				.merge(day, new int[]{1, kc, kc}, (a, b) -> new int[]{a[0] + 1, Math.min(a[1], kc), Math.max(a[2], kc)});
		}
		else if (folder.equals("Collection Log") && (m = SLOT.matcher(what)).matches())
		{
			slots.computeIfAbsent(day, k -> new ArrayList<>()).add(m.group(1));
		}
		else if (folder.equals("Combat Achievements") && what.startsWith("Combat task ("))
		{
			tasks.merge(day, 1, Integer::sum);
		}
		else if (folder.equals("Pets") && what.equals("Pet"))
		{
			pets.merge(day, 1, Integer::sum);
		}
	}

	/**
	 * Each boss's kills on the days asked for: {kills, lowest KC, highest KC}.
	 */
	public Map<String, int[]> killsIn(Predicate<LocalDate> days)
	{
		Map<String, int[]> in = new TreeMap<>();
		kills.forEach((boss, byDay) -> byDay.forEach((day, k) ->
		{
			if (days.test(LocalDate.parse(day)))
			{
				in.merge(boss, k.clone(), (a, b) -> new int[]{a[0] + b[0], Math.min(a[1], b[1]), Math.max(a[2], b[2])});
			}
		}));
		return in;
	}

	public List<String> slotsIn(Predicate<LocalDate> days)
	{
		List<String> in = new ArrayList<>();
		slots.forEach((day, items) ->
		{
			if (days.test(LocalDate.parse(day)))
			{
				in.addAll(items);
			}
		});
		return in;
	}

	public static int countIn(Map<String, Integer> byDay, Predicate<LocalDate> days)
	{
		return byDay.entrySet().stream().filter(e -> days.test(LocalDate.parse(e.getKey()))).mapToInt(Map.Entry::getValue).sum();
	}
}
