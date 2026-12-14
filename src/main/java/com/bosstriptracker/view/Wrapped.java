package com.bosstriptracker.view;

import static com.bosstriptracker.view.WrappedSection.*;
import static java.lang.Math.*;
import static net.runelite.api.gameval.ItemID.*;

import com.bosstriptracker.*;
import com.bosstriptracker.boss.*;
import com.bosstriptracker.model.*;
import com.bosstriptracker.model.ScreenshotLog.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.function.*;
import java.util.stream.*;
import lombok.*;

/**
 * A year or month of every boss's tracked trips on one card: time, profit, the best and worst of it. Time, costs,
 * deaths and profit are only what this plugin tracked. Loot, kills and unique counts also take in what RuneLite's Loot
 * Tracker has for a boss, tracked here or not, when that record began and ended inside the period (its loot was then
 * all earned in it; the record has no dates for single kills). Rows with nothing to say are left null or empty and not
 * drawn.
 */
@Value
@Builder(toBuilder = true)
public class Wrapped {
	/**
	 * The bosses listed, by loot.
	 */
	public static final int TOP_BOSSES = 8;
	/**
	 * Fighting time a boss needs in the period before its GP/hr can be the best.
	 */
	public static final long MIN_BEST_BOSS_MS = 3_600_000L;
	/**
	 * A dry streak is a highlight when at most this share of players go as long without a unique.
	 */
	public static final double NOTABLE_DRY = 1 / 3.0;
	/**
	 * The most highlights a card lists: the first this many, in {@link WrappedSection}'s order, that are ticked and have
	 * something to say. More would make the image too tall to read once shared.
	 */
	public static final int MAX_HIGHLIGHTS = 8;
	/**
	 * Doses in a full potion: what doses are counted in to say how many potions were drunk.
	 */
	public static final int DOSES = 4;
	/**
	 * A record's kills can run this far short of the kill count and the boss still be new in the period.
	 */
	private static final double NEW_BOSS_SLACK = 0.1;
	/**
	 * The drops a card lists among the most valuable: an even number, so they also sit as rows of tiles.
	 */
	public static final int TOP_DROPS = 6;

	/**
	 * The least likely run of kills without a unique.
	 */
	@Value
	public static class Streak {
		String bossName;
		int kills;
		Words words;
		/**
		 * The chance of going that many kills without a unique.
		 */
		double chance;
	}

	/**
	 * RuneLite's Loot Tracker records, for {@link #of}.
	 */
	@Value
	@AllArgsConstructor
	public static class Records {
		public static final Records NONE = new Records(Collections.emptyList(), id -> 0, id -> id);

		List<AllTimePvm.BossRecord> bosses;
		/**
		 * An item's price today; 0 for one that can't be traded.
		 */
		IntToLongFunction prices;
		/**
		 * A bank note to its item, as the records' drops already are.
		 */
		IntUnaryOperator canonical;
		ToIntFunction<String> itemId;

		public Records(List<AllTimePvm.BossRecord> bosses, IntToLongFunction prices, IntUnaryOperator canonical) {
			this(bosses, prices, canonical, name -> 0);
		}
	}

	/**
	 * A boss's loot in the period, tracked trips and RuneLite's record together.
	 */
	@Value
	public static class LootLine {
		String name;
		/**
		 * The icon of a boss this plugin tracks, else the boss's dearest drop.
		 */
		int iconItemId;
		/**
		 * The boss's icon on the hiscores, drawn in place of the item's when there is one; 0 for a boss this plugin
		 * tracks or one that isn't on the hiscores.
		 */
		int iconSpriteId;
		long loot;
		int kills;
		Words words;
		/**
		 * Time fighting and net profit on tracked trips; 0 for a boss with none.
		 */
		long activeMs, net;
		/**
		 * The kills made on those trips: the only ones the time and the net profit cover.
		 */
		int tracked;

		public long gpPerHour() {
			return TripMath.gpPerHour(net, activeMs);
		}
	}

	/**
	 * One of the optional highlights: what it says is in whichever fields its section uses, the rest left null or 0.
	 */
	@Value
	@Builder
	public static class Fact {
		WrappedSection section;
		/**
		 * The boss, item or other thing it is about.
		 */
		String name;
		/**
		 * A second name, such as the boss an item came from, or a unit ("doses"); {@link WrappedFacts#DAY_OF_MONTH} when
		 * a month card's best month is its most profitable day.
		 */
		String detail;
		int itemId;
		Long at;
		LocalDate day;
		/**
		 * Its figure: coins, a count or milliseconds.
		 */
		long amount;
		Words words;
		/**
		 * A chance, a share or an expected count.
		 */
		double chance;
		LuckTier tier;
		List<String> names;
		/**
		 * A second figure, such as the loot a cost is set against.
		 */
		long other;
		/**
		 * For luck: the share of players this lucky or luckier, negative for the share this dry or drier; 0 in between.
		 */
		double tail;
	}

	/**
	 * One boss's history, for {@link #of}.
	 */
	@Value
	@AllArgsConstructor
	public static class Source {
		BossDefinition boss;
		List<Trip> trips;
		/**
		 * How many of each followed drop the account has ever had, from RuneLite's Loot Tracker and the boss's
		 * Collection Log page; null when neither is known.
		 */
		Map<Integer, Integer> everReceived;

		public Source(BossDefinition boss, List<Trip> trips) {
			this(boss, trips, null);
		}
	}

	@Value
	public static class BossLine {
		String name;
		int iconItemId;
		long activeMs;
		int kills;
		Words words;
		long net;

		public long gpPerHour() {
			return TripMath.gpPerHour(net, activeMs);
		}
	}

	@Value
	public static class TripLine {
		String bossName;
		long startedAt, net;
		LocalDate day;
	}

	/**
	 * A drop or pet received in the period, every one of the item together.
	 */
	@Value
	public static class Drop {
		int itemId;
		/**
		 * Null when the name isn't known.
		 */
		String itemName;
		/**
		 * The boss it came from; null for a pet.
		 */
		String bossName;
		int count;
		/**
		 * What all of them were worth: at the price recorded for those on tracked trips, at today's for those only
		 * RuneLite's Loot Tracker has. 0 for a pet.
		 */
		long value;
	}

