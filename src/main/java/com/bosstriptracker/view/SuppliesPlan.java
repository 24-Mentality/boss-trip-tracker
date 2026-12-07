package com.bosstriptracker.view;

import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.pricing.ItemInfo;
import com.bosstriptracker.pricing.PriceService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Value;

/**
 * What to bring for a number of kills, from what your own trips used: for each supply, the use per kill of a typical
 * trip (the median: half your trips used this much or less) and of a heavy one (nine trips in ten used this much or
 * less). Trips without a kill are left out, and a supply a trip didn't use counts as none for that trip.
 */
@Value
public class SuppliesPlan
{
	/**
	 * Trips with a kill before anything is shown.
	 */
	public static final int MIN_TRIPS = 5;
	/**
	 * The most supplies listed, the costliest first.
	 */
	public static final int MAX_LINES = 12;

	@Value
	public static class Line
	{
		int itemId;
		String name;
		/**
		 * Used per kill on a typical trip, and on a heavy one, in doses for a potion and charges for a charged item.
		 */
		double typicalPerKill;
		double heavyPerKill;
		/**
		 * Doses in the potion to bring, so a count of doses becomes a count of potions; 1 for anything else.
		 */
		int dosesEach;
		boolean charges;
		/**
		 * How many more you carried in than you used, on average over the trips that recorded it (doses for a
		 * potion); null when none did.
		 */
		Double broughtHome;

		/**
		 * @return how many to bring for a typical trip of this many kills: potions for doses, rounded up
		 */
		public long typical(int kills)
		{
			return count(typicalPerKill, kills);
		}

		public long heavy(int kills)
		{
			return count(heavyPerKill, kills);
		}

		private long count(double perKill, int kills)
		{
			// A hair under a whole number is that number (0.1 a kill over 10 kills is 1, not 2)
			return (long) Math.ceil(perKill * kills / dosesEach - 1e-9);
		}
	}

	/**
	 * The trips with a kill the plan is drawn from.
	 */
	int trips;
	/**
	 * The median kills of those trips: what the plan is for until another number is asked for.
	 */
	int typicalKills;
	List<Line> lines;

	/**
	 * @param finished the finished trips to go by (one boss, and one setup when the Trips list shows one)
	 * @return the plan, or null with fewer than {@link #MIN_TRIPS} trips with a kill
	 */
	public static SuppliesPlan of(List<Trip> finished, ItemInfo items)
	{
		List<Trip> trips = new ArrayList<>();
		for (Trip trip : finished)
		{
			if (!trip.isOpen() && !trip.getKills().isEmpty())
			{
				trips.add(trip);
			}
		}
		if (trips.size() < MIN_TRIPS)
		{
			return null;
		}

		// Per supply: its use per kill on each trip (0 where it wasn't used), and what it cost in all
		Map<String, Sums> sums = new LinkedHashMap<>();
		for (int t = 0; t < trips.size(); t++)
		{
			Trip trip = trips.get(t);
			int kills = trip.getKills().size();
			// A charged item can have a line for each thing that recharges it (a blowpipe's scales and darts), each
			// counting the same attacks: the item's charges on a trip are the largest of them, not their sum
			Map<String, Map<Integer, Long>> used = new LinkedHashMap<>();
			for (ItemEntry entry : trip.getSupplies())
			{
				if (entry.isPending() || entry.getQuantity() <= 0)
				{
					continue;
				}
				String key = entry.getItemId() + (entry.isCharges() ? ":charges" : entry.isPerDose() ? ":doses" : "");
				Sums sum = sums.get(key);
				if (sum == null)
				{
					sum = new Sums(entry, trips.size());
					sums.put(key, sum);
				}
				sum.cost += entry.totalValue();
				used.computeIfAbsent(key, k -> new LinkedHashMap<>())
					.merge(entry.isCharges() ? entry.getChargeItemId() : 0, entry.getQuantity(), Long::sum);
			}
			for (Map.Entry<String, Map<Integer, Long>> e : used.entrySet())
			{
				long most = 0;
				for (long quantity : e.getValue().values())
				{
					most = Math.max(most, quantity);
				}
				sums.get(e.getKey()).perKill[t] = (double) most / kills;
			}
		}
		// What came back unused, over the trips that carried the supply in (used or not)
		for (int t = 0; t < trips.size(); t++)
		{
			Trip trip = trips.get(t);
			if (trip.getCarriedIn() == null)
			{
				continue;
			}
			for (Sums sum : sums.values())
			{
				Long carried = sum.first.isCharges() ? null : trip.getCarriedIn().get(sum.first.getItemId());
				if (carried != null)
				{
					long used = Math.round(sum.perKill[t] * trip.getKills().size());
					sum.leftover += Math.max(0, carried - used);
					sum.carriedTrips++;
				}
			}
		}

		List<Sums> ordered = new ArrayList<>(sums.values());
		ordered.sort((a, b) -> Long.compare(b.cost, a.cost));
		List<Line> lines = new ArrayList<>();
		for (Sums sum : ordered)
		{
			if (lines.size() == MAX_LINES)
			{
				break;
			}
			Arrays.sort(sum.perKill);
			double heavy = percentile(sum.perKill, 0.9);
			if (heavy <= 0)
			{
				continue;
			}
			ItemEntry first = sum.first;
			PriceService.DoseInfo dose = first.isPerDose() ? items.doseInfo(first.getItemId()) : null;
			lines.add(new Line(first.getItemId(), items.name(first.getItemId()), percentile(sum.perKill, 0.5), heavy,
				dose == null ? 1 : Math.max(1, dose.getDoses()), first.isCharges(),
				sum.carriedTrips == 0 ? null : (double) sum.leftover / sum.carriedTrips));
		}

		double[] kills = new double[trips.size()];
		for (int t = 0; t < kills.length; t++)
		{
			kills[t] = trips.get(t).getKills().size();
		}
		Arrays.sort(kills);
		return new SuppliesPlan(trips.size(), Math.max(1, (int) Math.round(percentile(kills, 0.5))), lines);
	}

	/**
	 * The value a share of the sorted values are at or under (nearest rank): 0.5 is the median, taking the lower of
	 * the middle two.
	 */
	static double percentile(double[] sorted, double share)
	{
		if (sorted.length == 0)
		{
			return 0;
		}
		int rank = (int) Math.ceil(share * sorted.length - 1e-9);
		return sorted[Math.min(sorted.length - 1, Math.max(0, rank - 1))];
	}

	private static final class Sums
	{
		final ItemEntry first;
		final double[] perKill;
		long cost;
		long leftover;
		int carriedTrips;

		Sums(ItemEntry first, int trips)
		{
			this.first = first;
			this.perKill = new double[trips];
		}
	}
}
