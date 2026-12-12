package com.bosstriptracker.ui;

import java.util.List;
import java.awt.*;
import java.awt.image.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.function.*;
import lombok.*;
import net.runelite.client.ui.*;

/**
 * What the Wrapped and all-time cards share: drawn in the side panel's style, their sections 300 wide and at twice the
 * size so the pixel fonts stay sharp, side by side in two columns, under a header and over a strip with the card's best
 * drop, the footnote and the brand line.
 */
@RequiredArgsConstructor
abstract class CardRenderer
{
	static final int SCALE = 2;
	static final int WIDTH = 300;
	static final int PAD = 8;
	static final int GAP = 6;
	static final int INNER = 8;
	static final int LEFT = PAD + INNER;
	static final int RIGHT = WIDTH - PAD - INNER;
	static final int NOTE_LINE = 11;
	static final int BOSS_ROW = 30;
	static final int HIGHLIGHT_ROW = 36;
	static final int PET_CELL = 34;
	static final int PETS_PER_ROW = (RIGHT - LEFT) / PET_CELL;
	static final String DROPS_TITLE = "Most valuable drops";

	static final Color BACKGROUND = ColorScheme.DARK_GRAY_COLOR;
	static final Color CARD = ColorScheme.DARKER_GRAY_COLOR;
	static final Color TEXT = ColorScheme.LIGHT_GRAY_COLOR;
	static final DateTimeFormatter CARD_DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

	final Font regular = FontManager.getRunescapeFont();
	final Font bold = FontManager.getRunescapeBoldFont();
	final Font small = FontManager.getRunescapeSmallFont();
	final CardHeader header = new CardHeader(regular, bold, small);
	final ZoneId zone;
	/**
	 * Texts cut short to fit in the last render; a card that fits has none.
	 */
	@Getter
	int truncations;

	/**
	 * One section of the card: how tall it is, how to draw it at a height, and the column it is held to
	 * ({@link CardColumns#ANY} for either).
	 */
	@AllArgsConstructor
	static final class Block
	{
		final int height;
		final Painter painter;
		final int side;

		Block(int height, Painter painter)
		{
			this(height, painter, CardColumns.ANY);
		}
	}

	interface Painter
	{
		void paint(Graphics2D g, int y);
	}

	/**
	 * The strip that closes the card with its best drop, across both columns.
	 */
	@AllArgsConstructor
	static final class Strip
	{
		final int itemId;
		final String caption;
		final String name;
		final String detail;
		final long value;
	}

	/**
	 * One line of a list of bosses: its icon, name and loot, and what is under the name.
	 */
	@AllArgsConstructor
	static final class BossRow
	{
		final int iconItemId;
		final int iconSpriteId;
		final String name;
		final long loot;
		final String detail;
	}

	/**
	 * One line of the highlights: a small caption, then what it was and its figure.
	 */
	@AllArgsConstructor
	static final class Highlight
	{
		final String caption;
		final String what;
		final String value;
		final Color color;
	}

