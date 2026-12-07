package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.model.DeathRecap;
import com.bosstriptracker.model.DeathRecap.HitKind;
import com.bosstriptracker.model.DeathRecord;
import com.bosstriptracker.pricing.ItemInfo;
import com.bosstriptracker.pricing.PriceService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;

public class DeathRecapViewTest
{
	private static final int SHARK = 385;
	private static final int BREW = 6685;

	private final ItemInfo items = new PriceService(null)
	{
		@Override
		public String name(int itemId)
		{
			return itemId == SHARK ? "Shark" : itemId == BREW ? "Saradomin brew(4)" : "Item " + itemId;
		}

		@Override
		public DoseInfo doseInfo(int itemId)
		{
			return itemId == BREW ? new DoseInfo("Saradomin brew", 4) : null;
		}
	};

	@Test
	public void whatHappenedInOrder()
	{
		DeathRecap recap = new DeathRecap();
		recap.setBossId("vorkath");
		recap.setTripId("t");
		recap.setDiedAt(5_000L);
		recap.setMaxHitpoints(99);
		recap.setMaxPrayer(77);
		recap.setTicks(new ArrayList<>(Arrays.asList(
			tick(90, 50, Arrays.asList("PROTECT_FROM_MAGIC", "RIGOUR"), null),
			tick(58, 49, Arrays.asList("PROTECT_FROM_MAGIC", "RIGOUR"), Arrays.asList(BREW),
				new DeathRecap.Hit(32, HitKind.DAMAGE, "Vorkath"), new DeathRecap.Hit(16, HitKind.HEAL, null)),
			tick(52, 48, Arrays.asList("PROTECT_FROM_MISSILES", "RP_DAMPEN_MAGIC"), Arrays.asList(SHARK),
				new DeathRecap.Hit(6, HitKind.VENOM, null), new DeathRecap.Hit(0, HitKind.BLOCK, null)),
			tick(0, 48, null, null, new DeathRecap.Hit(52, HitKind.DAMAGE, null)))));
		DeathRecord death = new DeathRecord();
		death.setAt(5_000L);
		death.setReclaimFee(100_000);
		death.setAttemptSupplyCost(48_000L);

		DeathRecapView view = DeathRecapView.of(recap, "Vorkath", death, items, null);
		assertEquals("Vorkath", view.getBossName());
		assertEquals(Arrays.asList("-1.2s Drank Saradomin brew", "-1.2s Hit 32: Vorkath", "-1.2s Healed 16", "-0.6s Ate Shark",
			"-0.6s Venom 6", "-0.6s Hit 0: source unknown", "0.0s Hit 52: source unknown"),
			view.getLines().stream().map(line -> line.time() + " " + line.getText()).collect(Collectors.toList()));
		assertEquals(Arrays.asList(DeathRecapView.LineKind.ATE, DeathRecapView.LineKind.HIT, DeathRecapView.LineKind.HEAL),
			view.getLines().subList(0, 3).stream().map(DeathRecapView.Line::getKind).collect(Collectors.toList()));
		// A heal and a blocked hit aren't damage
		assertEquals(32 + 6 + 52, view.getDamage());
		assertEquals(Arrays.asList(0, 32, 6, 52),
			view.getPoints().stream().map(DeathRecapView.Point::getDamage).collect(Collectors.toList()));
		assertEquals(0, view.getPoints().get(3).getHitpoints());
		assertEquals(2.4, view.seconds(), 1e-9);
		// The prayers of the tick before the death
		assertEquals(Arrays.asList("Protect from Missiles", "Dampen Magic"), view.getPrayers());
		assertEquals(100_000, view.getFee());
		assertEquals(Long.valueOf(48_000), view.getAttemptSupplies());
		assertNull(view.getReplayPath());
	}

	@Test
	public void aRecapWhoseTripLostItsDeathStillShows()
	{
		DeathRecap recap = new DeathRecap();
		recap.setTripId("t");
		recap.setBossId("b");
		recap.setDiedAt(1L);
		recap.setTicks(new ArrayList<>(Arrays.asList(tick(0, 0, null, null))));
		DeathRecapView view = DeathRecapView.of(recap, "Vorkath", null, items, "/somewhere/recap-1.gif");
		assertEquals(0, view.getFee());
		assertNull(view.getAttemptSupplies());
		assertTrue(view.getLines().isEmpty());
		assertTrue(view.getPrayers().isEmpty());
		assertEquals("/somewhere/recap-1.gif", view.getReplayPath());
	}

	@Test
	public void names()
	{
		assertEquals("Protect from Magic", DeathRecapView.prayerName("PROTECT_FROM_MAGIC"));
		assertEquals("Piety", DeathRecapView.prayerName("PIETY"));
		assertEquals("Burst of Strength", DeathRecapView.prayerName("BURST_OF_STRENGTH"));
		assertEquals("Ancient Strength", DeathRecapView.prayerName("RP_ANCIENT_STRENGTH"));
		assertEquals("Saradomin brew", DeathRecapView.withoutDoses("Saradomin brew(4)"));
		assertEquals("Shark", DeathRecapView.withoutDoses("Shark"));
		assertEquals("something", DeathRecapView.withoutDoses(null));
	}

	private static DeathRecap.Tick tick(int hitpoints, int prayer, List<String> prayers, List<Integer> consumed,
		DeathRecap.Hit... hits)
	{
		DeathRecap.Tick tick = new DeathRecap.Tick();
		tick.setHitpoints(hitpoints);
		tick.setPrayer(prayer);
		tick.setPrayers(prayers);
		tick.setConsumed(consumed);
		tick.setHits(hits.length == 0 ? null : new ArrayList<>(Arrays.asList(hits)));
		return tick;
	}
}
