package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.BossRegistry;
import com.bosstriptracker.boss.DropKind;
import com.bosstriptracker.boss.ExpectedDrop;
import com.bosstriptracker.boss.KillContext;
import com.bosstriptracker.boss.MaggotKingBoss;
import com.bosstriptracker.boss.FracturedArchiveBoss;
import com.bosstriptracker.boss.NightmareBoss;
import com.bosstriptracker.model.TripEndReason;
import com.bosstriptracker.view.AllTimePvm;
import com.bosstriptracker.view.BossOption;
import com.bosstriptracker.view.BossOptions;
import com.bosstriptracker.view.DrynessView;
import com.bosstriptracker.view.GoalView;
import com.bosstriptracker.view.HomeView;
import com.bosstriptracker.view.InsightsView;
import com.bosstriptracker.view.ItemView;
import com.bosstriptracker.view.LifetimeView;
import com.bosstriptracker.view.LootCategory;
import com.bosstriptracker.view.PanelState;
import com.bosstriptracker.view.PolishView;
import com.bosstriptracker.view.StatView;
import com.bosstriptracker.view.SupplyCategory;
import com.bosstriptracker.view.ProfitGoalView;
import com.bosstriptracker.view.TripTags;
import com.bosstriptracker.view.TripView;
import com.bosstriptracker.view.Words;
import com.bosstriptracker.boss.DoomOfMokhaiotlBoss;
import com.bosstriptracker.boss.FortisColosseumBoss;
import com.bosstriptracker.view.Wrapped;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import javax.imageio.ImageIO;
import java.awt.Container;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.ui.components.materialtabs.MaterialTabGroup;
import org.junit.Test;

/**
 * Lays out the whole panel at the narrowest sidebar width with worst-case values and checks that no label is
 * cut off or wraps.
 */
public class PanelFitTest
{
	/**
	 * The sidebar gives a non-scrolling PluginPanel 242px, minus room for our own vertical scrollbar.
	 */
	private static final int WIDTH = 242 - 17;
	private static final BossDefinition BOSS = new MaggotKingBoss();
	/**
	 * Every box open, so their contents are laid out too (the headers show either way).
	 */
	private static final String OPEN_BOXES = "trip.loot=open,trip.supplies=open,trip.dropped=open,history.loot=open,"
		+ "history.supplies=open,history.dropped=open,lifetime.logForecastWhole=open";
	/**
	 * Five categories with the longest names, Other last, each at a very large value.
	 */
	private static final List<LootCategory> LOOT_CATEGORIES = Arrays.asList(
		new LootCategory("Herbs & seeds", 99_999_999_000L, Collections.<ItemView>emptyList()),
		new LootCategory("Runes & ammo", 99_999_999_000L, Collections.<ItemView>emptyList()),
		new LootCategory("Consumables", 99_999_999_000L, Collections.<ItemView>emptyList()),
		new LootCategory("Jewellery", 99_999_999_000L, Collections.<ItemView>emptyList()),
		new LootCategory("Other", 99_999_999_000L, Collections.<ItemView>emptyList()));

