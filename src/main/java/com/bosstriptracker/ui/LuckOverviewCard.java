package com.bosstriptracker.ui;

import com.bosstriptracker.Texts;
import java.util.List;
import com.bosstriptracker.boss.*;
import com.bosstriptracker.view.*;
import java.awt.*;
import java.util.*;
import javax.swing.*;
import net.runelite.client.game.*;
import net.runelite.client.ui.*;

/**
 * The share card's luck section as a panel card: tier, uniques received vs expected, kills since the last unique,
 * how far past the rate you are, the rate, and a count for each unique and the pet. The eye icon collapses it to
 * the title row, which keeps the tier. Right-click to enter the kill count of a unique from before tracking.
 */
class LuckOverviewCard extends JPanel
{
	private static final Color HEADER_BORDER = new Color(57, 57, 57);
	private static final int ICON_WIDTH = 27;
	private static final int ICON_HEIGHT = 24;
	/**
	 * Uniques plus the pet that fit on one row beside the source note.
	 */
	/**
	 * Up to this many uniques (pet included) sit in one row with the source note beside them; with more, the note
	 * takes the row's width, so they go in a grid of three with the note under it (four icons and "All-time · 1,446
	 * delves · KC 1,446" clipped the last count at sidebar width).
	 */
	private static final int MAX_IN_ROW = 3;

	private final ItemManager itemManager;
	private final JLabel title = UiFormat.heading("Luck:");
	private final JLabel tier = new JLabel();
	private final JLabel source = new JLabel();
	private final JLabel uniques = statLabel();
	private final JLabel since = statLabel();
	private final JLabel due = statLabel();
	private final JLabel rate = statLabel();
	private final JLabel longest = statLabel();
	private final JLabel lastUnique = statLabel();
	private final JLabel teamDry = statLabel();
	private final JPanel stats = UiFormat.transparent(new GridLayout(4, 1, 0, 0));
	private final JPanel drops = new JPanel();
	private final JPanel dropRow = new JPanel();
	private final List<JLabel> counts = new ArrayList<>();
	private final JPanel body = UiFormat.transparent(new BorderLayout(0, 4));
	private final JLabel eye = new JLabel();
	/**
	 * Shown when the dry streak can't be placed: no tracked unique and no kill count entered.
	 */
	private final JLabel setKcLink = new JLabel("Dry streak off? Set your last unique's KC");
	private final List<JLabel> icons = new ArrayList<>();
	private final JLabel lostLink = new JLabel();
	private final SectionStates states;
	private BossDefinition boss;
	/**
	 * Collapsed with the eye icon; saved in the settings.
	 */
	private boolean hidden;
	private static final String STATE_KEY = "trip.luck";

