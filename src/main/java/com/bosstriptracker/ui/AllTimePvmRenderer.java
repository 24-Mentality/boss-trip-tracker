package com.bosstriptracker.ui;

import com.bosstriptracker.view.AllTimePvm;
import com.bosstriptracker.view.CardShape;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntFunction;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * Draws an {@link AllTimePvm} card in the side panel's style, tall or wide like the Wrapped card: its sections 300
 * wide, drawn at twice the size. Sections with nothing to say are left out.
 */
final class AllTimePvmRenderer
{
	static final int SCALE = 2;
	static final int WIDTH = 300;
	private static final int PAD = 8;
	private static final int GAP = 6;
	private static final int INNER = 8;
	private static final int LEFT = PAD + INNER;
	private static final int RIGHT = WIDTH - PAD - INNER;
	private static final int HIGHLIGHT_ROW = 36;
	private static final int NOTE_LINE = 11;
	/**
	 * Marks a figure that a footnote explains.
	 */
	private static final String NOTED = "*";
	/**
	 * What the card is made from, so nobody reads the loot as profit.
	 */
	private static final String SOURCE_NOTE = "From RuneLite's Loot Tracker%s and Chat Commands. Loot at today's prices, before"
		+ " supplies and other costs.";
	private static final String PARTIAL_NOTE = NOTED + " RuneLite's Loot Tracker recorded only some of these kills. The loot shown is"
		+ " from those.";
	/**
	 * A boss is marked when the Loot Tracker has fewer of its kills than this share of the game's count.
	 */
	private static final double PARTIAL = 0.9;
	private static final int BOSS_ROW = 30;
	private static final int KILL_ROW = 16;
	private static final int PET_CELL = 34;
	private static final int PET_ROW = 26;
	private static final int PETS_PER_ROW = (RIGHT - LEFT) / PET_CELL;

	private static final Color BACKGROUND = ColorScheme.DARK_GRAY_COLOR;
	private static final Color CARD = ColorScheme.DARKER_GRAY_COLOR;
	private static final Color TEXT = ColorScheme.LIGHT_GRAY_COLOR;
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

	private final Font regular = FontManager.getRunescapeFont();
	private final Font bold = FontManager.getRunescapeBoldFont();
	private final Font small = FontManager.getRunescapeSmallFont();
	private final CardHeader header = new CardHeader(regular, bold, small);
	private final ZoneId zone;
	/**
	 * Texts cut short to fit in the last render; a card that fits has none.
	 */
	private int truncations;

	AllTimePvmRenderer(ZoneId zone)
	{
		this.zone = zone;
	}

	int getTruncations()
	{
		return truncations;
	}

	/**
	 * One section of the card: how tall it is and how to draw it at a height.
	 */
	private static final class Block
	{
		final int height;
		final Painter painter;

		Block(int height, Painter painter)
		{
			this.height = height;
			this.painter = painter;
		}
	}

