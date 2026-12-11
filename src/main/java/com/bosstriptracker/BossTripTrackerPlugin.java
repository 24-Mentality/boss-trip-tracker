package com.bosstriptracker;

import com.google.common.collect.ImmutableSet;
import com.google.gson.Gson;
import com.google.inject.Provides;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.BossRegistry;
import com.bosstriptracker.diagnostic.DiagnosticRecorder;
import com.bosstriptracker.model.AccountHistory;
import com.bosstriptracker.persistence.DeathRecapStore;
import com.bosstriptracker.persistence.HistoryStore;
import com.bosstriptracker.persistence.IoHandover;
import com.bosstriptracker.pricing.PriceService;
import com.bosstriptracker.tracking.DeathReplay;
import com.bosstriptracker.tracking.TripTracker;
import com.bosstriptracker.ui.CardPreviews;
import com.bosstriptracker.ui.PanelActions;
import com.bosstriptracker.ui.SectionStates;
import com.bosstriptracker.ui.ShareCardExporter;
import com.bosstriptracker.ui.TrackerOverlay;
import com.bosstriptracker.view.DeathRecapView;
import com.bosstriptracker.view.PanelOnEntry;
import com.bosstriptracker.view.PanelState;
import com.bosstriptracker.view.AllTimePvm;
import com.bosstriptracker.view.CardShape;
import com.bosstriptracker.view.Wrapped;
import com.bosstriptracker.view.WrappedPeriod;
import com.bosstriptracker.view.WrappedSection;
import com.bosstriptracker.ui.TrackerPanel;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.inject.Inject;
import javax.inject.Named;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ClientShutdown;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.DrawManager;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.LinkBrowser;
import net.runelite.client.util.Filepath;
import net.runelite.client.util.ImageCapture;
import net.runelite.client.util.ImageUtil;

@Slf4j
@PluginDescriptor(
	name = "Boss Trip Tracker",
	description = "Net profit for every boss trip after supplies, weapon charges and deaths, with luck against drop rates, trip history and share cards.",
	tags = {"maggot", "king", "vampyrium", "nightmare", "phosani", "tob", "theatre", "fractured", "archive", "tfa", "vardorvis", "duke", "sucellus", "whisperer", "leviathan", "dt2", "vorkath", "muspah", "doom", "mokhaiotl", "delve", "nex", "colosseum", "fortis", "sol", "heredit", "yama", "oathplate", "raids", "loot", "profit", "supplies", "trip", "boss", "tracker"},
	internalName = "boss-trip-tracker"
)
public class BossTripTrackerPlugin extends Plugin
{
	private static final DateTimeFormatter EXPORT_STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss");

	private static final Set<String> NO_REFRESH_KEYS = ImmutableSet.of("selectedBoss", "sectionStates", "diagnosticMode",
		"diagnosticLogEverywhere");

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private EventBus eventBus;

	@Inject
	private ItemManager itemManager;

	@Inject
	private SpriteManager spriteManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private Gson gson;

	@Inject
	private Notifier notifier;

	@Inject
	private BossTripTrackerConfig config;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ImageCapture imageCapture;

	@Inject
	private DrawManager drawManager;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	@Named("developerMode")
	private boolean developerMode;

	private DiagnosticRecorder diagnosticRecorder;
	private ScheduledExecutorService executor;
	/**
	 * The last session's IO executor, finishing its final save, for the next startUp to wait on.
	 */
	private ScheduledExecutorService retiringExecutor;
	private HistoryStore store;
	private DeathRecapStore recapStore;
	private ExecutorService replayExecutor;
	private TripTracker tripTracker;
	private TrackerPanel panel;
	private NavigationButton navigationButton;
	private ShareCardExporter shareCardExporter;
	private TrackerOverlay overlay;
	private ScheduledFuture<?> screenshotFuture;
	/**
	 * The latest panel state, for the overlays. Written and read on the client thread.
	 */
	private volatile PanelState latestState;

