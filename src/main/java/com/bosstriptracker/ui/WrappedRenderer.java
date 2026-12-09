package com.bosstriptracker.ui;

import com.bosstriptracker.view.CardShape;
import com.bosstriptracker.view.Wrapped;
import com.bosstriptracker.view.WrappedSection;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.time.Month;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * Draws a {@link Wrapped} card in the side panel's style, its sections 300 wide and drawn at twice the size so the
 * pixel fonts stay sharp: one under the other on a tall card (600 px wide), side by side on a wide one. Sections with
 * nothing to say are left out.
 */
final class WrappedRenderer
{
	static final int SCALE = 2;
	static final int WIDTH = 300;
	private static final int PAD = 8;
	private static final int GAP = 6;
	private static final int INNER = 8;
	private static final int LEFT = PAD + INNER;
	private static final int RIGHT = WIDTH - PAD - INNER;
	private static final int NOTE_LINE = 11;
	/**
	 * The same on every card, whether or not the Loot Tracker adds anything to it, so a year's card and a month's read alike.
	 */
	static final String RECORDS_NOTE = "All kills, All loot, Loot by boss and the drops also count what RuneLite's Loot Tracker"
		+ " recorded outside this plugin's tracked trips, at today's prices, for bosses it only has loot from within this period."
		+ " Everything else covers tracked trips only.";
	private static final int BOSS_ROW = 30;
	private static final int HIGHLIGHT_ROW = 36;
	/**
	 * What a highlight is, above who or what it was: coloured so the two lines read as one entry.
	 */
	private static final Color CAPTION = ColorScheme.BRAND_ORANGE;
	private static final int PET_CELL = 34;
	private static final int PET_ROW = 28;
	private static final int PETS_PER_ROW = (RIGHT - LEFT) / PET_CELL;

