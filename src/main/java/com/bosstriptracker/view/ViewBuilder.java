package com.bosstriptracker.view;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.DropKind;
import com.bosstriptracker.boss.ExpectedDrop;
import com.bosstriptracker.boss.KillContext;
import com.bosstriptracker.boss.LootCategories;
import com.bosstriptracker.boss.LootChoice;
import com.bosstriptracker.boss.TripStat;
import com.bosstriptracker.model.CollectionLogSnapshot;
import com.bosstriptracker.model.AllTimeCounts;
import com.bosstriptracker.model.ChargeType;
import com.bosstriptracker.model.BossHistory;
import com.bosstriptracker.model.DryStreak;
import com.bosstriptracker.model.EggPop;
import com.bosstriptracker.model.DeathRecap;
import com.bosstriptracker.model.DeathRecord;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.LuckOdds;
import com.bosstriptracker.model.KillGoal;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripClock;
import com.bosstriptracker.model.TripMath;
import com.bosstriptracker.model.Valuation;
import com.bosstriptracker.model.VariantFilter;
import com.bosstriptracker.pricing.PriceService;
import com.bosstriptracker.pricing.PriceBasis;
import com.bosstriptracker.pricing.Valuations;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.ToDoubleFunction;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.util.QuantityFormatter;

/**
 * Turns stored trips into immutable view objects for the panel. Runs on the client thread,
 * because item names come from ItemManager.
 */
public class ViewBuilder
{
	private static final Comparator<ItemView> BY_VALUE = Comparator
		.comparing(ItemView::isUnique).reversed()
		.thenComparing(Comparator.comparingLong(ItemView::getTotalValue).reversed())
		.thenComparing(ItemView::getName);

	/**
	 * Categories shown in a loot header: the top four and Other.
	 */
	static final int MAX_LOOT_CATEGORIES = 5;

	private final PriceService prices;
	private final Cache cache = new Cache();
	/**
	 * The time zone kills are put on calendar days in.
	 */
	private ZoneId zone = ZoneId.systemDefault();
	private final GoalCache goalCache = new GoalCache();
	private Set<Integer> runeIds = Collections.emptySet();
	/**
	 * The "Typical team size for past raids" setting, for all-time raid records that don't say the team size.
	 */
	private int pastTeamSize = 4;
	/**
	 * Bosses with a typical team size of their own ("Typical team size for past Nex kills"), by boss id.
	 */
	private final Map<String, Integer> bossPastTeamSizes = new HashMap<>();
	private String tagFilter;

	private final Setups setups;
	private Map<String, List<DeathRecap>> recapsByTrip = Collections.emptyMap();
	private Map<Long, String> replays = Collections.emptyMap();
	private final Map<String, Set<Integer>> uniqueIds = new HashMap<>();
	private PriceBasis priceBasis = PriceBasis.RECORDED;
	private long priceEpoch;
	private Valuation valuation = Valuation.RECORDED;

	public ViewBuilder(PriceService prices)
	{
		this.setups = new Setups(prices::baseWeapon, prices::name);
		this.prices = prices;
	}

	/**
	 * Item ids that count as runes in the supply breakdown (every rune the rune pouch can hold).
	 */
	public void setZone(ZoneId zone)
	{
		this.zone = zone;
	}

	public void setRuneIds(Set<Integer> runeIds)
	{
		this.runeIds = runeIds;
	}

	/**
	 * @param tag the tag Lifetime's totals, records and charts are limited to (see {@link TripTags}); null for
	 *            every trip. Luck always counts every kill.
	 */
	public void setTagFilter(String tag)
	{
		this.tagFilter = tag;
	}

	/**
	 * What loot and costs are valued at in every view built from here on.
	 *
	 * @param basis      a settled basis (not Automatic)
	 * @param priceEpoch changes when today's prices should be read again
	 */
	public void setPriceBasis(PriceBasis basis, long priceEpoch)
	{
		if (basis == priceBasis && priceEpoch == this.priceEpoch)
		{
			return;
		}
		priceBasis = basis;
		this.priceEpoch = priceEpoch;
		valuation = basis == PriceBasis.TODAY ? Valuations.today(prices)
			: basis == PriceBasis.HIGH_ALCH ? Valuations.highAlch(prices::alchPrice) : Valuation.RECORDED;
	}

	/**
	 * Works out trips' setups from their weapons.
	 */
	public Setups getSetups()
	{
		return setups;
	}

	/**
	 * The valuation the views are built with; a new object whenever the values it gives may have changed.
	 */
	public Valuation getValuation()
	{
		return valuation;
	}

	/**
	 * An item's price for loot that was never priced (RuneLite's all-time record keeps quantities only).
	 */
	private long lootPriceNow(int itemId)
	{
		return valuation.loot(new ItemEntry(itemId, 1, prices.price(itemId)));
	}

	public void setPastTeamSize(int pastTeamSize)
	{
		this.pastTeamSize = Math.max(1, pastTeamSize);
	}

	/**
	 * A boss's own typical team size for its past kills, in place of the raids' one.
	 */
	public void setPastTeamSize(String bossId, int pastTeamSize)
	{
		bossPastTeamSizes.put(bossId, Math.max(1, pastTeamSize));
	}

	private int pastTeamSize(BossDefinition boss)
	{
		return bossPastTeamSizes.getOrDefault(boss.getId(), pastTeamSize);
	}

	/**
	 * @param currentTrip this boss's open trip, whose running segment keeps the goal clock going; null if none
	 */
	public GoalView goal(BossHistory history, Trip currentTrip, long now)
	{
		return goal(history, currentTrip, now, -1);
	}

	/**
	 * @param historyVersion as for the cached lifetime: kills of other trips are only counted again when it changes;
	 *                       -1 counts every time
	 */
	public GoalView goal(BossHistory history, Trip currentTrip, long now, long historyVersion)
	{
		KillGoal goal = history.getGoal();
		if (goal == null)
		{
			return null;
		}

		boolean cached = historyVersion >= 0 && goalCache.history == history && goalCache.historyVersion == historyVersion
			&& goalCache.startedAt == goal.getStartedAt() && goalCache.currentTrip == currentTrip;
		if (!cached)
		{
			int done = 0;
			for (Trip trip : history.getTrips())
			{
				if (trip != currentTrip)
				{
					done += killsSince(trip, goal.getStartedAt());
				}
			}
			goalCache.history = history;
			goalCache.historyVersion = historyVersion;
			goalCache.startedAt = goal.getStartedAt();
			goalCache.currentTrip = currentTrip;
			goalCache.otherTripsDone = done;
		}
		int done = goalCache.otherTripsDone
			+ (currentTrip != null && history.getTrips().contains(currentTrip) ? killsSince(currentTrip, goal.getStartedAt()) : 0);
		Long segmentStart = TripClock.goalSegmentStart(goal, currentTrip);
		return new GoalView(goal.getTarget(), done, goal.getActiveMs(), segmentStart != null ? segmentStart : now,
			segmentStart != null, goal.getStartedAt());
	}