	@Override
	protected void startUp() throws Exception
	{
		migrateSettings();
		migrateOverlaySettings();
		// The Classic luck card was removed: its setting does nothing now
		configManager.unsetConfiguration(BossTripTrackerConfig.GROUP, "luckCardStyle");
		migrateMergeReentries();
		BossRegistry registry = BossRegistry.standard();
		// The diagnostic log is only for collecting data during development (./gradlew run passes --developer-mode)
		if (developerMode)
		{
			DiagnosticRecorder recorder = new DiagnosticRecorder(client, itemManager, registry, configManager,
				this::getPluginDirectory);
			diagnosticRecorder = recorder;
			eventBus.register(recorder);
			boolean diagnosticMode = config.diagnosticMode();
			boolean everywhere = config.diagnosticLogEverywhere();
			clientThread.invokeLater(() ->
			{
				recorder.setLogEverywhere(everywhere);
				recorder.setEnabled(diagnosticMode);
			});
		}

		executor = Executors.newSingleThreadScheduledExecutor(r ->
		{
			Thread thread = new Thread(r, "boss-trip-tracker-io");
			thread.setDaemon(true);
			return thread;
		});
		// After a quick off and on, nothing is read or written until the last session's final save is done
		IoHandover.after(retiringExecutor, executor);
		retiringExecutor = null;

		SectionStates sectionStates = new SectionStates(config.sectionStates(), config::setSectionStates);
		TrackerPanel trackerPanel = new TrackerPanel(itemManager, spriteManager, sectionStates, new Actions(), registry.first());
		panel = trackerPanel;
		if (developerMode)
		{
			trackerPanel.showDeveloperTools(config.diagnosticMode(), config.diagnosticLogEverywhere(),
				on -> configManager.setConfiguration(BossTripTrackerConfig.GROUP, "diagnosticMode", on),
				on -> configManager.setConfiguration(BossTripTrackerConfig.GROUP, "diagnosticLogEverywhere", on));
		}

		store = new HistoryStore(gson, this::getPluginDirectory, executor);
		shareCardExporter = new ShareCardExporter(client, itemManager, spriteManager, imageCapture, chatMessageManager, executor);
		recapStore = new DeathRecapStore(gson, this::getPluginDirectory, executor);
		// Death replays are scaled and encoded on a thread of their own, so a save never waits behind one
		replayExecutor = Executors.newSingleThreadExecutor(r ->
		{
			Thread thread = new Thread(r, "boss-trip-tracker-replay");
			thread.setDaemon(true);
			return thread;
		});
		TripTracker tracker = new TripTracker(client, clientThread, config, new PriceService(itemManager), store,
			recapStore, new DeathReplay(drawManager, replayExecutor), gson, executor, state ->
			{
				latestState = state;
				SwingUtilities.invokeLater(() -> trackerPanel.update(state));
			},
			message -> notifier.notify(config.alertNotification(), message),
			this::notableDrop, this::lairEntered, configManager, registry);
		tripTracker = tracker;
		eventBus.register(tracker);
		clientThread.invokeLater(tracker::start);

		// Item icons load in the background and fill in once ready; ItemManager caches them
		overlay = new TrackerOverlay(this, config, () -> latestState, itemManager::getImage);
		overlayManager.add(overlay);

		BufferedImage icon = ImageUtil.loadImageResource(getClass(), "panel_icon.png");
		navigationButton = NavigationButton.builder()
			.tooltip("Boss Trip Tracker")
			.icon(icon)
			.priority(7)
			.panel(trackerPanel)
			.build();
		clientToolbar.addNavigation(navigationButton);

		log.debug("Boss Trip Tracker started");
	}

	/**
	 * Copies settings saved under the plugin's former config group (Maggot King Trip Tracker) to the current one,
	 * once, without overwriting anything already set here.
	 */
	private void migrateSettings()
	{
		String group = BossTripTrackerConfig.GROUP;
		if (configManager.getConfiguration(group, "settingsMigrated") != null)
		{
			return;
		}
		String legacy = BossTripTrackerConfig.LEGACY_GROUP;
		int copied = 0;
		for (String fullKey : configManager.getConfigurationKeys(legacy + "."))
		{
			String key = fullKey.substring(legacy.length() + 1);
			String value = configManager.getConfiguration(legacy, key);
			if (value != null && configManager.getConfiguration(group, key) == null)
			{
				configManager.setConfiguration(group, key, value);
				copied++;
			}
		}
		configManager.setConfiguration(group, "settingsMigrated", "true");
		if (copied > 0)
		{
			log.info("Copied {} settings from the {} config group", copied, legacy);
		}
	}

