package com.bosstriptracker.view;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.BossVariant;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Value;

/**
 * A trip's tags: the ones you gave it, and the ones that follow from the trip itself (its mode and team size).
 * Only your own are saved; the others are worked out whenever they're shown, so what they mean can change without
 * touching saved trips.
 */
public final class TripTags
{
	public static final String SOLO = "Solo";
	public static final String SPLIT = "Split";

	/**
	 * A tag in use at a boss, with how many finished trips carry it.
	 */
	@Value
	public static class Count
	{
		String tag;
		int trips;
		/**
		 * Worked out from the trip rather than given by you.
		 */
		boolean automatic;
	}

	private TripTags()
	{
	}

	/**
	 * The trip's mode, for bosses with mode chips, and its team size where the game says it: "Solo" or "Team of 4".
	 * A trip with kills in two modes or team sizes carries both.
	 */
	public static List<String> automatic(BossDefinition boss, Trip trip)
	{
		return automatic(boss, trip, null);
	}

	/**
	 * @param setups works out the trip's setup from its weapons, which is a tag too; null to leave setups out
	 */
	public static List<String> automatic(BossDefinition boss, Trip trip, Setups setups)
	{
		List<String> tags = new ArrayList<>();
		for (BossVariant variant : boss.getShownVariants())
		{
			for (Kill kill : trip.getKills())
			{
				if (variant.getId().equals(kill.getVariant()))
				{
					tags.add(variant.getLabel());
					break;
				}
			}
		}
		for (Kill kill : trip.getKills())
		{
			Integer size = kill.getPartySize();
			if (size != null && size > 0)
			{
				String tag = size == 1 ? SOLO : "Team of " + size;
				if (!tags.contains(tag))
				{
					tags.add(tag);
				}
			}
		}
		if (Splits.size(trip) > 0)
		{
			tags.add(SPLIT);
		}
		String setup = setups == null ? null : setups.name(trip);
		if (setup != null)
		{
			tags.add(setup);
		}
		return tags;
	}

	/**
	 * @param tag a tag of either kind, any case; null matches every trip
	 */
	public static boolean matches(BossDefinition boss, Trip trip, String tag)
	{
		return matches(boss, trip, tag, null);
	}

	public static boolean matches(BossDefinition boss, Trip trip, String tag, Setups setups)
	{
		if (tag == null)
		{
			return true;
		}
		for (String own : trip.tags())
		{
			if (own.equalsIgnoreCase(tag))
			{
				return true;
			}
		}
		for (String automatic : automatic(boss, trip, setups))
		{
			if (automatic.equalsIgnoreCase(tag))
			{
				return true;
			}
		}
		return false;
	}

	/**
	 * The tags on these trips: yours first, most used first, then the automatic ones. An automatic tag every trip
	 * carries tells nothing apart and is left out.
	 */
	public static List<Count> inUse(BossDefinition boss, Collection<Trip> trips)
	{
		return inUse(boss, trips, null);
	}

	public static List<Count> inUse(BossDefinition boss, Collection<Trip> trips, Setups setups)
	{
		Map<String, int[]> own = new LinkedHashMap<>();
		Map<String, int[]> automatic = new LinkedHashMap<>();
		int finished = 0;
		for (Trip trip : trips)
		{
			if (trip.isOpen())
			{
				continue;
			}
			finished++;
			for (String tag : trip.tags())
			{
				own.computeIfAbsent(tag, t -> new int[1])[0]++;
			}
			for (String tag : automatic(boss, trip, setups))
			{
				if (own.keySet().stream().noneMatch(tag::equalsIgnoreCase))
				{
					automatic.computeIfAbsent(tag, t -> new int[1])[0]++;
				}
			}
		}
		List<Count> counts = new ArrayList<>();
		own.forEach((tag, n) -> counts.add(new Count(tag, n[0], false)));
		counts.sort((a, b) -> b.getTrips() != a.getTrips() ? Integer.compare(b.getTrips(), a.getTrips())
			: a.getTag().compareToIgnoreCase(b.getTag()));
		List<Count> derived = new ArrayList<>();
		int all = finished;
		automatic.forEach((tag, n) ->
		{
			if (n[0] < all && own.keySet().stream().noneMatch(tag::equalsIgnoreCase))
			{
				derived.add(new Count(tag, n[0], true));
			}
		});
		derived.sort((a, b) -> b.getTrips() != a.getTrips() ? Integer.compare(b.getTrips(), a.getTrips())
			: a.getTag().compareToIgnoreCase(b.getTag()));
		counts.addAll(derived);
		return counts;
	}
}