	private static int killsSince(Trip trip, long startedAt)
	{
		int done = 0;
		for (Kill kill : trip.getKills())
		{
			if (kill.getEndedAt() >= startedAt)
			{
				done++;
			}
		}
		return done;
	}

	/**
	 * A saved trip as the views, share cards and exports show it: at the prices chosen (Value items at), and with
	 * its uniques split when the trip is marked as one. The saved trip itself is never changed.
	 */
	public Trip shown(BossDefinition boss, Trip saved)
	{
		return Splits.apply(Valuations.reprice(saved, valuation), uniques(boss), this::lootPriceNow);
	}

	/**
	 * The boss's uniques: what a split divides.
	 */
	private Set<Integer> uniques(BossDefinition boss)
	{
		return uniqueIds.computeIfAbsent(boss.getId(), id ->
		{
			Set<Integer> ids = new HashSet<>();
			for (ExpectedDrop drop : boss.getDrops())
			{
				if (drop.getKind() == DropKind.UNIQUE)
				{
					ids.add(drop.getItemId());
				}
			}
			return ids;
		});
	}

	public TripView trip(BossDefinition boss, Trip saved)
	{
		Trip valued = Valuations.reprice(saved, valuation);
		Splits.Share share = Splits.share(valued, uniques(boss), this::lootPriceNow);
		Trip trip = Splits.apply(valued, uniques(boss), this::lootPriceNow);
		List<String> teamDrops = new ArrayList<>();
		for (Kill kill : saved.getKills())
		{
			for (ItemEntry drop : Splits.teamDrops(kill, itemId -> 0))
			{
				teamDrops.add(prices.name(drop.getItemId()));
			}
		}
		List<ItemEntry> loot = new ArrayList<>();
		boolean pet = false;
		for (Kill kill : trip.getKills())
		{
			loot.addAll(kill.getLoot());
			pet |= kill.isPet();
		}

		TripStat stat = boss.getProfitCell();
		return TripView.builder()
			.words(Words.of(boss))
			.id(trip.getId())
			.startedAt(trip.getStartedAt())
			.endedAt(trip.getEndedAt())
			.endReason(trip.getEndReason())
			.activeMs(trip.getActiveMs())
			.segmentStartedAt(trip.getSegmentStartedAt())
			.kills(trip.getKills().size())
			.detail(boss.tripDetail(trip))
			.bossStat(new StatView(stat.getLabel(), stat.valueOf(trip), stat.getHelp()))
			.deaths(trip.getDeaths().size())
			.pet(pet)
			.lootValue(TripMath.lootValue(trip))
			.supplyCost(TripMath.supplyCost(trip))
			.droppedCost(TripMath.droppedCost(trip))
			.deathCost(TripMath.deathCost(trip))
			.tags(new ArrayList<>(trip.tags()))
			.autoTags(TripTags.automatic(boss, trip, setups))
			.deathAttemptCost(Insights.deathsCost(trip) - TripMath.deathCost(trip))
			.deathAttemptEstimated(Insights.attemptEstimated(trip))
			.netProfit(TripMath.netProfit(trip))
			.splitSize(share == null ? 0 : share.getSize())
			.splitFromTeam(share == null ? 0 : share.getFromTeam())
			.splitGiven(share == null ? 0 : share.getGiven())
			.teamDrops(teamDrops)
			.teamSize(Splits.teamSize(saved))
			.recaps(recaps(boss, saved))
			.averageKillMs(TripMath.averageKillMs(Collections.singletonList(trip)))
			.fastestKillMs(TripMath.fastestKillMs(Collections.singletonList(trip)))
			.lastKillMs(lastKillMs(trip))
			.loot(items(boss, loot))
			.lootCategories(lootCategories(boss, loot))
			.supplies(items(boss, trip.getSupplies()))
			.dropped(items(boss, trip.getDropped()))
			.supplyCategories(supplyCategories(trip.getSupplies()))
			.build();
	}

	/**
	 * The death recaps kept for the account, and where their replays are; shown on their trips once those have ended.
	 */
	public void setRecaps(List<DeathRecap> recaps, Map<Long, String> replays)
	{
		Map<String, List<DeathRecap>> byTrip = new HashMap<>();
		for (DeathRecap recap : recaps)
		{
			byTrip.computeIfAbsent(recap.getTripId(), id -> new ArrayList<>()).add(recap);
		}
		this.recapsByTrip = byTrip;
		this.replays = new HashMap<>(replays);
	}

	private List<DeathRecapView> recaps(BossDefinition boss, Trip trip)
	{
		List<DeathRecap> kept = trip.isOpen() ? null : recapsByTrip.get(trip.getId());
		if (kept == null)
		{
			return Collections.emptyList();
		}
		List<DeathRecapView> views = new ArrayList<>();
		for (DeathRecap recap : kept)
		{
			DeathRecord death = null;
			for (DeathRecord record : trip.getDeaths())
			{
				if (record.getAt() == recap.getDiedAt())
				{
					death = record;
				}
			}
			views.add(DeathRecapView.of(recap, boss.getDisplayName(), death, prices, replays.get(recap.getDiedAt())));
		}
		return views;
	}

	/**
	 * The Loot Tracker's record as item lines at today's prices (it keeps quantities, not prices).
	 */
	private List<ItemView> allTimeLoot(BossDefinition boss, AllTimeCounts allTime)
	{
		if (allTime == null)
		{
			return null;
		}
		List<ItemEntry> entries = new ArrayList<>();
		allTime.getDrops().forEach((itemId, quantity) -> entries.add(new ItemEntry(itemId, quantity, lootPriceNow(itemId))));
		return items(boss, entries);
	}

	private List<LootCategory> allTimeLootCategories(BossDefinition boss, AllTimeCounts allTime)
	{
		if (allTime == null)
		{
			return Collections.emptyList();
		}
		List<ItemEntry> entries = new ArrayList<>();
		allTime.getDrops().forEach((itemId, quantity) -> entries.add(new ItemEntry(itemId, quantity, lootPriceNow(itemId))));
		return lootCategories(boss, entries);
	}