	/**
	 * "Merge re-entries" and its window were folded into the outside grace period: if they were on, the grace period
	 * keeps at least that window.
	 */
	private void migrateMergeReentries()
	{
		String group = BossTripTrackerConfig.GROUP;
		String merge = configManager.getConfiguration(group, "mergeReentries");
		String window = configManager.getConfiguration(group, "mergeWindowMinutes");
		if (merge == null && window == null)
		{
			return;
		}
		if (Boolean.parseBoolean(merge))
		{
			int minutes = window == null ? 5 : Integer.parseInt(window);
			if (minutes > config.outsideGraceMinutes())
			{
				configManager.setConfiguration(group, "outsideGraceMinutes", Math.min(30, minutes));
			}
		}
		configManager.unsetConfiguration(group, "mergeReentries");
		configManager.unsetConfiguration(group, "mergeWindowMinutes");
	}

	/**
	 * Converts the overlay settings from before the three-row layout (a Show toggle and a stat per goal, trip and
	 * profit row), once: the rows that were shown keep their stats, in the same order.
	 */
	private void migrateOverlaySettings()
	{
		String group = BossTripTrackerConfig.GROUP;
		String[][] oldRows = {{"overlayShowGoal", "overlayGoalRow"}, {"overlayShowTrip", "overlayTripRow"}, {"overlayShowLoot", "overlayLootRow"}};
		boolean any = false;
		List<OverlayStat> shown = new ArrayList<>();
		for (String[] oldRow : oldRows)
		{
			String show = configManager.getConfiguration(group, oldRow[0]);
			String stat = configManager.getConfiguration(group, oldRow[1]);
			any |= show != null || stat != null;
			if (Boolean.parseBoolean(show))
			{
				try
				{
					shown.add(stat == null ? OverlayStat.valueOf(defaultOldStat(oldRow[1])) : OverlayStat.valueOf(stat));
				}
				catch (IllegalArgumentException e)
				{
					log.warn("Unknown overlay stat {} for {}", stat, oldRow[1]);
				}
			}
		}
		if (!any)
		{
			return;
		}
		if (!shown.isEmpty())
		{
			saveOverlayRows(new OverlayRows(true, shown.get(0),
				shown.size() > 1 ? OverlayOptionalStat.of(shown.get(1)) : OverlayOptionalStat.NOTHING,
				shown.size() > 2 ? OverlayOptionalStat.of(shown.get(2)) : OverlayOptionalStat.NOTHING));
		}
		for (String[] oldRow : oldRows)
		{
			configManager.unsetConfiguration(group, oldRow[0]);
			configManager.unsetConfiguration(group, oldRow[1]);
		}
		log.info("Converted the overlay settings to rows: {}", shown);
	}

	private static String defaultOldStat(String oldKey)
	{
		switch (oldKey)
		{
			case "overlayGoalRow":
				return "KILLS_PER_HOUR";
			case "overlayTripRow":
				return "CURRENT_KILL";
			default:
				return "NET_PROFIT";
		}
	}

	private void saveOverlayRows(OverlayRows rows)
	{
		String group = BossTripTrackerConfig.GROUP;
		configManager.setConfiguration(group, "overlayEnabled", rows.isEnabled());
		configManager.setConfiguration(group, "overlayRow1", rows.getRow1());
		configManager.setConfiguration(group, "overlayRow2", rows.getRow2());
		configManager.setConfiguration(group, "overlayRow3", rows.getRow3());
	}