	/**
	 * Lays the card out and draws it. Call with {@link #truncations} reset.
	 *
	 * @param blocks     builds the sections, measuring with the graphics it is given
	 * @param strip      the best drop, or null for none
	 * @param paragraphs the footnote, each paragraph wrapped to the card's width
	 */
	BufferedImage draw(CardHeader.Content top, Function<Graphics2D, List<Block>> blocks, Strip strip, List<String> paragraphs,
		long createdAt, IntFunction<Image> icons)
	{
		BufferedImage measure = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
		Graphics2D measuring = measure.createGraphics();
		List<Block> sections;
		CardColumns layout;
		List<String> notes = new ArrayList<>();
		int headerHeight;
		int width;
		try
		{
			sections = blocks.apply(measuring);
			layout = CardColumns.wide(sections.stream().mapToInt(block -> block.height).toArray(), GAP,
				sections.stream().mapToInt(block -> block.side).toArray());
			width = layout.getColumns() * (WIDTH - PAD) + PAD;
			for (String paragraph : paragraphs)
			{
				notes.addAll(CardPaint.wrap(measuring, small, paragraph, width - 2 * PAD - 4));
			}
			headerHeight = header.height(measuring, top, width);
		}
		finally
		{
			measuring.dispose();
		}
		int stripHeight = strip == null ? 0 : DropTiles.STRIP_HEIGHT + GAP;
		int height = layout.getHeight() + stripHeight + PAD + headerHeight + GAP + GAP + notes.size() * NOTE_LINE + 3
			+ CardPaint.BRAND_LINE + PAD;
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
			for (int i = 0; i < sections.size(); i++)
			{
				int column = layout.columnOf(i);
				Graphics2D inColumn = (Graphics2D) g.create();
				try
				{
					inColumn.translate(column * (WIDTH - PAD), 0);
					sections.get(i).painter.paint(inColumn, first + y[column]);
				}
				finally
				{
					inColumn.dispose();
				}
				y[column] += sections.get(i).height + GAP;
			}
			CardPaint.levelColumns(g, layout, CARD, PAD, WIDTH - PAD, WIDTH - 2 * PAD, first);

			int foot = first + layout.getHeight() + GAP;
			if (strip != null)
			{
				truncations += DropTiles.strip(g, regular, bold, small, CARD, icons.apply(strip.itemId), strip.caption,
					strip.name == null ? "Item" : strip.name, strip.detail, strip.value, PAD, width - PAD, INNER, foot);
				foot += DropTiles.STRIP_HEIGHT + GAP;
			}
			for (String note : notes)
			{
				CardPaint.text(g, small, UiFormat.MUTED_TEXT, note, PAD + 2, foot + 9);
				foot += NOTE_LINE;
			}
			foot += 3;
			CardPaint.brand(g, bold, small, PAD + 2, foot + 13);
			CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, date(createdAt), width - PAD - 2, foot + 13);
		}
		finally
		{
			g.dispose();
		}
		return image;
	}

	String date(long at)
	{
		return CARD_DATE.format(Instant.ofEpochMilli(at).atZone(zone));
	}

	Block bossRows(String title, List<BossRow> rows, IntFunction<Image> icons, IntFunction<Image> sprites)
	{
		return new Block(24 + rows.size() * BOSS_ROW, (g, y) ->
		{
			card(g, y, 24 + rows.size() * BOSS_ROW);
			CardPaint.text(g, bold, TEXT, title, LEFT, y + 17);
			int row = y + 22;
			for (BossRow boss : rows)
			{
				CardPaint.icon(g, CardPaint.bossIcon(icons, sprites, boss.iconItemId, boss.iconSpriteId), LEFT, row + 3, 25, 22);
				int x = LEFT + 30;
				String loot = UiFormat.gp(boss.loot);
				int lootWidth = CardPaint.width(g, bold, loot) + 6;
				CardPaint.text(g, regular, Color.WHITE, fit(g, regular, boss.name, RIGHT - x - lootWidth), x, row + 13);
				CardPaint.textRight(g, bold, UiFormat.profitColor(boss.loot), loot, RIGHT, row + 13);
				CardPaint.text(g, small, UiFormat.MUTED_TEXT, fit(g, small, boss.detail, RIGHT - x), x, row + 26);
				row += BOSS_ROW;
			}
		});
	}

	/**
	 * The most valuable drops as tiles, in the left column.
	 */
	Block drops(Graphics2D measuring, List<DropTiles.Tile> tiles, IntFunction<Image> icons)
	{
		int height = 24 + DropTiles.height(measuring, small, tiles, LEFT, RIGHT) + 6;
		return new Block(height, (g, y) ->
		{
			card(g, y, height);
			CardPaint.text(g, bold, TEXT, DROPS_TITLE, LEFT, y + 17);
			truncations += DropTiles.draw(g, bold, small, tiles, icons, LEFT, RIGHT, y + 24);
		}, CardColumns.LEFT);
	}

	/**
	 * The highlights, in the right column: each boxed off by a rule above it, its caption in colour over the name and
	 * the figure.
	 */
	Block highlights(List<Highlight> lines)
	{
		int height = 22 + lines.size() * HIGHLIGHT_ROW;
		return new Block(height, (g, y) ->
		{
			card(g, y, height);
			CardPaint.text(g, bold, TEXT, "Highlights", LEFT, y + 17);
			int row = y + 22;
			for (Highlight line : lines)
			{
				g.setColor(BACKGROUND);
				g.fillRect(LEFT, row, RIGHT - LEFT, 1);
				CardPaint.text(g, small, ColorScheme.BRAND_ORANGE, fit(g, small, line.caption, RIGHT - LEFT), LEFT, row + 14);
				int valueWidth = line.value.isEmpty() ? 0 : CardPaint.width(g, bold, line.value) + 6;
				CardPaint.text(g, regular, Color.WHITE, fit(g, regular, line.what, RIGHT - LEFT - valueWidth), LEFT, row + 29);
				CardPaint.textRight(g, bold, line.color, line.value, RIGHT, row + 29);
				row += HIGHLIGHT_ROW;
			}
		}, CardColumns.RIGHT);
	}

	/**
	 * The pets' icons, in the right column.
	 *
	 * @param rowHeight from one row of icons to the next
	 */
	Block pets(String title, List<Integer> itemIds, int rowHeight, IntFunction<Image> icons)
	{
		int height = 24 + ((itemIds.size() + PETS_PER_ROW - 1) / PETS_PER_ROW) * rowHeight;
		return new Block(height, (g, y) ->
		{
			card(g, y, height);
			CardPaint.text(g, bold, TEXT, title, LEFT, y + 17);
			for (int i = 0; i < itemIds.size(); i++)
			{
				CardPaint.icon(g, icons.apply(itemIds.get(i)), LEFT + (i % PETS_PER_ROW) * PET_CELL,
					y + 22 + (i / PETS_PER_ROW) * rowHeight, 27, 24);
			}
		}, CardColumns.RIGHT);
	}

	String fit(Graphics2D g, Font font, String text, int maxWidth)
	{
		String fitted = CardPaint.fit(g, font, text, maxWidth);
		if (!fitted.equals(text))
		{
			truncations++;
		}
		return fitted;
	}

	static void card(Graphics2D g, int y, int h)
	{
		g.setColor(CARD);
		g.fillRect(PAD, y, WIDTH - 2 * PAD, h);
	}
}
