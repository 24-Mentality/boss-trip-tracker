package com.bosstriptracker.view;

import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripMath;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;
import lombok.Value;

/**
 * A trip's setup, worked out from the weapons its hits landed with (recorded since schema 8), and how the setups
 * compare. A setup is the weapons with at least 15% of the trip's hit ticks, each as its base item (charged,
 * uncharged and ornamented versions are one weapon), so a spec weapon used a few times or a switch for one phase
 * doesn't make a new setup. Nothing about it is saved: change the rule and every trip follows.
 */
public final class Setups
{
	public static final double MIN_SHARE = 0.15;
	/**
	 * A setup is compared on its own from this many trips, or this many kills.
	 */
	public static final int MIN_TRIPS = 5;
	public static final int MIN_KILLS = 30;
	public static final String OTHER = "Other setups";
	public static final String UNKNOWN = "Not recorded";
	static final String UNARMED = "Unarmed";
	private static final String JOIN = " + ";

	/**
	 * One setup's trips added up.
	 */
	@Value
	public static class Row
	{
		String name;
		/**
		 * A setup of its own, which is also a tag the trips can be shown by; not the Other or Not recorded rows.
		 */
		boolean named;
		int trips;
		int kills;
		long activeMs;
		long net;
		long costs;

		public long getNetPerHour()
		{
			return TripMath.gpPerHour(net, activeMs);
		}

		public double getKillsPerHour()
		{
			return activeMs <= 0 ? 0 : kills / (activeMs / 3_600_000.0);
		}

		public long getCostPerKill()
		{
			return kills == 0 ? 0 : costs / kills;
		}
	}

	private final IntUnaryOperator baseItem;
	private final IntFunction<String> names;

	/**
	 * @param baseItem an item's base version (a charged or ornamented weapon's plain one)
	 * @param names    item names
	 */
	public Setups(IntUnaryOperator baseItem, IntFunction<String> names)
	{
		this.baseItem = baseItem;
		this.names = names;
	}

	/**
	 * The trip's setup as text, e.g. "Elder maul + Eye of Ayak" (in alphabetical order, so the same weapons always
	 * read the same), or null when its weapons weren't recorded.
	 */
	public String name(Trip trip)
	{
		Map<Integer, Integer> hits = trip.getWeaponHits();
		if (hits == null || hits.isEmpty())
		{
			return null;
		}
		Map<String, Integer> byWeapon = new LinkedHashMap<>();
		long total = 0;
		for (Map.Entry<Integer, Integer> e : hits.entrySet())
		{
			if (e.getValue() == null || e.getValue() <= 0)
			{
				continue;
			}
			int itemId = e.getKey() == null ? 0 : e.getKey();
			String weapon = itemId <= 0 ? UNARMED : names.apply(baseItem.applyAsInt(itemId));
			byWeapon.merge(weapon == null ? UNARMED : weapon, e.getValue(), Integer::sum);
			total += e.getValue();
		}
		if (total == 0)
		{
			return null;
		}
		TreeSet<String> used = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
		String most = null;
		for (Map.Entry<String, Integer> e : byWeapon.entrySet())
		{
			if (e.getValue() >= MIN_SHARE * total)
			{
				used.add(e.getKey());
			}
			if (most == null || e.getValue() > byWeapon.get(most))
			{
				most = e.getKey();
			}
		}
		// Many weapons, none with a real share: the one used most stands for the trip
		return used.isEmpty() ? most : String.join(JOIN, used);
	}

	/**
	 * The setups of finished trips side by side: each one with enough trips or kills on its own, the best net GP/hr
	 * first, then the rest together, then the trips from before weapons were recorded.
	 *
	 * @return the rows, or none when there is nothing to compare (fewer than two rows, or no setup with enough trips)
	 */
	public List<Row> compare(List<Trip> finished)
	{
		Map<String, long[]> sums = new LinkedHashMap<>();
		for (Trip trip : finished)
		{
			if (trip.isOpen())
			{
				continue;
			}
			String name = name(trip);
			long[] sum = sums.computeIfAbsent(name == null ? UNKNOWN : name, n -> new long[5]);
			sum[0]++;
			sum[1] += trip.getKills().size();
			sum[2] += trip.getActiveMs();
			sum[3] += TripMath.netProfit(trip);
			sum[4] += TripMath.totalCost(trip);
		}
		List<Row> rows = new ArrayList<>();
		long[] other = new long[5];
		long[] unknown = sums.remove(UNKNOWN);
		for (Map.Entry<String, long[]> e : sums.entrySet())
		{
			long[] sum = e.getValue();
			if (sum[0] >= MIN_TRIPS || sum[1] >= MIN_KILLS)
			{
				rows.add(row(e.getKey(), true, sum));
			}
			else
			{
				for (int i = 0; i < other.length; i++)
				{
					other[i] += sum[i];
				}
			}
		}
		if (rows.isEmpty())
		{
			return rows;
		}
		rows.sort((a, b) -> Long.compare(b.getNetPerHour(), a.getNetPerHour()));
		if (other[0] > 0)
		{
			rows.add(row(OTHER, false, other));
		}
		if (unknown != null)
		{
			rows.add(row(UNKNOWN, false, unknown));
		}
		return rows.size() < 2 ? new ArrayList<>() : rows;
	}

	private static Row row(String name, boolean named, long[] sum)
	{
		return new Row(name, named, (int) sum[0], (int) sum[1], sum[2], sum[3], sum[4]);
	}
}