	/**
	 * A unique or pet: save the share card and/or a window screenshot a few seconds later, once the panel and
	 * RuneLite's Loot Tracker have caught up. Client thread.
	 */
	private void notableDrop(BossDefinition boss)
	{
		if (!config.screenshotShareCard() && !config.screenshotWindow())
		{
			return;
		}
		if (screenshotFuture != null && !screenshotFuture.isDone())
		{
			// Already waiting: one set of images covers drops that come together
			return;
		}
		String bossName = boss.getDisplayName();
		try
		{
			screenshotFuture = executor.schedule(() -> SwingUtilities.invokeLater(() ->
			{
				ShareCardExporter exporter = shareCardExporter;
				if (exporter == null)
				{
					return;
				}
				if (config.screenshotShareCard())
				{
					exporter.saveAutomatically(latestState, config.shareShowName(), config.shareDetailed());
				}
				if (config.screenshotWindow())
				{
					exporter.saveWindow(drawManager, bossName);
				}
			}), config.screenshotDelaySeconds(), TimeUnit.SECONDS);
		}
		catch (RejectedExecutionException e)
		{
			// Shutting down
		}
	}

	@Override
	protected void shutDown() throws Exception
	{
		if (screenshotFuture != null)
		{
			screenshotFuture.cancel(false);
			screenshotFuture = null;
		}
		overlayManager.remove(overlay);
		overlay = null;
		latestState = null;

		TripTracker tracker = tripTracker;
		ScheduledExecutorService historyExecutor = executor;
		eventBus.unregister(tracker);
		tripTracker = null;

		if (diagnosticRecorder != null)
		{
			eventBus.unregister(diagnosticRecorder);
			diagnosticRecorder.shutDown();
			diagnosticRecorder = null;
		}

		// The last save is made on the client thread, where the history lives; the executor then finishes the writes
		// already queued and stops. Nothing here waits for them.
		clientThread.invoke(() ->
		{
			tracker.shutDown();
			historyExecutor.shutdown();
		});
		retiringExecutor = historyExecutor;
		executor = null;
		store = null;
		recapStore = null;
		if (replayExecutor != null)
		{
			replayExecutor.shutdownNow();
			replayExecutor = null;
		}
		shareCardExporter = null;

		clientToolbar.removeNavigation(navigationButton);
		navigationButton = null;
		panel.shutDown();
		panel = null;

		log.debug("Boss Trip Tracker stopped");
	}

	/**
	 * RuneLite doesn't shut plugins down when the client closes: save the open trip and have the client wait for
	 * the write.
	 */
	@Subscribe
	public void onClientShutdown(ClientShutdown event)
	{
		TripTracker tracker = tripTracker;
		if (tracker == null)
		{
			return;
		}
		CompletableFuture<Void> saved = new CompletableFuture<>();
		clientThread.invoke(() -> tracker.finalSave(() -> saved.complete(null)));
		event.waitFor(saved);
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (TripTracker.isAllTimeRecordGroup(event.getGroup()) && event.getKey() != null)
		{
			// The core plugins save from their own threads; the tracker lives on the client thread
			TripTracker tracker = tripTracker;
			String group = event.getGroup();
			String key = event.getKey();
			if (tracker != null)
			{
				clientThread.invokeLater(() -> tracker.allTimeRecordsChanged(group, key));
			}
			return;
		}
		if (!BossTripTrackerConfig.GROUP.equals(event.getGroup()))
		{
			return;
		}

		DiagnosticRecorder recorder = diagnosticRecorder;
		if ("diagnosticMode".equals(event.getKey()))
		{
			boolean diagnosticMode = config.diagnosticMode();
			if (recorder != null)
			{
				clientThread.invokeLater(() -> recorder.setEnabled(diagnosticMode));
			}
		}
		else if ("diagnosticLogEverywhere".equals(event.getKey()))
		{
			boolean everywhere = config.diagnosticLogEverywhere();
			if (recorder != null)
			{
				clientThread.invokeLater(() -> recorder.setLogEverywhere(everywhere));
			}
		}
		else if (refreshesView(event.getKey()))
		{
			TripTracker tracker = tripTracker;
			if (tracker != null)
			{
				clientThread.invokeLater(tracker::refreshView);
			}
		}
	}

	/**
	 * Whether a change to this setting should redraw the panel. Any setting may change what it shows (e.g. the
	 * typical Theatre of Blood team size changes the luck numbers), except the panel's own remembered state and the
	 * diagnostic log switches.
	 */
	static boolean refreshesView(String key)
	{
		return key != null && !NO_REFRESH_KEYS.contains(key);
	}

