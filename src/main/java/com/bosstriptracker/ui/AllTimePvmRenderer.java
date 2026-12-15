package com.bosstriptracker.ui;

import static com.bosstriptracker.ui.CardPaint.*;
import static com.bosstriptracker.ui.UiFormat.*;

import com.bosstriptracker.Texts;
import com.bosstriptracker.view.*;
import java.awt.*;
import java.awt.image.*;
import java.time.*;
import java.util.*;
import java.util.List;
import java.util.function.*;
import java.util.stream.*;

/**
 * Draws an {@link AllTimePvm} card in the side panel's style, two columns like the Wrapped card: its sections 300
 * wide, drawn at twice the size. Sections with nothing to say are left out.
 */
final class AllTimePvmRenderer extends CardRenderer {
	/**
	 * What the card is made from, so nobody reads the loot as profit.
	 */
	private static final String SOURCE_NOTE = Texts.get("AllTimePvmRenderer.1");
	private static final String PARTIAL_NOTE = Texts.get("AllTimePvmRenderer.2");
	/**
	 * A boss is marked when the Loot Tracker has fewer of its kills than this share of the game's count.
	 */
	private static final double PARTIAL = 0.9;
	private static final int KILL_ROW = 16;
	private static final int PET_ROW = 26;

	AllTimePvmRenderer(ZoneId zone) {
		super(zone);
	}

	/**
	 * @return the items whose icons {@link #render} draws
	 */
	static Set<Integer> itemIcons(AllTimePvm card) {
		var ids = new LinkedHashSet<Integer>();
		var header = headerBoss(card);
		if (header != null) {
			ids.add(header.getIconItemId());
		}
		card.getTopLoot().forEach(boss -> ids.add(boss.getIconItemId()));
		card.getBiggestDrops().forEach(drop -> ids.add(drop.getItemId()));
		if (card.getTopDrop() != null) {
			ids.add(card.getTopDrop().getItemId());
		}
		ids.addAll(card.getPets());
		ids.remove(0);
		return ids;
	}

	/**
	 * @return the hiscore icons {@link #render} draws: those of bosses this plugin doesn't track
	 */
	static Set<Integer> spriteIcons(AllTimePvm card) {
		var ids = new LinkedHashSet<Integer>();
		var header = headerBoss(card);
		if (header != null) {
			ids.add(header.getIconSpriteId());
		}
		card.getTopLoot().forEach(boss -> ids.add(boss.getIconSpriteId()));
		ids.remove(0);
		return ids;
	}

	/**
	 * @param icons   item id to its icon; may return null for an icon that isn't available
	 * @param sprites a boss's hiscore sprite id to its icon; may return null likewise
	 */
	BufferedImage render(AllTimePvm card, IntFunction<Image> icons, IntFunction<Image> sprites) {
		truncations = 0;
		var best = card.getTopDrop();
		var notes = new ArrayList<String>(List.of(source(card)));
		if (card.getTopLoot().stream().anyMatch(AllTimePvmRenderer::partial)) {
			notes.add(PARTIAL_NOTE);
		}
		return draw(header(card, icons, sprites), measuring -> {
			var blocks = new ArrayList<Block>();
			// The loot on the left and the kills beside it on every card, whichever way round would be shorter
			if (!card.getTopLoot().isEmpty()) {
				Block loot = bossRows("Top bosses by loot", card.getTopLoot().stream()
					.map(boss -> new BossRow(boss.getIconItemId(), boss.getIconSpriteId(), boss.getName(), boss.getLoot(), detail(boss)))
					.collect(Collectors.toList()), icons, sprites);
				blocks.add(new Block(loot.height, loot.painter, CardColumns.LEFT));
			}
			if (!card.getMostKilled().isEmpty()) {
				// With no loot recorded the left column is empty, and the kills may have it
				blocks.add(new Block(24 + card.getMostKilled().size() * KILL_ROW + 4, (g, y) -> drawMostKilled(g, card, y),
					blocks.isEmpty() ? CardColumns.ANY : CardColumns.RIGHT));
			}
			// As on the Wrapped cards: the drops on the left, the highlights and pets on the right
			if (!card.getBiggestDrops().isEmpty()) {
				blocks.add(drops(measuring, card.getBiggestDrops().stream()
					.map(drop -> new DropTiles.Tile(drop.getItemId(), drop.getCount(), drop.total(), drop.getItemName(), drop.getBossName()))
					.collect(Collectors.toList()), icons));
			}
			if (!card.getHighlights().isEmpty()) {
				blocks.add(highlights(card.getHighlights().stream()
					.map(line -> new Highlight(caption(line), line.getName() == null ? "Item" : line.getName(), value(line), color(line)))
					.collect(Collectors.toList())));
			}
			if (!card.getPets().isEmpty()) {
				blocks.add(pets("Pets: " + number(card.getPets().size()), card.getPets(), PET_ROW, icons));
			}
			return blocks;
		}, best == null ? null : new Strip(best.getItemId(), TOP_DROP_CAPTION, best.getItemName(), topDropDetail(best),
			best.getPriceEach()), notes, card.getCreatedAt(), icons);
	}