	@Test
	public void everyLabelFitsOnAllTabs() throws Exception
	{
		List<String> problems = new ArrayList<>();
		SwingUtilities.invokeAndWait(() ->
		{
			NoActions actions = new NoActions();
			TrackerPanel panel = new TrackerPanel(null, new SectionStates(OPEN_BOXES, saved -> { }), actions, BOSS);
			// As when the panel is opened in the sidebar
			panel.onActivate();
			panel.update(worstCaseState(PanelState.Status.IN_TRIP, false));
			// The Home page, with every line at its widest and no goal set, then with one
			panel.showHome();
			check(panel, "home", problems);
			preview(panel, "build/panel-home-preview.png", 2400);
			// The account's own name heads the page; the All-time tab is shown first, with the all-time card's lists
			assertNotNull(find(panel, JLabel.class, l -> l.isVisible() && "Twelve Chars".equals(l.getText())));
			String[] allTime = {"Share PvM Wrapped cards", "Top bosses by loot", "Most killed", "Most valuable drops", "View as list",
				"Highlights", "Drop of all-time", "Luckiest boss", "Driest boss", "Pets: 62", "Bosses"};
			String[] recent = {"Share PvM Wrapped cards", "This week and month", "Recent trips*", "This year · 2026", "Best drops",
				"Drop of the month", "Drop of the year"};
			inOrder(panel, allTime);
			// Nothing of the Recent tab until it is chosen
			assertNull(find(panel, ProfitGoalCard.class, c -> shown(c, panel)));
			assertNull(find(panel, JLabel.class, l -> shown(l, panel) && "Recent trips*".equals(l.getText())));
			HomePanel home = find(panel, HomePanel.class);
			home.selectTab(HomePanel.RECENT_TAB);
			check(panel, "home, recent", problems);
			preview(panel, "build/panel-home-recent-preview.png", 1600);
			inOrder(panel, recent);
			assertNotNull(find(panel, ProfitGoalCard.class, c -> shown(c, panel)));
			assertNull(find(panel, JLabel.class, l -> shown(l, panel) && "Top bosses by loot".equals(l.getText())));
			panel.update(worstCaseState(PanelState.Status.IDLE, false).toBuilder().profitGoal(null).build());
			check(panel, "home, recent, no goal", problems);
			home.selectTab(HomePanel.ALL_TIME_TAB);
			// Home starts with the most valuable drops as tiles; as a list, the link offers the tiles back
			actions.setHomeDropsAsTiles(false);
			panel.update(worstCaseState(PanelState.Status.IDLE, false));
			check(panel, "home, list", problems);
			preview(panel, "build/panel-home-list-preview.png", 2400);
			assertNotNull(find(panel, JLabel.class, l -> shown(l, panel) && "View as tiles".equals(l.getText())));
			actions.setHomeDropsAsTiles(true);
			// Before RuneLite's records can be read: no all-time lists, and the year from tracked trips alone
			panel.update(worstCaseState(PanelState.Status.IDLE, false).toBuilder().home(worstCaseHome(false)).playerName(null).build());
			check(panel, "home, no records", problems);
			home.selectTab(HomePanel.RECENT_TAB);
			check(panel, "home, recent, no records", problems);
			home.selectTab(HomePanel.ALL_TIME_TAB);
			assertNull(find(panel, JLabel.class, l -> shown(l, panel) && "Most killed".equals(l.getText())));
			assertNotNull(find(panel, JLabel.class, l -> l.isVisible() && "Your PvM".equals(l.getText())));
			panel.update(worstCaseState(PanelState.Status.IN_TRIP, false));
			for (int tab = 0; tab < TrackerPanel.TABS; tab++)
			{
				panel.selectTab(tab);
				check(panel, "tab " + tab, problems);
				if (tab == TrackerPanel.TRIP)
				{
					preview(panel, "build/panel-preview.png", 420);
				}
				if (tab == TrackerPanel.LIFETIME)
				{
					preview(panel, "build/panel-lifetime-preview.png", 1500);
				}
				if (tab == TrackerPanel.HISTORY)
				{
					// An expanded History card: its boxes are a little narrower than the Trip tab's
					expand(find(panel, TripCard.class));
					check(panel, "history card", problems);
				}
			}

			// Paused states change button and status text
			panel.update(worstCaseState(PanelState.Status.AFK_PAUSED, true));
			panel.selectTab(TrackerPanel.TRIP);
			check(panel, "paused", problems);

			// The profit card collapsed to net profit and net GP/hr
			TripSummaryCard summary = find(panel, TripSummaryCard.class);
			summary.setProfitCollapsed(true);
			check(panel, "profit collapsed", problems);
			summary.setProfitCollapsed(false);

			// The Nightmare: eight uniques and the pet on the luck card, variant chips under the dropdown
			panel.update(nightmareState(worstCaseState(PanelState.Status.IN_TRIP, false)));
			for (int tab = 0; tab < TrackerPanel.TABS; tab++)
			{
				panel.selectTab(tab);
				check(panel, "nightmare tab " + tab, problems);
			}
			panel.selectTab(TrackerPanel.TRIP);

			// The Theatre of Blood: a raid's History card and the team dry streak row, on both luck cards
			panel.update(worstCaseState(PanelState.Status.IN_TRIP, false, true));
			for (int tab = 0; tab < TrackerPanel.TABS; tab++)
			{
				panel.selectTab(tab);
				check(panel, "raid tab " + tab, problems);
			}

			// Longer units on the time card ("Avg delve", "Waves"), and a run at stake at its widest
			for (BossDefinition boss : new BossDefinition[]{new DoomOfMokhaiotlBoss(), new FortisColosseumBoss()})
			{
				PanelState base = worstCaseState(PanelState.Status.IN_TRIP, false);
				panel.update(base.toBuilder()
					.currentTrip(base.getCurrentTrip().toBuilder().words(Words.of(boss)).build())
					.runStake(boss.runOutlook(99_999_999_999L, boss instanceof FortisColosseumBoss ? 11 : 7, 99_999_999_999L,
						id -> 99_999_999_999L, Collections.emptyList()))
					.build());
				panel.selectTab(TrackerPanel.TRIP);
				check(panel, boss.getDisplayName() + " trip", problems);
				assertNotNull(find(panel, RunStakeCard.class));
				if (boss instanceof FortisColosseumBoss)
				{
					preview(panel, "build/panel-colosseum-preview.png", 560);
				}
				else
				{
					preview(panel, "build/panel-doom-preview.png", 560);
					// Past level 8: "Level 10 loot" and "One more level"
					panel.update(base.toBuilder()
						.currentTrip(base.getCurrentTrip().toBuilder().words(Words.of(boss)).build())
						.runStake(boss.runOutlook(99_999_999_999L, 9, null, id -> 99_999_999_999L, Collections.emptyList()))
						.build());
					check(panel, boss.getDisplayName() + " trip past level 8", problems);
				}
			}
			panel.shutDown();
		});
		assertTrue("Labels that don't fit:\n" + String.join("\n", problems), problems.isEmpty());
	}

	private static void check(TrackerPanel panel, String where, List<String> problems)
	{
		panel.setSize(WIDTH, 4000);
		// Twice: the first pass settles nested preferred sizes
		layout(panel);
		layout(panel);
		findLabels(panel, where, problems);
	}

