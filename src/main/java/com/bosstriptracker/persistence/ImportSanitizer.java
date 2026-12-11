package com.bosstriptracker.persistence;

import com.bosstriptracker.model.AccountHistory;
import com.bosstriptracker.model.BossHistory;
import com.bosstriptracker.model.CollectionLogSnapshot;
import com.bosstriptracker.model.DeathRecord;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.ProfitGoal;
import com.bosstriptracker.model.Trip;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Checks a history file chosen for import, so a damaged or foreign file can't break the panel or fill the saved
 * history with nonsense: unknown bosses and invalid trips, kills and items are left out, and absurd numbers clamped.
 */
public final class ImportSanitizer
{
	public static final long MAX_FILE_BYTES = 50L * 1024 * 1024;

	/**
	 * More of one item than fits in a stack, or a price above the GE's maximum, can't be real.
	 */
	static final long MAX_QUANTITY = Integer.MAX_VALUE;
	static final long MAX_PRICE = Integer.MAX_VALUE;
	static final long MAX_FEE = 1_000_000_000L;
	static final int MAX_PARTY_SIZE = 100;
	public static final int MAX_TAGS = 8;
	public static final int MAX_TAG_LENGTH = 16;
	public static final long MAX_GOAL = 1_000_000_000_000L;

	private ImportSanitizer()
	{
	}

	/**
	 * A Boss Trip Tracker history has a schema version (every version since the first) or bosses.
	 */
	public static boolean isHistory(JsonObject root)
	{
		return root != null && (root.has("schemaVersion") || root.has("bosses"));
	}

	/**
	 * Cleans {@code history} in place.
	 *
	 * @param knownBossIds the bosses this version tracks; others are left out
	 * @return how many bosses, trips, kills, deaths, egg pops and item lines were left out
	 */
	public static int sanitize(AccountHistory history, Set<String> knownBossIds)
	{
		int dropped = 0;
		ProfitGoal goal = history.getProfitGoal();
		if (goal != null)
		{
			if (goal.getTargetGp() <= 0 || goal.getStartedAt() <= 0 || goal.getItemId() < 0)
			{
				history.setProfitGoal(null);
			}
			else
			{
				goal.setTargetGp(clamp(goal.getTargetGp(), 1, MAX_GOAL));
			}
		}
		for (Iterator<Map.Entry<String, BossHistory>> it = history.getBosses().entrySet().iterator(); it.hasNext(); )
		{
			Map.Entry<String, BossHistory> e = it.next();
			if (e.getValue() == null || !knownBossIds.contains(e.getKey()))
			{
				it.remove();
				dropped++;
				continue;
			}
			BossHistory boss = e.getValue();
			boss.fillMissing();
			for (Iterator<Trip> trips = boss.getTrips().iterator(); trips.hasNext(); )
			{
				Trip trip = trips.next();
				if (!validTrip(trip))
				{
					trips.remove();
					dropped++;
					continue;
				}
				dropped += sanitize(trip);
			}
			if (boss.getPastLostUniques() != null)
			{
				boss.getPastLostUniques().entrySet().removeIf(lost -> lost.getKey() == null || lost.getKey() <= 0 || lost.getValue() == null
					|| lost.getValue() <= 0 || lost.getValue() > 1000);
			}
			CollectionLogSnapshot log = boss.getCollectionLog();
			if (log != null && log.getMissing() != null)
			{
				log.getMissing().removeIf(id -> id == null || id <= 0);
			}
			int pops = boss.getEggPops().size();
			boss.getEggPops().removeIf(pop -> pop == null || pop.getEggItemId() <= 0 || pop.getAt() <= 0);
			dropped += pops - boss.getEggPops().size();
			boss.getPolishOutcomes().values().removeIf(outcomes -> outcomes == null);
			boss.getPolishOutcomes().values().forEach(outcomes ->
				outcomes.entrySet().removeIf(o -> o.getKey() == null || o.getValue() == null || o.getValue() < 0));
		}
		return dropped;
	}

	private static boolean validTrip(Trip trip)
	{
		return trip != null && trip.getId() != null && !trip.getId().isEmpty() && trip.getStartedAt() > 0
			&& (trip.getEndedAt() == null || trip.getEndedAt() >= trip.getStartedAt());
	}

