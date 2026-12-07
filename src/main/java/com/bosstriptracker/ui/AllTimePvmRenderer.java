package com.bosstriptracker.ui;

import com.bosstriptracker.view.AllTimePvm;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.IntFunction;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * Draws an {@link AllTimePvm} card in the side panel's style, laid out 300 wide and drawn at twice the size (600 px)
 * like the Wrapped card. Sections with nothing to say are left out.
 */
final class AllTimePvmRenderer
{
	static final int SCALE = 2;
	static final int WIDTH = 300;
	private static final int PAD = 8;
	private static final int GAP = 6;
	private static final int INNER = 8;
	private static final int LEFT = PAD + INNER;
	private static final int RIGHT = WIDTH - PAD - INNER;
	private static final int BOSS_ROW = 30;
	private static final int KILL_ROW = 16;
	private static final int PET_CELL = 34;
	private static final int PET_ROW = 26;
	private static final int PETS_PER_ROW = (RIGHT - LEFT) / PET_CELL;

	private static final Color BACKGROUND = ColorScheme.DARK_GRAY_COLOR;
	private static final Color CARD = ColorScheme.DARKER_GRAY_COLOR;
	private static final Color TEXT = ColorScheme.LIGHT_GRAY_COLOR;
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

	private final Font regular = FontManager.getRunescapeFont();
	private final Font bold = FontManager.getRunescapeBoldFont();
	private final Font small = FontManager.getRunescapeSmallFont();
	private final ZoneId zone;
	/**
	 * Texts cut short to fit in the last render; a card that fits has none.
	 */
	private int truncations;

	AllTimePvmRenderer(ZoneId zone)
	{
		this.zone = zone;
	}

	int getTruncations()
	{
		return truncations;
	}