	private long allTimeLootValue(AllTimeCounts allTime)
	{
		long value = 0;
		for (Map.Entry<Integer, Integer> e : allTime.getDrops().entrySet())
		{
			value += e.getValue() * lootPriceNow(e.getKey());
		}
		return value;
	}

	private static Long lastKillMs(Trip trip)
	{
		for (int i = trip.getKills().size() - 1; i >= 0; i--)
		{
			Long duration = trip.getKills().get(i).getDurationMs();
			if (duration != null)
			{
				return duration;
			}
		}
		return null;
	}

	/**
	 * Adds up every trip; see {@link #lifetime(BossDefinition, BossHistory, String, AllTimeCounts, boolean, long, Trip, long)}
	 * for the cached version used on every update.
	 *
	 * @param variant variant chip selected, or null for All
	 * @param allTime records from RuneLite's core plugins; null if there are none
	 * @param now current time, for the running segment of an open trip
	 */
	public LifetimeView lifetime(BossDefinition boss, BossHistory history, String variant, AllTimeCounts allTime,
		boolean includeTodayValue, long now)
	{
		List<Trip> trips = filtered(history, variant);
		LifetimeTotals totals = new LifetimeTotals(zone);
		List<Trip> finished = new ArrayList<>();
		// For the drop-rate figures a split changes nothing: your share of the team's chance is already in the rates
		List<Trip> rated = new ArrayList<>();
		List<Trip> tagged = new ArrayList<>();
		// Every trip: the Lifetime tab has no tag filter; History's month chart alone follows History's tag
		for (Trip saved : trips)
		{
			Trip trip = shown(boss, saved);
			totals.add(trip, now);
			if (!trip.isOpen())
			{
				finished.add(trip);
				rated.add(Valuations.reprice(saved, valuation));
				if (TripTags.matches(boss, saved, tagFilter, setups))
				{
					tagged.add(trip);
				}
			}
		}
		DrynessView dryness = dryness(boss, history, trips, variant, allTime);
		return lifetime(boss, history, totals, dryness, allTime, includeTodayValue)
			.toBuilder()
			.insights(Insights.of(finished, zone))
			.historyInsights(tagFilter == null ? Insights.of(finished, zone) : Insights.of(tagged, zone))
			.onRate(onRate(boss, rated))
			.setups(setups.compare(finished))
			.logForecast(logForecast(boss, history, finished, dryness))
			.logSlots(logSlots(history))
			.build();
	}

	/**
	 * The same as {@link #lifetime(BossDefinition, BossHistory, String, AllTimeCounts, boolean, long)}, without adding
	 * up the history again on every update: the totals of finished trips are kept until the history changes, and the
	 * trip in progress is added on top. Luck is worked out again only when a kill or its loot changed.
	 *
	 * @param openTrip       the trip in progress if it's this boss's, else null
	 * @param historyVersion changes whenever the saved history does (a trip ends, is deleted or imported, loot is
	 *                       polished or repriced, settings behind the luck numbers change)
	 */
	public LifetimeView lifetime(BossDefinition boss, BossHistory history, String variant, AllTimeCounts allTime,
		boolean includeTodayValue, long now, Trip openTrip, long historyVersion)
	{
		boolean sameHistory = cache.boss == boss && cache.history == history && Objects.equals(cache.variant, variant)
			&& cache.historyVersion == historyVersion && cache.pastTeamSize == pastTeamSize(boss) && cache.openTrip == openTrip
			&& Objects.equals(cache.tag, tagFilter) && cache.valuation == valuation;
		if (!sameHistory)
		{
			cache.boss = boss;
			cache.history = history;
			cache.variant = variant;
			cache.tag = tagFilter;
			cache.valuation = valuation;
			cache.historyVersion = historyVersion;
			cache.pastTeamSize = pastTeamSize(boss);
			cache.openTrip = openTrip;
			cache.closed = new LifetimeTotals(zone);
			List<Trip> finished = new ArrayList<>();
			List<Trip> rated = new ArrayList<>();
			List<Trip> tagged = new ArrayList<>();
			for (Trip trip : filtered(history, variant))
			{
				// Every trip: the Lifetime tab has no tag filter. Only History's month chart follows History's tag
				if (trip != openTrip)
				{
					Trip valued = shown(boss, trip);
					cache.closed.add(valued, now);
					if (!valued.isOpen())
					{
						finished.add(valued);
						rated.add(Valuations.reprice(trip, valuation));
						if (TripTags.matches(boss, trip, tagFilter, setups))
						{
							tagged.add(valued);
						}
					}
				}
			}
			cache.insights = Insights.of(finished, zone);
			cache.historyInsights = tagFilter == null ? cache.insights : Insights.of(tagged, zone);
			cache.onRate = onRate(boss, rated);
			cache.setups = setups.compare(finished);
			cache.finished = finished;
			cache.dryness = null;
		}

		boolean openShown = openTrip != null && VariantFilter.matches(openTrip, variant);
		LifetimeTotals totals = cache.closed;
		if (openShown)
		{
			totals = totals.copy();
			totals.add(shown(boss, openTrip), now);
		}

		int openKills = openShown ? killsSignature(openTrip) : 0;
		if (cache.dryness == null || cache.allTime != allTime || cache.openKills != openKills)
		{
			cache.dryness = dryness(boss, history, filtered(history, variant), variant, allTime);
			cache.logForecast = logForecast(boss, history, cache.finished, cache.dryness);
			cache.allTime = allTime;
			cache.openKills = openKills;
		}
		return lifetime(boss, history, totals, cache.dryness, allTime, includeTodayValue).toBuilder()
			.insights(cache.insights)
			.historyInsights(cache.historyInsights)
			.onRate(cache.onRate)
			.setups(cache.setups)
			.logForecast(cache.logForecast)
			.logSlots(logSlots(history))
			.build();
	}

	/**
	 * GP per hour at the drop rates: at high alchemy values when that is how loot is valued, else at today's prices
	 * whatever the trips are shown at, so that prices moving don't read as luck.
	 */
	private OnRateView onRate(BossDefinition boss, List<Trip> finished)
	{
		boolean alch = priceBasis == PriceBasis.HIGH_ALCH;
		return OnRateView.of(boss, finished, alch ? Valuation.RECORDED : Valuations.today(prices),
			alch ? this::lootPriceNow : prices::price, alch);
	}

	/**
	 * The items the boss's Collection Log page showed as obtained when last read; empty if it never was.
	 */
	private static Set<Integer> logSlots(BossHistory history)
	{
		CollectionLogSnapshot page = history == null ? null : history.getCollectionLog();
		return page == null || page.getItems() == null ? Collections.emptySet()
			: Collections.unmodifiableSet(new HashSet<>(page.getItems().keySet()));
	}

