package com.bosstriptracker.ui;

import lombok.*;
import com.bosstriptracker.Texts;
import java.util.List;
import com.bosstriptracker.view.*;
import java.awt.*;
import java.awt.image.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.function.*;
import net.runelite.client.ui.*;

/**
 * Draws an {@link AllTimePvm} card in the side panel's style, two columns like the Wrapped card: its sections 300
 * wide, drawn at twice the size. Sections with nothing to say are left out.
 */
final class AllTimePvmRenderer extends CardRenderer
{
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

	AllTimePvmRenderer(ZoneId zone)
	{
		super(zone);
	}

	/**
	 * @return the items whose icons {@link #render} draws
	 */
	static Set<Integer> itemIcons(AllTimePvm card)
	{
		Set<Integer> ids = new LinkedHashSet<>();
		AllTimePvm.Boss header = headerBoss(card);
		if (header != null)
		{
			ids.add(header.getIconItemId());
		}
		for (AllTimePvm.Boss boss : card.getTopLoot())
		{
			ids.add(boss.getIconItemId());
		}
		for (AllTimePvm.DropLine drop : card.getBiggestDrops())
		{
			ids.add(drop.getItemId());
		}
		if (card.getTopDrop() != null)
		{
			ids.add(card.getTopDrop().getItemId());
		}
		ids.addAll(card.getPets());
		ids.remove(0);
		return ids;
	}

	/**
	 * @return the hiscore icons {@link #render} draws: those of bosses this plugin doesn't track
	 */
	static Set<Integer> spriteIcons(AllTimePvm card)
	{
		Set<Integer> ids = new LinkedHashSet<>();
		AllTimePvm.Boss header = headerBoss(card);
		if (header != null)
		{
			ids.add(header.getIconSpriteId());
		}
		for (AllTimePvm.Boss boss : card.getTopLoot())
		{
			ids.add(boss.getIconSpriteId());
		}
		ids.remove(0);
		return ids;
	}

	/**
	 * @param icons   item id to its icon; may return null for an icon that isn't available
	 * @param sprites a boss's hiscore sprite id to its icon; may return null likewise
	 */
	BufferedImage render(AllTimePvm card, IntFunction<Image> icons, IntFunction<Image> sprites)
	{
		truncations = 0;
		AllTimePvm.DropLine best = card.getTopDrop();
		List<String> notes = new ArrayList<>(List.of(source(card)));
		if (card.getTopLoot().stream().anyMatch(AllTimePvmRenderer::partial))
		{
			notes.add(PARTIAL_NOTE);
		}
		return draw(header(card, icons, sprites), measuring ->
		{
			List<Block> blocks = new ArrayList<>();
			if (!card.getTopLoot().isEmpty())
			{
				List<BossRow> rows = new ArrayList<>();
				for (AllTimePvm.Boss boss : card.getTopLoot())
				{
					rows.add(new BossRow(boss.getIconItemId(), boss.getIconSpriteId(), boss.getName(), boss.getLoot(), detail(boss)));
				}
				blocks.add(bossRows("Top bosses by loot", rows, icons, sprites));
			}
			if (!card.getMostKilled().isEmpty())
			{
				blocks.add(new Block(24 + card.getMostKilled().size() * KILL_ROW + 4, (g, y) -> drawMostKilled(g, card, y)));
			}
			// As on the Wrapped cards: the drops on the left, the highlights and pets on the right
			if (!card.getBiggestDrops().isEmpty())
			{
				List<DropTiles.Tile> tiles = new ArrayList<>();
				for (AllTimePvm.DropLine drop : card.getBiggestDrops())
				{
					tiles.add(new DropTiles.Tile(drop.getItemId(), drop.getCount(), drop.total(), drop.getItemName(), drop.getBossName()));
				}
				blocks.add(drops(measuring, tiles, icons));
			}
			if (!card.getHighlights().isEmpty())
			{
				List<Highlight> lines = new ArrayList<>();
				for (AllTimePvm.Highlight line : card.getHighlights())
				{
					lines.add(new Highlight(caption(line), line.getName() == null ? "Item" : line.getName(), value(line), color(line)));
				}
				blocks.add(highlights(lines));
			}
			if (!card.getPets().isEmpty())
			{
				blocks.add(pets("Pets: " + number(card.getPets().size()), card.getPets(), PET_ROW, icons));
			}
			return blocks;
		}, best == null ? null : new Strip(best.getItemId(), TOP_DROP_CAPTION, best.getItemName(), topDropDetail(best),
			best.getPriceEach()), notes, card.getCreatedAt(), icons);
	}

