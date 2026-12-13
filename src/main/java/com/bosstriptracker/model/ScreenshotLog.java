package com.bosstriptracker.model;

import java.time.*;
import java.util.*;
import java.util.function.*;
import java.util.regex.*;
import java.util.stream.*;
import lombok.*;

/**
 * What the file names in a player's RuneLite screenshots folder say happened and when, for the Wrapped cards of
 * players with few tracked trips. Only names are read, never the pictures. Kept beside the history, not in it, as
 * screenshots-&lt;accountHash&gt;.json (its own version), and read again from scratch each time the player picks the folder.
 */
@Data
public class ScreenshotLog
{
	public static final int VERSION = 2;
	/**
	 * RuneLite's Screenshot plugin ends every name with the computer's local date and time.
	 */
	private static final Pattern NAME = Pattern.compile("(.+) (\\d{4}-\\d{2}-\\d{2})_(\\d{2})-(\\d{2})-(\\d{2})\\.png");
	/**
	 * How long before a Collection Log screenshot the boss kill it came from can be (a raid's chest comes later).
	 */
	private static final long KILL_BEFORE_SLOT_S = 300;
	private static final Pattern KILL = Pattern.compile("(.+)\\((\\d[\\d,]*)\\)");
	private static final Pattern SLOT = Pattern.compile("Collection log \\((.+)\\)");

	private int version = VERSION;
	private long readAt;
	/**
	 * Boss kill screenshots by the boss's name as the game gives it, then by day: {kills, lowest KC, highest KC}.
	 */
	private Map<String, Map<String, int[]>> kills = new TreeMap<>();
	/**
	 * New Collection Log slots, in the order read; sorted by when after {@link #finish}.
	 */
	private List<Slot> slots = new ArrayList<>();
	/**
	 * The boss kill screenshots by time, only while reading (to give each slot the kill it came from).
	 */
	private transient List<Slot> killShots = new ArrayList<>();
	private Map<String, Integer> tasks = new TreeMap<>();
	private Map<String, Integer> pets = new TreeMap<>();

	/**
	 * A new Collection Log slot, or while reading a boss kill: the day, and the boss and KC of the kill just before it
	 * (null if there was none).
	 */
	@Data
	@NoArgsConstructor
	@AllArgsConstructor
	public static class Slot
	{
		String item;
		String day;
		String boss;
		Integer kc;
		transient long time;
	}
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
		long time = LocalDateTime.parse(day + "T" + name.group(3) + ":" + name.group(4) + ":" + name.group(5))
			.toEpochSecond(ZoneOffset.UTC);
		Matcher m;
		if (folder.equals("Boss Kills") && (m = KILL.matcher(what)).matches())
		{
			int kc = Integer.parseInt(m.group(2).replace(",", ""));
			kills.computeIfAbsent(m.group(1).trim(), k -> new TreeMap<>())
				.merge(day, new int[]{1, kc, kc}, (a, b) -> new int[]{a[0] + 1, Math.min(a[1], kc), Math.max(a[2], kc)});
			killShots.add(new Slot(null, day, m.group(1).trim(), kc, time));
		}
		else if (folder.equals("Collection Log") && (m = SLOT.matcher(what)).matches())
		{
			slots.add(new Slot(m.group(1), day, null, null, time));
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

	/**
	 * Once every name is in: puts the slots in time order, each with the boss kill screenshot just before it.
	 */
	public void finish()
	{
		slots.sort(Comparator.comparingLong(Slot::getTime));
		for (Slot slot : slots)
		{
			killShots.stream().filter(kill -> kill.time <= slot.time && slot.time - kill.time <= KILL_BEFORE_SLOT_S)
				.max(Comparator.comparingLong(Slot::getTime)).ifPresent(kill ->
				{
					slot.boss = kill.boss;
					slot.kc = kill.kc;
				});
		}
		killShots.clear();
	}

	public List<Slot> slotsIn(Predicate<LocalDate> days)
	{
		return slots.stream().filter(slot -> days.test(LocalDate.parse(slot.day))).collect(Collectors.toList());
	}

	public static int countIn(Map<String, Integer> byDay, Predicate<LocalDate> days)
	{
		return byDay.entrySet().stream().filter(e -> days.test(LocalDate.parse(e.getKey()))).mapToInt(Map.Entry::getValue).sum();
	}
}
