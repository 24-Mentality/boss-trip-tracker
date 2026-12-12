package com.bosstriptracker.ui;

import lombok.*;
import java.awt.*;
import java.awt.image.*;
import java.time.*;
import java.util.*;
import java.util.function.*;
import net.runelite.client.ui.*;

/**
 * Draws a {@link ShareCard} in the side panel's style. It is laid out at sidebar-like sizes and drawn at twice the
 * size, so the pixel fonts stay sharp and readable when Discord shrinks the image; the result is 760 px wide.
 */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class ShareCardRenderer
{
	static final int SCALE = 2;
	static final int WIDTH = 380;

	static final int PAD = 8;
	private static final int GAP = 6;
	static final int INNER = 8;
	private static final Color BACKGROUND = ColorScheme.DARK_GRAY_COLOR;
	private static final Color CARD = ColorScheme.DARKER_GRAY_COLOR;
	private static final Color TEXT = ColorScheme.LIGHT_GRAY_COLOR;
	private static final Color ACCENT = ColorScheme.BRAND_ORANGE;
	/**
	 * Where a section's text starts and ends.
	 */
	private static final int LEFT = PAD + INNER;
	private static final int RIGHT = WIDTH - PAD - INNER;
	private static final int HEADER = 44;
	private static final int STATS = 58;

	private final Font regular = FontManager.getRunescapeFont();
	private final Font bold = FontManager.getRunescapeBoldFont();
	private final Font small = FontManager.getRunescapeSmallFont();
	private final ZoneId zone;

	/**
	 * @param icons    item id to its icon; may return null for an icon that isn't available
	 * @param detailed with the drop chances and recent trips; the compact card has the header, luck and totals
	 */
	BufferedImage render(ShareCard card, IntFunction<Image> icons, boolean detailed)
	{
		int height = PAD + HEADER + GAP + luck(card, detailed) + GAP
			+ (detailed ? chances(card) + GAP : 0) + STATS + GAP + (detailed ? trips(card) + GAP : 0) + CardPaint.BRAND_LINE + PAD;
		BufferedImage image = new BufferedImage(WIDTH * SCALE, height * SCALE, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = CardPaint.canvas(image, SCALE, BACKGROUND);
		try
		{
			int y = PAD;
			y = drawHeader(g, card, icons, y) + GAP;
			y = drawLuck(g, card, icons, y, detailed) + GAP;
			if (detailed)
			{
				y = drawChances(g, card, icons, y) + GAP;
			}
			y = drawStats(g, card, y) + GAP;
			if (detailed)
			{
				y = drawTrips(g, card, y) + GAP;
			}
			drawFooter(g, card, y);
		}
		finally
		{
			g.dispose();
		}
		return image;
	}

	// ---- Sections: each returns the y below it ----

	private int drawHeader(Graphics2D g, ShareCard card, IntFunction<Image> icons, int y)
	{
		int h = HEADER;
		card(g, y, h);
		// Orange strip on the left, like a selected tab
		g.setColor(ACCENT);
		g.fillRect(PAD, y, 2, h);

		CardPaint.icon(g, icons.apply(card.getIconItemId()), PAD + INNER, y + 6, 36, 32);
		int x = LEFT + 42;
		String title = card.getBossName() + (card.getVariant() != null ? " (" + card.getVariant() + ")" : "");
		CardPaint.text(g, bold, Color.WHITE, title, x, y + 19);
		String name = card.getPlayerName() != null ? card.getPlayerName() : "Boss Trip Tracker";
		CardPaint.text(g, regular, card.getPlayerName() != null ? TEXT : UiFormat.MUTED_TEXT, name, x, y + 36);

		// Kill count, then total loot at the right edge
		CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, TOTAL_LOOT, RIGHT, y + 17);
		CardPaint.textRight(g, bold, Color.WHITE, UiFormat.gp(card.getTotalLoot()), RIGHT, y + 35);
		int kcRight = RIGHT - headerColumnWidth(g, TOTAL_LOOT, UiFormat.gp(card.getTotalLoot())) - HEADER_COLUMN_GAP;
		CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, KILL_COUNT, kcRight, y + 17);
		CardPaint.textRight(g, bold, Color.WHITE, killCount(card), kcRight, y + 35);
		return y + h;
	}

	private static final String KILL_COUNT = "KC";
	private static final String TOTAL_LOOT = "All loot";
	private static final int HEADER_COLUMN_GAP = 14;

	private static String killCount(ShareCard card)
	{
		return card.getKillCount() != null ? UiFormat.number(card.getKillCount()) : "-";
	}

	private int headerColumnWidth(Graphics2D g, String label, String value)
	{
		return Math.max(CardPaint.width(g, small, label), CardPaint.width(g, bold, value));
	}

	/**
	 * Unique icons go in fixed-width cells, wrapping onto more rows for bosses with many uniques (the Nightmare).
	 */
	private static final int DROP_CELL = 64;
	private static final int DROP_ROW = 26;
	private static final int DROPS_PER_ROW = (RIGHT - LEFT) / DROP_CELL;

	/**
	 * The detailed card shows each unique's count in its drop chances, so the luck section leaves its icons out.
	 */
	private static int luck(ShareCard card, boolean detailed)
	{
		if (detailed)
		{
			return 82;
		}
		int rows = Math.max(1, (card.getDrops().size() + DROPS_PER_ROW - 1) / DROPS_PER_ROW);
		return 112 + (rows - 1) * DROP_ROW;
	}

	private int drawLuck(Graphics2D g, ShareCard card, IntFunction<Image> icons, int y, boolean detailed)
	{
		int h = luck(card, detailed);
		card(g, y, h);

		CardPaint.text(g, bold, TEXT, "Luck:", LEFT, y + 17);
		if (card.getTier() != null)
		{
			CardPaint.text(g, bold, UiFormat.tierColor(card.getTier()), card.getTier().getLabel(), LEFT + CardPaint.width(g, bold, "Luck:") + 6, y + 17);
		}
		CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, (card.isAllTime() ? "All-time (Loot Tracker)" : "Tracked " + card.getWords().units())
			+ (card.isApproximate() ? " · approx." : ""), RIGHT, y + 16);

		String expected = card.isRatesPending() ? "?"
			: String.format(Locale.ROOT, card.getUniquesExpected() >= 10 ? "%.1f" : "%.2f", card.getUniquesExpected());
		int half = (RIGHT - LEFT) / 2;
		pair(g, "Uniques", card.getUniquesReceived() + " / " + expected, LEFT, y + 36);
		pair(g, "Dry streak", card.getWords().count(card.getDryKills()), LEFT + half, y + 36);
		if (card.isRatesPending())
		{
			// Nothing to compare with until Jagex publishes the table
			pair(g, "Drop rates", "not published yet", LEFT, y + 54);
		}
		else if (card.getDueInKills() > 0)
		{
			pair(g, "Due in", card.getWords().count(card.getDueInKills()), LEFT, y + 54);
		}
		else
		{
			pair(g, "Overdue", "+" + card.getWords().count(-card.getDueInKills()), UiFormat.LOSS, LEFT, y + 54);
		}
		if (!card.isRatesPending())
		{
			pair(g, "Rate", "1/" + UiFormat.oneIn(card.getUniqueRate()), LEFT + half, y + 54);
		}
		pair(g, "Worst dry streak", card.getWords().count(card.getLongestDryStreak()), LEFT, y + 72);
		if (card.getTeamDryStreak() != null)
		{
			// Anyone's purple resets it, unlike the dry streak above
			pair(g, "Team dry streak", card.getWords().count(card.getTeamDryStreak()), LEFT + half, y + 72);
		}
		else if (card.getLastUniqueKc() != null)
		{
			pair(g, "Last unique", "KC " + UiFormat.number(card.getLastUniqueKc()), LEFT + half, y + 72);
		}

		// One icon and count per unique, then the pet (the detailed card has them in its drop chances)
		for (int i = 0; i < card.getDrops().size() && !detailed; i++)
		{
			ShareCard.Drop drop = card.getDrops().get(i);
			int x = LEFT + (i % DROPS_PER_ROW) * DROP_CELL;
			int rowY = y + 82 + (i / DROPS_PER_ROW) * DROP_ROW;
			CardPaint.icon(g, icons.apply(drop.getItemId()), x, rowY, 27, 24);
			String count = "x" + drop.getCount();
			CardPaint.text(g, bold, drop.getCount() > 0 ? UiFormat.UNIQUE_BORDER : UiFormat.MUTED_TEXT, count, x + 29, rowY + 18);
		}
		return y + h;
	}

	/**
	 * One drop chances row: the item, then its Expected bar and count, then its Received bar and count.
	 */
	static final int CHANCE_ROW = 20;
	private static final int CHANCE_BAR = 16;
	private static final int CHANCE_NUMBER = 24;

	static int chances(ShareCard card)
	{
		return 40 + card.getChances().size() * CHANCE_ROW;
	}

	/**
	 * Both of the panel's drop chances tabs side by side: Expected (the chance of at least one by now, and the
	 * drops expected) and Received (ahead of or behind expectation, and the drops received).
	 */
	private int drawChances(Graphics2D g, ShareCard card, IntFunction<Image> icons, int y)
	{
		int h = chances(card);
		card(g, y, h);
		CardPaint.text(g, bold, TEXT, "Drop chances", LEFT, y + 17);
		CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, card.getChancesSource(), RIGHT, y + 16);

		int barsLeft = LEFT + 28;
		int column = (RIGHT - barsLeft - 8) / 2;
		int barWidth = column - CHANCE_NUMBER;
		int receivedLeft = barsLeft + column + 8;
		CardPaint.text(g, small, UiFormat.MUTED_TEXT, "Expected", barsLeft, y + 32);
		CardPaint.text(g, small, UiFormat.MUTED_TEXT, "Received", receivedLeft, y + 32);

		double scale = DropChances.luckScale(card.getChances());
		int rowY = y + 36;
		for (DropChances.Row row : card.getChances())
		{
			if (row.getItemId() == DropChances.ANY)
			{
				CardPaint.text(g, small, Color.YELLOW, "Any", LEFT + 2, rowY + 13);
			}
			else
			{
				CardPaint.icon(g, icons.apply(row.getItemId()), LEFT, rowY, 23, 20);
			}
			int barY = rowY + (CHANCE_ROW - CHANCE_BAR) / 2;
			DropBar.paintExpected(g, small, barsLeft, barY, barWidth, CHANCE_BAR, row.fraction());
			CardPaint.textRight(g, small, TEXT, card.isRatesPending() ? "?" : String.valueOf((int) Math.floor(row.getExpected())),
				barsLeft + column, barY + 12);
			DropBar.paintReceived(g, small, receivedLeft, barY, barWidth, CHANCE_BAR, row.luck(), scale);
			CardPaint.textRight(g, small, TEXT, String.valueOf(row.getReceived()), receivedLeft + column, barY + 12);
			rowY += CHANCE_ROW;
		}
		return y + h;
	}

	private int drawStats(Graphics2D g, ShareCard card, int y)
	{
		int h = STATS;
		card(g, y, h);
		// The totals only cover what the plugin has tracked, so say from where
		CardPaint.text(g, bold, TEXT, "Tracked totals", LEFT, y + 17);
		String since = card.getWords().count(card.getTrackedKills())
			+ (card.getTrackedFromKc() != null ? " since KC " + UiFormat.number(card.getTrackedFromKc()) : "");
		CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, since, RIGHT, y + 16);
		int row = y + 20;
		String[] captions = {"Loot", "Costs", "Net profit", "Net GP/hr"};
		long[] values = {card.getLoot(), card.getCosts(), card.getNet(), card.getGpPerHour()};
		int cell = (RIGHT - LEFT) / captions.length;
		for (int i = 0; i < captions.length; i++)
		{
			int x = LEFT + i * cell;
			Color color = i >= 2 ? UiFormat.profitColor(values[i]) : TEXT;
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, captions[i], x, row + 15);
			CardPaint.text(g, bold, color, UiFormat.gp(values[i]), x, row + 31);
		}
		return y + h;
	}

	private static int trips(ShareCard card)
	{
		return 24 + Math.max(1, card.getRecentTrips().size()) * 16;
	}

	private int drawTrips(Graphics2D g, ShareCard card, int y)
	{
		int h = trips(card);
		card(g, y, h);
		CardPaint.text(g, bold, TEXT, "Recent trips", LEFT, y + 17);
		CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, UiFormat.number(card.getTrips()) + " trips tracked", RIGHT, y + 16);

		int row = y + 36;
		if (card.getRecentTrips().isEmpty())
		{
			CardPaint.text(g, regular, UiFormat.MUTED_TEXT, "No completed trips yet", LEFT, row);
		}
		for (ShareCard.TripLine trip : card.getRecentTrips())
		{
			CardPaint.text(g, regular, TEXT, UiFormat.DATE_TIME.format(Instant.ofEpochMilli(trip.getStartedAt()).atZone(zone)), LEFT, row);
			CardPaint.text(g, regular, TEXT, trip.getDetail() != null ? trip.getDetail()
				: card.getWords().count(trip.getKills()), LEFT + 150, row);
			CardPaint.textRight(g, bold, UiFormat.profitColor(trip.getNet()), UiFormat.gp(trip.getNet()), RIGHT, row);
			row += 16;
		}
		return y + h;
	}

	private void drawFooter(Graphics2D g, ShareCard card, int y)
	{
		CardPaint.brand(g, bold, small, PAD + 2, y + 13);
		CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, UiFormat.DATE.format(Instant.ofEpochMilli(card.getCreatedAt()).atZone(zone)),
			WIDTH - PAD - 2, y + 13);
	}

	// ---- Drawing helpers ----

	private static void card(Graphics2D g, int y, int h)
	{
		g.setColor(CARD);
		g.fillRect(PAD, y, WIDTH - 2 * PAD, h);
	}

	private void pair(Graphics2D g, String label, String value, int x, int baseline)
	{
		pair(g, label, value, Color.WHITE, x, baseline);
	}

	private void pair(Graphics2D g, String label, String value, Color color, int x, int baseline)
	{
		CardPaint.text(g, regular, UiFormat.MUTED_TEXT, label + ":", x, baseline);
		CardPaint.text(g, bold, color, value, x + CardPaint.width(g, regular, label + ":") + 4, baseline);
	}
}
