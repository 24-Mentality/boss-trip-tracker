package com.bosstriptracker.ui;

import java.util.Arrays;
import java.util.List;
import java.awt.*;
import java.util.function.*;
import lombok.*;
import net.runelite.client.ui.*;

/**
 * Drops drawn on a share image two other ways than as a list: as a grid of small tiles (the icon with how many on it,
 * and beside it what they came to, the item's name and the boss it came from), and one drop on a strip across the
 * card.
 */
final class DropTiles
{
	/**
	 * Two to a row: a card's column is too narrow for three with their names whole.
	 */
	static final int COLUMNS = 2;
	static final int STRIP_HEIGHT = 42;
	private static final int GAP = 4;
	private static final int ICON_W = 24;
	private static final int ICON_H = 21;
	private static final int PAD = 4;
	/**
	 * What is left of a tile beside its icon holds most items' and bosses' names on one line.
	 */
	private static final int TEXT_LEFT = PAD + ICON_W + 5;
	private static final int TEXT_RIGHT = 3;
	private static final int FIRST_LINE = 16;
	private static final int LINE = 11;
	private static final int BELOW = 6;
	private static final Color TILE = ColorScheme.DARK_GRAY_COLOR;

	private DropTiles()
	{
	}

	@Value
	static class Tile
	{
		int itemId;
		int count;
		long value;
		/**
		 * Null when the name isn't known.
		 */
		String name;
		/**
		 * The boss it came from; null when that isn't known.
		 */
		String bossName;
	}

	/**
	 * A name on one line, or on two where it has a space to break at; the last line is cut with ".." if it still
	 * runs out.
	 */
	static String[] wrap(FontMetrics metrics, String name, int width)
	{
		if (metrics.stringWidth(name) <= width)
		{
			return new String[]{name};
		}
		int split = -1;
		for (int i = name.indexOf(' '); i > 0; i = name.indexOf(' ', i + 1))
		{
			if (metrics.stringWidth(name.substring(0, i)) <= width)
			{
				split = i;
			}
		}
		String first = split < 0 ? "" : name.substring(0, split);
		String rest = split < 0 ? name : name.substring(split + 1);
		while (rest.length() > 1 && metrics.stringWidth(rest) > width)
		{
			String shorter = rest.endsWith("..") ? rest.substring(0, rest.length() - 3) : rest.substring(0, rest.length() - 1);
			rest = shorter.trim() + "..";
		}
		return split < 0 ? new String[]{rest} : new String[]{first, rest};
	}

	private static int tileWidth(int left, int right)
	{
		return (right - left - (COLUMNS - 1) * GAP) / COLUMNS;
	}

	private static String name(Tile tile)
	{
		return tile.getName() == null ? "Item" : tile.getName();
	}

	/**
	 * The lines under a tile's figure: its name, then its boss, each on one line or two (the boss line may hold line
	 * breaks of its own, as a log slot's day and source do).
	 */
	private static String[][] lines(FontMetrics small, Tile tile, int width)
	{
		int room = width - TEXT_LEFT - TEXT_RIGHT;
		return new String[][]{wrap(small, name(tile), room),
			tile.getBossName() == null ? new String[0] : Arrays.stream(tile.getBossName().split("\n"))
				.flatMap(part -> Arrays.stream(wrap(small, part, room))).toArray(String[]::new)};
	}

	/**
	 * Every tile is as tall as the one with the most lines needs, so a section's tiles are all one size.
	 */
	private static int[] rowHeights(FontMetrics small, List<Tile> tiles, int width)
	{
		int[] heights = new int[(tiles.size() + COLUMNS - 1) / COLUMNS];
		for (int i = 0; i < tiles.size(); i++)
		{
			String[][] lines = lines(small, tiles.get(i), width);
			int height = Math.max(ICON_H + 2 * PAD, FIRST_LINE + (lines[0].length + lines[1].length) * LINE + BELOW);
			heights[0] = Math.max(heights[0], height);
		}
		Arrays.fill(heights, heights.length == 0 ? 0 : heights[0]);
		return heights;
	}

	/**
	 * @param left the edges the tiles are drawn between, as {@link #draw} takes them
	 * @return how tall the tiles are together
	 */
	static int height(Graphics2D g, Font small, List<Tile> tiles, int left, int right)
	{
		int total = 0;
		for (int height : rowHeights(g.getFontMetrics(small), tiles, tileWidth(left, right)))
		{
			total += height + (total > 0 ? GAP : 0);
		}
		return total;
	}