	private static int sanitize(Trip trip)
	{
		int dropped = 0;
		if (trip.getKills() == null)
		{
			trip.setKills(new ArrayList<>());
		}
		if (trip.getSupplies() == null)
		{
			trip.setSupplies(new ArrayList<>());
		}
		if (trip.getDropped() == null)
		{
			trip.setDropped(new ArrayList<>());
		}
		if (trip.getDeaths() == null)
		{
			trip.setDeaths(new ArrayList<>());
		}
		long length = trip.getEndedAt() == null ? Long.MAX_VALUE : trip.getEndedAt() - trip.getStartedAt();
		trip.setActiveMs(clamp(trip.getActiveMs(), 0, length));

		int kills = trip.getKills().size();
		trip.getKills().removeIf(kill -> kill == null);
		dropped += kills - trip.getKills().size();
		for (Kill kill : trip.getKills())
		{
			if (kill.getLoot() == null)
			{
				kill.setLoot(new ArrayList<>());
			}
			if (kill.getTeamUniques() == null)
			{
				kill.setTeamUniques(new ArrayList<>());
			}
			kill.getTeamUniques().removeIf(id -> id == null || id <= 0);
			if (kill.getKillCount() != null && kill.getKillCount() < 0)
			{
				kill.setKillCount(null);
			}
			if (kill.getDurationMs() != null && kill.getDurationMs() < 0)
			{
				kill.setDurationMs(null);
			}
			if (kill.getPartySize() != null && (kill.getPartySize() < 1 || kill.getPartySize() > MAX_PARTY_SIZE))
			{
				kill.setPartySize(null);
			}
			if (kill.getLostUniques() != null)
			{
				kill.getLostUniques().removeIf(id -> id == null || id <= 0);
			}
			if (kill.getLootShare() != null && !(kill.getLootShare() > 0 && kill.getLootShare() <= 1))
			{
				kill.setLootShare(null);
			}
			dropped += sanitize(kill.getLoot());
			if (kill.getTeamDrops() != null)
			{
				dropped += sanitize(kill.getTeamDrops());
				if (kill.getTeamDrops().isEmpty())
				{
					kill.setTeamDrops(null);
				}
			}
		}
		trip.setTags(cleanTags(trip.getTags()));
		trip.setWeaponHits(positive(trip.getWeaponHits(), Integer.MAX_VALUE, hits -> hits));
		trip.setCarriedIn(positive(trip.getCarriedIn(), MAX_QUANTITY, count -> count));
		if (trip.getSplitSize() != null && (trip.getSplitSize() < 1 || trip.getSplitSize() > MAX_PARTY_SIZE))
		{
			trip.setSplitSize(null);
		}
		dropped += sanitize(trip.getSupplies());
		dropped += sanitize(trip.getDropped());

		int deaths = trip.getDeaths().size();
		trip.getDeaths().removeIf(death -> death == null);
		dropped += deaths - trip.getDeaths().size();
		for (DeathRecord death : trip.getDeaths())
		{
			death.setReclaimFee(clamp(death.getReclaimFee(), 0, MAX_FEE));
			death.setGraveMoveCost(clamp(death.getGraveMoveCost(), 0, MAX_FEE));
			if (death.getAttemptSupplyCost() != null)
			{
				death.setAttemptSupplyCost(clamp(death.getAttemptSupplyCost(), 0, MAX_FEE));
			}
		}
		return dropped;
	}

	private static int sanitize(List<ItemEntry> lines)
	{
		int before = lines.size();
		lines.removeIf(e -> e == null || e.getItemId() <= 0 || e.getQuantity() <= 0
			|| e.getChargeItemId() < 0 || e.getChargesPerItem() < 0);
		for (ItemEntry entry : lines)
		{
			entry.setQuantity(clamp(entry.getQuantity(), 0, MAX_QUANTITY));
			entry.setPriceEach(clamp(entry.getPriceEach(), 0, MAX_PRICE));
		}
		return before - lines.size();
	}

	/**
	 * Tags as the panel would have made them: trimmed, without control characters, at most {@link #MAX_TAG_LENGTH}
	 * long, no repeats, at most {@link #MAX_TAGS}; null when none are left.
	 */
	public static List<String> cleanTags(List<String> tags)
	{
		if (tags == null)
		{
			return null;
		}
		List<String> clean = new ArrayList<>();
		for (String tag : tags)
		{
			if (tag == null)
			{
				continue;
			}
			String text = tag.replaceAll("[\\p{Cntrl}<>]", " ").trim().replaceAll("\\s+", " ");
			if (text.length() > MAX_TAG_LENGTH)
			{
				text = text.substring(0, MAX_TAG_LENGTH).trim();
			}
			String candidate = text;
			if (!text.isEmpty() && clean.size() < MAX_TAGS && clean.stream().noneMatch(candidate::equalsIgnoreCase))
			{
				clean.add(text);
			}
		}
		return clean.isEmpty() ? null : clean;
	}

	/**
	 * A map of item ids to counts without the entries that can't be real; null when none are left.
	 */
	private static <N extends Number> Map<Integer, N> positive(Map<Integer, N> counts, long max, java.util.function.Function<N, N> same)
	{
		if (counts == null)
		{
			return null;
		}
		counts.entrySet().removeIf(e -> e.getKey() == null || e.getKey() <= 0 || e.getValue() == null
			|| e.getValue().longValue() <= 0 || e.getValue().longValue() > max);
		return counts.isEmpty() ? null : counts;
	}

	private static long clamp(long value, long min, long max)
	{
		return Math.max(min, Math.min(max, value));
	}
}
