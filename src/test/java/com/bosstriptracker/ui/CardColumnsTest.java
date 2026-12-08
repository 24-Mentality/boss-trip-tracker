package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class CardColumnsTest
{
	private static final int GAP = 6;
	private static final int PITCH = 292;

	@Test
	public void aTallCardIsOneColumn()
	{
		CardColumns layout = CardColumns.tall(new int[]{100, 174, 174, 310, 76}, GAP);
		assertEquals(1, layout.getColumns());
		assertEquals(100 + 174 + 174 + 310 + 76 + 4 * GAP, layout.getHeight());
		assertEquals(0, layout.columnOf(4));
	}

	/**
	 * A full year's sections: two columns come out nearest a preview's shape, the split the one whose taller column
	 * is shortest.
	 */
	@Test
	public void aWideCardTakesTheColumnsThatShowLargestInAPreview()
	{
		int[] heights = {100, 174, 174, 310, 76};
		CardColumns layout = CardColumns.wide(heights, GAP, PITCH, 8, columns -> 110);
		assertEquals(2, layout.getColumns());
		// Totals and highlights (416) beside loot, most played and drops (436)
		assertEquals(174 + 174 + 76 + 2 * GAP, layout.getHeight());
		assertEquals(0, layout.columnOf(0));
		assertEquals(1, layout.columnOf(1));
		assertEquals(1, layout.columnOf(2));
		assertEquals(0, layout.columnOf(3));
		assertEquals(1, layout.columnOf(4));
		double wide = CardColumns.previewScale(2 * PITCH + 8, layout.getHeight() + 110);
		double tall = CardColumns.previewScale(PITCH + 8, CardColumns.tall(heights, GAP).getHeight() + 110);
		assertTrue(wide > 1.5 * tall);
	}

	/**
	 * Equal splits: the blocks stay in reading order, the first column first.
	 */
	@Test
	public void amongEqualSplitsTheBlocksKeepTheirOrder()
	{
		CardColumns layout = CardColumns.wide(new int[]{200, 200, 200, 200}, GAP, PITCH, 8, columns -> 110);
		assertEquals(2, layout.getColumns());
		assertEquals(0, layout.columnOf(0));
		assertEquals(0, layout.columnOf(1));
		assertEquals(1, layout.columnOf(2));
		assertEquals(1, layout.columnOf(3));
	}

	/**
	 * A card with little on it already fits a preview: more columns would only shrink it.
	 */
	@Test
	public void aShortCardStaysOneColumn()
	{
		assertEquals(1, CardColumns.wide(new int[]{78, 60}, GAP, PITCH, 8, columns -> 110).getColumns());
		assertEquals(1, CardColumns.wide(new int[]{400}, GAP, PITCH, 8, columns -> 110).getColumns());
		assertEquals(1, CardColumns.wide(new int[0], GAP, PITCH, 8, columns -> 110).getColumns());
	}

	@Test
	public void aPictureThatFitsThePreviewKeepsItsSize()
	{
		assertEquals(1.0, CardColumns.previewScale(500, 300), 1e-9);
		assertEquals(0.5, CardColumns.previewScale(1_100, 300), 1e-9);
		assertEquals(0.25, CardColumns.previewScale(600, 1_400), 1e-9);
	}
}