	/**
	 * @return how many texts had to be cut to fit
	 */
	static int draw(Graphics2D g, Font bold, Font small, List<Tile> tiles, IntFunction<Image> icons, int left, int right, int y)
	{
		int cut = 0;
		int width = tileWidth(left, right);
		FontMetrics metrics = g.getFontMetrics(small);
		int[] rows = rowHeights(metrics, tiles, width);
		int top = y;
		for (int i = 0; i < tiles.size(); i++)
		{
			Tile tile = tiles.get(i);
			int height = rows[i / COLUMNS];
			int x = left + (i % COLUMNS) * (width + GAP);
			g.setColor(TILE);
			g.fillRect(x, top, width, height);
			CardPaint.icon(g, icons.apply(tile.getItemId()), x + PAD, top + (height - ICON_H) / 2, ICON_W, ICON_H);
			if (tile.getCount() > 1)
			{
				// On the icon's corner, as the game writes a stack's size
				String count = "x" + UiFormat.number(tile.getCount());
				CardPaint.text(g, small, Color.BLACK, count, x + 4, top + 12);
				CardPaint.text(g, small, UiFormat.UNIQUE_BORDER, count, x + 3, top + 11);
			}
			int textX = x + TEXT_LEFT;
			int room = width - TEXT_LEFT - TEXT_RIGHT;
			// Untradeables, such as an Infernal cape in the log section, have no price to show
			String worth = tile.getValue() == 0 ? "" : UiFormat.gp(tile.getValue());
			String fitted = CardPaint.fit(g, bold, worth, room);
			cut += fitted.equals(worth) ? 0 : 1;
			CardPaint.text(g, bold, UiFormat.profitColor(tile.getValue()), fitted, textX, top + FIRST_LINE);
			String[][] lines = lines(metrics, tile, width);
			int baseline = top + FIRST_LINE;
			for (String line : lines[0])
			{
				baseline += LINE;
				CardPaint.text(g, small, Color.WHITE, line, textX, baseline);
			}
			for (String line : lines[1])
			{
				baseline += LINE;
				CardPaint.text(g, small, UiFormat.MUTED_TEXT, line, textX, baseline);
			}
			cut += String.join(" ", lines[0]).equals(name(tile)) ? 0 : 1;
			cut += tile.getBossName() == null || String.join(" ", lines[1]).equals(tile.getBossName().replace('\n', ' ')) ? 0 : 1;
			if (i % COLUMNS == COLUMNS - 1)
			{
				top += height + GAP;
			}
		}
		return cut;
	}

	/**
	 * One drop across the card: its icon, a caption ("Drop of the year") over its name and where it came from, and
	 * what it was worth at the right.
	 *
	 * @param left  the card's own left and right edges, as its other sections have them
	 * @param inner how far text sits inside those edges
	 * @return how many texts had to be cut to fit
	 */
	static int strip(Graphics2D g, Font regular, Font bold, Font small, Color card, Image icon, String caption, String name,
		String detail, long value, int left, int right, int inner, int y)
	{
		g.setColor(card);
		g.fillRect(left, y, right - left, STRIP_HEIGHT);
		g.setColor(ColorScheme.BRAND_ORANGE);
		g.fillRect(left, y, 2, STRIP_HEIGHT);
		CardPaint.icon(g, icon, left + inner, y + 7, 32, 28);
		int x = left + inner + 38;
		String worth = UiFormat.gp(value);
		int textRight = right - inner;
		int room = textRight - x - CardPaint.width(g, bold, worth) - 8;
		int cut = 0;
		CardPaint.text(g, small, ColorScheme.BRAND_ORANGE, caption, x, y + 13);
		String fitted = CardPaint.fit(g, regular, name, room);
		cut += fitted.equals(name) ? 0 : 1;
		CardPaint.text(g, regular, Color.WHITE, fitted, x, y + 26);
		if (detail != null)
		{
			String fittedDetail = CardPaint.fit(g, small, detail, textRight - x);
			cut += fittedDetail.equals(detail) ? 0 : 1;
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, fittedDetail, x, y + 37);
		}
		CardPaint.textRight(g, bold, UiFormat.profitColor(value), worth, textRight, y + 26);
		return cut;
	}
}
