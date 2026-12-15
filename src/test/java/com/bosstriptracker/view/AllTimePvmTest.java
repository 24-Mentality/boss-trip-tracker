package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.google.common.collect.ImmutableMap;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.Test;

/**
 * The shapes below are the ones seen in a real RuneLite profile (kill counts for agility laps beside bosses, a Loot
 * Tracker record far shorter than the kill count, a boss with a kill count and no loot record); the numbers are made
 * up.
 */
public class AllTimePvmTest
{
	private static final long NOW = 1_797_800_000_000L;
	private static final int FANG = 100;
	private static final int BONES = 101;
	private static final int HILT = 102;
	private static final int RUNE = 103;
	private static final int PET = 104;

	private static final Map<Integer, Long> PRICES = ImmutableMap.of(FANG, 90_000_000L, BONES, 5_000L, HILT, 400_000_000L,
		RUNE, 200L);
	private static final int VORKATH_SPRITE = 4_321;
	private static final Map<String, Integer> SPRITES = ImmutableMap.of("vorkath", VORKATH_SPRITE, "maggot king", 4_322,
		"lunar chests", 4_323);
	private static final Map<String, String> HISCORES = ImmutableMap.<String, String>builder()
		.put("vorkath", "Vorkath")
		.put("kraken", "Kraken")
		.put("nex", "Nex")
		.put("whisperer", "The Whisperer")
		.put("theatre of blood", "Theatre of Blood")
		.put("theatre of blood hard mode", "Theatre of Blood: Hard Mode")
		.put("lunar chests", "Lunar Chests")
		.build();

	private static AllTimePvm card(Map<String, Integer> killCounts, List<AllTimePvm.Record> records)
	{
		return AllTimePvm.of(killCounts, ImmutableMap.of("vorkath", 79.2, "theatre of blood 4 players", 963.0), records, HISCORES, SPRITES,
			ImmutableMap.of("drops_NPC_Maggot King", 555), Collections.singletonList(PET),
			id -> PRICES.getOrDefault(id, 0L), id -> "Item " + id, "Name", NOW, Collections.emptyList());
	}

	private static AllTimePvm.Record npc(String name, int kills, long first, Object... drops)
	{
		return record(false, name, kills, first, drops);
	}

	private static AllTimePvm.Record record(boolean event, String name, int kills, long first, Object... drops)
	{
		Map<Integer, Integer> items = new HashMap<>();
		for (int i = 0; i < drops.length; i += 2)
		{
			items.put((Integer) drops[i], (Integer) drops[i + 1]);
		}
		return new AllTimePvm.Record(event, name, kills, first, first, items);
	}

	@Test
	public void nothingWithoutABossRecord()
	{
		assertNull(card(Collections.emptyMap(), Collections.emptyList()));
		// Agility laps have counts too, and a cow has loot: neither is a boss
		assertNull(card(ImmutableMap.of("canifis rooftop", 606, "wintertodt", 93),
			Collections.singletonList(npc("Cow", 400, 5, BONES, 400))));
	}