	/**
	 * What finishing the log is likely to take, with a drop counted as had when any record has it: tracked trips,
	 * RuneLite's Loot Tracker or the Collection Log page.
	 */
	private LogForecastView logForecast(BossDefinition boss, BossHistory history, List<Trip> finished, DrynessView dryness)
	{
		if (dryness == null)
		{
			return null;
		}
		Set<Integer> have = new HashSet<>();
		List<DrynessView.Drop> drops = new ArrayList<>();
		if (dryness.getUniques() != null)
		{
			drops.addAll(dryness.getUniques());
		}
		drops.add(dryness.getPet());
		if (dryness.getAllTime() != null)
		{
			if (dryness.getAllTime().getUniques() != null)
			{
				drops.addAll(dryness.getAllTime().getUniques());
			}
			drops.add(dryness.getAllTime().getPet());
		}
		for (DrynessView.Drop drop : drops)
		{
			if (drop != null && drop.getReceived() > 0)
			{
				have.add(drop.getItemId());
			}
		}
		// A slot the page has filled is had, whichever boss the drop came from (some are on several bosses' pages)
		have.addAll(logSlots(history));
		return LogForecastView.of(boss, finished, have::contains, history == null ? null : history.getCollectionLog(),
			prices::name);
	}

	/**
	 * Changes when anything the luck numbers read from the trip's kills does.
	 */
	private static int killsSignature(Trip trip)
	{
		int hash = 1;
		for (Kill kill : trip.getKills())
		{
			hash = 31 * hash + Objects.hash(kill.getKillCount(), kill.getEndedAt(), kill.getChoice(), kill.getVariant(),
				kill.getPartySize(), kill.isPet(), kill.getTeamUniques(), kill.getLootShare(), kill.getMvp());
			for (ItemEntry entry : kill.getLoot())
			{
				hash = 31 * hash + Objects.hash(entry.getItemId(), entry.getQuantity());
			}
		}
		return hash;
	}

	private static List<Trip> filtered(BossHistory history, String variant)
	{
		List<Trip> trips = new ArrayList<>();
		for (Trip trip : history.getTrips())
		{
			if (VariantFilter.matches(trip, variant))
			{
				trips.add(trip);
			}
		}
		return trips;
	}

	private LifetimeView lifetime(BossDefinition boss, BossHistory history, LifetimeTotals totals, DrynessView dryness,
		AllTimeCounts allTime, boolean includeTodayValue)
	{
		Long today = null;
		if (includeTodayValue)
		{
			long value = 0;
			for (ItemTotals.Line line : totals.lootItems.lines())
			{
				if (!line.first.isPending())
				{
					value += line.quantity * prices.price(line.first.getItemId());
				}
			}
			today = value;
		}

		List<String> choices = new ArrayList<>();
		for (LootChoice choice : boss.getLootChoices())
		{
			choices.add(choice.getLabel() + " " + totals.choices.getOrDefault(choice.getKey(), 0));
		}

		return LifetimeView.builder()
			.trips(totals.trips)
			.trackedSince(totals.trackedSince())
			.kills(totals.kills)
			.choiceSummary(String.join(" · ", choices))
			.deaths(totals.deaths)
			.pets(totals.pets)
			.activeMs(totals.activeMs)
			.lootValue(totals.loot)
			.supplyCost(totals.supplies)
			.droppedCost(totals.dropped)
			.deathCost(totals.deathCost)
			.netProfit(totals.loot - totals.supplies - totals.dropped - totals.deathCost)
			.averageKillMs(totals.averageKillMs())
			.lootValueToday(today)
			.netPerTrip(new ArrayList<>(totals.netPerTrip))
			.tripPoints(new ArrayList<>(totals.tripPoints))
			.killsByDay(Collections.unmodifiableMap(new TreeMap<>(totals.killsByDay)))
			.dryness(dryness)
			.polish(polish(boss, history))
			.loot(items(boss, totals.lootItems))
			.lootCategories(lootCategories(boss, totals.lootItems))
			.supplies(perUnit(items(boss, totals.supplyItems), totals.kills, Words.of(boss)))
			.supplyCategories(supplyCategories(totals.supplyItems))
			.dropped(items(boss, totals.droppedItems))
			.allTimeLoot(allTimeLoot(boss, allTime))
			.allTimeLootValue(allTime == null ? 0 : allTimeLootValue(allTime))
			.allTimeLootCategories(allTimeLootCategories(boss, allTime))
			.allTimeSince(allTime == null ? 0 : allTime.getFirstRecordedAt())
			.build();
	}

	/**
	 * A boss's all-time luck on uniques, every mode together, as the Luck card works it out: from RuneLite's records
	 * and the kills tracked since. Null when there are no records, no published rates or no kills.
	 */
	public AllTimePvm.Luck allTimeLuck(BossDefinition boss, BossHistory history, AllTimeCounts allTime)
	{
		if (allTime == null || !boss.hasPublishedRates())
		{
			return null;
		}
		BossHistory tracked = history != null ? history : new BossHistory();
		DrynessView.AllTime all = dryness(boss, tracked, filtered(tracked, null), null, allTime).getAllTime();
		if (all == null || all.getLootKills() <= 0 || all.getExpectedUniques() <= 0)
		{
			return null;
		}
		Map<Double, Integer> chances = all.getUniqueChances();
		if (chances == null || chances.isEmpty())
		{
			// Without each kill's chance, every kill at the average rate
			chances = Collections.singletonMap(all.getExpectedUniques() / all.getLootKills(), all.getLootKills());
		}
		return new AllTimePvm.Luck(boss.getDisplayName(), all.getUniquesReceived(), all.getExpectedUniques(),
			LuckOdds.atMost(chances, all.getUniquesReceived()), LuckOdds.atLeast(chances, all.getUniquesReceived()));
	}