	/**
	 * The most valuable single drop of the period.
	 */
	@Value
	public static class DropLine {
		int itemId;
		/**
		 * Null when the name isn't known.
		 */
		String itemName, bossName;
		long value;
		/**
		 * When it dropped and the kill count then, if tracked or imported. Loot Tracker totals have neither.
		 */
		Long at;
		Integer killCount;
	}

	/**
	 * The boss died at most.
	 */
	@Value
	public static class BossDeaths {
		String bossName;
		int deaths;
	}

	String title;
	/**
	 * The period covered: its first day, and the first day after it.
	 */
	LocalDate from;
	LocalDate until;
	boolean year;
	/**
	 * Null when names are turned off or unknown.
	 */
	String playerName;
	/**
	 * When tracking began, if that was inside the period (the card then covers less than all of it); else null.
	 */
	Long trackedSince;
	/**
	 * What the tracked trips' loot is valued at, as a sentence without its full stop ("Tracked loot at the GE price when
	 * it dropped"), for the footnote; null to leave it unsaid.
	 */
	String valuedAt;
	int trips;
	long activeMs;
	/**
	 * "kills" to 1,204, "raids" to 31: each boss's count under its own word, most first.
	 */
	Map<String, Integer> units;
	long loot, costs, net;
	int deaths;
	/**
	 * The account's combat achievement tasks done when the card was made, from the game's own count (not those done in
	 * the period: the game keeps no dates); 0 when it wasn't sent.
	 */
	int combatTasks;
	/**
	 * Loot beyond the tracked trips, and extra kills from whole-period Loot Tracker records.
	 * Loot includes dated imports at current prices with recorded values as a fallback.
	 */
	long recordLoot;
	int recordKills, estimatedWaves, inferredKills;
	/**
	 * From screenshots and Loot Logger (none already counted above): kills, pets and combat tasks done
	 * in the period. 0 without them.
	 */
	int screenshotKills;
	boolean importedLoot, clockOverlap;
	int screenshotPets, tasksGained;
	/**
	 * By loot, most first: the tracked trips', and what RuneLite's records add to them.
	 */
	@Builder.Default
	List<LootLine> lootByBoss = Collections.emptyList();
	/**
	 * The optional highlights that have something to say, in {@link WrappedSection}'s order.
	 */
	@Builder.Default
	List<Fact> facts = Collections.emptyList();
	/**
	 * Highest net GP/hr among bosses with a kill and {@link #MIN_BEST_BOSS_MS} of fighting; null if none.
	 */
	BossLine bestBoss;
	TripLine bestTrip;
	DropLine biggestDrop;
	BossDeaths mostDeaths;
	Streak driest;
	/**
	 * The drops that came to most, every one of an item together, among those worth {@link AllTimePvm#NOTABLE_DROP}
	 * or more each; at most {@link #TOP_DROPS}. The all-time card's list for the period.
	 */
	@Builder.Default
	List<Drop> topDrops = Collections.emptyList();
	List<Drop> pets;
	/**
	 * New Collection Log slots in the period, from the player's screenshots: the most notable first (see withLog), and
	 * how many there were in all.
	 */
	@Builder.Default
	List<Drop> logSlots = Collections.emptyList();
	int logSlotCount;
	/**
	 * The icon of the boss fought longest, for the card's header; 0 for none.
	 */
	int iconItemId;
	long createdAt;

	/**
	 * Tracked loot and the records' together.
	 */
	public long allLoot() {
		return loot + recordLoot;
	}

	/**
	 * Everything completed on tracked trips, whatever each boss counts in.
	 */
	public int trackedKills() {
		return units.values().stream().mapToInt(Integer::intValue).sum();
	}

	public int allKills() {
		return trackedKills() + recordKills + screenshotKills;
	}

	/**
	 * The hardest-won items, in this order, after the megarares: they can't be traded, so their price says nothing.
	 */
	static final int[] PRESTIGE = {INFERNAL_CAPE, DIZANAS_QUIVER_UNCHARGED, DT2_SANGUINE_TORVA_KIT,
		PURIFYING_SIGIL_TOP, PURIFYING_SIGIL_MIDDLE, PURIFYING_SIGIL_BOTTOM, PURIFYING_SIGIL_LEFT,
		PURIFYING_SIGIL_RIGHT};
	static final long MEGARARE = 100_000_000;
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