	/**
	 * Where the card's figures are from and, when the Loot Tracker's oldest record is known, since when its loot is.
	 */
	String source(AllTimePvm card)
	{
		return String.format(Locale.ROOT, SOURCE_NOTE, card.getSince() == null ? "" : " (loot since " + date(card.getSince()) + ")");
	}

	/**
	 * The Loot Tracker has the loot of clearly fewer kills than the game has counted (a handful missing is not said).
	 */
	static boolean partial(AllTimePvm.Boss boss)
	{
		return boss.getLootKills() < PARTIAL * boss.kills();
	}

	/**
	 * The header: the boss killed most, the player, and how many kills of how many bosses the card covers.
	 */
	private CardHeader.Content header(AllTimePvm card, IntFunction<Image> icons, IntFunction<Image> sprites)
	{
		CardHeader.Content content = new CardHeader.Content();
		AllTimePvm.Boss boss = headerBoss(card);
		content.picture = boss == null ? null : CardPaint.bossIcon(icons, sprites, boss.getIconItemId(), boss.getIconSpriteId());
		content.title = CardPaint.TITLE_PREFIX + AllTimePvm.TITLE;
		content.name = card.getPlayerName() != null ? card.getPlayerName() : CardPaint.BRAND;
		content.named = card.getPlayerName() != null;
		boolean tasks = card.getCombatTasks() > 0;
		boolean slots = card.getLogSlots() > 0;
		List<String> captions = new ArrayList<>();
		List<String> values = new ArrayList<>();
		List<Color> colors = new ArrayList<>();
		if (!tasks && !slots)
		{
			total(captions, values, colors, "Boss kills", number(card.getKills()), null);
			total(captions, values, colors, "Bosses", number(card.getBosses()), null);
			content.firstRow = captions.size();
			total(captions, values, colors, "All loot", UiFormat.gp(card.getLoot()), UiFormat.profitColor(card.getLoot()));
			total(captions, values, colors, "Kills with loot", number(card.getLootKills()), null);
			total(captions, values, colors, "Pets", number(card.getPets().size()), null);
		}
		else
		{
			// The game's own counts, when it has sent them: the short figures in one row, the long ones in the other
			total(captions, values, colors, "Boss kills", number(card.getKills()), null);
			total(captions, values, colors, "Bosses", number(card.getBosses()), null);
			total(captions, values, colors, "Pets", number(card.getPets().size()), null);
			if (tasks)
			{
				total(captions, values, colors, "Combat tasks", number(card.getCombatTasks()), null);
			}
			content.firstRow = captions.size();
			total(captions, values, colors, "All loot", UiFormat.gp(card.getLoot()), UiFormat.profitColor(card.getLoot()));
			total(captions, values, colors, "Kills with loot", number(card.getLootKills()), null);
			if (slots)
			{
				total(captions, values, colors, "Log slots", logSlots(card.getLogSlots(), card.getLogSlotsMax()), null);
			}
		}
		content.captions = captions.toArray(new String[0]);
		content.values = values.toArray(new String[0]);
		content.colors = colors.toArray(new Color[0]);
		return content;
	}

	/**
	 * The boss killed most that has an icon; null for none.
	 */
	static AllTimePvm.Boss headerBoss(AllTimePvm card)
	{
		for (List<AllTimePvm.Boss> bosses : List.of(card.getMostKilled(), card.getTopLoot()))
		{
			for (AllTimePvm.Boss boss : bosses)
			{
				if (boss.getIconItemId() > 0 || boss.getIconSpriteId() > 0)
				{
					return boss;
				}
			}
		}
		return null;
	}

	static String caption(AllTimePvm.Highlight line)
	{
		switch (line.getKind())
		{
			case LUCKIEST:
				return String.format(Locale.ROOT, "Luckiest boss · %,d %s, %.1f expected", line.getAmount(),
					line.getAmount() == 1 ? "unique" : "uniques", line.getExpected());
			case DRIEST:
				return String.format(Locale.ROOT, "Driest boss · %,d %s, %.1f expected", line.getAmount(),
					line.getAmount() == 1 ? "unique" : "uniques", line.getExpected());
			case LOOT_PER_KILL:
				return "Most loot per kill";
			default:
				return line.getDetail() == null ? "Most of one drop" : "Most of one drop · " + line.getDetail();
		}
	}