	@Test
	public void aBossIsARecordWithAKillCountOrAHiscoresBoss()
	{
		Map<String, Integer> killCounts = new LinkedHashMap<>();
		killCounts.put("vorkath", 4_342);
		killCounts.put("kraken", 735);
		killCounts.put("canifis rooftop", 606);
		killCounts.put("whisperer", 141);
		killCounts.put("amoxliatl", 131);
		AllTimePvm card = card(killCounts, Arrays.asList(
			// The Loot Tracker forgot most of Vorkath: 35 kills of loot against a kill count of 4,342
			npc("Vorkath", 35, 9_000, BONES, 70),
			npc("The Whisperer", 12, 7_000, RUNE, 1_000),
			// Not on this test's hiscores, but it has a kill count
			npc("Amoxliatl", 77, 8_000, RUNE, 500),
			// On the hiscores with loot, though no kill count was ever saved
			npc("Nex", 20, 6_000, HILT, 1),
			npc("Spiritual Mage", 15_058, 1_000, RUNE, 9_999)));

		assertEquals(5, card.getBosses());
		assertEquals(Arrays.asList("Vorkath", "Kraken", "The Whisperer", "Amoxliatl", "Nex"),
			card.getMostKilled().stream().map(AllTimePvm.Boss::getName).collect(Collectors.toList()));
		assertEquals(4_342 + 735 + 141 + 131 + 20, card.getKills());
		assertEquals(35 + 12 + 77 + 20, card.getLootKills());
		assertEquals(Long.valueOf(6_000), card.getSince());

		AllTimePvm.Boss vorkath = card.getMostKilled().get(0);
		assertEquals(Integer.valueOf(4_342), vorkath.getKillCount());
		assertEquals(35, vorkath.getLootKills());
		assertEquals(350_000, vorkath.getLoot());
		assertEquals(10_000, vorkath.lootPerKill());
		assertEquals(Double.valueOf(79.2), vorkath.getPersonalBest());
		// No icon of its own: its most valuable drop stands in
		assertEquals(BONES, vorkath.getIconItemId());

		AllTimePvm.Boss kraken = card.getMostKilled().get(1);
		assertEquals(0, kraken.getLootKills());
		assertEquals(0, kraken.getIconItemId());
		assertNull(kraken.getPersonalBest());

		assertEquals(Arrays.asList("Nex", "Vorkath", "The Whisperer", "Amoxliatl"),
			card.getTopLoot().stream().map(AllTimePvm.Boss::getName).collect(Collectors.toList()));
		assertEquals(400_000_000L + 350_000 + 200_000 + 100_000, card.getLoot());
	}

	@Test
	public void aBossesModesAreOneBoss()
	{
		AllTimePvm card = card(ImmutableMap.of("theatre of blood", 235, "theatre of blood entry mode", 1,
			"theatre of blood hard mode", 4, "lunar chest", 15),
			Arrays.asList(record(true, "Theatre of Blood", 238, 3_000, RUNE, 10), record(true, "Lunar Chest", 7, 4_000, RUNE, 5),
				// A room's boss has loot but no kill count of its own
				npc("Verzik Vitur", 67, 2_000, RUNE, 1)));
		assertEquals(2, card.getBosses());
		AllTimePvm.Boss theatre = card.getMostKilled().get(0);
		assertEquals("Theatre of Blood", theatre.getName());
		assertEquals(Integer.valueOf(240), theatre.getKillCount());
		assertEquals(240, theatre.kills());
		// A best time saved per team size isn't the boss's
		assertNull(theatre.getPersonalBest());
		assertEquals(240 + 15, card.getKills());
	}

	@Test
	public void aBossThisPluginTracksCountsWithoutAKillCount()
	{
		AllTimePvm card = card(Collections.emptyMap(), Collections.singletonList(npc("Maggot King", 12, 5_000, FANG, 2, BONES, 12)));
		assertEquals(1, card.getBosses());
		AllTimePvm.Boss boss = card.getTopLoot().get(0);
		assertNull(boss.getKillCount());
		assertEquals(12, boss.kills());
		// Its own icon, not its best drop
		assertEquals(555, boss.getIconItemId());
		assertEquals(180_060_000L, boss.getLoot());
	}

