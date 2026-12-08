package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.view.CardShape;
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
import com.bosstriptracker.model.LuckTier;
import com.bosstriptracker.view.WrappedSection;
import java.util.EnumSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntFunction;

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
		BufferedImage image = tall(renderer, full(), WrappedRendererTest::placeholderIcon);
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
			.lootByBoss(Collections.singletonList(new Wrapped.LootLine("Vorkath", 1, 0, 0, 0, 0, KILLS, 40 * 60_000L, -15_000)))
			.pets(Collections.emptyList())
			.createdAt(NOW)
			.build();
		BufferedImage image = tall(renderer, thin, id -> null);
		assertEquals(0, renderer.getTruncations());
		assertTrue(image.getHeight() < tall(renderer, full(), id -> null).getHeight() / 2);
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
		int withStreak = tall(renderer, rare, id -> null).getHeight();
		assertEquals(tall(renderer, none, id -> null).getHeight(), tall(renderer, ordinary, id -> null).getHeight());
		assertTrue(withStreak > tall(renderer, ordinary, id -> null).getHeight());

		Wrapped bare = rare.without(java.util.EnumSet.allOf(com.bosstriptracker.view.WrappedSection.class));
		assertTrue(bare.getLootByBoss().isEmpty());
		assertTrue(tall(renderer, bare, id -> null).getHeight() < withStreak / 3);
		assertEquals(0, renderer.getTruncations());
	}

	/**
	 * A card reads the same with Loot Tracker records to add or without: the same marks, the same footnote, the same
	 * height, so a year's card and a month's can be held side by side.
	 */
	@Test
	public void aCardReadsTheSameWithRecordsOrWithout()
	{
		WrappedRenderer renderer = new WrappedRenderer(ZoneOffset.UTC);
		Wrapped with = full();
		Wrapped without = with.toBuilder().recordLoot(0).recordKills(0).build();
		assertEquals(tall(renderer, with, WrappedRendererTest::placeholderIcon).getHeight(),
			tall(renderer, without, WrappedRendererTest::placeholderIcon).getHeight());
		assertEquals(0, renderer.getTruncations());
		assertEquals(renderer.render(with, CardShape.WIDE, WrappedRendererTest::placeholderIcon, id -> null).getHeight(),
			renderer.render(without, CardShape.WIDE, WrappedRendererTest::placeholderIcon, id -> null).getHeight());
		assertEquals(0, renderer.getTruncations());
		// When tracking began and what the tracked loot is valued at are said under it, not in the header
		assertEquals("Tracked since 27 Sep 2026. Tracked loot at the GE price when it dropped.", renderer.basis(with));
		assertEquals("Tracked loot at the GE price when it dropped.", renderer.basis(with.toBuilder().trackedSince(null).build()));
		assertEquals("", renderer.basis(with.toBuilder().trackedSince(null).valuedAt(null).build()));
		// No asterisks on a card: the footnote says in words what the "All" figures count
		assertEquals("Loot by boss", WrappedRenderer.LOOT_TITLE);
		assertTrue(WrappedRenderer.RECORDS_NOTE.startsWith("All kills, All loot"));
	}

	/**
	 * One row for a boss says what it gave and, for one on tracked trips, how long it took and what an hour made.
	 */
	@Test
	public void aBossRowHasItsKillsTimeAndRate()
	{
		assertEquals("1,060 kills · 11h 16m · 42.6M/hr", WrappedRenderer.detail(
			new Wrapped.LootLine("Maggot King", 6, 0, 799_000_000L, 1_060, 292, KILLS, 676 * 60_000L, 480_000_000L)));
		// Under an hour of fighting the rate says nothing
		assertEquals("2 kills · 5m", WrappedRenderer.detail(new Wrapped.LootLine("Vorkath", 6, 0, 104_000L, 2, 2, KILLS, 5 * 60_000L, 104_000L)));
		// From the Loot Tracker alone: no time is known
		assertEquals("57 kills", WrappedRenderer.detail(new Wrapped.LootLine("Kree'arra", 6, 77, 57_900_000L, 57, 0, KILLS, 0, 0)));
		assertEquals("none completed · 4h 12m · -902K/hr", WrappedRenderer.detail(
			new Wrapped.LootLine("Fractured Archive", 2, 0, 0, 0, 0, RAIDS, 252 * 60_000L, -3_790_000L)));
	}

	/**
	 * Laid out wide, the same card has its sections side by side in two columns: nothing is cut short, it is shorter
	 * than the tall card, and it is the same width whatever is on it.
	 */
	@Test
	public void aWideCardIsTwoColumnsWhateverIsOnIt() throws Exception
	{
		WrappedRenderer renderer = new WrappedRenderer(ZoneOffset.UTC);
		BufferedImage tall = tall(renderer, full(), WrappedRendererTest::placeholderIcon);
		BufferedImage wide = renderer.render(full(), CardShape.WIDE, WrappedRendererTest::placeholderIcon, id -> null);
		ImageIO.write(wide, "PNG", new File("build/wrapped-wide-preview.png"));
		assertEquals(0, renderer.getTruncations());
		assertEquals(WIDE, wide.getWidth());
		assertTrue(wide.getHeight() < tall.getHeight());
		// A card with every highlight there is, and one with little on it, are as wide: only the length differs
		BufferedImage heavy = renderer.render(full().toBuilder().facts(everyFact()).build(), CardShape.WIDE,
			WrappedRendererTest::placeholderIcon, id -> null);
		assertEquals(WIDE, heavy.getWidth());
		Wrapped bare = full().without(EnumSet.allOf(WrappedSection.class)).toBuilder().recordLoot(0).recordKills(0).build();
		assertEquals(WIDE, renderer.render(bare, CardShape.WIDE, id -> null, id -> null).getWidth());
		assertEquals(WIDE, renderer.render(full().toBuilder().year(true).title("2026 Wrapped").build().withDropTiles(true), CardShape.WIDE,
			WrappedRendererTest::placeholderIcon, id -> null).getWidth());
	}

	/**
	 * Two columns of 292 and the card's edge, drawn at twice the size: the width of every wide card.
	 */
	private static final int WIDE = 2 * (2 * 292 + 8);

	/**
	 * Every boss row has an icon, a boss this plugin doesn't track from the hiscores, and the card draws exactly the
	 * icons it says it does: those are the ones loaded before it is drawn.
	 */
	@Test
	public void everyBossHasAnIconAndTheCardListsTheIconsItDraws()
	{
		Wrapped card = full().toBuilder().lootByBoss(Arrays.asList(
			new Wrapped.LootLine("Maggot King", 6, 0, 799_000_000L, 1_060, 292, KILLS, 3_600_000L, 1_000_000L),
			new Wrapped.LootLine("Kree'arra", 11_832, 77, 57_900_000L, 57, 0, KILLS, 0, 0),
			new Wrapped.LootLine("General Graardor", 11_834, 78, 12_300_000L, 40, 0, KILLS, 0, 0),
			new Wrapped.LootLine("Hespori", 22_994, 0, 1_200_000L, 12, 0, KILLS, 0, 0))).build();
		WrappedRenderer renderer = new WrappedRenderer(ZoneOffset.UTC);
		Set<Integer> items = new TreeSet<>();
		Set<Integer> sprites = new TreeSet<>();
		for (CardShape shape : CardShape.values())
		{
			renderer.render(card, shape, id ->
			{
				items.add(id);
				return placeholderIcon(id);
			}, id ->
			{
				sprites.add(id);
				return placeholderIcon(id);
			});
		}
		assertEquals(new TreeSet<>(Arrays.asList(77, 78)), sprites);
		assertEquals(sprites, new TreeSet<>(WrappedRenderer.spriteIcons(card)));
		// The dearest drops of the two with a hiscore icon are loaded as the fallback, and not drawn
		Set<Integer> listed = new TreeSet<>(WrappedRenderer.itemIcons(card));
		assertTrue(listed.containsAll(items));
		listed.removeAll(items);
		assertEquals(new TreeSet<>(Arrays.asList(11_832, 11_834)), listed);
		for (Wrapped.LootLine boss : card.getLootByBoss())
		{
			assertTrue(boss.getName(), boss.getIconItemId() > 0 || boss.getIconSpriteId() > 0);
		}
		// The header's boss
		assertTrue(items.contains(card.getIconItemId()));
	}

	private static List<Wrapped.Fact> everyFact()
	{
		long at = 1_790_500_000_000L;
		LocalDate day = LocalDate.of(2026, 9, 23);
		String boss = "Thermonuclear Smoke Devil";
		return Arrays.asList(
			Wrapped.Fact.builder().section(WrappedSection.DEATHLESS_RUN).name(boss).amount(12_345).words(DELVES).build(),
			Wrapped.Fact.builder().section(WrappedSection.BEST_DAY).day(day).amount(1_234_500_000L).build(),
			Wrapped.Fact.builder().section(WrappedSection.MOST_USED_SUPPLY).itemId(11).name("Extended super antifire").amount(123_456)
				.detail("doses").build(),
			Wrapped.Fact.builder().section(WrappedSection.NEW_BOSSES).amount(12).names(Arrays.asList(boss, "Doom of Mokhaiotl",
				"Fractured Archive", "Phantom Muspah", "Yama", "Amoxliatl", "Kree'arra", "Zulrah", "Vorkath", "Nex", "Hueycoatl",
				"Araxxor")).build(),
			Wrapped.Fact.builder().section(WrappedSection.LUCK).amount(1_234).chance(1_234.5).tier(LuckTier.LUCKY_AS_RUCK).tail(0.004)
				.build(),
			Wrapped.Fact.builder().section(WrappedSection.BEST_MONTH).day(day.withDayOfMonth(1)).amount(-1_234_500_000L).build(),
			Wrapped.Fact.builder().section(WrappedSection.BEST_TRIP_RATE).name(boss).at(at - 86_400_000L).amount(1_234_500_000L).build(),
			Wrapped.Fact.builder().section(WrappedSection.BIGGEST_TRIP).name(boss).at(at - 2 * 86_400_000L).amount(1_234).words(DELVES)
				.build(),
			Wrapped.Fact.builder().section(WrappedSection.SUPPLY_BILL).itemId(12).name("Extended super antifire").amount(1_234_500_000L)
				.build(),
			Wrapped.Fact.builder().section(WrappedSection.CHARGES_USED).itemId(13).name("Scythe of vitur").amount(1_234_567).build(),
			Wrapped.Fact.builder().section(WrappedSection.FAVOURITE_WEAPON).name("Tumeken's shadow").amount(9).chance(1).build(),
			Wrapped.Fact.builder().section(WrappedSection.RANK_GAINED).name(boss).amount(1_234_567).other(1_234_567).build(),
			Wrapped.Fact.builder().section(WrappedSection.BEST_RANK).name("Chambers of Xeric Challenge Mode").amount(1_234_567)
				.other(12_345).build(),
			Wrapped.Fact.builder().section(WrappedSection.KC_MILESTONE).name(boss).amount(50_000).words(DELVES).build(),
			Wrapped.Fact.builder().section(WrappedSection.NEW_LOG_SLOTS).amount(12).names(Arrays.asList("Tumeken's shadow (uncharged)",
				"Elder venator fang", "Crimson kisten", "Smolcano", "Jar of dreams", "Ancient hilt", "Nihil horn", "Zaryte vambraces",
				"Torva full helm (damaged)", "Scythe of vitur (uncharged)", "Avernic defender hilt", "Lil' zik")).build(),
			Wrapped.Fact.builder().section(WrappedSection.RETURN_ON_SUPPLIES).amount(1_234_500_000L).other(12_345_600_000L)
				.chance(1_234.5).build(),
			Wrapped.Fact.builder().section(WrappedSection.MOST_OF_ONE_UNIQUE).itemId(301).name("Tumeken's shadow (uncharged)")
				.detail(boss).amount(1_234).build(),
			Wrapped.Fact.builder().section(WrappedSection.POTIONS_DRUNK).amount(1_234_567).other(123_456).build(),
			Wrapped.Fact.builder().section(WrappedSection.BEST_WEEKDAY).name("Wednesdays").amount(-1_234_500_000L).build());
	}

	/**
	 * Every optional highlight, alone on a card with the longest names and figures it could carry, fits.
	 */
	@Test
	public void eachHighlightFits()
	{
		WrappedRenderer renderer = new WrappedRenderer(ZoneOffset.UTC);
		Wrapped bare = full().toBuilder().bestBoss(null).bestTrip(null).biggestDrop(null).mostDeaths(null).driest(null).build();
		int none = tall(renderer, bare, WrappedRendererTest::placeholderIcon).getHeight();
		List<Wrapped.Fact> facts = new ArrayList<>(everyFact());
		// A month card's most profitable day, in the place of a year card's month
		facts.add(Wrapped.Fact.builder().section(WrappedSection.BEST_MONTH).detail("day").day(LocalDate.of(2026, 9, 23))
			.amount(-1_234_500_000L).build());
		assertEquals(20, facts.size());
		for (Wrapped.Fact fact : facts)
		{
			BufferedImage image = tall(renderer, bare.toBuilder().facts(Collections.singletonList(fact)).build(),
				WrappedRendererTest::placeholderIcon);
			assertEquals(fact.getSection().name(), 0, renderer.getTruncations());
			assertEquals(fact.getSection().name(), none + 2 * (22 + 36 + 6), image.getHeight());
		}
	}

	/**
	 * The most valuable drops can be drawn as tiles, two to a row, and the card closes with the drop of the year or
	 * month on a strip of its own; unticking either takes it off and the card is that much shorter.
	 */
	@Test
	public void dropsAsTilesAndTheDropOfTheYear() throws Exception
	{
		WrappedRenderer renderer = new WrappedRenderer(ZoneOffset.UTC);
		Wrapped card = full();
		for (CardShape shape : CardShape.values())
		{
			BufferedImage list = renderer.render(card, shape, WrappedRendererTest::placeholderIcon, id -> null);
			assertEquals(shape + " list", 0, renderer.getTruncations());
			BufferedImage tiles = renderer.render(card.withDropTiles(true), shape, WrappedRendererTest::placeholderIcon, id -> null);
			ImageIO.write(tiles, "PNG", new File("build/wrapped-tiles-" + shape.name().toLowerCase(java.util.Locale.ROOT) + "-preview.png"));
			assertEquals(shape + " tiles", 0, renderer.getTruncations());
			assertEquals(list.getWidth(), tiles.getWidth());
			BufferedImage noStrip = renderer.render(card.without(EnumSet.of(WrappedSection.BIGGEST_DROP)), shape,
				WrappedRendererTest::placeholderIcon, id -> null);
			assertTrue(noStrip.getHeight() < list.getHeight());
		}
		assertEquals("Drop of the month", WrappedRenderer.dropCaption(card));
		assertEquals("Drop of the year", WrappedRenderer.dropCaption(card.toBuilder().year(true).build()));
		assertEquals("Most valuable drops", WrappedRenderer.DROPS_TITLE);
		assertTrue(renderer.itemIcons(card).contains(303));
	}

	/**
	 * A card lists eight highlights at most: the first eight, in the sections' order, that are there. The most
	 * valuable drop isn't one of them: it closes the card as the drop of the month or year.
	 */
	@Test
	public void aCardListsTheFirstEightHighlights() throws Exception
	{
		WrappedRenderer renderer = new WrappedRenderer(ZoneOffset.UTC);
		Wrapped all = full().toBuilder().facts(everyFact()).build();
		BufferedImage image = tall(renderer, all, WrappedRendererTest::placeholderIcon);
		ImageIO.write(image, "PNG", new File("build/wrapped-highlights-preview.png"));
		assertEquals(0, renderer.getTruncations());
		Graphics2D g = image.createGraphics();
		List<String> captions = renderer.highlightCaptions(g, all);
		assertEquals(Wrapped.MAX_HIGHLIGHTS, captions.size());
		List<String> onToStartWith = Arrays.asList("Most profitable boss per hour", "Most profitable trip",
			"Most profitable month", "Most used food or potion",
			"Most spent on one supply", "Most charges used", "Luck on uniques · 1234.5 expected · top 1%",
			"Most deaths at one boss");
		assertEquals(onToStartWith, captions);
		// With only what is ticked by default, the card is the same: the ones on to start with fill it
		assertEquals(onToStartWith, renderer.highlightCaptions(g, all.without(WrappedSection.defaults())));

		// Unticking the ones above lets the next through
		Set<WrappedSection> hidden = EnumSet.of(WrappedSection.BEST_BOSS, WrappedSection.BEST_TRIP, WrappedSection.BIGGEST_DROP,
			WrappedSection.BEST_MONTH, WrappedSection.MOST_USED_SUPPLY, WrappedSection.SUPPLY_BILL, WrappedSection.CHARGES_USED,
			WrappedSection.LUCK, WrappedSection.MOST_DEATHS);
		captions = renderer.highlightCaptions(g, all.without(hidden));
		List<String> inReserve = Arrays.asList("Most hiscore ranks gained · now rank 1,234,567",
			"Best hiscore rank · rank 1,234,567",
			"New collection log slots · 12", "Loot for every GP spent", "KC milestone passed");
		List<String> next = new ArrayList<>(inReserve);
		next.addAll(Arrays.asList("Most of one unique · Thermonuclear Smoke Devil", "Potions drunk · 1,234,567 doses",
			"Most profitable weekday"));
		assertEquals(next, captions);
		// The first five of those are on to start with, so one that drops out above has another to take its place
		assertEquals(inReserve, renderer.highlightCaptions(g, all.without(WrappedSection.defaults()).without(hidden)));
		// The rest are off until ticked
		hidden.addAll(EnumSet.of(WrappedSection.RANK_GAINED, WrappedSection.BEST_RANK, WrappedSection.KC_MILESTONE,
			WrappedSection.NEW_LOG_SLOTS, WrappedSection.RETURN_ON_SUPPLIES, WrappedSection.MOST_OF_ONE_UNIQUE,
			WrappedSection.POTIONS_DRUNK, WrappedSection.BEST_WEEKDAY));
		assertEquals(Arrays.asList("Most used weapon", "Driest streak · 1 in 1,235 go this long without a unique",
			"Longest run without dying", "Most profitable day",
			"First killed in September 2026 · 12 bosses", "Highest net GP/hr on a trip", "Most delves in one trip · 25 Sep"),
			renderer.highlightCaptions(g, all.without(hidden)));
		assertTrue(renderer.highlightCaptions(g, all.without(WrappedSection.defaults()).without(hidden)).isEmpty());
		g.dispose();
	}

	/**
	 * A month card's most profitable day stands where a year card has its most profitable month; ticking the day
	 * itself doesn't list it twice.
	 */
	@Test
	public void aMonthCardsBestDayStandsInForTheMonth()
	{
		WrappedRenderer renderer = new WrappedRenderer(ZoneOffset.UTC);
		LocalDate day = LocalDate.of(2026, 9, 23);
		Wrapped month = full().toBuilder().facts(Arrays.asList(
			Wrapped.Fact.builder().section(WrappedSection.BEST_MONTH).detail("day").day(day).amount(1_234_500L).build(),
			Wrapped.Fact.builder().section(WrappedSection.BEST_DAY).day(day).amount(1_234_500L).build())).build();
		Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics();
		List<String> captions = renderer.highlightCaptions(g, month.without(WrappedSection.defaults()));
		assertEquals(1, Collections.frequency(captions, "Most profitable day"));
		assertTrue(!captions.contains("Most profitable month"));
		Set<WrappedSection> ticked = WrappedSection.defaults();
		ticked.remove(WrappedSection.BEST_DAY);
		assertEquals(1, Collections.frequency(renderer.highlightCaptions(g, month.without(ticked)), "Most profitable day"));
		g.dispose();
	}

	/**
	 * Two highlights that tell one story are listed once: the later gives its place to the next in line.
	 */
	@Test
	public void aHighlightThatRepeatsAnotherGivesWayToTheNext()
	{
		WrappedRenderer renderer = new WrappedRenderer(ZoneOffset.UTC);
		Wrapped base = full();
		// Most was spent on the item most charges were used of, and the best day is the best trip's
		Wrapped card = base.toBuilder().facts(Arrays.asList(
			Wrapped.Fact.builder().section(WrappedSection.SUPPLY_BILL).itemId(20_714).name("Tome of fire").amount(8_720_000L).build(),
			Wrapped.Fact.builder().section(WrappedSection.CHARGES_USED).itemId(20_714).name("Tome of fire").amount(9_570).build(),
			Wrapped.Fact.builder().section(WrappedSection.BEST_MONTH).detail("day").day(base.getBestTrip().getDay()).amount(1_000_000L)
				.build(),
			Wrapped.Fact.builder().section(WrappedSection.KC_MILESTONE).name("Maggot King").amount(1_000).words(KILLS).build())).build();
		Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics();
		assertEquals(Arrays.asList("Most profitable boss per hour", "Most profitable trip",
			"Most spent on one supply", "Most deaths at one boss", "KC milestone passed"),
			renderer.highlightCaptions(g, card.without(WrappedSection.defaults())));
		g.dispose();
	}

	/**
	 * The header is one block at the card's ordinary text size: the totals beside the name on a wide card, under it
	 * on a card one column wide. A year's and a month's hold the same eight totals, whatever they come to.
	 */
	@Test
	public void theHeaderHoldsTheTotalsBesideTheNameOnAWideCard()
	{
		WrappedRenderer renderer = new WrappedRenderer(ZoneOffset.UTC);
		Wrapped month = full().toBuilder().title("December 2026 Wrapped").trips(16).activeMs(148 * 60_000L).loot(136_000_000L)
			.costs(3_500_000L).net(132_500_000L).deaths(3)
			.recordLoot(0).recordKills(0).build();
		int wideMonth = renderer.render(month, CardShape.WIDE, WrappedRendererTest::placeholderIcon, id -> null).getHeight();
		assertEquals(0, renderer.getTruncations());
		int tallMonth = tall(renderer, month, WrappedRendererTest::placeholderIcon).getHeight();
		assertEquals(0, renderer.getTruncations());
		// A year's header is the month's, wide or tall
		Wrapped year = month.toBuilder().title("2026 Wrapped").year(true).build();
		assertEquals(wideMonth, renderer.render(year, CardShape.WIDE, WrappedRendererTest::placeholderIcon, id -> null).getHeight());
		assertEquals(tallMonth, tall(renderer, year, WrappedRendererTest::placeholderIcon).getHeight());
		// Nothing hangs under a figure: a card without a death is no shorter
		Wrapped deathless = month.toBuilder().deaths(0).build();
		assertEquals(tallMonth, tall(renderer, deathless, WrappedRendererTest::placeholderIcon).getHeight());
	}

	@Test
	public void aLongMonthIsSaidShorterWhenTheHeaderNeedsTheRoom()
	{
		assertEquals("Dec 2026 Wrapped", WrappedRenderer.shortTitle("December 2026 Wrapped"));
		assertEquals("Sep 2026 Wrapped", WrappedRenderer.shortTitle("September 2026 Wrapped"));
		assertNull(WrappedRenderer.shortTitle("May 2026 Wrapped"));
		assertNull(WrappedRenderer.shortTitle("2026 Wrapped"));
		assertNull(WrappedRenderer.shortTitle("All-time PvM Wrapped"));
		// The drawn title says which game the card is about; the card's own name, which names its file, has no colon
		assertEquals("OSRS: ", CardPaint.TITLE_PREFIX);
		assertTrue(!full().getTitle().contains(":"));
	}

	@Test
	public void luckSaysWhereItStandsAmongPlayers()
	{
		assertEquals(" · top 3%", WrappedRenderer.standing(0.031));
		assertEquals(" · top 1%", WrappedRenderer.standing(0.0004));
		assertEquals(" · driest 12%", WrappedRenderer.standing(-0.12));
		assertEquals("", WrappedRenderer.standing(0));
		assertEquals("14x", WrappedRenderer.times(14.47));
		assertEquals("2.4x", WrappedRenderer.times(2.44));
	}

	@Test
	public void hoursReadAsHoursAndMinutes()
	{
		assertEquals("45m", WrappedRenderer.hours(45 * 60_000L + 59_000));
		assertEquals("1h 0m", WrappedRenderer.hours(3_600_000L));
		assertEquals("1,234h 5m", WrappedRenderer.hours(1_234 * 3_600_000L + 5 * 60_000L));
	}

	private static Wrapped full()
	{
		Map<String, Integer> units = new LinkedHashMap<>();
		units.put("kills", 12_345);
		units.put("delves", 1_234);
		units.put("raids", 123);
		Wrapped.BossLine best = new Wrapped.BossLine("Fractured Archive", 2, 99 * 3_600_000L, 123, RAIDS, 1_234_500_000L);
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
				new Wrapped.LootLine("Thermonuclear Smoke Devil", 6, 0, 123_456_700_000L, 123_456, 12_345, KILLS, 1_234 * 3_600_000L,
					-12_345_600_000L),
				new Wrapped.LootLine("Doom of Mokhaiotl", 1, 0, 12_345_600_000L, 12_345, 1_234, DELVES, 123 * 3_600_000L, -123_400_000L),
				new Wrapped.LootLine("Chambers of Xeric Challenge Mode", 7, 0, 1_234_500_000L, 1_234, 0, KILLS, 0, 0),
				new Wrapped.LootLine("Fractured Archive", 2, 0, 123_400_000L, 123, 123, RAIDS, 99 * 3_600_000L, 1_234_500_000L),
				new Wrapped.LootLine("Phantom Muspah", 4, 0, 1_200_000L, 12, 0, KILLS, 0, 0),
				new Wrapped.LootLine("Duke Sucellus", 5, 0, 0, 0, 0, KILLS, 30 * 60_000L, -1_200_000L)))
			.bestBoss(best)
			.bestTrip(new Wrapped.TripLine("Doom of Mokhaiotl", 1_790_500_000_000L, 1_234_500_000L, LocalDate.of(2026, 9, 27)))
			// The longest a tracked boss's drop reads: only those have a kill count and a date
			.biggestDrop(new Wrapped.DropLine(300, "Tumeken's shadow (uncharged)", "Phosani's Nightmare", 1_234_500_000L,
				1_790_500_000_000L, 123_456))
			.topDrops(Arrays.asList(
				new Wrapped.Drop(300, "Tumeken's shadow (uncharged)", "Thermonuclear Smoke Devil", 1, 1_234_500_000L),
				new Wrapped.Drop(301, "Scythe of vitur (uncharged)", "Theatre of Blood: Hard Mode", 1, 1_234_500_000L),
				new Wrapped.Drop(302, "Torva platebody (damaged)", "Nex", 123, 123_456_700_000L),
				new Wrapped.Drop(303, "Elder venator fang", "Maggot King", 7, 646_100_000L),
				new Wrapped.Drop(304, "Enhanced crystal weapon seed", "Corrupted Gauntlet", 1, 99_900_000L),
				new Wrapped.Drop(305, "Zaryte vambraces", "Nex", 7, 619_500_000L)))
			.mostDeaths(new Wrapped.BossDeaths("Thermonuclear Smoke Devil", 1_234))
			.valuedAt("Tracked loot at the GE price when it dropped")
			.driest(new Wrapped.Streak("Doom of Mokhaiotl", 12_345, DELVES, 1 / 1234.5))
			.pets(Collections.singletonList(new Wrapped.Drop(200, "Smolcano", null, 1, 0)))
			.iconItemId(1)
			.createdAt(NOW)
			.build();
	}

	private static BufferedImage tall(WrappedRenderer renderer, Wrapped card, IntFunction<Image> icons)
	{
		return renderer.render(card, CardShape.TALL, icons, id -> null);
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
