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
			.topBosses(Collections.singletonList(new Wrapped.BossLine("Vorkath", 1, 40 * 60_000L, 0, KILLS, -15_000)))
			.uniques(Collections.emptyList())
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
		assertTrue(bare.getTopBosses().isEmpty());
		assertTrue(tall(renderer, bare, id -> null).getHeight() < withStreak / 3);
		assertEquals(0, renderer.getTruncations());
	}

	/**
	 * RuneLite's records add a line under the totals, the loot by boss and a footnote saying what the marked figures
	 * are; a card without them has none of the three.
	 */
	@Test
	public void recordsAddTheAllLootLineLootByBossAndAFootnote()
	{
		WrappedRenderer renderer = new WrappedRenderer(ZoneOffset.UTC);
		Wrapped with = full();
		Wrapped without = with.toBuilder().recordLoot(0).recordKills(0).lootByBoss(Collections.emptyList()).build();
		int rows = with.getLootByBoss().size();
		int added = (tall(renderer, with, WrappedRendererTest::placeholderIcon).getHeight()
			- tall(renderer, without, WrappedRendererTest::placeholderIcon).getHeight()) / 2;
		// The line, the section, and two to four lines of footnote
		int noteLines = (added - (24 + 24 + rows * 30 + 6) - 3) / 11;
		assertEquals(24 + 24 + rows * 30 + 6 + noteLines * 11 + 3, added);
		assertTrue(noteLines >= 2 && noteLines <= 4);
		assertEquals(0, renderer.getTruncations());
		assertEquals("Loot by boss*", WrappedRenderer.lootTitle(with));
		// Every kill of every boss on a tracked trip: nothing to mark
		assertEquals("Loot by boss", WrappedRenderer.lootTitle(with.toBuilder()
			.lootByBoss(Collections.singletonList(with.getLootByBoss().get(3))).build()));
	}

	/**
	 * Laid out wide, the same card has its sections side by side: nothing is cut short, and far more of it survives a
	 * chat's preview than of the tall card.
	 */
	@Test
	public void aWideCardShowsLargerInAPreview() throws Exception
	{
		WrappedRenderer renderer = new WrappedRenderer(ZoneOffset.UTC);
		BufferedImage tall = tall(renderer, full(), WrappedRendererTest::placeholderIcon);
		BufferedImage wide = renderer.render(full(), CardShape.WIDE, WrappedRendererTest::placeholderIcon, id -> null);
		ImageIO.write(wide, "PNG", new File("build/wrapped-wide-preview.png"));
		assertEquals(0, renderer.getTruncations());
		assertTrue(wide.getWidth() > tall.getWidth() && wide.getHeight() < tall.getHeight());
		assertEquals(0, (wide.getWidth() - 2 * 8) % (2 * 292));
		assertTrue(CardColumns.previewScale(wide.getWidth(), wide.getHeight())
			> 1.5 * CardColumns.previewScale(tall.getWidth(), tall.getHeight()));
		// A card with little on it stays one column
		Wrapped bare = full().without(EnumSet.allOf(WrappedSection.class)).toBuilder().recordLoot(0).recordKills(0).build();
		assertEquals(600, renderer.render(bare, CardShape.WIDE, id -> null, id -> null).getWidth());
	}

	/**
	 * Every boss row has an icon, a boss this plugin doesn't track from the hiscores, and the card draws exactly the
	 * icons it says it does: those are the ones loaded before it is drawn.
	 */
	@Test
	public void everyBossHasAnIconAndTheCardListsTheIconsItDraws()
	{
		Wrapped card = full().toBuilder().lootByBoss(Arrays.asList(
			new Wrapped.LootLine("Maggot King", 6, 0, 799_000_000L, 1_060, 292, KILLS),
			new Wrapped.LootLine("Kree'arra", 11_832, 77, 57_900_000L, 57, 0, KILLS),
			new Wrapped.LootLine("General Graardor", 11_834, 78, 12_300_000L, 40, 0, KILLS),
			new Wrapped.LootLine("Hespori", 22_994, 0, 1_200_000L, 12, 0, KILLS))).build();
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
		for (Wrapped.BossLine boss : card.getTopBosses())
		{
			assertTrue(boss.getName(), items.contains(boss.getIconItemId()));
		}
	}

	private static List<Wrapped.Fact> everyFact()
	{
		long at = 1_790_500_000_000L;
		LocalDate day = LocalDate.of(2026, 9, 23);
		String boss = "Thermonuclear Smoke Devil";
		return Arrays.asList(
			Wrapped.Fact.builder().section(WrappedSection.DEATHLESS_RUN).name(boss).amount(12_345).words(DELVES).build(),
			Wrapped.Fact.builder().section(WrappedSection.BEST_DAY).day(day).amount(1_234_500_000L).build(),
			Wrapped.Fact.builder().section(WrappedSection.MOST_USED_SUPPLY).name("Extended super antifire").amount(123_456)
				.detail("doses").build(),
			Wrapped.Fact.builder().section(WrappedSection.NEW_BOSSES).amount(12).names(Arrays.asList(boss, "Doom of Mokhaiotl",
				"Fractured Archive", "Phantom Muspah", "Yama", "Amoxliatl", "Kree'arra", "Zulrah", "Vorkath", "Nex", "Hueycoatl",
				"Araxxor")).build(),
			Wrapped.Fact.builder().section(WrappedSection.LUCK).amount(1_234).chance(1_234.5).tier(LuckTier.LUCKY_AS_RUCK).build(),
			Wrapped.Fact.builder().section(WrappedSection.BEST_MONTH).day(day.withDayOfMonth(1)).amount(-1_234_500_000L).build(),
			Wrapped.Fact.builder().section(WrappedSection.BEST_TRIP_RATE).name(boss).at(at).amount(1_234_500_000L).build(),
			Wrapped.Fact.builder().section(WrappedSection.BIGGEST_TRIP).name(boss).at(at).amount(1_234).words(DELVES).build(),
			Wrapped.Fact.builder().section(WrappedSection.SUPPLY_BILL).name("Extended super antifire").amount(1_234_500_000L).build(),
			Wrapped.Fact.builder().section(WrappedSection.CHARGES_USED).name("Scythe of vitur").amount(1_234_567).build(),
			Wrapped.Fact.builder().section(WrappedSection.FAVOURITE_WEAPON).name("Tumeken's shadow").amount(9).chance(1).build());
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
		assertEquals(12, facts.size());
		for (Wrapped.Fact fact : facts)
		{
			BufferedImage image = tall(renderer, bare.toBuilder().facts(Collections.singletonList(fact)).build(),
				WrappedRendererTest::placeholderIcon);
			assertEquals(fact.getSection().name(), 0, renderer.getTruncations());
			assertEquals(fact.getSection().name(), none + 2 * (22 + 36 + 6), image.getHeight());
		}
	}

	/**
	 * A card lists eight highlights at most: the first eight, in the sections' order, that are there.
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
			"Most valuable drop · Thermonuclear Smoke Devil", "Most profitable month", "Most used food or potion",
			"Most spent on one supply", "Most charges used", "Most used weapon");
		assertEquals(onToStartWith, captions);
		// With only what is ticked by default, the card is the same: the ones on to start with fill it
		assertEquals(onToStartWith, renderer.highlightCaptions(g, all.without(WrappedSection.defaults())));

		// Unticking the ones above lets the next through
		Set<WrappedSection> hidden = EnumSet.of(WrappedSection.BEST_BOSS, WrappedSection.BEST_TRIP, WrappedSection.BIGGEST_DROP,
			WrappedSection.BEST_MONTH, WrappedSection.MOST_USED_SUPPLY, WrappedSection.SUPPLY_BILL, WrappedSection.CHARGES_USED,
			WrappedSection.FAVOURITE_WEAPON);
		captions = renderer.highlightCaptions(g, all.without(hidden));
		assertEquals(Arrays.asList("Driest streak · 1 in 1,235 go this long without a unique", "Most deaths at one boss",
			"Longest run without dying", "Most profitable day", "First killed in September 2026 · 12 bosses",
			"Luck on uniques · 1234.5 expected", "Highest GP/hr on a trip", "Most delves in one trip · 27 Sep"), captions);
		// And those are off until ticked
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

	@Test
	public void aLongMonthIsSaidShorterWhenTheHeaderNeedsTheRoom()
	{
		assertEquals("Dec 2026", WrappedRenderer.shortPeriod("December 2026"));
		assertEquals("Sep 2026", WrappedRenderer.shortPeriod("September 2026"));
		assertNull(WrappedRenderer.shortPeriod("May 2026"));
		assertNull(WrappedRenderer.shortPeriod("2026"));
		assertNull(WrappedRenderer.shortPeriod("All-time PvM"));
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
			uniques.add(new Wrapped.Drop(100 + i, "Tumeken's shadow (uncharged)", "Thermonuclear Smoke Devil", i % 3 + 7,
				1_234_500_000L - i));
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
				new Wrapped.LootLine("Thermonuclear Smoke Devil", 6, 0, 123_456_700_000L, 123_456, 12_345, KILLS),
				new Wrapped.LootLine("Doom of Mokhaiotl", 1, 0, 12_345_600_000L, 12_345, 1_234, DELVES),
				new Wrapped.LootLine("Chambers of Xeric Challenge Mode", 7, 0, 1_234_500_000L, 1_234, 0, KILLS),
				new Wrapped.LootLine("Fractured Archive", 2, 0, 123_400_000L, 123, 123, RAIDS),
				new Wrapped.LootLine("Phantom Muspah", 4, 0, 1_200_000L, 12, 0, KILLS)))
			.bestBoss(bosses.get(1))
			.topBosses(bosses)
			.bestTrip(new Wrapped.TripLine("Doom of Mokhaiotl", 1_790_500_000_000L, 1_234_500_000L))
			.biggestDrop(new Wrapped.DropLine(300, "Tumeken's shadow (uncharged)", "Thermonuclear Smoke Devil", 1_234_500_000L))
			.mostDeaths(new Wrapped.BossDeaths("Thermonuclear Smoke Devil", 1_234))
			.driest(new Wrapped.Streak("Doom of Mokhaiotl", 12_345, DELVES, 1 / 1234.5))
			.uniques(uniques)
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
