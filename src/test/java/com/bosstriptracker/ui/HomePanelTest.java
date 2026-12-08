package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.view.DrynessView;
import com.bosstriptracker.view.HomeView;
import com.bosstriptracker.view.ItemView;
import com.bosstriptracker.view.LifetimeView;
import com.bosstriptracker.view.Words;
import java.util.Collections;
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

	@Test
	public void aTripsLineSaysItsBossesWordAndItsNet()
	{
		HomeView.TripLine raid = new HomeView.TripLine("t", "fractured_archive", "Fractured Archive", 0, 1, 1, RAIDS, 1_500_000, -125_000);
		assertEquals("1 raid: -125K", plain(HomePanel.recentValue(raid)));
		HomeView.TripLine kills = new HomeView.TripLine("t", "vorkath", "Vorkath", 0, 1, 12, Words.KILLS, 1_500_000, 1_250_000);
		assertEquals("12 kills: 1.25M", plain(HomePanel.recentValue(kills)));
	}

	@Test
	public void aBossesLineIsWhatItMadeAndItsRate()
	{
		HomeView.BossLine boss = new HomeView.BossLine("vorkath", "Vorkath", 0, 12, 300, Words.KILLS, 20 * 3_600_000L, 460_000_000);
		assertEquals("460M · 23M/hr", HomePanel.bossValue(boss));
		// No time tracked: no rate to divide by
		assertEquals("-2M · 0/hr", HomePanel.bossValue(new HomeView.BossLine("v", "V", 0, 1, 0, Words.KILLS, 0, -2_000_000)));
	}

	@Test
	public void luckIsAShareOfPlayersNeverUnderOnePercent()
	{
		assertEquals("Top 8%", HomePanel.share("Top", new HomeView.Luck("Vorkath", 4, 1.6, 0.083)));
		assertEquals("Driest 1%", HomePanel.share("Driest", new HomeView.Luck("Vorkath", 0, 9.0, 0.0001)));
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

	private static String plain(String html)
	{
		return html.replaceAll("<[^>]+>", "");
	}
}
