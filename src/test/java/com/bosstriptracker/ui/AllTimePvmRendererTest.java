package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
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
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntFunction;
import javax.imageio.ImageIO;
import org.junit.Test;

public class AllTimePvmRendererTest
{
	private static final long NOW = 1_797_800_000_000L;

	/**
	 * A long career at the bosses and drops with the longest names: two columns wide, and nothing cut short.
	 */
	@Test
	public void aFullCardFits() throws Exception
	{
		AllTimePvmRenderer renderer = new AllTimePvmRenderer(ZoneOffset.UTC);
		BufferedImage image = drawn(renderer, full(), AllTimePvmRendererTest::placeholderIcon);
		// For looking at the layout
		File out = new File("build/all-time-preview.png");
		out.getParentFile().mkdirs();
		ImageIO.write(image, "PNG", out);
		assertEquals(2 * (2 * 292 + 8), image.getWidth());
		assertEquals(0, renderer.getTruncations());
	}

	/**
	 * Since when the Loot Tracker has the loot is said with the card's sources, under the sections, not in the header.
	 */
	@Test
	public void theFootnoteSaysSinceWhenTheLootIs()
	{
		AllTimePvmRenderer renderer = new AllTimePvmRenderer(ZoneOffset.UTC);
		assertEquals("From RuneLite's Loot Tracker (loot since 27 Jul 2023) and Chat Commands. Loot at today's prices, before"
			+ " supplies and other costs.", renderer.source(full()));
		assertEquals("From RuneLite's Loot Tracker and Chat Commands. Loot at today's prices, before supplies and other costs.",
			renderer.source(full().toBuilder().since(null).build()));
		assertEquals("All-time PvM Wrapped", AllTimePvm.TITLE);
	}

	/**
	 * Laid out wide, the same card is two columns, as wide as a wide Wrapped card.
	 */
	@Test
	public void aWideCardIsTwoColumnsWhateverIsOnIt() throws Exception
	{
		AllTimePvmRenderer renderer = new AllTimePvmRenderer(ZoneOffset.UTC);
		BufferedImage wide = renderer.render(full(), AllTimePvmRendererTest::placeholderIcon, id -> null);
		ImageIO.write(wide, "PNG", new File("build/all-time-wide-preview.png"));
		assertEquals(0, renderer.getTruncations());
		assertEquals(2 * (2 * 292 + 8), wide.getWidth());
		assertEquals(wide.getWidth(), renderer.render(full().toBuilder().topLoot(Collections.emptyList()).mostKilled(Collections.emptyList()).biggestDrops(Collections.emptyList()).topDrop(null).highlights(Collections.emptyList()).pets(Collections.emptyList()).build(), id -> null,
			id -> null).getWidth());
	}

	/**
	 * Every boss row has an icon, a boss this plugin doesn't track from the hiscores, and the card draws exactly the
	 * icons it says it does: those are the ones loaded before it is drawn.
	 */
	@Test
	public void everyBossHasAnIconAndTheCardListsTheIconsItDraws()
	{
		List<AllTimePvm.Boss> loot = Arrays.asList(
			new AllTimePvm.Boss("Maggot King", 1, 0, 1_058, 1_058, 481_390_000L, null),
			new AllTimePvm.Boss("Kree'arra", 11_832, 77, 57, 57, 57_900_000L, null),
			new AllTimePvm.Boss("Hespori", 22_994, 0, 12, 12, 1_200_000L, null));
		AllTimePvm card = full().toBuilder().topLoot(loot).mostKilled(Arrays.asList(loot.get(1), loot.get(0))).build();
		Set<Integer> items = new TreeSet<>();
		Set<Integer> sprites = new TreeSet<>();
		AllTimePvmRenderer renderer = new AllTimePvmRenderer(ZoneOffset.UTC);
		renderer.render(card, id ->
		{
			items.add(id);
			return placeholderIcon(id);
		}, id ->
		{
			sprites.add(id);
			return placeholderIcon(id);
		});

		// Kree'arra's own icon from the hiscores, in the header and in its row; its dearest drop is only the fallback
		assertEquals(new TreeSet<>(Arrays.asList(77)), sprites);
		assertEquals(sprites, new TreeSet<>(AllTimePvmRenderer.spriteIcons(card)));
		assertTrue(AllTimePvmRenderer.itemIcons(card).containsAll(items));
		assertTrue(items.contains(1) && items.contains(22_994) && !items.contains(11_832));
		for (AllTimePvm.Boss boss : card.getTopLoot())
		{
			assertTrue(boss.getName(), boss.getIconItemId() > 0 || boss.getIconSpriteId() > 0);
		}
		// With the hiscore icon not loaded, the dearest drop stands in
		Set<Integer> fallback = new TreeSet<>();
		renderer.render(card, id ->
		{
			fallback.add(id);
			return placeholderIcon(id);
		}, id -> null);
		assertTrue(fallback.contains(11_832));
	}