	/**
	 * Where the card's figures are from and, when the Loot Tracker's oldest record is known, since when its loot is.
	 */
	String source(AllTimePvm card) {
		return String.format(Locale.ROOT, SOURCE_NOTE, card.getSince() == null ? "" : " (loot since " + date(card.getSince()) + ")");
	}

	/**
	 * The Loot Tracker has the loot of clearly fewer kills than the game has counted (a handful missing is not said).
	 */
	static boolean partial(AllTimePvm.Boss boss) {
		return boss.getLootKills() < PARTIAL * boss.kills();
	}

	/**
	 * The header: the boss killed most, the player, and how many kills of how many bosses the card covers.
	 */
	private CardHeader.Content header(AllTimePvm card, IntFunction<Image> icons, IntFunction<Image> sprites) {
		var content = new CardHeader.Content();
		var boss = headerBoss(card);
		content.picture = boss == null ? null : bossIcon(icons, sprites, boss.getIconItemId(), boss.getIconSpriteId());
		content.title = CardPaint.TITLE_PREFIX + AllTimePvm.TITLE;
		content.player(card.getPlayerName());
		// With the game's own counts, when it has sent them, the pets go with the short figures in one row and the
		// long ones in the other; without them, the pets end the second row
		boolean game = card.getCombatTasks() > 0 || card.getLogSlots() > 0;
		String pets = number(card.getPets().size());
		content.add("Boss kills", number(card.getKills()), null);
		content.add("Bosses", number(card.getBosses()), null);
		if (game) {
			content.add("Pets", pets, null);
		}
		if (card.getCombatTasks() > 0) {
			content.add("Combat tasks", number(card.getCombatTasks()), null);
		}
		content.firstRow = content.captions.size();
		content.add("All loot", gp(card.getLoot()), profitColor(card.getLoot()));
		content.add("Kills with loot", number(card.getLootKills()), null);
		if (!game) {
			content.add("Pets", pets, null);
		}
		if (card.getLogSlots() > 0) {
			content.add("Log slots", logSlots(card.getLogSlots(), card.getLogSlotsMax()), null);
		}
		return content;
	}

	/**
	 * The boss killed most that has an icon; null for none.
	 */
	static AllTimePvm.Boss headerBoss(AllTimePvm card) {
		for (var bosses : List.of(card.getMostKilled(), card.getTopLoot())) {
			for (var boss : bosses) {
				if (boss.getIconItemId() > 0 || boss.getIconSpriteId() > 0) {
					return boss;
				}
			}
		}
		return null;
	}

	static String caption(AllTimePvm.Highlight line) {
		switch (line.getKind()) {
			case LUCKIEST:
			case DRIEST:
				return String.format(Locale.ROOT, "%s boss · %,d %s, %.1f expected", lucky(line) ? "Luckiest" : "Driest",
					line.getAmount(), line.getAmount() == 1 ? "unique" : "uniques", line.getExpected());
			case LOOT_PER_KILL:
				return "Most loot per kill";
			default:
				return line.getDetail() == null ? "Most of one drop" : "Most of one drop · " + line.getDetail();
		}
	}

