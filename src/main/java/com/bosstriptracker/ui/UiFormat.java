package com.bosstriptracker.ui;

import static java.lang.Math.*;
import static net.runelite.client.ui.ColorScheme.*;

import com.bosstriptracker.Texts;
import com.bosstriptracker.model.*;
import java.awt.*;
import java.awt.event.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import javax.swing.*;
import net.runelite.client.game.*;
import net.runelite.client.ui.*;
import net.runelite.client.util.*;

final class UiFormat {
	static final Color PROFIT = PROGRESS_COMPLETE_COLOR;
	static final Color LOSS = PROGRESS_ERROR_COLOR;
	static final Color UNIQUE_BORDER = new Color(255, 196, 0);
	static final Color MUTED_TEXT = LIGHT_GRAY_COLOR.darker();

	static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ENGLISH);
	static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
	static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
	static final DateTimeFormatter WEEKDAY = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH);

	private UiFormat() {
	}

	/**
	 * Short gp value such as "1.25M" or "-340K".
	 */
	static String gp(long value) {
		String formatted = QuantityFormatter.quantityToStackSize(abs(value));
		return value < 0 ? "-" + formatted : formatted;
	}

	/**
	 * The "N" of a 1/N drop rate: whole numbers with separators ("3,500"), otherwise one decimal ("205.6").
	 */
	static String oneIn(double rate) {
		double n = 1 / rate;
		return abs(n - round(n)) < 0.05 ? number(round(n))
			: String.format(Locale.ROOT, "%,.1f", n);
	}

	static Color tierColor(LuckTier tier) {
		switch (tier) {
			case LUCKY_AS_RUCK:
				return UiFormat.UNIQUE_BORDER;
			case LUCKY:
				return UiFormat.PROFIT;
			case DRY:
				return BRAND_ORANGE;
			case DRY_AS_RUCK:
				return UiFormat.LOSS;
			default:
				return LIGHT_GRAY_COLOR;
		}
	}

	/**
	 * A count with separators: "1,234".
	 */
	static String number(long n) {
		return String.format(Locale.ROOT, "%,d", n);
	}

	/**
	 * A luck tail as the share of players it stands for, in whole percent and never under 1 ("Top 8%").
	 */
	static long tailPercent(double tail) {
		return max(1, round(tail * 100));
	}

	/**
	 * A boss's luck as a share of players, "Top 8%" or "Driest 4%"; with no share (a boss whose luck is approximate),
	 * "Lucky (approx.)" or "Dry (approx.)".
	 *
	 * @param end "Top" for the lucky end, else "Driest"
	 */
	static String luckShare(String end, double tail) {
		return tail == 0 ? (end.equals("Top") ? "Lucky" : "Dry") + " (approx.)" : end + " " + tailPercent(tail) + "%";
	}

	static String fullGp(long value) {
		return QuantityFormatter.formatNumber(value) + " gp";
	}

	static Color profitColor(long value) {
		return value < 0 ? LOSS : PROFIT;
	}

	static String duration(long ms) {
		long totalSeconds = max(0, ms / 1000);
		long hours = totalSeconds / 3600;
		long minutes = (totalSeconds % 3600) / 60;
		long seconds = totalSeconds % 60;
		return hours > 0
			? String.format("%d:%02d:%02d", hours, minutes, seconds)
			: String.format("%d:%02d", minutes, seconds);
	}

	/**
	 * A total of time: "23h 19m", or "48m" under an hour. A clock ({@link #duration}) is only for a timer still running.
	 */
	static String hours(long ms) {
		long minutes = max(0, ms / 60_000);
		return minutes >= 60 ? String.format(Locale.ROOT, "%,dh %dm", minutes / 60, minutes % 60) : minutes + "m";
	}

	/**
	 * The same where there is less room: from a hundred hours on, the hours alone ("1,234h").
	 */
	static String hoursShort(long ms) {
		long wholeHours = max(0, ms / 3_600_000);
		return wholeHours >= 100 ? String.format(Locale.ROOT, "%,dh", wholeHours) : hours(ms);
	}

	static String killTime(Long ms) {
		if (ms == null) {
			return "-";
		}
		long tenths = round(ms / 100.0);
		return String.format("%d:%02d.%d", tenths / 600, (tenths / 10) % 60, tenths % 10);
	}

	static String date(long epochMs) {
		return DATE.format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()));
	}

	static String dateTime(long epochMs) {
		return DATE_TIME.format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()));
	}

	/**
	 * "Label: value" in the style of RuneLite's XP and loot trackers: grey label, white value.
	 */
	static String pair(String label, String value) {
		return pair(label, value, null);
	}

	static String pair(String label, String value, Color valueColor) {
		String color = valueColor == null ? "#ffffff"
			: String.format("#%02x%02x%02x", valueColor.getRed(), valueColor.getGreen(), valueColor.getBlue());
		return "<html><font color='#a5a5a5'>" + html(label) + ":</font> <font color='" + color + "'>" + html(value) + "</font></html>";
	}

	/**
	 * Wraps plain text as a tooltip no wider than the sidebar allows comfortably.
	 */
	static String tooltip(String text) {
		return "<html><div style='width:180px'>" + html(text).replace("\n", "<br>") + "</div></html>";
	}

	/**
	 * Plain-text help for the Theatre of Blood's team dry streak.
	 *
	 * @param fromGame whether it starts from the game's own count
	 */
	static String teamDryStreakHelp(boolean fromGame) {
		return Texts.get("UiFormat.1")
			+ (fromGame
			? Texts.get("UiFormat.2")
			: Texts.get("UiFormat.3"));
	}

	static String html(String text) {
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	/**
	 * Sets the text only when it changed: setText always lays out and repaints, which adds up on per-second updates.
	 */
	static void setText(JLabel label, String text) {
		if (!Objects.equals(label.getText(), text)) {
			label.setText(text);
		}
	}

	static void setText(AbstractButton button, String text) {
		if (!Objects.equals(button.getText(), text)) {
			button.setText(text);
		}
	}

	static void setToolTip(JComponent component, String tooltip) {
		if (!Objects.equals(component.getToolTipText(), tooltip)) {
			component.setToolTipText(tooltip);
		}
	}

	static void setForeground(JComponent component, Color color) {
		if (!Objects.equals(component.getForeground(), color)) {
			component.setForeground(color);
		}
	}

	/**
	 * Lets every child show the container's right-click menu.
	 */
	static void inheritPopupMenu(Container container) {
		for (var child : container.getComponents()) {
			if (child instanceof JComponent) {
				((JComponent) child).setInheritsPopupMenu(true);
			}
			if (child instanceof Container) {
				inheritPopupMenu((Container) child);
			}
		}
	}

	/**
	 * "13.2%" from 0.1329: one decimal, never rounded up, so a goal reads "100%" only once it is reached.
	 */
	public static String percent(double fraction) {
		return fraction >= 1 ? "100%" : String.format(Locale.ROOT, "%.1f%%", floor(max(0, fraction) * 1000) / 10);
	}

	/**
	 * Sets the sidebar's small font and a text colour.
	 *
	 * @return the component
	 */
	static <T extends JComponent> T small(T component, Color color) {
		component.setFont(FontManager.getRunescapeSmallFont());
		component.setForeground(color);
		return component;
	}

	/**
	 * Sets the small font in the muted grey of notes and captions.
	 *
	 * @return the component
	 */
	static <T extends JComponent> T muted(T component) {
		return small(component, MUTED_TEXT);
	}

	/**
	 * A card's or section's heading: bold, light grey, aligned left.
	 */
	static JLabel heading(String text) {
		var heading = new JLabel(text);
		heading.setFont(FontManager.getRunescapeBoldFont());
		heading.setForeground(LIGHT_GRAY_COLOR);
		heading.setAlignmentX(Component.LEFT_ALIGNMENT);
		return heading;
	}

	/**
	 * A panel that lets what is under it show through.
	 */
	static JPanel transparent(LayoutManager layout) {
		var panel = new JPanel(layout);
		panel.setOpaque(false);
		return panel;
	}

	/**
	 * A see-through panel stacking its contents top to bottom, aligned left in a column of its own.
	 */
	static JPanel column() {
		var column = new JPanel();
		column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
		column.setOpaque(false);
		column.setAlignmentX(Component.LEFT_ALIGNMENT);
		return column;
	}

	/**
	 * An empty gap between two cards in a column.
	 *
	 * @param gap the room above and below its middle
	 */
	static JPanel spacer(int gap) {
		var spacer = new JPanel();
		spacer.setOpaque(false);
		spacer.setAlignmentX(Component.LEFT_ALIGNMENT);
		spacer.setBorder(BorderFactory.createEmptyBorder(gap, 0, gap, 0));
		return spacer;
	}

	/**
	 * Gives a panel the look of a card in a column: the darker background, the usual padding, aligned left.
	 *
	 * @return the panel
	 */
	static <T extends JPanel> T card(T panel) {
		panel.setBackground(DARKER_GRAY_COLOR);
		panel.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
		panel.setAlignmentX(Component.LEFT_ALIGNMENT);
		return panel;
	}

	/**
	 * Runs an action when the component is left-clicked, with the hand cursor over it.
	 */
	static void onClick(JComponent component, Runnable action) {
		component.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		component.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				if (e.getButton() == MouseEvent.BUTTON1) {
					action.run();
				}
			}
		});
	}

	/**
	 * Shows an item's icon on a label at a size, drawn again once the icon has loaded.
	 */
	static void itemIcon(ItemManager itemManager, JLabel label, int itemId, int width, int height) {
		var image = itemManager.getImage(itemId);
		Runnable scaled = () -> label.setIcon(new ImageIcon(ImageUtil.resizeImage(image, width, height)));
		image.onLoaded(scaled);
		scaled.run();
	}

	/**
	 * The costs cell's tooltip: what they are made of.
	 */
	static String costsHelp(long supplies, long dropped, long deaths) {
		return "<html>Supplies: " + fullGp(supplies) + "<br>Dropped: " + fullGp(dropped) + "<br>Deaths: " + fullGp(deaths) + "</html>";
	}
}
