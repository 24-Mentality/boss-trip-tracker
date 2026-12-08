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
	private static final int TOTALS = 44;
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
				: CardColumns.wide(heights, GAP, WIDTH - PAD, PAD,
					columns -> around(notes(measuring, card, width(columns)).size(), columns));
			notes = notes(measuring, card, width(layout.getColumns()));
		}
		finally
		{
			measuring.dispose();
		}
		int width = width(layout.getColumns());
		int height = layout.getHeight() + around(notes.size(), layout.getColumns());
		BufferedImage image = new BufferedImage(width * SCALE, height * SCALE, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
			g.scale(SCALE, SCALE);
			g.setColor(BACKGROUND);
			g.fillRect(0, 0, width, height);

			truncations += header.draw(g, header(card, icons, sprites), PAD, width, layout.getColumns());
			int top = PAD + CardHeader.height(layout.getColumns()) + GAP;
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
	private static int around(int noteLines, int columns)
	{
		return PAD + CardHeader.height(columns) + GAP + GAP + noteLines * NOTE_LINE + 3 + CardPaint.BRAND_LINE + PAD;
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
	 * The header: the boss killed most, the player, and how many kills of how many bosses the card covers.
	 */
	private CardHeader.Content header(AllTimePvm card, IntFunction<Image> icons, IntFunction<Image> sprites)
	{
		CardHeader.Content content = new CardHeader.Content();
		AllTimePvm.Boss boss = headerBoss(card);
		content.picture = boss == null ? null : CardPaint.bossIcon(icons, sprites, boss.getIconItemId(), boss.getIconSpriteId());
		content.title = AllTimePvm.TITLE;
		content.name = card.getPlayerName() != null ? card.getPlayerName() : CardPaint.BRAND;
		content.named = card.getPlayerName() != null;
		content.note = card.getSince() == null ? "" : "Loot since " + date(card.getSince());
		content.captions = new String[]{"Boss kills", "Bosses"};
		content.values = new String[]{number(card.getKills()), number(card.getBosses())};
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

	private void drawTotals(Graphics2D g, AllTimePvm card, int y)
	{
		card(g, y, TOTALS);
		String[] captions = {"Loot", "Kills with loot", "Pets"};
		String[] values = {UiFormat.gp(card.getLoot()), number(card.getLootKills()), number(card.getPets().size())};
		int cell = (RIGHT - LEFT) / captions.length;
		for (int i = 0; i < captions.length; i++)
		{
			int x = LEFT + i * cell;
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, captions[i], x, y + 16);
			CardPaint.text(g, bold, i == 0 ? UiFormat.profitColor(card.getLoot()) : TEXT, fit(g, bold, values[i], cell - 2), x, y + 33);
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
