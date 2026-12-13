package com.bosstriptracker.view;

import com.bosstriptracker.boss.*;
import com.bosstriptracker.model.*;
import java.time.*;
import java.time.temporal.*;
import java.util.*;
import lombok.*;

/**
 * The Home page: the account across every boss. Time, trips, profit and deaths come from the trips this plugin tracked
 * (finished ones); boss kills, all loot and the lists of bosses, drops and pets from what RuneLite's Chat Commands and
 * Loot Tracker have saved (the all-time card), which go back further and take in bosses this plugin doesn't track.
 */
@Value
@Builder
public class HomeView {
	public static final int RECENT_TRIPS = 5;

	/**
	 * The finished trips started in a stretch of days.
	 */
	@Value
	public static class Period {
		int trips;
		/**
		 * Kills, raids and delves together.
		 */
		int kills;
		long net;
		long activeMs;

		public long gpPerHour() {
			return TripMath.gpPerHour(net, activeMs);
		}
	}

	@Value
	public static class TripLine {
		String tripId;
		String bossId;
		String bossName;
		int iconItemId;
		long startedAt;
		int kills;
		Words words;
		long activeMs;
		long net;
	}

	/**
	 * A boss's tracked trips together.
	 */
	@Value
	public static class BossLine {
		String bossId;
		String name;
		int iconItemId;
		int trips;
		int kills;
		Words words;
		long activeMs;
		long net;

		public long gpPerHour() {
			return TripMath.gpPerHour(net, activeMs);
		}
	}

	/**
	 * A boss's all-time luck on uniques: how many it gave against how many were expected, and the share of players
	 * that lucky (or that dry) or more so.
	 */
	@Value
	public static class Luck {
		/**
		 * Null (and no icon) when the boss isn't one tracked here.
		 */
		String bossId;
		String bossName;
		int iconItemId;
		long received;
		double expected;
		double tail;
	}

	int trips;
	int kills;
	long activeMs;
	long net;
	int deaths;
	/**
	 * When the first tracked trip began; null with none.
	 */
	Long trackedSince;
	/**
	 * From RuneLite's records: every boss's kill count together, how many bosses, and the loot the Loot Tracker has at
	 * today's prices. Null while they can't be read (logged out, or prices not loaded yet).
	 */
	Integer bossKills;
	Integer bosses;
	Long allLoot;
	/**
	 * When the oldest loot record began; null if unknown.
	 */
	Long lootSince;
	Period week;
	Period month;
	/**
	 * The newest finished trips at any boss, newest first.
	 */
	List<TripLine> recentTrips;
	/**
	 * Every boss with a finished tracked trip, by its display name: what the tracked trips came to.
	 */
	Map<String, BossLine> trackedBosses;
	/**
	 * The id of each boss tracked here, by its display name: a line about one of them can show that boss.
	 */
	Map<String, String> bossIds;
	/**
	 * The all-time card read from RuneLite's records, without a name: its bosses by loot and by kills, its most
	 * valuable drops, highlights and pets. Null while the records can't be read.
	 */
	AllTimePvm allTime;
	/**
	 * This calendar month's and year's most valuable single drop, as their Wrapped cards have it (tracked trips and
	 * RuneLite's records inside the period); null while that card can't be made (too few trips, or not logged in).
	 */
	Wrapped.DropLine dropOfMonth;
	Wrapped.DropLine dropOfYear;
	/**
	 * The months with enough trips or imported boss kills for a Wrapped card, latest first.
	 */
	List<YearMonth> months;
	/**
	 * Null when no boss stands out, or the records can't be read.
	 */
	Luck luckiest;
	Luck driest;

	/**
	 * @param sources   every boss's trips, as they are shown (prices chosen, splits applied)
	 * @param records   the all-time card read from RuneLite's records; null when it can't be
	 * @param yearCard  this calendar year's Wrapped card, for the year's kills and loot with RuneLite's records added;
	 *                  null when there is none
	 * @param monthCard this calendar month's Wrapped card, for the drop of the month; null when there is none
	 * @param now       epoch milliseconds: the week (from Monday) and month are the ones it falls in
	 */
	public static HomeView of(List<Wrapped.Source> sources, AllTimePvm records, Wrapped yearCard, Wrapped monthCard, ZoneId zone,
		long now) {
		return of(sources, records, yearCard, monthCard, zone, now, null);
	}

