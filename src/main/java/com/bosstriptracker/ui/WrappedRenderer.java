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
	private static final int TOTALS = 44;
	/**
	 * The line under the totals when RuneLite's records add loot.
	 */
	private static final int RECORDS = 24;
	private static final int NOTE_LINE = 11;
	/**
	 * Marks a figure that the footnote explains.
	 */
	private static final String NOTED = "*";
	private static final String RECORDS_NOTE = NOTED + " Includes loot RuneLite's Loot Tracker recorded outside this plugin's tracked trips,"
		+ " at today's prices. Time, costs, net profit and deaths cover tracked trips only.";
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
	private static final String TITLE_END = "Wrapped";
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
		ids.add(card.getIconItemId());
		for (Wrapped.BossLine boss : card.getTopBosses())
		{
			ids.add(boss.getIconItemId());
		}
		for (Wrapped.LootLine boss : card.getLootByBoss())
		{
			ids.add(boss.getIconItemId());
		}
		for (Wrapped.Drop drop : listedUniques(card))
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
			if (!card.getUniques().isEmpty() || !card.getPets().isEmpty())
			{
				blocks.add(new Block(dropsHeight(card), (g, y) -> drawDrops(g, card, icons, y)));
			}
			int[] heights = blocks.stream().mapToInt(block -> block.height).toArray();
			CardColumns layout = shape == CardShape.TALL ? CardColumns.tall(heights, GAP)
				: CardColumns.wide(heights, GAP, WIDTH - PAD, PAD,
					columns -> around(notes(measuring, card, width(columns)).size(), columns));
			int width = width(layout.getColumns());
			List<String> notes = notes(measuring, card, width);
			return draw(card, icons, blocks, layout, width, layout.getHeight() + around(notes.size(), layout.getColumns()), notes);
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
	private static int around(int noteLines, int columns)
	{
		return PAD + CardHeader.height(columns) + GAP + GAP + noteLines * NOTE_LINE + (noteLines > 0 ? 3 : 0) + CardPaint.BRAND_LINE + PAD;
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

			truncations += header.draw(g, header(card, icons), PAD, width, layout.getColumns());
			int top = PAD + CardHeader.height(layout.getColumns()) + GAP;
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
	 * The header: the boss fought longest, the period and the player, and the tracked trips' time, kills and count.
	 */
	private CardHeader.Content header(Wrapped card, IntFunction<Image> icons)
	{
		CardHeader.Content content = new CardHeader.Content();
		content.picture = card.getIconItemId() > 0 ? icons.apply(card.getIconItemId()) : null;
		boolean wrapped = card.getTitle().endsWith(" " + TITLE_END);
		content.title = wrapped ? card.getTitle().substring(0, card.getTitle().length() - TITLE_END.length() - 1) : card.getTitle();
		content.titleShort = shortPeriod(content.title);
		content.titleEnd = wrapped ? TITLE_END : "";
		content.name = card.getPlayerName() != null ? card.getPlayerName() : CardPaint.BRAND;
		content.named = card.getPlayerName() != null;
		// When tracking began inside the period, the card covers less than all of it
		content.note = card.getTrackedSince() == null ? ""
			: "Tracked since " + DAY.format(Instant.ofEpochMilli(card.getTrackedSince()).atZone(zone));
		// Kills, raids and delves are one count here: each boss's own word is on its own line
		content.captions = new String[]{"Time fighting", "Kills", "Trips"};
		content.values = new String[]{hours(card.getActiveMs()), String.format(Locale.ROOT, "%,d", card.trackedKills()),
			String.format(Locale.ROOT, "%,d", card.getTrips())};
		return content;
	}

	/**
	 * "Dec 2026" from "December 2026"; null for a period that isn't a month or is short already.
	 */
	static String shortPeriod(String period)
	{
		String[] words = period.split(" ");
		if (words.length != 2 || words[0].length() <= 3)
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
		return words[0].substring(0, 3) + " " + words[1];
	}

	private static int totalsHeight(Wrapped card)
	{
		return TOTALS + (card.hasRecords() ? RECORDS : 0);
	}

	private void drawTotals(Graphics2D g, Wrapped card, int y)
	{
		card(g, y, totalsHeight(card));
		String[] captions = {"Loot", "Costs", "Net profit", "Deaths"};
		String[] values = {UiFormat.gp(card.getLoot()), UiFormat.gp(card.getCosts()), UiFormat.gp(card.getNet()),
			String.format(Locale.ROOT, "%,d", card.getDeaths())};
		int cell = (RIGHT - LEFT) / captions.length;
		for (int i = 0; i < captions.length; i++)
		{
			int x = LEFT + i * cell;
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, captions[i], x, y + 16);
			CardPaint.text(g, bold, i == 2 ? UiFormat.profitColor(card.getNet()) : TEXT, fit(g, bold, values[i], cell - 2), x, y + 33);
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
		int figure = CardPaint.width(g, regular, caption) + 4 + CardPaint.width(g, bold, UiFormat.gp(card.allLoot())) + 6;
		CardPaint.textRight(g, small, UiFormat.MUTED_TEXT,
			fit(g, small, String.format(Locale.ROOT, "%,d kills", card.allKills()), RIGHT - LEFT - figure), RIGHT, top + 16);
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
		List<Highlight> listed = new ArrayList<>(lines.values());
		return listed.size() <= Wrapped.MAX_HIGHLIGHTS ? listed : new ArrayList<>(listed.subList(0, Wrapped.MAX_HIGHLIGHTS));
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
				return new Highlight(String.format(Locale.ROOT, "Luck on uniques · %.1f expected", fact.getChance()),
					String.format(Locale.ROOT, "%,d %s", n, n == 1 ? "unique" : "uniques"), fact.getTier().getLabel(),
					UiFormat.tierColor(fact.getTier()));
			case BEST_MONTH:
				// On a month card it is the month's most profitable day
				return fact.getDetail() != null
					? new Highlight("Most profitable day", WEEKDAY.format(fact.getDay()), UiFormat.gp(n), UiFormat.profitColor(n))
					: new Highlight("Most profitable month", MONTH.format(fact.getDay()), UiFormat.gp(n), UiFormat.profitColor(n));
			case BEST_TRIP_RATE:
				return new Highlight("Highest GP/hr on a trip", name + ", " + day(fact.getAt()), UiFormat.gp(n) + "/hr",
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
			default:
				return null;
		}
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
	 * The uniques named on the card, those worth most first.
	 */
	private static List<Wrapped.Drop> listedUniques(Wrapped card)
	{
		return card.getUniques().subList(0, Math.min(Wrapped.TOP_UNIQUES, card.getUniques().size()));
	}

	private static int dropsHeight(Wrapped card)
	{
		int more = card.getUniques().size() > Wrapped.TOP_UNIQUES ? 14 : 0;
		int pets = card.getPets().isEmpty() ? 0 : ((card.getPets().size() + PETS_PER_ROW - 1) / PETS_PER_ROW) * PET_ROW + 2;
		return 24 + listedUniques(card).size() * BOSS_ROW + more + pets;
	}

	private void drawDrops(Graphics2D g, Wrapped card, IntFunction<Image> icons, int y)
	{
		card(g, y, dropsHeight(card));
		String title = (card.uniqueCount() > 0 ? "Uniques " + card.uniqueCount() : "")
			+ (card.uniqueCount() > 0 && card.petCount() > 0 ? " · " : "") + (card.petCount() > 0 ? "Pets " + card.petCount() : "");
		CardPaint.text(g, bold, TEXT, title, LEFT, y + 17);
		if (card.uniqueValue() > 0)
		{
			CardPaint.textRight(g, bold, UiFormat.profitColor(card.uniqueValue()), UiFormat.gp(card.uniqueValue()), RIGHT, y + 17);
		}
		int row = y + 22;
		for (Wrapped.Drop drop : listedUniques(card))
		{
			CardPaint.icon(g, icons.apply(drop.getItemId()), LEFT, row + 3, 25, 22);
			int x = LEFT + 30;
			String value = drop.getValue() > 0 ? UiFormat.gp(drop.getValue()) : "";
			int valueWidth = value.isEmpty() ? 0 : CardPaint.width(g, bold, value) + 6;
			String count = drop.getCount() > 1 ? " x" + drop.getCount() : "";
			int countWidth = count.isEmpty() ? 0 : CardPaint.width(g, regular, count);
			String name = fit(g, regular, drop.getItemName() == null ? "Unique" : drop.getItemName(), RIGHT - x - valueWidth - countWidth);
			CardPaint.text(g, regular, Color.WHITE, name, x, row + 13);
			if (!count.isEmpty())
			{
				CardPaint.text(g, regular, UiFormat.UNIQUE_BORDER, count, x + CardPaint.width(g, regular, name), row + 13);
			}
			CardPaint.textRight(g, bold, UiFormat.profitColor(drop.getValue()), value, RIGHT, row + 13);
			if (drop.getBossName() != null)
			{
				CardPaint.text(g, small, UiFormat.MUTED_TEXT, fit(g, small, drop.getBossName(), RIGHT - x), x, row + 26);
			}
			row += BOSS_ROW;
		}
		if (card.getUniques().size() > Wrapped.TOP_UNIQUES)
		{
			int more = card.getUniques().size() - Wrapped.TOP_UNIQUES;
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, "and " + more + " more " + (more == 1 ? "unique" : "uniques"), LEFT, row + 10);
			row += 14;
		}
		for (int i = 0; i < card.getPets().size(); i++)
		{
			Wrapped.Drop pet = card.getPets().get(i);
			int x = LEFT + (i % PETS_PER_ROW) * PET_CELL;
			int petY = row + 3 + (i / PETS_PER_ROW) * PET_ROW;
			CardPaint.icon(g, icons.apply(pet.getItemId()), x, petY, 27, 24);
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