	/**
	 * Adds the period's new Collection Log slots from the player's screenshots, by the item name each gives: megarares
	 * (by price), then {@link #PRESTIGE}, the account's pets (from RuneLite's Chat Commands; also added to the pets), and
	 * the rest by price. The slots take the place of the new log slots highlight.
	 *
	 * @param tradeable an item's id by its name, for items on the Grand Exchange; 0 for any other
	 */
	public Wrapped withLog(ScreenshotLog shots, WrappedPeriod period, int[] owned, IntFunction<String> names,
		ToIntFunction<String> tradeable, IntToLongFunction prices) {
		List<ScreenshotLog.Slot> slots = shots == null ? Collections.emptyList() : shots.slotsIn(period::contains);
		if (slots.isEmpty()) {
			return this;
		}
		int prestige = PRESTIGE.length;
		List<Integer> special = IntStream.concat(Arrays.stream(PRESTIGE), Arrays.stream(owned == null ? new int[0] : owned)).boxed()
			.collect(Collectors.toList());
		var found = new ArrayList<Drop>();
		var allPets = new ArrayList<Drop>(pets);
		for (var slot : slots) {
			int item = special.stream().filter(id -> slot.getItem().equalsIgnoreCase(names.apply(id))).findFirst()
				.orElseGet(() -> tradeable.applyAsInt(slot.getItem()));
			if (item > 0) {
				// Under the name: the day (with the KC of the boss kill screenshotted just before it), then on a line of
				// its own where an end-game item or skilling pet comes from (text.properties), else that boss
				String from = Texts.get("logFrom." + slot.getItem().toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", "_"));
				String caption = LocalDate.parse(slot.getDay()).format(DAY) + (!from.isEmpty() ? "\n" + from
					: slot.getKc() == null ? "" : String.format(Locale.ENGLISH, " · KC %,d\n%s", slot.getKc(), slot.getBoss()));
				if (special.indexOf(item) >= prestige && allPets.stream().noneMatch(p -> p.getItemId() == item)) {
					allPets.add(new Drop(item, slot.getItem(), null, 1, 0));
				}
				found.add(new Drop(item, slot.getItem(), caption, 1, prices.applyAsLong(item)));
			}
		}
		ToIntFunction<Drop> rank = drop -> {
			int at = special.indexOf(drop.getItemId());
			return drop.getValue() >= MEGARARE ? 0 : at < 0 ? 100 : at < prestige ? 1 + at : 50;
		};
		found.sort(Comparator.comparingInt(rank).thenComparing(Comparator.comparingLong(Drop::getValue).reversed()));
		return toBuilder().pets(allPets).logSlots(AllTimePvm.first(found, TOP_DROPS)).logSlotCount(slots.size())
			.facts(facts.stream().filter(f -> f.getSection() != NEW_LOG_SLOTS).collect(Collectors.toList())).build();
	}

	public int petCount() {
		return max(screenshotPets, pets.stream().mapToInt(Drop::getCount).sum());
	}

	private Fact fact(WrappedSection section) {
		return facts.stream().filter(fact -> fact.getSection() == section).findFirst().orElse(null);
	}

	/**
	 * What a highlight is about, as keys: two highlights that share one tell the same story (the trip that was the
	 * best is also the day that was the best; the supply most was spent on is also the one with most charges used).
	 */
	Set<String> stories(WrappedSection section) {
		var keys = new HashSet<String>();
		var fact = fact(section);
		switch (section) {
			case BEST_TRIP:
				if (bestTrip != null) {
					keys.add("trip:" + bestTrip.getStartedAt());
					keys.add("day:" + bestTrip.getDay());
				}
				break;
			case BIGGEST_DROP:
				if (biggestDrop != null) {
					keys.add("unique:" + biggestDrop.getItemId());
				}
				break;
			case BEST_MONTH:
				if (fact != null && WrappedFacts.DAY_OF_MONTH.equals(fact.getDetail())) {
					keys.add("day:" + fact.getDay());
				}
				break;
			case BEST_DAY:
				if (fact != null) {
					keys.add("day:" + fact.getDay());
				}
				break;
			case BEST_TRIP_RATE:
			case BIGGEST_TRIP:
				if (fact != null) {
					keys.add("trip:" + fact.getAt());
				}
				break;
			case MOST_USED_SUPPLY:
			case SUPPLY_BILL:
			case CHARGES_USED:
				if (fact != null) {
					keys.add("item:" + fact.getItemId());
				}
				break;
			case MOST_OF_ONE_UNIQUE:
				if (fact != null) {
					keys.add("unique:" + fact.getItemId());
				}
				break;
			default:
				break;
		}
		return keys;
	}

	/**
	 * The highlights a card lists: of those with something to say, in {@link WrappedSection}'s order, the first
	 * {@link #MAX_HIGHLIGHTS} that don't tell a story an earlier one told. One that repeats gives its place to the next.
	 *
	 * @param available the highlights with something to say
	 */
	public List<WrappedSection> listed(Collection<WrappedSection> available) {
		var ordered = new ArrayList<WrappedSection>(available);
		Collections.sort(ordered);
		var listed = new ArrayList<WrappedSection>();
		// The drop of the period has its own place on the card: no highlight tells its story again
		var told = stories(BIGGEST_DROP);
		for (var section : ordered) {
			var stories = stories(section);
			if (listed.size() < MAX_HIGHLIGHTS && Collections.disjoint(told, stories)) {
				told.addAll(stories);
				listed.add(section);
			}
		}
		return listed;
	}

	/**
	 * @return this card without the sections left off; the totals stay
	 */
	public Wrapped without(Set<WrappedSection> hidden) {
		boolean uniques = hidden.contains(UNIQUES);
		return toBuilder()
			.facts(facts.stream().filter(fact -> !hidden.contains(fact.getSection())).collect(Collectors.toList()))
			.lootByBoss(hidden.contains(LOOT_BY_BOSS) ? Collections.emptyList() : lootByBoss)
			.bestBoss(hidden.contains(BEST_BOSS) ? null : bestBoss)
			.bestTrip(hidden.contains(BEST_TRIP) ? null : bestTrip)
			.biggestDrop(hidden.contains(BIGGEST_DROP) ? null : biggestDrop)
			.mostDeaths(hidden.contains(MOST_DEATHS) ? null : mostDeaths)
			.driest(hidden.contains(DRIEST_STREAK) ? null : driest)
			.topDrops(uniques ? Collections.emptyList() : topDrops)
			.pets(uniques ? Collections.emptyList() : pets)
			.logSlots(hidden.contains(NEW_LOG_SLOTS) ? Collections.emptyList() : logSlots).build();
	}

	/**
	 * @param sources   every boss with its trips
	 * @param records   RuneLite's Loot Tracker records; those wholly inside the period add their loot, kills and uniques
	 * @param shots     optional dated kills and loot, log slots, combat tasks and pets from the local import
	 * @param itemNames an item's name, for the biggest drop and the highlights; may return null
	 * @param food      whether an item is food, for the most used food or potion
	 * @return the card, or null when the period has fewer finished trips than it needs
	 */
	public static Wrapped of(List<Source> sources, Records records, ScreenshotLog shots, WrappedPeriod period, ZoneId zone,
		String playerName, long now, IntFunction<String> itemNames, IntPredicate food) {
		var tracked = sources.stream().map(Source::getBoss).collect(Collectors.toSet());
		var lootLines = new LinkedHashMap<String, LootTally>();
		for (var record : records.getBosses()) {
			if (period.covers(record.getFirst(), record.getLast(), zone)) {
				var boss = bossOf(record, tracked);
				String name = boss == null ? record.getName() : boss.getDisplayName();
				var line = lootLines.computeIfAbsent(name, LootTally::new);
				line.boss = boss;
				line.record = record;
				line.window(record.getFirst(), record.getLast(), zone);
				line.first = day(record.getFirst(), zone).getMonthValue();
				line.last = day(record.getLast(), zone).getMonthValue();
			}
		}
		long firstEver = Long.MAX_VALUE;
		int trips = 0;
		long activeMs = 0;
		long loot = 0;
		long costs = 0;
		int deaths = 0;
		var units = new LinkedHashMap<String, Integer>();
		var bosses = new ArrayList<BossLine>();
		TripLine bestTrip = null;
		DropLine biggestDrop = null;
		BossDeaths mostDeaths = null;
		Streak driest = null;
		var uniques = new LinkedHashMap<Integer, UniqueTally>();
		var drops = new LinkedHashMap<Integer, UniqueTally>();
		var pets = new LinkedHashMap<Integer, Integer>();

		for (var source : sources) {
			var boss = source.getBoss();
			var words = Words.of(boss);
			var inPeriod = new ArrayList<Trip>();
			for (var trip : source.getTrips()) {
				firstEver = min(firstEver, trip.getStartedAt());
				if (!trip.isOpen() && period.contains(day(trip.getStartedAt(), zone))) {
					inPeriod.add(trip);
				}
			}
			if (inPeriod.isEmpty()) {
				continue;
			}
			var mine = lootLines.computeIfAbsent(boss.getDisplayName(), LootTally::new);
			mine.boss = boss;
			mine.iconItemId = boss.getIconItemId();
			mine.words = words;
			inPeriod.sort(Comparator.comparingLong(Trip::getStartedAt));

			long bossMs = 0;
			long bossNet = 0;
			int bossKills = 0;
			int bossDeaths = 0;
			for (var trip : inPeriod) {
				long net = TripMath.netProfit(trip);
				long tripLoot = TripMath.lootValue(trip);
				trips++;
				bossMs += trip.getActiveMs();
				bossNet += net;
				bossKills += trip.getKills().size();
				loot += tripLoot;
				mine.loot += tripLoot;
				costs += TripMath.totalCost(trip);
				deaths += trip.getDeaths().size();
				bossDeaths += trip.getDeaths().size();
				if (!trip.getKills().isEmpty() && (bestTrip == null || net > bestTrip.getNet())) {
					bestTrip = new TripLine(boss.getDisplayName(), trip.getStartedAt(), net, day(trip.getStartedAt(), zone));
				}
				int month = day(trip.getStartedAt(), zone).getMonthValue();
				for (var kill : trip.getKills()) {
					boolean covered = mine.record != null && kill.getEndedAt() >= mine.record.getFirst() - SAVE_LAG * 1000L
						&& kill.getEndedAt() <= mine.record.getLast();
					mine.kc.track(month, 1, covered);
					for (var entry : kill.getLoot()) {
						int id = records.getCanonical().applyAsInt(entry.getItemId());
						long value = entry.totalValue();
						if (value <= 0) {
							continue;
						}
						mine.quantity(id).track(month, entry.getQuantity(), covered);
						if (biggestDrop == null || value > biggestDrop.getValue()) {
							biggestDrop = new DropLine(entry.getItemId(), itemNames.apply(entry.getItemId()),
								boss.getDisplayName(), value, kill.getEndedAt() > 0 ? kill.getEndedAt() : null, kill.getKillCount());
						}
						drops.computeIfAbsent(id, UniqueTally::new)
							.add(boss.getDisplayName(), (int) entry.getQuantity(), value);
						if (boss.isUnique(entry.getItemId())) {
							uniques.computeIfAbsent(entry.getItemId(), UniqueTally::new)
								.add(boss.getDisplayName(), (int) entry.getQuantity(), value);
						}
					}
					var pet = boss.getPet();
					if (kill.isPet() && pet != null) {
						pets.merge(pet.getItemId(), 1, Integer::sum);
					}
				}
			}
			mine.kills = bossKills;
			mine.tracked = bossKills;
			mine.activeMs = bossMs;
			mine.net = bossNet;
			activeMs += bossMs;
			if (bossDeaths > 0 && (mostDeaths == null || bossDeaths > mostDeaths.getDeaths())) {
				mostDeaths = new BossDeaths(boss.getDisplayName(), bossDeaths);
			}
			if (bossKills > 0) {
				units.merge(words.units(), bossKills, Integer::sum);
			}
			bosses.add(new BossLine(boss.getDisplayName(), boss.getIconItemId(), bossMs, bossKills, words, bossNet));

			var streak = driest(boss, inPeriod);
			if (streak != null && (driest == null || streak.getChance() < driest.getChance())) {
				driest = streak;
			}
		}
		// RuneLite's records that fall wholly inside the period: what they hold beyond the tracked trips
		long recordLoot = 0;
		int estimatedWaves = 0;
		for (var line : lootLines.values()) {
			AllTimePvm.BossRecord record = line.record;
			if (record == null) {
				continue;
			}
			BossDefinition boss = line.boss;
			String name = line.name;
			if (boss != null) {
				line.iconItemId = boss.getIconItemId();
				line.words = Words.of(boss);
			}
			else {
				line.iconSpriteId = record.getIconSpriteId();
			}
			int extraKills = (int) line.kc.reserve(record.getKills() * line.units());
			long extraLoot = 0;
			long dearest = 0;
			for (var drop : record.getDrops().entrySet()) {
				int itemId = drop.getKey();
				long price = records.getPrices().applyAsLong(itemId);
				long extra = line.quantity(itemId).reserve(price > 0 ? drop.getValue() : 0);
				if (extra <= 0) {
					continue;
				}
				extraLoot += extra * price;
				if (boss != null && boss.isUnique(itemId)) {
					uniques.computeIfAbsent(itemId, UniqueTally::new).add(name, (int) extra, extra * price);
				}
				if (price > dearest) {
					dearest = price;
					if (line.iconItemId == 0 || line.fromDrop) {
						line.iconItemId = itemId;
						line.fromDrop = true;
					}
				}
				if (price > 0) {
					if (biggestDrop == null || price > biggestDrop.getValue()) {
						biggestDrop = new DropLine(itemId, itemNames.apply(itemId), name, price, null, null);
					}
					drops.computeIfAbsent(itemId, UniqueTally::new).add(name, (int) extra, extra * price);
				}
			}
			line.loot += extraLoot;
			line.kills += extraKills;
			line.extra = extraKills;
			line.reported = record.getKills() * line.units();
			line.reports.reserve(line.reported);
			if (line.units() > 1) {
				estimatedWaves += extraKills;
			}
			recordLoot += extraLoot;
		}
		// The screenshots' kills beyond the tracked ones, where RuneLite's record hasn't already added as many
		Predicate<LocalDate> days = period::contains;
		boolean importedLoot = false;
		Fact shotMilestone = null;
		Map<String, int[]> shotBosses = shots == null ? Collections.emptyMap() : shots.killsIn(days);
		String key = period.getFrom().toString().substring(0, period.isYear() ? 4 : 7);
		for (var shot : shotBosses.entrySet()) {
			if (shots.resetIn(shot.getKey(), key)) {
				continue;
			}
			var line = lineOf(shot.getKey(), true, records, tracked, lootLines);
			int[] k = shot.getValue();
			for (int at : WrappedFacts.MILESTONES) {
				if (at >= k[1] && at <= k[2] && (shotMilestone == null || at > shotMilestone.getAmount())) {
					shotMilestone = Fact.builder().section(KC_MILESTONE).name(line.name).amount(at).words(line.words)
						.build();
				}
			}
		}
		for (var entry : imports(shots, days, records, tracked, lootLines, key)) {
			var line = entry.getKey().line;
			int month = entry.getKey().month;
			String name = line.name;
			BossDefinition boss = line.boss;
			var source = entry.getValue();
			importedLoot |= !source.getItems().isEmpty();
			int count = source.getKills() * line.units();
			line.reported += (int) line.include(line.reports, month, count, source, 0);
			int added = (int) line.include(line.kc, month, count, source, 0);
			line.kills += added;
			if (line.units() > 1) {
				estimatedWaves += added;
			}
			for (var item : source.getItems().entrySet()) {
				int id = item.getKey();
				var amount = item.getValue();
				long price = records.getPrices().applyAsLong(id);
				if (price <= 0) {
					price = amount.getValue() / amount.getQuantity();
				}
				if (price <= 0 || name == null && price < AllTimePvm.NOTABLE_DROP) {
					continue;
				}
				var tally = drops.computeIfAbsent(id, UniqueTally::new);
				long extra = name == null ? amount.getQuantity() - tally.count
					: line.include(line.quantity(id), month, amount.getQuantity(), source, id);
				if (extra > 0) {
					long value = extra * price;
					tally.add(name, (int) extra, value);
					recordLoot += value;
					line.loot += value;
					if (boss != null && boss.isUnique(id)) {
						uniques.computeIfAbsent(id, UniqueTally::new).add(name, (int) extra, value);
					}
				}
				if (biggestDrop == null || extra > 0 && price > biggestDrop.getValue() || (biggestDrop.getAt() == null
					&& id == biggestDrop.getItemId() && price == biggestDrop.getValue() && name != null)) {
					long at = LocalDate.parse(amount.getDay()).atStartOfDay(zone).toInstant().toEpochMilli();
					biggestDrop = new DropLine(id, itemNames.apply(id), name, price, at, amount.getKc());
				}
			}
		}
		// A dated KC span is a lower bound, not another source to add. Never extrapolate across a period boundary.
		int inferredKills = 0;
		if (shots != null) {
			for (var entry : shots.ranges(period.isYear()).entrySet()) {
				var range = entry.getValue().get(key);
				if (range == null || range.span() == 0) {
					continue;
				}
				String name = entry.getKey();
				var line = lineOf(name, range.pictured > 0, records, tracked, lootLines);
				if (line == null || line.units() != 1) {
					continue;
				}
				int before = line.kills;
				line.reconcile(range, entry.getValue(), key);
				inferredKills += max(0, line.kills - before);
			}
		}
		int recordKills = 0;
		int shotKills = 0;
		for (var line : lootLines.values()) {
			recordKills += line.extra;
			shotKills += line.kills - line.tracked - line.extra;
		}
		if (trips < period.getMinTrips() && lootLines.values().stream().mapToInt(line -> line.reported).sum() < period.minKills()) {
			return null;
		}

		var facts = new ArrayList<Fact>(WrappedFacts.of(sources, period, zone, itemNames, food));
		var milestone = facts.stream().filter(f -> f.getSection() == KC_MILESTONE).findFirst().orElse(null);
		if (shotMilestone != null && (milestone == null || shotMilestone.getAmount() > milestone.getAmount())) {
			facts.remove(milestone);
			facts.add(shotMilestone);
		}
		// Bosses whose record began in the period, and holds about every kill the game has counted: first killed in it
		List<String> fresh = records.getBosses().stream()
			.filter(record -> record.getFirst() > 0 && period.contains(day(record.getFirst(), zone)) && (record.getKillCount() == null
				|| record.getKillCount() <= record.getKills() * recordUnits(record, tracked) * (1 + NEW_BOSS_SLACK)))
			.sorted(Comparator.comparingInt(AllTimePvm.BossRecord::getKills).reversed().thenComparing(AllTimePvm.BossRecord::getName))
			// Under the Loot Tracker's own name: Phosani's Nightmare and The Nightmare are two records of one boss here
			.map(AllTimePvm.BossRecord::getName)
			.collect(Collectors.toList());
		if (!fresh.isEmpty()) {
			facts.add(Fact.builder().section(NEW_BOSSES).names(fresh).amount(fresh.size()).build());
		}
		if (costs > 0 && loot > 0) {
			facts.add(Fact.builder().section(RETURN_ON_SUPPLIES).amount(costs).other(loot).chance((double) loot / costs)
				.build());
		}
		uniques.values().stream().filter(unique -> unique.count > 1)
			.max(Comparator.<UniqueTally>comparingInt(unique -> unique.count).thenComparingLong(unique -> unique.value))
			.ifPresent(most -> facts.add(Fact.builder().section(MOST_OF_ONE_UNIQUE).itemId(most.itemId)
				.name(itemNames.apply(most.itemId)).detail(most.bossName).amount(most.count).build()));
		facts.sort(Comparator.comparing(Fact::getSection));

		// One list of the bosses: what each gave, and for those on tracked trips how long it took
		List<LootLine> lootByBoss = new ArrayList<>();
		for (var line : lootLines.values()) {
			if (line.loot > 0 || line.activeMs > 0 || line.kills > 0) {
				lootByBoss.add(new LootLine(line.name, line.iconItemId, line.iconSpriteId, line.loot, line.kills, line.words,
					line.activeMs, line.net, line.tracked));
			}
		}
		lootByBoss.sort(Comparator.comparingLong(LootLine::getLoot).reversed()
			.thenComparing(Comparator.comparingLong(LootLine::getActiveMs).reversed())
			.thenComparing(Comparator.comparingInt(LootLine::getKills).reversed()).thenComparing(LootLine::getName));
		lootByBoss = AllTimePvm.first(lootByBoss, TOP_BOSSES);

		BossLine bestBoss = null;
		for (var boss : bosses) {
			if (boss.getKills() > 0 && boss.getActiveMs() >= MIN_BEST_BOSS_MS
				&& (bestBoss == null || boss.gpPerHour() > bestBoss.gpPerHour())) {
				bestBoss = boss;
			}
		}
		bosses.sort(Comparator.comparingLong(BossLine::getActiveMs).reversed());
		var topDrops = new ArrayList<Drop>();
		for (var drop : drops.values()) {
			// As the all-time card lists them: a drop worth remembering apiece, never an amount of coins or supplies
			if (drop.value >= AllTimePvm.NOTABLE_DROP * max(1, drop.count)) {
				topDrops.add(new Drop(drop.itemId, itemNames.apply(drop.itemId), drop.bossName, drop.count, drop.value));
			}
		}
		// By what all of an item came to
		topDrops.sort(Comparator.comparingLong(Drop::getValue).reversed().thenComparingInt(Drop::getItemId));
		var petDrops = new ArrayList<Drop>();
		pets.forEach((itemId, count) -> petDrops.add(new Drop(itemId, itemNames.apply(itemId), null, count, 0)));
		var sortedUnits = new LinkedHashMap<String, Integer>();
		units.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
			.forEach(e -> sortedUnits.put(e.getKey(), e.getValue()));

		return Wrapped.builder()
			.title(period.title()).from(period.getFrom()).until(period.getUntil()).year(period.isYear())
			.playerName(playerName)
			.trackedSince(firstEver != Long.MAX_VALUE && period.contains(day(firstEver, zone)) ? firstEver : null)
			.trips(trips).activeMs(activeMs).units(sortedUnits).loot(loot).costs(costs).net(loot - costs)
			.deaths(deaths).recordLoot(recordLoot).recordKills(recordKills).estimatedWaves(estimatedWaves)
			.clockOverlap(lootLines.values().stream().anyMatch(line -> line.shift > 0))
			.inferredKills(inferredKills).screenshotKills(shotKills).importedLoot(importedLoot)
			.screenshotPets(shots == null ? 0 : ScreenshotLog.countIn(shots.getPets(), days))
			.tasksGained(shots == null ? 0 : ScreenshotLog.countIn(shots.getTasks(), days))
			.lootByBoss(lootByBoss).facts(facts).bestBoss(bestBoss).bestTrip(bestTrip)
			.biggestDrop(biggestDrop).mostDeaths(mostDeaths).driest(driest)
			.topDrops(AllTimePvm.first(topDrops, TOP_DROPS)).pets(petDrops)
			.iconItemId(bosses.isEmpty() ? 0 : bosses.get(0).getIconItemId()).createdAt(now).build();
	}

	// Loot Tracker saves a batch up to five minutes after its first kill, plus the time the save itself takes.
	private static final int SAVE_LAG = 6 * 60;

	// File names and log lines use the local clock, with one-second precision.
	private static long localSeconds(long millis, ZoneId zone) {
		return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone).toEpochSecond(ZoneOffset.UTC);
	}

