package com.bosstriptracker.view;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripMath;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

/**
 * The Home page: the account across every boss. Time, trips, profit and deaths come from the trips this plugin tracked
 * (finished ones); boss kills and all loot from what RuneLite's Chat Commands and Loot Tracker have saved, which go
 * back further and take in bosses this plugin doesn't track.
 */
@Value
@Builder
public class HomeView
{
	public static final int RECENT_TRIPS = 5;
	public static final int TOP_BOSSES = 5;

	/**
	 * The finished trips started in a stretch of days.
	 */
	@Value
	public static class Period
	{
		int trips;
		/**
		 * Kills, raids and delves together.
		 */
		int kills;
		long net;
		long activeMs;

		public long gpPerHour()
		{
			return TripMath.gpPerHour(net, activeMs);
		}
	}

	@Value
	public static class TripLine
	{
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

	@Value
	public static class BossLine
	{
		String bossId;
		String name;
		int iconItemId;
		int trips;
		int kills;
		Words words;
		long activeMs;
		long net;

		public long gpPerHour()
		{
			return TripMath.gpPerHour(net, activeMs);
		}
	}

	/**
	 * A boss's all-time luck on uniques: how many it gave against how many were expected, and the share of players
	 * that lucky (or that dry) or more so.
	 */
	@Value
	public static class Luck
	{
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
	 * The bosses that made most on tracked trips, most first.
	 */
	List<BossLine> topBosses;
	/**
	 * Null when no boss stands out, or the records can't be read.
	 */
	Luck luckiest;
	Luck driest;

	/**
	 * @param sources every boss's trips, as they are shown (prices chosen, splits applied)
	 * @param records the all-time card read from RuneLite's records; null when it can't be
	 * @param now     epoch milliseconds: the week (from Monday) and month are the ones it falls in
	 */
	public static HomeView of(List<Wrapped.Source> sources, AllTimePvm records, ZoneId zone, long now)
	{
		LocalDate today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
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
		List<BossLine> bosses = new ArrayList<>();
		Map<String, BossDefinition> byName = new HashMap<>();
		for (Wrapped.Source source : sources)
		{
			BossDefinition boss = source.getBoss();
			byName.put(boss.getDisplayName(), boss);
			Words words = Words.of(boss);
			int bossTrips = 0;
			int bossKills = 0;
			long bossMs = 0;
			long bossNet = 0;
			for (Trip trip : source.getTrips())
			{
				if (trip.isOpen())
				{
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
				for (long[] period : new long[][]{trip.getStartedAt() >= weekFrom ? week : null, trip.getStartedAt() >= monthFrom ? month : null})
				{
					if (period != null)
					{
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
			if (bossTrips > 0)
			{
				bosses.add(new BossLine(boss.getId(), boss.getDisplayName(), boss.getIconItemId(), bossTrips, bossKills, words, bossMs,
					bossNet));
			}
		}
		recent.sort(Comparator.comparingLong(TripLine::getStartedAt).reversed());
		bosses.sort(Comparator.comparingLong(BossLine::getNet).reversed());

		Luck luckiest = null;
		Luck driest = null;
		if (records != null)
		{
			for (AllTimePvm.Highlight line : records.getHighlights())
			{
				if (line.getKind() == AllTimePvm.Highlight.Kind.LUCKIEST)
				{
					luckiest = luck(line, byName.get(line.getName()));
				}
				else if (line.getKind() == AllTimePvm.Highlight.Kind.DRIEST)
				{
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
			.recentTrips(Collections.unmodifiableList(new ArrayList<>(recent.subList(0, Math.min(RECENT_TRIPS, recent.size())))))
			.topBosses(Collections.unmodifiableList(new ArrayList<>(bosses.subList(0, Math.min(TOP_BOSSES, bosses.size())))))
			.luckiest(luckiest)
			.driest(driest)
			.build();
	}

	private static Luck luck(AllTimePvm.Highlight line, BossDefinition boss)
	{
		return new Luck(boss == null ? null : boss.getId(), line.getName(), boss == null ? 0 : boss.getIconItemId(), line.getAmount(),
			line.getExpected(), line.getTail());
	}
}
