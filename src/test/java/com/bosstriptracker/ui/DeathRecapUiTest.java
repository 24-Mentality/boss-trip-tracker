package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.view.DeathRecapView;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.Test;

public class DeathRecapUiTest
{
	/**
	 * A death at Vorkath as the card and the panel show it.
	 */
	static DeathRecapView typical()
	{
		List<DeathRecapView.Point> points = new ArrayList<>();
		int[] hitpoints = {99, 99, 78, 78, 78, 94, 94, 62, 62, 62, 62, 41, 41, 57, 57, 57, 30, 30, 30, 0};
		for (int i = 0; i < hitpoints.length; i++)
		{
			int damage = i > 0 && hitpoints[i] < hitpoints[i - 1] ? hitpoints[i - 1] - hitpoints[i] : 0;
			points.add(new DeathRecapView.Point(hitpoints[i], 60 - i, damage));
		}
		List<DeathRecapView.Line> lines = Arrays.asList(
			new DeathRecapView.Line(17, DeathRecapView.LineKind.HIT, "Hit 21: Vorkath"),
			new DeathRecapView.Line(14, DeathRecapView.LineKind.ATE, "Ate Shark"),
			new DeathRecapView.Line(12, DeathRecapView.LineKind.HIT, "Hit 32: Vorkath"),
			new DeathRecapView.Line(8, DeathRecapView.LineKind.HIT, "Venom 6"),
			new DeathRecapView.Line(8, DeathRecapView.LineKind.HIT, "Hit 15: Zombified Spawn"),
			new DeathRecapView.Line(6, DeathRecapView.LineKind.ATE, "Drank Saradomin brew"),
			new DeathRecapView.Line(3, DeathRecapView.LineKind.HIT, "Hit 27: Vorkath"),
			new DeathRecapView.Line(0, DeathRecapView.LineKind.HIT, "Hit 30: source unknown"));
		return new DeathRecapView("trip", "Vorkath", 1_796_660_000_000L, 99, 77, points, lines,
			Arrays.asList("Protect from Magic", "Rigour"), 131, 100_000, 48_250L, null);
	}

	/**
	 * Everything as long and as large as it can be.
	 */
	static DeathRecapView worstCase()
	{
		List<DeathRecapView.Point> points = new ArrayList<>();
		List<DeathRecapView.Line> lines = new ArrayList<>();
		for (int i = 0; i < 20; i++)
		{
			points.add(new DeathRecapView.Point(i % 2 == 0 ? 999 : 0, i % 3 == 0 ? 999 : 0, i % 2 == 0 ? 0 : 999));
			lines.add(new DeathRecapView.Line(19 - i, DeathRecapView.LineKind.HIT, "Hit 9999: Wwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwww"));
			lines.add(new DeathRecapView.Line(19 - i, DeathRecapView.LineKind.ATE, "Drank Extended super antifire potion mix"));
		}
		return new DeathRecapView("trip", "The Doom of Mokhaiotl the Wwwwwwwwwwwwwwwwwwwwww", 1_796_660_000_000L, 999, 999, points, lines,
			Arrays.asList("Protect from Missiles", "Incredible Reflexes", "Superhuman Strength", "Ultimate Strength", "Rapid Restore"),
			99_999, 12_400_000_000L, 12_400_000_000L, "/Users/someone/.runelite/plugin-data/boss-trip-tracker/death-recaps-1/recap-1.gif");
	}

	@Test
	public void theCardHoldsATypicalDeathWithoutCuttingAnything() throws Exception
	{
		DeathRecapRenderer renderer = new DeathRecapRenderer(ZoneOffset.UTC);
		BufferedImage image = renderer.render(typical());
		assertEquals(600, image.getWidth());
		assertEquals(0, renderer.getTruncations());
		assertTrue(image.getHeight() > 400 && image.getHeight() < 800);
		File out = new File("build/death-recap-preview.png");
		out.getParentFile().mkdirs();
		ImageIO.write(image, "PNG", out);
	}