	/** Two lower bounds: monthly maxima across sources, and the snapshot plus
	 * everything provably outside it. Never add a snapshot to overlapping evidence. */
	private static final class Quantity {
		final long[] months = new long[13];
		final long[] outside = new long[13];
		long total, floor;

		void track(int month, long n, boolean covered) {
			total += n;
			months[month] += n;
			if (!covered) {
				outside[month] += n;
				floor += n;
			}
		}

		long reserve(long n) {
			floor += n;
			return max(0, floor - total);
		}

		long include(int month, long n, long beyond) {
			long before = max(total, floor);
			total += max(0, n - months[month]);
			floor += max(0, beyond - outside[month]);
			months[month] = max(months[month], n);
			outside[month] = max(outside[month], beyond);
			return max(total, floor) - before;
		}
	}

	/**
	 * One unique's count and worth in the period, from whichever bosses gave it.
	 */
	@RequiredArgsConstructor
	private static final class UniqueTally {
		final int itemId;
		String bossName;
		int count;
		long value;

		void add(String boss, int quantity, long worth) {
			count += quantity;
			value += worth;
			if (bossName == null) {
				bossName = boss;
			}
		}
	}

	@RequiredArgsConstructor
	private static final class LootTally {
		final String name;
		int iconItemId, iconSpriteId;
		/**
		 * The icon is the dearest drop, for a boss this plugin has no icon for.
		 */
		boolean fromDrop;
		Words words = Words.KILLS;
		long loot;
		int kills;
		long activeMs, net;
		// An imported kill can qualify a month for a card even when a tracked trip already counted it.
		int reported;
		int tracked, extra;
		Integer lifetime;
		BossDefinition boss;

