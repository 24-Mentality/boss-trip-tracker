package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.BossRegistry;
import com.bosstriptracker.boss.FortisColosseumBoss;
import com.bosstriptracker.model.AllTimeCounts;
import com.bosstriptracker.model.BossHistory;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.pricing.PriceService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

/**
 * Uniques a run's reward screen showed and a death took count as received for luck: tracked ones from the kills,
 * earlier ones as entered.
 */
public class LostUniquesViewTest
{
	private final BossDefinition boss = BossRegistry.standard().byId(FortisColosseumBoss.ID);
	private final ViewBuilder builder = new ViewBuilder(new PriceService(null)
	{
		@Override
		public long price(int itemId)
		{
			return 0;
		}

		@Override
		public String name(int itemId)
		{
			return "Item " + itemId;
		}
	});

	@Test
	public void lostUniquesCountAsReceived()
	{
		Trip trip = new Trip();
		trip.setId("run");
		trip.setStartedAt(1_000);
		trip.setEndedAt(9_000L);
		for (int wave = 1; wave <= 10; wave++)
		{
			Kill kill = new Kill();
			kill.setVariant(FortisColosseumBoss.variantFor(wave));
			kill.setEndedAt(1_000 + wave * 100);
			trip.getKills().add(kill);
		}
		trip.getKills().get(9).setLostUniques(new ArrayList<>(Collections.singletonList(ItemID.SUNFIRE_HELM)));
		BossHistory history = new BossHistory();
		history.getTrips().add(trip);
		history.setPastLostUniques(new LinkedHashMap<>(Map.of(ItemID.SUNFIRE_LEGS, 1)));
		AllTimeCounts record = new AllTimeCounts(84, null, 500, 600, Collections.singletonMap(ItemID.ECHO_CRYSTAL, 2));

		DrynessView dryness = builder.dryness(boss, history, Collections.singletonList(trip), null, record);

		assertEquals(1, dryness.getUniquesReceived());
		assertEquals(1, dryness.getUniquesLost());
		assertEquals(2 + 1 + 1, dryness.getAllTime().getUniquesReceived());
		assertEquals(2, dryness.getAllTime().getUniquesLost());
		assertEquals(Map.of(ItemID.SUNFIRE_LEGS, 1), dryness.getPastLostUniques());
		assertEquals(Map.of(ItemID.SUNFIRE_HELM, 1), dryness.getLostByItem());
		assertEquals(Map.of(ItemID.SUNFIRE_HELM, 1, ItemID.SUNFIRE_LEGS, 1), dryness.getAllTime().getLostByItem());
		DrynessView.Drop legs = dryness.getAllTime().getUniques().stream().filter(d -> d.getItemId() == ItemID.SUNFIRE_LEGS)
			.findFirst().get();
		assertEquals(1, legs.getReceived());
	}
}