	@Test
	public void sectionsLeftOffMakeAShorterCard()
	{
		AllTimePvmRenderer renderer = new AllTimePvmRenderer(ZoneOffset.UTC);
		int whole = drawn(renderer, full(), id -> null).getHeight();
		int bare = drawn(renderer, full().toBuilder().topLoot(Collections.emptyList()).mostKilled(Collections.emptyList()).biggestDrops(Collections.emptyList()).pets(Collections.emptyList()).build(), id -> null).getHeight();
		assertTrue(bare + " of " + whole, bare < whole / 2);
		assertEquals(0, renderer.getTruncations());
	}

	/**
	 * A new account with one boss and no loot record: just the totals and the list.
	 */
	@Test
	public void aKillCountAloneMakesACard()
	{
		AllTimePvmRenderer renderer = new AllTimePvmRenderer(ZoneOffset.UTC);
		AllTimePvm.Boss kraken = new AllTimePvm.Boss("Kraken", 0, 0, 735, 0, 0, null);
		AllTimePvm card = AllTimePvm.builder()
			.kills(735).bosses(1).loot(0).lootKills(0)
			.topLoot(Collections.emptyList())
			.mostKilled(Collections.singletonList(kraken))
			.biggestDrops(Collections.emptyList())
			.pets(Collections.emptyList())
			.createdAt(NOW)
			.build();
		assertTrue(drawn(renderer, card, id -> null).getHeight() > 200);
		assertEquals(0, renderer.getTruncations());
		assertNull(AllTimePvmRenderer.headerBoss(card));
	}

	/**
	 * Each highlight is a caption over a name and a figure, and adds one row to the card.
	 */
	@Test
	public void highlightsSayWhatTheyAreInTheirCaption()
	{
		AllTimePvm.Highlight lucky = new AllTimePvm.Highlight(AllTimePvm.Highlight.Kind.LUCKIEST, "Maggot King", null, 7, 3.14, 0.031, 0, 0);
		assertEquals("Luckiest boss · 7 uniques, 3.1 expected", AllTimePvmRenderer.caption(lucky));
		assertEquals("Top 3%", AllTimePvmRenderer.value(lucky));
		AllTimePvm.Highlight dry = new AllTimePvm.Highlight(AllTimePvm.Highlight.Kind.DRIEST, "Vorkath", null, 1, 6.02, 0.0004, 0, 0);
		assertEquals("Driest boss · 1 unique, 6.0 expected", AllTimePvmRenderer.caption(dry));
		assertEquals("Driest 1%", AllTimePvmRenderer.value(dry));
		// A boss whose luck is approximate (a team's size, estimated kills) carries no share of players
		assertEquals("Dry (approx.)", AllTimePvmRenderer.value(
			new AllTimePvm.Highlight(AllTimePvm.Highlight.Kind.DRIEST, "Theatre of Blood", null, 47, 67.6, 0, 0, 0)));
		assertEquals("Lucky (approx.)", AllTimePvmRenderer.value(
			new AllTimePvm.Highlight(AllTimePvm.Highlight.Kind.LUCKIEST, "Nex", null, 9, 1.2, 0, 0, 0)));
		AllTimePvm.Highlight paid = new AllTimePvm.Highlight(AllTimePvm.Highlight.Kind.LOOT_PER_KILL, "Nex", null, 16_040_000L, 0, 0, 0, 0);
		assertEquals("Most loot per kill", AllTimePvmRenderer.caption(paid));
		assertEquals("16.0M", AllTimePvmRenderer.value(paid));
		AllTimePvm.Highlight most = new AllTimePvm.Highlight(AllTimePvm.Highlight.Kind.MOST_OF_ONE, "Elder venator fang", "Maggot King",
			7, 0, 0, 0, 0);
		assertEquals("Most of one drop · Maggot King", AllTimePvmRenderer.caption(most));
		assertEquals("x7", AllTimePvmRenderer.value(most));

		AllTimePvmRenderer renderer = new AllTimePvmRenderer(ZoneOffset.UTC);
		// Without the drops, so the highlights' column is the longer one
		AllTimePvm base = full().toBuilder().biggestDrops(Collections.emptyList()).build();
		int without = drawn(renderer, base, id -> null).getHeight();
		// The longest names and figures the rows could carry
		AllTimePvm with = base.toBuilder().highlights(Arrays.asList(
			// "Lucky (approx.)", the longest a luck line's figure gets
			new AllTimePvm.Highlight(AllTimePvm.Highlight.Kind.LUCKIEST, "Thermonuclear Smoke Devil", null, 1_234, 1_234.5, 0, 0, 0),
			new AllTimePvm.Highlight(AllTimePvm.Highlight.Kind.DRIEST, "Theatre of Blood: Hard Mode", null, 1_234, 1_234.5, 0.35, 0, 0),
			new AllTimePvm.Highlight(AllTimePvm.Highlight.Kind.LOOT_PER_KILL, "Thermonuclear Smoke Devil", null, 1_234_500_000L, 0, 0, 0, 0),
			new AllTimePvm.Highlight(AllTimePvm.Highlight.Kind.MOST_OF_ONE, "Tumeken's shadow (uncharged)", "Thermonuclear Smoke Devil",
				12_345, 0, 0, 0, 0)))
			.build();
		int height = drawn(renderer, with, id -> null).getHeight();
		assertEquals(0, renderer.getTruncations());
		// The highlights' column grows by a title, four rows and the gap under the block, or less when the other is longer
		assertTrue(height > without && height <= without + 2 * (22 + 4 * 36 + 6));
	}