		AllTimePvm.BossRecord record;
		int first, last;
		long start, end, shift;
		final Quantity kc = new Quantity();
		final Quantity reports = new Quantity();
		final Map<Integer, Quantity> items = new HashMap<>();

		void reconcile(Range range, Map<String, Range> periods, String key) {
			kills = max(kills, range.span());
			reported = max(reported, range.span());
			int limit = max(tracked, limit(range, periods, key));
			kills = min(kills, limit);
			reported = min(reported, limit);
			extra = min(extra, kills - tracked);
		}

		// Only bound reward counts when the last dated KC agrees with Chat Commands.
		int limit(Range range, Map<String, Range> periods, String key) {
			if (lifetime != null && lifetime == range.high && range.span() > 0) {
				int prior = periods.entrySet().stream().filter(e -> e.getKey().compareTo(key) < 0)
					.mapToInt(e -> e.getValue().high).max().orElse(0);
				if (prior < range.low) {
					return range.high - prior;
				}
			}
			return Integer.MAX_VALUE;
		}

		int units() {
			return boss == null ? 1 : boss.recordKillUnits();
		}

		Quantity quantity(int id) {
			return items.computeIfAbsent(id, k -> new Quantity());
		}

		void window(long from, long to, ZoneId zone) {
			shift = 0;
			start = localSeconds(from, zone) - SAVE_LAG;
			end = localSeconds(to, zone);
		}