	/**
	 * @param icons item id to its icon; may return null for an icon that isn't available
	 */
	BufferedImage render(AllTimePvm card, IntFunction<Image> icons)
	{
		truncations = 0;
		int height = PAD + 44 + GAP + 62 + GAP
			+ (card.getTopLoot().isEmpty() ? 0 : 24 + card.getTopLoot().size() * BOSS_ROW + GAP)
			+ (card.getMostKilled().isEmpty() ? 0 : 24 + card.getMostKilled().size() * KILL_ROW + 4 + GAP)
			+ (card.getBiggestDrops().isEmpty() ? 0 : 24 + card.getBiggestDrops().size() * BOSS_ROW + GAP)
			+ (card.getPets().isEmpty() ? 0 : petsHeight(card.getPets().size()) + GAP)
			+ 24 + 12 + PAD;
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
			if (!card.getTopLoot().isEmpty())
			{
				y = drawTopLoot(g, card, icons, y) + GAP;
			}
			if (!card.getMostKilled().isEmpty())
			{
				y = drawMostKilled(g, card, y) + GAP;
			}
			if (!card.getBiggestDrops().isEmpty())
			{
				y = drawDrops(g, card, icons, y) + GAP;
			}
			if (!card.getPets().isEmpty())
			{
				y = drawPets(g, card, icons, y) + GAP;
			}
			// What the card is made from, so nobody reads the loot as profit
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, "From RuneLite's Loot Tracker and Chat Commands.", PAD + 2, y + 9);
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, "Loot at today's prices, before supplies and other costs.", PAD + 2, y + 20);
			y += 24;
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, "Boss Trip Tracker for RuneLite", PAD + 2, y + 10);
			CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, date(card.getCreatedAt()), WIDTH - PAD - 2, y + 10);
		}
		finally
		{
			g.dispose();
		}
		return image;
	}

	private int drawHeader(Graphics2D g, AllTimePvm card, IntFunction<Image> icons, int y)
	{
		card(g, y, 44);
		g.setColor(ColorScheme.BRAND_ORANGE);
		g.fillRect(PAD, y, 2, 44);
		int x = LEFT;
		int icon = headerIcon(card);
		if (icon > 0)
		{
			CardPaint.icon(g, icons.apply(icon), LEFT, y + 6, 36, 32);
			x += 42;
		}
		CardPaint.text(g, bold, Color.WHITE, fit(g, bold, AllTimePvm.TITLE, RIGHT - x), x, y + 19);
		String since = card.getSince() == null ? "" : "Loot since " + date(card.getSince());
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

	/**
	 * The icon of the boss killed most that has one; 0 for none.
	 */
	static int headerIcon(AllTimePvm card)
	{
		for (List<AllTimePvm.Boss> bosses : List.of(card.getMostKilled(), card.getTopLoot()))
		{
			for (AllTimePvm.Boss boss : bosses)
			{
				if (boss.getIconItemId() > 0)
				{
					return boss.getIconItemId();
				}
			}
		}
		return 0;
	}

	private int drawTotals(Graphics2D g, AllTimePvm card, int y)
	{
		card(g, y, 62);
		CardPaint.text(g, regular, UiFormat.MUTED_TEXT, "Boss kills:", LEFT, y + 17);
		CardPaint.text(g, bold, Color.WHITE, number(card.getKills()), LEFT + CardPaint.width(g, regular, "Boss kills:") + 4, y + 17);
		CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, number(card.getBosses()) + (card.getBosses() == 1 ? " boss" : " bosses"),
			RIGHT, y + 16);

		String[] captions = {"Loot", "Kills with loot", "Pets"};
		String[] values = {UiFormat.gp(card.getLoot()), number(card.getLootKills()), number(card.getPets().size())};
		int cell = (RIGHT - LEFT) / captions.length;
		for (int i = 0; i < captions.length; i++)
		{
			int x = LEFT + i * cell;
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, captions[i], x, y + 36);
			CardPaint.text(g, bold, i == 0 ? UiFormat.profitColor(card.getLoot()) : TEXT, fit(g, bold, values[i], cell - 2), x, y + 52);
		}
		return y + 62;
	}

	private int drawTopLoot(Graphics2D g, AllTimePvm card, IntFunction<Image> icons, int y)
	{
		int h = 24 + card.getTopLoot().size() * BOSS_ROW;
		card(g, y, h);
		CardPaint.text(g, bold, TEXT, "Top bosses by loot", LEFT, y + 17);
		int row = y + 22;
		for (AllTimePvm.Boss boss : card.getTopLoot())
		{
			if (boss.getIconItemId() > 0)
			{
				CardPaint.icon(g, icons.apply(boss.getIconItemId()), LEFT, row + 3, 25, 22);
			}
			int x = LEFT + 30;
			String loot = UiFormat.gp(boss.getLoot());
			int lootWidth = CardPaint.width(g, bold, loot) + 6;
			CardPaint.text(g, regular, Color.WHITE, fit(g, regular, boss.getName(), RIGHT - x - lootWidth), x, row + 13);
			CardPaint.textRight(g, bold, UiFormat.profitColor(boss.getLoot()), loot, RIGHT, row + 13);
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, fit(g, small, detail(boss), RIGHT - x), x, row + 26);
			row += BOSS_ROW;
		}
		return y + h;
	}

	/**
	 * "4,342 kills · loot from 35 · 10K a kill": the loot is said to be from fewer kills when it is.
	 */
	static String detail(AllTimePvm.Boss boss)
	{
		String kills = number(boss.kills()) + (boss.kills() == 1 ? " kill" : " kills");
		String from = boss.getLootKills() < boss.kills() ? " · loot from " + number(boss.getLootKills()) : "";
		return kills + from + " · " + UiFormat.gp(boss.lootPerKill()) + " a kill";
	}

	private int drawMostKilled(Graphics2D g, AllTimePvm card, int y)
	{
		int h = 24 + card.getMostKilled().size() * KILL_ROW + 4;
		card(g, y, h);
		CardPaint.text(g, bold, TEXT, "Most killed", LEFT, y + 17);
		int row = y + 22;
		for (AllTimePvm.Boss boss : card.getMostKilled())
		{
			String kills = number(boss.kills());
			int killsWidth = CardPaint.width(g, bold, kills) + 6;
			String best = boss.getPersonalBest() == null ? "" : "PB " + time(boss.getPersonalBest());
			int bestWidth = best.isEmpty() ? 0 : CardPaint.width(g, small, best) + 6;
			String name = fit(g, regular, boss.getName(), RIGHT - LEFT - killsWidth - bestWidth);
			CardPaint.text(g, regular, Color.WHITE, name, LEFT, row + 13);
			if (!best.isEmpty())
			{
				CardPaint.text(g, small, UiFormat.MUTED_TEXT, best, LEFT + CardPaint.width(g, regular, name) + 6, row + 13);
			}
			CardPaint.textRight(g, bold, TEXT, kills, RIGHT, row + 13);
			row += KILL_ROW;
		}
		return y + h;
	}

	private int drawDrops(Graphics2D g, AllTimePvm card, IntFunction<Image> icons, int y)
	{
		int h = 24 + card.getBiggestDrops().size() * BOSS_ROW;
		card(g, y, h);
		CardPaint.text(g, bold, TEXT, "Biggest drops", LEFT, y + 17);
		int row = y + 22;
		for (AllTimePvm.DropLine drop : card.getBiggestDrops())
		{
			CardPaint.icon(g, icons.apply(drop.getItemId()), LEFT, row + 3, 25, 22);
			int x = LEFT + 30;
			String price = UiFormat.gp(drop.getPriceEach());
			int priceWidth = CardPaint.width(g, bold, price) + 6;
			String count = drop.getCount() > 1 ? " x" + number(drop.getCount()) : "";
			int countWidth = count.isEmpty() ? 0 : CardPaint.width(g, regular, count);
			String name = fit(g, regular, drop.getItemName() == null ? "Item" : drop.getItemName(), RIGHT - x - priceWidth - countWidth);
			CardPaint.text(g, regular, Color.WHITE, name, x, row + 13);
			if (!count.isEmpty())
			{
				CardPaint.text(g, regular, UiFormat.UNIQUE_BORDER, count, x + CardPaint.width(g, regular, name), row + 13);
			}
			CardPaint.textRight(g, bold, UiFormat.profitColor(drop.getPriceEach()), price, RIGHT, row + 13);
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, fit(g, small, drop.getBossName() + (drop.getCount() > 1 ? " · each" : ""), RIGHT - x),
				x, row + 26);
			row += BOSS_ROW;
		}
		return y + h;
	}

	private static int petsHeight(int pets)
	{
		return 24 + ((pets + PETS_PER_ROW - 1) / PETS_PER_ROW) * PET_ROW;
	}

	private int drawPets(Graphics2D g, AllTimePvm card, IntFunction<Image> icons, int y)
	{
		int h = petsHeight(card.getPets().size());
		card(g, y, h);
		CardPaint.text(g, bold, TEXT, "Pets " + number(card.getPets().size()), LEFT, y + 17);
		for (int i = 0; i < card.getPets().size(); i++)
		{
			int x = LEFT + (i % PETS_PER_ROW) * PET_CELL;
			int rowY = y + 22 + (i / PETS_PER_ROW) * PET_ROW;
			CardPaint.icon(g, icons.apply(card.getPets().get(i)), x, rowY, 27, 24);
		}
		return y + h;
	}

	private String date(long at)
	{
		return DATE.format(Instant.ofEpochMilli(at).atZone(zone));
	}

	private static String number(long n)
	{
		return String.format(Locale.ROOT, "%,d", n);
	}

	/**
	 * "1:19" from 79.2 seconds, "1:02:03" past an hour.
	 */
	static String time(double seconds)
	{
		long whole = Math.max(0, (long) Math.floor(seconds));
		long hours = whole / 3_600;
		long minutes = whole % 3_600 / 60;
		return hours > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, whole % 60)
			: String.format(Locale.ROOT, "%d:%02d", minutes, whole % 60);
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
