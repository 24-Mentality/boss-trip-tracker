package com.bosstriptracker.ui;

import java.util.function.IntUnaryOperator;

/**
 * Which column each block of a card goes in. A tall card has one column. A wide card takes the number of columns,
 * and the blocks in each, that leave it largest inside a chat app's preview of a picture: a long, narrow card is
 * shrunk there until nothing on it can be read.
 */
final class CardColumns
{
	/**
	 * The most Discord shows of a picture in a chat before it is clicked, in its own pixels (from use; Discord
	 * doesn't publish it). Only the shape matters here.
	 */
	static final int PREVIEW_WIDTH = 550;
	static final int PREVIEW_HEIGHT = 350;
	static final int MAX_COLUMNS = 3;

	private final int columns;
	private final int[] column;
	private final int height;

	private CardColumns(int columns, int[] column, int height)
	{
		this.columns = columns;
		this.column = column;
		this.height = height;
	}

	int getColumns()
	{
		return columns;
	}

	/**
	 * @return the column of a block, 0 for the first
	 */
	int columnOf(int block)
	{
		return column[block];
	}

	/**
	 * @return the height of the tallest column, gaps between its blocks included
	 */
	int getHeight()
	{
		return height;
	}

	static CardColumns tall(int[] heights, int gap)
	{
		int[] column = new int[heights.length];
		return new CardColumns(1, column, tallest(heights, column, 1, gap));
	}

	/**
	 * @param heights     each block's height, in the order they read
	 * @param gap         between two blocks of a column
	 * @param pitch       from one column's left edge to the next's
	 * @param extraWidth  what the card is wider than its columns
	 * @param extraHeight what the card is taller than its tallest column (header, footer, padding), by column count
	 */
	static CardColumns wide(int[] heights, int gap, int pitch, int extraWidth, IntUnaryOperator extraHeight)
	{
		CardColumns best = tall(heights, gap);
		double bestScale = previewScale(pitch + extraWidth, best.height + extraHeight.applyAsInt(1));
		for (int columns = 2; columns <= Math.min(MAX_COLUMNS, heights.length); columns++)
		{
			CardColumns packed = pack(heights, columns, gap);
			double scale = previewScale(columns * pitch + extraWidth, packed.height + extraHeight.applyAsInt(columns));
			if (scale > bestScale)
			{
				best = packed;
				bestScale = scale;
			}
		}
		return best;
	}

	/**
	 * @return how much of its size a picture keeps in the preview: 0.5 for one shown at half its width and height
	 */
	static double previewScale(int width, int height)
	{
		return Math.min(1, Math.min((double) PREVIEW_WIDTH / width, (double) PREVIEW_HEIGHT / height));
	}

	/**
	 * The split into that many columns whose tallest is shortest. Among equals, the one that keeps the blocks most
	 * in reading order.
	 */
	private static CardColumns pack(int[] heights, int columns, int gap)
	{
		int[] column = new int[heights.length];
		int[] best = null;
		int bestHeight = Integer.MAX_VALUE;
		// Every way of numbering the blocks' columns, counted up like an odometer from 0, 0, .. 0: the first found of
		// a height is the one earliest in reading order
		while (true)
		{
			if (used(column, columns))
			{
				int height = tallest(heights, column, columns, gap);
				if (height < bestHeight)
				{
					best = column.clone();
					bestHeight = height;
				}
			}
			int i = heights.length - 1;
			while (i >= 0 && column[i] == columns - 1)
			{
				column[i--] = 0;
			}
			if (i < 0)
			{
				break;
			}
			column[i]++;
		}
		return new CardColumns(columns, best, bestHeight);
	}

	/**
	 * Every column has a block, and a column's first block comes before the next column's: the same split is not
	 * tried again with its columns swapped.
	 */
	private static boolean used(int[] column, int columns)
	{
		int next = 0;
		for (int c : column)
		{
			if (c > next)
			{
				return false;
			}
			if (c == next)
			{
				next++;
			}
		}
		return next == columns;
	}

	private static int tallest(int[] heights, int[] column, int columns, int gap)
	{
		int[] sums = new int[columns];
		int tallest = 0;
		for (int i = 0; i < heights.length; i++)
		{
			sums[column[i]] += heights[i] + (sums[column[i]] > 0 ? gap : 0);
			tallest = Math.max(tallest, sums[column[i]]);
		}
		return tallest;
	}
}
