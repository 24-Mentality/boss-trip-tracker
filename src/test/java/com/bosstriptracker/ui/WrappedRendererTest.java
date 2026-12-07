package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.view.Wrapped;
import com.bosstriptracker.view.Words;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.Test;

public class WrappedRendererTest
{
	private static final long NOW = 1_797_800_000_000L;
	private static final Words KILLS = new Words("kill", "lair");
	private static final Words RAIDS = new Words("raid", "raid");
	private static final Words DELVES = new Words("delve", "burrow");

	/**
	 * A heavy year at the bosses with the longest names: 600 px wide, and nothing cut short.
	 */
	@Test
	public void aFullYearFitsAt600Px() throws Exception
	{
		WrappedRenderer renderer = new WrappedRenderer(ZoneOffset.UTC);
		BufferedImage image = renderer.render(full(), WrappedRendererTest::placeholderIcon);
		// For looking at the layout
		File out = new File("build/wrapped-preview.png");
		out.getParentFile().mkdirs();
		ImageIO.write(image, "PNG", out);
		assertEquals(600, image.getWidth());
		assertEquals(0, renderer.getTruncations());
		assertTrue(image.getHeight() > 600);
	}

	/**
	 * Sections with nothing to say are left out, so a thin card is shorter.
	 */
	@Test
	public void aThinCardLeavesSectionsOut()
	{
		WrappedRenderer renderer = new WrappedRenderer(ZoneOffset.UTC);
		Wrapped thin = Wrapped.builder()
			.title("December 2026 Wrapped")
			.trips(3)
			.activeMs(40 * 60_000L)
			.units(Collections.emptyMap())
			.loot(0).costs(15_000).net(-15_000)
			.topBosses(Collections.singletonList(new Wrapped.BossLine("Vorkath", 1, 40 * 60_000L, 0, KILLS, -15_000)))
			.uniques(Collections.emptyList())
			.pets(Collections.emptyList())
			.createdAt(NOW)
			.build();
		BufferedImage image = renderer.render(thin, id -> null);
		assertEquals(0, renderer.getTruncations());
		assertTrue(image.getHeight() < renderer.render(full(), id -> null).getHeight() / 2);
	}

	/**
	 * An ordinary run without a unique is no highlight; a rare one is. Sections left off aren't drawn.
	 */
	@Test
	public void onlyANotableDryStreakIsAHighlight()
	{
		WrappedRenderer renderer = new WrappedRenderer(ZoneOffset.UTC);
		Wrapped rare = full();
		Wrapped ordinary = rare.toBuilder().driest(new Wrapped.Streak("Vorkath", 84, KILLS, 1 / 1.5)).build();
		Wrapped none = rare.toBuilder().driest(null).build();
		int withStreak = renderer.render(rare, id -> null).getHeight();
		assertEquals(renderer.render(none, id -> null).getHeight(), renderer.render(ordinary, id -> null).getHeight());
		assertTrue(withStreak > renderer.render(ordinary, id -> null).getHeight());

		Wrapped bare = rare.without(java.util.EnumSet.allOf(com.bosstriptracker.view.WrappedSection.class));
		assertTrue(bare.getTopBosses().isEmpty());
		assertTrue(renderer.render(bare, id -> null).getHeight() < withStreak / 3);
		assertEquals(0, renderer.getTruncations());
	}

	/**
	 * RuneLite's records add two things to the card, and a card without them is the height it always was.
	 */
	@Test
	public void recordsAddTheAllLootLinesAndLootByBoss()
	{
		WrappedRenderer renderer = new WrappedRenderer(ZoneOffset.UTC);
		Wrapped with = full();
		Wrapped without = with.toBuilder().recordLoot(0).recordKills(0).lootByBoss(Collections.emptyList()).build();
		int rows = with.getLootByBoss().size();
		assertEquals(2 * (50 + 24 + rows * 30 + 6), renderer.render(with, WrappedRendererTest::placeholderIcon).getHeight()
			- renderer.render(without, WrappedRendererTest::placeholderIcon).getHeight());
		assertEquals("123B of it from 123,456 kills outside tracked trips,", WrappedRenderer.recordsNote(with)[0]);
		assertEquals("123,456 kills · 12,345 on tracked trips", WrappedRenderer.lootDetail(with.getLootByBoss().get(0)));
		assertEquals("1,234 kills · not tracked", WrappedRenderer.lootDetail(with.getLootByBoss().get(2)));
		assertEquals("123 raids", WrappedRenderer.lootDetail(with.getLootByBoss().get(3)));
	}

