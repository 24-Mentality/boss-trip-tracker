package com.bosstriptracker.ui;

import com.bosstriptracker.view.DeathRecapView;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * A death looked back on, on its trip's card: the cost, hitpoints and prayer over the last seconds, and what hit you.
 * Only ever shown for a trip that has ended.
 */
class DeathRecapPanel extends JPanel
{
	/**
	 * The most events listed in the panel; the recap card lists more.
	 */
	static final int MAX_LINES = 10;
	/**
	 * The widest a line may be at the default sidebar width.
	 */
	static final int LINE_WIDTH = 200;

	/**
	 * What a recap's links ask for.
	 */
	interface Actions
	{
		/**
		 * Copies the recap as an image and saves it to the screenshots folder.
		 */
		void shareRecap(DeathRecapView recap);

		/**
		 * Shows the folder the death's replay is in.
		 */
		void showReplay(DeathRecapView recap);
	}

	DeathRecapPanel(DeathRecapView recap, Actions actions)
	{
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		setBorder(BorderFactory.createEmptyBorder(4, 6, 6, 6));
		ToIntFunction<String> width = text -> getFontMetrics(FontManager.getRunescapeSmallFont()).stringWidth(text);

		JLabel title = label("Death recap · " + UiFormat.dateTime(recap.getDiedAt()), UiFormat.LOSS,
			"The " + String.format(Locale.ROOT, "%.1f", recap.seconds()) + " seconds before you died here: what was recorded,"
				+ " nothing more. A hit's source is the NPC whose projectile reached you that tick, or the only NPC"
				+ " attacking you; with more than one candidate it reads \"source unknown\". Other players are never named.");
		title.setFont(FontManager.getRunescapeBoldFont());
		add(title);
		String cost = costLine(recap);
		if (cost != null)
		{
			add(label(cost, ColorScheme.LIGHT_GRAY_COLOR, "What this death cost: the fee paid to get your items back, and"
				+ " the supplies used on the attempt it ended (from the kill before it)."));
		}
		RecapGraph graph = new RecapGraph(recap);
		graph.setAlignmentX(LEFT_ALIGNMENT);
		graph.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
		add(graph);
		add(label("<html><font color='#e04040'>Hitpoints</font> <font color='#a5a5a5'>·</font> <font color='#50beeb'>Prayer</font>"
			+ "</html>", ColorScheme.LIGHT_GRAY_COLOR, null));
		add(label("Damage taken: " + String.format(Locale.ROOT, "%,d", recap.getDamage()) + " in "
			+ String.format(Locale.ROOT, "%.1f", recap.seconds()) + "s", ColorScheme.LIGHT_GRAY_COLOR,
			"All the damage in the hits listed below, over the seconds the recap covers."));
		String prayers = recap.getPrayers().isEmpty() ? "none" : String.join(", ", recap.getPrayers());
		add(label(fit("Prayers on: " + prayers, width), ColorScheme.LIGHT_GRAY_COLOR,
			"The prayers you had on in the tick before the death: " + prayers + "."));

		List<DeathRecapView.Line> lines = recap.getLines();
		int from = Math.max(0, lines.size() - MAX_LINES);
		if (from > 0)
		{
			add(label("+" + from + " earlier (on the recap card)", UiFormat.MUTED_TEXT, null));
		}
		for (DeathRecapView.Line line : lines.subList(from, lines.size()))
		{
			String text = line.time() + "  " + line.getText();
			add(label(fit(text, width), color(line.getKind()), text));
		}
		if (lines.isEmpty())
		{
			add(label("No hits recorded", UiFormat.MUTED_TEXT, null));
		}

		add(link("Copy recap card", "Copies this recap as an image and saves it to your screenshots folder.",
			() -> actions.shareRecap(recap)));
		if (recap.getReplayPath() != null)
		{
			add(link("Show replay file", "Opens the folder the replay of this death was saved in: " + recap.getReplayPath(),
				() -> actions.showReplay(recap)));
		}
	}

	/**
	 * "Cost: 215K fee + 96K supplies"; null when the death cost nothing that is known.
	 */
	static String costLine(DeathRecapView recap)
	{
		List<String> parts = new ArrayList<>();
		if (recap.getFee() > 0)
		{
			parts.add(UiFormat.gp(recap.getFee()) + " fee");
		}
		if (recap.getAttemptSupplies() != null && recap.getAttemptSupplies() > 0)
		{
			parts.add(UiFormat.gp(recap.getAttemptSupplies()) + " supplies");
		}
		return parts.isEmpty() ? null : "Cost: " + String.join(" + ", parts);
	}

	static Color color(DeathRecapView.LineKind kind)
	{
		switch (kind)
		{
			case HEAL:
			case ATE:
				return UiFormat.PROFIT;
			default:
				return ColorScheme.LIGHT_GRAY_COLOR;
		}
	}

	/**
	 * @return the text, cut short with "..." when it is wider than a line
	 */
	static String fit(String text, ToIntFunction<String> width)
	{
		if (width.applyAsInt(text) <= LINE_WIDTH)
		{
			return text;
		}
		String cut = text;
		while (cut.length() > 1 && width.applyAsInt(cut + "...") > LINE_WIDTH)
		{
			cut = cut.substring(0, cut.length() - 1).trim();
		}
		return cut + "...";
	}

	private static JLabel label(String text, Color color, String tooltip)
	{
		JLabel label = new JLabel(text);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(color);
		label.setAlignmentX(LEFT_ALIGNMENT);
		if (tooltip != null)
		{
			label.setToolTipText(UiFormat.tooltip(tooltip));
		}
		return label;
	}

	private static JLabel link(String text, String tooltip, Runnable click)
	{
		JLabel label = label(text, ColorScheme.BRAND_ORANGE, tooltip);
		label.setBorder(BorderFactory.createEmptyBorder(3, 0, 0, 0));
		label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		label.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (e.getButton() == MouseEvent.BUTTON1)
				{
					click.run();
				}
			}
		});
		return label;
	}
}