	private interface Painter
	{
		void paint(Graphics2D g, int y);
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
	BufferedImage render(AllTimePvm card, CardShape shape, IntFunction<Image> icons, IntFunction<Image> sprites)
	{
		truncations = 0;
		CardHeader.Content top = header(card, icons, sprites);
		List<Block> blocks = new ArrayList<>();
		if (!card.getTopLoot().isEmpty())
		{
			blocks.add(new Block(24 + card.getTopLoot().size() * BOSS_ROW, (g, y) -> drawTopLoot(g, card, icons, sprites, y)));
		}
		if (!card.getMostKilled().isEmpty())
		{
			blocks.add(new Block(24 + card.getMostKilled().size() * KILL_ROW + 4, (g, y) -> drawMostKilled(g, card, y)));
		}
		if (!card.getBiggestDrops().isEmpty())
		{
			blocks.add(new Block(dropsHeight(card), (g, y) -> drawDrops(g, card, icons, y)));
		}
		if (!card.getHighlights().isEmpty())
		{
			blocks.add(new Block(22 + card.getHighlights().size() * HIGHLIGHT_ROW, (g, y) -> drawHighlights(g, card, y)));
		}
		if (!card.getPets().isEmpty())
		{
			blocks.add(new Block(petsHeight(card.getPets().size()), (g, y) -> drawPets(g, card, icons, y)));
		}
		int[] heights = blocks.stream().mapToInt(block -> block.height).toArray();
		int strip = card.getTopDrop() == null ? 0 : DropTiles.STRIP_HEIGHT + GAP;
		BufferedImage measure = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
		Graphics2D measuring = measure.createGraphics();
		CardColumns layout;
		List<String> notes;
		int headerHeight;
		try
		{
			layout = shape == CardShape.TALL ? CardColumns.tall(heights, GAP)
				: CardColumns.wide(heights, GAP, WIDTH - PAD, PAD,
					columns -> strip + around(notes(measuring, card, width(columns)).size(), header.height(measuring, top, width(columns))));
			notes = notes(measuring, card, width(layout.getColumns()));
			headerHeight = header.height(measuring, top, width(layout.getColumns()));
		}
		finally
		{
			measuring.dispose();
		}
		int width = width(layout.getColumns());
		int height = layout.getHeight() + strip + around(notes.size(), headerHeight);
		BufferedImage image = new BufferedImage(width * SCALE, height * SCALE, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
			g.scale(SCALE, SCALE);
			g.setColor(BACKGROUND);
			g.fillRect(0, 0, width, height);

			truncations += header.draw(g, top, PAD, width);
			int first = PAD + headerHeight + GAP;
			int[] y = new int[layout.getColumns()];
			for (int i = 0; i < blocks.size(); i++)
			{
				int column = layout.columnOf(i);
				Graphics2D inColumn = (Graphics2D) g.create();
				try
				{
					inColumn.translate(column * (WIDTH - PAD), 0);
					blocks.get(i).painter.paint(inColumn, first + y[column]);
				}
				finally
				{
					inColumn.dispose();
				}
				y[column] += blocks.get(i).height + GAP;
			}

			int foot = first + layout.getHeight() + GAP;
			AllTimePvm.DropLine best = card.getTopDrop();
			if (best != null)
			{
				// The drop of all-time closes the card, across all its columns
				truncations += DropTiles.strip(g, regular, bold, small, CARD, icons.apply(best.getItemId()), TOP_DROP_CAPTION,
					best.getItemName() == null ? "Item" : best.getItemName(), topDropDetail(best), best.getPriceEach(), PAD, width - PAD,
					INNER, foot);
				foot += DropTiles.STRIP_HEIGHT + GAP;
			}
			for (String note : notes)
			{
				CardPaint.text(g, small, UiFormat.MUTED_TEXT, note, PAD + 2, foot + 9);
				foot += NOTE_LINE;
			}
			foot += 3;
			CardPaint.brand(g, bold, small, PAD + 2, foot + 13);
			CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, date(card.getCreatedAt()), width - PAD - 2, foot + 13);
		}
		finally
		{
			g.dispose();
		}
		return image;
	}

	private static int width(int columns)
	{
		return columns * (WIDTH - PAD) + PAD;
	}

	/**
	 * What a card is taller than its sections: the header above them, the notes and the last line below.
	 */
	private static int around(int noteLines, int headerHeight)
	{
		return PAD + headerHeight + GAP + GAP + noteLines * NOTE_LINE + 3 + CardPaint.BRAND_LINE + PAD;
	}

	/**
	 * Where the card's figures are from and, when the Loot Tracker's oldest record is known, since when its loot is.
	 */
	String source(AllTimePvm card)
	{
		return String.format(Locale.ROOT, SOURCE_NOTE, card.getSince() == null ? "" : " (loot since " + date(card.getSince()) + ")");
	}

