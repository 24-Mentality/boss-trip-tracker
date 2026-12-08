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
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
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
	private static final int HEADER = 44;
	private static final int TOTALS = 78;
	/**
	 * The line under the totals when RuneLite's records add loot.
	 */
	private static final int RECORDS = 24;
	private static final int NOTE_LINE = 11;
	/**
	 * Marks a figure that the footnote explains.
	 */
	private static final String NOTED = "*";
	private static final String KILLS = "kills";
	private static final String RECORDS_NOTE = NOTED + " Includes loot RuneLite's Loot Tracker recorded outside this plugin's tracked trips,"
		+ " at today's prices. Time, costs, net profit and deaths cover tracked trips only.";
	private static final int BOSS_ROW = 30;
	private static final int HIGHLIGHT_ROW = 36;
	/**
	 * What a highlight is, above who or what it was: coloured so the two lines read as one entry.
	 */
	private static final Color CAPTION = ColorScheme.BRAND_ORANGE;
	private static final int DROP_CELL = 44;
	private static final int DROP_ROW = 26;
	private static final int DROPS_PER_ROW = (RIGHT - LEFT) / DROP_CELL;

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

		Block(int height, Painter painter)
		{
			this.height = height;
			this.painter = painter;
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
		for (Wrapped.BossLine boss : card.getTopBosses())
		{
			ids.add(boss.getIconItemId());
		}
		for (Wrapped.LootLine boss : card.getLootByBoss())
		{
			ids.add(boss.getIconItemId());
		}
		for (Wrapped.Drop drop : card.getUniques())
		{
			ids.add(drop.getItemId());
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
			int drops = card.getUniques().size() + card.getPets().size();
			List<Block> blocks = new ArrayList<>();
			blocks.add(new Block(totalsHeight(card), (g, y) -> drawTotals(g, card, y)));
			if (!card.getLootByBoss().isEmpty())
			{
				blocks.add(new Block(24 + card.getLootByBoss().size() * BOSS_ROW, (g, y) -> drawLoot(g, card, icons, sprites, y)));
			}
			if (!card.getTopBosses().isEmpty())
			{
				blocks.add(new Block(24 + card.getTopBosses().size() * BOSS_ROW, (g, y) -> drawBosses(g, card, icons, y)));
			}
			if (!highlights.isEmpty())
			{
				blocks.add(new Block(22 + highlights.size() * HIGHLIGHT_ROW, (g, y) -> drawHighlights(g, highlights, y)));
			}
			if (drops > 0)
			{
				blocks.add(new Block(dropsHeight(drops), (g, y) -> drawDrops(g, card, icons, y)));
			}
			int[] heights = blocks.stream().mapToInt(block -> block.height).toArray();
			CardColumns layout = shape == CardShape.TALL ? CardColumns.tall(heights, GAP)
				: CardColumns.wide(heights, GAP, WIDTH - PAD, PAD,
					columns -> around(notes(measuring, card, width(columns)).size()));
			int width = width(layout.getColumns());
			List<String> notes = notes(measuring, card, width);
			return draw(card, icons, blocks, layout, width, layout.getHeight() + around(notes.size()), notes);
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
	private static int around(int noteLines)
	{
		return PAD + HEADER + GAP + GAP + noteLines * NOTE_LINE + (noteLines > 0 ? 3 : 0) + 12 + PAD;
	}

	/**
	 * The footnote's lines: what the figures marked {@link #NOTED} are; none on a card without one.
	 */
	private List<String> notes(Graphics2D g, Wrapped card, int width)
	{
		return card.hasRecords() ? CardPaint.wrap(g, small, RECORDS_NOTE, width - 2 * PAD - 4) : new ArrayList<>();
	}

	private BufferedImage draw(Wrapped card, IntFunction<Image> icons, List<Block> blocks, CardColumns layout, int width, int height,
		List<String> notes)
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

			drawHeader(g, card, icons, PAD, width);
			int top = PAD + HEADER + GAP;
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

			int foot = top + layout.getHeight() + GAP;
			for (String note : notes)
			{
				CardPaint.text(g, small, UiFormat.MUTED_TEXT, note, PAD + 2, foot + 9);
				foot += NOTE_LINE;
			}
			foot += notes.isEmpty() ? 0 : 3;
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, "Boss Trip Tracker for RuneLite", PAD + 2, foot + 10);
			CardPaint.textRight(g, small, UiFormat.MUTED_TEXT,
				CARD_DATE.format(Instant.ofEpochMilli(card.getCreatedAt()).atZone(zone)), width - PAD - 2, foot + 10);
		}
		finally
		{
			g.dispose();
		}
		return image;
	}

	/**
	 * @param width the whole card's: the header runs across every column
	 */
	private void drawHeader(Graphics2D g, Wrapped card, IntFunction<Image> icons, int y, int width)
	{
		g.setColor(CARD);
		g.fillRect(PAD, y, width - 2 * PAD, HEADER);
		g.setColor(ColorScheme.BRAND_ORANGE);
		g.fillRect(PAD, y, 2, HEADER);
		int right = width - PAD - INNER;
		int x = LEFT;
		if (!card.getTopBosses().isEmpty())
		{
			CardPaint.icon(g, icons.apply(card.getTopBosses().get(0).getIconItemId()), LEFT, y + 6, 36, 32);
			x += 42;
		}
		CardPaint.text(g, bold, Color.WHITE, fit(g, bold, card.getTitle(), right - x), x, y + 19);
		// When tracking began inside the period, the card covers less than all of it
		String since = card.getTrackedSince() == null ? ""
			: "Tracked since " + DAY.format(Instant.ofEpochMilli(card.getTrackedSince()).atZone(zone));
		int sinceWidth = since.isEmpty() ? 0 : CardPaint.width(g, small, since) + 6;
		String name = card.getPlayerName() != null ? card.getPlayerName() : "Boss Trip Tracker";
		CardPaint.text(g, regular, card.getPlayerName() != null ? TEXT : UiFormat.MUTED_TEXT,
			fit(g, regular, name, right - x - sinceWidth), x, y + 36);
		if (!since.isEmpty())
		{
			CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, since, right, y + 35);
		}
	}

	private static int totalsHeight(Wrapped card)
	{
		return TOTALS + (card.hasRecords() ? RECORDS : 0);
	}

	private void drawTotals(Graphics2D g, Wrapped card, int y)
	{
		card(g, y, totalsHeight(card));
		String trips = String.format(Locale.ROOT, "%,d %s", card.getTrips(), card.getTrips() == 1 ? "trip" : "trips");
		CardPaint.text(g, regular, UiFormat.MUTED_TEXT, "Time fighting:", LEFT, y + 17);
		CardPaint.text(g, bold, Color.WHITE, hours(card.getActiveMs()), LEFT + CardPaint.width(g, regular, "Time fighting:") + 4, y + 17);
		CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, trips, RIGHT, y + 16);

		List<String> units = new ArrayList<>();
		for (Map.Entry<String, Integer> e : card.getUnits().entrySet())
		{
			units.add(String.format(Locale.ROOT, "%,d %s", e.getValue(), e.getValue() == 1
				? e.getKey().substring(0, e.getKey().length() - 1) : e.getKey()));
		}
		CardPaint.text(g, regular, TEXT, fit(g, regular, units.isEmpty() ? "Nothing killed" : String.join(" · ", units), RIGHT - LEFT),
			LEFT, y + 34);

		String[] captions = {"Loot", "Costs", "Net profit", "Deaths"};
		String[] values = {UiFormat.gp(card.getLoot()), UiFormat.gp(card.getCosts()), UiFormat.gp(card.getNet()),
			String.format(Locale.ROOT, "%,d", card.getDeaths())};
		int cell = (RIGHT - LEFT) / captions.length;
		for (int i = 0; i < captions.length; i++)
		{
			int x = LEFT + i * cell;
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, captions[i], x, y + 52);
			CardPaint.text(g, bold, i == 2 ? UiFormat.profitColor(card.getNet()) : TEXT, fit(g, bold, values[i], cell - 2), x, y + 68);
		}
		if (!card.hasRecords())
		{
			return;
		}
		// The four figures above are the tracked trips'; RuneLite's Loot Tracker has more of the period's loot
		int top = y + TOTALS;
		g.setColor(BACKGROUND);
		g.fillRect(LEFT, top, RIGHT - LEFT, 1);
		String caption = "All loot" + NOTED + ":";
		CardPaint.text(g, regular, UiFormat.MUTED_TEXT, caption, LEFT, top + 17);
		CardPaint.text(g, bold, UiFormat.profitColor(card.allLoot()), UiFormat.gp(card.allLoot()),
			LEFT + CardPaint.width(g, regular, caption) + 4, top + 17);
		// The records' are kills, whatever the tracked bosses count in
		List<String> counted = new ArrayList<>(card.getUnits().keySet());
		if (card.getRecordKills() > 0 && !counted.contains(KILLS))
		{
			counted.add(KILLS);
		}
		int figure = CardPaint.width(g, regular, caption) + 4 + CardPaint.width(g, bold, UiFormat.gp(card.allLoot())) + 6;
		CardPaint.textRight(g, small, UiFormat.MUTED_TEXT,
			fit(g, small, String.format(Locale.ROOT, "%,d %s", card.allKills(), unitWords(counted)), RIGHT - LEFT - figure), RIGHT, top + 16);
	}

	/**
	 * "kills", "kills and delves", "kills, delves and raids": what the bosses count in, in the order given.
	 */
	static String unitWords(List<String> units)
	{
		if (units.isEmpty())
		{
			return KILLS;
		}
		if (units.size() == 1)
		{
			return units.get(0);
		}
		return String.join(", ", units.subList(0, units.size() - 1)) + " and " + units.get(units.size() - 1);
	}

	private void drawLoot(Graphics2D g, Wrapped card, IntFunction<Image> icons, IntFunction<Image> sprites, int y)
	{
		card(g, y, 24 + card.getLootByBoss().size() * BOSS_ROW);
		CardPaint.text(g, bold, TEXT, lootTitle(card), LEFT, y + 17);
		int row = y + 22;
		for (Wrapped.LootLine boss : card.getLootByBoss())
		{
			CardPaint.icon(g, CardPaint.bossIcon(icons, sprites, boss.getIconItemId(), boss.getIconSpriteId()), LEFT, row + 3, 25, 22);
			int x = LEFT + 30;
			String loot = UiFormat.gp(boss.getLoot());
			int lootWidth = CardPaint.width(g, bold, loot) + 6;
			CardPaint.text(g, regular, Color.WHITE, fit(g, regular, boss.getName(), RIGHT - x - lootWidth), x, row + 13);
			CardPaint.textRight(g, bold, UiFormat.profitColor(boss.getLoot()), loot, RIGHT, row + 13);
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, fit(g, small, boss.getWords().count(boss.getKills()), RIGHT - x), x, row + 26);
			row += BOSS_ROW;
		}
	}

	/**
	 * Marked for the footnote when some of the loot is the Loot Tracker's.
	 */
	static String lootTitle(Wrapped card)
	{
		return "Loot by boss" + (card.getLootByBoss().stream().anyMatch(Wrapped.LootLine::hasRecordLoot) ? NOTED : "");
	}

	private void drawBosses(Graphics2D g, Wrapped card, IntFunction<Image> icons, int y)
	{
		card(g, y, 24 + card.getTopBosses().size() * BOSS_ROW);
		CardPaint.text(g, bold, TEXT, "Most played", LEFT, y + 17);
		int row = y + 22;
		for (Wrapped.BossLine boss : card.getTopBosses())
		{
			CardPaint.icon(g, icons.apply(boss.getIconItemId()), LEFT, row + 3, 25, 22);
			int x = LEFT + 30;
			String net = UiFormat.gp(boss.getNet());
			int netWidth = CardPaint.width(g, bold, net) + 6;
			CardPaint.text(g, regular, Color.WHITE, fit(g, regular, boss.getName(), RIGHT - x - netWidth), x, row + 13);
			CardPaint.textRight(g, bold, UiFormat.profitColor(boss.getNet()), net, RIGHT, row + 13);
			String detail = hours(boss.getActiveMs()) + " · "
				+ (boss.getKills() == 0 ? "none completed" : boss.getWords().count(boss.getKills()))
				+ (boss.getActiveMs() >= Wrapped.MIN_BEST_BOSS_MS ? " · " + UiFormat.gp(boss.gpPerHour()) + "/hr" : "");
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, fit(g, small, detail, RIGHT - x), x, row + 26);
			row += BOSS_ROW;
		}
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

	private List<Highlight> highlights(Graphics2D g, Wrapped card)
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
		if (card.getBiggestDrop() != null)
		{
			Wrapped.DropLine drop = card.getBiggestDrop();
			// The boss goes in the caption when the item is named: the two don't fit on one line
			lines.put(WrappedSection.BIGGEST_DROP, new Highlight(
				drop.getItemName() == null ? "Most valuable drop" : "Most valuable drop · " + drop.getBossName(),
				drop.getItemName() == null ? drop.getBossName() : drop.getItemName(),
				UiFormat.gp(drop.getValue()), UiFormat.profitColor(drop.getValue())));
		}
		if (card.getMostDeaths() != null)
		{
			lines.put(WrappedSection.MOST_DEATHS, new Highlight("Most deaths at one boss", card.getMostDeaths().getBossName(),
				String.format(Locale.ROOT, "%,d %s", card.getMostDeaths().getDeaths(), card.getMostDeaths().getDeaths() == 1 ? "death" : "deaths"),
				Color.WHITE));
		}
		if (card.getWorstDeath() != null)
		{
			lines.put(WrappedSection.WORST_DEATH, new Highlight("Most expensive death",
				card.getWorstDeath().getBossName() + ", " + day(card.getWorstDeath().getAt()),
				UiFormat.gp(-card.getWorstDeath().getCost()), UiFormat.LOSS));
		}
		// An ordinary run without a unique is no highlight
		if (card.getDriest() != null && card.getDriest().getChance() <= Wrapped.NOTABLE_DRY)
		{
			Wrapped.Streak streak = card.getDriest();
			lines.put(WrappedSection.DRIEST_STREAK, new Highlight(
				"Driest streak · 1 in " + odds(streak.getChance()) + " go this long without a unique",
				streak.getBossName(), streak.getWords().count(streak.getKills()), Color.WHITE));
		}
		if (card.getBusiestDay() != null)
		{
			lines.put(WrappedSection.BUSIEST_DAY, new Highlight("Busiest day" + countedIn(card),
				WEEKDAY.format(card.getBusiestDay().getDay()), counted(card, card.getBusiestDay().getKills()), Color.WHITE));
		}
		for (Wrapped.Fact fact : card.getFacts())
		{
			Highlight line = highlight(g, card, fact);
			if (line != null)
			{
				lines.put(fact.getSection(), line);
			}
		}
		List<Highlight> listed = new ArrayList<>(lines.values());
		return listed.size() <= Wrapped.MAX_HIGHLIGHTS ? listed : new ArrayList<>(listed.subList(0, Wrapped.MAX_HIGHLIGHTS));
	}

	/**
	 * For a caption, when the card's bosses count in more than one thing: " · kills and delves". The figure under it
	 * is then a bare number.
	 */
	private static String countedIn(Wrapped card)
	{
		return card.getUnits().size() > 1 ? " · " + unitWords(new ArrayList<>(card.getUnits().keySet())) : "";
	}

	/**
	 * "89 kills" when every boss on the card counts in kills, else "89": the caption says what of.
	 */
	private static String counted(Wrapped card, long n)
	{
		return card.getUnits().size() == 1 ? String.format(Locale.ROOT, "%,d %s", n, card.getUnits().keySet().iterator().next())
			: String.format(Locale.ROOT, "%,d", n);
	}

	private Highlight highlight(Graphics2D g, Wrapped card, Wrapped.Fact fact)
	{
		String name = fact.getName() != null ? fact.getName() : "Unknown item";
		long n = fact.getAmount();
		switch (fact.getSection())
		{
			case FASTEST_KILL:
				// A raid or a delve is not a kill
				return new Highlight("Fastest " + (fact.getWords() == null ? "kill" : fact.getWords().getUnit()),
					name + ", " + day(fact.getAt()), UiFormat.killTime(n), Color.WHITE);
			case LUCKIEST_DROP:
				// How soon after the unique before it, and how few get one that soon
				return new Highlight("Luckiest drop · " + fact.getWords().count(n) + " after the one before",
					fact.getName() != null ? name : fact.getDetail(), "1 in " + odds(fact.getChance()), UiFormat.PROFIT);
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
				return new Highlight(String.format(Locale.ROOT, "Luck on uniques · %.1f expected", fact.getChance()),
					String.format(Locale.ROOT, "%,d %s", n, n == 1 ? "unique" : "uniques"), fact.getTier().getLabel(),
					UiFormat.tierColor(fact.getTier()));
			case BEST_MONTH:
				return new Highlight("Most profitable month", MONTH.format(fact.getDay()), UiFormat.gp(n), UiFormat.profitColor(n));
			case BEST_TRIP_RATE:
				return new Highlight("Highest GP/hr on a trip", name + ", " + day(fact.getAt()), UiFormat.gp(n) + "/hr",
					UiFormat.profitColor(n));
			case WORST_TRIP:
				return new Highlight("Biggest loss on a trip", name + ", " + day(fact.getAt()), UiFormat.gp(n), UiFormat.LOSS);
			case CHEAPEST_BOSS:
				return new Highlight("Lowest cost per " + fact.getWords().getUnit() + " · supplies and fees", name,
					UiFormat.gp(n) + " a " + fact.getWords().getUnit(), Color.WHITE);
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
			case BUSIEST_HOUR:
				return new Highlight("Busiest hour of the day" + countedIn(card), hour(fact.getHour()) + " to " + hour((fact.getHour() + 1) % 24),
					counted(card, n), Color.WHITE);
			case LONGEST_DAY:
				return new Highlight("Most time fighting in a day", WEEKDAY.format(fact.getDay()), hours(n), Color.WHITE);
			case RICHEST_BOSS:
				return new Highlight("Most loot per " + fact.getWords().getUnit(), name, UiFormat.gp(n) + " a " + fact.getWords().getUnit(),
					UiFormat.profitColor(n));
			default:
				return null;
		}
	}

	/**
	 * "9 pm", "12 am".
	 */
	static String hour(int hour)
	{
		return (hour % 12 == 0 ? 12 : hour % 12) + (hour < 12 ? " am" : " pm");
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

	private static int dropsHeight(int drops)
	{
		return 24 + ((drops + DROPS_PER_ROW - 1) / DROPS_PER_ROW) * DROP_ROW;
	}

	private void drawDrops(Graphics2D g, Wrapped card, IntFunction<Image> icons, int y)
	{
		List<Wrapped.Drop> drops = new ArrayList<>(card.getUniques());
		drops.addAll(card.getPets());
		card(g, y, dropsHeight(drops.size()));
		String title = (card.uniqueCount() > 0 ? "Uniques " + card.uniqueCount() : "")
			+ (card.uniqueCount() > 0 && card.petCount() > 0 ? " · " : "") + (card.petCount() > 0 ? "Pets " + card.petCount() : "");
		CardPaint.text(g, bold, TEXT, title, LEFT, y + 17);
		for (int i = 0; i < drops.size(); i++)
		{
			Wrapped.Drop drop = drops.get(i);
			int x = LEFT + (i % DROPS_PER_ROW) * DROP_CELL;
			int rowY = y + 22 + (i / DROPS_PER_ROW) * DROP_ROW;
			CardPaint.icon(g, icons.apply(drop.getItemId()), x, rowY, 27, 24);
			if (drop.getCount() > 1)
			{
				CardPaint.text(g, small, UiFormat.UNIQUE_BORDER, "x" + drop.getCount(), x + 28, rowY + 18);
			}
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
	 * "123h 20m", or "45m" under an hour.
	 */
	static String hours(long ms)
	{
		long minutes = Math.max(0, ms / 60_000);
		return minutes >= 60 ? String.format(Locale.ROOT, "%,dh %02dm", minutes / 60, minutes % 60) : minutes + "m";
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
