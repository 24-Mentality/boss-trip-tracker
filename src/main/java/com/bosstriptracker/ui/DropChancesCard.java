package com.bosstriptracker.ui;

import static com.bosstriptracker.ui.UiFormat.*;
import static java.awt.BorderLayout.*;

import com.bosstriptracker.Texts;
import com.bosstriptracker.boss.*;
import com.bosstriptracker.view.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import java.util.stream.*;
import javax.swing.*;
import net.runelite.client.game.*;
import net.runelite.client.ui.*;

/**
 * Expected vs received drops per unique, with an Expected tab (the chance of at least one by now) and a
 * Received tab (luck: actual minus expected). Rows follow the shown boss: any unique, each unique, the pet.
 * The two-tab layout follows the look of Speaax's Delve calculator plugin (BSD-2-Clause); the code is this plugin's
 * own.
 */
class DropChancesCard extends JPanel {
	private static final String HELP = Texts.get("DropChancesCard.1");

	/**
	 * The Received tab is shown; saved in the settings.
	 */
	private boolean showReceived;
	private final SectionStates states;
	private static final String STATE_KEY = "lifetime.chances.received";

	private final ItemManager itemManager;
	private final JLabel expectedTab = tabLabel("Expected");
	private final JLabel receivedTab = tabLabel("Received");
	private final JLabel help = new JLabel(new HelpIcon());
	private final JPanel rowPanel = transparent(new GridLayout(0, 1, 0, 3));
	private final List<Row> rows = new ArrayList<>();
	private final JLabel source = new JLabel();
	private DrynessView dryness;
	private BossDefinition boss;

	DropChancesCard(ItemManager itemManager, SectionStates states) {
		this.itemManager = itemManager;
		this.states = states;
		this.showReceived = states.isOpen(STATE_KEY, false);
		setLayout(new BorderLayout(0, 3));
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		setBorder(BorderFactory.createEmptyBorder(3, 6, 6, 6));

		expectedTab.addMouseListener(select(false));
		receivedTab.addMouseListener(select(true));
		var tabs = transparent(new GridLayout(1, 2, 4, 0));
		tabs.add(expectedTab);
		tabs.add(receivedTab);

		var header = transparent(new BorderLayout(4, 0));
		header.add(tabs, CENTER);
		header.add(help, EAST);

		muted(source);

		add(header, NORTH);
		add(rowPanel, CENTER);
		add(source, SOUTH);
		styleTabs();
	}

	void update(DrynessView dryness, BossDefinition boss) {
		this.dryness = dryness;
		if (boss != this.boss) {
			this.boss = boss;
			buildRows();
		}
		refresh();
	}

	private void buildRows() {
		rows.clear();
		rowPanel.removeAll();
		rows.add(new Row(anyLabel()));
		for (var drop : boss.getDrops()) {
			if (drop.getKind() == DropKind.UNIQUE) {
				rows.add(new Row(itemIcon(drop.getItemId())));
			}
		}
		if (boss.getPet() != null) {
			rows.add(new Row(itemIcon(boss.getPet().getItemId())));
		}
		for (var row : rows) {
			rowPanel.add(row.panel);
		}
		String note = boss.getLuckNote();
		if (!boss.getEggPetRates().isEmpty()) {
			note += (note.isEmpty() ? "" : " ") + "Eggs you pop add to the pet row.";
		}
		help.setToolTipText(String.format(HELP, note));
		rowPanel.revalidate();
	}