	/**
	 * The most valuable drops as tiles, and the drop of all-time on its strip, fit.
	 */
	@Test
	public void dropsAsTilesAndTheDropOfAllTime() throws Exception
	{
		AllTimePvmRenderer renderer = new AllTimePvmRenderer(ZoneOffset.UTC);
		AllTimePvm card = full();
		BufferedImage list = renderer.render(card, id -> null, id -> null);
		ImageIO.write(list, "PNG", new File("build/all-time-tiles-preview.png"));
		assertEquals(0, renderer.getTruncations());
		BufferedImage noStrip = renderer.render(card.toBuilder().topDrop(null).build(), id -> null,
			id -> null);
		assertTrue(noStrip.getHeight() < list.getHeight());

		assertEquals("Drop of all-time", AllTimePvmRenderer.TOP_DROP_CAPTION);
		assertEquals("Theatre of Blood: Hard Mode · x12 received", AllTimePvmRenderer.topDropDetail(card.getTopDrop()));
		assertEquals("Nex", AllTimePvmRenderer.topDropDetail(new AllTimePvm.DropLine(1, "Ancient hilt", 1, 400_000_000L, "Nex")));
	}

	/**
	 * The totals are in the header, at the card's ordinary text size: a card with every section left off is the
	 * header and the footer and nothing between.
	 */
	@Test
	public void theHeaderHoldsTheTotals() throws Exception
	{
		AllTimePvmRenderer renderer = new AllTimePvmRenderer(ZoneOffset.UTC);
		AllTimePvm bare = full().toBuilder().topLoot(Collections.emptyList()).mostKilled(Collections.emptyList()).biggestDrops(Collections.emptyList()).topDrop(null).pets(Collections.emptyList()).build();
		BufferedImage wide = renderer.render(bare, id -> null, id -> null);
		assertEquals(0, renderer.getTruncations());
		assertTrue(wide.getHeight() < 2 * 200);
	}

	@Test
	public void logSlotsReadAsFilledOfAll()
	{
		assertEquals("1,045/1,699", AllTimePvmRenderer.logSlots(1_045, 1_699));
		assertEquals("1,045", AllTimePvmRenderer.logSlots(1_045, 0));
	}

	/**
	 * Top bosses by loot opens the left column and Most killed the right on every card. Here the drops' names wrap, so
	 * the card would be shorter the other way round (a player's card of 14 December 2026 came out that way).
	 */
	@Test
	public void theLootIsOnTheLeftAndTheKillsOnTheRightWhicheverIsShorter()
	{
		AllTimePvmRenderer renderer = new AllTimePvmRenderer(ZoneOffset.UTC);
		BufferedImage card = drawn(renderer, full(), id -> null);
		int scale = CardRenderer.SCALE;
		assertEquals(scale * (24 + 5 * CardRenderer.BOSS_ROW), firstBlock(card, scale * CardRenderer.PAD + 1));
		assertEquals(scale * (24 + 5 * 16 + 4), firstBlock(card, scale * CardRenderer.WIDTH + 1));

		// With no loot recorded the left column is empty, and the kills take it
		AllTimePvm noLoot = full().toBuilder().topLoot(Collections.emptyList()).biggestDrops(Collections.emptyList()).topDrop(null).build();
		assertEquals(scale * (24 + 5 * 16 + 4), firstBlock(drawn(renderer, noLoot, id -> null), scale * CardRenderer.PAD + 1));
	}