		// A clock shift is ambiguous. Require an early batch that fits the saved window
		// at one offset, with no counter reset or item outside the saved quantities.
		// Events after the last save always count separately.
		void align(Collection<Loot> months, IntUnaryOperator canonical, AllTimePvm.BossRecord saved) {
			int count = 0;
			var items = new HashMap<Integer, Long>();
			long earliest = start, latestEarly = 0;
			boolean inside = false;
			for (var month : months) {
				for (var event : month.getEvents()) {
					long time = event[0];
					if (time > end) {
						continue;
					}
					if (time <= 0) {
						return;
					}
					if (time < start) {
						earliest = min(earliest, time);
						latestEarly = max(latestEarly, time);
					}
					else {
						inside = true;
					}
					count += event[1];
					for (int i = 2; i < event.length; i += 2) {
						items.merge(canonical.applyAsInt((int) event[i]), event[i + 1], Long::sum);
					}
				}
			}
			long lag = start + SAVE_LAG - earliest;
			long offset = lag / 3600 * 3600;
			// If the log also spans sessions inside the record, require the full ledger to match.
			boolean complete = count == saved.getKills();
			var drops = saved.getDrops();
			if (offset > 0 && offset < 86400 && lag % 3600 <= 300 && latestEarly + offset <= end
				&& (complete ? items.size() >= 2 && items.size() == drops.size()
					: !inside && count >= 2 && count < saved.getKills() && !items.isEmpty())
				&& items.entrySet().stream().allMatch(e -> complete
					? e.getValue().longValue() == drops.getOrDefault(e.getKey(), 0)
					: e.getValue() <= drops.getOrDefault(e.getKey(), 0))) {
				shift = offset;
			}
		}

