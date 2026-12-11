package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.BossRegistry;
import com.bosstriptracker.boss.FortisColosseumBoss;
import com.bosstriptracker.model.Kill;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class RunUniquesTest
{
	private final BossDefinition colosseum = BossRegistry.standard().byId(FortisColosseumBoss.ID);

	@Test
	public void aWavesShownUniqueGoesOnItsKillOnce()
	{
		List<Kill> kills = Arrays.asList(kill("wave9"), kill("wave10"));
		List<Integer> helm = Collections.singletonList(ItemID.SUNFIRE_HELM);

		assertTrue(RunUniques.wave(kills, "wave10", helm));
		// The screen is read every tick while open
		assertFalse(RunUniques.wave(kills, "wave10", helm));
		assertEquals(helm, kills.get(1).getLostUniques());
		assertNull(kills.get(0).getLostUniques());
		assertFalse(RunUniques.wave(kills, "wave9", Collections.emptyList()));
		assertFalse(RunUniques.wave(kills, "wave11", helm));
	}

	@Test
	public void theDoomsRunningListAddsOnlyWhatsNew()
	{
		List<Kill> kills = Arrays.asList(kill("level3"), kill("level4"));
		assertTrue(RunUniques.cumulative(kills.subList(0, 1), Collections.singletonList(ItemID.EYE_OF_AYAK_UNCHARGED)));
		assertTrue(RunUniques.cumulative(kills, Arrays.asList(ItemID.EYE_OF_AYAK_UNCHARGED, ItemID.AVERNIC_TREADS)));
		assertFalse(RunUniques.cumulative(kills, Arrays.asList(ItemID.EYE_OF_AYAK_UNCHARGED, ItemID.AVERNIC_TREADS)));
		assertEquals(Collections.singletonList(ItemID.EYE_OF_AYAK_UNCHARGED), kills.get(0).getLostUniques());
		assertEquals(Collections.singletonList(ItemID.AVERNIC_TREADS), kills.get(1).getLostUniques());
	}

	@Test
	public void claimingTakesTheUniquesOffAndLeavesTheRest()
	{
		List<Kill> kills = Arrays.asList(kill("wave7"), kill("wave10"));
		kills.get(0).setLostUniques(new java.util.ArrayList<>(Collections.singletonList(ItemID.ECHO_CRYSTAL)));
		kills.get(1).setLostUniques(new java.util.ArrayList<>(Arrays.asList(ItemID.SUNFIRE_HELM, ItemID.ECHO_CRYSTAL)));
		Map<Integer, Long> claim = new LinkedHashMap<>();
		claim.put(ItemID.SUNFIRE_HELM, 1L);
		claim.put(ItemID.ECHO_CRYSTAL, 1L);
		claim.put(ItemID.RUNE_PLATEBODY, 1L);

		RunUniques.claimed(kills, claim, colosseum::isUnique);

		assertEquals(Collections.singletonList(ItemID.ECHO_CRYSTAL), kills.get(0).getLostUniques());
		assertNull(kills.get(1).getLostUniques());
	}

	@Test
	public void onlyTheBosssUniquesAreTaken()
	{
		Map<Integer, Integer> shown = new LinkedHashMap<>();
		shown.put(ItemID.RUNE_PLATEBODY, 1);
		shown.put(ItemID.ECHO_CRYSTAL, 2);
		shown.put(ItemID.SUNFIRE_LEGS, 1);
		assertEquals(Arrays.asList(ItemID.ECHO_CRYSTAL, ItemID.ECHO_CRYSTAL, ItemID.SUNFIRE_LEGS),
			RunUniques.uniques(shown, colosseum::isUnique));
	}

	private static Kill kill(String variant)
	{
		Kill kill = new Kill();
		kill.setVariant(variant);
		return kill;
	}
}
