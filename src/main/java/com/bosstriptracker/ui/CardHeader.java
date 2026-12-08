package com.bosstriptracker.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import net.runelite.client.ui.ColorScheme;

/**
 * The top of a Wrapped or all-time card: the boss's picture, the card's name and whose it is, and the card's headline
 * figures. Across a wide card it is one row with the picture and the name at twice the size; on a card one column wide
 * the figures go on a row of their own under the name.
 */
final class CardHeader
{
	private static final int PAD = 8;
	private static final int INNER = 8;
	private static final int WIDE_HEIGHT = 76;
	private static final int NARROW_NAMES = 44;
	private static final int NARROW_HEIGHT = NARROW_NAMES + 34;
	/**
	 * The picture on a wide card: an item's icon (36 x 32) at twice its size.
	 */
	private static final int PICTURE_WIDTH = 72;
	private static final int PICTURE_HEIGHT = 64;
	private static final int FIGURE_GAP = 18;

	private final Font regular;
	private final Font bold;
	private final Font small;

	/**
	 * What a header says.
	 */
	static final class Content
	{
		Image picture;
		/**
		 * The card's name in two parts: "2026" large, "Wrapped" after it in the brand colour; the second may be empty.
		 */
		String title = "";
		/**
		 * A shorter way to say {@link #title} ("Dec 2026"), used when that lets the figures stay large; null for none.
		 */
		String titleShort;
		String titleEnd = "";
		/**
		 * The player's name, or what stands in for it.
		 */
		String name = "";
		boolean named;
		/**
		 * A small line of when the card's figures are from; may be empty.
		 */
		String note = "";
		String[] captions = {};
		String[] values = {};
	}

	CardHeader(Font regular, Font bold, Font small)
	{
		this.regular = regular;
		this.bold = bold;
		this.small = small;
	}

	/**
	 * @param columns how many columns wide the card is
	 */
	static int height(int columns)
	{
		return columns > 1 ? WIDE_HEIGHT : NARROW_HEIGHT;
	}

	/**
	 * @param width the whole card's: the header runs across every column
	 * @return how many of its texts had to be cut short to fit
	 */
	int draw(Graphics2D g, Content content, int y, int width, int columns)
	{
		int height = height(columns);
		g.setColor(ColorScheme.DARKER_GRAY_COLOR);
		g.fillRect(PAD, y, width - 2 * PAD, height);
		g.setColor(ColorScheme.BRAND_ORANGE);
		g.fillRect(PAD, y, 3, height);
		return columns > 1 ? wide(g, content, y, width) : narrow(g, content, y, width);
	}

	private int wide(Graphics2D g, Content content, int y, int width)
	{
		int left = PAD + INNER;
		int right = width - PAD - INNER;
		int x = left;
		if (content.picture != null)
		{
			CardPaint.icon(g, content.picture, left, y + (WIDE_HEIGHT - PICTURE_HEIGHT) / 2, PICTURE_WIDTH, PICTURE_HEIGHT);
			x += PICTURE_WIDTH + 10;
		}
		int endWidth = content.titleEnd.isEmpty() ? 0 : 6 + CardPaint.width(g, bold, content.titleEnd);
		int titleWidth = 2 * CardPaint.width(g, bold, content.title) + endWidth;

		// The figures at twice the size when the name leaves them the room, said shorter if that is what it takes
		int large = right - x - FIGURE_GAP - figuresWidth(g, content, 2);
		String title = content.title;
		if (titleWidth > large && content.titleShort != null && 2 * CardPaint.width(g, bold, content.titleShort) + endWidth <= large)
		{
			title = content.titleShort;
			titleWidth = 2 * CardPaint.width(g, bold, title) + endWidth;
		}
		int scale = titleWidth <= large ? 2 : 1;
		int figures = right - figuresWidth(g, content, scale);
		int at = figures;
		for (int i = 0; i < content.captions.length; i++)
		{
			int cell = figureWidth(g, content, i, scale);
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, content.captions[i], at, y + (scale == 2 ? 24 : 30));
			CardPaint.textScaled(g, bold, Color.WHITE, content.values[i], at, y + (scale == 2 ? 54 : 48), scale);
			at += cell + FIGURE_GAP;
		}

		int room = (content.captions.length == 0 ? right : figures - FIGURE_GAP) - x;
		int cut = 0;
		if (titleWidth <= room)
		{
			CardPaint.textScaled(g, bold, Color.WHITE, title, x, y + 32, 2);
			CardPaint.text(g, bold, ColorScheme.BRAND_ORANGE, content.titleEnd, x + 2 * CardPaint.width(g, bold, title) + 6, y + 32);
		}
		else
		{
			String whole = content.titleEnd.isEmpty() ? content.title : content.title + " " + content.titleEnd;
			String fitted = CardPaint.fit(g, bold, whole, room);
			cut += fitted.equals(whole) ? 0 : 1;
			CardPaint.text(g, bold, Color.WHITE, fitted, x, y + 30);
		}
		String name = CardPaint.fit(g, regular, content.name, room);
		cut += name.equals(content.name) ? 0 : 1;
		CardPaint.text(g, regular, content.named ? ColorScheme.LIGHT_GRAY_COLOR : UiFormat.MUTED_TEXT, name, x, y + 51);
		if (!content.note.isEmpty())
		{
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, CardPaint.fit(g, small, content.note, room), x, y + 66);
		}
		return cut;
	}

	private int narrow(Graphics2D g, Content content, int y, int width)
	{
		int left = PAD + INNER;
		int right = width - PAD - INNER;
		int x = left;
		if (content.picture != null)
		{
			CardPaint.icon(g, content.picture, left, y + 6, 36, 32);
			x += 42;
		}
		String whole = content.titleEnd.isEmpty() ? content.title : content.title + " " + content.titleEnd;
		String title = CardPaint.fit(g, bold, whole, right - x);
		int cut = title.equals(whole) ? 0 : 1;
		CardPaint.text(g, bold, Color.WHITE, title, x, y + 19);
		int noteWidth = content.note.isEmpty() ? 0 : CardPaint.width(g, small, content.note) + 6;
		String name = CardPaint.fit(g, regular, content.name, right - x - noteWidth);
		cut += name.equals(content.name) ? 0 : 1;
		CardPaint.text(g, regular, content.named ? ColorScheme.LIGHT_GRAY_COLOR : UiFormat.MUTED_TEXT, name, x, y + 36);
		if (!content.note.isEmpty())
		{
			CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, content.note, right, y + 35);
		}

		g.setColor(ColorScheme.DARK_GRAY_COLOR);
		g.fillRect(left, y + NARROW_NAMES, right - left, 1);
		int count = content.captions.length;
		for (int i = 0; i < count; i++)
		{
			int cell = (right - left) / count;
			int at = left + i * cell;
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, content.captions[i], at, y + NARROW_NAMES + 14);
			String value = CardPaint.fit(g, bold, content.values[i], cell - 2);
			cut += value.equals(content.values[i]) ? 0 : 1;
			CardPaint.text(g, bold, Color.WHITE, value, at, y + NARROW_NAMES + 28);
		}
		return cut;
	}

	private int figureWidth(Graphics2D g, Content content, int i, int scale)
	{
		return Math.max(CardPaint.width(g, small, content.captions[i]), scale * CardPaint.width(g, bold, content.values[i]));
	}

	private int figuresWidth(Graphics2D g, Content content, int scale)
	{
		int total = 0;
		for (int i = 0; i < content.captions.length; i++)
		{
			total += figureWidth(g, content, i, scale) + (i > 0 ? FIGURE_GAP : 0);
		}
		return total;
	}
}
