package com.bosstriptracker.view;

import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.IntToLongFunction;
import lombok.Value;
import net.runelite.api.gameval.ItemID;

/**
 * A trip whose uniques are split with the team: your own uniques count for your share of their value, and so does
 * each unique a teammate got. Common loot is yours as it dropped. Luck is never touched: it is about what dropped
 * for you. A teammate's drop is only ever an item and a price, never a name.
 */
public final class Splits
{
	public static final int MAX_SIZE = 100;
	/**
	 * Teammates' uniques kept on one trip.
	 */
	public static final int MAX_TEAM_DROPS = 50;

	/**
	 * What a split moved on one trip.
	 */
	@Value
	public static class Share
	{
		int size;
		/**
		 * Your share of the uniques teammates got.
		 */
		long fromTeam;
		/**
		 * The part of your own uniques that goes to the team.
		 */
		long given;
		int teamDrops;
	}

	private Splits()
	{
	}

	/**
	 * @return the number of people the trip's uniques are split between, or 0 when it isn't split
	 */
	public static int size(Trip trip)
	{
		Integer size = trip.getSplitSize();
		return size == null || size < 2 ? 0 : Math.min(size, MAX_SIZE);
	}

	/**
	 * The largest team seen on the trip's kills, or 0 when no team size was recorded.
	 */
	public static int teamSize(Trip trip)
	{
		int team = 0;
		for (Kill kill : trip.getKills())
		{
			if (kill.getPartySize() != null)
			{
				team = Math.max(team, kill.getPartySize());
			}
		}
		return team;
	}

	/**
	 * The uniques teammates got on a kill: those recorded with their price, and any recorded as an item only (before
	 * prices were kept), valued now.
	 */
	public static List<ItemEntry> teamDrops(Kill kill, IntToLongFunction priceNow)
	{
		List<ItemEntry> drops = new ArrayList<>(kill.teamDrops());
		if (kill.getTeamUniques() != null)
		{
			List<Integer> priced = new ArrayList<>();
			for (ItemEntry drop : kill.teamDrops())
			{
				priced.add(drop.getItemId());
			}
			for (Integer itemId : kill.getTeamUniques())
			{
				// One recorded both ways is the same drop
				if (itemId != null && !priced.remove(itemId))
				{
					drops.add(new ItemEntry(itemId, 1, Math.max(0, priceNow.applyAsLong(itemId))));
				}
			}
		}
		return drops;
	}

	/**
	 * Adds a unique a teammate got to the trip's last kill: the item and its price, never whose it was.
	 *
	 * @return false when the trip has no kill to put it on, or already holds {@link #MAX_TEAM_DROPS}
	 */
	public static boolean addTeamDrop(Trip trip, int itemId, long price)
	{
		int already = 0;
		for (Kill kill : trip.getKills())
		{
			already += teamDrops(kill, id -> 0).size();
		}
		if (itemId <= 0 || trip.getKills().isEmpty() || already >= MAX_TEAM_DROPS)
		{
			return false;
		}
		Kill kill = trip.getKills().get(trip.getKills().size() - 1);
		if (kill.getTeamDrops() == null)
		{
			kill.setTeamDrops(new ArrayList<>());
		}
		kill.getTeamDrops().add(new ItemEntry(itemId, 1, Math.max(0, price)));
		if (kill.getTeamUniques() == null)
		{
			kill.setTeamUniques(new ArrayList<>());
		}
		// Kept here too: it is what the raid's own counts of the team's uniques read
		kill.getTeamUniques().add(itemId);
		return true;
	}

	/**
	 * Takes a teammate's unique off the trip again.
	 *
	 * @param index its place among the trip's teammates' drops, kill by kill, as {@link #teamDrops} lists them
	 * @return false when there is no such drop
	 */
	public static boolean removeTeamDrop(Trip trip, int index)
	{
		int at = 0;
		for (Kill kill : trip.getKills())
		{
			List<ItemEntry> drops = teamDrops(kill, id -> 0);
			if (index < 0 || index >= at + drops.size())
			{
				at += drops.size();
				continue;
			}
			ItemEntry drop = drops.get(index - at);
			if (kill.getTeamDrops() != null)
			{
				// The same object when it was recorded with its price
				kill.getTeamDrops().removeIf(kept -> kept == drop);
				if (kill.getTeamDrops().isEmpty())
				{
					kill.setTeamDrops(null);
				}
			}
			if (kill.getTeamUniques() != null)
			{
				kill.getTeamUniques().remove(Integer.valueOf(drop.getItemId()));
			}
			return true;
		}
		return false;
	}

	/**
	 * @param uniques the boss's uniques: the drops that are split
	 * @return what the split moved, or null for a trip that isn't split
	 */
	public static Share share(Trip trip, Set<Integer> uniques, IntToLongFunction priceNow)
	{
		int size = size(trip);
		if (size == 0)
		{
			return null;
		}
		long team = 0;
		long own = 0;
		int drops = 0;
		for (Kill kill : trip.getKills())
		{
			for (ItemEntry drop : teamDrops(kill, priceNow))
			{
				team += drop.totalValue();
				drops++;
			}
			for (ItemEntry entry : kill.getLoot())
			{
				if (uniques.contains(entry.getItemId()))
				{
					own += entry.totalValue();
				}
			}
		}
		return new Share(size, Math.round((double) team / size), own - Math.round((double) own / size), drops);
	}

	/**
	 * The trip as its split values it: a copy in which your uniques are priced at your share, and your share of each
	 * teammate's unique arrives as coins on the kill it dropped at (which is how a split is paid). The saved trip
	 * isn't touched.
	 *
	 * @return the trip itself when it isn't split
	 */
	public static Trip apply(Trip trip, Set<Integer> uniques, IntToLongFunction priceNow)
	{
		int size = size(trip);
		if (size == 0)
		{
			return trip;
		}
		Trip copy = trip.copy();
		for (Kill kill : copy.getKills())
		{
			for (ItemEntry entry : kill.getLoot())
			{
				if (uniques.contains(entry.getItemId()) && !entry.isPending())
				{
					entry.setPriceEach(Math.round((double) entry.getPriceEach() / size));
				}
			}
			long team = 0;
			for (ItemEntry drop : teamDrops(kill, priceNow))
			{
				team += drop.totalValue();
			}
			if (team > 0)
			{
				kill.getLoot().add(new ItemEntry(ItemID.COINS, Math.round((double) team / size), 1));
			}
		}
		return copy;
	}
}