	/**
	 * Called on the client thread when the player enters a tracked boss's area.
	 */
	private void lairEntered(BossDefinition boss)
	{
		boolean open = PanelOnEntry.opens(config.openPanelOnEntry(), panelOnEntryOff(), boss.getId());
		NavigationButton button = navigationButton;
		TrackerPanel trackerPanel = panel;
		SwingUtilities.invokeLater(() ->
		{
			if (button == null || trackerPanel == null)
			{
				return;
			}
			// Otherwise the panel is left as it is: opened by hand during the trip, it shows the trip
			if (open)
			{
				clientToolbar.openPanel(button);
				trackerPanel.showTripTab();
			}
		});
	}

	private Set<String> panelOnEntryOff()
	{
		return PanelOnEntry.parse(configManager.getConfiguration(BossTripTrackerConfig.GROUP, PANEL_ON_ENTRY_OFF_KEY));
	}

	/**
	 * Panel buttons. Runs on the Swing thread; file dialogs open here, IO runs on the executor and
	 * history access on the client thread.
	 */
	/**
	 * Copies and saves a Wrapped card, or says why there is none. Swing thread.
	 */
	private static void exportWrapped(Wrapped tracked, boolean year, WrappedPeriod period, Set<WrappedSection> hidden, CardShape shape,
		boolean tiles, TrackerPanel trackerPanel, ShareCardExporter exporter)
	{
		if (tracked == null)
		{
			trackerPanel.showMessage("Wrapped", tooFewTrips(period), false);
			return;
		}
		exporter.share(tracked.without(hidden).withDropTiles(tiles), shape, message -> trackerPanel.showMessage("Wrapped", message, false),
			trackerPanel::showNotice);
	}

	/**
	 * Why a period has no Wrapped card.
	 */
	private static String tooFewTrips(WrappedPeriod period)
	{
		return "Not enough tracked yet: a " + (period.isYear() ? "year" : "month") + " needs " + period.getMinTrips()
			+ " finished trips across your bosses.";
	}

	private static final String NO_PRICES = "RuneLite's prices haven't loaded yet, so the loot can't be valued. Try again in a moment.";
	private static final String NO_RECORDS = "Log in first. The card is made from the boss kill counts and loot RuneLite's Chat"
		+ " Commands and Loot Tracker plugins have saved for the account, and it has none yet.";

	/**
	 * Copies and saves the all-time card, or says why there is none. Swing thread.
	 */
	private static void exportAllTime(AllTimePvm read, boolean priced, Set<WrappedSection> hidden, CardShape shape, boolean tiles,
		TrackerPanel trackerPanel, ShareCardExporter exporter)
	{
		if (!priced)
		{
			trackerPanel.showMessage(AllTimePvm.TITLE, NO_PRICES, false);
			return;
		}
		if (read == null)
		{
			trackerPanel.showMessage(AllTimePvm.TITLE, NO_RECORDS, false);
			return;
		}
		exporter.share(read.without(hidden).withDropTiles(tiles), shape, message -> trackerPanel.showMessage(AllTimePvm.TITLE, message, false),
			trackerPanel::showNotice);
	}

	/**
	 * A hidden setting: the sections left off the Wrapped and all-time cards, by name.
	 */
	private static final String WRAPPED_HIDDEN_KEY = "wrappedHidden";
	/**
	 * A hidden setting: those cards' shape, by name; unset for a wide card.
	 */
	private static final String WRAPPED_SHAPE_KEY = "wrappedShape";
	/**
	 * A hidden setting: "true" when the most valuable drops are drawn as tiles on the Wrapped and all-time cards; unset
	 * for the list. Permanent once released.
	 */
	private static final String DROPS_AS_TILES_KEY = "dropsAsTiles";
	/**
	 * A hidden setting: "true" when Home lists its most valuable drops; unset for tiles. Permanent once released.
	 */
	private static final String HOME_DROPS_AS_LIST_KEY = "homeDropsAsList";
	/**
	 * A hidden setting: the ids of the bosses that don't open the panel when their area is entered; unset when every
	 * boss does.
	 */
	private static final String PANEL_ON_ENTRY_OFF_KEY = "panelOnEntryOff";

