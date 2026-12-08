package com.bosstriptracker.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.util.List;
import java.util.Locale;
import java.util.function.IntFunction;
import lombok.Value;
import net.runelite.client.ui.ColorScheme;

/**
 * Drops drawn on a share image two other ways than as a list: as a grid of tiles (how many in a corner, the icon,
 * what they came to and the item's name), and one drop on a strip across the card.
 */
final class DropTiles
{
	/**
	 * Two to a row: a card's column and the side panel are both too narrow for three with their names whole.
	 */
	static final int COLUMNS = 2;
	static final int TILE_HEIGHT = 74;
	static final int STRIP_HEIGHT = 42;
	private static final int GAP = 4;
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

	static int height(int tiles)
	{
		int rows = (tiles + COLUMNS - 1) / COLUMNS;
		return rows == 0 ? 0 : rows * TILE_HEIGHT + (rows - 1) * GAP;
	}

	/**
	 * @return how many names had to be cut to fit
	 */
	static int draw(Graphics2D g, Font bold, Font small, List<Tile> tiles, IntFunction<Image> icons, int left, int right, int y)
	{
		int cut = 0;
		int width = (right - left - (COLUMNS - 1) * GAP) / COLUMNS;
		for (int i = 0; i < tiles.size(); i++)
		{
			Tile tile = tiles.get(i);
			int x = left + (i % COLUMNS) * (width + GAP);
			int top = y + (i / COLUMNS) * (TILE_HEIGHT + GAP);
			g.setColor(TILE);
			g.fillRect(x, top, width, TILE_HEIGHT);
			if (tile.getCount() > 1)
			{
				CardPaint.text(g, small, UiFormat.UNIQUE_BORDER, String.format(Locale.ROOT, "x%,d", tile.getCount()), x + 4, top + 12);
			}
			CardPaint.icon(g, icons.apply(tile.getItemId()), x + (width - 32) / 2, top + 6, 32, 28);
			cut += centred(g, bold, UiFormat.profitColor(tile.getValue()), UiFormat.gp(tile.getValue()), x, width, top + 48);
			String name = tile.getName() == null ? "Item" : tile.getName();
			String[] lines = wrap(g.getFontMetrics(small), name, width - 6);
			for (int line = 0; line < lines.length; line++)
			{
				centred(g, small, Color.WHITE, lines[line], x, width, top + 59 + line * 11);
			}
			cut += String.join(" ", lines).equals(name) ? 0 : 1;
		}
		return cut;
	}

	private static int centred(Graphics2D g, Font font, Color color, String text, int x, int width, int baseline)
	{
		String fitted = CardPaint.fit(g, font, text, width - 6);
		CardPaint.text(g, font, color, fitted, x + (width - CardPaint.width(g, font, fitted)) / 2, baseline);
		return fitted.equals(text) ? 0 : 1;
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