	/**
	 * @param onSetLastUniqueKc asks for the kill count of your last unique from before tracking (or clears it)
	 */
	LuckOverviewCard(ItemManager itemManager, SectionStates states, Runnable onSetLastUniqueKc, Runnable onLostUniques)
	{
		this.states = states;
		this.hidden = !states.isOpen(STATE_KEY, true);
		this.itemManager = itemManager;
		setLayout(new BorderLayout(0, 4));
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(HEADER_BORDER, 1),
			BorderFactory.createEmptyBorder(3, 6, 5, 6)));

		tier.setFont(FontManager.getRunescapeBoldFont());
		UiFormat.small(source, UiFormat.MUTED_TEXT);

		JPanel titleLeft = UiFormat.transparent(new BorderLayout(6, 0));
		titleLeft.add(title, BorderLayout.WEST);
		titleLeft.add(tier, BorderLayout.CENTER);
		// Two rows of two as on the share card. The sidebar is too narrow for its columns ("Since last unique" alone
		// takes over half the width), so each row sizes its cells to their contents
		stats.add(row(uniques, due));
		stats.add(row(since, rate));
		stats.add(longest);
		stats.add(lastUnique);

		// Laid out in buildDrops as a box or a grid, never a flow: a flow would silently wrap a count out of sight
		drops.setOpaque(false);
		// The source note moves down beside the icons: next to the tier it would push LUCKY AS RUCK out
		dropRow.setLayout(new BorderLayout(4, 0));
		dropRow.setOpaque(false);
		dropRow.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
		dropRow.add(drops, BorderLayout.CENTER);
		dropRow.add(source, BorderLayout.EAST);

		link(setKcLink, "LuckOverviewCard.1", onSetLastUniqueKc);
		// The Last Unique row opens the same prompt, to change or clear it
		UiFormat.onClick(lastUnique, onSetLastUniqueKc);
		link(lostLink, "LuckOverviewCard.2", onLostUniques);

		JPanel links = UiFormat.column();
		links.add(setKcLink);
		links.add(lostLink);
		JPanel bottom = UiFormat.transparent(new BorderLayout());
		bottom.add(dropRow, BorderLayout.CENTER);
		bottom.add(links, BorderLayout.SOUTH);

		body.add(stats, BorderLayout.NORTH);
		body.add(bottom, BorderLayout.CENTER);

		eye.setHorizontalAlignment(SwingConstants.RIGHT);
		UiFormat.onClick(eye, () ->
		{
			hidden = !hidden;
			states.setOpen(STATE_KEY, !hidden);
			applyVisibility();
		});
		// The tier stays in the title row, so it's still visible when the card is collapsed
		JPanel titleRow = UiFormat.transparent(new BorderLayout());
		titleRow.add(titleLeft, BorderLayout.CENTER);
		titleRow.add(eye, BorderLayout.EAST);

		add(titleRow, BorderLayout.NORTH);
		add(body, BorderLayout.CENTER);

		applyVisibility();
	}

	/**
	 * An orange link under the stats, hidden until there is something to say.
	 *
	 * @param help the key of its tooltip's text
	 */
	private static void link(JLabel link, String help, Runnable action)
	{
		UiFormat.small(link, ColorScheme.BRAND_ORANGE);
		link.setToolTipText(UiFormat.tooltip(Texts.get(help)));
		UiFormat.onClick(link, action);
		link.setVisible(false);
	}

	private void applyVisibility()
	{
		body.setVisible(!hidden);
		eye.setIcon(new EyeIcon(hidden));
		eye.setToolTipText(hidden ? "Show luck" : "Hide luck");
		revalidate();
		repaint();
	}

	private static JPanel row(JLabel left, JLabel right)
	{
		JPanel row = UiFormat.transparent(new FitRowLayout(4));
		row.add(left);
		row.add(right);
		return row;
	}

	private static JLabel statLabel()
	{
		JLabel label = new JLabel();
		label.setFont(FontManager.getRunescapeSmallFont());
		return label;
	}

	void update(DrynessView dryness, BossDefinition boss)
	{
		Words words = dryness.getWords();
		LuckSummary luck = LuckSummary.of(dryness);
		List<DrynessView.Drop> shown = new ArrayList<>(luck.getUniques());
		DrynessView.Drop pet = LuckSummary.pet(dryness);
		if (pet != null)
		{
			shown.add(pet);
		}
		if (boss != this.boss)
		{
			this.boss = boss;
			buildDrops(shown);
		}

		if (luck.getTier() == null)
		{
			tier.setText("");
		}
		else
		{
			tier.setText(luck.getTier().getLabel());
			tier.setForeground(UiFormat.tierColor(luck.getTier()));
		}
		// On the title too, so hovering "Luck:" explains the tiers
		String help = luck.getTier() == null ? UiFormat.tooltip("No tier until there are " + words.units() + " to compare.") : luck.tierHelp();
		tier.setToolTipText(help);
		title.setToolTipText(help);
		source.setText((luck.isAllTime() ? "All-time" : "Tracked") + (luck.isApproximate() ? " (approx.)" : ""));
		Long logReadAt = dryness.getAllTime() == null ? null : dryness.getAllTime().getCollectionLogReadAt();
		source.setToolTipText(UiFormat.tooltip(luck.isAllTime()
			? (logReadAt != null
			? "From RuneLite's Loot Tracker record and your Collection Log (read " + UiFormat.date(logReadAt) + "): "
			+ words.count(luck.getBasisKills()) + ". Open the log at this boss again to refresh it."
			: "From RuneLite's Loot Tracker record: " + words.count(luck.getBasisKills()) + Texts.get("LuckOverviewCard.3"))
			: String.format(Locale.ROOT, "From the %,d %s this plugin has tracked.", luck.getBasisKills(), boss.getLuckKillsName())
			+ " Open the Collection Log at this boss for your all-time uniques."));

		String expected = luck.isRatesPending() ? "?"
			: String.format(Locale.ROOT, luck.getExpected() >= 10 ? "%.1f" : "%.2f", luck.getExpected());
		String lost = luck.getLost() > 0 ? String.format(Locale.ROOT, " Includes %d lost to a death before claiming.", luck.getLost()) : "";
		set(uniques, "Uniques", luck.getReceived() + " / " + expected, null, (luck.isRatesPending()
			? "Uniques received. Nothing is expected until the drop rates are published."
			: "Uniques received vs expected.") + lost);
		int pastLost = dryness.getPastLostUniques().values().stream().mapToInt(Integer::intValue).sum();
		lostLink.setText(pastLost > 0 ? "Lost to a death before tracking: " + pastLost + " (change)"
			: "Lost a unique to a death before tracking?");
		lostLink.setVisible(boss.isRunAtStake());
		set(since, "Dry streak", UiFormat.number(dryness.getKillsSinceUnique()), null,
			(dryness.isSinceWholeKillCount()
				? Texts.get("LuckOverviewCard.4")
				: dryness.isSinceFromGameCount()
				? "From the game's own dry streak count, which also counts Entry Mode raids"
				: words.unitsTitle() + " since your last unique" + (dryness.isSinceFromEnteredKc() && dryness.getLastUniqueKc() != null
				? " (KC " + UiFormat.number(dryness.getLastUniqueKc()) + ", as you entered it)" : "")
				+ (dryness.getLastUniqueKc() != null ? Texts.get("LuckOverviewCard.5") : ""))
				+ ". Click Last unique to set the kill count of your last unique.");
		set(longest, "Worst dry streak", UiFormat.number(dryness.getLongestDryStreak()), null,
			Texts.get("LuckOverviewCard.6"));
		set(lastUnique, "Last unique", dryness.getLastUniqueKc() != null
				? "KC " + UiFormat.number(dryness.getLastUniqueKc())
				: dryness.isSinceWholeKillCount() ? "None yet" : "Unknown", null,
			dryness.getLastUniqueKc() != null
				? "The kill count of your last unique" + (dryness.isSinceFromEnteredKc() ? ", as you entered it" : "")
				+ ". Click to change or clear it."
				: "Click to set the kill count of your last unique from before you installed the plugin.");
		setKcLink.setVisible(dryness.getLastUniqueKc() == null && !dryness.isSinceWholeKillCount()
			&& !dryness.isSinceFromGameCount());
		// Theatre of Blood only: a row of its own, shown when the boss has a team dry streak
		boolean team = dryness.getTeamDryStreak() != null;
		if (team != (teamDry.getParent() == stats))
		{
			if (team)
			{
				stats.add(teamDry);
			}
			else
			{
				stats.remove(teamDry);
			}
			stats.setLayout(new GridLayout(team ? 5 : 4, 1, 0, 0));
			stats.revalidate();
		}
		if (team)
		{
			set(teamDry, "Team dry streak", UiFormat.number(dryness.getTeamDryStreak()), null,
				UiFormat.teamDryStreakHelp(dryness.isTeamDryStreakFromGame()));
		}
		int dry = dryness.getKillsSinceUnique();
		int dueIn = luck.dueInKills(dry);
		if (luck.isRatesPending())
		{
			set(due, "Due in", "Unknown", null, "The drop rates haven't been published yet.");
			set(rate, "Rate", "Unpublished", null, "Jagex hasn't published the drop rates yet.");
		}
		else if (dueIn > 0)
		{
			set(due, "Due in", UiFormat.number(dueIn), null, "Kills until the average number of " + words.units()
				+ " between uniques (1/" + UiFormat.oneIn(luck.getRate()) + ").");
		}
		else
		{
			set(due, "Overdue", "+" + UiFormat.number(-dueIn), UiFormat.LOSS, "Kills past the average number of "
				+ words.units() + " between uniques (1/" + UiFormat.oneIn(luck.getRate()) + "). Each " + words.getUnit()
				+ " is still the same chance.");
		}
		if (!luck.isRatesPending())
		{
			set(rate, "Rate", "1/" + UiFormat.oneIn(luck.getRate()), null, "Chance of any unique per " + words.getUnit()
				+ (luck.isAllTime() ? ", averaged over the all-time record." : ", averaged over the tracked " + words.units() + ".")
				+ (luck.isApproximate() ? " Approximate: an equal share of the team's chance." : ""));
		}

		for (int i = 0; i < counts.size() && i < shown.size(); i++)
		{
			DrynessView.Drop drop = shown.get(i);
			JLabel count = counts.get(i);
			count.setText("x" + drop.getReceived());
			int lostOfItem = luck.lost(drop.getItemId());
			String lostNote = lostOfItem == 0 ? "" : " Includes " + lostOfItem + " lost to a death before claiming.";
			if (i < icons.size())
			{
				icons.get(i).setToolTipText(lostOfItem == 0 ? drop.getName() : UiFormat.tooltip(drop.getName() + ": "
					+ drop.getReceived() + " (" + lostOfItem + " lost to a death before claiming)"));
			}
			count.setForeground(drop.getReceived() > 0 ? UiFormat.UNIQUE_BORDER : UiFormat.MUTED_TEXT);
			count.setToolTipText(UiFormat.tooltip(drop.getName() + ": " + drop.getReceived() + " received"
				+ (luck.isRatesPending() ? " (rate unpublished)."
				: ", " + String.format(Locale.ROOT, "%.2f", drop.getExpected()) + " expected ("
				+ (pet != null && drop.getItemId() == pet.getItemId() && dryness.getPetRateNote() != null
				? dryness.getPetRateNote() : "1/" + UiFormat.oneIn(drop.getRate())) + ").") + lostNote));
		}
	}

	private void buildDrops(List<DrynessView.Drop> shown)
	{
		drops.removeAll();
		counts.clear();
		icons.clear();
		// A row for a few uniques (the Maggot King); a grid of three across for many (the Nightmare)
		boolean grid = shown.size() > MAX_IN_ROW;
		drops.setLayout(grid ? new GridLayout(0, 3, 0, 2) : new BoxLayout(drops, BoxLayout.X_AXIS));
		// Beside a row of icons the source note fits; under a grid it gets its own line so the grid has the width
		dropRow.remove(source);
		source.setHorizontalAlignment(grid ? SwingConstants.RIGHT : SwingConstants.LEADING);
		dropRow.add(source, grid ? BorderLayout.SOUTH : BorderLayout.EAST);
		for (DrynessView.Drop drop : shown)
		{
			JLabel icon = new JLabel();
			icon.setToolTipText(drop.getName());
			icons.add(icon);
			if (itemManager != null)
			{
				UiFormat.itemIcon(itemManager, icon, drop.getItemId(), ICON_WIDTH, ICON_HEIGHT);
			}
			else
			{
				icon.setPreferredSize(new Dimension(ICON_WIDTH, ICON_HEIGHT));
			}

			JLabel count = new JLabel();
			count.setFont(FontManager.getRunescapeBoldFont());
			count.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 7));
			counts.add(count);
			if (grid)
			{
				JPanel cell = UiFormat.transparent(new BorderLayout());
				cell.add(icon, BorderLayout.WEST);
				cell.add(count, BorderLayout.CENTER);
				drops.add(cell);
			}
			else
			{
				drops.add(icon);
				drops.add(count);
			}
		}
		// New icon and count labels need the right-click menu too
		drops.revalidate();
	}

	private static void set(JLabel label, String name, String value, Color color, String help)
	{
		label.setText(UiFormat.pair(name, value, color));
		label.setToolTipText(UiFormat.tooltip(help));
	}
}