		boolean beyond(long time) {
			if (time < 0) {
				return -time + 86399 < start || -time > end;
			}
			return time > end || time > 0 && time < start && (time + shift < start || time + shift > end);
		}

		long include(Quantity quantity, int month, long n, Loot source, int id) {
			long beyond = month < first || month > last ? n : source.getOutside().getOrDefault(id, 0L) * (id == 0 ? units() : 1);
			return quantity.include(month, n, beyond);
		}
	}

	@Value
	private static class MonthLoot {
		LootTally line;
		int month;
	}

	private static class MonthCount {
		int logged, pictured, span, snapshot, outsideLogs, outsideShots, tracked;
		AllTimePvm.BossRecord record;
		int limit = Integer.MAX_VALUE;

		int reported() {
			int dated = max(logged, pictured);
			int recorded = snapshot + max(outsideLogs, outsideShots);
			return min(max(limit, tracked), max(span, max(dated, recorded)));
		}
	}

	/** Count dated evidence without pricing items or rendering every historical card on the client thread. */
	static Set<YearMonth> months(List<Source> sources, ScreenshotLog shots, Records records, ZoneId zone) {
		var tracked = sources.stream().map(Source::getBoss).collect(Collectors.toSet());
		var counts = new HashMap<YearMonth, Map<String, MonthCount>>();
		BiFunction<YearMonth, String, MonthCount> at = (date, name) -> counts.computeIfAbsent(date, k -> new HashMap<>())
			.computeIfAbsent(name, k -> new MonthCount());
		var lines = new HashMap<String, LootTally>();
		// The picker and the export use the same merged NPC/event record, including its date span.
		for (var record : records.getBosses()) {
			var date = YearMonth.from(day(record.getFirst(), zone));
			if (WrappedPeriod.month(date).covers(record.getFirst(), record.getLast(), zone)) {
				var boss = bossOf(record, tracked);
				var n = at.apply(date, boss == null ? record.getName() : boss.getDisplayName());
				n.snapshot = record.getKills() * recordUnits(record, tracked);
				n.record = record;
			}
		}
		if (shots != null) {
			shots.ranges(false).forEach((name, periods) -> {
				var line = lineOf(name, shots.getKills().containsKey(name), records, tracked, lines);
				if (line != null) {
					periods.forEach((month, range) -> {
						var date = YearMonth.parse(month);
						var n = at.apply(date, line.name);
						if (n.record != null && n.snapshot < WrappedPeriod.MIN_MONTH_KILLS) {
							line.window(n.record.getFirst(), n.record.getLast(), zone);
							var loot = shots.getLoot().getOrDefault(name, Map.of()).get(month);
							if (loot != null) {
								if (!shots.resetIn(name, month)) {
									line.align(List.of(loot), records.getCanonical(), n.record);
								}
								for (var event : loot.getEvents()) {
									if (line.beyond(event[0])) {
										n.outsideLogs += event[1] * line.units();
									}
								}
							}
							for (int d = 1; d <= date.lengthOfMonth(); d++) {
								n.outsideShots += shots.getShotTimes().getOrDefault(name + "|" + date.atDay(d), List.of())
									.stream().filter(line::beyond).count() * line.units();
							}
						}
						n.pictured += range.pictured * line.units();
						n.logged += range.logged * line.units();
						if (line.units() == 1) {
							n.span = max(n.span, range.span());
							n.limit = min(n.limit, line.limit(range, periods, month));
						}
					});
				}
			});
		}
		for (var source : sources) {
			for (var trip : source.getTrips()) {
				if (!trip.isOpen()) {
					at.apply(YearMonth.from(day(trip.getStartedAt(), zone)), source.getBoss().getDisplayName()).tracked += trip.getKills().size();
				}
			}
		}
		counts.values().removeIf(bosses -> bosses.values().stream().mapToInt(MonthCount::reported).sum() < WrappedPeriod.MIN_MONTH_KILLS);
		return counts.keySet();
	}