	/**
	 * The lines under the sections: where the card's figures are from, and what the ones marked {@link #NOTED} are.
	 */
	private List<String> notes(Graphics2D g, AllTimePvm card, int width)
	{
		List<String> lines = new ArrayList<>(CardPaint.wrap(g, small, source(card), width - 2 * PAD - 4));
		if (card.getTopLoot().stream().anyMatch(AllTimePvmRenderer::partial))
		{
			lines.addAll(CardPaint.wrap(g, small, PARTIAL_NOTE, width - 2 * PAD - 4));
		}
		return lines;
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
		content.captions = new String[]{"Boss kills", "Bosses", "Loot", "Kills with loot", "Pets"};
		content.values = new String[]{number(card.getKills()), number(card.getBosses()), UiFormat.gp(card.getLoot()),
			number(card.getLootKills()), number(card.getPets().size())};
		content.colors = new Color[]{null, null, UiFormat.profitColor(card.getLoot()), null, null};
		content.firstRow = 2;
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

	/**
	 * One line of the highlights: a small caption, then what it was and its figure.
	 */
	private void drawHighlights(Graphics2D g, AllTimePvm card, int y)
	{
		card(g, y, 22 + card.getHighlights().size() * HIGHLIGHT_ROW);
		CardPaint.text(g, bold, TEXT, "Highlights", LEFT, y + 17);
		int row = y + 22;
		for (AllTimePvm.Highlight line : card.getHighlights())
		{
			String caption = caption(line);
			String what = line.getName() == null ? "Item" : line.getName();
			String value = value(line);
			g.setColor(BACKGROUND);
			g.fillRect(LEFT, row, RIGHT - LEFT, 1);
			CardPaint.text(g, small, ColorScheme.BRAND_ORANGE, fit(g, small, caption, RIGHT - LEFT), LEFT, row + 14);
			int valueWidth = CardPaint.width(g, bold, value) + 6;
			CardPaint.text(g, regular, Color.WHITE, fit(g, regular, what, RIGHT - LEFT - valueWidth), LEFT, row + 29);
			CardPaint.textRight(g, bold, color(line), value, RIGHT, row + 29);
			row += HIGHLIGHT_ROW;
		}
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
			case MOST_OF_ONE:
				return line.getDetail() == null ? "Most of one drop" : "Most of one drop · " + line.getDetail();
			default:
				return String.format(Locale.ROOT, "Best hiscore rank · %,d kills", Math.round(line.getExpected()));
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
			case MOST_OF_ONE:
				return "x" + number(line.getAmount());
			default:
				return "Rank " + number(line.getAmount());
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

	private void drawTopLoot(Graphics2D g, AllTimePvm card, IntFunction<Image> icons, IntFunction<Image> sprites, int y)
	{
		card(g, y, 24 + card.getTopLoot().size() * BOSS_ROW);
		CardPaint.text(g, bold, TEXT, "Top bosses by loot", LEFT, y + 17);
		int row = y + 22;
		for (AllTimePvm.Boss boss : card.getTopLoot())
		{
			CardPaint.icon(g, CardPaint.bossIcon(icons, sprites, boss.getIconItemId(), boss.getIconSpriteId()), LEFT, row + 3, 25, 22);
			int x = LEFT + 30;
			String loot = UiFormat.gp(boss.getLoot());
			int lootWidth = CardPaint.width(g, bold, loot) + 6;
			CardPaint.text(g, regular, Color.WHITE, fit(g, regular, boss.getName(), RIGHT - x - lootWidth), x, row + 13);
			CardPaint.textRight(g, bold, UiFormat.profitColor(boss.getLoot()), loot, RIGHT, row + 13);
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, fit(g, small, detail(boss), RIGHT - x), x, row + 26);
			row += BOSS_ROW;
		}
	}

	/**
	 * "4,342 kills* · 10K a kill": marked for the footnote when the loot is from fewer kills than that.
	 */
	static String detail(AllTimePvm.Boss boss)
	{
		String kills = number(boss.kills()) + (boss.kills() == 1 ? " kill" : " kills");
		return kills + (partial(boss) ? NOTED : "") + " · " + UiFormat.gp(boss.lootPerKill()) + " a kill";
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

	private static int dropsHeight(AllTimePvm card)
	{
		return 24 + (card.isDropTiles() ? DropTiles.height(card.getBiggestDrops().size()) + 6 : card.getBiggestDrops().size() * BOSS_ROW);
	}

	private void drawDrops(Graphics2D g, AllTimePvm card, IntFunction<Image> icons, int y)
	{
		card(g, y, dropsHeight(card));
		CardPaint.text(g, bold, TEXT, "Most valuable drops", LEFT, y + 17);
		int row = y + 22;
		if (card.isDropTiles())
		{
			List<DropTiles.Tile> tiles = new ArrayList<>();
			for (AllTimePvm.DropLine drop : card.getBiggestDrops())
			{
				tiles.add(new DropTiles.Tile(drop.getItemId(), drop.getCount(), drop.total(), drop.getItemName()));
			}
			truncations += DropTiles.draw(g, bold, small, tiles, icons, LEFT, RIGHT, row + 2);
			return;
		}
		for (AllTimePvm.DropLine drop : card.getBiggestDrops())
		{
			CardPaint.icon(g, icons.apply(drop.getItemId()), LEFT, row + 3, 25, 22);
			int x = LEFT + 30;
			// What all of them came to, not the price of one
			String price = UiFormat.gp(drop.total());
			int priceWidth = CardPaint.width(g, bold, price) + 6;
			String count = drop.getCount() > 1 ? " x" + number(drop.getCount()) : "";
			int countWidth = count.isEmpty() ? 0 : CardPaint.width(g, regular, count);
			String name = fit(g, regular, drop.getItemName() == null ? "Item" : drop.getItemName(), RIGHT - x - priceWidth - countWidth);
			CardPaint.text(g, regular, Color.WHITE, name, x, row + 13);
			if (!count.isEmpty())
			{
				CardPaint.text(g, regular, UiFormat.UNIQUE_BORDER, count, x + CardPaint.width(g, regular, name), row + 13);
			}
			CardPaint.textRight(g, bold, UiFormat.profitColor(drop.total()), price, RIGHT, row + 13);
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, fit(g, small, drop.getBossName()
				+ (drop.getCount() > 1 ? " · " + UiFormat.gp(drop.getPriceEach()) + " each" : ""), RIGHT - x), x, row + 26);
			row += BOSS_ROW;
		}
	}

	private static int petsHeight(int pets)
	{
		return 24 + ((pets + PETS_PER_ROW - 1) / PETS_PER_ROW) * PET_ROW;
	}

	private void drawPets(Graphics2D g, AllTimePvm card, IntFunction<Image> icons, int y)
	{
		card(g, y, petsHeight(card.getPets().size()));
		CardPaint.text(g, bold, TEXT, "Pets " + number(card.getPets().size()), LEFT, y + 17);
		for (int i = 0; i < card.getPets().size(); i++)
		{
			int x = LEFT + (i % PETS_PER_ROW) * PET_CELL;
			int rowY = y + 22 + (i / PETS_PER_ROW) * PET_ROW;
			CardPaint.icon(g, icons.apply(card.getPets().get(i)), x, rowY, 27, 24);
		}
	}

	private String date(long at)
	{
		return DATE.format(Instant.ofEpochMilli(at).atZone(zone));
	}

	private static String number(long n)
	{
		return String.format(Locale.ROOT, "%,d", n);
	}

	/**
	 * "1:19" from 79.2 seconds, "1:02:03" past an hour.
	 */
	static String time(double seconds)
	{
		long whole = Math.max(0, (long) Math.floor(seconds));
		long hours = whole / 3_600;
		long minutes = whole % 3_600 / 60;
		return hours > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, whole % 60)
			: String.format(Locale.ROOT, "%d:%02d", minutes, whole % 60);
	}

	private String fit(Graphics2D g, Font font, String text, int maxWidth)
	{
		String fitted = CardPaint.fit(g, font, text, maxWidth);
		if (!fitted.equals(text))
		{
			truncations++;
		}
		return fitted;
	}

	private static void card(Graphics2D g, int y, int h)
	{
		g.setColor(CARD);
		g.fillRect(PAD, y, WIDTH - 2 * PAD, h);
	}
}