	@Test
	public void hoursReadAsHoursAndMinutes()
	{
		assertEquals("45m", WrappedRenderer.hours(45 * 60_000L + 59_000));
		assertEquals("1h 00m", WrappedRenderer.hours(3_600_000L));
		assertEquals("1,234h 05m", WrappedRenderer.hours(1_234 * 3_600_000L + 5 * 60_000L));
	}

	private static Wrapped full()
	{
		Map<String, Integer> units = new LinkedHashMap<>();
		units.put("kills", 12_345);
		units.put("delves", 1_234);
		units.put("raids", 123);
		List<Wrapped.BossLine> bosses = Arrays.asList(
			new Wrapped.BossLine("Doom of Mokhaiotl", 1, 123 * 3_600_000L, 1_234, DELVES, -123_400_000L),
			new Wrapped.BossLine("Fractured Archive", 2, 99 * 3_600_000L, 123, RAIDS, 1_234_500_000L),
			new Wrapped.BossLine("Theatre of Blood", 3, 80 * 3_600_000L, 99, RAIDS, 999_900_000L),
			new Wrapped.BossLine("Phantom Muspah", 4, 60 * 3_600_000L, 9_999, KILLS, 456_700_000L),
			new Wrapped.BossLine("Duke Sucellus", 5, 30 * 60_000L, 12, KILLS, 1_200_000L));
		List<Wrapped.Drop> uniques = new ArrayList<>();
		for (int i = 0; i < 9; i++)
		{
			uniques.add(new Wrapped.Drop(100 + i, i % 3 + 1));
		}
		return Wrapped.builder()
			.title("September 2026 Wrapped")
			.playerName("Twelve Chars")
			.trackedSince(1_790_500_000_000L)
			.trips(1_234)
			.activeMs(1_234 * 3_600_000L)
			.units(units)
			.loot(12_345_600_000L)
			.costs(1_234_500_000L)
			.net(-11_111_100_000L)
			.deaths(1_234)
			.recordLoot(123_456_700_000L)
			.recordKills(123_456)
			.lootByBoss(Arrays.asList(
				new Wrapped.LootLine("Thermonuclear Smoke Devil", 6, 123_456_700_000L, 123_456, 12_345, KILLS),
				new Wrapped.LootLine("Doom of Mokhaiotl", 1, 12_345_600_000L, 12_345, 1_234, DELVES),
				new Wrapped.LootLine("Chambers of Xeric Challenge Mode", 7, 1_234_500_000L, 1_234, 0, KILLS),
				new Wrapped.LootLine("Fractured Archive", 2, 123_400_000L, 123, 123, RAIDS),
				new Wrapped.LootLine("Phantom Muspah", 4, 1_200_000L, 12, 0, KILLS)))
			.bestBoss(bosses.get(1))
			.topBosses(bosses)
			.bestTrip(new Wrapped.TripLine("Doom of Mokhaiotl", 1_790_500_000_000L, 1_234_500_000L))
			.biggestDrop(new Wrapped.DropLine(300, "Tumeken's shadow (uncharged)", "Thermonuclear Smoke Devil", 1_234_500_000L))
			.mostDeaths(new Wrapped.BossDeaths("Thermonuclear Smoke Devil", 1_234))
			.worstDeath(new Wrapped.DeathLine("Fractured Archive", 1_790_500_000_000L, 500_000))
			.driest(new Wrapped.Streak("Doom of Mokhaiotl", 12_345, DELVES, 1 / 1234.5))
			.uniques(uniques)
			.pets(Collections.singletonList(new Wrapped.Drop(200, 1)))
			.busiestDay(new Wrapped.Day(LocalDate.of(2026, 9, 23), 1_234))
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
