package com.bosstriptracker.ui;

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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntFunction;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * Draws a {@link Wrapped} card in the side panel's style, laid out 300 wide and drawn at twice the size (600 px) so
 * the pixel fonts stay sharp on a phone. Sections with nothing to say are left out.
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
	private static final int TOTALS = 78;
	/**
	 * The lines under the totals when RuneLite's records add loot.
	 */
	private static final int RECORDS = 50;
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
	 * @param icons item id to its icon; may return null for an icon that isn't available
	 */
	BufferedImage render(Wrapped card, IntFunction<Image> icons)
	{
		truncations = 0;
		BufferedImage measure = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
		Graphics2D measuring = measure.createGraphics();
		List<Highlight> highlights;
		try
		{
			highlights = highlights(measuring, card);
		}
		finally
		{
			measuring.dispose();
		}
		int drops = card.getUniques().size() + card.getPets().size();
		int height = PAD + 44 + GAP + totalsHeight(card) + GAP
			+ (card.getLootByBoss().isEmpty() ? 0 : 24 + card.getLootByBoss().size() * BOSS_ROW + GAP)
			+ (card.getTopBosses().isEmpty() ? 0 : 24 + card.getTopBosses().size() * BOSS_ROW + GAP)
			+ (highlights.isEmpty() ? 0 : 22 + highlights.size() * HIGHLIGHT_ROW + GAP)
			+ (drops == 0 ? 0 : dropsHeight(drops) + GAP)
			+ 12 + PAD;
		BufferedImage image = new BufferedImage(WIDTH * SCALE, height * SCALE, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
			g.scale(SCALE, SCALE);
			g.setColor(BACKGROUND);
			g.fillRect(0, 0, WIDTH, height);

			int y = PAD;
			y = drawHeader(g, card, icons, y) + GAP;
			y = drawTotals(g, card, y) + GAP;
			if (!card.getLootByBoss().isEmpty())
			{
				y = drawLoot(g, card, icons, y) + GAP;
			}
			if (!card.getTopBosses().isEmpty())
			{
				y = drawBosses(g, card, icons, y) + GAP;
			}
			if (!highlights.isEmpty())
			{
				y = drawHighlights(g, highlights, y) + GAP;
			}
			if (drops > 0)
			{
				y = drawDrops(g, card, icons, y) + GAP;
			}
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, "Boss Trip Tracker for RuneLite", PAD + 2, y + 10);
			CardPaint.textRight(g, small, UiFormat.MUTED_TEXT,
				CARD_DATE.format(Instant.ofEpochMilli(card.getCreatedAt()).atZone(zone)), WIDTH - PAD - 2, y + 10);
		}
		finally
		{
			g.dispose();
		}
		return image;
	}

	private int drawHeader(Graphics2D g, Wrapped card, IntFunction<Image> icons, int y)
	{
		card(g, y, 44);
		g.setColor(ColorScheme.BRAND_ORANGE);
		g.fillRect(PAD, y, 2, 44);
		int x = LEFT;
		if (!card.getTopBosses().isEmpty())
		{
			CardPaint.icon(g, icons.apply(card.getTopBosses().get(0).getIconItemId()), LEFT, y + 6, 36, 32);
			x += 42;
		}
		CardPaint.text(g, bold, Color.WHITE, fit(g, bold, card.getTitle(), RIGHT - x), x, y + 19);
		// When tracking began inside the period, the card covers less than all of it
		String since = card.getTrackedSince() == null ? ""
			: "Tracked since " + DAY.format(Instant.ofEpochMilli(card.getTrackedSince()).atZone(zone));
		int sinceWidth = since.isEmpty() ? 0 : CardPaint.width(g, small, since) + 6;
		String name = card.getPlayerName() != null ? card.getPlayerName() : "Boss Trip Tracker";
		CardPaint.text(g, regular, card.getPlayerName() != null ? TEXT : UiFormat.MUTED_TEXT,
			fit(g, regular, name, RIGHT - x - sinceWidth), x, y + 36);
		if (!since.isEmpty())
		{
			CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, since, RIGHT, y + 35);
		}
		return y + 44;
	}

	private static int totalsHeight(Wrapped card)
	{
		return TOTALS + (card.hasRecords() ? RECORDS : 0);
	}

	private int drawTotals(Graphics2D g, Wrapped card, int y)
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
			return y + TOTALS;
		}
		// The four figures above are the tracked trips'; RuneLite's Loot Tracker has more of the period's loot
		int top = y + TOTALS;
		g.setColor(BACKGROUND);
		g.fillRect(LEFT, top, RIGHT - LEFT, 1);
		CardPaint.text(g, regular, UiFormat.MUTED_TEXT, "All loot:", LEFT, top + 17);
		CardPaint.text(g, bold, UiFormat.profitColor(card.allLoot()), UiFormat.gp(card.allLoot()),
			LEFT + CardPaint.width(g, regular, "All loot:") + 4, top + 17);
		// As the busiest day: the bosses' own word when they share one
		String unit = card.getUnits().size() <= 1 && !card.getUnits().containsKey("raids") && !card.getUnits().containsKey("delves")
			? "kills" : "done";
		CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, String.format(Locale.ROOT, "%,d %s", card.allKills(), unit), RIGHT, top + 16);
		String[] note = recordsNote(card);
		CardPaint.text(g, small, UiFormat.MUTED_TEXT, fit(g, small, note[0], RIGHT - LEFT), LEFT, top + 31);
		CardPaint.text(g, small, UiFormat.MUTED_TEXT, fit(g, small, note[1], RIGHT - LEFT), LEFT, top + 42);
		return top + RECORDS;
	}

	/**
	 * Two lines saying where the loot beyond the tracked trips comes from.
	 */
	static String[] recordsNote(Wrapped card)
	{
		return new String[]{
			String.format(Locale.ROOT, "%s of it from %,d %s outside tracked trips,", UiFormat.gp(card.getRecordLoot()),
				card.getRecordKills(), card.getRecordKills() == 1 ? "kill" : "kills"),
			"from RuneLite's Loot Tracker at today's prices."};
	}

	private int drawLoot(Graphics2D g, Wrapped card, IntFunction<Image> icons, int y)
	{
		int h = 24 + card.getLootByBoss().size() * BOSS_ROW;
		card(g, y, h);
		CardPaint.text(g, bold, TEXT, "Loot by boss", LEFT, y + 17);
		int row = y + 22;
		for (Wrapped.LootLine boss : card.getLootByBoss())
		{
			CardPaint.icon(g, icons.apply(boss.getIconItemId()), LEFT, row + 3, 25, 22);
			int x = LEFT + 30;
			String loot = UiFormat.gp(boss.getLoot());
			int lootWidth = CardPaint.width(g, bold, loot) + 6;
			CardPaint.text(g, regular, Color.WHITE, fit(g, regular, boss.getName(), RIGHT - x - lootWidth), x, row + 13);
			CardPaint.textRight(g, bold, UiFormat.profitColor(boss.getLoot()), loot, RIGHT, row + 13);
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, fit(g, small, lootDetail(boss), RIGHT - x), x, row + 26);
			row += BOSS_ROW;
		}
		return y + h;
	}

	/**
	 * "1,060 kills · 292 on tracked trips", "57 kills · not tracked", or just the count when every one was tracked.
	 */
	static String lootDetail(Wrapped.LootLine boss)
	{
		String count = boss.getWords().count(boss.getKills());
		if (boss.getTrackedKills() >= boss.getKills())
		{
			return count;
		}
		return count + " · " + (boss.getTrackedKills() == 0 ? "not tracked"
			: String.format(Locale.ROOT, "%,d on tracked trips", boss.getTrackedKills()));
	}

	private int drawBosses(Graphics2D g, Wrapped card, IntFunction<Image> icons, int y)
	{
		int h = 24 + card.getTopBosses().size() * BOSS_ROW;
		card(g, y, h);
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
		return y + h;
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
			lines.put(WrappedSection.BEST_BOSS, new Highlight("Best boss", card.getBestBoss().getName(),
				UiFormat.gp(card.getBestBoss().gpPerHour()) + "/hr", UiFormat.profitColor(card.getBestBoss().gpPerHour())));
		}
		if (card.getBestTrip() != null)
		{
			lines.put(WrappedSection.BEST_TRIP, new Highlight("Best trip",
				card.getBestTrip().getBossName() + ", " + day(card.getBestTrip().getStartedAt()),
				UiFormat.gp(card.getBestTrip().getNet()), UiFormat.profitColor(card.getBestTrip().getNet())));
		}
		if (card.getBiggestDrop() != null)
		{
			Wrapped.DropLine drop = card.getBiggestDrop();
			// The boss goes in the caption when the item is named: the two don't fit on one line
			lines.put(WrappedSection.BIGGEST_DROP, new Highlight(
				drop.getItemName() == null ? "Biggest drop" : "Biggest drop · " + drop.getBossName(),
				drop.getItemName() == null ? drop.getBossName() : drop.getItemName(),
				UiFormat.gp(drop.getValue()), UiFormat.profitColor(drop.getValue())));
		}
		if (card.getMostDeaths() != null)
		{
			lines.put(WrappedSection.MOST_DEATHS, new Highlight("Most deaths", card.getMostDeaths().getBossName(),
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
			lines.put(WrappedSection.BUSIEST_DAY, new Highlight("Busiest day", WEEKDAY.format(card.getBusiestDay().getDay()),
				String.format(Locale.ROOT, "%,d %s", card.getBusiestDay().getKills(), doneWord(card)), Color.WHITE));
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
	 * "kills" when every boss on the card counts in kills, else "done" (kills, raids and delves together).
	 */
	private static String doneWord(Wrapped card)
	{
		return card.getUnits().size() == 1 ? card.getUnits().keySet().iterator().next() : "done";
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
				return new Highlight("Longest deathless run", name, fact.getWords().count(n), Color.WHITE);
			case BEST_DAY:
				return new Highlight("Best day", WEEKDAY.format(fact.getDay()), UiFormat.gp(n), UiFormat.profitColor(n));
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
				return new Highlight(String.format(Locale.ROOT, "Luck on tracked kills · %.1f uniques expected", fact.getChance()),
					String.format(Locale.ROOT, "%,d %s", n, n == 1 ? "unique" : "uniques"), fact.getTier().getLabel(),
					UiFormat.tierColor(fact.getTier()));
			case BEST_MONTH:
				return new Highlight("Best month", MONTH.format(fact.getDay()), UiFormat.gp(n), UiFormat.profitColor(n));
			case BEST_TRIP_RATE:
				return new Highlight("Best trip by GP/hr", name + ", " + day(fact.getAt()), UiFormat.gp(n) + "/hr",
					UiFormat.profitColor(n));
			case WORST_TRIP:
				return new Highlight("Worst trip", name + ", " + day(fact.getAt()), UiFormat.gp(n), UiFormat.LOSS);
			case CHEAPEST_BOSS:
				return new Highlight("Cheapest boss · supplies and other costs", name,
					UiFormat.gp(n) + " a " + fact.getWords().getUnit(), Color.WHITE);
			case BIGGEST_TRIP:
				return new Highlight("Most in one trip · " + day(fact.getAt()), name, fact.getWords().count(n), Color.WHITE);
			case SUPPLY_BILL:
				return new Highlight("Biggest supply bill", name, UiFormat.gp(-n), UiFormat.LOSS);
			case CHARGES_USED:
				return new Highlight("Most charges used", name, String.format(Locale.ROOT, "%,d %s", n, n == 1 ? "charge" : "charges"),
					Color.WHITE);
			case FAVOURITE_WEAPON:
				return new Highlight("Favourite weapon", name,
					String.format(Locale.ROOT, "%d%% of hits", Math.round(fact.getChance() * 100)), Color.WHITE);
			case BUSIEST_HOUR:
				return new Highlight("Busiest hour of the day", hour(fact.getHour()) + " to " + hour((fact.getHour() + 1) % 24),
					String.format(Locale.ROOT, "%,d %s", n, doneWord(card)), Color.WHITE);
			case LONGEST_DAY:
				return new Highlight("Longest day", WEEKDAY.format(fact.getDay()), hours(n), Color.WHITE);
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

	private int drawHighlights(Graphics2D g, List<Highlight> lines, int y)
	{
		int h = 22 + lines.size() * HIGHLIGHT_ROW;
		card(g, y, h);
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
		return y + h;
	}

	private static int dropsHeight(int drops)
	{
		return 24 + ((drops + DROPS_PER_ROW - 1) / DROPS_PER_ROW) * DROP_ROW;
	}

	private int drawDrops(Graphics2D g, Wrapped card, IntFunction<Image> icons, int y)
	{
		List<Wrapped.Drop> drops = new ArrayList<>(card.getUniques());
		drops.addAll(card.getPets());
		int h = dropsHeight(drops.size());
		card(g, y, h);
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
		return y + h;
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