	private class Actions implements PanelActions
	{
		@Override
		public void deleteTrip(String tripId)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(() -> tracker.deleteTrip(tripId));
		}

		@Override
		public void setProfitGoal(long targetGp, int itemId)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(() -> tracker.setProfitGoal(targetGp, itemId));
		}

		@Override
		public void setTripSplit(String tripId, int size)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(() -> tracker.setTripSplit(tripId, size));
		}

		@Override
		public void addTeamDrop(String tripId, int itemId)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(() -> tracker.addTeamDrop(tripId, itemId));
		}

		@Override
		public void removeTeamDrop(String tripId, int index)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(() -> tracker.removeTeamDrop(tripId, index));
		}

		@Override
		public void setTripTags(String tripId, java.util.List<String> tags)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(() -> tracker.setTripTags(tripId, tags));
		}

		@Override
		public void selectTag(String tag)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(() -> tracker.selectTag(tag));
		}

		@Override
		public void showMoreHistory()
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(tracker::showMoreHistory);
		}

		@Override
		public void clearHistory()
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(tracker::clearHistory);
		}

		@Override
		public void setGoal(int target, Long countFrom)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(() -> tracker.setGoal(target, countFrom));
		}

		@Override
		public void restartGoalFrom(long countFrom)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(() -> tracker.restartGoalFrom(countFrom));
		}

		@Override
		public void togglePause()
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(tracker::togglePause);
		}

		@Override
		public void selectBoss(String bossId)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(() -> tracker.selectBoss(bossId));
		}

		@Override
		public boolean openPanelOnEntry()
		{
			return config.openPanelOnEntry();
		}

		@Override
		public Set<String> panelOnEntryOff()
		{
			return BossTripTrackerPlugin.this.panelOnEntryOff();
		}

		@Override
		public void setPanelOnEntryOff(Set<String> bossIds)
		{
			String saved = PanelOnEntry.save(bossIds);
			if (saved.isEmpty())
			{
				configManager.unsetConfiguration(BossTripTrackerConfig.GROUP, PANEL_ON_ENTRY_OFF_KEY);
			}
			else
			{
				configManager.setConfiguration(BossTripTrackerConfig.GROUP, PANEL_ON_ENTRY_OFF_KEY, saved);
			}
		}

		@Override
		public void selectVariant(String variant)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(() -> tracker.selectVariant(variant));
		}

		@Override
		public void setLastUniqueKc(Integer killCount)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(() -> tracker.setLastUniqueKc(killCount));
		}

		@Override
		public void addPastLostUnique(int itemId, int count)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(() -> tracker.addPastLostUnique(itemId, count));
		}

		@Override
		public void clearPastLostUniques()
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(tracker::clearPastLostUniques);
		}

		@Override
		public void shareCard()
		{
			TrackerPanel trackerPanel = panel;
			shareCardExporter.share(trackerPanel.getState(), config.shareShowName(), config.shareDetailed(),
				message -> trackerPanel.showMessage("Share card", message, false),
				trackerPanel::showNotice);
		}

		@Override
		public void shareWrapped(boolean year)
		{
			LocalDate today = LocalDate.now();
			shareWrapped(year ? WrappedPeriod.yearFor(today) : WrappedPeriod.monthFor(today));
		}

		@Override
		public void shareWrappedMonth(YearMonth month)
		{
			shareWrapped(WrappedPeriod.month(month));
		}

		@Override
		public boolean dropsAsTiles()
		{
			return Boolean.parseBoolean(configManager.getConfiguration(BossTripTrackerConfig.GROUP, DROPS_AS_TILES_KEY));
		}

		@Override
		public void setDropsAsTiles(boolean tiles)
		{
			if (tiles)
			{
				configManager.setConfiguration(BossTripTrackerConfig.GROUP, DROPS_AS_TILES_KEY, "true");
			}
			else
			{
				configManager.unsetConfiguration(BossTripTrackerConfig.GROUP, DROPS_AS_TILES_KEY);
			}
		}

		@Override
		public boolean homeDropsAsTiles()
		{
			return !Boolean.parseBoolean(configManager.getConfiguration(BossTripTrackerConfig.GROUP, HOME_DROPS_AS_LIST_KEY));
		}

		@Override
		public void setHomeDropsAsTiles(boolean tiles)
		{
			if (tiles)
			{
				configManager.unsetConfiguration(BossTripTrackerConfig.GROUP, HOME_DROPS_AS_LIST_KEY);
			}
			else
			{
				configManager.setConfiguration(BossTripTrackerConfig.GROUP, HOME_DROPS_AS_LIST_KEY, "true");
			}
		}

		private void shareWrapped(WrappedPeriod period)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			TrackerPanel trackerPanel = panel;
			ShareCardExporter exporter = shareCardExporter;
			boolean year = period.isYear();
			boolean tiles = dropsAsTiles();
			boolean showName = config.shareShowName();
			Set<WrappedSection> hidden = wrappedHidden();
			CardShape shape = wrappedShape();
			clientThread.invokeLater(() ->
			{
				Wrapped tracked = tracker.wrapped(period, showName);
				SwingUtilities.invokeLater(() -> exportWrapped(tracked, year, period, hidden, shape, tiles, trackerPanel, exporter));
			});
		}

		@Override
		public void previewCards(YearMonth month, Consumer<CardPreviews> then)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			ShareCardExporter exporter = shareCardExporter;
			boolean showName = config.shareShowName();
			clientThread.invokeLater(() ->
			{
				LocalDate today = LocalDate.now();
				WrappedPeriod yearPeriod = WrappedPeriod.yearFor(today);
				WrappedPeriod monthPeriod = month == null ? WrappedPeriod.monthFor(today) : WrappedPeriod.month(month);
				Wrapped year = tracker.wrapped(yearPeriod, showName);
				Wrapped monthCard = tracker.wrapped(monthPeriod, showName);
				boolean priced = tracker.pricesLoaded();
				AllTimePvm allTime = priced ? tracker.allTimePvm(showName) : null;
				CardPreviews previews = new CardPreviews(year, tooFewTrips(yearPeriod), monthCard, tooFewTrips(monthPeriod), allTime,
					priced ? NO_RECORDS : NO_PRICES);
				SwingUtilities.invokeLater(() -> exporter.loadIcons(previews, () -> then.accept(previews)));
			});
		}

		@Override
		public void shareAllTime()
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			TrackerPanel trackerPanel = panel;
			ShareCardExporter exporter = shareCardExporter;
			boolean showName = config.shareShowName();
			Set<WrappedSection> hidden = wrappedHidden();
			CardShape shape = wrappedShape();
			boolean tiles = dropsAsTiles();
			clientThread.invokeLater(() ->
			{
				boolean priced = tracker.pricesLoaded();
				AllTimePvm read = tracker.allTimePvm(showName);
				SwingUtilities.invokeLater(() -> exportAllTime(read, priced, hidden, shape, tiles, trackerPanel, exporter));
			});
		}

		@Override
		public Set<WrappedSection> wrappedHidden()
		{
			return WrappedSection.parse(configManager.getConfiguration(BossTripTrackerConfig.GROUP, WRAPPED_HIDDEN_KEY));
		}

		@Override
		public void setWrappedHidden(Set<WrappedSection> hidden)
		{
			// Nothing to save when the choice is the one a card starts with
			String saved = WrappedSection.save(hidden);
			if (saved.isEmpty())
			{
				configManager.unsetConfiguration(BossTripTrackerConfig.GROUP, WRAPPED_HIDDEN_KEY);
			}
			else
			{
				configManager.setConfiguration(BossTripTrackerConfig.GROUP, WRAPPED_HIDDEN_KEY, saved);
			}
		}

		@Override
		public CardShape wrappedShape()
		{
			return CardShape.parse(configManager.getConfiguration(BossTripTrackerConfig.GROUP, WRAPPED_SHAPE_KEY));
		}

		@Override
		public void setWrappedShape(CardShape shape)
		{
			if (shape == CardShape.WIDE)
			{
				configManager.unsetConfiguration(BossTripTrackerConfig.GROUP, WRAPPED_SHAPE_KEY);
			}
			else
			{
				configManager.setConfiguration(BossTripTrackerConfig.GROUP, WRAPPED_SHAPE_KEY, shape.name());
			}
		}

		@Override
		public void shareRecap(DeathRecapView recap)
		{
			TrackerPanel trackerPanel = panel;
			shareCardExporter.share(recap, message -> trackerPanel.showMessage("Death recap", message, false),
				trackerPanel::showNotice);
		}

		@Override
		public void showReplay(DeathRecapView recap)
		{
			String path = recap.getReplayPath();
			if (path != null)
			{
				// The folder the file is in
				int end = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
				LinkBrowser.open(end > 0 ? path.substring(0, end) : path);
			}
		}

		@Override
		public void showTrip(String tripId)
		{
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			clientThread.invokeLater(() -> tracker.showTrip(tripId));
		}

		@Override
		public void exportCsv()
		{
			// Only the shown boss's trips
			export("Export trips", panel.getBoss().getFileSlug() + "-trips-" + fileStamp() + ".csv", "CSV files", "csv",
				TripTracker::exportCsv);
		}

		@Override
		public void exportJson()
		{
			// Every boss on this account
			export("Export history", "boss-trip-tracker-history-" + fileStamp() + ".json", "JSON files", "json",
				TripTracker::exportJson);
		}

		private String fileStamp()
		{
			return EXPORT_STAMP.format(LocalDateTime.now());
		}

		@Override
		public void importJson()
		{
			List<Filepath> chosen = new Filepath.Chooser()
				.setIsOpen()
				.setAcceptsFiles()
				.setDialogTitle("Import history")
				.addExtensionFilter("JSON files", "json")
				.showDialog(panel);
			// Null when the dialog is cancelled
			if (chosen == null || chosen.isEmpty())
			{
				return;
			}

			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			TrackerPanel trackerPanel = panel;
			store.readHistoryFile(chosen.get(0), tracker.knownBossIds(), (decoded, leftOut, error) ->
			{
				if (error != null)
				{
					SwingUtilities.invokeLater(() -> trackerPanel.showMessage("Import history", error, true));
					return;
				}
				AccountHistory imported = decoded.getHistory();
				clientThread.invokeLater(() ->
				{
					String described = tracker.describeImport(imported);
					String description = described.startsWith("!") || leftOut == 0 ? described
						: described + " " + leftOut + (leftOut == 1 ? " entry" : " entries")
						+ " in the file couldn't be read and will be left out.";
					SwingUtilities.invokeLater(() ->
					{
						if (description.startsWith("!"))
						{
							trackerPanel.showMessage("Import history", description.substring(1), true);
						}
						else if (trackerPanel.confirm("Import history", description))
						{
							clientThread.invokeLater(() -> tracker.importHistory(imported, decoded.getSourceVersion()));
						}
					});
				});
			});
		}

		private void export(String title, String fileName, String filterName, String extension,
			Function<TripTracker, Supplier<String>> content)
		{
			List<Filepath> chosen = new Filepath.Chooser()
				.setIsSave()
				.setDialogTitle(title)
				.setFileName(fileName)
				.addExtensionFilter(filterName, extension)
				.setDefaultExtension(extension)
				.showDialog(panel);
			// Null when the dialog is cancelled
			if (chosen == null || chosen.isEmpty())
			{
				return;
			}

			Filepath file = chosen.get(0);
			TripTracker tracker = tripTracker;
			if (tracker == null)
			{
				// The plugin has stopped
				return;
			}
			TrackerPanel trackerPanel = panel;
			HistoryStore historyStore = store;
			clientThread.invokeLater(() ->
			{
				Supplier<String> data = content.apply(tracker);
				if (data == null)
				{
					SwingUtilities.invokeLater(() -> trackerPanel.showMessage(title, "Log in first.", true));
					return;
				}
				historyStore.writeFile(file, data, error -> SwingUtilities.invokeLater(() -> trackerPanel.showMessage(title,
					error == null ? "Saved to " + file.getFileName() : "Couldn't save the file: " + error.getMessage(),
					error != null)));
			});
		}
	}

	@Provides
	BossTripTrackerConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(BossTripTrackerConfig.class);
	}
}
