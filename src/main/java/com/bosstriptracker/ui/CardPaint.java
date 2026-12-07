package com.bosstriptracker.ui;

import java.awt.Font;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;

/**
 * Drawing helpers shared by the images the plugin makes (the share card, the Wrapped card).
 */
final class CardPaint
{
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

	static void textRight(Graphics2D g, Font font, Color color, String text, int right, int baseline)
	{
		text(g, font, color, text, right - width(g, font, text), baseline);
	}

	static int width(Graphics2D g, Font font, String text)
	{
		return g.getFontMetrics(font).stringWidth(text);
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