	/**
	 * For looking at the layout: build/panel-preview.png (top of the Trip tab) and build/panel-lifetime-preview.png.
	 */
	private static void preview(TrackerPanel panel, String file, int height)
	{
		BufferedImage image = new BufferedImage(WIDTH, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		panel.printAll(g);
		g.dispose();
		try
		{
			File out = new File(file);
			out.getParentFile().mkdirs();
			ImageIO.write(image, "PNG", out);
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * Whether a component and everything it sits in, up to the panel, is visible.
	 */
	private static boolean shown(Component component, Component panel)
	{
		for (Component c = component; c != null && c != panel; c = c.getParent())
		{
			if (!c.isVisible())
			{
				return false;
			}
		}
		return true;
	}

	private static void expand(TripCard card)
	{
		Component header = card.getComponent(0);
		header.dispatchEvent(new MouseEvent(header, MouseEvent.MOUSE_PRESSED, 0, 0, 1, 1, 1, false, MouseEvent.BUTTON1));
		assertTrue(card.isExpanded());
	}

	/**
	 * A boss not yet confirmed in game says so under the dropdown, and only while it's the boss shown.
	 */
	@Test
	public void betaBossShowsItsNoteUnderTheDropdown() throws Exception
	{
		List<String> problems = new ArrayList<>();
		SwingUtilities.invokeAndWait(() ->
		{
			TrackerPanel panel = new TrackerPanel(null, new SectionStates(OPEN_BOXES, saved -> { }), new NoActions(), BOSS);
			panel.onActivate();
			PanelState state = worstCaseState(PanelState.Status.IN_TRIP, false);
			panel.update(state);
			panel.selectTab(TrackerPanel.TRIP);
			check(panel, "verified boss", problems);
			assertNull(find(panel, JLabel.class, l -> l.isVisible() && l.getText() != null && l.getText().startsWith("Beta:")));

			BossDefinition beta = new FracturedArchiveBoss();
			assertTrue(beta.isBeta());
			panel.update(state.toBuilder()
				.boss(beta)
				.bosses(Collections.singletonList(new BossOption(beta.getId(), beta.getDisplayName(),
					beta.getIconItemId(), true, false, true)))
				.build());
			check(panel, "beta boss", problems);
			JLabel note = find(panel, JLabel.class, l -> l.isVisible() && l.getText() != null && l.getText().startsWith("Beta:"));
			assertNotNull(note);
			assertTrue(note.getWidth() > 0);
			assertNotNull(note.getToolTipText());
			// The note is the boss's: not on the Home page
			panel.showHome();
			assertNull(find(panel, JLabel.class, l -> l.isVisible() && l.getText() != null && l.getText().startsWith("Beta:")));
			panel.selectTab(TrackerPanel.TRIP);

			panel.update(state);
			check(panel, "verified boss again", problems);
			assertNull(find(panel, JLabel.class, l -> l.isVisible() && l.getText() != null && l.getText().startsWith("Beta:")));
			panel.shutDown();
		});
		assertTrue("Labels that don't fit:\n" + String.join("\n", problems), problems.isEmpty());
	}

	/**
	 * Every boss's row in the open dropdown list, with its trip in progress: the name, the "beta" tag and the live dot
	 * fit at the dropdown's width, with room left for the icon (not loaded here).
	 */
	@Test
	public void everyBossFitsInTheDropdownList() throws Exception
	{
		List<String> problems = new ArrayList<>();
		SwingUtilities.invokeAndWait(() ->
		{
			TrackerPanel panel = new TrackerPanel(null, new SectionStates(OPEN_BOXES, saved -> { }), new NoActions(), BOSS);
			panel.onActivate();
			panel.update(worstCaseState(PanelState.Status.IN_TRIP, false));
			// On a boss's page, where the dropdown shares its row with the share card button
			panel.selectTab(TrackerPanel.TRIP);
			check(panel, "dropdown", problems);
			BossSelector selector = find(panel, BossSelector.class);
			assertNotNull(selector);
			// The list is as wide as the dropdown, less its border
			int rowWidth = selector.getWidth() - 4;
			javax.swing.JList<BossOption> list = new javax.swing.JList<>();
			int betas = 0;
			List<BossOption> rows = new ArrayList<>(BossOptions.of(BossRegistry.standard().all(), boss -> true));
			rows.add(0, BossOption.home());
			for (BossOption option : rows)
			{
				Component row = selector.getRenderer().getListCellRendererComponent(list, option, 0, false, false);
				row.setSize(rowWidth, row.getPreferredSize().height);
				layout(row);
				layout(row);
				JLabel name = find(row, JLabel.class, l -> option.getName().equals(l.getText()));
				assertNotNull(option.getName(), name);
				int needed = name.getPreferredSize().width + BossSelector.ICON_WIDTH + name.getIconTextGap();
				if (needed > name.getWidth())
				{
					problems.add("dropdown row \"" + option.getName() + "\" needs " + needed + "px, has " + name.getWidth() + "px");
				}
				JLabel tag = find(row, JLabel.class, l -> BossSelector.BETA_TAG.equals(l.getText()));
				assertNotNull(tag);
				assertTrue(option.getName(), tag.isVisible() == option.isBeta());
				betas += option.isBeta() ? 1 : 0;

				// The closed dropdown has its arrow to fit too: no tag there
				selector.getRenderer().getListCellRendererComponent(list, option, -1, false, false);
				assertTrue(option.getName(), !tag.isVisible());
			}
			assertTrue("no beta boss was checked", betas > 0);
			panel.shutDown();
		});
		assertTrue("Rows that don't fit:\n" + String.join("\n", problems), problems.isEmpty());
	}

	@Test
	public void onlyTheTabOnScreenIsUpdated() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			TrackerPanel panel = new TrackerPanel(null, new SectionStates(OPEN_BOXES, saved -> { }), new NoActions(), BOSS);
			// Closed in the sidebar: nothing is built
			panel.update(worstCaseState(PanelState.Status.IN_TRIP, false));
			assertNull(find(panel, TripDetails.class));

			// Opened with a trip in progress: on its Trip tab. The History tab's cards wait until they're shown
			panel.onActivate();
			assertNull(find(panel, HomePanel.class));
			assertNotNull(find(panel, TripDetails.class));
			assertNull(find(panel, TripCard.class));
			panel.selectTab(TrackerPanel.HISTORY);
			assertNotNull(find(panel, TripCard.class));

			// "Show 50 more (12,344 older)" fits at sidebar width (with room for the button's own margins)
			panel.setSize(WIDTH, 4000);
			layout(panel);
			layout(panel);
			JButton showMore = find(panel, JButton.class, b -> b.getText().startsWith("Show "));
			assertNotNull(showMore);
			assertTrue(showMore.getText(), showMore.getFontMetrics(showMore.getFont()).stringWidth(showMore.getText()) + 30
				<= showMore.getParent().getWidth());
			panel.onDeactivate();
		});
	}

