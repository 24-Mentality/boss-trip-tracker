package com.bosstriptracker.ui;

import com.bosstriptracker.Texts;
import java.util.List;
import javax.swing.Timer;
import com.bosstriptracker.boss.*;
import com.bosstriptracker.view.*;
import java.awt.*;
import java.util.*;
import java.util.stream.*;
import javax.swing.*;
import net.runelite.client.game.*;
import net.runelite.client.ui.*;
import net.runelite.client.ui.components.materialtabs.*;
import lombok.*;

/**
 * Side panel with the dropdown pinned at the top and the page it chooses scrolling below: Home, the account across
 * every boss, or a boss, with its Trip, History and Lifetime tabs under the dropdown. All methods run on the Swing
 * thread.
 */
public class TrackerPanel extends PluginPanel
{
	/**
	 * A boss's tabs by position.
	 */
	static final int TRIP = 0;
	static final int HISTORY = 1;
	static final int LIFETIME = 2;

	private final PanelActions actions;
	private final HomePanel homeTab;
	private final CurrentTripPanel currentTab;
	private final HistoryPanel historyTab;
	private final LifetimePanel lifetimeTab;
	private final JLabel readOnlyWarning = new JLabel();
	private final JLabel corruptWarning = new JLabel();
	private final JLabel unsavedWarning = new JLabel();
	private final JLabel notice = new JLabel();
	private final Timer noticeTimer = new Timer(3000, e -> notice.setVisible(false));
	private final BossSelector bossSelector;
	private final VariantChips variantChips;
	private final JLabel betaNote = new JLabel("Beta: not yet confirmed in game");
	/**
	 * The boss shown in the tabs.
	 */
	@Getter
	private BossDefinition boss;
	private final JLabel shareButton = new JLabel(new CameraIcon(ColorScheme.LIGHT_GRAY_COLOR));
	@Getter
	private PanelState state;
	private final Timer timer;
	private MaterialTabGroup tabGroup;
	private final JPanel display;
	/**
	 * The Home page is shown in place of a boss's tabs.
	 */
	private boolean homeShown = true;
	/**
	 * A boss just chosen here that the state shown doesn't have yet: the dropdown keeps it meanwhile.
	 */
	private String wantedBoss;
	/**
	 * The panel is open in the sidebar. While it isn't, updates are only kept for when it opens.
	 */
	private boolean active;
	private int selectedTab;
	/**
	 * Tabs that haven't been shown the latest state yet, and the same for the Home page.
	 */
	private final boolean[] staleTabs = {true, true, true};
	private boolean staleHome = true;
	private boolean staleHeader = true;

