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
	private static final int HEADER = 44;
	private static final int TOTALS = 62;
	private static final int NOTE_LINE = 11;
	/**
	 * Marks a figure that a footnote explains.
	 */
	private static final String NOTED = "*";
	/**
	 * What the card is made from, so nobody reads the loot as profit.
	 */
	private static final String SOURCE_NOTE = "From RuneLite's Loot Tracker and Chat Commands. Loot at today's prices, before supplies"
		+ " and other costs.";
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
		List<Block> blocks = new ArrayList<>();
		blocks.add(new Block(TOTALS, (g, y) -> drawTotals(g, card, y)));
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
			blocks.add(new Block(24 + card.getBiggestDrops().size() * BOSS_ROW, (g, y) -> drawDrops(g, card, icons, y)));
		}
		if (!card.getPets().isEmpty())
		{
			blocks.add(new Block(petsHeight(card.getPets().size()), (g, y) -> drawPets(g, card, icons, y)));
		}
		int[] heights = blocks.stream().mapToInt(block -> block.height).toArray();
		BufferedImage measure = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
		Graphics2D measuring = measure.createGraphics();
		CardColumns layout;
		List<String> notes;
		try
		{
			layout = shape == CardShape.TALL ? CardColumns.tall(heights, GAP)
				: CardColumns.wide(heights, GAP, WIDTH - PAD, PAD, columns -> around(notes(measuring, card, width(columns)).size()));
			notes = notes(measuring, card, width(layout.getColumns()));
		}
		finally
		{
			measuring.dispose();
		}
		int width = width(layout.getColumns());
		int height = layout.getHeight() + around(notes.size());
		BufferedImage image = new BufferedImage(width * SCALE, height * SCALE, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
			g.scale(SCALE, SCALE);
			g.setColor(BACKGROUND);
			g.fillRect(0, 0, width, height);

			drawHeader(g, card, icons, sprites, PAD, width);
			int top = PAD + HEADER + GAP;
			int[] y = new int[layout.getColumns()];
			for (int i = 0; i < blocks.size(); i++)
			{
				int column = layout.columnOf(i);
				Graphics2D inColumn = (Graphics2D) g.create();
				try
				{
					inColumn.translate(column * (WIDTH - PAD), 0);
					blocks.get(i).painter.paint(inColumn, top + y[column]);
				}
				finally
				{
					inColumn.dispose();
				}
				y[column] += blocks.get(i).height + GAP;
			}

			int foot = top + layout.getHeight() + GAP;
			for (String note : notes)
			{
				CardPaint.text(g, small, UiFormat.MUTED_TEXT, note, PAD + 2, foot + 9);
				foot += NOTE_LINE;
			}
			foot += 3;
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, "Boss Trip Tracker for RuneLite", PAD + 2, foot + 10);
			CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, date(card.getCreatedAt()), width - PAD - 2, foot + 10);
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
	private static int around(int noteLines)
	{
		return PAD + HEADER + GAP + GAP + noteLines * NOTE_LINE + 3 + 12 + PAD;
	}

	/**
	 * The lines under the sections: where the card's figures are from, and what the ones marked {@link #NOTED} are.
	 */
	private List<String> notes(Graphics2D g, AllTimePvm card, int width)
	{
		List<String> lines = new ArrayList<>(CardPaint.wrap(g, small, SOURCE_NOTE, width - 2 * PAD - 4));
		if (card.getTopLoot().stream().anyMatch(AllTimePvmRenderer::partial))
		{
			lines.addAll(CardPaint.wrap(g, small, PARTIAL_NOTE, width - 2 * PAD - 4));
		}
		return lines;
	}

	/**
	 * The Loot Tracker has the loot of clearly fewer kills than the game has counted (a handful missing is not said).
	 */
	private static boolean partial(AllTimePvm.Boss boss)
	{
		return boss.getLootKills() < PARTIAL * boss.kills();
	}

	/**
	 * @param width the whole card's: the header runs across every column
	 */
	private void drawHeader(Graphics2D g, AllTimePvm card, IntFunction<Image> icons, IntFunction<Image> sprites, int y, int width)
	{
		g.setColor(CARD);
		g.fillRect(PAD, y, width - 2 * PAD, HEADER);
		g.setColor(ColorScheme.BRAND_ORANGE);
		g.fillRect(PAD, y, 2, HEADER);
		int right = width - PAD - INNER;
		int x = LEFT;
		AllTimePvm.Boss boss = headerBoss(card);
		if (boss != null)
		{
			CardPaint.icon(g, CardPaint.bossIcon(icons, sprites, boss.getIconItemId(), boss.getIconSpriteId()), LEFT, y + 6, 36, 32);
			x += 42;
		}
		CardPaint.text(g, bold, Color.WHITE, fit(g, bold, AllTimePvm.TITLE, right - x), x, y + 19);
		String since = card.getSince() == null ? "" : "Loot since " + date(card.getSince());
		int sinceWidth = since.isEmpty() ? 0 : CardPaint.width(g, small, since) + 6;
		String name = card.getPlayerName() != null ? card.getPlayerName() : "Boss Trip Tracker";
		CardPaint.text(g, regular, card.getPlayerName() != null ? TEXT : UiFormat.MUTED_TEXT,
			fit(g, regular, name, right - x - sinceWidth), x, y + 36);
		if (!since.isEmpty())
		{
			CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, since, right, y + 35);
		}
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

	private void drawTotals(Graphics2D g, AllTimePvm card, int y)
	{
		card(g, y, TOTALS);
		CardPaint.text(g, regular, UiFormat.MUTED_TEXT, "Boss kills:", LEFT, y + 17);
		CardPaint.text(g, bold, Color.WHITE, number(card.getKills()), LEFT + CardPaint.width(g, regular, "Boss kills:") + 4, y + 17);
		CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, number(card.getBosses()) + (card.getBosses() == 1 ? " boss" : " bosses"),
			RIGHT, y + 16);

		String[] captions = {"Loot", "Kills with loot", "Pets"};
		String[] values = {UiFormat.gp(card.getLoot()), number(card.getLootKills()), number(card.getPets().size())};
		int cell = (RIGHT - LEFT) / captions.length;
		for (int i = 0; i < captions.length; i++)
		{
			int x = LEFT + i * cell;
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, captions[i], x, y + 36);
			CardPaint.text(g, bold, i == 0 ? UiFormat.profitColor(card.getLoot()) : TEXT, fit(g, bold, values[i], cell - 2), x, y + 52);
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

	private void drawDrops(Graphics2D g, AllTimePvm card, IntFunction<Image> icons, int y)
	{
		card(g, y, 24 + card.getBiggestDrops().size() * BOSS_ROW);
		CardPaint.text(g, bold, TEXT, "Most valuable drops", LEFT, y + 17);
		int row = y + 22;
		for (AllTimePvm.DropLine drop : card.getBiggestDrops())
		{
			CardPaint.icon(g, icons.apply(drop.getItemId()), LEFT, row + 3, 25, 22);
			int x = LEFT + 30;
			String price = UiFormat.gp(drop.getPriceEach());
			int priceWidth = CardPaint.width(g, bold, price) + 6;
			String count = drop.getCount() > 1 ? " x" + number(drop.getCount()) : "";
			int countWidth = count.isEmpty() ? 0 : CardPaint.width(g, regular, count);
			String name = fit(g, regular, drop.getItemName() == null ? "Item" : drop.getItemName(), RIGHT - x - priceWidth - countWidth);
			CardPaint.text(g, regular, Color.WHITE, name, x, row + 13);
			if (!count.isEmpty())
			{
				CardPaint.text(g, regular, UiFormat.UNIQUE_BORDER, count, x + CardPaint.width(g, regular, name), row + 13);
			}
			CardPaint.textRight(g, bold, UiFormat.profitColor(drop.getPriceEach()), price, RIGHT, row + 13);
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, fit(g, small, drop.getBossName() + (drop.getCount() > 1 ? " · each" : ""), RIGHT - x),
				x, row + 26);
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
