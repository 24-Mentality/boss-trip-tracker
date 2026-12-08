package com.bosstriptracker.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import net.runelite.client.ui.ColorScheme;

/**
 * The top of a Wrapped or all-time card, one block: the boss's icon, the card's name and whose it is, and the card's
 * totals as a small caption over each figure. Where the card is wide enough the totals sit beside the name, in one row
 * or two; otherwise they go in rows under it. Everything is at the size the rest of the card is written in.
 */
final class CardHeader
{
	private static final int PAD = 8;
	private static final int INNER = 8;
	private static final int NAMES = 44;
	/**
	 * A block of totals with a line under one of its figures is this much taller.
	 */
	private static final int SUB = 10;
	private static final int ROW = 32;
	private static final int ICON = 42;
	private static final int CELL_GAP = 14;
	/**
	 * The room above and below two rows of totals beside the names.
	 */
	private static final int GRID_PAD = 6;
	/**
	 * The least room left between the name and the totals beside it.
	 */
	private static final int NAMES_GAP = 18;
	private static final Color TEXT = ColorScheme.LIGHT_GRAY_COLOR;

	private final Font regular;
	private final Font bold;
	private final Font small;

	/**
	 * What a header says.
	 */
	static final class Content
	{
		Image picture;
		String title = "";
		/**
		 * A shorter way to say {@link #title} ("Dec 2026 Wrapped"), used when that lets the totals stay beside it; null
		 * for none.
		 */
		String titleShort;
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
		/**
		 * A figure's colour; null, or a null entry, for the usual one.
		 */
		Color[] colors;
		/**
		 * A small line under a figure; null, or a null entry, for none.
		 */
		String[] subs;
		/**
		 * How many of the totals go in the first row when they are under the name; 0 for all in one row.
		 */
		int firstRow;
	}

	CardHeader(Font regular, Font bold, Font small)
	{
		this.regular = regular;
		this.bold = bold;
		this.small = small;
	}

	/**
	 * Where the totals go beside the names: the title written, the totals' rows and the width of each column of them.
	 */
	private static final class Beside
	{
		final String title;
		final int[][] rows;
		final int[] columns;

		Beside(String title, int[][] rows, int[] columns)
		{
			this.title = title;
			this.rows = rows;
			this.columns = columns;
		}
	}

	/**
	 * @param width the whole card's: the header runs across every column
	 */
	int height(Graphics2D g, Content content, int width)
	{
		Beside beside = beside(g, content, width);
		if (beside != null)
		{
			return besideHeight(content, beside);
		}
		int height = NAMES;
		for (int[] row : rows(content))
		{
			height += ROW + (hasSub(content, row[0], row[1]) ? SUB : 0);
		}
		return height + (content.captions.length > 0 ? 4 : 0);
	}

	private static int besideHeight(Content content, Beside beside)
	{
		if (beside.rows.length <= 1)
		{
			return NAMES + (hasSub(content, 0, content.captions.length) ? SUB : 0);
		}
		int height = 2 * GRID_PAD;
		for (int[] row : beside.rows)
		{
			height += ROW + (hasSub(content, row[0], row[1]) ? SUB : 0);
		}
		return height;
	}

	/**
	 * @return how many of its texts had to be cut short to fit
	 */
	int draw(Graphics2D g, Content content, int y, int width)
	{
		int height = height(g, content, width);
		g.setColor(ColorScheme.DARKER_GRAY_COLOR);
		g.fillRect(PAD, y, width - 2 * PAD, height);
		g.setColor(ColorScheme.BRAND_ORANGE);
		g.fillRect(PAD, y, 3, height);
		Beside beside = beside(g, content, width);
		if (beside == null)
		{
			return stacked(g, content, y, width);
		}
		drawBeside(g, content, beside, y, width, height);
		return 0;
	}

	/**
	 * The totals go to the right of the names where there is room: in one row, else in the two rows they would make
	 * under the names, with a shorter title when that is what lets them fit.
	 *
	 * @return how they are laid out there, or null when they have to go under the names
	 */
	private Beside beside(Graphics2D g, Content content, int width)
	{
		if (content.captions.length == 0)
		{
			return new Beside(content.title, new int[0][], new int[0]);
		}
		int room = width - 2 * (PAD + INNER) - (content.picture != null ? ICON : 0) - NAMES_GAP;
		int[][] oneRow = {{0, content.captions.length}};
		int[][] split = rows(content);
		for (int[][] rows : split.length > 1 ? new int[][][]{oneRow, split} : new int[][][]{oneRow})
		{
			int[] columns = columns(g, content, rows);
			int cells = (columns.length - 1) * CELL_GAP;
			for (int column : columns)
			{
				cells += column;
			}
			for (String title : new String[]{content.title, content.titleShort})
			{
				if (title != null && namesWidth(g, content, title, rows.length > 1) + cells <= room)
				{
					return new Beside(title, rows, columns);
				}
			}
		}
		return null;
	}

	/**
	 * The width of each column of totals: that of the widest total in it.
	 */
	private int[] columns(Graphics2D g, Content content, int[][] rows)
	{
		int count = 0;
		for (int[] row : rows)
		{
			count = Math.max(count, row[1] - row[0]);
		}
		int[] columns = new int[count];
		for (int[] row : rows)
		{
			for (int i = row[0]; i < row[1]; i++)
			{
				columns[i - row[0]] = Math.max(columns[i - row[0]], cellWidth(g, content, i));
			}
		}
		return columns;
	}

	/**
	 * @param ownLine whether the note has a line of its own under the name, as it does beside two rows of totals
	 */
	private int namesWidth(Graphics2D g, Content content, String title, boolean ownLine)
	{
		int note = content.note.isEmpty() ? 0 : CardPaint.width(g, small, content.note);
		int name = CardPaint.width(g, regular, content.name);
		return Math.max(CardPaint.width(g, bold, title), ownLine ? Math.max(name, note) : name + (note > 0 ? 8 + note : 0));
	}