	@Test
	public void theBiggestDropsAreTheDearestItemsWithTheBossThatGaveMost()
	{
		AllTimePvm card = card(ImmutableMap.of("vorkath", 10, "nex", 10, "kraken", 5), Arrays.asList(
			npc("Vorkath", 10, 1, FANG, 1, BONES, 20, PET, 1),
			npc("Nex", 10, 1, HILT, 2, FANG, 3, RUNE, 5_000)));
		List<AllTimePvm.DropLine> drops = card.getBiggestDrops();
		// The untradeable pet has no price, so it is never a "biggest drop"
		assertEquals(4, drops.size());
		assertEquals(HILT, drops.get(0).getItemId());
		assertEquals(2, drops.get(0).getCount());
		assertEquals("Nex", drops.get(0).getBossName());
		assertEquals(400_000_000L, drops.get(0).getPriceEach());
		assertEquals(800_000_000L, drops.get(0).total());
		assertEquals(FANG, drops.get(1).getItemId());
		assertEquals(4, drops.get(1).getCount());
		assertEquals(360_000_000L, drops.get(1).total());
		assertEquals("Nex", drops.get(1).getBossName());
		// Supplies come after any drop worth a million, however much they add up to
		assertTrue(drops.get(2).getPriceEach() < AllTimePvm.NOTABLE_DROP && drops.get(2).total() >= drops.get(3).total());
		assertEquals(Collections.singletonList(PET), card.getPets());
	}

	/**
	 * Ranked by what all of an item came to: seven fangs beat one hilt worth more than any one of them.
	 */
	@Test
	public void dropsAreRankedByWhatAllOfThemCameTo()
	{
		AllTimePvm card = card(ImmutableMap.of("vorkath", 10, "nex", 10), Arrays.asList(
			npc("Vorkath", 10, 1, FANG, 7),
			npc("Nex", 10, 1, HILT, 1, RUNE, 2_000_000)));
		List<AllTimePvm.DropLine> drops = card.getBiggestDrops();
		assertEquals(Arrays.asList(FANG, HILT, RUNE), drops.stream().map(AllTimePvm.DropLine::getItemId).collect(Collectors.toList()));
		assertEquals(630_000_000L, drops.get(0).total());
		assertEquals(6, AllTimePvm.DROPS);
		// The drop of all-time is the one worth most apiece, however few of it there were
		assertEquals(HILT, card.getTopDrop().getItemId());
		assertNull(card.without(EnumSet.of(WrappedSection.ALL_TIME_TOP_DROP)).getTopDrop());
	}

	/**
	 * Prices come from one function, the same one the Lifetime tab uses (RuneLite's ItemManager, which prices an
	 * untradeable drop as the tradeable item it becomes): whatever it says an item is worth is what the card shows.
	 */
	@Test
	public void lootIsWhatThePriceFunctionSays()
	{
		AllTimePvm card = AllTimePvm.of(ImmutableMap.of("maggot king", 10), Collections.emptyMap(),
			Collections.singletonList(npc("Maggot King", 10, 1, FANG, 7, BONES, 10)), HISCORES, SPRITES,
			ImmutableMap.of("drops_NPC_Maggot King", 555), Collections.emptyList(),
			id -> id == FANG ? 91_000_000L : 0L, id -> null, null, NOW, Collections.emptyList());
		assertEquals(7 * 91_000_000L, card.getLoot());
		assertEquals("Maggot King", card.getTopLoot().get(0).getName());
		assertEquals(7 * 91_000_000L, card.getTopLoot().get(0).getLoot());
		// An item with no name still sorts
		assertEquals(1, card.getBiggestDrops().size());
		assertEquals(FANG, card.getBiggestDrops().get(0).getItemId());
		assertEquals(7, card.getBiggestDrops().get(0).getCount());
	}

	@Test
	public void twoDropsAtOnePriceWithNoNamesSortByItem()
	{
		AllTimePvm card = AllTimePvm.of(ImmutableMap.of("vorkath", 10), Collections.emptyMap(),
			Collections.singletonList(npc("Vorkath", 10, 1, HILT, 1, FANG, 1, BONES, 1)), HISCORES, SPRITES, Collections.emptyMap(),
			Collections.emptyList(), id -> 1_000L, id -> null, null, NOW, Collections.emptyList());
		assertEquals(Arrays.asList(FANG, BONES, HILT),
			card.getBiggestDrops().stream().map(AllTimePvm.DropLine::getItemId).collect(Collectors.toList()));
	}

