package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class CardColumnsTest
{
	private static final int GAP = 6;

	@Test
	public void aTallCardIsOneColumn()
	{
		CardColumns layout = CardColumns.tall(new int[]{100, 174, 174, 310, 76}, GAP);
		assertEquals(1, layout.getColumns());
		assertEquals(100 + 174 + 174 + 310 + 76 + 4 * GAP, layout.getHeight());
		assertEquals(layout.getHeight(), layout.heightOf(0));
		assertEquals(0, layout.columnOf(4));
	}

	/**
	 * A full year's sections go in two columns, split where the taller column is shortest.
	 */
	@Test
	public void aWideCardSplitsWhereItsTallerColumnIsShortest()
	{
		CardColumns layout = CardColumns.wide(new int[]{100, 174, 174, 310, 76}, GAP);
		assertEquals(2, layout.getColumns());
		// Totals and highlights (416) beside loot, most played and drops (436)
		assertEquals(174 + 174 + 76 + 2 * GAP, layout.getHeight());
		assertEquals(0, layout.columnOf(0));
		assertEquals(1, layout.columnOf(1));
		assertEquals(1, layout.columnOf(2));
		assertEquals(0, layout.columnOf(3));
		assertEquals(1, layout.columnOf(4));
		assertEquals(100 + 310 + GAP, layout.heightOf(0));
		assertEquals(layout.getHeight(), layout.heightOf(1));
	}

	/**
	 * Equal splits: the blocks stay in reading order, the first column first.
	 */
	@Test
	public void amongEqualSplitsTheBlocksKeepTheirOrder()
	{
		CardColumns layout = CardColumns.wide(new int[]{200, 200, 200, 200}, GAP);
		assertEquals(2, layout.getColumns());
		assertEquals(0, layout.columnOf(0));
		assertEquals(0, layout.columnOf(1));
		assertEquals(1, layout.columnOf(2));
		assertEquals(1, layout.columnOf(3));
	}

	/**
	 * A wide card is two columns whatever is on it, and never more: every wide card is the same width, and one with
	 * a lot on it is longer.
	 */
	@Test
	public void aWideCardIsAlwaysTwoColumns()
	{
		assertEquals(2, CardColumns.wide(new int[]{78, 60}, GAP).getColumns());
		assertEquals(78, CardColumns.wide(new int[]{78, 60}, GAP).getHeight());
		CardColumns one = CardColumns.wide(new int[]{400}, GAP);
		assertEquals(2, one.getColumns());
		assertEquals(400, one.getHeight());
		assertEquals(0, one.heightOf(1));
		assertEquals(2, CardColumns.wide(new int[0], GAP).getColumns());
		assertEquals(0, CardColumns.wide(new int[0], GAP).getHeight());
		CardColumns many = CardColumns.wide(new int[]{300, 300, 300, 300, 300, 300, 300, 300, 300}, GAP);
		assertEquals(2, many.getColumns());
		assertEquals(5 * 300 + 4 * GAP, many.getHeight());
	}

	/**
	 * A block held to a side stays there even where the other side would make the card shorter: the drops on the left
	 * and the highlights and pets on the right of every card.
	 */
	@Test
	public void aBlockHeldToASideStaysThere()
	{
		int any = CardColumns.ANY;
		// Loot by boss, drops (left), highlights (right), pets (right)
		CardColumns layout = CardColumns.wide(new int[]{204, 204, 310, 52}, GAP,
			new int[]{any, CardColumns.LEFT, CardColumns.RIGHT, CardColumns.RIGHT});
		assertEquals(CardColumns.LEFT, layout.columnOf(1));
		assertEquals(CardColumns.RIGHT, layout.columnOf(2));
		assertEquals(CardColumns.RIGHT, layout.columnOf(3));
		// Loot by boss goes where it keeps the card shortest: beside the drops (414 against 368)
		assertEquals(CardColumns.LEFT, layout.columnOf(0));
		assertEquals(204 + 204 + GAP, layout.getHeight());

		// Held to the right, a lone block stays on the right
		CardColumns right = CardColumns.wide(new int[]{100}, GAP, new int[]{CardColumns.RIGHT});
		assertEquals(CardColumns.RIGHT, right.columnOf(0));
		assertEquals(0, right.heightOf(0));
		assertEquals(100, right.getHeight());

		// The drops on the left even when the other column is far taller
		CardColumns uneven = CardColumns.wide(new int[]{500, 100}, GAP, new int[]{CardColumns.RIGHT, CardColumns.LEFT});
		assertEquals(CardColumns.LEFT, uneven.columnOf(1));
		assertEquals(500, uneven.getHeight());
	}

	/**
	 * With nothing held, the layout is the one {@link CardColumns#wide(int[], int)} always gave.
	 */
	@Test
	public void withNothingHeldTheFirstBlockStaysLeft()
	{
		int[] heights = {100, 174, 174, 310, 76};
		CardColumns free = CardColumns.wide(heights, GAP, new int[]{CardColumns.ANY, CardColumns.ANY, CardColumns.ANY,
			CardColumns.ANY, CardColumns.ANY});
		for (int i = 0; i < heights.length; i++)
		{
			assertEquals(CardColumns.wide(heights, GAP).columnOf(i), free.columnOf(i));
		}
		assertEquals(CardColumns.LEFT, free.columnOf(0));
	}
}