	private void drawBeside(Graphics2D g, Content content, Beside beside, int y, int width, int height)
	{
		int right = width - PAD - INNER;
		int x = PAD + INNER;
		boolean ownLine = beside.rows.length > 1 && !content.note.isEmpty();
		// The names' lines, centred on the block's height
		int middle = y + height / 2 - (ownLine ? 7 : 0);
		if (content.picture != null)
		{
			CardPaint.icon(g, content.picture, x, y + height / 2 - 16, 36, 32);
			x += ICON;
		}
		CardPaint.text(g, bold, Color.WHITE, beside.title, x, middle - 3);
		CardPaint.text(g, regular, content.named ? TEXT : UiFormat.MUTED_TEXT, content.name, x, middle + 14);
		if (ownLine)
		{
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, content.note, x, middle + 28);
		}
		else if (!content.note.isEmpty())
		{
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, content.note, x + CardPaint.width(g, regular, content.name) + 8, middle + 14);
		}

		int cells = (beside.columns.length - 1) * CELL_GAP;
		for (int column : beside.columns)
		{
			cells += column;
		}
		if (beside.rows.length <= 1)
		{
			boolean sub = hasSub(content, 0, content.captions.length);
			int at = right - cells;
			for (int i = 0; i < content.captions.length; i++)
			{
				cell(g, content, i, at, y + (sub ? 15 : 17), right);
				at += beside.columns[i] + CELL_GAP;
			}
			return;
		}
		int top = y + GRID_PAD;
		for (int[] row : beside.rows)
		{
			int at = right - cells;
			for (int i = row[0]; i < row[1]; i++)
			{
				cell(g, content, i, at, top + 13, right);
				at += beside.columns[i - row[0]] + CELL_GAP;
			}
			top += ROW + (hasSub(content, row[0], row[1]) ? SUB : 0);
		}
	}

	private int stacked(Graphics2D g, Content content, int y, int width)
	{
		int left = PAD + INNER;
		int right = width - PAD - INNER;
		int x = left;
		if (content.picture != null)
		{
			CardPaint.icon(g, content.picture, left, y + 6, 36, 32);
			x += ICON;
		}
		String title = CardPaint.fit(g, bold, content.title, right - x);
		int cut = title.equals(content.title) ? 0 : 1;
		CardPaint.text(g, bold, Color.WHITE, title, x, y + 19);
		int noteWidth = content.note.isEmpty() ? 0 : CardPaint.width(g, small, content.note) + 6;
		String name = CardPaint.fit(g, regular, content.name, right - x - noteWidth);
		cut += name.equals(content.name) ? 0 : 1;
		CardPaint.text(g, regular, content.named ? TEXT : UiFormat.MUTED_TEXT, name, x, y + 36);
		if (!content.note.isEmpty())
		{
			CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, content.note, right, y + 35);
		}

		int top = y + NAMES;
		for (int[] row : rows(content))
		{
			g.setColor(ColorScheme.DARK_GRAY_COLOR);
			g.fillRect(left, top, right - left, 1);
			int count = row[1] - row[0];
			int cell = (right - left) / count;
			for (int i = row[0]; i < row[1]; i++)
			{
				String value = CardPaint.fit(g, bold, content.values[i], cell - 2);
				cut += value.equals(content.values[i]) ? 0 : 1;
				cell(g, content, i, left + (i - row[0]) * cell, top + 14, right, value);
			}
			top += ROW + (hasSub(content, row[0], row[1]) ? SUB : 0);
		}
		return cut;
	}

	private void cell(Graphics2D g, Content content, int i, int x, int captionBaseline, int right)
	{
		cell(g, content, i, x, captionBaseline, right, content.values[i]);
	}

	/**
	 * One total: its caption, its figure under it and, for some, a small line under that.
	 */
	private void cell(Graphics2D g, Content content, int i, int x, int captionBaseline, int right, String value)
	{
		CardPaint.text(g, small, UiFormat.MUTED_TEXT, content.captions[i], x, captionBaseline);
		Color color = content.colors != null && content.colors[i] != null ? content.colors[i] : TEXT;
		CardPaint.text(g, bold, color, value, x, captionBaseline + 16);
		String sub = sub(content, i);
		if (sub != null)
		{
			// Kept inside the block when it is longer than its figure's place
			String fitted = CardPaint.fit(g, small, sub, right - PAD - INNER);
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, fitted, Math.min(x, right - CardPaint.width(g, small, fitted)),
				captionBaseline + 28);
		}
	}

	/**
	 * The totals' rows when they are under the names, each as {first, one past the last}.
	 */
	private static int[][] rows(Content content)
	{
		int count = content.captions.length;
		if (count == 0)
		{
			return new int[0][];
		}
		return content.firstRow <= 0 || content.firstRow >= count ? new int[][]{{0, count}}
			: new int[][]{{0, content.firstRow}, {content.firstRow, count}};
	}

	private static String sub(Content content, int i)
	{
		return content.subs == null || content.subs[i] == null || content.subs[i].isEmpty() ? null : content.subs[i];
	}

	private static boolean hasSub(Content content, int from, int to)
	{
		for (int i = from; i < to; i++)
		{
			if (sub(content, i) != null)
			{
				return true;
			}
		}
		return false;
	}

	private int cellWidth(Graphics2D g, Content content, int i)
	{
		int width = Math.max(CardPaint.width(g, small, content.captions[i]), CardPaint.width(g, bold, content.values[i]));
		String sub = sub(content, i);
		return sub == null ? width : Math.max(width, CardPaint.width(g, small, sub));
	}
}
