package com.bosstriptracker.model;

import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.function.*;
import java.util.regex.*;
import java.util.stream.*;
import lombok.*;

/**
 * What the file names in a player's RuneLite screenshots folder say happened and when, and the Loot Logger plugin's
 * files of every kill (if the player uses it), for the Wrapped cards of players with few tracked trips. Only names are
 * read of the screenshots, never the pictures. Kept beside the history, not in it, as screenshots-&lt;accountHash&gt;.json
 * (its own version), and read again from scratch each time the player picks the folder.
 */
@Data
public class ScreenshotLog {
	public static final int VERSION = 7;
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
	private static final Pattern DROP = Pattern.compile("Valuable drop (?:([\\d,]+) x )?(.+) \\(([\\d,]+) coins\\)");
	private static final DateTimeFormatter LOGGED = DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.ENGLISH)
		.withResolverStyle(ResolverStyle.STRICT);
	private static final Pattern DATE = Pattern.compile("([a-zA-Z]{3} [0-9]{1,2}, [0-9]{4})\\b");
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("h:mm:ss a", Locale.ENGLISH);
	@Value
	private static class Reading {
		LocalDateTime time;
		int kc;
		long[] event; // null for a screenshot
	}

	private transient Map<String, List<Reading>> counters = new HashMap<>();
	private Set<String> resets = new HashSet<>();
	private transient Set<String> seen = new HashSet<>();

	private int version = VERSION;
	private long readAt;
	/**
	 * Boss kill screenshots by the boss's name as the game gives it, then by day: {kills, lowest KC, highest KC}.
	 */
	private Map<String, Map<String, int[]>> kills = new TreeMap<>();
	private Map<String, List<Long>> shotTimes = new HashMap<>();
	/**
	 * New Collection Log slots, in the order read; sorted by when after {@link #finish}.
	 */
	private List<Slot> slots = new ArrayList<>();
	/**
	 * The boss kill screenshots by time, only while reading (to give each slot the kill it came from).
	 */
	private transient NavigableMap<Long, Slot> killShots = new TreeMap<>();
	/**
	 * Valuable drop screenshots: the item, how many, the day and the boss of the kill just before it.
	 */
	private List<Slot> drops = new ArrayList<>();
	/**
	 * The Loot Logger's kills by its NPC or event name, then by month ("2026-07").
	 */
	private Map<String, Map<String, Loot>> loot = new TreeMap<>();
	private Map<String, Integer> tasks = new TreeMap<>();
	private Map<String, Integer> pets = new TreeMap<>();

	/**
	 * A new Collection Log slot, or while reading a boss kill: the day, and the boss and KC of the kill just before it
	 * (null if there was none).
	 */
	@Data
	@NoArgsConstructor
	@AllArgsConstructor
	public static class Slot {
		String item, day, boss;
		Integer kc;
		int count;
		long value, time;
	}

	/** A month's total for one item, with the first drop's date and KC for the card. */
	@Value
	public static class Amount {
		long quantity, value;
		String day;
		Integer kc;

		Amount plus(Amount other) {
			Amount first = day.compareTo(other.day) <= 0 ? this : other;
			return new Amount(quantity + other.quantity, value + other.value, first.day, first.kc);
		}
	}

	@Getter
	public static class Loot {
		private int kills;
		private final Range kc = new Range();
		private final Map<Integer, Amount> items = new HashMap<>();
		// Local clock seconds, kill increment, then item/quantity pairs. Retain only the
		// evidence needed to measure overlap when the live Loot Tracker cutoff changes.
		private final List<long[]> events = new ArrayList<>();
		private final transient Map<Integer, Long> outside = new HashMap<>();

		public void addKills(int count) {
			kills += count;
		}

		public void add(int id, Amount amount) {
			items.merge(id, amount, Amount::plus);
		}

		public void include(Loot other, IntUnaryOperator canonical, LongPredicate beyond) {
			kills += other.kills;
			other.items.forEach((id, amount) -> add(canonical.applyAsInt(id), amount));
			if (beyond != null) {
				for (var event : other.events) {
					if (beyond.test(event[0])) {
						outside.merge(0, event[1], Long::sum);
						for (int i = 2; i < event.length; i += 2) {
							outside.merge(canonical.applyAsInt((int) event[i]), event[i + 1], Long::sum);
						}
					}
				}
			}
		}
	}

	public static class LoggedKill {
		String name, date;
		int killCount;
		List<LoggedItem> drops;
	}

	private static class LoggedItem {
		int id;
		long quantity, price;
	}

	/** Loot Logger holds every NPC's loot. Keep a boss's only: one with a Boss Kills screenshot, or that the caller knows. */
	public void addLoot(LoggedKill kill, Predicate<String> boss) {
		if (kill != null && kill.name != null && (kills.containsKey(kill.name) || boss.test(kill.name))) {
			addLoot(kill);
		}
	}

	public void addLoot(LoggedKill kill) {
		if (kill == null || kill.name == null || kill.date == null || kill.drops == null
			|| kill.drops.stream().anyMatch(item -> item == null || item.id <= 0 || item.quantity <= 0)) {
			return;
		}
		Matcher date = DATE.matcher(kill.date);
		if (!date.lookingAt()) {
			return;
		}
		LocalDate day = LocalDate.parse(date.group(1), LOGGED);
		// A bonus can be logged separately, even in the same second. Keep its items but count the KC once.
		String key = "loot|" + kill.name + "|" + kill.killCount;
		if (!seen.add(key + "|" + kill.date + "|" + kill.drops.stream()
			.map(i -> i.id + ":" + i.quantity).collect(Collectors.joining(",")))) {
			return;
		}
		Loot logged = loot.computeIfAbsent(kill.name, k -> new TreeMap<>())
			.computeIfAbsent(YearMonth.from(day).toString(), k -> new Loot());
		var event = new long[2 + 2 * kill.drops.size()];
		logged.events.add(event);
		var time = day.atStartOfDay();
		try {
			time = day.atTime(LocalTime.parse(kill.date.substring(date.end()).replace('\u202f', ' ').replaceFirst("^,? *", ""), CLOCK));
			event[0] = time.toEpochSecond(ZoneOffset.UTC);
		}
		catch (DateTimeException ignored) {
			// Negative timestamps denote date-only rewards. Never invent a time on a boundary day.
			event[0] = -day.atStartOfDay().toEpochSecond(ZoneOffset.UTC);
		}
		if (kill.killCount <= 0 || seen.add(key + "|" + time)) {
			if (kill.killCount > 0) {
				counters.computeIfAbsent(kill.name, k -> new ArrayList<>()).add(new Reading(time, kill.killCount, event));
			}
			event[1] = 1;
			logged.kills++;
			logged.kc.include(kill.killCount, kill.killCount, day.toString(), day.toString());
		}
		int i = 2;
		for (var item : kill.drops) {
			event[i++] = item.id;
			event[i++] = item.quantity;
			logged.add(item.id, new Amount(item.quantity, item.quantity * Math.max(0, item.price), day.toString(),
				kill.killCount > 0 ? kill.killCount : null));
		}
	}

	// Walk the combined timeline in order. Consecutive readings of one KC
	// count once per source, but a later run may reuse any earlier KC.
	private void reconcile(String boss, List<Reading> readings) {
		readings.sort(Comparator.comparing(Reading::getTime).thenComparingInt(Reading::getKc));
		Reading previous = null;
		boolean pictured = false, logged = false;
		for (var r : readings) {
			if (previous == null || previous.kc != r.kc) {
				if (previous != null && previous.kc > r.kc) {
					reset(boss, previous.time, r.time);
				}
				pictured = logged = false;
			}
			if (r.event == null) {
				String day = r.time.toLocalDate().toString();
				if (pictured) {
					kills.get(boss).get(day)[0]--;
				}
				else {
					shotTimes.computeIfAbsent(boss + "|" + day, k -> new ArrayList<>()).add(r.time.toEpochSecond(ZoneOffset.UTC));
				}
				pictured = true;
			}
			else {
				if (logged) {
					r.event[1] = 0;
					loot.get(boss).get(YearMonth.from(r.time).toString()).kills--;
				}
				logged = true;
			}
			previous = r;
		}
	}

	private void reset(String boss, LocalDateTime a, LocalDateTime b) {
		if (a.getYear() == b.getYear()) {
			resets.add(boss + "|" + a.getYear());
			if (a.getMonth() == b.getMonth()) {
				resets.add(boss + "|" + YearMonth.from(a));
			}
		}
	}

	/** Keep separate counters for each game mode until after measuring the span. */
	public static class Range {
		public int low, high;
		public transient int pictured, logged;
		private String first, last;

		void include(int from, int to, String start, String end) {
			if (from > 0 && (low == 0 || from < low)) {
				low = from;
				first = start;
			}
			if (to > high) {
				high = to;
				last = end;
			}
		}

		public int span() {
			return first == null || last == null || first.compareTo(last) > 0 ? 0 : high - low + 1;
		}
	}

	public boolean resetIn(String boss, String period) {
		return resets.contains(boss + "|" + period);
	}

	public Map<String, Map<String, Range>> ranges(boolean year) {
		Map<String, Map<String, Range>> result = new HashMap<>();
		BiFunction<String, String, Range> at = (boss, date) -> result.computeIfAbsent(boss, k -> new HashMap<>())
			.computeIfAbsent(date.substring(0, year ? 4 : 7), k -> new Range());
		kills.forEach((boss, days) -> days.forEach((day, k) -> {
			Range range = at.apply(boss, day);
			range.pictured += k[0];
			range.include(k[1], k[2], day, day);
		}));
		loot.forEach((boss, months) -> months.forEach((month, items) -> {
			Range range = at.apply(boss, month);
			range.logged += items.kills;
			range.include(items.kc.low, items.kc.high, items.kc.first, items.kc.last);
		}));
		result.forEach((boss, periods) -> periods.forEach((period, range) -> {
			if (resetIn(boss, period)) {
				range.low = range.high = 0;
				range.first = null;
			}
		}));
		return result;
	}

	/**
	 * Takes in one screenshot by the name of its folder and its own name; anything else is left out. "Death &lt;name&gt;"
	 * and the like, which name other players, are never read.
	 */
	public void add(String folder, String file) {
		try {
			readName(folder, file);
		}
		catch (DateTimeException | NumberFormatException ignored) {
			// A malformed file name should not prevent importing the rest of the folder.
		}
	}

	private void readName(String folder, String file) {
		Matcher name = NAME.matcher(file);
		if (!name.matches()) {
			return;
		}
		String what = name.group(1);
		String day = name.group(2);
		LocalDateTime when = LocalDateTime.parse(day + "T" + name.group(3) + ":" + name.group(4) + ":" + name.group(5));
		long time = when.toEpochSecond(ZoneOffset.UTC);
		Matcher m;
		if (folder.equals("Boss Kills") && (m = KILL.matcher(what)).matches()) {
			int kc = Integer.parseInt(m.group(2).replace(",", ""));
			String boss = m.group(1).trim();
			if (!seen.add(boss + "|" + kc + "|" + when)) {
				return;
			}
			counters.computeIfAbsent(boss, k -> new ArrayList<>()).add(new Reading(when, kc, null));
			kills.computeIfAbsent(boss, k -> new TreeMap<>())
				.merge(day, new int[]{1, kc, kc}, (a, b) -> new int[]{a[0] + 1, Math.min(a[1], kc), Math.max(a[2], kc)});
			killShots.putIfAbsent(time, new Slot(null, day, boss, kc, 1, 0, time));
		}
		else if (folder.equals("Collection Log") && (m = SLOT.matcher(what)).matches()) {
			slots.add(new Slot(m.group(1), day, null, null, 1, 0, time));
		}
		else if (folder.equals("Valuable Drops") && (m = DROP.matcher(what)).matches()) {
			int count = m.group(1) == null ? 1 : Integer.parseInt(m.group(1).replace(",", ""));
			if (count > 0) {
				drops.add(new Slot(m.group(2), day, null, null, count, Long.parseLong(m.group(3).replace(",", "")), time));
			}
		}
		else if (folder.equals("Combat Achievements") && what.startsWith("Combat task (")) {
			tasks.merge(day, 1, Integer::sum);
		}
		else if (folder.equals("Pets") && what.equals("Pet")) {
			pets.merge(day, 1, Integer::sum);
		}
	}

	/**
	 * Each boss's kills on the days asked for: {kills, lowest KC, highest KC}.
	 */
	public Map<String, int[]> killsIn(Predicate<LocalDate> days) {
		Map<String, int[]> in = new TreeMap<>();
		kills.forEach((boss, byDay) -> byDay.forEach((day, k) -> {
			if (days.test(LocalDate.parse(day))) {
				in.merge(boss, k.clone(), (a, b) -> new int[]{a[0] + b[0], Math.min(a[1], b[1]), Math.max(a[2], b[2])});
			}
		}));
		return in;
	}

	/**
	 * Once every name is in: puts the slots in time order, each slot and valuable drop with the boss kill screenshot
	 * just before it (and a slot with that kill's KC).
	 */
	public void finish() {
		slots.sort(Comparator.comparingLong(Slot::getTime));
		drops.sort(Comparator.comparingLong(Slot::getTime));
		slots.forEach(slot -> match(slot, KILL_BEFORE_SLOT_S));
		drops.forEach(drop -> match(drop, 30));
		killShots.clear();
		seen.clear();
		counters.forEach(this::reconcile);
		counters.clear();
	}

	private void match(Slot slot, long seconds) {
		Map.Entry<Long, Slot> kill = killShots.floorEntry(slot.time);
		if (kill != null && slot.time - kill.getKey() <= seconds) {
			slot.boss = kill.getValue().boss;
			slot.kc = kill.getValue().kc;
		}
	}

	public List<Slot> slotsIn(Predicate<LocalDate> days) {
		return in(slots, days);
	}

	public List<Slot> dropsIn(Predicate<LocalDate> days) {
		return in(drops, days);
	}

	private static List<Slot> in(List<Slot> list, Predicate<LocalDate> days) {
		return list.stream().filter(slot -> days.test(LocalDate.parse(slot.day))).collect(Collectors.toList());
	}

	public static int countIn(Map<String, Integer> byDay, Predicate<LocalDate> days) {
		return byDay.entrySet().stream().filter(e -> days.test(LocalDate.parse(e.getKey()))).mapToInt(Map.Entry::getValue).sum();
	}
}
