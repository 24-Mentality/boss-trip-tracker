package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.model.LuckTier;
import com.bosstriptracker.view.DrynessView;
import com.bosstriptracker.view.Words;
import java.util.Collections;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class LuckSummaryTest
{
	/**
	 * A raid with a unique in its first three raids, at a team of four's 1/42: far ahead of the rate.
	 */
	@Test
	public void aUniqueInThreeRaidsIsLucky()
	{
		DrynessView dryness = DrynessView.builder()
			.words(new Words("raid", "Archive"))
			.luckKills(3)
			.uniquesReceived(1)
			.expectedUniques(3 / 42.0)
			.anyUniqueRate(1 / 42.0)
			.uniques(Collections.singletonList(new DrynessView.Drop(ItemID.RONDACHE, "Rondache", 1 / 126.0, 3 / 126.0, 1,
				Collections.singletonList(1))))
			.build();

		LuckSummary luck = LuckSummary.of(dryness);
		assertEquals(LuckTier.LUCKY_AS_RUCK, luck.getTier());
		assertEquals(1, luck.getReceived());
		assertEquals(3 / 42.0, luck.getExpected(), 1e-12);
		assertEquals(1 / 42.0, luck.getRate(), 1e-12);

		// Without raids there is no tier at all
		assertNull(LuckSummary.of(dryness.toBuilder().luckKills(0).uniquesReceived(0)
			.uniques(Collections.emptyList()).build()).getTier());
	}

	@Test
	public void publishedRatesStillUseTheTails()
	{
		DrynessView dryness = DrynessView.builder()
			.luckKills(100)
			.uniquesReceived(0)
			.expectedUniques(100 / 205.6)
			.anyUniqueRate(1 / 205.6)
			.uniques(Collections.emptyList())
			.build();
		assertEquals(LuckTier.TOO_EARLY, LuckSummary.of(dryness).getTier());
	}
}