	/**
	 * For the year card: each boss's Loot Tracker records as one, with when its loot began and last came; what isn't a
	 * boss is left out as on the all-time card.
	 */
	@Test
	public void aBossesRecordsAreTakenTogether()
	{
		List<AllTimePvm.BossRecord> bosses = AllTimePvm.bossRecords(ImmutableMap.of("vorkath", 10, "agility laps", 99),
			Arrays.asList(
				new AllTimePvm.Record(false, "Vorkath", 10, 5_000, 9_000, ImmutableMap.of(FANG, 1, BONES, 20)),
				new AllTimePvm.Record(true, "Vorkath", 2, 3_000, 4_000, ImmutableMap.of(BONES, 4)),
				new AllTimePvm.Record(false, "Maggot King", 7, 0, 0, ImmutableMap.of(RUNE, 3)),
				new AllTimePvm.Record(false, "Goblin", 400, 1, 2, ImmutableMap.of(BONES, 400))),
			HISCORES, SPRITES, ImmutableMap.of("drops_NPC_Maggot King", 555));
		assertEquals(2, bosses.size());
		AllTimePvm.BossRecord vorkath = bosses.get(0);
		assertEquals("Vorkath", vorkath.getName());
		assertEquals(12, vorkath.getKills());
		assertEquals(3_000, vorkath.getFirst());
		assertEquals(9_000, vorkath.getLast());
		assertEquals(ImmutableMap.of(FANG, 1, BONES, 24), vorkath.getDrops());
		assertTrue(vorkath.getRecordKeys().contains("drops_NPC_Vorkath") && vorkath.getRecordKeys().contains("drops_EVENT_Vorkath"));
		// A boss this plugin doesn't track has its icon from the hiscores; one it tracks has the plugin's own
		assertEquals(0, vorkath.getIconItemId());
		assertEquals(VORKATH_SPRITE, vorkath.getIconSpriteId());
		AllTimePvm.BossRecord maggot = bosses.get(1);
		assertEquals(555, maggot.getIconItemId());
		assertEquals(0, maggot.getIconSpriteId());
		// No dates saved
		assertEquals(0, maggot.getFirst());
	}