	/** Combine modes and noted items within each source before comparing monthly totals. */
	private static List<Map.Entry<MonthLoot, Loot>> imports(ScreenshotLog shots, Predicate<LocalDate> days, Records records,
		Set<BossDefinition> tracked, Map<String, LootTally> lines, String period) {
		if (shots == null) {
			return Collections.emptyList();
		}
		var logged = new LinkedHashMap<MonthLoot, Loot>();
		shots.getLoot().forEach((name, months) -> {
			var dated = new LinkedHashMap<LocalDate, Loot>();
			months.forEach((month, items) -> {
				var date = LocalDate.parse(month + "-01");
				if (days.test(date)) {
					dated.put(date, items);
				}
			});
			var line = dated.isEmpty() ? null : lineOf(name, false, records, tracked, lines);
			if (line == null) {
				return;
			}
			if (line.record != null && !shots.resetIn(name, period)) {
				line.align(dated.values(), records.getCanonical(), line.record);
			}
			dated.forEach((date, items) -> logged.computeIfAbsent(new MonthLoot(line, date.getMonthValue()), k -> new Loot())
				.include(items, records.getCanonical(), line.record == null ? null : line::beyond));
		});
		var pictured = new LinkedHashMap<MonthLoot, Loot>();
		shots.getKills().forEach((name, kills) -> kills.forEach((day, k) -> {
			var date = LocalDate.parse(day);
			if (days.test(date)) {
				var line = lineOf(name, true, records, tracked, lines);
				var source = pictured.computeIfAbsent(new MonthLoot(line, date.getMonthValue()), key -> new Loot());
				source.addKills(k[0]);
				if (line.record != null) {
					long outside = shots.getShotTimes().getOrDefault(name + "|" + day, List.of()).stream().filter(line::beyond).count();
					source.getOutside().merge(0, outside, Long::sum);
				}
			}
		}));
		var all = new Loot();
		var unknown = new HashSet<Integer>();
		for (var drop : shots.dropsIn(days)) {
			int id = records.getItemId().applyAsInt(drop.getItem());
			if (id <= 0) {
				continue;
			}
			id = records.getCanonical().applyAsInt(id);
			var amount = new Amount(drop.getCount(), drop.getValue(), drop.getDay(), drop.getKc());
			all.add(id, amount);
			if (drop.getBoss() == null) {
				unknown.add(id);
			}
			else {
				var line = lineOf(drop.getBoss(), true, records, tracked, lines);
				var source = pictured.computeIfAbsent(new MonthLoot(line, LocalDate.parse(drop.getDay()).getMonthValue()), k -> new Loot());
				source.add(id, amount);
				if (line.beyond(drop.getTime())) {
					source.getOutside().merge(id, amount.getQuantity(), Long::sum);
				}
			}
		}
		// For items without a known boss compare all their screenshots with the whole account's total, last.
		if (!unknown.isEmpty()) {
			all.getItems().keySet().retainAll(unknown);
			pictured.put(new MonthLoot(new LootTally(null), 0), all);
		}
		var result = new ArrayList<Map.Entry<MonthLoot, Loot>>(logged.entrySet());
		result.addAll(pictured.entrySet());
		return result;
	}

	/** Whether a logged name is a boss's: the import keeps no other NPC's loot. */
	public static boolean isBoss(String name, Records records, Set<BossDefinition> tracked) {
		return lineOf(name, false, records, tracked, new HashMap<>()) != null;
	}

	/**
	 * A Boss Kills screenshot identifies a boss by itself. NPC and event logs also contain non-boss loot, so
	 * require a tracked boss, hiscore, record or matching Boss Kills screenshot for them.
	 */
	private static LootTally lineOf(String gameName, boolean anyName, Records records, Set<BossDefinition> tracked,
		Map<String, LootTally> lootLines) {
		String key = AllTimePvm.base(AllTimePvm.key(gameName));
		AllTimePvm.BossRecord record = records.getBosses().stream().filter(r -> AllTimePvm.key(r.getName()).equals(key))
			.findFirst().orElse(null);
		BossDefinition boss = record != null ? bossOf(record, tracked) : tracked.stream()
			.filter(b -> key.equals(AllTimePvm.key(b.getDisplayName()))
				|| b.getAllTimeSources().stream().anyMatch(source -> key.equals(source.getKillCountKey())))
			.findFirst().orElse(null);
		var skill = AllTimePvm.HISCORES.get(key);
		if (boss == null && record == null && skill == null && !anyName) {
			return lootLines.get(gameName);
		}
		String name = boss != null ? boss.getDisplayName() : record != null ? record.getName()
			: skill != null && (key.equals("barrows") || !key.equals(AllTimePvm.key(gameName))) ? skill.getName() : gameName;
		var line = lootLines.computeIfAbsent(name, LootTally::new);
		line.boss = boss;
		line.lifetime = record == null ? null : record.getKillCount();
		if (boss != null) {
			line.iconItemId = boss.getIconItemId();
			line.words = Words.of(boss);
		}
		else if (line.iconItemId == 0) {
			line.iconSpriteId = record != null ? record.getIconSpriteId() : skill == null ? 0 : max(0, skill.getSpriteId());
		}
		return line;
	}

	/**
	 * @return the tracked boss a Loot Tracker record belongs to, or null for a boss this plugin doesn't track
	 */
	private static BossDefinition bossOf(AllTimePvm.BossRecord record, Set<BossDefinition> bosses) {
		for (var boss : bosses) {
			for (var source : boss.getAllTimeSources()) {
				if (record.getRecordKeys().contains(source.getLootTrackerKey())) {
					return boss;
				}
			}
		}
		return null;
	}

	/**
	 * How many kills, raids or delves each kill in a Loot Tracker record stands for.
	 */
	private static int recordUnits(AllTimePvm.BossRecord record, Set<BossDefinition> bosses) {
		var boss = bossOf(record, bosses);
		return boss == null ? 1 : boss.recordKillUnits();
	}

	/**
	 * The calendar day a time falls on.
	 */
	static LocalDate day(long at, ZoneId zone) {
		return Instant.ofEpochMilli(at).atZone(zone).toLocalDate();
	}

	/**
	 * The boss's least likely run of kills that could give a unique and didn't, among these trips; a run still going
	 * at the end counts. Null when nothing went dry.
	 */
	static Streak driest(BossDefinition boss, List<Trip> trips) {
		int run = 0;
		double chance = 1;
		int worstRun = 0;
		double worstChance = 1;
		for (var trip : trips) {
			for (var kill : trip.getKills()) {
				double rate = WrappedFacts.rate(boss, kill);
				if (rate <= 0) {
					continue;
				}
				if (WrappedFacts.hasUnique(boss, kill)) {
					run = 0;
					chance = 1;
					continue;
				}
				run++;
				chance *= 1 - rate;
				if (chance < worstChance) {
					worstChance = chance;
					worstRun = run;
				}
			}
		}
		return worstRun == 0 ? null : new Streak(boss.getDisplayName(), worstRun, Words.of(boss), worstChance);
	}
}