	/**
	 * Every section of Home folded away: only the headings are left, each with its eye, and they still fit.
	 */
	@Test
	public void homeWithEverySectionFolded() throws Exception
	{
		List<String> problems = new ArrayList<>();
		SwingUtilities.invokeAndWait(() ->
		{
			String folded = "home.goal=closed,home.year=closed,home.periods=closed,home.loot=closed,home.killed=closed,"
				+ "home.best=closed,home.drops=closed,home.highlights=closed,home.pets=closed,home.recent=closed,"
				+ "home.bosses=closed";
			TrackerPanel panel = new TrackerPanel(null, new SectionStates(folded, saved -> { }), new NoActions(), BOSS);
			panel.onActivate();
			panel.update(worstCaseState(PanelState.Status.IDLE, false));
			panel.showHome();
			check(panel, "home, folded", problems);
			preview(panel, "build/panel-home-folded-preview.png", 1200);
			for (String title : new String[]{"Top bosses by loot", "Most killed", "Most valuable drops", "Highlights", "Bosses"})
			{
				assertNotNull(title, find(panel, JLabel.class, l -> shown(l, panel) && title.equals(l.getText())));
			}
			// What the folded sections hold isn't shown
			assertNull(find(panel, JLabel.class, l -> shown(l, panel) && "View as list".equals(l.getText())));
			assertNull(find(panel, HomePanel.DropTile.class, t -> shown(t, panel)));
			panel.onDeactivate();
		});
		assertTrue(String.join("\n", problems), problems.isEmpty());
	}

	/**
	 * Home is a page of its own, first in the dropdown: opening the panel shows it, with no boss's tabs, share card
	 * button or chips; choosing a boss, or entering one's area, shows that boss's tabs in its place.
	 */
	@Test
	public void homeIsItsOwnPageInTheDropdown() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			List<String> chosen = new ArrayList<>();
			TrackerPanel panel = new TrackerPanel(null, new SectionStates(OPEN_BOXES, saved -> { }), new NoActions()
			{
				@Override
				public void selectBoss(String bossId)
				{
					chosen.add(bossId);
				}
			}, BOSS);
			BossSelector selector = find(panel, BossSelector.class);
			// Before anything is known the dropdown already says Home
			assertTrue(((BossOption) selector.getSelectedItem()).isHome());

			// No trip in progress: opened on Home
			PanelState idle = worstCaseState(PanelState.Status.IDLE, false).toBuilder()
				.bosses(Collections.singletonList(new BossOption(BOSS.getId(), BOSS.getDisplayName(), BOSS.getIconItemId(), false, false,
					false)))
				.build();
			panel.update(idle);
			panel.onActivate();
			assertTrue(panel.isHomeShown());
			assertNotNull(find(panel, HomePanel.class));
			assertNull(find(panel, TripSummaryCard.class));
			assertTrue(((BossOption) selector.getSelectedItem()).isHome());
			assertTrue(selector.getItemAt(0).isHome());
			MaterialTabGroup tabs = find(panel, MaterialTabGroup.class);
			assertTrue(!tabs.isVisible());
			// The profit goal and the Wrapped buttons are the account's: on Home only
			find(panel, HomePanel.class).selectTab(HomePanel.RECENT_TAB);
			assertNotNull(find(panel, ProfitGoalCard.class));
			assertNotNull(find(panel, JButton.class, b -> "Customize".equals(b.getText())));
			find(panel, HomePanel.class).selectTab(HomePanel.ALL_TIME_TAB);

			// Entering a boss's area with the panel opened for you: its Trip tab
			panel.showTripTab();
			assertTrue(!panel.isHomeShown());
			assertNull(find(panel, HomePanel.class));
			assertNotNull(find(panel, TripSummaryCard.class));
			assertTrue(tabs.isVisible());
			assertEquals(BOSS.getId(), ((BossOption) selector.getSelectedItem()).getId());
			assertNull(find(panel, ProfitGoalCard.class));
			panel.selectTab(TrackerPanel.LIFETIME);
			assertNull(find(panel, JButton.class, b -> "Customize".equals(b.getText())));
			// Lifetime says what RuneLite's records have for the boss beside the tracked totals
			assertNotNull(find(panel, JLabel.class, l -> l.isVisible() && l.getText() != null && l.getText().startsWith("All-time: KC 12,345")));

			// Choosing Home in the dropdown, then the boss again
			selector.setSelectedIndex(0);
			assertTrue(panel.isHomeShown());
			assertNotNull(find(panel, HomePanel.class));
			chosen.clear();
			for (int i = 0; i < selector.getItemCount(); i++)
			{
				if (BOSS.getId().equals(selector.getItemAt(i).getId()))
				{
					selector.setSelectedIndex(i);
				}
			}
			assertTrue(!panel.isHomeShown());
			assertEquals(Collections.singletonList(BOSS.getId()), chosen);
			// Back on the tab it was left on
			assertNotNull(find(panel, JLabel.class, l -> l.isVisible() && l.getText() != null && l.getText().startsWith("All-time: KC 12,345")));

			// Closed and opened again from the sidebar: Home, whatever was shown before
			panel.onDeactivate();
			panel.onActivate();
			assertTrue(panel.isHomeShown());

