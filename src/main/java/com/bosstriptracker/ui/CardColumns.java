package com.bosstriptracker.ui;

/**
 * Which column each block of a card goes in. A tall card has one column. A wide card always has two, whatever is on
 * it, so every wide card is the same width and only its length differs: the blocks go where the taller column comes
 * out shortest.
 */
final class CardColumns
{
	/**
	 * A wide card's columns: never more, so a card with a lot on it grows longer and not wider.
	 */
	static final int WIDE_COLUMNS = 2;

	private final int columns;
	private final int[] column;
	private final int[] heights;
	private final int height;

	private CardColumns(int columns, int[] column, int[] heights, int height)
	{
		this.columns = columns;
		this.column = column;
		this.heights = heights;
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

	/**
	 * @return the height of one column, gaps between its blocks included; 0 for a column with nothing in it
	 */
	int heightOf(int col)
	{
		return heights[col];
	}

	static CardColumns tall(int[] heights, int gap)
	{
		int[] column = new int[heights.length];
		int[] sums = sums(heights, column, 1, gap);
		return new CardColumns(1, column, sums, sums[0]);
	}

	/**
	 * Two columns: the split whose taller column is shortest and, among equals, the one that keeps the blocks most in
	 * reading order. A card with one block or none has it in the first column.
	 *
	 * @param heights each block's height, in the order they read
	 * @param gap     between two blocks of a column
	 */
	static CardColumns wide(int[] heights, int gap)
	{
		int[] sides = new int[heights.length];
		java.util.Arrays.fill(sides, ANY);
		return wide(heights, gap, sides);
	}

	/**
	 * A block that may go in either column.
	 */
	static final int ANY = -1;
	static final int LEFT = 0;
	static final int RIGHT = 1;

	/**
	 * Two columns, as {@link #wide(int[], int)}, with some blocks held to a side so a section is in the same place on
	 * every card.
	 *
	 * @param sides each block's column ({@link #LEFT} or {@link #RIGHT}), or {@link #ANY}
	 */
	static CardColumns wide(int[] heights, int gap, int[] sides)
	{
		int[] column = new int[heights.length];
		int[] best = null;
		int[] bestSums = null;
		int bestHeight = Integer.MAX_VALUE;
		// Every way of numbering the blocks' columns, counted up like an odometer from 0, 0, .. 0: the first found of
		// a height is the one earliest in reading order (with nothing held to a side, the first block in the first
		// column, as its columns swapped come later)
		while (true)
		{
			if (fits(column, sides))
			{
				int[] sums = sums(heights, column, WIDE_COLUMNS, gap);
				int height = Math.max(sums[0], sums[1]);
				if (height < bestHeight)
				{
					best = column.clone();
					bestSums = sums;
					bestHeight = height;
				}
			}
			int i = heights.length - 1;
			while (i >= 0 && column[i] == WIDE_COLUMNS - 1)
			{
				column[i--] = 0;
			}
			if (i < 0)
			{
				break;
			}
			column[i]++;
		}
		if (best == null)
		{
			// Only when there are no blocks
			return new CardColumns(WIDE_COLUMNS, column, new int[WIDE_COLUMNS], 0);
		}
		return new CardColumns(WIDE_COLUMNS, best, bestSums, bestHeight);
	}

	private static boolean fits(int[] column, int[] sides)
	{
		for (int i = 0; i < column.length; i++)
		{
			if (sides[i] != ANY && sides[i] != column[i])
			{
				return false;
			}
		}
		return true;
	}

	private static int[] sums(int[] heights, int[] column, int columns, int gap)
	{
		int[] sums = new int[columns];
		for (int i = 0; i < heights.length; i++)
		{
			sums[column[i]] += heights[i] + (sums[column[i]] > 0 ? gap : 0);
		}
		return sums;
	}
}
