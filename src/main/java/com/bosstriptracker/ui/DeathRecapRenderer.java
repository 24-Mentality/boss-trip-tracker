package com.bosstriptracker.ui;

import com.bosstriptracker.view.DeathRecapView;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * Draws a death recap as an image to share: the boss, the cost, the graph and the events before the death.
 */
class DeathRecapRenderer
{
	static final int SCALE = 2;
	static final int WIDTH = 300;
	/**
	 * The most events listed; earlier ones are counted in a line above them.
	 */
	static final int MAX_LINES = 18;
	private static final int PAD = 8;
	private static final int INNER = 8;
	private static final int LEFT = PAD + INNER;
	private static final int RIGHT = WIDTH - PAD - INNER;
	private static final int GRAPH_HEIGHT = 80;
	private static final int ROW = 13;
	private static final Color BACKGROUND = ColorScheme.DARK_GRAY_COLOR;
	private static final Color CARD = ColorScheme.DARKER_GRAY_COLOR;
	private static final Color TEXT = ColorScheme.LIGHT_GRAY_COLOR;
	private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);

	private final Font bold = FontManager.getRunescapeBoldFont();
	private final Font small = FontManager.getRunescapeSmallFont();
	private final ZoneId zone;
	/**
	 * Texts cut short to fit in the last render.
	 */
	private int truncations;

	DeathRecapRenderer(ZoneId zone)
	{
		this.zone = zone;
	}

	int getTruncations()
	{
		return truncations;
	}

	BufferedImage render(DeathRecapView recap)
	{
		truncations = 0;
		List<DeathRecapView.Line> lines = recap.getLines();
		int from = Math.max(0, lines.size() - MAX_LINES);
		int shown = lines.size() - from;
		String cost = DeathRecapPanel.costLine(recap);
		int header = 34 + (cost == null ? 0 : ROW);
		int events = 6 + ROW + (from > 0 ? ROW : 0) + Math.max(1, shown) * ROW + 6;
		int height = PAD + header + 6 + GRAPH_HEIGHT + 18 + ROW + 6 + events + 6 + 12 + PAD;
		BufferedImage image = new BufferedImage(WIDTH * SCALE, height * SCALE, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
			g.scale(SCALE, SCALE);
			g.setColor(BACKGROUND);
			g.fillRect(0, 0, WIDTH, height);

			int y = PAD;
			g.setColor(CARD);
			g.fillRect(PAD, y, WIDTH - 2 * PAD, header);
			CardPaint.text(g, bold, UiFormat.LOSS, text(g, bold, "Death recap · " + recap.getBossName(), RIGHT - LEFT), LEFT, y + 15);
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, WHEN.format(Instant.ofEpochMilli(recap.getDiedAt()).atZone(zone)),
				LEFT, y + 28);
			if (cost != null)
			{
				CardPaint.text(g, small, TEXT, text(g, small, cost, RIGHT - LEFT), LEFT, y + 28 + ROW);
			}
			y += header + 6;

			g.setColor(CARD);
			g.fillRect(PAD, y, WIDTH - 2 * PAD, GRAPH_HEIGHT + 18 + ROW);
			RecapGraph.paint(g, recap, LEFT, y + 6, RIGHT - LEFT, GRAPH_HEIGHT - 6);
			int legend = y + GRAPH_HEIGHT + 11;
			CardPaint.text(g, small, RecapGraph.HITPOINTS, "Hitpoints", LEFT, legend);
			int x = LEFT + CardPaint.width(g, small, "Hitpoints ");
			CardPaint.text(g, small, RecapGraph.PRAYER, "Prayer", x, legend);
			CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, recap.getDamage() + " damage in "
				+ String.format(Locale.ROOT, "%.1f", recap.seconds()) + "s", RIGHT, legend);
			String prayers = "Prayers on: " + (recap.getPrayers().isEmpty() ? "none" : String.join(", ", recap.getPrayers()));
			CardPaint.text(g, small, TEXT, text(g, small, prayers, RIGHT - LEFT), LEFT, legend + ROW);
			y += GRAPH_HEIGHT + 18 + ROW + 6;

			g.setColor(CARD);
			g.fillRect(PAD, y, WIDTH - 2 * PAD, events);
			int row = y + 6 + 10;
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, "Before the death", LEFT, row);
			row += ROW;
			if (from > 0)
			{
				CardPaint.text(g, small, UiFormat.MUTED_TEXT, "+" + from + " earlier", LEFT, row);
				row += ROW;
			}
			if (shown == 0)
			{
				CardPaint.text(g, small, UiFormat.MUTED_TEXT, "No hits recorded", LEFT, row);
			}
			int timeWidth = CardPaint.width(g, small, "-00.0s ");
			for (DeathRecapView.Line line : lines.subList(from, lines.size()))
			{
				CardPaint.textRight(g, small, UiFormat.MUTED_TEXT, line.time(), LEFT + timeWidth - 4, row);
				CardPaint.text(g, small, DeathRecapPanel.color(line.getKind()),
					text(g, small, line.getText(), RIGHT - LEFT - timeWidth), LEFT + timeWidth, row);
				row += ROW;
			}
			y += events + 6;
			CardPaint.text(g, small, UiFormat.MUTED_TEXT, "Boss Trip Tracker for RuneLite", PAD + 2, y + 10);
		}
		finally
		{
			g.dispose();
		}
		return image;
	}

	private String text(Graphics2D g, Font font, String text, int maxWidth)
	{
		String fitted = CardPaint.fit(g, font, text, maxWidth);
		if (!fitted.equals(text))
		{
			truncations++;
		}
		return fitted;
	}
}