	DrynessView dryness(BossDefinition boss, BossHistory history, List<Trip> trips, String variant,
		AllTimeCounts allTime)
	{
		List<ExpectedDrop> uniqueDrops = new ArrayList<>();
		for (ExpectedDrop drop : boss.getDrops())
		{
			if (drop.getKind() == DropKind.UNIQUE)
			{
				uniqueDrops.add(drop);
			}
		}
		ExpectedDrop petDrop = boss.getPet();

		List<Kill> kills = new ArrayList<>();
		int luckKills = 0;
		int petsFromKills = 0;
		Integer currentKc = null;
		Integer firstTrackedKc = null;
		double expectedAny = 0;
		double expectedPet = 0;
		double[] expected = new double[uniqueDrops.size()];
		// Each kill's chance of any unique, for the exact odds
		Map<Double, Integer> anyChances = new LinkedHashMap<>();
		Map<Integer, List<Integer>> received = new LinkedHashMap<>();
		for (ExpectedDrop drop : uniqueDrops)
		{
			received.put(drop.getItemId(), new ArrayList<>());
		}
		Map<Integer, Integer> trackedLost = new LinkedHashMap<>();

		for (Trip trip : trips)
		{
			for (Kill kill : trip.getKills())
			{
				if (!VariantFilter.matches(kill, variant))
				{
					continue;
				}
				// The dry streak goes by kill count, so only kills on the boss's kill-count scale (not Entry Mode raids)
				boolean onKcScale = boss.countsTowardKillCount(kill);
				if (onKcScale)
				{
					kills.add(kill);
				}
				if (kill.isPet())
				{
					petsFromKills++;
				}
				if (onKcScale && kill.getKillCount() != null)
				{
					currentKc = currentKc == null ? kill.getKillCount() : Math.max(currentKc, kill.getKillCount());
					if (firstTrackedKc == null)
					{
						firstTrackedKc = kill.getKillCount();
					}
				}
				if (!boss.countsForLuck(kill))
				{
					continue;
				}

				// Each kill at its own rate, so "All" mixes variants correctly
				KillContext context = KillContext.of(kill);
				luckKills++;
				expectedAny += boss.anyUniqueChance(context);
				anyChances.merge(boss.anyUniqueChance(context), 1, Integer::sum);
				expectedPet += petDrop == null ? 0 : petDrop.chance(context);
				for (int i = 0; i < uniqueDrops.size(); i++)
				{
					expected[i] += uniqueDrops.get(i).chance(context);
				}
				for (ItemEntry entry : kill.getLoot())
				{
					List<Integer> kcs = received.get(entry.getItemId());
					if (kcs != null)
					{
						for (long i = 0; i < entry.getQuantity(); i++)
						{
							kcs.add(kill.getKillCount());
						}
					}
				}
				// Uniques a run's screen showed and a death took: rolled, so they count
				if (kill.getLostUniques() != null)
				{
					for (int itemId : kill.getLostUniques())
					{
						List<Integer> kcs = received.get(itemId);
						if (kcs != null)
						{
							kcs.add(kill.getKillCount());
							trackedLost.merge(itemId, 1, Integer::sum);
						}
					}
				}
			}
		}

		int uniquesReceived = 0;
		List<DrynessView.Drop> uniques = new ArrayList<>();
		for (int i = 0; i < uniqueDrops.size(); i++)
		{
			ExpectedDrop drop = uniqueDrops.get(i);
			List<Integer> kcs = received.get(drop.getItemId());
			uniquesReceived += kcs.size();
			uniques.add(new DrynessView.Drop(drop.getItemId(), prices.name(drop.getItemId()),
				averageRate(expected[i], luckKills, drop.chance(KillContext.DEFAULT)), expected[i], kcs.size(), kcs));
		}
		DrynessView.Drop pet = petDrop == null ? null : new DrynessView.Drop(petDrop.getItemId(),
			prices.name(petDrop.getItemId()), averageRate(expectedPet, luckKills, petDrop.chance(KillContext.DEFAULT)),
			expectedPet, petsFromKills, Collections.emptyList());

		Map<Integer, int[]> eggCounts = new LinkedHashMap<>();
		for (int eggId : boss.getEggPetRates().keySet())
		{
			eggCounts.put(eggId, new int[2]);
		}
		for (EggPop pop : history.getEggPops())
		{
			int[] counts = eggCounts.get(pop.getEggItemId());
			if (counts != null)
			{
				counts[0]++;
				counts[1] += pop.isPet() ? 1 : 0;
			}
		}

		List<DrynessView.EggTier> tiers = new ArrayList<>();
		double noPetFromEggs = 1;
		double eggPetExpected = 0;
		int petsFromEggs = 0;
		for (Map.Entry<Integer, int[]> e : eggCounts.entrySet())
		{
			double rate = boss.getEggPetRates().get(e.getKey());
			tiers.add(new DrynessView.EggTier(e.getKey(), prices.name(e.getKey()), e.getValue()[0], e.getValue()[1], rate));
			noPetFromEggs *= Math.pow(1 - rate, e.getValue()[0]);
			eggPetExpected += e.getValue()[0] * rate;
			petsFromEggs += e.getValue()[1];
		}

		List<Integer> uniqueKcs = new ArrayList<>();
		for (List<Integer> kcs : received.values())
		{
			for (Integer kc : kcs)
			{
				if (kc != null)
				{
					uniqueKcs.add(kc);
				}
			}
		}

		double anyRate = averageRate(expectedAny, luckKills, boss.anyUniqueChance(KillContext.DEFAULT));
		// Without an entered kill count, the game's own dry streak (Theatre of Blood) places your last unique
		Integer lastUniqueKc = history.getLastUniqueKc();
		boolean fromGame = lastUniqueKc == null && history.getGameDryStreak() != null && history.getGameDryStreakKc() != null;
		if (fromGame)
		{
			lastUniqueKc = Math.max(0, history.getGameDryStreakKc() - history.getGameDryStreak());
		}
		// The dry streak counts by kill count, so it needs the all-time count on the same scale as the kills: under All,
		// records of variants with their own kill counts (as the regular Nightmare will have) can't be added up
		boolean oneScale = variant != null || boss.getAllTimeSources().stream().allMatch(source -> source.getVariant() == null)
			|| boss.getAllTimeSources().size() == 1;
		DryStreak.Result streak = DryStreak.compute(kills, boss::countsForLuck,
			kill -> kill.getLoot().stream().anyMatch(e -> boss.isUnique(e.getItemId())),
			lastUniqueKc, allTime == null || !oneScale ? null : allTime.getKillCount());
		// Lost uniques are never in RuneLite's records or the Collection Log: add the tracked ones and those entered for
		// runs before tracking
		Map<Integer, Integer> allLost = new LinkedHashMap<>(trackedLost);
		if (history.getPastLostUniques() != null)
		{
			history.getPastLostUniques().forEach((itemId, count) ->
			{
				if (received.containsKey(itemId))
				{
					allLost.merge(itemId, count, Integer::sum);
				}
			});
		}
		DrynessView.AllTime allTimeView = allTime(boss, uniqueDrops, allTime, kills, currentKc,
			petsFromKills + petsFromEggs, eggPetExpected, variant == null ? allLost : trackedLost);

		// Never had a unique at all (RuneLite's all-time record, this plugin, and no KC entered): the streak is the
		// whole kill count, not just the kills since tracking began
		int since = streak.getSince();
		boolean wholeKillCount = allTimeView != null && allTimeView.getKillCount() != null
			&& allTimeView.getUniquesReceived() == 0 && uniquesReceived == 0 && lastUniqueKc == null;
		if (wholeKillCount)
		{
			since = Math.max(since, allTimeView.getKillCount());
		}

		// RuneLite's record has no uniques beyond the ones whose kill count is known (e.g. your only unique, entered by
		// kill count): the kills before the first one were a dry streak as well
		int knownUniques = DryStreak.knownUniques(uniqueKcs, lastUniqueKc);
		boolean allUniquesKnown = allTimeView != null && knownUniques > 0 && allTimeView.getUniquesReceived() <= knownUniques;

		Integer teamDryStreak = boss.hasTeamDryStreak() ? teamDryStreak(boss, history) : null;

		return DrynessView.builder()
			.words(Words.of(boss))
			.uniqueChances(anyChances)
			.minExpectedForRuck(boss.getMinExpectedForRuckTiers())
			.luckApproximate(boss.isLuckApproximate())
			.ratesPending(!boss.hasPublishedRates())
			.petRateNote(boss.getPetRateNote())
			.luckKills(luckKills)
			.killsSinceUnique(since)
			.sinceFromEnteredKc(streak.isFromEnteredKc() && !fromGame)
			.sinceFromGameCount(streak.isFromEnteredKc() && fromGame)
			.teamDryStreak(teamDryStreak)
			.teamDryStreakFromGame(history.getGameTeamDryStreak() != null)
			.sinceWholeKillCount(wholeKillCount)
			.longestDryStreak(DryStreak.longest(uniqueKcs, lastUniqueKc, since, allUniquesKnown))
			.chanceThisDry(Math.pow(1 - anyRate, since))
			.anyUniqueRate(anyRate)
			.uniquesReceived(uniquesReceived)
			.uniquesLost(trackedLost.values().stream().mapToInt(Integer::intValue).sum())
			.lostByItem(Collections.unmodifiableMap(trackedLost))
			.pastLostUniques(history.getPastLostUniques() == null ? Collections.emptyMap()
				: Collections.unmodifiableMap(new LinkedHashMap<>(history.getPastLostUniques())))
			.expectedUniques(expectedAny)
			.uniques(uniques)
			.pet(pet)
			.eggTiers(tiers)
			.eggPetChance(1 - noPetFromEggs)
			.eggPetExpected(eggPetExpected)
			.petsFromEggs(petsFromEggs)
			.currentKc(currentKc)
			.lastUniqueKc(streak.getLastUniqueKc())
			.firstTrackedKc(firstTrackedKc)
			.enteredLastUniqueKc(history.getLastUniqueKc())
			.allTime(allTimeView)
			.build();
	}

