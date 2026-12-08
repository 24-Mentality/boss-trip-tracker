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
}