	private void refresh() {
		if (dryness == null || boss == null) {
			return;
		}

		// Rows: any unique, each unique, then the pet (the numbers are shared with the share card)
		var chances = DropChances.rows(dryness);
		var names = new ArrayList<String>();
		// Extra facts per row for the tooltip: how dry you are, and the kill counts of tracked uniques
		var extras = new ArrayList<String>();
		var allTime = dryness.getAllTime();
		List<DrynessView.Drop> uniques = allTime != null ? allTime.getUniques() : dryness.getUniques();
		// Rates unpublished (the Fractured Archive at release): counts only, nothing expected
		boolean pending = dryness.isRatesPending();
		String unpublished = " (rate unpublished)";
		names.add(pending ? "Any unique" + unpublished : "Any unique (1/" + oneIn(dryness.getAnyUniqueRate()) + ")");
		extras.add(pending ? "" : String.format(Locale.ROOT, " You're on a %,d " + dryness.getWords().getUnit()
			+ " dry streak: %s of players would have had a unique by now.",
			dryness.getKillsSinceUnique(), percent(1 - dryness.getChanceThisDry())));
		for (var unique : uniques) {
			names.add(unique.getName() + (pending ? unpublished : " (1/" + oneIn(unique.getRate()) + ")"));
			extras.add(trackedKcs(unique.getItemId()));
		}

		boolean hasEggs = !dryness.getEggTiers().isEmpty();
		double eggPetExpected = dryness.getEggPetExpected();
		var pet = dryness.getPet();
		if (pet != null) {
			names.add(boss.getDisplayName() + " pet" + (pending ? unpublished
				: " (" + (dryness.getPetRateNote() != null ? dryness.getPetRateNote()
				: "1/" + oneIn(pet.getRate()) + " per " + dryness.getWords().getUnit())
				+ (hasEggs ? ", plus eggs" : "") + ")"));
			extras.add("");
		}
		int petRow = pet != null ? names.size() - 1 : -1;

		String basis;
		if (allTime != null) {
			// All-time: the Loot Tracker records every loot-dropping kill and its drops
			int kills = allTime.getLootKills();
			basis = dryness.getWords().count(kills) + " recorded by RuneLite's Loot Tracker"
				+ (allTime.getFirstRecordedAt() > 0 ? " since " + date(allTime.getFirstRecordedAt()) : "")
				+ (allTime.getCollectionLogReadAt() != null
				? " and your Collection Log (read " + date(allTime.getCollectionLogReadAt()) + ")" : "")
				+ (allTime.getKillCount() != null ? " (KC " + number(allTime.getKillCount()) + ")" : "");
			source.setText(DropChances.source(dryness));
		}
		else {
			int kills = dryness.getLuckKills();
			basis = kills + " " + boss.getLuckKillsName() + " tracked by this plugin";
			source.setText("Tracked · " + dryness.getWords().count(kills) + " (enable Loot Tracker for all-time)");
		}
		source.setToolTipText(tooltip("Based on " + basis + "."));

		double scale = DropChances.luckScale(chances);
		for (int i = 0; i < rows.size() && i < chances.size(); i++) {
			var row = rows.get(i);
			var chance = chances.get(i);
			if (showReceived) {
				row.bar.showReceived(chance.luck(), scale);
				row.number.setText(String.valueOf(chance.getReceived()));
			}
			else {
				row.bar.showExpected(chance.fraction());
				row.number.setText(pending ? "?" : String.valueOf((int) Math.floor(chance.getExpected())));
			}
			String help = names.get(i) + ": " + chance.getReceived() + " received, "
				+ (pending ? "nothing expected until Jagex publishes the drop rates; counted from " + basis
				: String.format(Locale.ROOT, "%.2f", chance.getExpected()) + " expected at this rate from " + basis)
				+ (i == petRow && eggPetExpected > 0 ? String.format(Locale.ROOT, " plus eggs popped (%.3f)", eggPetExpected) : "")
				+ "."
				+ (i == petRow && allTime != null ? Texts.get("DropChancesCard.2") : "")
				+ extras.get(i);
			row.panel.setToolTipText(tooltip(help));
			row.bar.setToolTipText(tooltip(help));
		}
	}

	/**
	 * @return " Tracked at KC 2,601, 2,767." for a unique this plugin tracked, or an empty string
	 */
	private String trackedKcs(int itemId) {
		for (var tracked : dryness.getUniques()) {
			if (tracked.getItemId() == itemId && !tracked.getKillCounts().isEmpty()) {
				return " Tracked at KC " + tracked.getKillCounts().stream().map(kc -> kc == null ? "?" : number(kc))
					.collect(Collectors.joining(", ")) + ".";
			}
		}
		return "";
	}

	/**
	 * "12.5%", or to two decimals under 1% ("0.42%").
	 */
	static String percent(double chance) {
		double pct = chance * 100;
		return String.format(Locale.ROOT, pct < 1 ? "%.2f%%" : "%.1f%%", pct);
	}

	private MouseAdapter select(boolean received) {
		return new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				showReceived = received;
				states.setOpen(STATE_KEY, received);
				styleTabs();
				refresh();
			}
		};
	}

	private void styleTabs() {
		style(expectedTab, !showReceived);
		style(receivedTab, showReceived);
	}

	private static void style(JLabel tab, boolean selected) {
		tab.setForeground(selected ? Color.WHITE : UiFormat.MUTED_TEXT);
		tab.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 0, 1, 0, selected ? ColorScheme.BRAND_ORANGE : ColorScheme.DARKER_GRAY_COLOR),
			BorderFactory.createEmptyBorder(2, 0, 2, 0)));
	}

	private static JLabel tabLabel(String text) {
		var label = new JLabel(text, SwingConstants.CENTER);
		label.setFont(FontManager.getRunescapeFont());
		label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		return label;
	}

	private static JLabel anyLabel() {
		return small(new JLabel("Any", SwingConstants.CENTER), Color.YELLOW);
	}

	private JLabel itemIcon(int itemId) {
		var label = new JLabel();
		label.setHorizontalAlignment(SwingConstants.CENTER);
		if (itemManager != null) {
			UiFormat.itemIcon(itemManager, label, itemId, 23, 20);
		}
		return label;
	}

	private static class Row {
		final JPanel panel = transparent(new BorderLayout(4, 0));
		final DropBar bar = new DropBar();
		final JLabel number = new JLabel("0", SwingConstants.RIGHT);

		Row(JLabel icon) {
			icon.setPreferredSize(new Dimension(26, 20));
			small(number, new Color(229, 229, 229));
			number.setPreferredSize(new Dimension(22, 20));
			panel.add(icon, WEST);
			panel.add(bar, CENTER);
			panel.add(number, EAST);
		}
	}

	/**
	 * A circled question mark.
	 */
	private static class HelpIcon implements Icon {
		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(UiFormat.MUTED_TEXT);
			g2.setStroke(new BasicStroke(1.2f));
			g2.drawOval(x + 1, y + 1, 13, 13);
			g2.setFont(FontManager.getRunescapeSmallFont());
			g2.drawString("?", x + 5, y + 12);
			g2.dispose();
		}

		@Override
		public int getIconWidth() {
			return 16;
		}

		@Override
		public int getIconHeight() {
			return 16;
		}
	}
}