	/**
	 * Raids since anyone in the team got a unique, every mode included as the game counts them: the game's own count
	 * from the last raid it was seen in, plus raids completed since (a unique, yours or a teammate's, resets it).
	 * Without the game's count, it's counted from the raids tracked.
	 */
	private static int teamDryStreak(BossDefinition boss, BossHistory history)
	{
		List<Kill> raids = new ArrayList<>();
		for (Trip trip : history.getTrips())
		{
			raids.addAll(trip.getKills());
		}
		raids.sort(Comparator.comparingLong(Kill::getEndedAt));

		Integer fromGame = history.getGameTeamDryStreak();
		Long seenAt = history.getGameTeamDryStreakAt();
		int count = fromGame != null ? fromGame : 0;
		for (Kill raid : raids)
		{
			if (fromGame != null && seenAt != null && raid.getEndedAt() <= seenAt)
			{
				continue;
			}
			boolean unique = (raid.getTeamUniques() != null && !raid.getTeamUniques().isEmpty())
				|| raid.getLoot().stream().anyMatch(e -> boss.isUnique(e.getItemId()));
			count = unique ? 0 : count + 1;
		}
		return count;
	}

	/**
	 * All-time figures at the default rates: the Loot Tracker doesn't record the variant or party size of a kill.
	 */
	private DrynessView.AllTime allTime(BossDefinition boss, List<ExpectedDrop> uniqueDrops, AllTimeCounts counts,
		List<Kill> trackedKills, Integer trackedKc, int trackedPets, double eggPetExpected, Map<Integer, Integer> lost)
	{
		if (counts == null)
		{
			return null;
		}

		// Past kills at the rates of their mode and a typical team, since the records don't say which. A record shared
		// by several modes (the Theatre of Blood) is counted by each mode's kill count, at that mode's rate
		Map<KillContext, Integer> pastKills = new LinkedHashMap<>();
		int kills = counts.getLootKills();
		if (counts.getVariantKillCounts().isEmpty())
		{
			pastKills.put(boss.pastKillContext(null, pastTeamSize(boss)), kills);
		}
		else
		{
			counts.getVariantKillCounts().forEach((mode, count) -> pastKills.put(boss.pastKillContext(mode, pastTeamSize(boss)), count));
		}

		// The Loot Tracker saves its record some seconds after a drop. Tracked loot kills since its last save aren't
		// in it yet, so add them, or a unique would only show up after the save. Kill counts by mode come from Chat
		// Commands, which already has them
		Map<Integer, Integer> unsaved = new LinkedHashMap<>();
		List<Kill> unsavedKills = new ArrayList<>();
		if (counts.getLastRecordedAt() > 0)
		{
			for (Kill kill : trackedKills)
			{
				if (kill.getEndedAt() > counts.getLastRecordedAt() && boss.countsForLuck(kill))
				{
					if (counts.getVariantKillCounts().isEmpty())
					{
						kills++;
						unsavedKills.add(kill);
					}
					for (ItemEntry entry : kill.getLoot())
					{
						unsaved.merge(entry.getItemId(), (int) entry.getQuantity(), Integer::sum);
					}
				}
			}
		}

		// Tracked kills already in the record are counted at their own rate (their mode and real team size) instead of
		// the typical one; only kills from before tracking use the typical team
		List<Kill> exactKills = new ArrayList<>(unsavedKills);
		if (counts.getLastRecordedAt() > 0)
		{
			for (Kill kill : trackedKills)
			{
				if (kill.getEndedAt() > counts.getLastRecordedAt() || !boss.countsForLuck(kill))
				{
					continue;
				}
				KillContext past = boss.pastKillContext(counts.getVariantKillCounts().isEmpty() ? null : kill.getVariant(),
					pastTeamSize(boss));
				Integer left = pastKills.get(past);
				if (left != null && left > 0)
				{
					pastKills.put(past, left - 1);
					exactKills.add(kill);
				}
			}
		}

		int received = 0;
		double expectedAny = expected(pastKills, exactKills, boss::anyUniqueChance);
		Map<Double, Integer> anyChances = new LinkedHashMap<>();
		pastKills.forEach((context, count) -> anyChances.merge(boss.anyUniqueChance(context), count, Integer::sum));
		for (Kill kill : exactKills)
		{
			anyChances.merge(boss.anyUniqueChance(KillContext.of(kill)), 1, Integer::sum);
		}
		List<DrynessView.Drop> uniques = new ArrayList<>();
		for (ExpectedDrop drop : uniqueDrops)
		{
			double expected = expected(pastKills, exactKills, drop::chance);
			int got = counts.dropped(drop.getItemId()) + unsaved.getOrDefault(drop.getItemId(), 0)
				+ lost.getOrDefault(drop.getItemId(), 0);
			received += got;
			uniques.add(new DrynessView.Drop(drop.getItemId(), prices.name(drop.getItemId()),
				averageRate(expected, kills, drop.chance(KillContext.DEFAULT)), expected, got, Collections.emptyList()));
		}

		ExpectedDrop petDrop = boss.getPet();
		DrynessView.Drop pet = null;
		if (petDrop != null)
		{
			double expected = expected(pastKills, exactKills, petDrop::chance);
			// The Loot Tracker doesn't record every pet, so take the larger count
			pet = new DrynessView.Drop(petDrop.getItemId(), prices.name(petDrop.getItemId()),
				averageRate(expected, kills, petDrop.chance(KillContext.DEFAULT)), expected + eggPetExpected,
				Math.max(counts.dropped(petDrop.getItemId()), trackedPets), Collections.emptyList());
		}

		return DrynessView.AllTime.builder()
			.uniqueChances(anyChances)
			.lootKills(kills)
			// Chat Commands may also be a kill behind
			.killCount(counts.getKillCount() == null ? trackedKc
				: trackedKc == null ? counts.getKillCount() : Integer.valueOf(Math.max(counts.getKillCount(), trackedKc)))
			.firstRecordedAt(counts.getFirstRecordedAt())
			.uniquesReceived(received)
			.uniquesLost(lost.values().stream().mapToInt(Integer::intValue).sum())
			.lostByItem(Collections.unmodifiableMap(new LinkedHashMap<>(lost)))
			.expectedUniques(expectedAny)
			.uniques(uniques)
			.pet(pet)
			.collectionLogReadAt(counts.getCollectionLogReadAt() > 0 ? counts.getCollectionLogReadAt() : null)
			.build();
	}

