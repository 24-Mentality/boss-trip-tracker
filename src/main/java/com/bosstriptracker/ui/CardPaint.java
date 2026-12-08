package com.bosstriptracker.ui;

import java.awt.Font;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import net.runelite.client.ui.ColorScheme;

/**
 * Drawing helpers shared by the images the plugin makes (the share card, the Wrapped card).
 */
final class CardPaint
{
	static final String BRAND = "Boss Trip Tracker";
	/**
	 * Before the name of a Wrapped or all-time card where it is drawn, so the image says which game it is about wherever
	 * it is pasted. Not part of the card's file name: a colon can't be in one.
	 */
	static final String TITLE_PREFIX = "OSRS: ";
	private static final String BRAND_NOTE = "for RuneLite";
	/**
	 * How tall the line {@link #brand} draws is.
	 */
	static final int BRAND_LINE = 16;

	private CardPaint()
	{
	}

	/**
	 * Carries the last section of a shorter column down to where the tallest column ends, so a card's columns finish
	 * level whatever is in them.
	 *
	 * @param pitch from one column's left edge to the next's
	 * @param top   where the columns begin
	 */
	static void levelColumns(Graphics2D g, CardColumns layout, Color card, int pad, int pitch, int sectionWidth, int top)
	{
		g.setColor(card);
		for (int column = 0; column < layout.getColumns(); column++)
		{
			int used = layout.heightOf(column);
			if (used > 0 && used < layout.getHeight())
			{
				g.fillRect(pad + column * pitch, top + used, sectionWidth, layout.getHeight() - used);
			}
		}
	}

	static void icon(Graphics2D g, Image icon, int x, int y, int w, int h)
	{
		if (icon != null)
		{
			g.drawImage(icon, x, y, w, h, null);
		}
	}

	static void text(Graphics2D g, Font font, Color color, String text, int x, int baseline)
	{
		g.setFont(font);
		g.setColor(color);
		g.drawString(text, x, baseline);
	}

	/**
	 * Text at a whole multiple of its size, which keeps the pixel fonts sharp.
	 */
	static void textScaled(Graphics2D g, Font font, Color color, String text, int x, int baseline, int scale)
	{
		Graphics2D scaled = (Graphics2D) g.create();
		try
		{
			scaled.translate(x, baseline);
			scaled.scale(scale, scale);
			text(scaled, font, color, text, 0, 0);
		}
		finally
		{
			scaled.dispose();
		}
	}

	/**
	 * The line every card ends with: the plugin's name, set apart from the note beside it.
	 *
	 * @return how wide it was drawn
	 */
	static int brand(Graphics2D g, Font bold, Font small, int x, int baseline)
	{
		text(g, bold, ColorScheme.BRAND_ORANGE, BRAND, x, baseline);
		int width = width(g, bold, BRAND) + 5;
		text(g, small, UiFormat.MUTED_TEXT, BRAND_NOTE, x + width, baseline);
		return width + width(g, small, BRAND_NOTE);
	}

	static void textRight(Graphics2D g, Font font, Color color, String text, int right, int baseline)
	{
		text(g, font, color, text, right - width(g, font, text), baseline);
	}

	static int width(Graphics2D g, Font font, String text)
	{
		return g.getFontMetrics(font).stringWidth(text);
	}

	/**
	 * A boss's icon: its own from the hiscores when it has one and it is there, else an item's.
	 */
	static Image bossIcon(IntFunction<Image> items, IntFunction<Image> sprites, int itemId, int spriteId)
	{
		Image sprite = spriteId > 0 ? sprites.apply(spriteId) : null;
		return sprite != null ? sprite : itemId > 0 ? items.apply(itemId) : null;
	}

	/**
	 * @return the text broken into lines no wider than {@code maxWidth}, at its spaces
	 */
	static List<String> wrap(Graphics2D g, Font font, String text, int maxWidth)
	{
		List<String> lines = new ArrayList<>();
		String line = "";
		for (String word : text.split(" "))
		{
			String longer = line.isEmpty() ? word : line + " " + word;
			if (!line.isEmpty() && width(g, font, longer) > maxWidth)
			{
				lines.add(line);
				line = word;
			}
			else
			{
				line = longer;
			}
		}
		if (!line.isEmpty())
		{
			lines.add(line);
		}
		return lines;
	}

	/**
	 * @return the text, cut short with ".." when it is wider than {@code maxWidth}
	 */
	static String fit(Graphics2D g, Font font, String text, int maxWidth)
	{
		if (width(g, font, text) <= maxWidth)
		{
			return text;
		}
		String cut = text;
		while (cut.length() > 1 && width(g, font, cut + "..") > maxWidth)
		{
			cut = cut.substring(0, cut.length() - 1);
		}
		return cut + "..";
	}
}