			// Unless a trip is in progress: then that boss's Trip tab
			panel.onDeactivate();
			panel.update(worstCaseState(PanelState.Status.IN_TRIP, false));
			panel.onActivate();
			assertTrue(!panel.isHomeShown());
			assertNotNull(find(panel, TripSummaryCard.class));
			panel.shutDown();
		});
	}

	@Test
	public void killChartsFitAtSidebarWidth() throws Exception
	{
		List<String> problems = new ArrayList<>();
		SwingUtilities.invokeAndWait(() ->
		{
			java.time.LocalDate today = java.time.LocalDate.of(2026, 10, 8);
			java.util.Map<java.time.LocalDate, Integer> kills = new java.util.TreeMap<>();
			for (int i = 0; i < 300; i += 1 + i % 3)
			{
				kills.put(today.minusDays(i), 1 + (i * 7) % 40);
			}
			KillChartsPanel charts = new KillChartsPanel(() -> today);
			charts.update(kills, com.bosstriptracker.view.Words.KILLS);
			javax.swing.JPanel holder = new javax.swing.JPanel(new java.awt.BorderLayout());
			holder.setBackground(net.runelite.client.ui.ColorScheme.DARK_GRAY_COLOR);
			holder.add(charts, java.awt.BorderLayout.NORTH);
			holder.setSize(WIDTH - 10, 400);
			layout(holder);
			layout(holder);
			findLabels(holder, "kill charts", problems);
			BufferedImage image = new BufferedImage(WIDTH - 10, 200, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			holder.printAll(g);
			g.dispose();
			try
			{
				ImageIO.write(image, "PNG", new File("build/kill-charts-preview.png"));
			}
			catch (IOException e)
			{
				throw new RuntimeException(e);
			}
		});
		assertTrue("Labels that don't fit:\n" + String.join("\n", problems), problems.isEmpty());
	}

	private static <T> T find(Component component, Class<T> type, java.util.function.Predicate<T> matches)
	{
		if (type.isInstance(component) && matches.test(type.cast(component)))
		{
			return type.cast(component);
		}
		if (component instanceof Container)
		{
			for (Component child : ((Container) component).getComponents())
			{
				T found = find(child, type, matches);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	/**
	 * Each title is shown, and below the one before it.
	 */
	private static void inOrder(Component panel, String... titles)
	{
		int last = -1;
		for (String title : titles)
		{
			JLabel label = find(panel, JLabel.class, l -> shown(l, panel) && title.equals(l.getText()));
			assertNotNull(title, label);
			int y = SwingUtilities.convertPoint(label, 0, 0, panel).y;
			assertTrue(title + " comes after the title before it", y > last);
			last = y;
		}
	}

	private static <T> T find(Component component, Class<T> type)
	{
		if (type.isInstance(component))
		{
			return type.cast(component);
		}
		if (component instanceof Container)
		{
			for (Component child : ((Container) component).getComponents())
			{
				T found = find(child, type);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	private static void layout(Component component)
	{
		component.invalidate();
		component.doLayout();
		if (component instanceof Container)
		{
			for (Component child : ((Container) component).getComponents())
			{
				layout(child);
			}
		}
	}

	private static void findLabels(Component component, String where, List<String> problems)
	{
		if (!component.isVisible())
		{
			return;
		}
		if (component instanceof JLabel)
		{
			JLabel label = (JLabel) component;
			String text = label.getText();
			if (text != null && !text.isEmpty() && label.getWidth() > 0
				&& label.getPreferredSize().width > label.getWidth())
			{
				problems.add(where + ": \"" + text.replaceAll("<[^>]+>", "") + "\" needs "
					+ label.getPreferredSize().width + "px, has " + label.getWidth() + "px");
			}
		}
		if (component instanceof Container)
		{
			for (Component child : ((Container) component).getComponents())
			{
				findLabels(child, where, problems);
			}
		}
	}

	private static PanelState nightmareState(PanelState state)
	{
		BossDefinition nightmare = new NightmareBoss();
		List<DrynessView.Drop> uniques = new ArrayList<>();
		for (ExpectedDrop drop : nightmare.getDrops())
		{
			if (drop.getKind() == DropKind.UNIQUE)
			{
				uniques.add(new DrynessView.Drop(drop.getItemId(), "Inquisitor's great helm", drop.chance(KillContext.DEFAULT),
					12.34, 99, Collections.<Integer>emptyList()));
			}
		}
		DrynessView dryness = state.getLifetime().getDryness().toBuilder()
			.uniques(uniques)
			.eggTiers(Collections.<DrynessView.EggTier>emptyList())
			.allTime(state.getLifetime().getDryness().getAllTime().toBuilder().uniques(uniques).build())
			.build();
		List<BossOption> bosses = Arrays.asList(
			new BossOption(BOSS.getId(), BOSS.getDisplayName(), BOSS.getIconItemId(), false, false, false),
			new BossOption(nightmare.getId(), nightmare.getDisplayName(), nightmare.getIconItemId(), true, false, false));
		return state.toBuilder()
			.boss(nightmare)
			.bosses(bosses)
			.variant(NightmareBoss.PHOSANI)
			.lifetime(state.getLifetime().toBuilder().dryness(dryness).choiceSummary("").polish(Collections.<PolishView>emptyList()).build())
			.build();
	}

	/**
	 * Every line of the Home tab at its widest: the longest boss name, the largest figures, a loss everywhere.
	 */
	private static HomeView worstCaseHome()
	{
		return worstCaseHome(true);
	}

	/**
	 * @param records whether RuneLite's records could be read: the all-time lists, and this year's kills and loot
	 */
	private static HomeView worstCaseHome(boolean records)
	{
		String longest = "";
		Words words = Words.KILLS;
		for (BossDefinition boss : BossRegistry.standard().all())
		{
			if (boss.getDisplayName().length() >= longest.length())
			{
				longest = boss.getDisplayName();
			}
			if (Words.of(boss).units().length() > words.units().length())
			{
				words = Words.of(boss);
			}
		}
		List<HomeView.TripLine> recent = new ArrayList<>();
		List<AllTimePvm.Boss> allTimeBosses = new ArrayList<>();
		List<AllTimePvm.DropLine> drops = new ArrayList<>();
		for (int i = 0; i < AllTimePvm.DROPS; i++)
		{
			drops.add(new AllTimePvm.DropLine(ItemID.TUMEKENS_SHADOW_UNCHARGED, "Tumeken's shadow (uncharged)", 9_999, 1_234_500_000L,
				"Theatre of Blood: Hard Mode"));
		}
		for (int i = 0; i < HomeView.RECENT_TRIPS; i++)
		{
			recent.add(new HomeView.TripLine("trip", BOSS.getId(), longest, BOSS.getIconItemId(), 1_790_000_000_000L, 999, words,
				12L * 3_600_000, -12_400_000_000L));
			// Names from RuneLite's records can be longer than any boss here: they are cut where they run out
			allTimeBosses.add(new AllTimePvm.Boss(i == 0 ? longest : "Theatre of Blood: Hard Mode " + i, BOSS.getIconItemId(), 0, 999_999,
				999_999, 123_456_789_000L, 35_999.4));
		}
		List<Integer> pets = new ArrayList<>();
		for (int i = 0; i < 62; i++)
		{
			pets.add(BOSS.getIconItemId());
		}
		AllTimePvm allTime = AllTimePvm.builder()
			.kills(999_999)
			.bosses(99)
			.loot(123_456_789_000L)
			.lootKills(999_999)
			.topLoot(allTimeBosses)
			.mostKilled(allTimeBosses)
			.biggestDrops(drops)
			.topDrop(drops.get(0))
			.highlights(Arrays.asList(
				new AllTimePvm.Highlight(AllTimePvm.Highlight.Kind.LOOT_PER_KILL, "Thermonuclear Smoke Devil", null, 1_234_500_000L, 0, 0),
				new AllTimePvm.Highlight(AllTimePvm.Highlight.Kind.MOST_OF_ONE, "Tumeken's shadow (uncharged)",
					"Thermonuclear Smoke Devil", 99_999, 0, 0)))
			.pets(pets)
			.combatTasks(9_999)
			.logSlots(1_699)
			.logSlotsMax(1_699)
			.build();
		HomeView.Period period = new HomeView.Period(9_999, 99_999, -12_400_000_000L, 12_600_000L);
		return HomeView.builder()
			.trips(99_999)
			.kills(999_999)
			.activeMs(9_999L * 3_600_000 + 59 * 60_000)
			.net(-12_400_000_000L)
			.deaths(99_999)
			.trackedSince(1_790_750_000_000L)
			.bossKills(999_999)
			.bosses(99)
			.allLoot(123_456_789_000L)
			.lootSince(1_785_447_588_633L)
			.week(period)
			.month(period)
			.year(new HomeView.Year(2026, new HomeView.Period(99_999, 999_999, -12_400_000_000L, 9_999L * 3_600_000), 99_999,
				records ? Integer.valueOf(999_999) : null, records ? Long.valueOf(123_456_789_000L) : null))
			.dropOfMonth(new Wrapped.DropLine(ItemID.TUMEKENS_SHADOW_UNCHARGED, "Tumeken's shadow (uncharged)", longest, 1_234_500_000L,
				1_790_000_000_000L, 999_999))
			.dropOfYear(new Wrapped.DropLine(ItemID.TUMEKENS_SHADOW_UNCHARGED, "Tumeken's shadow (uncharged)",
				"Theatre of Blood: Hard Mode", 1_234_500_000L, null, null))
			.months(Arrays.asList(java.time.YearMonth.of(2026, 12), java.time.YearMonth.of(2026, 11)))
			.recentTrips(recent)
			.trackedBosses(Collections.singletonMap(longest, new HomeView.BossLine(BOSS.getId(), longest, BOSS.getIconItemId(), 9_999,
				99_999, words, 999L * 3_600_000, -12_400_000_000L)))
			.bossIds(Collections.singletonMap(longest, BOSS.getId()))
			.allTime(records ? allTime : null)
			.luckiest(new HomeView.Luck(BOSS.getId(), longest, BOSS.getIconItemId(), 9_999, 6_004.4, 1))
			.driest(new HomeView.Luck(BOSS.getId(), longest, BOSS.getIconItemId(), 9_999, 6_004.4, 1))
			.build();
	}

	private static PanelState worstCaseState(PanelState.Status status, boolean paused)
	{
		return worstCaseState(status, paused, false);
	}

	/**
	 * @param raid a Theatre of Blood raid: the History card's raid detail and the team dry streak row
	 */
	private static PanelState worstCaseState(PanelState.Status status, boolean paused, boolean raid)
	{
		TripView trip = TripView.builder()
			.id("trip")
			.startedAt(1_790_000_000_000L)
			.endedAt(1_790_045_000_000L)
			// A long wiped raid: every part of the History card's line shows
			.endReason(raid ? TripEndReason.WIPED : TripEndReason.TELEPORT)
			.activeMs(raid ? (59 * 60 + 59) * 1000L : (12 * 3600 + 34 * 60 + 56) * 1000L)
			.kills(999)
			.detail(raid ? "Normal · team of 5" : null)
			.bossStat(new StatView(BOSS.getProfitCell().getLabel(), "999 / 999", BOSS.getProfitCell().getHelp()))
			.deaths(99)
			.pet(true)
			.lootValue(123_456_789_000L)
			.supplyCost(99_999_999_000L)
			.droppedCost(9_999_999_000L)
			.deathCost(9_999_999_000L)
			.deathAttemptCost(9_999_999_000L)
			.deathAttemptEstimated(true)
			// As many as a trip can have, each as long and wide as a tag can be
			.tags(Arrays.asList("WWWWWWWWWWWWWWWW", "MMMMMMMMMMMMMMMM", "Wide tag three WW", "Wide tag four WWW",
				"Wide tag five WWW", "Wide tag six WWWW", "Wide tag seven W", "Wide tag eight W"))
			.splitSize(100)
			.splitFromTeam(12_400_000_000L)
			.splitGiven(24_800_000_000L)
			.teamDrops(Arrays.asList("Scythe of vitur (uncharged)", "Ghrazi rapier"))
			.autoTags(Arrays.asList("Hard", "Team of 5"))
			.recaps(Collections.singletonList(DeathRecapUiTest.worstCase()))
			.netProfit(-12_400_000_000L)
			.averageKillMs(599_900L)
			.fastestKillMs(599_900L)
			.lastKillMs(599_900L)
			.loot(Collections.<ItemView>emptyList())
			.lootCategories(LOOT_CATEGORIES)
			.supplies(Collections.<ItemView>emptyList())
			.dropped(Collections.<ItemView>emptyList())
			.supplyCategories(Arrays.asList(
				new SupplyCategory("Charges", 99_999_999_000L),
				new SupplyCategory("Runes", 99_999_999_000L),
				new SupplyCategory("Potions", 99_999_999_000L),
				new SupplyCategory("Food", 99_999_999_000L),
				new SupplyCategory("Other", 99_999_999_000L)))
			.build();

		List<DrynessView.Drop> uniques = Arrays.asList(
			new DrynessView.Drop(ItemID.ELDER_VENATOR_FANG, "Elder venator fang", 1 / 340.0, 36.31, 2, Arrays.asList(12_345, 12_346)),
			new DrynessView.Drop(ItemID.CRIMSON_KISTEN, "Crimson kisten", 1 / 520.0, 23.74, 1, Collections.singletonList(12_345)));
		DrynessView.Drop pet = new DrynessView.Drop(ItemID.MAGGOTKINGPET, "Maggot marquess", 1 / 3500.0, 3.53, 9,
			Collections.<Integer>emptyList());
		List<DrynessView.EggTier> eggs = new ArrayList<>();
		for (int id : new int[]{ItemID.MAGGOT_EGG, ItemID.SICKLY_MAGGOT_EGG, ItemID.WARM_MAGGOT_EGG,
			ItemID.PULSATING_MAGGOT_EGG, ItemID.WRIGGLING_MAGGOT_EGG, ItemID.WRITHING_MAGGOT_EGG})
		{
			eggs.add(new DrynessView.EggTier(id, "Pulsating maggot egg", 999, 99, 1 / 3000.0));
		}
		// Realistic but large: KC 12,345 with 99 uniques
		DrynessView dryness = DrynessView.builder()
			.luckKills(12_345)
			.killsSinceUnique(1_234)
			.longestDryStreak(12_345)
			.chanceThisDry(0.0024)
			.anyUniqueRate(1 / 205.6)
			.uniquesReceived(99)
			.expectedUniques(60.04)
			.uniques(uniques)
			.pet(pet)
			.eggTiers(eggs)
			.eggPetChance(0.9999)
			.eggPetExpected(1.5)
			.petsFromEggs(9)
			.currentKc(12_345)
			.lastUniqueKc(11_111)
			.firstTrackedKc(12_345)
			.teamDryStreak(raid ? 12_345 : null)
			.allTime(DrynessView.AllTime.builder()
				.lootKills(12_345)
				.killCount(12_345)
				.firstRecordedAt(1_785_447_588_633L)
				.uniquesReceived(99)
				.expectedUniques(60.04)
				.uniques(uniques)
				.pet(pet)
				.build())
			.build();

		List<PolishView> polish = Collections.singletonList(new PolishView(ItemID.TARNISHED_NECKLACE, "Tarnished necklace",
			999, Collections.singletonList(new ItemView(ItemID.DIAMOND_NECKLACE, "Diamond necklace", 999, 0, false, false,
			false, null, 0, null, null))));

		// Every record at its widest, all held by the trip shown, and a year of months
		List<InsightsView.Record> records = new ArrayList<>();
		for (InsightsView.RecordKind kind : InsightsView.RecordKind.values())
		{
			records.add(new InsightsView.Record(kind, "trip", 1_790_000_000_000L,
				kind == InsightsView.RecordKind.FASTEST ? 599_900L
					: kind == InsightsView.RecordKind.MOST_KILLS || kind == InsightsView.RecordKind.DEATHLESS ? 99_999L : -12_400_000_000L));
		}
		List<InsightsView.Month> months = new ArrayList<>();
		for (int month = 1; month <= 12; month++)
		{
			months.add(new InsightsView.Month(java.time.YearMonth.of(2026, month), 999, 99_999_000L * month, -12_400_000L * (month - 6)));
		}
		InsightsView insights = new InsightsView(records,
			new InsightsView.DeathCosts(9_999, 9_999_999_000L, 9_999_999_000L, true, 123_456_789_000L), months);

		List<com.bosstriptracker.view.LogForecastView.Slot> slots = new ArrayList<>();
		for (int i = 0; i < 9; i++)
		{
			slots.add(new com.bosstriptracker.view.LogForecastView.Slot(i, "Wwwwwwwwwwwwwwwwwwwwwwww", 1e-7));
		}
		com.bosstriptracker.view.LogForecastView.Forecast forecast = new com.bosstriptracker.view.LogForecastView.Forecast(
			slots, 999_999_999, 999_999_999);
		com.bosstriptracker.view.LogForecastView logForecast = new com.bosstriptracker.view.LogForecastView(forecast, forecast,
			Arrays.asList("Wwwwwwwwwwwwwwwwwwwwwwww", "Wwwwwwwwwwwwwwwwwwwwwwww"), false, true, 0.01, 99_999_999);
		LifetimeView lifetime = LifetimeView.builder()
			.insights(insights)
			.logForecast(logForecast)
			.setups(Arrays.asList(
				new com.bosstriptracker.view.Setups.Row("Dragon hunter crossbow + Tumeken's shadow + Scythe of vitur", true, 9_999,
					99_999, 999L * 3600 * 1000, -12_400_000_000L * 999, 12_400_000_000L * 99_999),
				new com.bosstriptracker.view.Setups.Row(com.bosstriptracker.view.Setups.OTHER, false, 9_999, 99_999, 3_600_000L,
					12_400_000_000L, 12_400_000_000L * 99_999),
				new com.bosstriptracker.view.Setups.Row(com.bosstriptracker.view.Setups.UNKNOWN, false, 9_999, 99_999,
					100L * 3_600_000L, 12_400_000_000L, 12_400_000_000L * 99_999)))
			.onRate(new com.bosstriptracker.view.OnRateView(null, 99_999, 30, 999L * 3600 * 1000, -12_400_000_000L,
				-12_400_000_000L, -12_400_000_000L, -12_400_000_000L, 123_456_789L, 123_456_789L, 123_456_789L, 999.9, true, false))
			.trips(9_999)
			// "Tracked since 30 Sep 2026 (KC 12,345)" at its longest
			.trackedSince(1_790_750_000_000L)
			.kills(99_999)
			.choiceSummary("Stomach 99999 · Eggs 99999")
			.deaths(9_999)
			.pets(99)
			.activeMs(999L * 3600 * 1000)
			.lootValue(123_456_789_000L)
			.supplyCost(99_999_999_000L)
			.droppedCost(9_999_999_000L)
			.deathCost(9_999_999_000L)
			.netProfit(-12_400_000_000L)
			.averageKillMs(599_900L)
			.lootValueToday(123_456_789_000L)
			.netPerTrip(Arrays.asList(-12_400_000_000L, 5_000_000L))
			.dryness(dryness)
			.polish(polish)
			// The Lifetime tab's loot and supplies cards, with every stat at its longest (item grids need the client's
			// item icons, so they're left empty)
			.loot(Collections.<ItemView>emptyList())
			.lootCategories(LOOT_CATEGORIES)
			.supplies(Collections.<ItemView>emptyList())
			.supplyCategories(Arrays.asList(
				new SupplyCategory("Charges", 99_999_999_000L),
				new SupplyCategory("Runes", 99_999_999_000L),
				new SupplyCategory("Potions", 99_999_999_000L),
				new SupplyCategory("Food", 99_999_999_000L),
				new SupplyCategory("Other", 99_999_999_000L)))
			.allTimeLoot(Collections.<ItemView>emptyList())
			.allTimeLootValue(123_456_789_000L)
			.allTimeLootCategories(LOOT_CATEGORIES)
			.allTimeSince(1_785_447_588_633L)
			.build();

		// 1 kill per hour for 12,000 hours: KPH and the time to goal are at their longest
		GoalView goal = new GoalView(99_999, 12_345, 12_345L * 3600 * 1000, System.currentTimeMillis(), !paused, 0);
		List<BossOption> bosses = Collections.singletonList(
			new BossOption(BOSS.getId(), BOSS.getDisplayName(), BOSS.getIconItemId(), true, false, false));
		return PanelState.builder()
			.boss(BOSS)
			.bosses(bosses)
			.status(status)
			.currentTrip(trip)
			.history(Collections.singletonList(trip))
			.tags(Arrays.asList(new TripTags.Count("WWWWWWWWWWWWWWWW", 12_345, false), new TripTags.Count("Team of 5", 9, true)))
			.tagFilter("WWWWWWWWWWWWWWWW")
			// Far behind a huge target, at a boss that makes little: the longest lines
			.profitGoal(new ProfitGoalView(999_999_999_999L, 22486, "Scythe of vitur (uncharged)", -12_400_000_000L,
				1_790_000_000_000L, 1_234, 1_234, "Phantom Muspah"))
			.home(worstCaseHome())
			// "Show 50 more (12,344 older)"
			.historyTotal(12_345)
			.lifetime(lifetime)
			.goal(goal)
			.pauseText(paused ? "Trip paused (outside the lair)" : null)
			.pausedInLair(paused)
			.canPause(true)
			// A 9:59 kill in progress while not paused; the last kill's time while paused
			.killStartedAt(paused ? null : System.currentTimeMillis() - 599_000L)
			.playerName("Twelve Chars")
			.build();
	}

	private static class NoActions implements PanelActions
	{
		private boolean tiles;
		private boolean homeTiles = true;

		@Override
		public void previewCards(java.time.YearMonth month, java.util.function.Consumer<CardPreviews> then)
		{
		}

		@Override
		public boolean homeDropsAsTiles()
		{
			return homeTiles;
		}

		@Override
		public void setHomeDropsAsTiles(boolean tiles)
		{
			homeTiles = tiles;
		}

		@Override
		public void shareWrappedMonth(java.time.YearMonth month)
		{
		}

		@Override
		public boolean dropsAsTiles()
		{
			return tiles;
		}

		@Override
		public void setDropsAsTiles(boolean tiles)
		{
			this.tiles = tiles;
		}

		@Override
		public boolean openPanelOnEntry()
		{
			return true;
		}

		@Override
		public java.util.Set<String> panelOnEntryOff()
		{
			return Collections.emptySet();
		}

		@Override
		public void setPanelOnEntryOff(java.util.Set<String> bossIds)
		{
		}

		@Override
		public com.bosstriptracker.view.CardShape wrappedShape()
		{
			return com.bosstriptracker.view.CardShape.WIDE;
		}

		@Override
		public void setWrappedShape(com.bosstriptracker.view.CardShape shape)
		{
		}

		@Override
		public void setTripTags(String tripId, List<String> tags)
		{
		}

		@Override
		public void setTripSplit(String tripId, int size)
		{
		}

		@Override
		public void addTeamDrop(String tripId, int itemId)
		{
		}

		@Override
		public void removeTeamDrop(String tripId, int index)
		{
		}

		@Override
		public void setProfitGoal(long targetGp, int itemId)
		{
		}

		@Override
		public void selectTag(String tag)
		{
		}

		@Override
		public void showMoreHistory()
		{
		}

		@Override
		public void selectBoss(String bossId)
		{
		}

		@Override
		public void selectVariant(String variant)
		{
		}

		@Override
		public void setLastUniqueKc(Integer killCount)
		{
		}

		@Override
		public void deleteTrip(String tripId)
		{
		}

		@Override
		public void clearHistory()
		{
		}

		@Override
		public void exportCsv()
		{
		}

		@Override
		public void shareCard()
		{
		}

		@Override
		public void exportJson()
		{
		}

		@Override
		public void importJson()
		{
		}

		@Override
		public void setGoal(int target, Long countFrom)
		{
		}

		@Override
		public void restartGoalFrom(long countFrom)
		{
		}

		@Override
		public void togglePause()
		{
		}

		@Override
		public void shareWrapped(boolean year)
		{
		}

		@Override
		public void shareAllTime()
		{
		}

		@Override
		public java.util.Set<com.bosstriptracker.view.WrappedSection> wrappedHidden()
		{
			return java.util.Collections.emptySet();
		}

		@Override
		public void setWrappedHidden(java.util.Set<com.bosstriptracker.view.WrappedSection> hidden)
		{
		}

		@Override
		public void shareRecap(com.bosstriptracker.view.DeathRecapView recap)
		{
		}

		@Override
		public void showReplay(com.bosstriptracker.view.DeathRecapView recap)
		{
		}

		@Override
		public void showTrip(String tripId)
		{
		}
	}
}