	/**
	 * The card's highlights: the luckiest and driest tracked boss by their share of players, the boss whose kills paid
	 * most, the dear drop received most often, and a hiscore rank once one has been read.
	 */
	@Test
	public void highlightsAreTheLuckTheLootPerKillAndTheDropReceivedMost()
	{
		List<AllTimePvm.Record> records = Arrays.asList(npc("Vorkath", 40, 1, FANG, 3, BONES, 80),
			npc("Nex", 25, 1, HILT, 1, RUNE, 5_000), npc("Kraken", 10, 1, HILT, 1));
		List<AllTimePvm.Luck> luck = Arrays.asList(
			// 1 in 33 this lucky; 1 in 5 this lucky; 1 in 25 this dry; neither tail
			new AllTimePvm.Luck("Vorkath", 3, 0.6, 0.997, 0.03, false),
			new AllTimePvm.Luck("Nex", 1, 0.2, 0.98, 0.2, false),
			new AllTimePvm.Luck("Maggot King", 2, 5.2, 0.04, 0.99, false),
			new AllTimePvm.Luck("Kraken", 2, 2.0, 0.6, 0.6, false));
		AllTimePvm card = AllTimePvm.of(ImmutableMap.of("vorkath", 40, "nex", 25, "kraken", 10), Collections.emptyMap(), records,
			HISCORES, SPRITES, Collections.emptyMap(), Collections.emptyList(), id -> PRICES.getOrDefault(id, 0L), id -> "Item " + id,
			"Name", NOW, luck);
		List<AllTimePvm.Highlight> lines = card.getHighlights();
		assertEquals(Arrays.asList(AllTimePvm.Highlight.Kind.LUCKIEST, AllTimePvm.Highlight.Kind.DRIEST,
			AllTimePvm.Highlight.Kind.LOOT_PER_KILL, AllTimePvm.Highlight.Kind.MOST_OF_ONE),
			lines.stream().map(AllTimePvm.Highlight::getKind).collect(Collectors.toList()));
		assertEquals("Vorkath", lines.get(0).getName());
		assertEquals(3, lines.get(0).getAmount());
		assertEquals(0.03, lines.get(0).getTail(), 1e-12);
		assertEquals("Maggot King", lines.get(1).getName());
		assertEquals(0.04, lines.get(1).getTail(), 1e-12);
		// Nex paid most a kill; the Kraken's ten kills are too few to say
		assertEquals("Nex", lines.get(2).getName());
		assertEquals((400_000_000L + 5_000 * 200L) / 25, lines.get(2).getAmount());
		// Three fangs beat two hilts, though the hilts came to more
		assertEquals("Item " + FANG, lines.get(3).getName());
		assertEquals("Vorkath", lines.get(3).getDetail());
		assertEquals(3, lines.get(3).getAmount());

		// A boss whose luck is approximate (a team boss) is still picked by its share, but its line is given none
		List<AllTimePvm.Luck> team = Arrays.asList(new AllTimePvm.Luck("Vorkath", 3, 0.6, 0.997, 0.03, false),
			new AllTimePvm.Luck("Nex", 9, 1.2, 0.9999, 0.001, true), new AllTimePvm.Luck("Kraken", 40, 67.6, 0.006, 0.99, true));
		lines = AllTimePvm.of(ImmutableMap.of("vorkath", 40, "nex", 25, "kraken", 10), Collections.emptyMap(), records,
			HISCORES, SPRITES, Collections.emptyMap(), Collections.emptyList(), id -> PRICES.getOrDefault(id, 0L), id -> "Item " + id,
			"Name", NOW, team).getHighlights();
		assertEquals("Nex", lines.get(0).getName());
		assertEquals(0, lines.get(0).getTail(), 0);
		assertEquals("Kraken", lines.get(1).getName());
		assertEquals(67.6, lines.get(1).getExpected(), 1e-12);
		assertEquals(0, lines.get(1).getTail(), 0);

		// Left off, or with nothing to go on, there are none
		assertTrue(card.without(EnumSet.of(WrappedSection.ALL_TIME_HIGHLIGHTS)).getHighlights().isEmpty());
		assertTrue(card(ImmutableMap.of("kraken", 10), Collections.singletonList(npc("Kraken", 10, 1, RUNE, 5))).getHighlights()
			.isEmpty());
	}

	@Test
	public void sectionsCanBeLeftOff()
	{
		AllTimePvm card = card(ImmutableMap.of("vorkath", 10), Collections.singletonList(npc("Vorkath", 10, 1, FANG, 1)));
		AllTimePvm bare = card.without(EnumSet.of(WrappedSection.ALL_TIME_TOP_LOOT, WrappedSection.ALL_TIME_MOST_KILLED,
			WrappedSection.ALL_TIME_BIGGEST_DROPS, WrappedSection.ALL_TIME_PETS));
		assertTrue(bare.getTopLoot().isEmpty());
		assertTrue(bare.getMostKilled().isEmpty());
		assertTrue(bare.getBiggestDrops().isEmpty());
		assertTrue(bare.getPets().isEmpty());
		// The totals stay
		assertEquals(10, bare.getKills());
		assertEquals(90_000_000L, bare.getLoot());
		assertEquals(1, card.without(EnumSet.of(WrappedSection.BEST_TRIP)).getTopLoot().size());
	}

