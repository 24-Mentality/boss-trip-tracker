package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.view.AllTimePvm;
import com.bosstriptracker.view.WrappedSection;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.Test;

public class AllTimePvmRendererTest
{
	private static final long NOW = 1_797_800_000_000L;

	/**
	 * A long career at the bosses and drops with the longest names: 600 px wide, and nothing cut short.
	 */
	@Test
	public void aFullCardFitsAt600Px() throws Exception
	{
		AllTimePvmRenderer renderer = new AllTimePvmRenderer(ZoneOffset.UTC);
		BufferedImage image = renderer.render(full(), AllTimePvmRendererTest::placeholderIcon);
		// For looking at the layout
		File out = new File("build/all-time-preview.png");
		out.getParentFile().mkdirs();
		ImageIO.write(image, "PNG", out);
		assertEquals(600, image.getWidth());
		assertEquals(0, renderer.getTruncations());
	}

	@Test
	public void sectionsLeftOffMakeAShorterCard()
	{
		AllTimePvmRenderer renderer = new AllTimePvmRenderer(ZoneOffset.UTC);
		int whole = renderer.render(full(), id -> null).getHeight();
		int bare = renderer.render(full().without(EnumSet.of(WrappedSection.ALL_TIME_TOP_LOOT, WrappedSection.ALL_TIME_MOST_KILLED,
			WrappedSection.ALL_TIME_BIGGEST_DROPS, WrappedSection.ALL_TIME_PETS)), id -> null).getHeight();
		assertTrue(bare < whole / 3);
		assertEquals(0, renderer.getTruncations());
	}

	/**
	 * A new account with one boss and no loot record: just the totals and the list.
	 */
	@Test
	public void aKillCountAloneMakesACard()
	{
		AllTimePvmRenderer renderer = new AllTimePvmRenderer(ZoneOffset.UTC);
		AllTimePvm.Boss kraken = new AllTimePvm.Boss("Kraken", 0, 735, 0, 0, null);
		AllTimePvm card = AllTimePvm.builder()
			.kills(735).bosses(1).loot(0).lootKills(0)
			.topLoot(Collections.emptyList())
			.mostKilled(Collections.singletonList(kraken))
			.biggestDrops(Collections.emptyList())
			.pets(Collections.emptyList())
			.createdAt(NOW)
			.build();
		assertTrue(renderer.render(card, id -> null).getHeight() > 200);
		assertEquals(0, renderer.getTruncations());
		assertEquals(0, AllTimePvmRenderer.headerIcon(card));
	}

	@Test
	public void theLootIsSaidToBeFromFewerKillsWhenItIs()
	{
		assertEquals("4,342 kills · loot from 35 · 10K a kill",
			AllTimePvmRenderer.detail(new AllTimePvm.Boss("Vorkath", 1, 4_342, 35, 350_000, null)));
		assertEquals("1,058 kills · 455K a kill",
			AllTimePvmRenderer.detail(new AllTimePvm.Boss("Maggot King", 1, 1_058, 1_058, 481_390_000L, null)));
		assertEquals("1 kill · 5,000 a kill", AllTimePvmRenderer.detail(new AllTimePvm.Boss("Nex", 1, null, 1, 5_000, null)));
	}

	@Test
	public void bestTimesReadAsMinutesAndSeconds()
	{
		assertEquals("1:19", AllTimePvmRenderer.time(79.2));
		assertEquals("0:48", AllTimePvmRenderer.time(48.6));
		assertEquals("16:03", AllTimePvmRenderer.time(963.0));
		assertEquals("1:36:38", AllTimePvmRenderer.time(5_798.4));
	}

	private static AllTimePvm full()
	{
		List<AllTimePvm.Boss> loot = Arrays.asList(
			new AllTimePvm.Boss("Thermonuclear Smoke Devil", 1, 12_345, 12_345, 12_345_600_000L, 5_798.4),
			new AllTimePvm.Boss("Tombs of Amascut", 2, 1_234, 999, 1_234_500_000L, null),
			new AllTimePvm.Boss("Phosani's Nightmare", 3, 4_342, 35, 999_900_000L, 291.6),
			new AllTimePvm.Boss("Doom of Mokhaiotl", 4, null, 86, 456_700_000L, null),
			new AllTimePvm.Boss("Duke Sucellus", 5, 1_083, 1_081, 1_200_000L, 49.2));
		List<AllTimePvm.Boss> killed = Arrays.asList(
			loot.get(0),
			new AllTimePvm.Boss("Theatre of Blood: Hard Mode", 0, 11_111, 0, 0, 5_798.4),
			loot.get(2), loot.get(1), loot.get(4));
		List<Integer> pets = new ArrayList<>();
		for (int i = 0; i < 14; i++)
		{
			pets.add(300 + i);
		}
		return AllTimePvm.builder()
			.playerName("Twelve Chars")
			.since(1_690_500_000_000L)
			.kills(123_456)
			.bosses(48)
			.loot(123_456_700_000L)
			.lootKills(98_765)
			.topLoot(loot)
			.mostKilled(killed)
			.biggestDrops(Arrays.asList(
				new AllTimePvm.DropLine(10, "Scythe of vitur (uncharged)", 12, 1_234_500_000L, "Theatre of Blood"),
				new AllTimePvm.DropLine(11, "Tumeken's shadow (uncharged)", 1, 999_900_000L, "Tombs of Amascut"),
				new AllTimePvm.DropLine(12, "Torva platebody (damaged)", 123, 456_700_000L, "Thermonuclear Smoke Devil")))
			.pets(pets)
			.createdAt(NOW)
			.build();
	}

	private static Image placeholderIcon(int itemId)
	{
		BufferedImage icon = new BufferedImage(36, 32, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = icon.createGraphics();
		g.setColor(new Color(90 + itemId % 100, 120, 160));
		g.fillOval(4, 4, 26, 24);
		g.dispose();
		return icon;
	}
}
