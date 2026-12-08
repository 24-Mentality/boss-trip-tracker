package com.bosstriptracker.ui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.view.AllTimePvm;
import com.bosstriptracker.view.BossOption;
import com.bosstriptracker.view.DrynessView;
import com.bosstriptracker.view.HomeView;
import com.bosstriptracker.view.ItemView;
import com.bosstriptracker.view.LifetimeView;
import com.bosstriptracker.view.Wrapped;
import com.bosstriptracker.view.Words;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class HomePanelTest
{
	private static final Words RAIDS = new Words("raid", "Archive");

	@Test
	public void timeIsInHoursAndMinutes()
	{
		assertEquals("0m", HomePanel.hours(59_000));
		assertEquals("48m", HomePanel.hours(48 * 60_000L));
		assertEquals("23h 19m", HomePanel.hours(23 * 3_600_000L + 19 * 60_000L + 59_000));
		assertEquals("1,234h 0m", HomePanel.hours(1_234 * 3_600_000L));
	}

	/**
	 * The header's figure has a third of the width: from a hundred hours on it gives the hours alone.
	 */
	@Test
	public void theHeadersTimeDropsTheMinutesOnceItIsLong()
	{
		assertEquals("48m", HomePanel.hoursShort(48 * 60_000L));
		assertEquals("99h 59m", HomePanel.hoursShort(99 * 3_600_000L + 59 * 60_000L));
		assertEquals("100h", HomePanel.hoursShort(100 * 3_600_000L + 59 * 60_000L));
		assertEquals("1,234h", HomePanel.hoursShort(1_234 * 3_600_000L));
	}

	@Test
	public void aTripsLineSaysItsBossesWordAndHowLongItTook()
	{
		HomeView.TripLine raid = new HomeView.TripLine("t", "fractured_archive", "Fractured Archive", 0, 1, 1, RAIDS, 1_500_000, -125_000);
		assertEquals("1 raid · 25m", HomePanel.tripDetail(raid));
		HomeView.TripLine kills = new HomeView.TripLine("t", "vorkath", "Vorkath", 0, 1, 12, Words.KILLS, 3_900_000, 1_250_000);
		assertEquals("12 kills · 1h 5m", HomePanel.tripDetail(kills));
	}

	/**
	 * The all-time lists are worded as the all-time card words them.
	 */
	@Test
	public void anAllTimeBossAndDropAreWordedAsOnTheCard()
	{
		AllTimePvm.Boss boss = new AllTimePvm.Boss("Vorkath", 0, 0, 4_342, 33, 330_000, 79.2);
		assertEquals("4,342 kills · 10K per kill", HomePanel.lootDetail(boss));
		assertEquals("1 kill · 0 per kill", HomePanel.lootDetail(new AllTimePvm.Boss("Nex", 0, 0, 1, 0, 0, null)));
		assertEquals("x6 · 92M each · Maggot King",
			HomePanel.dropDetail(new AllTimePvm.DropLine(33634, "Elder venator fang", 6, 92_000_000, "Maggot King")));
		assertEquals("Vorkath", HomePanel.dropDetail(new AllTimePvm.DropLine(1, "Draconic visage", 1, 2_000_000, "Vorkath")));
	}

	/**
	 * Figures from tracked trips carry an asterisk, explained once under the page.
	 */
	@Test
	public void theFootSaysWhatTheAsteriskMeans()
	{
		assertEquals("* Tracked trips only", HomePanel.trackedFoot(null));
		assertTrue(HomePanel.trackedFoot(1_790_750_000_000L).startsWith("* Tracked trips only (since "));
	}

	/**
	 * Hovering a boss's icon names it and says whether it opens the panel.
	 */
	@Test
	public void aBossesIconSaysWhetherItOpensThePanel()
	{
		BossOption archive = new BossOption("fractured_archive", "Fractured Archive", 0, true, true, true);
		String opens = HomePanel.bossTip(archive, true, true);
		assertTrue(opens.startsWith("Fractured Archive (beta)\nTrip in progress.\nOpens this panel on its Trip tab"));
		BossOption vorkath = new BossOption("vorkath", "Vorkath", 0, false, false, false);
		assertTrue(HomePanel.bossTip(vorkath, true, false).startsWith("Vorkath\nDoesn't open this panel when you enter its area"));
		assertTrue(HomePanel.bossTip(vorkath, false, false).contains("\"Open panel on entry\" is off in the settings"));
		// A click on the icon switches it, and the tip says which way
		assertTrue(opens.endsWith("Click to stop it opening the panel."));
		assertTrue(HomePanel.bossTip(vorkath, true, false).endsWith("Click to have it open the panel."));
		assertTrue(!HomePanel.bossTip(vorkath, false, false).contains("Click"));
	}

	/**
	 * The month button names the month its card is made of: this one unless another was picked, with the year when
	 * it isn't this year's.
	 */
	@Test
	public void theMonthButtonNamesItsMonth()
	{
		java.time.YearMonth december = java.time.YearMonth.of(2026, 12);
		assertEquals("December", HomePanel.monthButton(null, december));
		assertEquals("November", HomePanel.monthButton(java.time.YearMonth.of(2026, 11), december));
		assertEquals("December 2025", HomePanel.monthButton(java.time.YearMonth.of(2025, 12), december));
	}

	/**
	 * A drop of the month or year says its boss, and the kill count and day where it dropped on a tracked trip.
	 */
	@Test
	public void aBestDropSaysWhereAndWhenItDropped()
	{
		String tracked = HomePanel.bestDetail(new Wrapped.DropLine(1, "Elder venator fang", "Maggot King", 92_000_000L,
			1_796_601_600_000L, 1_043));
		assertTrue(tracked, tracked.startsWith("Maggot King · KC 1,043 · "));
		assertTrue(tracked, tracked.endsWith(" Dec"));
		assertEquals("Nex", HomePanel.bestDetail(new Wrapped.DropLine(2, "Torva platebody (damaged)", "Nex", 400_000_000L, null, null)));
		assertEquals("Theatre of Blood · x2 received",
			AllTimePvmRenderer.topDropDetail(new AllTimePvm.DropLine(3, "Scythe of vitur (uncharged)", 2, 1_500_000_000L, "Theatre of Blood")));
	}

	/**
	 * A tile's name breaks onto a second line at a space, and is cut only when that isn't enough.
	 */
	@Test
	public void aTilesNameTakesTwoLines()
	{
		java.awt.FontMetrics metrics = new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_RGB).createGraphics()
			.getFontMetrics(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, 10));
		int letter = metrics.charWidth('m');
		assertArrayEquals(new String[]{"Dragon axe"}, DropTiles.wrap(metrics, "Dragon axe", 10 * letter));
		assertArrayEquals(new String[]{"Elder venator", "fang"}, DropTiles.wrap(metrics, "Elder venator fang", 13 * letter));
		assertArrayEquals(new String[]{"Tumeken's shadow", "(uncharged)"}, DropTiles.wrap(metrics, "Tumeken's shadow (uncharged)", 16 * letter));
		String[] cut = DropTiles.wrap(metrics, "Enhanced crystal weapon seed", 10 * letter);
		assertEquals("Enhanced", cut[0]);
		assertTrue(cut[1], cut[1].endsWith("..") && metrics.stringWidth(cut[1]) <= 10 * letter);
	}

	/**
	 * A card's tiles are two to a row, each row as tall as its tile with the most lines: the figure, the name and the
	 * boss, with a line more where a name has to break.
	 */
	@Test
	public void aCardsTilesAreAsTallAsTheirLines()
	{
		java.awt.Graphics2D g = new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_RGB).createGraphics();
		java.awt.Font small = net.runelite.client.ui.FontManager.getRunescapeSmallFont();
		DropTiles.Tile brief = new DropTiles.Tile(1, 1, 5_000_000L, "Dragon axe", "Vorkath");
		DropTiles.Tile longer = new DropTiles.Tile(2, 3, 900_000_000L, "Tumeken's shadow (uncharged)", "Tombs of Amascut");
		assertEquals(0, DropTiles.height(g, small, java.util.Collections.emptyList(), 16, 284));
		int one = DropTiles.height(g, small, java.util.Arrays.asList(brief, brief), 16, 284);
		// Two tiles in the room one and a half lines of the list take (a line is 30)
		assertTrue(one + " px", one >= 29 && one <= 44);
		// Six ordinary drops as tiles are shorter than the six lines of the list
		assertTrue(3 * one + 2 * 4 < 6 * 30);
		int broken = DropTiles.height(g, small, java.util.Arrays.asList(brief, longer), 16, 284);
		assertEquals(one + 11, broken);
		// Three rows and the two gaps between them
		assertEquals(3 * one + 2 * 4, DropTiles.height(g, small, java.util.Collections.nCopies(6, brief), 16, 284));
		assertEquals(3 * one + 2 * 4, DropTiles.height(g, small, java.util.Collections.nCopies(5, brief), 16, 284));
		// A drop with no boss known is a line shorter, but never shorter than its icon
		assertTrue(DropTiles.height(g, small, java.util.Collections.singletonList(new DropTiles.Tile(1, 1, 1, "Dragon axe", null)), 16, 284) >= 29);
		g.dispose();
	}

	@Test
	public void luckIsAShareOfPlayersNeverUnderOnePercent()
	{
		HomeView.Luck lucky = new HomeView.Luck("vorkath", "Vorkath", 0, 4, 1.6, 0.083);
		assertEquals("Top 8%", HomePanel.share("Top", lucky));
		assertEquals("4 uniques, 1.6 expected", HomePanel.luckDetail(lucky));
		HomeView.Luck dry = new HomeView.Luck("vorkath", "Vorkath", 0, 1, 9.0, 0.0001);
		assertEquals("Driest 1%", HomePanel.share("Driest", dry));
		assertEquals("1 unique, 9.0 expected", HomePanel.luckDetail(dry));
	}

	/**
	 * The line under the bosses' icons says how many of them open the panel when their area is entered.
	 */
	@Test
	public void theEntryLineCountsTheBossesThatOpenThePanel()
	{
		List<BossOption> bosses = Arrays.asList(new BossOption("vorkath", "Vorkath", 0, false, false, false),
			new BossOption("fractured_archive", "Fractured Archive", 0, false, true, true),
			new BossOption("doom", "Doom of Mokhaiotl", 0, true, false, false));
		assertEquals("Opens on entry: every boss", HomePanel.entryNote(true, Collections.emptySet(), bosses));
		assertEquals("Opens on entry: 2 of 3", HomePanel.entryNote(true, Collections.singleton("fractured_archive"), bosses));
		// A boss switched off that is no longer listed doesn't count against the ones that are
		assertEquals("Opens on entry: every boss", HomePanel.entryNote(true, Collections.singleton("gone"), bosses));
		assertEquals("Opens on entry: 0 of 3", HomePanel.entryNote(true, new java.util.HashSet<>(Arrays.asList("vorkath",
			"fractured_archive", "doom")), bosses));
		// The setting itself off: no boss opens it, whatever is ticked
		assertEquals("Opens on entry: off", HomePanel.entryNote(false, Collections.emptySet(), bosses));
	}

	/**
	 * A boss's Lifetime tab says what RuneLite's own records have for it, whether or not a trip was ever tracked
	 * here: two Fractured Archive raids completed on another client show as KC 2 with their loot.
	 */
	@Test
	public void lifetimeSaysTheAllTimeKillCountAndLoot()
	{
		LifetimeView twoRaids = lifetime(DrynessView.AllTime.builder().lootKills(2).killCount(2).build())
			.allTimeLoot(Collections.<ItemView>emptyList())
			.allTimeLootValue(1_240_000)
			.build();
		assertEquals("All-time: KC 2 · 1.24M loot", LifetimePanel.allTime(twoRaids));

		// A kill count with no loot record (the Loot Tracker forgot the boss, or was off)
		assertEquals("All-time: KC 4,342", LifetimePanel.allTime(lifetime(DrynessView.AllTime.builder().killCount(4_342).build()).build()));
		// Loot kills the game's count doesn't know of yet: the larger of the two
		assertEquals("All-time: KC 2,636", LifetimePanel.allTime(lifetime(DrynessView.AllTime.builder().lootKills(2_636).killCount(2_630)
			.build()).build()));
		assertEquals("All-time: KC 7", LifetimePanel.allTime(lifetime(DrynessView.AllTime.builder().lootKills(7).build()).build()));

		// No records at all: no line
		assertNull(LifetimePanel.allTime(lifetime(null).build()));
		assertNull(LifetimePanel.allTime(lifetime(DrynessView.AllTime.builder().build()).build()));
		assertNotNull(twoRaids.getDryness().getAllTime());
		assertTrue(twoRaids.getTrips() == 0);
	}

	private static LifetimeView.LifetimeViewBuilder lifetime(DrynessView.AllTime allTime)
	{
		return LifetimeView.builder().dryness(DrynessView.builder().allTime(allTime).words(RAIDS).build());
	}
}