	@Test
	public void theChoiceOfSectionsIsSavedByName()
	{
		// With no choice made, the highlights that are off until ticked are left off and nothing else
		Set<WrappedSection> defaults = WrappedSection.defaults();
		assertTrue(defaults.contains(WrappedSection.FAVOURITE_WEAPON) && defaults.contains(WrappedSection.DEATHLESS_RUN));
		assertTrue(!defaults.contains(WrappedSection.LUCK) && !defaults.contains(WrappedSection.SUPPLY_BILL)
			&& !defaults.contains(WrappedSection.DRIEST_STREAK) && !defaults.contains(WrappedSection.BEST_TRIP)
			&& !defaults.contains(WrappedSection.ALL_TIME_PETS) && !defaults.contains(WrappedSection.ALL_TIME_HIGHLIGHTS));
		assertEquals(defaults, WrappedSection.parse(null));
		assertEquals(defaults, WrappedSection.parse(""));
		assertEquals("", WrappedSection.save(defaults));

		// Unticked ones by name, ticked off-by-default ones with a "+"
		Set<WrappedSection> chosen = WrappedSection.defaults();
		chosen.add(WrappedSection.BEST_TRIP);
		chosen.add(WrappedSection.ALL_TIME_PETS);
		chosen.remove(WrappedSection.FAVOURITE_WEAPON);
		assertEquals("BEST_TRIP,+FAVOURITE_WEAPON,ALL_TIME_PETS", WrappedSection.save(chosen));
		assertEquals(chosen, WrappedSection.parse("BEST_TRIP, +FAVOURITE_WEAPON,ALL_TIME_PETS,SOMETHING_NEWER,+ALSO_NEWER"));

		// A choice saved before the off-by-default highlights existed still reads
		Set<WrappedSection> older = WrappedSection.defaults();
		older.add(WrappedSection.BEST_TRIP);
		older.add(WrappedSection.ALL_TIME_PETS);
		assertEquals(older, WrappedSection.parse("BEST_TRIP,ALL_TIME_PETS"));
		// A highlight this version no longer has is passed over, and a tick for the driest streak (off by default once)
		// changes nothing now that it is on
		assertEquals(defaults, WrappedSection.parse("BUSIEST_DAY,+FASTEST_KILL,WORST_DEATH,MOST_PLAYED,+DRIEST_STREAK"));
	}

	/**
	 * More highlights are on to start with than a card lists: those past the first eight are in reserve, for a card
	 * where one of the first has nothing to say or would repeat another.
	 */
	@Test
	public void theHighlightsOnToStartWithFillACardWithSomeInReserve()
	{
		List<WrappedSection> on = Arrays.stream(WrappedSection.values())
			.filter(section -> section.getKind() == WrappedSection.Kind.HIGHLIGHT && section.isDefaultOn())
			.collect(Collectors.toList());
		// The most valuable drop is no highlight: it closes the card as the drop of the month or year
		assertEquals(Arrays.asList(WrappedSection.BEST_BOSS, WrappedSection.BEST_TRIP,
			WrappedSection.BEST_MONTH, WrappedSection.MOST_USED_SUPPLY, WrappedSection.SUPPLY_BILL, WrappedSection.CHARGES_USED,
			WrappedSection.LUCK, WrappedSection.MOST_DEATHS), on.subList(0, Wrapped.MAX_HIGHLIGHTS));
		assertEquals(8, Wrapped.MAX_HIGHLIGHTS);
		assertEquals(WrappedSection.Kind.SECTION, WrappedSection.BIGGEST_DROP.getKind());
		assertEquals(Arrays.asList(WrappedSection.DRIEST_STREAK, WrappedSection.NEW_LOG_SLOTS,
			WrappedSection.RETURN_ON_SUPPLIES, WrappedSection.KC_MILESTONE), on.subList(Wrapped.MAX_HIGHLIGHTS, on.size()));
	}

	/**
	 * Home names each pet on its icon's tooltip: the game's item name, and nothing for a pet whose name isn't known.
	 */
	@Test
	public void petsAreNamed()
	{
		java.util.Map<Integer, String> named = AllTimePvm.petNames(java.util.Arrays.asList(11, 12, 13),
			id -> id == 11 ? "Yami" : id == 12 ? "null" : null);
		assertEquals(java.util.Collections.singletonMap(11, "Yami"), named);
	}
}
