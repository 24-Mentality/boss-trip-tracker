package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.model.AccountHistory;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.view.ProfitGoalView;
import java.util.Arrays;
import java.util.Collections;
import net.runelite.http.api.item.ItemPrice;
import org.junit.Test;

public class ProfitGoalTest
{
	@Test
	public void gpAmountsAsTyped()
	{
		assertEquals(Long.valueOf(250_000_000), GpInput.parse("250m"));
		assertEquals(Long.valueOf(1_500_000_000), GpInput.parse(" 1.5B "));
		assertEquals(Long.valueOf(300_000), GpInput.parse("300 k"));
		assertEquals(Long.valueOf(12_000_000), GpInput.parse("12,000,000 gp"));
		assertEquals(Long.valueOf(5), GpInput.parse("5"));
		// Not amounts: an item's name, nothing, a negative, more than could ever be made
		assertNull(GpInput.parse("Twisted bow"));
		assertNull(GpInput.parse(""));
		assertNull(GpInput.parse(null));
		assertNull(GpInput.parse("-5m"));
		assertNull(GpInput.parse("0"));
		assertNull(GpInput.parse("99999999b"));
		assertNull(GpInput.parse("3rd age bow"));
	}

	@Test
	public void earnedIsTheNetOfEveryBossesTripsSinceTheGoalWasSet()
	{
		AccountHistory history = new AccountHistory();
		history.boss("maggot_king").getTrips().add(trip(1_000, 500_000, 100_000));
		history.boss("maggot_king").getTrips().add(trip(5_000, 300_000, 50_000));
		Trip open = trip(9_000, 80_000, 20_000);
		open.setEndedAt(null);
		history.boss("vorkath").getTrips().add(trip(6_000, 0, 70_000));
		history.boss("vorkath").getTrips().add(open);

		// From 5,000 on: 250k at the Maggot King, a 70k loss and the 60k in progress at Vorkath
		assertEquals(240_000, ProfitGoalView.earned(history, 5_000, null));
		assertEquals(180_000, ProfitGoalView.earned(history, 5_000, open));
		assertEquals(640_000, ProfitGoalView.earned(history, 0, null));
		assertEquals(0, ProfitGoalView.earned(history, 10_000, null));
	}

	@Test
	public void theRestInTripsAndHoursAtTheBossShown()
	{
		ProfitGoalView goal = new ProfitGoalView(250_000_000, 0, null, 12_400_000, 1, 5_000_000, 7_700_000, "Vorkath");
		assertEquals(237_600_000, goal.getRemaining());
		assertFalse(goal.isReached());
		assertEquals(0.0496, goal.getProgress(), 1e-9);
		assertEquals(47.52, goal.getHoursToGo(), 1e-9);
		// 30.86 trips: 31
		assertEquals(Long.valueOf(31), goal.getTripsToGo());
		assertEquals("12.4M / 250M", ProfitGoalCard.figure(goal));
		assertEquals("Profit goal", ProfitGoalCard.heading(goal));
		assertEquals("Profit goal", ProfitGoalCard.heading(null));
		assertEquals("237M to go", ProfitGoalCard.toGo(goal));
		assertEquals("About 31 trips · 48 h", ProfitGoalCard.pace(goal));
		// The small card: the figure and the share in the bar, the rest on one line
		assertEquals("12.4M / 250M · 5.0%", ProfitGoalCard.barText(goal));
		assertEquals("237M to go · 31 trips · 48 h", ProfitGoalCard.summary(goal));

		// A boss that loses money never gets there; a loss so far is no progress
		ProfitGoalView losing = new ProfitGoalView(1_000_000, 0, null, -50_000, 1, 0, 0, "Vorkath");
		assertNull(losing.getHoursToGo());
		assertNull(losing.getTripsToGo());
		assertNull(ProfitGoalCard.pace(losing));
		assertEquals(0, losing.getProgress(), 0);
		assertEquals(1_050_000, losing.getRemaining());

		ProfitGoalView reached = new ProfitGoalView(1_000_000, 4151, "Abyssal whip", 1_300_000, 1, 10, 10, "Vorkath");
		assertTrue(reached.isReached());
		assertEquals(1, reached.getProgress(), 0);
		assertEquals("Reached, by 300K", ProfitGoalCard.toGo(reached));
		assertEquals("Reached, by 300K", ProfitGoalCard.summary(reached));
		assertNull(ProfitGoalCard.pace(reached));
		assertEquals("Saving for", ProfitGoalCard.heading(reached));
		assertEquals("About 9,999+ trips · 9,999+ h",
			ProfitGoalCard.pace(new ProfitGoalView(999_999_999_999L, 0, null, 0, 1, 1_234, 1_234, "Vorkath")));
		assertEquals("About 1 trip · 0.5 h",
			ProfitGoalCard.pace(new ProfitGoalView(1_000_000, 0, null, 0, 1, 2_000_000, 1_000_000, "Vorkath")));
	}

	@Test
	public void anItemIsPickedByItsExactNameOrWhenItsTheOnlyOne()
	{
		ItemPrice bow = item(20997, "Twisted bow");
		ItemPrice kit = item(1, "Twisted bow ornament kit");
		assertEquals(bow, TrackerPanel.pickItem(Arrays.asList(kit, bow), "twisted BOW "));
		assertNull(TrackerPanel.pickItem(Arrays.asList(kit, bow), "twisted"));
		assertEquals(kit, TrackerPanel.pickItem(Collections.singletonList(kit), "ornament"));
		assertNull(TrackerPanel.pickItem(Collections.emptyList(), "nothing"));
	}

	private static ItemPrice item(int id, String name)
	{
		ItemPrice item = new ItemPrice();
		item.setId(id);
		item.setName(name);
		item.setPrice(1_000);
		return item;
	}

	private static Trip trip(long startedAt, long loot, long supplies)
	{
		Trip trip = new Trip();
		trip.setId("t" + startedAt);
		trip.setStartedAt(startedAt);
		trip.setEndedAt(startedAt + 100);
		Kill kill = new Kill();
		kill.getLoot().add(new ItemEntry(995, 1, loot));
		trip.getKills().add(kill);
		trip.getSupplies().add(new ItemEntry(385, 1, supplies));
		return trip;
	}
}