	private static double expected(Map<KillContext, Integer> pastKills, List<Kill> unsavedKills,
		ToDoubleFunction<KillContext> chance)
	{
		double expected = 0;
		for (Map.Entry<KillContext, Integer> e : pastKills.entrySet())
		{
			expected += e.getValue() * chance.applyAsDouble(e.getKey());
		}
		for (Kill kill : unsavedKills)
		{
			expected += chance.applyAsDouble(KillContext.of(kill));
		}
		return expected;
	}

	/**
	 * The average chance per kill, or the default rate when there are no kills or every kill had it.
	 */
	static double averageRate(double expected, int kills, double defaultRate)
	{
		if (kills == 0)
		{
			return defaultRate;
		}
		double average = expected / kills;
		return Math.abs(average - defaultRate) < 1e-12 ? defaultRate : average;
	}

	private List<PolishView> polish(BossDefinition boss, BossHistory history)
	{
		List<PolishView> views = new ArrayList<>();
		for (int tarnishedId : boss.getTarnishedItems())
		{
			Map<Integer, Integer> outcomes = history.getPolishOutcomes().get(tarnishedId);
			if (outcomes == null || outcomes.isEmpty())
			{
				continue;
			}

			int total = 0;
			List<ItemView> items = new ArrayList<>();
			for (Map.Entry<Integer, Integer> e : outcomes.entrySet())
			{
				int count = e.getValue();
				total += count;
				items.add(new ItemView(e.getKey(), prices.name(e.getKey()), count, count * prices.price(e.getKey()),
					false, false, false, null, 0, null, null));
			}
			items.sort(Comparator.comparingLong(ItemView::getQuantity).reversed());
			views.add(new PolishView(tarnishedId, prices.name(tarnishedId), total, items));
		}
		return views;
	}

	/**
	 * Loot grouped by category, highest value first, with all but the top {@link #MAX_LOOT_CATEGORIES} - 1 folded
	 * into Other when there are more than {@link #MAX_LOOT_CATEGORIES}.
	 */
	List<LootCategory> lootCategories(BossDefinition boss, Collection<ItemEntry> loot)
	{
		return lootCategories(boss, ItemTotals.of(loot));
	}

	private List<LootCategory> lootCategories(BossDefinition boss, ItemTotals loot)
	{
		Map<String, List<ItemTotals.Line>> grouped = new LinkedHashMap<>();
		for (ItemTotals.Line line : loot.lines())
		{
			grouped.computeIfAbsent(lootCategory(boss, line.first.getItemId(), line.first.getPolishedFrom()),
				k -> new ArrayList<>()).add(line);
		}

		List<LootCategory> categories = new ArrayList<>();
		for (Map.Entry<String, List<ItemTotals.Line>> e : grouped.entrySet())
		{
			long value = 0;
			for (ItemTotals.Line line : e.getValue())
			{
				value += line.value;
			}
			categories.add(new LootCategory(e.getKey(), value, items(boss, e.getValue())));
		}
		return foldCategories(categories);
	}

	/**
	 * The boss's drop table group for an item, else a generic one: coins, runes, gear (equipable),
	 * consumables (Eat or Drink) or other.
	 */
	String lootCategory(BossDefinition boss, int itemId, int polishedFrom)
	{
		int canonical = prices.canonicalize(itemId);
		String category = boss.lootCategory(canonical, polishedFrom);
		if (category != null)
		{
			return category;
		}
		if (canonical == ItemID.COINS)
		{
			return LootCategories.COINS;
		}
		if (runeIds.contains(canonical))
		{
			return LootCategories.RUNES;
		}
		if (prices.isEquipable(canonical))
		{
			return LootCategories.GEAR;
		}
		if (prices.isFood(canonical) || prices.isDrinkable(canonical))
		{
			return LootCategories.CONSUMABLES;
		}
		return LootCategories.OTHER;
	}