	/**
	 * The height in pixels of the first section under the header, read down one pixel column at a section's edge: the
	 * card's background shows between sections.
	 */
	private static int firstBlock(BufferedImage card, int x)
	{
		int background = CardRenderer.BACKGROUND.getRGB();
		int y = 0;
		// The margin, the header, the gap under it
		for (int run = 0; run < 3; run++)
		{
			boolean gap = card.getRGB(x, y) == background;
			while ((card.getRGB(x, y) == background) == gap)
			{
				y++;
			}
		}
		int top = y;
		while (card.getRGB(x, y) != background)
		{
			y++;
		}
		return y - top;
	}

	@Test
	public void theLootIsSaidToBeFromFewerKillsWhenItIs()
	{
		assertEquals("4,342 kills (35 with loot) · 10K per kill",
			AllTimePvmRenderer.detail(new AllTimePvm.Boss("Vorkath", 1, 0, 4_342, 35, 350_000, null)));
		assertEquals("1,058 kills · 455K per kill",
			AllTimePvmRenderer.detail(new AllTimePvm.Boss("Maggot King", 1, 0, 1_058, 1_058, 481_390_000L, null)));
		// A handful the Loot Tracker missed isn't worth a mark
		assertEquals("1,064 kills · 454K per kill",
			AllTimePvmRenderer.detail(new AllTimePvm.Boss("Maggot King", 1, 0, 1_064, 1_060, 481_390_000L, null)));
		assertEquals("1 kill · 5,000 per kill", AllTimePvmRenderer.detail(new AllTimePvm.Boss("Nex", 1, 0, null, 1, 5_000, null)));
	}

	@Test
	public void bestTimesReadAsMinutesAndSeconds()
	{
		assertEquals("1:19.2", AllTimePvmRenderer.time(79.2));
		assertEquals("0:48.6", AllTimePvmRenderer.time(48.6));
		assertEquals("16:03.0", AllTimePvmRenderer.time(963.0));
		assertEquals("1:36:38", AllTimePvmRenderer.time(5_798.4));
	}

	private static AllTimePvm full()
	{
		List<AllTimePvm.Boss> loot = Arrays.asList(
			new AllTimePvm.Boss("Thermonuclear Smoke Devil", 1, 0, 12_345, 12_345, 12_345_600_000L, 5_798.4),
			new AllTimePvm.Boss("Tombs of Amascut", 2, 0, 1_234, 999, 1_234_500_000L, null),
			new AllTimePvm.Boss("Phosani's Nightmare", 3, 0, 4_342, 35, 999_900_000L, 291.6),
			new AllTimePvm.Boss("Doom of Mokhaiotl", 4, 0, null, 86, 456_700_000L, null),
			new AllTimePvm.Boss("Duke Sucellus", 5, 0, 1_083, 1_081, 1_200_000L, 49.2));
		List<AllTimePvm.Boss> killed = Arrays.asList(
			loot.get(0),
			new AllTimePvm.Boss("Theatre of Blood: Hard Mode", 0, 0, 11_111, 0, 0, 5_798.4),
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
				new AllTimePvm.DropLine(12, "Torva platebody (damaged)", 123, 456_700_000L, "Thermonuclear Smoke Devil"),
				new AllTimePvm.DropLine(13, "Enhanced crystal weapon seed", 1, 99_900_000L, "Corrupted Gauntlet"),
				new AllTimePvm.DropLine(14, "Elder venator fang", 7, 92_300_000L, "Maggot King"),
				new AllTimePvm.DropLine(15, "Zaryte vambraces", 7, 88_500_000L, "Nex")))
			.topDrop(new AllTimePvm.DropLine(10, "Scythe of vitur (uncharged)", 12, 1_234_500_000L, "Theatre of Blood: Hard Mode"))
			.pets(pets)
			.combatTasks(9_999)
			.logSlots(1_699)
			.logSlotsMax(1_699)
			.createdAt(NOW)
			.build();
	}

	private static BufferedImage drawn(AllTimePvmRenderer renderer, AllTimePvm card, IntFunction<Image> icons)
	{
		return renderer.render(card, icons, id -> null);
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