	@Test
	public void aLongDeathIsCutToTheCardAndSaysSo()
	{
		DeathRecapRenderer renderer = new DeathRecapRenderer(ZoneOffset.UTC);
		BufferedImage image = renderer.render(worstCase());
		assertEquals(600, image.getWidth());
		// 40 events: the newest 18 are listed under a line counting the rest
		assertTrue(renderer.getTruncations() > 0);
		assertTrue(image.getHeight() < 1_000);

		DeathRecapView empty = new DeathRecapView("trip", "Vorkath", 1L, 99, 77,
			Collections.singletonList(new DeathRecapView.Point(0, 0, 0)), Collections.emptyList(), Collections.emptyList(),
			0, 0, null, null);
		assertNotNull(renderer.render(empty));
		assertEquals(0, renderer.getTruncations());
	}

	/**
	 * For looking at the panel's box: build/death-recap-panel-preview.png.
	 */
	@Test
	public void thePanelShowsATypicalDeath() throws Exception
	{
		BufferedImage[] image = new BufferedImage[1];
		javax.swing.SwingUtilities.invokeAndWait(() ->
		{
			DeathRecapPanel panel = new DeathRecapPanel(typical(), new DeathRecapPanel.Actions()
			{
				@Override
				public void shareRecap(DeathRecapView recap)
				{
				}

				@Override
				public void showReplay(DeathRecapView recap)
				{
				}
			});
			panel.setSize(217, panel.getPreferredSize().height);
			panel.doLayout();
			for (java.awt.Component child : panel.getComponents())
			{
				child.doLayout();
			}
			assertTrue(panel.getPreferredSize().height > 150);
			image[0] = new BufferedImage(217, panel.getPreferredSize().height, BufferedImage.TYPE_INT_RGB);
			java.awt.Graphics2D g = image[0].createGraphics();
			panel.printAll(g);
			g.dispose();
		});
		File out = new File("build/death-recap-panel-preview.png");
		out.getParentFile().mkdirs();
		ImageIO.write(image[0], "PNG", out);
	}

	@Test
	public void whatADeathCost()
	{
		assertEquals("Cost: 100K fee + 48.2K supplies", DeathRecapPanel.costLine(typical()));
		DeathRecapView free = new DeathRecapView("trip", "Theatre of Blood", 1L, 99, 77,
			Collections.singletonList(new DeathRecapView.Point(0, 0, 0)), Collections.emptyList(), Collections.emptyList(),
			0, 0, null, null);
		assertNull(DeathRecapPanel.costLine(free));
		DeathRecapView supplies = new DeathRecapView("trip", "Theatre of Blood", 1L, 99, 77,
			Collections.singletonList(new DeathRecapView.Point(0, 0, 0)), Collections.emptyList(), Collections.emptyList(),
			0, 0, 250_000L, null);
		assertEquals("Cost: 250K supplies", DeathRecapPanel.costLine(supplies));
	}

	@Test
	public void aLongLineIsCutToThePanel()
	{
		String cut = DeathRecapPanel.fit("-11.4s  Hit 9999: Wwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwww", text -> text.length() * 6);
		assertTrue(cut, cut.endsWith("...") && cut.length() * 6 <= DeathRecapPanel.LINE_WIDTH);
		assertEquals("-0.6s  Hit 30: Vorkath", DeathRecapPanel.fit("-0.6s  Hit 30: Vorkath", text -> text.length() * 6));
	}

	@Test
	public void theGraphScalesToWhatWasReached()
	{
		assertEquals(99, RecapGraph.scale(typical()));
		assertEquals(999, RecapGraph.scale(worstCase()));
		// A boost above your level raises the top
		DeathRecapView boosted = new DeathRecapView("trip", "Vorkath", 1L, 99, 77,
			Arrays.asList(new DeathRecapView.Point(115, 70, 0), new DeathRecapView.Point(0, 70, 115)), Collections.emptyList(),
			Collections.emptyList(), 115, 0, null, null);
		assertEquals(115, RecapGraph.scale(boosted));
	}
}