	static List<LootCategory> foldCategories(List<LootCategory> categories)
	{
		List<LootCategory> named = new ArrayList<>();
		List<ItemView> otherItems = new ArrayList<>();
		long otherValue = 0;
		for (LootCategory category : categories)
		{
			if (LootCategories.OTHER.equals(category.getName()))
			{
				otherItems.addAll(category.getItems());
				otherValue += category.getValue();
			}
			else
			{
				named.add(category);
			}
		}
		named.sort(Comparator.comparingLong(LootCategory::getValue).reversed().thenComparing(LootCategory::getName));

		boolean hasOther = !otherItems.isEmpty();
		if (named.size() + (hasOther ? 1 : 0) > MAX_LOOT_CATEGORIES)
		{
			for (LootCategory folded : named.subList(MAX_LOOT_CATEGORIES - 1, named.size()))
			{
				otherItems.addAll(folded.getItems());
				otherValue += folded.getValue();
			}
			named = new ArrayList<>(named.subList(0, MAX_LOOT_CATEGORIES - 1));
			hasOther = true;
		}
		if (hasOther)
		{
			otherItems.sort(BY_VALUE);
			named.add(new LootCategory(LootCategories.OTHER, otherValue, otherItems));
		}
		return named;
	}

	private List<SupplyCategory> supplyCategories(List<ItemEntry> supplies)
	{
		return supplyCategories(ItemTotals.of(supplies));
	}

	private List<SupplyCategory> supplyCategories(ItemTotals supplies)
	{
		long charges = 0;
		long runes = 0;
		long potions = 0;
		long food = 0;
		long other = 0;
		for (ItemTotals.Line line : supplies.lines())
		{
			ItemEntry entry = line.first;
			long value = line.value;
			if (entry.isCharges())
			{
				charges += value;
			}
			else if (runeIds.contains(entry.getItemId()))
			{
				runes += value;
			}
			else if (entry.isPerDose())
			{
				potions += value;
			}
			else if (prices.isFood(entry.getItemId()))
			{
				food += value;
			}
			else
			{
				other += value;
			}
		}

		List<SupplyCategory> categories = new ArrayList<>();
		addCategory(categories, "Charges", charges);
		addCategory(categories, "Runes", runes);
		addCategory(categories, "Potions", potions);
		addCategory(categories, "Food", food);
		addCategory(categories, "Other", other);
		return categories;
	}

	private static void addCategory(List<SupplyCategory> categories, String name, long value)
	{
		if (value > 0)
		{
			categories.add(new SupplyCategory(name, value));
		}
	}

	private static String chargeNote(BossDefinition boss, ItemEntry entry)
	{
		ChargeType type = ChargeType.forLine(entry.getItemId(), entry.getChargeItemId());
		return type == null ? null : boss.getChargeNote(type);
	}

	/**
	 * What recharges a charge line, e.g. "Blood shard" or "Vial of blood + 300 Blood rune".
	 */
	private String rechargeName(ItemEntry entry)
	{
		ChargeType type = ChargeType.forLine(entry.getItemId(), entry.getChargeItemId());
		if (type != null && type.isBlowpipeDarts())
		{
			return prices.name(entry.getChargeItemId()) + " lost (an Ava's device or Dizana's quiver saves most)";
		}
		if (type == null || type.getComponents().size() == 1)
		{
			return prices.name(entry.getChargeItemId());
		}
		List<String> parts = new ArrayList<>();
		for (ChargeType.Component component : type.getComponents())
		{
			parts.add((component.getQuantity() > 1 ? QuantityFormatter.formatNumber(component.getQuantity()) + " " : "")
				+ prices.name(component.getItemId()));
		}
		return String.join(" + ", parts);
	}

	/**
	 * Adds how much of each supply a kill takes on average, which is what an account that gathers its own supplies
	 * plans by.
	 */
	static List<ItemView> perUnit(List<ItemView> supplies, int kills, Words words)
	{
		if (kills <= 0)
		{
			return supplies;
		}
		List<ItemView> noted = new ArrayList<>(supplies.size());
		for (ItemView item : supplies)
		{
			double each = (double) item.getQuantity() / kills;
			String use = (each < 0.05 ? "Less than 0.1" : "About " + String.format(Locale.ROOT, each >= 100 ? "%,.0f" : "%,.1f", each))
				+ (item.isCharges() ? " charges" : item.isPerDose() ? " doses" : "") + " per " + words.getUnit();
			noted.add(item.withNote(item.getNote() == null ? use : item.getNote() + " " + use + "."));
		}
		return noted;
	}

	private List<ItemView> items(BossDefinition boss, Collection<ItemEntry> entries)
	{
		return items(boss, ItemTotals.of(entries));
	}

	private List<ItemView> items(BossDefinition boss, ItemTotals totals)
	{
		return items(boss, totals.lines());
	}

	/**
	 * Lines for the same item are already combined; pending tarnished drops stay separate.
	 */
	private List<ItemView> items(BossDefinition boss, Iterable<ItemTotals.Line> lines)
	{
		Set<Integer> highlighted = boss.getHighlightedItems();
		List<ItemView> views = new ArrayList<>();
		for (ItemTotals.Line line : lines)
		{
			ItemEntry first = line.first;
			int itemId = first.getItemId();
			views.add(new ItemView(itemId, prices.name(itemId), line.quantity, line.value, first.isPerDose(),
				highlighted.contains(itemId), first.isPending(),
				first.isCharges() ? rechargeName(first) : null, first.getChargesPerItem(),
				first.getPolishedFrom() > 0 ? prices.name(first.getPolishedFrom()) : null,
				first.isCharges() ? chargeNote(boss, first) : null));
		}
		views.sort(BY_VALUE);
		return views;
	}

	/**
	 * What {@link #lifetime(BossDefinition, BossHistory, String, AllTimeCounts, boolean, long, Trip, long)} keeps
	 * between updates.
	 */
	private static final class Cache
	{
		BossDefinition boss;
		BossHistory history;
		String variant;
		long historyVersion = -1;
		int pastTeamSize;
		String tag;
		Trip openTrip;
		LifetimeTotals closed;
		InsightsView insights = InsightsView.EMPTY;
		InsightsView historyInsights = InsightsView.EMPTY;
		Valuation valuation;
		List<Setups.Row> setups = Collections.emptyList();
		OnRateView onRate;
		List<Trip> finished = Collections.emptyList();
		LogForecastView logForecast;
		DrynessView dryness;
		AllTimeCounts allTime;
		int openKills;
	}

	private static final class GoalCache
	{
		BossHistory history;
		long historyVersion = -1;
		long startedAt;
		Trip currentTrip;
		int otherTripsDone;
	}
}
