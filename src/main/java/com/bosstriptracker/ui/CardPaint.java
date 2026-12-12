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
}
