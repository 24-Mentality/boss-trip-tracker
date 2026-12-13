package com.bosstriptracker.ui;

import static com.bosstriptracker.ui.UiFormat.*;

import com.bosstriptracker.Texts;
import java.util.List;
import com.bosstriptracker.view.*;
import java.awt.*;
import java.awt.image.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/**
 * Draws a {@link Wrapped} card in the side panel's style, its sections 300 wide and drawn at twice the size so the
 * pixel fonts stay sharp, side by side in two columns. Sections with nothing to say are left out.
 */
final class WrappedRenderer extends CardRenderer {
	/**
	 * The same on every card, whether or not the Loot Tracker adds anything to it, so a year's card and a month's read alike.
	 */
	static final String RECORDS_NOTE = Texts.get("WrappedRenderer.1");
	private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH);
	private static final int PET_ROW = 28;

	WrappedRenderer(ZoneId zone) {
		super(zone);
	}

	/**
	 * @return the items whose icons {@link #render} draws
	 */
	static Set<Integer> itemIcons(Wrapped card) {
		Set<Integer> ids = new LinkedHashSet<>();
		ids.add(card.getIconItemId());
		card.getLootByBoss().forEach(boss -> ids.add(boss.getIconItemId()));
		card.getTopDrops().forEach(drop -> ids.add(drop.getItemId()));
		if (card.getBiggestDrop() != null) {
			ids.add(card.getBiggestDrop().getItemId());
		}
		card.getPets().forEach(pet -> ids.add(pet.getItemId()));
		card.getLogSlots().forEach(slot -> ids.add(slot.getItemId()));
		ids.remove(0);
		return ids;
	}

	/**
	 * @return the hiscore icons {@link #render} draws: those of bosses this plugin doesn't track
	 */
	static Set<Integer> spriteIcons(Wrapped card) {
		Set<Integer> ids = new LinkedHashSet<>();
		card.getLootByBoss().forEach(boss -> ids.add(boss.getIconSpriteId()));
		ids.remove(0);
		return ids;
	}

	/**
	 * @param icons   item id to its icon; may return null for an icon that isn't available
	 * @param sprites a boss's hiscore sprite id to its icon; may return null likewise
	 */
	BufferedImage render(Wrapped card, IntFunction<Image> icons, IntFunction<Image> sprites) {
		truncations = 0;
		Wrapped.DropLine drop = card.getBiggestDrop();
		List<String> notes = new ArrayList<>(List.of(RECORDS_NOTE));
		if (card.isImportedLoot() || card.getScreenshotKills() + card.getScreenshotPets() + card.getTasksGained() > 0) {
			notes.add(Texts.get("WrappedRenderer.shots"));
		}
		if (card.getEstimatedWaves() > 0) {
			notes.add(number(card.getEstimatedWaves()) + " waves in All kills are estimated from reward claims.");
		}
		if (card.getInferredKills() > 0) {
			notes.add("Kills inferred from KC gaps: " + number(card.getInferredKills()) + ". Loot may be incomplete.");
		}
		if (card.getTrips() > 0 && !basis(card).isEmpty()) {
			notes.add(basis(card));
		}
		return draw(header(card, icons), measuring -> {
			List<Block> blocks = new ArrayList<>();
			if (!card.getTopDrops().isEmpty()) {
				blocks.add(drops(measuring, tiles(card.getTopDrops()), icons));
			}
			List<Wrapped.Drop> slots = card.getLogSlots();
			if (!slots.isEmpty()) {
				Block log = bossRows("New collection log slots: " + slots.size() + " of " + card.getLogSlotCount(),
					slots.stream().map(slot -> {
						String[] caption = slot.getBossName().split("\n");
						return new BossRow(slot.getItemId(), 0, slot.getItemName(), slot.getValue(),
							caption.length > 1 ? caption[1] : "", caption[0]);
					}).collect(Collectors.toList()), icons, sprites);
				blocks.add(new Block(log.height, log.painter, CardColumns.RIGHT));
			}
			List<Highlight> highlights = highlights(measuring, card);
			if (!highlights.isEmpty()) {
				blocks.add(highlights(highlights));
			}
			if (!card.getPets().isEmpty()) {
				Block pets = pets(petTitle(card), card.getPets().stream().map(Wrapped.Drop::getItemId).collect(Collectors.toList()),
					PET_ROW, icons);
				// Keep pets under drops by default. On a sparse month they can balance a short right column.
				blocks.add(new Block(pets.height, pets.painter));
			}
			if (!card.getLootByBoss().isEmpty()) {
				int spare = blocks.stream().mapToInt(b -> (b.side == CardColumns.RIGHT ? 1 : -1) * (b.height + GAP)).sum();
				Block loot = bossRows(LOOT_TITLE, card.getLootByBoss().stream().limit(bossLimit(spare))
					.map(boss -> new BossRow(boss.getIconItemId(), boss.getIconSpriteId(), boss.getName(), boss.getLoot(), detail(boss)))
					.collect(Collectors.toList()), icons, sprites);
				blocks.add(0, new Block(loot.height, loot.painter, CardColumns.LEFT));
			}
			return blocks;
		}, drop == null ? null : new Strip(drop.getItemId(), dropCaption(card), drop.getItemName(), dropDetail(drop), drop.getValue()),
			notes, card.getCreatedAt(), icons);
	}

	// Use up to half a row of extra height when it makes the columns more even.
	static int bossLimit(int spare) {
		return Math.min(Wrapped.TOP_BOSSES, Math.max(6, (spare - 24 - GAP + BOSS_ROW / 2) / BOSS_ROW));
	}

	static String petTitle(Wrapped card) {
		int shown = card.getPets().size();
		return "Pets: " + card.petCount() + (shown == card.petCount() ? "" : " · " + shown + " identified");
	}

	/**
	 * "Tracked since 30 Sep 2026. Tracked loot at today's GE prices."; empty when the card has neither to say.
	 */
	String basis(Wrapped card) {
		StringBuilder line = new StringBuilder();
		if (card.getTrackedSince() != null) {
			line.append("Tracked since ").append(date(card.getTrackedSince())).append('.');
		}
		if (card.getValuedAt() != null) {
			line.append(line.length() > 0 ? " " : "").append(card.getValuedAt()).append('.');
		}
		return line.toString();
	}

	/**
	 * The header: the boss fought longest, the period and the player, and the card's totals.
	 */
	CardHeader.Content header(Wrapped card, IntFunction<Image> icons) {
		CardHeader.Content content = new CardHeader.Content();
		content.picture = card.getIconItemId() > 0 ? icons.apply(card.getIconItemId()) : null;
		content.title = CardPaint.TITLE_PREFIX + card.getTitle();
		String brief = shortTitle(card.getTitle());
		content.titleShort = brief == null ? null : CardPaint.TITLE_PREFIX + brief;
		content.player(card.getPlayerName());

		boolean none = card.getTrips() == 0;
		if (!none) {
			content.add("PvM time", hours(card.getActiveMs()), null);
		}
		content.add("All kills", (card.getEstimatedWaves() > 0 ? "~" : "") + number(card.allKills()), null);
		if (!none) {
			content.add("Trips", number(card.getTrips()), null);
		}
		if (card.getTasksGained() > 0 || card.getCombatTasks() > 0) {
			content.add("Combat tasks", card.getTasksGained() > 0 ? "+" + number(card.getTasksGained())
				: number(card.getCombatTasks()), null);
		}
		content.add("All loot", card.allLoot() == 0 ? "-" : gp(card.allLoot()),
			card.allLoot() == 0 ? null : profitColor(card.allLoot()));
		if (none) {
			content.add("Pets", number(card.petCount()), null);
			return content;
		}
		content.firstRow = content.captions.size();
		content.add("Tracked loot", gp(card.getLoot()), null);
		content.add("Costs", gp(card.getCosts()), null);
		content.add("Deaths", number(card.getDeaths()), null);
		content.add("Pets", number(card.petCount()), null);
		content.add("Net profit", gp(card.getNet()), profitColor(card.getNet()));
		// When the totals have to go under a very long name and five to a row don't fit: PvM time, All kills, Trips,
		// Combat tasks / All loot, Tracked loot, Costs / Deaths, Pets, Net profit
		content.narrowRows = new int[]{4, 7};
		return content;
	}

	private static List<DropTiles.Tile> tiles(List<Wrapped.Drop> drops) {
		return drops.stream().map(top -> new DropTiles.Tile(top.getItemId(), top.getCount(), top.getValue(), top.getItemName(),
			top.getBossName())).collect(Collectors.toList());
	}

	/**
	 * "Dec 2026 Wrapped" from "December 2026 Wrapped"; null for a title that isn't a month's or is short already.
	 */
	static String shortTitle(String title) {
		String[] words = title.split(" ");
		if (words.length != 3 || words[0].length() <= 3) {
			return null;
		}
		try {
			Month.valueOf(words[0].toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException e) {
			return null;
		}
		return words[0].substring(0, 3) + " " + words[1] + " " + words[2];
	}

	/**
	 * Marked for the footnote on every card, as the header's kills and loot are: the list takes in what the Loot Tracker
	 * has whether or not it adds a boss to this one.
	 */
	static final String LOOT_TITLE = "Loot by boss";

	/**
	 * "1,060 kills · 11h 16m · 42.6M/hr": what was done there, and for a boss on tracked trips the time it took and
	 * the net profit an hour.
	 */
	static String detail(Wrapped.LootLine boss) {
		return (boss.getKills() == 0 ? "none completed" : boss.getWords().count(boss.getKills()))
			+ (boss.getActiveMs() > 0 ? " · " + hours(boss.getActiveMs()) : "")
			+ (boss.getActiveMs() >= Wrapped.MIN_BEST_BOSS_MS ? " · " + gp(boss.gpPerHour()) + "/hr" : "");
	}

	private List<Highlight> highlights(Graphics2D g, Wrapped card) {
		Map<WrappedSection, Highlight> lines = highlightLines(g, card);
		return card.listed(lines.keySet()).stream().map(lines::get).collect(Collectors.toList());
	}

	private Map<WrappedSection, Highlight> highlightLines(Graphics2D g, Wrapped card) {
		Map<WrappedSection, Highlight> lines = new EnumMap<>(WrappedSection.class);
		if (card.getBestBoss() != null) {
			lines.put(WrappedSection.BEST_BOSS, new Highlight("Most profitable boss per hour", card.getBestBoss().getName(),
				gp(card.getBestBoss().gpPerHour()) + "/hr", profitColor(card.getBestBoss().gpPerHour())));
		}
		if (card.getBestTrip() != null) {
			lines.put(WrappedSection.BEST_TRIP, new Highlight("Most profitable trip",
				card.getBestTrip().getBossName() + ", " + day(card.getBestTrip().getStartedAt()),
				gp(card.getBestTrip().getNet()), profitColor(card.getBestTrip().getNet())));
		}
		if (card.getMostDeaths() != null) {
			lines.put(WrappedSection.MOST_DEATHS, new Highlight("Most deaths at one boss", card.getMostDeaths().getBossName(),
				count(card.getMostDeaths().getDeaths(), "death"), Color.WHITE));
		}
		// An ordinary run without a unique is no highlight
		if (card.getDriest() != null && card.getDriest().getChance() <= Wrapped.NOTABLE_DRY) {
			Wrapped.Streak streak = card.getDriest();
			lines.put(WrappedSection.DRIEST_STREAK, new Highlight(
				"Driest streak · 1 in " + odds(streak.getChance()) + " go this long without a unique",
				streak.getBossName(), streak.getWords().count(streak.getKills()), Color.WHITE));
		}
		for (Wrapped.Fact fact : card.getFacts()) {
			Highlight line = highlight(g, card, fact);
			if (line != null) {
				lines.put(fact.getSection(), line);
			}
		}
		return lines;
	}

	private Highlight highlight(Graphics2D g, Wrapped card, Wrapped.Fact fact) {
		String name = fact.getName() != null ? fact.getName() : "Unknown item";
		long n = fact.getAmount();
		switch (fact.getSection()) {
			case DEATHLESS_RUN:
				return new Highlight("Longest run without dying", name, fact.getWords().count(n), Color.WHITE);
			case BEST_DAY:
				return new Highlight("Most profitable day", UiFormat.WEEKDAY.format(fact.getDay()), gp(n), profitColor(n));
			case MOST_USED_SUPPLY:
				return new Highlight("Most used food or potion", name, number(n) + " " + fact.getDetail(), Color.WHITE);
			case NEW_BOSSES:
				// The count goes in the caption: the names get the whole line
				return new Highlight("First killed in " + card.getTitle().replace(" Wrapped", "") + " · "
					+ number(n) + (n == 1 ? " boss" : " bosses"), listed(g, fact.getNames(), RIGHT - LEFT), "", Color.WHITE);
			case LUCK:
				return new Highlight(String.format(Locale.ROOT, "Luck on uniques · %.1f expected", fact.getChance()) + standing(fact.getTail()),
					count(n, "unique"), fact.getTier().getLabel(), tierColor(fact.getTier()));
			case BEST_MONTH:
				// On a month card it is the month's most profitable day
				return fact.getDetail() != null
					? new Highlight("Most profitable day", UiFormat.WEEKDAY.format(fact.getDay()), gp(n), profitColor(n))
					: new Highlight("Most profitable month", MONTH.format(fact.getDay()), gp(n), profitColor(n));
			case BEST_TRIP_RATE:
				return new Highlight("Highest net GP/hr on a trip", name + ", " + day(fact.getAt()), gp(n) + "/hr",
					profitColor(n));
			case BIGGEST_TRIP:
				return new Highlight("Most " + fact.getWords().units() + " in one trip · " + day(fact.getAt()), name,
					fact.getWords().count(n), Color.WHITE);
			case SUPPLY_BILL:
				return new Highlight("Most spent on one supply", name, gp(-n), UiFormat.LOSS);
			case CHARGES_USED:
				return new Highlight("Most charges used", name, count(n, "charge"), Color.WHITE);
			case FAVOURITE_WEAPON:
				return new Highlight("Most used weapon", name, Math.round(fact.getChance() * 100) + "% of hits", Color.WHITE);
			case KC_MILESTONE:
				return new Highlight("KC milestone passed", name, fact.getWords().count(n), Color.WHITE);
			case NEW_LOG_SLOTS:
				return new Highlight("New collection log slots · " + number(n), listed(g, fact.getNames(), RIGHT - LEFT), "",
					Color.WHITE);
			case RETURN_ON_SUPPLIES:
				return new Highlight("Loot for every GP spent", gp(fact.getOther()) + " loot on " + gp(n) + " costs",
					times(fact.getChance()), fact.getChance() >= 1 ? UiFormat.PROFIT : UiFormat.LOSS);
			case MOST_OF_ONE_UNIQUE:
				return new Highlight(fact.getDetail() == null ? "Most of one unique" : "Most of one unique · " + fact.getDetail(),
					fact.getName() != null ? fact.getName() : "Unique", "x" + n, UiFormat.UNIQUE_BORDER);
			case POTIONS_DRUNK:
				return new Highlight("Potions drunk · " + count(n, "dose"), count((n + Wrapped.DOSES - 1) / Wrapped.DOSES, "potion"),
					fact.getOther() > 0 ? number(fact.getOther()) + " food" : "", Color.WHITE);
			case BEST_WEEKDAY:
				return new Highlight("Most profitable weekday", name, gp(n), profitColor(n));
			default:
				return null;
		}
	}

	/**
	 * "1 charge", "1,234 charges".
	 */
	private static String count(long n, String unit) {
		return new Words(unit, "").count(n);
	}

	/**
	 * "14x", or "2.4x" under ten.
	 */
	static String times(double ratio) {
		return ratio >= 10 ? number(Math.round(ratio)) + "x" : String.format(Locale.ROOT, "%.1fx", ratio);
	}

	/**
	 * As many of the names as fit, most important first, then how many more: "Maggot King, Yama +3".
	 */
	private String listed(Graphics2D g, List<String> names, int maxWidth) {
		String text = "";
		for (int i = 0; i < names.size(); i++) {
			String next = text.isEmpty() ? names.get(i) : text + ", " + names.get(i);
			int left = names.size() - i - 1;
			if (i > 0 && CardPaint.width(g, regular, next + (left > 0 ? " +" + left : "")) > maxWidth) {
				return text + " +" + (names.size() - i);
			}
			text = next;
		}
		return text;
	}

	/**
	 * " · top 3%" for luck that few players have, " · driest 12%" for the other end; nothing in between.
	 */
	static String standing(double tail) {
		if (tail == 0) {
			return "";
		}
		return (tail > 0 ? " · top " : " · driest ") + tailPercent(Math.abs(tail)) + "%";
	}

	/**
	 * "Drop of the year*" or "Drop of the month*": it may be one only RuneLite's Loot Tracker has, so it is marked as the
	 * other such figures are.
	 */
	static String dropCaption(Wrapped card) {
		return card.isYear() ? "Drop of the year" : "Drop of the month";
	}

	/**
	 * "Maggot King · KC 1,043 · 7 Dec"; the boss alone for a drop RuneLite's Loot Tracker has no date for.
	 */
	String dropDetail(Wrapped.DropLine drop) {
		StringBuilder detail = new StringBuilder(drop.getBossName() == null ? "" : drop.getBossName());
		if (drop.getKillCount() != null) {
			detail.append(detail.length() > 0 ? " · " : "").append("KC ").append(number(drop.getKillCount()));
		}
		if (drop.getAt() != null) {
			detail.append(detail.length() > 0 ? " · " : "").append(day(drop.getAt()));
		}
		return detail.length() == 0 ? null : detail.toString();
	}

	private String day(long at) {
		return UiFormat.DAY.format(Instant.ofEpochMilli(at).atZone(zone));
	}

	static String odds(double chance) {
		double n = 1 / chance;
		return n < 10 ? String.format(Locale.ROOT, "%.1f", n) : number(Math.round(n));
	}
}
