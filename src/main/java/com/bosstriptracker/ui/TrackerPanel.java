package com.bosstriptracker.ui;

import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.persistence.ImportSanitizer;
import com.bosstriptracker.view.BossOption;
import com.bosstriptracker.view.PanelState;
import com.bosstriptracker.view.ProfitGoalView;
import com.bosstriptracker.view.Splits;
import com.bosstriptracker.view.TripView;
import com.bosstriptracker.view.DrynessView;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.ScrollPaneConstants;
import javax.swing.SpinnerNumberModel;
import javax.swing.Timer;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.http.api.item.ItemPrice;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.materialtabs.MaterialTab;
import net.runelite.client.ui.components.materialtabs.MaterialTabGroup;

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
	static final int TABS = 3;

	private final ItemManager itemManager;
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
	private final JLabel valueNote = new JLabel();
	private BossDefinition boss;
	private final JLabel shareButton = new JLabel(new CameraIcon(ColorScheme.LIGHT_GRAY_COLOR));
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

	public TrackerPanel(ItemManager itemManager, SectionStates sectionStates, PanelActions actions, BossDefinition initialBoss)
	{
		this(itemManager, null, sectionStates, actions, initialBoss);
	}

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

		this.itemManager = itemManager;
		this.actions = actions;
		ItemIcons icons = ItemIcons.of(itemManager, spriteManager);
		homeTab = new HomePanel(icons, actions, sectionStates, () -> promptProfitGoal(actions),
			(bossId, tripId) -> showTrip(bossId, tripId, actions),
			bossId ->
			{
				chooseBoss(bossId);
				selectTab(LIFETIME);
			});
		currentTab = new CurrentTripPanel(itemManager, sectionStates, () -> promptGoal(actions), actions::togglePause,
			() -> promptRestartGoal(actions), () -> promptLastUniqueKc(actions),
			() -> promptLostUniques(actions), recapActions(actions));
		historyTab = new HistoryPanel(itemManager, sectionStates, trip -> confirmDelete(trip, actions::deleteTrip),
			actions::showMoreHistory, trip -> promptTags(trip, actions), actions::selectTag, new TripCard.SplitMenu()
			{
				@Override
				public void split(TripView trip)
				{
					promptSplit(trip, actions);
				}

				@Override
				public void addTeamDrop(TripView trip)
				{
					promptAddTeamDrop(trip, actions);
				}

				@Override
				public void removeTeamDrop(TripView trip)
				{
					promptRemoveTeamDrop(trip, actions);
				}
			}, recapActions(actions));
		lifetimeTab = new LifetimePanel(itemManager, sectionStates, actions, () -> confirmClear(actions::clearHistory),
			tripId -> showTrip(tripId, actions), tag ->
			{
				actions.selectTag(tag);
				selectTab(HISTORY);
			});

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

		readOnlyWarning.setFont(FontManager.getRunescapeSmallFont());
		readOnlyWarning.setForeground(UiFormat.LOSS);
		readOnlyWarning.setText("<html>History could not be loaded or is from a newer version. Changes will not be saved.</html>");
		readOnlyWarning.setVisible(false);
		readOnlyWarning.setBorder(BorderFactory.createEmptyBorder(0, 8, 4, 8));
		corruptWarning.setFont(FontManager.getRunescapeSmallFont());
		corruptWarning.setForeground(UiFormat.LOSS);
		corruptWarning.setVisible(false);
		corruptWarning.setBorder(BorderFactory.createEmptyBorder(0, 8, 4, 8));
		corruptWarning.setAlignmentX(LEFT_ALIGNMENT);
		unsavedWarning.setFont(FontManager.getRunescapeSmallFont());
		unsavedWarning.setForeground(UiFormat.LOSS);
		unsavedWarning.setText("<html>Your trip history couldn't be saved (is the disk full, or the plugin's data folder"
			+ " read-only?). It's being tried again; nothing is lost while the client stays open.</html>");
		unsavedWarning.setVisible(false);
		unsavedWarning.setBorder(BorderFactory.createEmptyBorder(0, 8, 4, 8));
		unsavedWarning.setAlignmentX(LEFT_ALIGNMENT);

		bossSelector = new BossSelector(itemManager, icons, this::chosen);
		variantChips = new VariantChips(actions::selectVariant);
		JPanel header = new JPanel(new BorderLayout());
		header.setOpaque(false);
		header.setBorder(BorderFactory.createEmptyBorder(6, 5, 0, 5));
		shareButton.setDisabledIcon(new CameraIcon(UiFormat.MUTED_TEXT.darker()));
		shareButton.setToolTipText("Share card: copies an image of this boss's stats to your clipboard, ready to paste"
			+ " into Discord, and saves it to your screenshots folder, in Boss Trip Tracker under the boss's name");
		shareButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		shareButton.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 2));
		shareButton.setEnabled(false);
		shareButton.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (shareButton.isEnabled() && e.getButton() == MouseEvent.BUTTON1)
				{
					actions.shareCard();
				}
			}
		});
		betaNote.setFont(FontManager.getRunescapeSmallFont());
		betaNote.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		betaNote.setBorder(BorderFactory.createEmptyBorder(3, 3, 0, 3));
		betaNote.setToolTipText("<html>This boss was built from game logs and the OSRS Wiki, but hasn't been checked through a"
			+ " whole trip in game yet.<br>Its tracking and numbers may be off.</html>");
		betaNote.setVisible(false);
		valueNote.setFont(FontManager.getRunescapeSmallFont());
		valueNote.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		valueNote.setBorder(BorderFactory.createEmptyBorder(3, 3, 0, 3));
		valueNote.setToolTipText(UiFormat.tooltip("Set by Value items at in Configuration → Display (Automatic uses high"
			+ " alchemy value on an ironman). With high alchemy, supplies and fees stay at the GE price recorded. Your"
			+ " saved history keeps the recorded prices either way."));
		valueNote.setVisible(false);
		JPanel notes = new JPanel(new BorderLayout());
		notes.setOpaque(false);
		notes.add(betaNote, BorderLayout.NORTH);
		notes.add(valueNote, BorderLayout.SOUTH);
		JPanel underSelector = new JPanel(new BorderLayout());
		underSelector.setOpaque(false);
		underSelector.add(notes, BorderLayout.NORTH);
		underSelector.add(variantChips, BorderLayout.CENTER);
		header.add(bossSelector, BorderLayout.CENTER);
		header.add(shareButton, BorderLayout.EAST);
		header.add(underSelector, BorderLayout.SOUTH);

		JPanel north = new JPanel(new BorderLayout());
		north.setOpaque(false);
		north.add(header, BorderLayout.NORTH);
		north.add(tabs, BorderLayout.CENTER);
		notice.setFont(FontManager.getRunescapeSmallFont());
		notice.setForeground(UiFormat.PROFIT);
		notice.setBorder(BorderFactory.createEmptyBorder(0, 8, 4, 8));
		notice.setAlignmentX(LEFT_ALIGNMENT);
		notice.setVisible(false);
		readOnlyWarning.setAlignmentX(LEFT_ALIGNMENT);
		noticeTimer.setRepeats(false);
		JPanel messages = new JPanel();
		messages.setLayout(new BoxLayout(messages, BoxLayout.Y_AXIS));
		messages.setOpaque(false);
		messages.add(notice);
		messages.add(readOnlyWarning);
		messages.add(corruptWarning);
		messages.add(unsavedWarning);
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
		if (state != null)
		{
			for (BossOption option : state.getBosses())
			{
				if (option.isLive())
				{
					return option.getId();
				}
			}
		}
		return null;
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

	boolean isHomeShown()
	{
		return homeShown;
	}

	/**
	 * Puts the page chosen (Home, or the boss's tab last open) under the dropdown.
	 */
	private void showPage()
	{
		if (tabGroup.isVisible() == homeShown)
		{
			tabGroup.setVisible(!homeShown);
		}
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
		if (shareButton.isVisible() == homeShown)
		{
			shareButton.setVisible(!homeShown);
		}
		if (variantChips.isVisible() == homeShown)
		{
			variantChips.setVisible(!homeShown);
		}
		bossSelector.update(state.getBosses(), homeShown ? BossOption.HOME_ID : wantedBoss != null ? wantedBoss : boss.getId());
		variantChips.update(boss, state.getVariant());
		boolean beta = boss.isBeta() && !homeShown;
		if (betaNote.isVisible() != beta)
		{
			betaNote.setVisible(beta);
		}
		UiFormat.setText(valueNote, state.getValueNote() == null ? "" : state.getValueNote());
		if (valueNote.isVisible() != (state.getValueNote() != null))
		{
			valueNote.setVisible(state.getValueNote() != null);
		}
		readOnlyWarning.setVisible(state.isReadOnly());
		corruptWarning.setVisible(state.getCorruptBackup() != null);
		unsavedWarning.setVisible(state.isUnsaved());
		if (state.getCorruptBackup() != null)
		{
			corruptWarning.setText("<html>Part of your trip history couldn't be read. Everything readable was loaded; the"
				+ " unreadable files are kept in the plugin's data folder: " + state.getCorruptBackup() + ".</html>");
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
				historyTab.update(state.getHistory(), state.getHistoryTotal(), state.getLifetime(), state.getTags(),
					state.getTagFilter());
				break;
			default:
				lifetimeTab.update(state.getLifetime(), state.isReadOnly(), boss);
				break;
		}
	}

	/**
	 * The latest state shown, for the share card; null before the first update.
	 */
	/**
	 * Asks for the profit goal: a GP amount or an item's name; empty removes it.
	 */
	private void promptProfitGoal(PanelActions actions)
	{
		ProfitGoalView goal = state == null ? null : state.getProfitGoal();
		String current = goal == null ? "" : goal.getItemName() != null ? goal.getItemName() : String.valueOf(goal.getTarget());
		Object answer = JOptionPane.showInputDialog(this, "A GP amount (250m, 1.5b) or the name of an item to save for.\n"
				+ "It counts the net profit of every boss's trips from now on. Leave empty to remove the goal.",
			"Profit goal", JOptionPane.PLAIN_MESSAGE, null, null, current);
		if (answer == null)
		{
			return;
		}
		String text = answer.toString().trim();
		if (text.isEmpty())
		{
			actions.setProfitGoal(0, 0);
			return;
		}
		Long gp = GpInput.parse(text);
		if (gp != null)
		{
			actions.setProfitGoal(gp, 0);
			return;
		}
		List<ItemPrice> found = itemManager == null ? java.util.Collections.emptyList() : itemManager.search(text);
		ItemPrice item = pickItem(found, text);
		if (item == null && found.size() > 1)
		{
			List<ItemPrice> offered = found.subList(0, Math.min(found.size(), 15));
			Object picked = JOptionPane.showInputDialog(this, "Which item?", "Profit goal", JOptionPane.QUESTION_MESSAGE, null,
				offered.stream().map(ItemPrice::getName).toArray(), offered.get(0).getName());
			item = picked == null ? null : offered.stream().filter(i -> i.getName().equals(picked)).findFirst().orElse(null);
			if (picked == null)
			{
				return;
			}
		}
		if (item == null || item.getPrice() <= 0)
		{
			showMessage("Profit goal", "Enter a GP amount like 250m, or the name of an item traded on the Grand Exchange.", true);
			return;
		}
		actions.setProfitGoal(0, item.getId());
	}

	/**
	 * @return the item named exactly (any case), or the only one found; null when the name is ambiguous or unknown
	 */
	static ItemPrice pickItem(List<ItemPrice> found, String name)
	{
		for (ItemPrice item : found)
		{
			if (item.getName().equalsIgnoreCase(name.trim()))
			{
				return item;
			}
		}
		return found.size() == 1 ? found.get(0) : null;
	}

	/**
	 * Asks for a trip's tags, separated by commas.
	 */
	private void promptTags(TripView trip, PanelActions actions)
	{
		Object answer = JOptionPane.showInputDialog(this, "Tags for this trip, separated by commas (up to "
				+ ImportSanitizer.MAX_TAGS + ", " + ImportSanitizer.MAX_TAG_LENGTH + " characters each).\nLeave empty to remove them.",
			"Trip tags", JOptionPane.PLAIN_MESSAGE, null, null, String.join(", ", trip.getTags()));
		if (answer != null)
		{
			actions.setTripTags(trip.getId(), parseTags(answer.toString()));
		}
	}

	private void promptSplit(TripView trip, PanelActions actions)
	{
		int current = trip.getSplitSize() > 0 ? trip.getSplitSize() : trip.getTeamSize();
		Object answer = JOptionPane.showInputDialog(this, "Split this trip's uniques between how many people, you included?\n"
				+ "Your uniques and your teammates' then count for your share of their value.\n"
				+ "Leave empty (or 1) for no split. Split tracking is new: check its numbers against your own.",
			"Split uniques", JOptionPane.PLAIN_MESSAGE, null, null, current > 1 ? String.valueOf(current) : "");
		if (answer == null)
		{
			return;
		}
		Integer size = parseSplitSize(answer.toString());
		if (size == null)
		{
			JOptionPane.showMessageDialog(this, "Enter a number of people from 2 to " + Splits.MAX_SIZE + ", or leave it empty.",
				"Split uniques", JOptionPane.WARNING_MESSAGE);
			return;
		}
		actions.setTripSplit(trip.getId(), size);
	}

	/**
	 * @return the number of people, 0 for no split, or null if the text is neither
	 */
	private static DeathRecapPanel.Actions recapActions(PanelActions actions)
	{
		return new DeathRecapPanel.Actions()
		{
			@Override
			public void shareRecap(com.bosstriptracker.view.DeathRecapView recap)
			{
				actions.shareRecap(recap);
			}

			@Override
			public void showReplay(com.bosstriptracker.view.DeathRecapView recap)
			{
				actions.showReplay(recap);
			}
		};
	}

	static Integer parseSplitSize(String text)
	{
		String digits = text.trim();
		if (digits.isEmpty())
		{
			return 0;
		}
		try
		{
			int size = Integer.parseInt(digits);
			return size < 0 || size > Splits.MAX_SIZE ? null : size < 2 ? 0 : size;
		}
		catch (NumberFormatException e)
		{
			return null;
		}
	}

	private void promptAddTeamDrop(TripView trip, PanelActions actions)
	{
		PanelState shown = state;
		Map<Integer, String> uniques = shown == null ? java.util.Collections.emptyMap() : shown.getUniqueNames();
		if (uniques.isEmpty())
		{
			JOptionPane.showMessageDialog(this, "This boss has no uniques to pick from.", "Teammate's drop",
				JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		List<Integer> ids = new java.util.ArrayList<>(uniques.keySet());
		Object[] names = uniques.values().toArray();
		Object answer = JOptionPane.showInputDialog(this, "Which unique did a teammate get on this trip?\n"
				+ "Only the item is kept, at its price now, never whose it was."
				+ (trip.getSplitSize() > 0 ? "" : "\nIt counts towards your profit once the trip is split (Split uniques...)."),
			"Teammate's drop", JOptionPane.PLAIN_MESSAGE, null, names, names[0]);
		if (answer != null)
		{
			actions.addTeamDrop(trip.getId(), ids.get(java.util.Arrays.asList(names).indexOf(answer)));
		}
	}

	private void promptRemoveTeamDrop(TripView trip, PanelActions actions)
	{
		Object[] drops = new Object[trip.getTeamDrops().size()];
		for (int i = 0; i < drops.length; i++)
		{
			drops[i] = (i + 1) + ". " + trip.getTeamDrops().get(i);
		}
		Object answer = JOptionPane.showInputDialog(this, "Which teammate's drop should be taken off this trip?",
			"Teammate's drop", JOptionPane.PLAIN_MESSAGE, null, drops, drops[0]);
		if (answer != null)
		{
			actions.removeTeamDrop(trip.getId(), java.util.Arrays.asList(drops).indexOf(answer));
		}
	}

	static List<String> parseTags(String text)
	{
		List<String> tags = ImportSanitizer.cleanTags(java.util.Arrays.asList(text.split(",")));
		return tags == null ? java.util.Collections.emptyList() : tags;
	}

	/**
	 * Opens the History tab on a finished trip, expanded; older trips are paged in first if it isn't listed yet.
	 */
	private void showTrip(String tripId, PanelActions actions)
	{
		historyTab.reveal(tripId);
		actions.showTrip(tripId);
		selectTab(HISTORY);
	}

	/**
	 * The same from the Home page, where the trip can be any boss's: that boss is shown first, with every one of its
	 * trips (no chip or tag left filtering them).
	 */
	private void showTrip(String bossId, String tripId, PanelActions actions)
	{
		if (state != null && state.getBoss().getId().equals(bossId))
		{
			if (state.getVariant() != null)
			{
				actions.selectVariant(null);
			}
			if (state.getTagFilter() != null)
			{
				actions.selectTag(null);
			}
		}
		else
		{
			chooseBoss(bossId);
		}
		showTrip(tripId, actions);
	}

	public PanelState getState()
	{
		return state;
	}

	/**
	 * The boss shown in the tabs.
	 */
	public BossDefinition getBoss()
	{
		return boss;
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

	/**
	 * Developer mode only: adds the diagnostic log switches to the Lifetime tab.
	 */
	public void showDeveloperTools(boolean diagnosticMode, boolean logEverywhere, Consumer<Boolean> setDiagnosticMode,
		Consumer<Boolean> setLogEverywhere)
	{
		lifetimeTab.addDeveloperTools(diagnosticMode, logEverywhere, setDiagnosticMode, setLogEverywhere);
	}

	public void showMessage(String title, String message, boolean error)
	{
		JOptionPane.showMessageDialog(this, message, title,
			error ? JOptionPane.ERROR_MESSAGE : JOptionPane.INFORMATION_MESSAGE);
	}

	public boolean confirm(String title, String message)
	{
		return JOptionPane.showConfirmDialog(this, message, title, JOptionPane.YES_NO_OPTION,
			JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
	}

	private void confirmDelete(TripView trip, Consumer<String> onDeleteTrip)
	{
		int choice = JOptionPane.showConfirmDialog(this,
			"Delete the trip from " + UiFormat.dateTime(trip.getStartedAt()) + "? This can't be undone.",
			"Delete trip", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
		if (choice == JOptionPane.YES_OPTION)
		{
			onDeleteTrip.accept(trip.getId());
		}
	}

	private void promptGoal(PanelActions actions)
	{
		boolean goalRunning = state != null && state.getGoal() != null;
		JTextField target = new JTextField(goalRunning ? String.valueOf(state.getGoal().getTarget()) : "", 8);
		JComboBox<GoalStart> from = goalStartBox(goalRunning);
		JPanel form = new JPanel(new GridLayout(0, 1, 0, 4));
		form.add(new JLabel("How many " + boss.getDisplayName() + " kills is your goal? (0 removes it)"));
		form.add(target);
		form.add(new JLabel("Count kills from:"));
		form.add(from);
		if (JOptionPane.showConfirmDialog(this, form, "Set kill goal", JOptionPane.OK_CANCEL_OPTION,
			JOptionPane.QUESTION_MESSAGE) != JOptionPane.OK_OPTION)
		{
			return;
		}
		try
		{
			int kills = Integer.parseInt(target.getText().trim().replace(",", ""));
			if (kills < 0 || kills > 1_000_000)
			{
				throw new NumberFormatException();
			}
			actions.setGoal(kills, startedAt((GoalStart) from.getSelectedItem()));
		}
		catch (NumberFormatException e)
		{
			showMessage("Set kill goal", "Enter a whole number of kills, like 100.", true);
		}
	}

	/**
	 * The Reset button and the goal card's "Count from" menu: restart the goal's count from a chosen point.
	 */
	private void promptRestartGoal(PanelActions actions)
	{
		if (state == null || state.getGoal() == null)
		{
			return;
		}
		JComboBox<GoalStart> from = goalStartBox(false);
		JPanel form = new JPanel(new GridLayout(0, 1, 0, 4));
		form.add(new JLabel("Count the goal's kills again from:"));
		form.add(from);
		if (JOptionPane.showConfirmDialog(this, form, "Reset kill goal", JOptionPane.OK_CANCEL_OPTION,
			JOptionPane.QUESTION_MESSAGE) == JOptionPane.OK_OPTION)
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
	 * Uniques lost to a death on runs before tracking: pick one of the boss's uniques and how many, or clear them all.
	 */
	private void promptLostUniques(PanelActions actions)
	{
		if (state == null || state.getLifetime() == null || state.getLifetime().getDryness() == null)
		{
			return;
		}
		DrynessView dryness = state.getLifetime().getDryness();
		List<DrynessView.Drop> drops = dryness.getUniques();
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
		JPanel form = new JPanel(new GridLayout(0, 1, 0, 4));
		form.add(new JLabel("<html>A unique a run's reward screen showed and a death took before you claimed was still"
			+ " rolled, so luck counts it.<br>Tracked runs are counted on their own; add any from before tracking.<br><br>"
			+ (entered.length() == 0 ? "None entered yet." : "Entered: " + entered + ".") + "</html>"));
		form.add(item);
		form.add(count);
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

	private void promptLastUniqueKc(PanelActions actions)
	{
		Integer entered = state == null || state.getLifetime() == null ? null
			: state.getLifetime().getDryness().getEnteredLastUniqueKc();
		Object input = JOptionPane.showInputDialog(this,
			"At what " + boss.getDisplayName() + " kill count did you get your last unique?\n"
				+ "Your dry streak counts from there unless the plugin tracks a newer unique.\n"
				+ "Leave it empty to clear it.",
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
			int killCount = Integer.parseInt(input.toString().trim().replace(",", ""));
			if (killCount < 0 || killCount > 10_000_000)
			{
				throw new NumberFormatException();
			}
			actions.setLastUniqueKc(killCount);
		}
		catch (NumberFormatException e)
		{
			showMessage("Last unique", "Enter a kill count, like 1,234.", true);
		}
	}

	private void confirmClear(Runnable onClearHistory)
	{
		int choice = JOptionPane.showConfirmDialog(this,
			"Delete all " + boss.getDisplayName() + " trip history for this account? This can't be undone.",
			"Clear all history", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
		if (choice == JOptionPane.YES_OPTION)
		{
			onClearHistory.run();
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