	/**
	 * "Top 3%": the share of players with as many kills who are this lucky or luckier; "Driest 4%" likewise.
	 */
	static String value(AllTimePvm.Highlight line)
	{
		switch (line.getKind())
		{
			case LUCKIEST:
				return String.format(Locale.ROOT, "Top %d%%", Math.max(1, Math.round(line.getTail() * 100)));
			case DRIEST:
				return String.format(Locale.ROOT, "Driest %d%%", Math.max(1, Math.round(line.getTail() * 100)));
			case LOOT_PER_KILL:
				return UiFormat.gp(line.getAmount());
			default:
				return "x" + number(line.getAmount());
		}
	}

	static Color color(AllTimePvm.Highlight line)
	{
		switch (line.getKind())
		{
			case LUCKIEST:
			case LOOT_PER_KILL:
				return UiFormat.profitColor(1);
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
	static String detail(AllTimePvm.Boss boss)
	{
		String kills = number(boss.kills()) + (boss.kills() == 1 ? " kill" : " kills");
		return kills + (partial(boss) ? " (" + number(boss.getLootKills()) + " with loot)" : "") + " · "
			+ UiFormat.gp(boss.lootPerKill()) + " per kill";
	}

	private void drawMostKilled(Graphics2D g, AllTimePvm card, int y)
	{
		card(g, y, 24 + card.getMostKilled().size() * KILL_ROW + 4);
		CardPaint.text(g, bold, TEXT, "Most killed", LEFT, y + 17);
		int row = y + 22;
		for (AllTimePvm.Boss boss : card.getMostKilled())
		{
			String kills = number(boss.kills());
			int killsWidth = CardPaint.width(g, bold, kills) + 6;
			String best = boss.getPersonalBest() == null ? "" : "PB " + time(boss.getPersonalBest());
			int bestWidth = best.isEmpty() ? 0 : CardPaint.width(g, small, best) + 6;
			String name = fit(g, regular, boss.getName(), RIGHT - LEFT - killsWidth - bestWidth);
			CardPaint.text(g, regular, Color.WHITE, name, LEFT, row + 13);
			if (!best.isEmpty())
			{
				CardPaint.text(g, small, UiFormat.MUTED_TEXT, best, LEFT + CardPaint.width(g, regular, name) + 6, row + 13);
			}
			CardPaint.textRight(g, bold, TEXT, kills, RIGHT, row + 13);
			row += KILL_ROW;
		}
	}

	static final String TOP_DROP_CAPTION = "Drop of all-time";

	/**
	 * "Theatre of Blood · x2 received"; what is on the strip beside it is the price of one.
	 */
	static String topDropDetail(AllTimePvm.DropLine drop)
	{
		return drop.getBossName() + (drop.getCount() > 1 ? String.format(Locale.ROOT, " · x%,d received", drop.getCount()) : "");
	}

	private static void total(List<String> captions, List<String> values, List<Color> colors, String caption, String value, Color color)
	{
		captions.add(caption);
		values.add(value);
		colors.add(color);
	}

	/**
	 * "1,045/1,699", or the filled slots alone when the game didn't say how many there are.
	 */
	static String logSlots(int filled, int max)
	{
		return max > 0 ? number(filled) + "/" + number(max) : number(filled);
	}

	private static String number(long n)
	{
		return String.format(Locale.ROOT, "%,d", n);
	}

	/**
	 * "1:19.2" from 79.2 seconds: to the tenth, as the game gives a best time (a tick is 0.6 s). Past an hour the
	 * seconds alone ("1:02:03"), as a tenth says nothing there.
	 */
	static String time(double seconds)
	{
		long tenths = Math.max(0, Math.round(seconds * 10));
		long whole = tenths / 10;
		long hours = whole / 3_600;
		long minutes = whole % 3_600 / 60;
		return hours > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, whole % 60)
			: String.format(Locale.ROOT, "%d:%02d.%d", minutes, whole % 60, tenths % 10);
	}
}