	public static HomeView of(List<Wrapped.Source> sources, AllTimePvm records, Wrapped yearCard, Wrapped monthCard, ZoneId zone,
		long now, ScreenshotLog shots) {
		LocalDate today = Wrapped.day(now, zone);
		long weekFrom = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(zone).toInstant().toEpochMilli();
		long monthFrom = today.withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli();

		int trips = 0;
		int kills = 0;
		long activeMs = 0;
		long net = 0;
		int deaths = 0;
		long since = Long.MAX_VALUE;
		long[] week = new long[4];
		long[] month = new long[4];
		List<TripLine> recent = new ArrayList<>();
		Map<YearMonth, Integer> tripsByMonth = new TreeMap<>(Comparator.reverseOrder());
		Map<String, BossLine> bosses = new LinkedHashMap<>();
		Map<String, String> bossIds = new LinkedHashMap<>();
		Map<String, BossDefinition> byName = new HashMap<>();
		for (Wrapped.Source source : sources) {
			BossDefinition boss = source.getBoss();
			byName.put(boss.getDisplayName(), boss);
			bossIds.put(boss.getDisplayName(), boss.getId());
			Words words = Words.of(boss);
			int bossTrips = 0;
			int bossKills = 0;
			long bossMs = 0;
			long bossNet = 0;
			for (Trip trip : source.getTrips()) {
				if (trip.isOpen()) {
					continue;
				}
				long tripNet = TripMath.netProfit(trip);
				int tripKills = trip.getKills().size();
				bossTrips++;
				bossKills += tripKills;
				bossMs += trip.getActiveMs();
				bossNet += tripNet;
				deaths += trip.getDeaths().size();
				since = Math.min(since, trip.getStartedAt());
				tripsByMonth.merge(YearMonth.from(Wrapped.day(trip.getStartedAt(), zone)), 1, Integer::sum);
				for (long[] period : new long[][]{trip.getStartedAt() >= weekFrom ? week : null, trip.getStartedAt() >= monthFrom ? month : null}) {
					if (period != null) {
						period[0]++;
						period[1] += tripKills;
						period[2] += tripNet;
						period[3] += trip.getActiveMs();
					}
				}
				recent.add(new TripLine(trip.getId(), boss.getId(), boss.getDisplayName(), boss.getIconItemId(), trip.getStartedAt(),
					tripKills, words, trip.getActiveMs(), tripNet));
			}
			trips += bossTrips;
			kills += bossKills;
			activeMs += bossMs;
			net += bossNet;
			if (bossTrips > 0) {
				bosses.put(boss.getDisplayName(), new BossLine(boss.getId(), boss.getDisplayName(), boss.getIconItemId(), bossTrips,
					bossKills, words, bossMs, bossNet));
			}
		}
		recent.sort(Comparator.comparingLong(TripLine::getStartedAt).reversed());
		Set<YearMonth> months = new TreeSet<>(Comparator.reverseOrder());
		if (shots != null) {
			Map<YearMonth, Map<String, Integer>> counts = new HashMap<>();
			shots.getKills().forEach((boss, days) -> days.forEach((day, daily) ->
				counts.computeIfAbsent(YearMonth.parse(day.substring(0, 7)), k -> new HashMap<>())
					.merge(AllTimePvm.base(AllTimePvm.key(boss)), daily[0], Integer::sum)));
			shots.getLoot().forEach((boss, logged) -> {
				String key = AllTimePvm.base(AllTimePvm.key(boss));
				if (AllTimePvm.HISCORES.containsKey(key) || shots.getKills().containsKey(boss)) {
					logged.forEach((monthKey, loot) -> counts.computeIfAbsent(YearMonth.parse(monthKey), k -> new HashMap<>())
						.merge(key, loot.getKills(), Math::max));
				}
			});
			counts.forEach((date, byBoss) -> {
				if (byBoss.values().stream().mapToInt(Integer::intValue).sum() >= WrappedPeriod.MIN_MONTH_KILLS) {
					months.add(date);
				}
			});
		}
		tripsByMonth.forEach((tripMonth, count) -> {
			if (count >= WrappedPeriod.MIN_MONTH_TRIPS) {
				months.add(tripMonth);
			}
		});

		Luck luckiest = null;
		Luck driest = null;
		if (records != null) {
			for (AllTimePvm.Highlight line : records.getHighlights()) {
				if (line.getKind() == AllTimePvm.Highlight.Kind.LUCKIEST) {
					luckiest = luck(line, byName.get(line.getName()));
				}
				else if (line.getKind() == AllTimePvm.Highlight.Kind.DRIEST) {
					driest = luck(line, byName.get(line.getName()));
				}
			}
		}
		return HomeView.builder()
			.trips(trips)
			.kills(kills)
			.activeMs(activeMs)
			.net(net)
			.deaths(deaths)
			.trackedSince(since == Long.MAX_VALUE ? null : since)
			.bossKills(records == null ? null : records.getKills())
			.bosses(records == null ? null : records.getBosses())
			.allLoot(records == null ? null : records.getLoot())
			.lootSince(records == null ? null : records.getSince())
			.week(new Period((int) week[0], (int) week[1], week[2], week[3]))
			.month(new Period((int) month[0], (int) month[1], month[2], month[3]))
			.recentTrips(Collections.unmodifiableList(AllTimePvm.first(recent, RECENT_TRIPS)))
			.trackedBosses(Collections.unmodifiableMap(bosses))
			.bossIds(Collections.unmodifiableMap(bossIds))
			.allTime(records)
			.dropOfYear(inYear(yearCard, today) ? yearCard.getBiggestDrop() : null)
			.dropOfMonth(monthCard != null && !monthCard.isYear() && monthCard.getFrom() != null
				&& YearMonth.from(monthCard.getFrom()).equals(YearMonth.from(today)) ? monthCard.getBiggestDrop() : null)
			.months(List.copyOf(months))
			.luckiest(luckiest)
			.driest(driest)
			.build();
	}

	/**
	 * Whether the card is this calendar year's (in January the year's card to share is still last year's).
	 */
	private static boolean inYear(Wrapped card, LocalDate today) {
		return card != null && card.isYear() && card.getFrom() != null && card.getFrom().getYear() == today.getYear();
	}

	private static Luck luck(AllTimePvm.Highlight line, BossDefinition boss) {
		return new Luck(boss == null ? null : boss.getId(), line.getName(), boss == null ? 0 : boss.getIconItemId(), line.getAmount(),
			line.getExpected(), line.getTail());
	}
}