	/**
	 * @param spriteManager for the hiscore icons of bosses this plugin doesn't track, on the Home page; may be null
	 */
	public TrackerPanel(ItemManager itemManager, SpriteManager spriteManager, SectionStates sectionStates, PanelActions actions,
		BossDefinition initialBoss)
	{
		// Not wrapped in PluginPanel's scroll pane, so the tabs stay visible while content scrolls
		super(false);
		boss = initialBoss;
		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		this.actions = actions;
		ItemIcons icons = ItemIcons.of(itemManager, spriteManager);
		homeTab = new HomePanel(icons, actions, this::showTrip,
			bossId ->
			{
				chooseBoss(bossId);
				selectTab(LIFETIME);
			});
		currentTab = new CurrentTripPanel(itemManager, sectionStates, this::promptGoal, actions::togglePause,
			this::promptRestartGoal, this::promptLastUniqueKc, this::promptLostUniques);
		historyTab = new HistoryPanel(itemManager, sectionStates, this::confirmDelete, new TripCard.SplitMenu()
		{
			@Override
			public void split(TripView trip)
			{
				promptSplit(trip);
			}

			@Override
			public void addTeamDrop(TripView trip)
			{
				promptAddTeamDrop(trip);
			}

			@Override
			public void removeTeamDrop(TripView trip)
			{
				promptRemoveTeamDrop(trip);
			}
		});
		lifetimeTab = new LifetimePanel(itemManager, sectionStates, actions, this::confirmClear, this::showTrip);

		display = new ScrollableContent();
		display.setBackground(ColorScheme.DARK_GRAY_COLOR);
		display.setBorder(BorderFactory.createEmptyBorder(4, 5, 5, 5));

		MaterialTabGroup tabs = new MaterialTabGroup(display);
		// The default wrapping row hides the third tab at sidebar width; equal columns always fit
		tabs.setLayout(new GridLayout(1, 0));
		tabs.setBorder(BorderFactory.createEmptyBorder(4, 2, 2, 2));
		MaterialTab current = new MaterialTab("Trip", tabs, currentTab);
		MaterialTab history = new MaterialTab("History", tabs, historyTab);
		MaterialTab lifetime = new MaterialTab("Lifetime", tabs, lifetimeTab);
		MaterialTab[] allTabs = {current, history, lifetime};
		for (int i = 0; i < allTabs.length; i++)
		{
			int index = i;
			allTabs[i].setHorizontalAlignment(SwingConstants.CENTER);
			// Only the tab on screen is kept up to date; another catches up when it's opened
			allTabs[i].setOnSelectEvent(() ->
			{
				selectedTab = index;
				refreshTab();
				return true;
			});
			tabs.addTab(allTabs[i]);
		}
		tabs.select(current);
		tabGroup = tabs;

		readOnlyWarning.setText(Texts.get("TrackerPanel.1"));
		unsavedWarning.setText(Texts.get("TrackerPanel.2"));

		bossSelector = new BossSelector(itemManager, icons, this::chosen);
		variantChips = new VariantChips(actions::selectVariant);
		JPanel header = UiFormat.transparent(new BorderLayout());
		header.setBorder(BorderFactory.createEmptyBorder(6, 5, 0, 5));
		shareButton.setDisabledIcon(new CameraIcon(UiFormat.MUTED_TEXT.darker()));
		shareButton.setToolTipText(Texts.get("TrackerPanel.3"));
		shareButton.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 2));
		shareButton.setEnabled(false);
		UiFormat.onClick(shareButton, () ->
		{
			if (shareButton.isEnabled())
			{
				actions.shareCard();
			}
		});
		UiFormat.small(betaNote, ColorScheme.LIGHT_GRAY_COLOR).setBorder(BorderFactory.createEmptyBorder(3, 3, 0, 3));
		betaNote.setToolTipText(Texts.get("TrackerPanel.4"));
		betaNote.setVisible(false);
		JPanel underSelector = UiFormat.transparent(new BorderLayout());
		underSelector.add(betaNote, BorderLayout.NORTH);
		underSelector.add(variantChips, BorderLayout.CENTER);
		header.add(bossSelector, BorderLayout.CENTER);
		header.add(shareButton, BorderLayout.EAST);
		header.add(underSelector, BorderLayout.SOUTH);

		JPanel north = UiFormat.transparent(new BorderLayout());
		north.add(header, BorderLayout.NORTH);
		north.add(tabs, BorderLayout.CENTER);
		noticeTimer.setRepeats(false);
		JPanel messages = UiFormat.column();
		messages.add(message(notice, UiFormat.PROFIT));
		messages.add(message(readOnlyWarning, UiFormat.LOSS));
		messages.add(message(corruptWarning, UiFormat.LOSS));
		messages.add(message(unsavedWarning, UiFormat.LOSS));
		north.add(messages, BorderLayout.SOUTH);

		JScrollPane scroll = new JScrollPane(display);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		scroll.getViewport().setBackground(ColorScheme.DARK_GRAY_COLOR);

		add(north, BorderLayout.NORTH);
		add(scroll, BorderLayout.CENTER);

		// Runs only while the panel is open (onActivate)
		timer = new Timer(1000, e -> currentTab.tick(System.currentTimeMillis()));
		// The account first; choosing a boss, or entering one's area, shows its tabs
		showPage();
	}

	/**
	 * A line under the tabs, hidden until it has something to say.
	 */
	private static JLabel message(JLabel label, Color color)
	{
		UiFormat.small(label, color).setBorder(BorderFactory.createEmptyBorder(0, 8, 4, 8));
		label.setAlignmentX(LEFT_ALIGNMENT);
		label.setVisible(false);
		return label;
	}

	/**
	 * Opened from the sidebar: Home, unless a trip is in progress, which is then what you came to look at.
	 */
	@Override
	public void onActivate()
	{
		active = true;
		String live = liveBoss();
		if (live != null)
		{
			chooseBoss(live);
			selectTab(TRIP);
		}
		else
		{
			showHome();
		}
		refreshHeader();
		refreshTab();
		timer.start();
	}

	/**
	 * @return the id of the boss whose trip is in progress, or null
	 */
	private String liveBoss()
	{
		return state == null ? null
			: state.getBosses().stream().filter(BossOption::isLive).map(BossOption::getId).findFirst().orElse(null);
	}

	/**
	 * The dropdown's choice: Home, or a boss.
	 */
	private void chosen(String id)
	{
		if (BossOption.HOME_ID.equals(id))
		{
			showHome();
			return;
		}
		chooseBoss(id);
		homeShown = false;
		showPage();
	}

	/**
	 * Has a boss shown in the tabs; until the state for it arrives the dropdown already says so.
	 */
	private void chooseBoss(String bossId)
	{
		wantedBoss = bossId.equals(boss.getId()) ? null : bossId;
		actions.selectBoss(bossId);
	}

	/**
	 * Shows the Home page in place of a boss's tabs.
	 */
	void showHome()
	{
		homeShown = true;
		showPage();
	}

	/**
	 * Puts the page chosen (Home, or the boss's tab last open) under the dropdown.
	 */
	private void showPage()
	{
		tabGroup.setVisible(!homeShown);
		if (homeShown)
		{
			display.removeAll();
			display.add(homeTab);
			display.revalidate();
			display.repaint();
		}
		else
		{
			// Puts the tab's content back. The group does nothing for a tab it already has selected, which is the
			// case coming back from Home: then the content is put back here
			MaterialTab tab = tabGroup.getTab(selectedTab);
			if (!tabGroup.select(tab) || tab.getContent().getParent() != display)
			{
				display.removeAll();
				display.add(tab.getContent());
				display.revalidate();
				display.repaint();
			}
		}
		staleHeader = true;
		refreshHeader();
		refreshTab();
	}

	@Override
	public void onDeactivate()
	{
		active = false;
		timer.stop();
	}

	public void update(PanelState state)
	{
		this.state = state;
		boss = state.getBoss();
		wantedBoss = null;
		staleHeader = true;
		staleHome = true;
		Arrays.fill(staleTabs, true);
		refreshHeader();
		refreshTab();
	}

	private boolean onScreen()
	{
		return active || isShowing();
	}

	private void refreshHeader()
	{
		if (state == null || !staleHeader || !onScreen())
		{
			return;
		}
		staleHeader = false;
		shareButton.setEnabled(state.getLifetime() != null);
		// A boss's own: its share card, its variants and its beta note
		shareButton.setVisible(!homeShown);
		variantChips.setVisible(!homeShown);
		bossSelector.update(state.getBosses(), homeShown ? BossOption.HOME_ID : wantedBoss != null ? wantedBoss : boss.getId());
		variantChips.update(boss, state.getVariant());
		betaNote.setVisible(boss.isBeta() && !homeShown);
		readOnlyWarning.setVisible(state.isReadOnly());
		corruptWarning.setVisible(state.getCorruptBackup() != null);
		unsavedWarning.setVisible(state.isUnsaved());
		if (state.getCorruptBackup() != null)
		{
			corruptWarning.setText(Texts.get("TrackerPanel.6") + state.getCorruptBackup() + ".</html>");
		}
	}

	/**
	 * Shows the latest state on the page on screen, if it hasn't been yet.
	 */
	private void refreshTab()
	{
		if (state == null || !onScreen())
		{
			return;
		}
		if (homeShown)
		{
			if (staleHome)
			{
				staleHome = false;
				homeTab.update(state);
			}
			return;
		}
		if (!staleTabs[selectedTab])
		{
			return;
		}
		staleTabs[selectedTab] = false;
		switch (selectedTab)
		{
			case TRIP:
				currentTab.update(state, System.currentTimeMillis());
				break;
			case HISTORY:
				historyTab.update(state.getHistory(), state.getHistoryTotal(), state.getLifetime());
				break;
			default:
				lifetimeTab.update(state.getLifetime(), state.isReadOnly(), boss);
				break;
		}
	}

	/**
	 * Opens the History tab on a finished trip, expanded; older trips are paged in first if it isn't listed yet.
	 */
	private void showTrip(String tripId)
	{
		historyTab.reveal(tripId);
		actions.showTrip(tripId);
		selectTab(HISTORY);
	}

	/**
	 * The same from the Home page, where the trip can be any boss's: that boss is shown first, with every one of its
	 * trips (no chip left filtering them).
	 */
	private void showTrip(String bossId, String tripId)
	{
		if (state != null && state.getBoss().getId().equals(bossId))
		{
			if (state.getVariant() != null)
			{
				actions.selectVariant(null);
			}
		}
		else
		{
			chooseBoss(bossId);
		}
		showTrip(tripId);
	}

	/**
	 * Shows the boss's Trip tab, leaving Home: for when its area is entered and the panel is opened for you.
	 */
	public void showTripTab()
	{
		selectTab(TRIP);
	}

	/**
	 * Shows one of the boss's tabs by position ({@link #TRIP}, {@link #HISTORY}, {@link #LIFETIME}), leaving Home.
	 */
	void selectTab(int index)
	{
		selectedTab = index;
		homeShown = false;
		showPage();
	}

	public void shutDown()
	{
		timer.stop();
		noticeTimer.stop();
		homeTab.shutDown();
	}

	/**
	 * A short confirmation under the tabs that hides itself after a few seconds, e.g. "Copied to the clipboard".
	 */
	public void showNotice(String text)
	{
		notice.setText(text);
		notice.setVisible(true);
		noticeTimer.restart();
		revalidate();
	}

	public void showMessage(String title, String message, boolean error)
	{
		JOptionPane.showMessageDialog(this, message, title,
			error ? JOptionPane.ERROR_MESSAGE : JOptionPane.INFORMATION_MESSAGE);
	}

	private void confirmDelete(TripView trip)
	{
		if (confirm("Delete the trip from " + UiFormat.dateTime(trip.getStartedAt()) + "? This can't be undone.", "Delete trip"))
		{
			actions.deleteTrip(trip.getId());
		}
	}

	private void confirmClear()
	{
		if (confirm("Delete all " + boss.getDisplayName() + " trip history for this account? This can't be undone.",
			"Clear all history"))
		{
			actions.clearHistory();
		}
	}

	/**
	 * Asks a yes / no question with a warning sign.
	 *
	 * @return whether it was answered yes
	 */
	private boolean confirm(String message, String title)
	{
		return JOptionPane.showConfirmDialog(this, message, title, JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
			== JOptionPane.YES_OPTION;
	}

	/**
	 * A whole number typed in a dialog, separators allowed.
	 *
	 * @throws NumberFormatException when it isn't one from 0 to {@code max}
	 */
	private static int parseCount(String text, int max)
	{
		int count = Integer.parseInt(text.trim().replace(",", ""));
		if (count < 0 || count > max)
		{
			throw new NumberFormatException();
		}
		return count;
	}

	/**
	 * A dialog's contents, one under the other.
	 */
	private static JPanel form(Component... parts)
	{
		JPanel form = new JPanel(new GridLayout(0, 1, 0, 4));
		for (Component part : parts)
		{
			form.add(part);
		}
		return form;
	}

	/**
	 * Shows a form with OK and Cancel.
	 *
	 * @return whether it was answered OK
	 */
	private boolean ask(JPanel form, String title)
	{
		return JOptionPane.showConfirmDialog(this, form, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE)
			== JOptionPane.OK_OPTION;
	}

	private void promptGoal()
	{
		boolean goalRunning = state != null && state.getGoal() != null;
		JTextField target = new JTextField(goalRunning ? String.valueOf(state.getGoal().getTarget()) : "", 8);
		JComboBox<GoalStart> from = goalStartBox(goalRunning);
		if (!ask(form(new JLabel("How many " + boss.getDisplayName() + " kills is your goal? (0 removes it)"), target,
			new JLabel("Count kills from:"), from), "Set kill goal"))
		{
			return;
		}
		try
		{
			actions.setGoal(parseCount(target.getText(), 1_000_000), startedAt((GoalStart) from.getSelectedItem()));
		}
		catch (NumberFormatException e)
		{
			showMessage("Set kill goal", "Enter a whole number of kills, like 100.", true);
		}
	}

	/**
	 * The Reset button and the goal card's "Count from" menu: restart the goal's count from a chosen point.
	 */
	private void promptRestartGoal()
	{
		if (state == null || state.getGoal() == null)
		{
			return;
		}
		JComboBox<GoalStart> from = goalStartBox(false);
		if (ask(form(new JLabel("Count the goal's kills again from:"), from), "Reset kill goal"))
		{
			Long startedAt = startedAt((GoalStart) from.getSelectedItem());
			actions.restartGoalFrom(startedAt != null ? startedAt : System.currentTimeMillis());
		}
	}

	private JComboBox<GoalStart> goalStartBox(boolean goalRunning)
	{
		JComboBox<GoalStart> box = new JComboBox<>();
		for (GoalStart option : GoalStart.options(state, System.currentTimeMillis(), goalRunning))
		{
			box.addItem(option);
		}
		return box;
	}

	/**
	 * @return the chosen start, or null to keep a running goal's count (for a new goal, the tracker's default)
	 */
	private static Long startedAt(GoalStart choice)
	{
		switch (choice.getKind())
		{
			case NOW:
				return System.currentTimeMillis();
			case TRIP:
				return choice.getStartedAt();
			default:
				return null;
		}
	}

	/**
	 * The shown boss's luck figures, with its uniques; null before the history loads.
	 */
	private DrynessView dryness()
	{
		return state == null || state.getLifetime() == null ? null : state.getLifetime().getDryness();
	}

	/**
	 * Right-click on a History trip: how many people its uniques are split between (empty for none), starting at the
	 * split it has, or else its team's size.
	 */
	private void promptSplit(TripView trip)
	{
		int current = trip.getSplitSize() > 0 ? trip.getSplitSize() : trip.getTeamSize();
		Object answer = JOptionPane.showInputDialog(this, Texts.get("TrackerPanel.9"), "Split uniques",
			JOptionPane.PLAIN_MESSAGE, null, null, current > 1 ? String.valueOf(current) : "");
		if (answer == null)
		{
			return;
		}
		try
		{
			// Empty, or fewer than two, is no split
			String size = answer.toString().trim();
			actions.setTripSplit(trip.getId(), size.isEmpty() ? 0 : parseCount(size, Splits.MAX_SIZE));
		}
		catch (NumberFormatException e)
		{
			showMessage("Split uniques", "Enter a number of people from 2 to " + Splits.MAX_SIZE + ", or leave it empty.",
				true);
		}
	}

	/**
	 * Picks one of the shown boss's uniques as a teammate's drop on the trip.
	 */
	private void promptAddTeamDrop(TripView trip)
	{
		List<DrynessView.Drop> drops = dryness() == null ? null : dryness().getUniques();
		if (drops == null || drops.isEmpty())
		{
			showMessage("Teammate's drop", "This boss has no uniques to pick from.", false);
			return;
		}
		int picked = pick(Texts.get("TrackerPanel.10") + (trip.getSplitSize() > 0 ? "" : Texts.get("TrackerPanel.11")),
			"Teammate's drop", drops.stream().map(DrynessView.Drop::getName).toArray());
		if (picked >= 0)
		{
			actions.addTeamDrop(trip.getId(), drops.get(picked).getItemId());
		}
	}

	/**
	 * Picks one of the trip's teammates' drops to take off it, numbered as more than one can be the same item.
	 */
	private void promptRemoveTeamDrop(TripView trip)
	{
		List<String> drops = trip.getTeamDrops();
		int picked = pick("Which teammate's drop should be taken off this trip?", "Teammate's drop",
			IntStream.range(0, drops.size()).mapToObj(i -> (i + 1) + ". " + drops.get(i)).toArray());
		if (picked >= 0)
		{
			actions.removeTeamDrop(trip.getId(), picked);
		}
	}

	/**
	 * Asks for one of a list.
	 *
	 * @return the place of the one picked, or -1 when cancelled
	 */
	private int pick(String message, String title, Object[] options)
	{
		Object answer = JOptionPane.showInputDialog(this, message, title, JOptionPane.PLAIN_MESSAGE, null, options,
			options[0]);
		return answer == null ? -1 : Arrays.asList(options).indexOf(answer);
	}

	/**
	 * Uniques lost to a death on runs before tracking: pick one of the boss's uniques and how many, or clear them all.
	 */
	private void promptLostUniques()
	{
		DrynessView dryness = dryness();
		List<DrynessView.Drop> drops = dryness == null ? null : dryness.getUniques();
		if (drops == null || drops.isEmpty())
		{
			return;
		}
		StringBuilder entered = new StringBuilder();
		dryness.getPastLostUniques().forEach((itemId, count) ->
		{
			String name = drops.stream().filter(d -> d.getItemId() == itemId).map(DrynessView.Drop::getName).findFirst()
				.orElse("Item " + itemId);
			entered.append(entered.length() == 0 ? "" : ", ").append(count).append(" x ").append(name);
		});
		JComboBox<String> item = new JComboBox<>(drops.stream().map(DrynessView.Drop::getName).toArray(String[]::new));
		JSpinner count = new JSpinner(new SpinnerNumberModel(1, 1, 50, 1));
		JPanel form = form(new JLabel(Texts.get("TrackerPanel.12")
			+ (entered.length() == 0 ? "None entered yet." : "Entered: " + entered + ".") + "</html>"), item, count);
		String[] options = dryness.getPastLostUniques().isEmpty() ? new String[]{"Add", "Cancel"}
			: new String[]{"Add", "Clear all", "Cancel"};
		int choice = JOptionPane.showOptionDialog(this, form, "Uniques lost to a death", JOptionPane.DEFAULT_OPTION,
			JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
		if (choice == 0)
		{
			actions.addPastLostUnique(drops.get(item.getSelectedIndex()).getItemId(), (Integer) count.getValue());
		}
		else if (choice == 1 && options.length == 3)
		{
			actions.clearPastLostUniques();
		}
	}

	private void promptLastUniqueKc()
	{
		Integer entered = dryness() == null ? null : dryness().getEnteredLastUniqueKc();
		Object input = JOptionPane.showInputDialog(this,
			"At what " + boss.getDisplayName() + Texts.get("TrackerPanel.13"),
			"Last unique", JOptionPane.QUESTION_MESSAGE, null, null, entered == null ? "" : String.valueOf(entered));
		if (input == null)
		{
			return;
		}
		if (input.toString().trim().isEmpty())
		{
			actions.setLastUniqueKc(null);
			return;
		}
		try
		{
			actions.setLastUniqueKc(parseCount(input.toString(), 10_000_000));
		}
		catch (NumberFormatException e)
		{
			showMessage("Last unique", "Enter a kill count, like 1,234.", true);
		}
	}

	/**
	 * Tab content that fills the scroll pane's width and scrolls vertically.
	 */
	private static class ScrollableContent extends JPanel implements Scrollable
	{
		ScrollableContent()
		{
			super(new BorderLayout());
		}

		@Override
		public Dimension getPreferredScrollableViewportSize()
		{
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return Math.max(16, visibleRect.height - 16);
		}

		@Override
		public boolean getScrollableTracksViewportWidth()
		{
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight()
		{
			return false;
		}
	}
}