	/**
	 * "Top 3%": the share of players with as many kills who are this lucky or luckier; "Driest 4%" likewise, and
	 * "Dry (approx.)" for a boss whose luck is approximate.
	 */
	static String value(AllTimePvm.Highlight line) {
		switch (line.getKind()) {
			case LUCKIEST:
			case DRIEST:
				return luckShare(lucky(line) ? "Top" : "Driest", line.getTail());
			case LOOT_PER_KILL:
				return gp(line.getAmount());
			default:
				return "x" + number(line.getAmount());
		}
	}

	private static boolean lucky(AllTimePvm.Highlight line) {
		return line.getKind() == AllTimePvm.Highlight.Kind.LUCKIEST;
	}

	static Color color(AllTimePvm.Highlight line) {
		switch (line.getKind()) {
			case LUCKIEST:
			case LOOT_PER_KILL:
				return profitColor(1);
			case DRIEST:
				return UiFormat.LOSS;
			case MOST_OF_ONE:
				return UiFormat.UNIQUE_BORDER;
			default:
				return Color.WHITE;
		}
	}

	/**
	 * "4,342 kills · 10K per kill", or "4,342 kills (3,900 with loot) · 10K per kill" when the loot is from fewer kills.
	 */
	static String detail(AllTimePvm.Boss boss) {
		String kills = number(boss.kills()) + (boss.kills() == 1 ? " kill" : " kills");
		return kills + (partial(boss) ? " (" + number(boss.getLootKills()) + " with loot)" : "") + " · "
			+ gp(boss.lootPerKill()) + " per kill";
	}

	private void drawMostKilled(Graphics2D g, AllTimePvm card, int y) {
		card(g, y, 24 + card.getMostKilled().size() * KILL_ROW + 4);
		text(g, bold, TEXT, "Most killed", LEFT, y + 17);
		int row = y + 22;
		for (var boss : card.getMostKilled()) {
			String kills = number(boss.kills());
			int killsWidth = width(g, bold, kills) + 6;
			String best = boss.getPersonalBest() == null ? "" : "PB " + time(boss.getPersonalBest());
			int bestWidth = best.isEmpty() ? 0 : width(g, small, best) + 6;
			String name = fit(g, regular, boss.getName(), RIGHT - LEFT - killsWidth - bestWidth);
			text(g, regular, Color.WHITE, name, LEFT, row + 13);
			if (!best.isEmpty()) {
				text(g, small, UiFormat.MUTED_TEXT, best, LEFT + width(g, regular, name) + 6, row + 13);
			}
			textRight(g, bold, TEXT, kills, RIGHT, row + 13);
			row += KILL_ROW;
		}
	}

	static final String TOP_DROP_CAPTION = "Drop of all-time";

	/**
	 * "Theatre of Blood · x2 received"; what is on the strip beside it is the price of one.
	 */
	static String topDropDetail(AllTimePvm.DropLine drop) {
		return drop.getBossName() + (drop.getCount() > 1 ? " · x" + number(drop.getCount()) + " received" : "");
	}

	/**
	 * "1,045/1,699", or the filled slots alone when the game didn't say how many there are.
	 */
	static String logSlots(int filled, int max) {
		return max > 0 ? number(filled) + "/" + number(max) : number(filled);
	}

	/**
	 * "1:19.2" from 79.2 seconds: to the tenth, as the game gives a best time (a tick is 0.6 s). Past an hour the
	 * seconds alone ("1:02:03"), as a tenth says nothing there.
	 */
	static String time(double seconds) {
		long tenths = Math.max(0, Math.round(seconds * 10));
		long whole = tenths / 10;
		long hours = whole / 3_600;
		long minutes = whole % 3_600 / 60;
		return hours > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, whole % 60)
			: String.format(Locale.ROOT, "%d:%02d.%d", minutes, whole % 60, tenths % 10);
	}
}