	private static final Color BACKGROUND = ColorScheme.DARK_GRAY_COLOR;
	private static final Color CARD = ColorScheme.DARKER_GRAY_COLOR;
	private static final Color TEXT = ColorScheme.LIGHT_GRAY_COLOR;
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
	private static final DateTimeFormatter WEEKDAY = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH);
	private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH);
	private static final DateTimeFormatter CARD_DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

	private final Font regular = FontManager.getRunescapeFont();
	private final Font bold = FontManager.getRunescapeBoldFont();
	private final Font small = FontManager.getRunescapeSmallFont();
	private final CardHeader header = new CardHeader(regular, bold, small);
	private final ZoneId zone;
	/**
	 * Texts cut short to fit in the last render; a card that fits has none.
	 */
	private int truncations;

	WrappedRenderer(ZoneId zone)
	{
		this.zone = zone;
	}

	int getTruncations()
	{
		return truncations;
	}

	/**
	 * One line of the highlights: a small caption, then what it was and its figure.
	 */
	private static final class Highlight
	{
		final String caption;
		final String what;
		final String value;
		final Color color;

		Highlight(String caption, String what, String value, Color color)
		{
			this.caption = caption;
			this.what = what;
			this.value = value;
			this.color = color;
		}
	}

	/**
	 * One section of the card: how tall it is and how to draw it at a height.
	 */
	private static final class Block
	{
		final int height;
		final Painter painter;
		/**
		 * The column it is held to on a wide card, or {@link CardColumns#ANY}.
		 */
		final int side;

		Block(int height, Painter painter)
		{
			this(height, painter, CardColumns.ANY);
		}

		Block(int height, Painter painter, int side)
		{
			this.height = height;
			this.painter = painter;
			this.side = side;
		}
	}

	private interface Painter
	{
		void paint(Graphics2D g, int y);
	}

	/**
	 * @return the items whose icons {@link #render} draws
	 */
	static Set<Integer> itemIcons(Wrapped card)
	{
		Set<Integer> ids = new LinkedHashSet<>();
		ids.add(card.getIconItemId());
		for (Wrapped.LootLine boss : card.getLootByBoss())
		{
			ids.add(boss.getIconItemId());
		}
		for (Wrapped.Drop drop : card.getTopDrops())
		{
			ids.add(drop.getItemId());
		}
		if (card.getBiggestDrop() != null)
		{
			ids.add(card.getBiggestDrop().getItemId());
		}
		for (Wrapped.Drop drop : card.getPets())
		{
			ids.add(drop.getItemId());
		}
		ids.remove(0);
		return ids;
	}

	/**
	 * @return the hiscore icons {@link #render} draws: those of bosses this plugin doesn't track
	 */
	static Set<Integer> spriteIcons(Wrapped card)
	{
		Set<Integer> ids = new LinkedHashSet<>();
		for (Wrapped.LootLine boss : card.getLootByBoss())
		{
			ids.add(boss.getIconSpriteId());
		}
		ids.remove(0);
		return ids;
	}

	/**
	 * @param icons   item id to its icon; may return null for an icon that isn't available
	 * @param sprites a boss's hiscore sprite id to its icon; may return null likewise
	 */
	BufferedImage render(Wrapped card, CardShape shape, IntFunction<Image> icons, IntFunction<Image> sprites)
	{
		truncations = 0;
		BufferedImage measure = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
		Graphics2D measuring = measure.createGraphics();
		try
		{
			List<Highlight> highlights = highlights(measuring, card);
			CardHeader.Content top = header(card, icons);
			List<Block> blocks = new ArrayList<>();
			if (!card.getLootByBoss().isEmpty())
			{
				blocks.add(new Block(24 + card.getLootByBoss().size() * BOSS_ROW, (g, y) -> drawLoot(g, card, icons, sprites, y)));
			}
			// The same sections on the same side of every card, the all-time card's too: the drops on the left,
			// the highlights and pets on the right
			if (!card.getTopDrops().isEmpty())
			{
				blocks.add(new Block(dropsHeight(measuring, card), (g, y) -> drawDrops(g, card, icons, y), CardColumns.LEFT));
			}
			if (!highlights.isEmpty())
			{
				blocks.add(new Block(22 + highlights.size() * HIGHLIGHT_ROW, (g, y) -> drawHighlights(g, highlights, y), CardColumns.RIGHT));
			}
			if (!card.getPets().isEmpty())
			{
				blocks.add(new Block(petsHeight(card), (g, y) -> drawPets(g, card, icons, y), CardColumns.RIGHT));
			}
			int[] heights = blocks.stream().mapToInt(block -> block.height).toArray();
			int[] sides = blocks.stream().mapToInt(block -> block.side).toArray();
			int strip = card.getBiggestDrop() == null ? 0 : DropTiles.STRIP_HEIGHT + GAP;
			CardColumns layout = shape == CardShape.TALL ? CardColumns.tall(heights, GAP) : CardColumns.wide(heights, GAP, sides);
			int width = width(layout.getColumns());
			List<String> notes = notes(measuring, card, width);
			int headerHeight = header.height(measuring, top, width);
			return draw(top, card, blocks, layout, width, headerHeight, layout.getHeight() + strip + around(notes.size(), headerHeight),
				notes, icons);
		}
		finally
		{
			measuring.dispose();
		}
	}

	private static int width(int columns)
	{
		return columns * (WIDTH - PAD) + PAD;
	}

	/**
	 * What a card is taller than its sections: the header above them, the footnote and the last line below.
	 */
	private static int around(int noteLines, int headerHeight)
	{
		return PAD + headerHeight + GAP + GAP + noteLines * NOTE_LINE + 3 + CardPaint.BRAND_LINE + PAD;
	}

	/**
	 * The footnote's lines: what the All figures count, then when tracking began (if the card covers
	 * less than its whole period) and what the tracked loot is valued at.
	 */
	private List<String> notes(Graphics2D g, Wrapped card, int width)
	{
		List<String> lines = new ArrayList<>(
			CardPaint.wrap(g, small, RECORDS_NOTE, width - 2 * PAD - 4));
		String basis = basis(card);
		if (!basis.isEmpty())
		{
			lines.addAll(CardPaint.wrap(g, small, basis, width - 2 * PAD - 4));
		}
		return lines;
	}

	/**
	 * "Tracked since 30 Sep 2026. Tracked loot at the GE price when it dropped."; empty when the card has neither to say.
	 */
	String basis(Wrapped card)
	{
		StringBuilder line = new StringBuilder();
		if (card.getTrackedSince() != null)
		{
			line.append("Tracked since ").append(CARD_DATE.format(Instant.ofEpochMilli(card.getTrackedSince()).atZone(zone))).append('.');
		}
		if (card.getValuedAt() != null)
		{
			line.append(line.length() > 0 ? " " : "").append(card.getValuedAt()).append('.');
		}
		return line.toString();
	}

	private BufferedImage draw(CardHeader.Content header, Wrapped card, List<Block> blocks, CardColumns layout, int width,
		int headerHeight, int height, List<String> notes, IntFunction<Image> icons)
	{
		BufferedImage image = new BufferedImage(width * SCALE, height * SCALE, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
			g.scale(SCALE, SCALE);
			g.setColor(BACKGROUND);
			g.fillRect(0, 0, width, height);

			truncations += this.header.draw(g, header, PAD, width);
			int top = PAD + headerHeight + GAP;
			int[] y = new int[layout.getColumns()];
			for (int i = 0; i < blocks.size(); i++)
			{
				int column = layout.columnOf(i);
				Graphics2D inColumn = (Graphics2D) g.create();
				try
				{
					inColumn.translate(column * (WIDTH - PAD), 0);
					blocks.get(i).painter.paint(inColumn, top + y[column]);
				}
				finally
				{
					inColumn.dispose();
				}
				y[column] += blocks.get(i).height + GAP;
			}
			CardPaint.levelColumns(g, layout, CARD, PAD, WIDTH - PAD, WIDTH - 2 * PAD, top);

			int foot = top + layout.getHeight() + GAP;
			Wrapped.DropLine drop = card.getBiggestDrop();
			if (drop != null)
			{
				// The drop of the period closes the card, across all its columns
				truncations += DropTiles.strip(g, regular, bold, small, CARD, icons.apply(drop.getItemId()), dropCaption(card),
					drop.getItemName() == null ? "Item" : drop.getItemName(), dropDetail(drop), drop.getValue(), PAD, width - PAD, INNER, foot);
				foot += DropTiles.STRIP_HEIGHT + GAP;
			}
			for (String note : notes)
			{
				CardPaint.text(g, small, UiFormat.MUTED_TEXT, note, PAD + 2, foot + 9);
				foot += NOTE_LINE;
			}
			foot += 3;
			CardPaint.brand(g, bold, small, PAD + 2, foot + 13);
			CardPaint.textRight(g, small, UiFormat.MUTED_TEXT,
				CARD_DATE.format(Instant.ofEpochMilli(card.getCreatedAt()).atZone(zone)), width - PAD - 2, foot + 13);
		}
		finally
		{
			g.dispose();
		}
		return image;
	}

	/**
	 * The header: the boss fought longest, the period and the player, and the card's totals.
	 */
	private CardHeader.Content header(Wrapped card, IntFunction<Image> icons)
	{
		CardHeader.Content content = new CardHeader.Content();
		content.picture = card.getIconItemId() > 0 ? icons.apply(card.getIconItemId()) : null;
		content.title = CardPaint.TITLE_PREFIX + card.getTitle();
		String brief = shortTitle(card.getTitle());
		content.titleShort = brief == null ? null : CardPaint.TITLE_PREFIX + brief;
		content.name = card.getPlayerName() != null ? card.getPlayerName() : CardPaint.BRAND;
		content.named = card.getPlayerName() != null;

		List<String> captions = new ArrayList<>();
		List<String> values = new ArrayList<>();
		List<Color> colors = new ArrayList<>();
		cell(captions, values, colors, "PvM time", hours(card.getActiveMs()), null);
		// Kills, raids and delves are one count here: each boss's own word is on its own line. "All" kills and loot take
		// in what the Loot Tracker has beyond the tracked trips, whether it adds any or not, so a year's card and a month's
		// read the same; the footnote says so
		cell(captions, values, colors, "All kills", String.format(Locale.ROOT, "%,d", card.allKills()), null);
		cell(captions, values, colors, "Trips", String.format(Locale.ROOT, "%,d", card.getTrips()), null);
		// The account's total now, as on the all-time card: "-" when the game hasn't sent it
		cell(captions, values, colors, "Combat tasks", card.getCombatTasks() > 0 ? String.format(Locale.ROOT, "%,d", card.getCombatTasks()) : "-", null);
		cell(captions, values, colors, "All loot", UiFormat.gp(card.allLoot()), UiFormat.profitColor(card.allLoot()));
		content.firstRow = captions.size();
		cell(captions, values, colors, "Tracked loot", UiFormat.gp(card.getLoot()), null);
		cell(captions, values, colors, "Costs", UiFormat.gp(card.getCosts()), null);
		cell(captions, values, colors, "Deaths", String.format(Locale.ROOT, "%,d", card.getDeaths()), null);
		cell(captions, values, colors, "Pets", String.format(Locale.ROOT, "%,d", card.petCount()), null);
		cell(captions, values, colors, "Net profit", UiFormat.gp(card.getNet()), UiFormat.profitColor(card.getNet()));
		content.captions = captions.toArray(new String[0]);
		content.values = values.toArray(new String[0]);
		content.colors = colors.toArray(new Color[0]);
		// A tall card can't fit five to a row: PvM time, All kills, Trips, Combat tasks / All loot, Tracked loot, Costs /
		// Deaths, Pets, Net profit
		content.narrowRows = new int[]{4, 7};
		return content;
	}

	private static void cell(List<String> captions, List<String> values, List<Color> colors, String caption, String value, Color color)
	{
		captions.add(caption);
		values.add(value);
		colors.add(color);
	}

	/**
	 * "Dec 2026 Wrapped" from "December 2026 Wrapped"; null for a title that isn't a month's or is short already.
	 */
	static String shortTitle(String title)
	{
		String[] words = title.split(" ");
		if (words.length != 3 || words[0].length() <= 3)
		{
			return null;
		}
		try
		{
			Month.valueOf(words[0].toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException e)
		{
			return null;
		}
		return words[0].substring(0, 3) + " " + words[1] + " " + words[2];
	}

	private void drawLoot(Graphics2D g, Wrapped card, IntFunction<Image> icons, IntFunction<Image> sprites, int y)
	{
		card(g, y, 24 + card.getLootByBoss().size() * BOSS_ROW);
		CardPaint.text(g, bold, TEXT, LOOT_TITLE, LEFT, y + 17);
		int row = y + 22;
		for (Wrapped.LootLine boss : card.getLootByBoss())
		{
			CardPaint.icon(g, CardPaint.bossIcon(icons, sprites, boss.getIconItemId(), boss.getIconSpriteId()), LEFT, row + 3, 25, 22);
			int x = LEFT + 30;
			String loot = UiFormat.gp(boss.getLoot());
			int lootWidth = CardPaint.width(g, bold, loot) + 6;
			CardPaint.text(g, regular, Color.WHITE, fit(g, regular, boss.getName(), RIGHT - x - lootWidth), x, row + 13);
			CardPaint.textRight(g, bold, UiFormat.profitColor(boss.getLoot()), loot, RIGHT, row + 13);
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, fit(g, small, detail(boss), RIGHT - x), x, row + 26);
			row += BOSS_ROW;
		}
	}

	/**
	 * Marked for the footnote on every card, as the header's kills and loot are: the list takes in what the Loot Tracker
	 * has whether or not it adds a boss to this one.
	 */
	static final String LOOT_TITLE = "Loot by boss";

	/**
	 * "1,060 kills · 11h 16m · 42.6M/hr": what was done there, and for a boss on tracked trips the time it took and
	 * the net profit an hour.
	 */
	static String detail(Wrapped.LootLine boss)
	{
		return (boss.getKills() == 0 ? "none completed" : boss.getWords().count(boss.getKills()))
			+ (boss.getActiveMs() > 0 ? " · " + hours(boss.getActiveMs()) : "")
			+ (boss.getActiveMs() >= Wrapped.MIN_BEST_BOSS_MS ? " · " + UiFormat.gp(boss.gpPerHour()) + "/hr" : "");
	}

	/**
	 * The highlights a card lists: in {@link WrappedSection}'s order, the first {@link Wrapped#MAX_HIGHLIGHTS}.
	 */
	List<String> highlightCaptions(Graphics2D g, Wrapped card)
	{
		List<String> captions = new ArrayList<>();
		for (Highlight line : highlights(g, card))
		{
			captions.add(line.caption);
		}
		return captions;
	}

	/**
	 * @return the highlights this card has something to show for (whether or not it lists them all), and those it lists
	 */
	HighlightState highlightState(Wrapped card)
	{
		BufferedImage measure = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = measure.createGraphics();
		try
		{
			Set<WrappedSection> available = EnumSet.noneOf(WrappedSection.class);
			available.addAll(highlightLines(g, card).keySet());
			return new HighlightState(available, card.listed(available));
		}
		finally
		{
			g.dispose();
		}
	}

	/**
	 * Which highlights a card could show and which it does.
	 */
	static final class HighlightState
	{
		final Set<WrappedSection> available;
		final List<WrappedSection> listed;

		HighlightState(Set<WrappedSection> available, List<WrappedSection> listed)
		{
			this.available = available;
			this.listed = listed;
		}
	}

	private List<Highlight> highlights(Graphics2D g, Wrapped card)
	{
		Map<WrappedSection, Highlight> lines = highlightLines(g, card);
		List<Highlight> listed = new ArrayList<>();
		for (WrappedSection section : card.listed(lines.keySet()))
		{
			listed.add(lines.get(section));
		}
		return listed;
	}

	private Map<WrappedSection, Highlight> highlightLines(Graphics2D g, Wrapped card)
	{
		Map<WrappedSection, Highlight> lines = new EnumMap<>(WrappedSection.class);
		if (card.getBestBoss() != null)
		{
			lines.put(WrappedSection.BEST_BOSS, new Highlight("Most profitable boss per hour", card.getBestBoss().getName(),
				UiFormat.gp(card.getBestBoss().gpPerHour()) + "/hr", UiFormat.profitColor(card.getBestBoss().gpPerHour())));
		}
		if (card.getBestTrip() != null)
		{
			lines.put(WrappedSection.BEST_TRIP, new Highlight("Most profitable trip",
				card.getBestTrip().getBossName() + ", " + day(card.getBestTrip().getStartedAt()),
				UiFormat.gp(card.getBestTrip().getNet()), UiFormat.profitColor(card.getBestTrip().getNet())));
		}
		if (card.getMostDeaths() != null)
		{
			lines.put(WrappedSection.MOST_DEATHS, new Highlight("Most deaths at one boss", card.getMostDeaths().getBossName(),
				String.format(Locale.ROOT, "%,d %s", card.getMostDeaths().getDeaths(), card.getMostDeaths().getDeaths() == 1 ? "death" : "deaths"),
				Color.WHITE));
		}
		// An ordinary run without a unique is no highlight
		if (card.getDriest() != null && card.getDriest().getChance() <= Wrapped.NOTABLE_DRY)
		{
			Wrapped.Streak streak = card.getDriest();
			lines.put(WrappedSection.DRIEST_STREAK, new Highlight(
				"Driest streak · 1 in " + odds(streak.getChance()) + " go this long without a unique",
				streak.getBossName(), streak.getWords().count(streak.getKills()), Color.WHITE));
		}
		for (Wrapped.Fact fact : card.getFacts())
		{
			Highlight line = highlight(g, card, fact);
			if (line != null)
			{
				lines.put(fact.getSection(), line);
			}
		}
		return lines;
	}

	private Highlight highlight(Graphics2D g, Wrapped card, Wrapped.Fact fact)
	{
		String name = fact.getName() != null ? fact.getName() : "Unknown item";
		long n = fact.getAmount();
		switch (fact.getSection())
		{
			case DEATHLESS_RUN:
				return new Highlight("Longest run without dying", name, fact.getWords().count(n), Color.WHITE);
			case BEST_DAY:
				return new Highlight("Most profitable day", WEEKDAY.format(fact.getDay()), UiFormat.gp(n), UiFormat.profitColor(n));
			case MOST_USED_SUPPLY:
				return new Highlight("Most used food or potion", name, String.format(Locale.ROOT, "%,d %s", n, fact.getDetail()),
					Color.WHITE);
			case NEW_BOSSES:
			{
				// The count goes in the caption: the names get the whole line
				String count = String.format(Locale.ROOT, "%,d %s", n, n == 1 ? "boss" : "bosses");
				return new Highlight("First killed in " + card.getTitle().replace(" Wrapped", "") + " · " + count,
					listed(g, fact.getNames(), RIGHT - LEFT), "", Color.WHITE);
			}
			case LUCK:
				return new Highlight(String.format(Locale.ROOT, "Luck on uniques · %.1f expected", fact.getChance()) + standing(fact.getTail()),
					String.format(Locale.ROOT, "%,d %s", n, n == 1 ? "unique" : "uniques"), fact.getTier().getLabel(),
					UiFormat.tierColor(fact.getTier()));
			case BEST_MONTH:
				// On a month card it is the month's most profitable day
				return fact.getDetail() != null
					? new Highlight("Most profitable day", WEEKDAY.format(fact.getDay()), UiFormat.gp(n), UiFormat.profitColor(n))
					: new Highlight("Most profitable month", MONTH.format(fact.getDay()), UiFormat.gp(n), UiFormat.profitColor(n));
			case BEST_TRIP_RATE:
				return new Highlight("Highest net GP/hr on a trip", name + ", " + day(fact.getAt()), UiFormat.gp(n) + "/hr",
					UiFormat.profitColor(n));
			case BIGGEST_TRIP:
				return new Highlight("Most " + fact.getWords().units() + " in one trip · " + day(fact.getAt()), name, fact.getWords().count(n), Color.WHITE);
			case SUPPLY_BILL:
				return new Highlight("Most spent on one supply", name, UiFormat.gp(-n), UiFormat.LOSS);
			case CHARGES_USED:
				return new Highlight("Most charges used", name, String.format(Locale.ROOT, "%,d %s", n, n == 1 ? "charge" : "charges"),
					Color.WHITE);
			case FAVOURITE_WEAPON:
				return new Highlight("Most used weapon", name,
					String.format(Locale.ROOT, "%d%% of hits", Math.round(fact.getChance() * 100)), Color.WHITE);
			case RANK_GAINED:
				return new Highlight(String.format(Locale.ROOT, "Most hiscore ranks gained · now rank %,d", fact.getOther()), name,
					String.format(Locale.ROOT, "+%,d", n), UiFormat.profitColor(n));
			case BEST_RANK:
			{
				// A long name leaves no room for the word, and the longest none beside it at all
				String rank = String.format(Locale.ROOT, "Rank %,d", n);
				String brief = String.format(Locale.ROOT, "#%,d", n);
				int room = RIGHT - LEFT - CardPaint.width(g, regular, name) - 6;
				if (CardPaint.width(g, bold, brief) > room)
				{
					return new Highlight("Best hiscore rank · " + rank.toLowerCase(Locale.ROOT), name, "", Color.WHITE);
				}
				return new Highlight(fact.getOther() > 0 ? String.format(Locale.ROOT, "Best hiscore rank · KC %,d", fact.getOther())
					: "Best hiscore rank", name, CardPaint.width(g, bold, rank) <= room ? rank : brief, Color.WHITE);
			}
			case KC_MILESTONE:
				return new Highlight("KC milestone passed", name, fact.getWords().count(n), Color.WHITE);
			case NEW_LOG_SLOTS:
				return new Highlight(String.format(Locale.ROOT, "New collection log slots · %,d", n),
					listed(g, fact.getNames(), RIGHT - LEFT), "", Color.WHITE);
			case RETURN_ON_SUPPLIES:
				return new Highlight("Loot for every GP spent",
					UiFormat.gp(fact.getOther()) + " loot on " + UiFormat.gp(n) + " costs", times(fact.getChance()),
					fact.getChance() >= 1 ? UiFormat.profitColor(1) : UiFormat.LOSS);
			case MOST_OF_ONE_UNIQUE:
				return new Highlight(fact.getDetail() == null ? "Most of one unique" : "Most of one unique · " + fact.getDetail(),
					fact.getName() != null ? fact.getName() : "Unique", "x" + n, UiFormat.UNIQUE_BORDER);
			case POTIONS_DRUNK:
			{
				long potions = (n + Wrapped.DOSES - 1) / Wrapped.DOSES;
				return new Highlight(String.format(Locale.ROOT, "Potions drunk · %,d doses", n),
					String.format(Locale.ROOT, "%,d %s", potions, potions == 1 ? "potion" : "potions"),
					fact.getOther() > 0 ? String.format(Locale.ROOT, "%,d food", fact.getOther()) : "", Color.WHITE);
			}
			case BEST_WEEKDAY:
				return new Highlight("Most profitable weekday", name, UiFormat.gp(n), UiFormat.profitColor(n));
			default:
				return null;
		}
	}

	/**
	 * " · top 3%" for luck that few players have, " · driest 12%" for the other end; nothing in between.
	 */
	static String standing(double tail)
	{
		if (tail == 0)
		{
			return "";
		}
		return String.format(Locale.ROOT, " · %s %d%%", tail > 0 ? "top" : "driest", Math.max(1, Math.round(Math.abs(tail) * 100)));
	}

	/**
	 * "14x", or "2.4x" under ten.
	 */
	static String times(double ratio)
	{
		return ratio >= 10 ? String.format(Locale.ROOT, "%,dx", Math.round(ratio)) : String.format(Locale.ROOT, "%.1fx", ratio);
	}

	/**
	 * As many of the names as fit, most important first, then how many more: "Maggot King, Yama +3".
	 */
	private String listed(Graphics2D g, List<String> names, int maxWidth)
	{
		String text = "";
		for (int i = 0; i < names.size(); i++)
		{
			String next = text.isEmpty() ? names.get(i) : text + ", " + names.get(i);
			int left = names.size() - i - 1;
			if (i > 0 && CardPaint.width(g, regular, next + (left > 0 ? " +" + left : "")) > maxWidth)
			{
				return text + " +" + (names.size() - i);
			}
			text = next;
		}
		return text;
	}

	private void drawHighlights(Graphics2D g, List<Highlight> lines, int y)
	{
		card(g, y, 22 + lines.size() * HIGHLIGHT_ROW);
		CardPaint.text(g, bold, TEXT, "Highlights", LEFT, y + 17);
		int row = y + 22;
		for (Highlight line : lines)
		{
			// Each entry is boxed off by a rule above it, its caption in colour over the name and the figure
			g.setColor(BACKGROUND);
			g.fillRect(LEFT, row, RIGHT - LEFT, 1);
			CardPaint.text(g, small, CAPTION, fit(g, small, line.caption, RIGHT - LEFT), LEFT, row + 14);
			int valueWidth = line.value.isEmpty() ? 0 : CardPaint.width(g, bold, line.value) + 6;
			CardPaint.text(g, regular, Color.WHITE, fit(g, regular, line.what, RIGHT - LEFT - valueWidth), LEFT, row + 29);
			CardPaint.textRight(g, bold, line.color, line.value, RIGHT, row + 29);
			row += HIGHLIGHT_ROW;
		}
	}

	/**
	 * "Drop of the year*" or "Drop of the month*": it may be one only RuneLite's Loot Tracker has, so it is marked as the
	 * other such figures are.
	 */
	static String dropCaption(Wrapped card)
	{
		return card.isYear() ? "Drop of the year" : "Drop of the month";
	}

	/**
	 * "Maggot King · KC 1,043 · 7 Dec"; the boss alone for a drop RuneLite's Loot Tracker has no date for.
	 */
	String dropDetail(Wrapped.DropLine drop)
	{
		StringBuilder detail = new StringBuilder(drop.getBossName() == null ? "" : drop.getBossName());
		if (drop.getKillCount() != null)
		{
			detail.append(detail.length() > 0 ? " · " : "").append(String.format(Locale.ROOT, "KC %,d", drop.getKillCount()));
		}
		if (drop.getAt() != null)
		{
			detail.append(detail.length() > 0 ? " · " : "").append(day(drop.getAt()));
		}
		return detail.length() == 0 ? null : detail.toString();
	}

	static final String DROPS_TITLE = "Most valuable drops";

	private static int petsHeight(Wrapped card)
	{
		return 24 + ((card.getPets().size() + PETS_PER_ROW - 1) / PETS_PER_ROW) * PET_ROW;
	}

	private static List<DropTiles.Tile> tiles(Wrapped card)
	{
		List<DropTiles.Tile> tiles = new ArrayList<>();
		for (Wrapped.Drop drop : card.getTopDrops())
		{
			tiles.add(new DropTiles.Tile(drop.getItemId(), drop.getCount(), drop.getValue(), drop.getItemName(), drop.getBossName()));
		}
		return tiles;
	}

	private int dropsHeight(Graphics2D g, Wrapped card)
	{
		return 24 + (card.isDropTiles() ? DropTiles.height(g, small, tiles(card), LEFT, RIGHT) + 6 : card.getTopDrops().size() * BOSS_ROW);
	}

	private void drawDrops(Graphics2D g, Wrapped card, IntFunction<Image> icons, int y)
	{
		card(g, y, dropsHeight(g, card));
		CardPaint.text(g, bold, TEXT, DROPS_TITLE, LEFT, y + 17);
		int row = y + 22;
		if (card.isDropTiles())
		{
			truncations += DropTiles.draw(g, bold, small, tiles(card), icons, LEFT, RIGHT, row + 2);
			return;
		}
		for (Wrapped.Drop drop : card.getTopDrops())
		{
			CardPaint.icon(g, icons.apply(drop.getItemId()), LEFT, row + 3, 25, 22);
			int x = LEFT + 30;
			// What all of them came to, not the price of one
			String value = UiFormat.gp(drop.getValue());
			int valueWidth = CardPaint.width(g, bold, value) + 6;
			String count = drop.getCount() > 1 ? String.format(Locale.ROOT, " x%,d", drop.getCount()) : "";
			int countWidth = count.isEmpty() ? 0 : CardPaint.width(g, regular, count);
			String name = fit(g, regular, drop.getItemName() == null ? "Item" : drop.getItemName(), RIGHT - x - valueWidth - countWidth);
			CardPaint.text(g, regular, Color.WHITE, name, x, row + 13);
			if (!count.isEmpty())
			{
				CardPaint.text(g, regular, UiFormat.UNIQUE_BORDER, count, x + CardPaint.width(g, regular, name), row + 13);
			}
			CardPaint.textRight(g, bold, UiFormat.profitColor(drop.getValue()), value, RIGHT, row + 13);
			String detail = (drop.getBossName() == null ? "" : drop.getBossName())
				+ (drop.getCount() > 1 ? " · " + UiFormat.gp(drop.getValue() / drop.getCount()) + " each" : "");
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, fit(g, small, detail, RIGHT - x), x, row + 26);
			row += BOSS_ROW;
		}
	}

	/**
	 * The pets received in the period, as the all-time card draws its own.
	 */
	private void drawPets(Graphics2D g, Wrapped card, IntFunction<Image> icons, int y)
	{
		card(g, y, petsHeight(card));
		CardPaint.text(g, bold, TEXT, "Pets: " + card.petCount(), LEFT, y + 17);
		for (int i = 0; i < card.getPets().size(); i++)
		{
			int x = LEFT + (i % PETS_PER_ROW) * PET_CELL;
			int petY = y + 22 + (i / PETS_PER_ROW) * PET_ROW;
			CardPaint.icon(g, icons.apply(card.getPets().get(i).getItemId()), x, petY, 27, 24);
		}
	}

	private String day(long at)
	{
		return DAY.format(Instant.ofEpochMilli(at).atZone(zone));
	}

	/**
	 * "9.3" under ten, else a whole number: how many players it takes for one to be this dry.
	 */
	static String odds(double chance)
	{
		double n = 1 / chance;
		return n < 10 ? String.format(Locale.ROOT, "%.1f", n) : String.format(Locale.ROOT, "%,d", Math.round(n));
	}

	/**
	 * "123h 5m", or "45m" under an hour.
	 */
	static String hours(long ms)
	{
		return UiFormat.hours(ms);
	}

	private String fit(Graphics2D g, Font font, String text, int maxWidth)
	{
		String fitted = CardPaint.fit(g, font, text, maxWidth);
		if (!fitted.equals(text))
		{
			truncations++;
		}
		return fitted;
	}

	private static void card(Graphics2D g, int y, int h)
	{
		g.setColor(CARD);
		g.fillRect(PAD, y, WIDTH - 2 * PAD, h);
	}
}
