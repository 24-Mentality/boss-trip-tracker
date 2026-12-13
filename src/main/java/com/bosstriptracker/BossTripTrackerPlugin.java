package com.bosstriptracker;

import javax.inject.Inject;
import com.bosstriptracker.boss.*;
import com.bosstriptracker.persistence.*;
import com.bosstriptracker.pricing.*;
import com.bosstriptracker.tracking.*;
import com.bosstriptracker.ui.*;
import com.bosstriptracker.view.*;
import com.google.common.collect.*;
import com.google.gson.*;
import com.google.inject.*;
import java.awt.image.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import javax.swing.*;
import lombok.extern.slf4j.*;
import net.runelite.api.*;
import net.runelite.client.callback.*;
import net.runelite.client.chat.*;
import net.runelite.client.config.*;
import net.runelite.client.eventbus.*;
import net.runelite.client.events.*;
import net.runelite.client.game.*;
import net.runelite.client.plugins.*;
import net.runelite.client.ui.*;
import net.runelite.client.ui.overlay.*;
import net.runelite.client.util.*;

@Slf4j
@PluginDescriptor(
	name = "Boss Trip Tracker",
	description = "Net profit for every boss trip after supplies, weapon charges and deaths, with luck against drop rates, trip history and share cards.",
	tags = {"maggot", "king", "vampyrium", "nightmare", "phosani", "tob", "theatre", "fractured", "archive", "tfa", "vardorvis", "duke", "sucellus", "whisperer", "leviathan", "dt2", "vorkath", "muspah", "doom", "mokhaiotl", "delve", "nex", "colosseum", "fortis", "sol", "heredit", "yama", "oathplate", "raids", "loot", "profit", "supplies", "trip", "boss", "tracker"},
	internalName = "boss-trip-tracker"
)
public class BossTripTrackerPlugin extends Plugin {
	private static final DateTimeFormatter EXPORT_STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss");

	private static final Set<String> NO_REFRESH_KEYS = ImmutableSet.of("selectedBoss", "sectionStates");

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
	private BossTripTrackerConfig config;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ImageCapture imageCapture;


	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private OverlayManager overlayManager;
	private ScheduledExecutorService executor;
	/**
	 * The last session's IO executor, finishing its final save, for the next startUp to wait on.
	 */
	private ScheduledExecutorService retiringExecutor;
	private HistoryStore store;
	private TripTracker tripTracker;
	private TrackerPanel panel;
	private NavigationButton navigationButton;
	private ShareCardExporter shareCardExporter;
	private TrackerOverlay overlay;
	/**
	 * The latest panel state, for the overlays. Written and read on the client thread.
	 */
	private volatile PanelState latestState;

	@Override
	protected void startUp() throws Exception {
		var registry = BossRegistry.standard();
		executor = Executors.newSingleThreadScheduledExecutor(r -> {
			var thread = new Thread(r, "boss-trip-tracker-io");
			thread.setDaemon(true);
			return thread;
		});
		// After a quick off and on, nothing is read or written until the last session's final save is done
		IoHandover.after(retiringExecutor, executor);
		retiringExecutor = null;

		var sectionStates = new SectionStates(config.sectionStates(), config::setSectionStates);
		var trackerPanel = new TrackerPanel(itemManager, spriteManager, sectionStates, new Actions(), registry.first());
		panel = trackerPanel;

		store = new HistoryStore(gson, this::getPluginDirectory, executor);
		shareCardExporter = new ShareCardExporter(client, itemManager, spriteManager, imageCapture, chatMessageManager, executor);
		var tracker = new TripTracker(client, clientThread, config, new PriceService(itemManager), store,
			gson, executor, state -> {
				latestState = state;
				SwingUtilities.invokeLater(() -> trackerPanel.update(state));
			},
			this::lairEntered, configManager, registry);
		tripTracker = tracker;
		eventBus.register(tracker);
		clientThread.invokeLater(tracker::start);

		// Item icons load in the background and fill in once ready; ItemManager caches them
		overlay = new TrackerOverlay(this, config, () -> latestState, itemManager::getImage);
		overlayManager.add(overlay);

		var icon = ImageUtil.loadImageResource(getClass(), "panel_icon.png");
		navigationButton = NavigationButton.builder()
			.tooltip("Boss Trip Tracker")
			.icon(icon)
			.priority(7)
			.panel(trackerPanel)
			.build();
		clientToolbar.addNavigation(navigationButton);

		log.debug("Boss Trip Tracker started");
	}

	@Override
	protected void shutDown() throws Exception {
		overlayManager.remove(overlay);
		overlay = null;
		latestState = null;

		TripTracker tracker = tripTracker;
		ScheduledExecutorService historyExecutor = executor;
		eventBus.unregister(tracker);
		tripTracker = null;

		// The last save is made on the client thread, where the history lives; the executor then finishes the writes
		// already queued and stops. Nothing here waits for them.
		clientThread.invoke(() -> {
			tracker.shutDown();
			historyExecutor.shutdown();
		});
		retiringExecutor = historyExecutor;
		executor = null;
		store = null;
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
	public void onClientShutdown(ClientShutdown event) {
		TripTracker tracker = tripTracker;
		if (tracker == null) {
			return;
		}
		CompletableFuture<Void> saved = new CompletableFuture<>();
		clientThread.invoke(() -> tracker.finalSave(() -> saved.complete(null)));
		event.waitFor(saved);
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event) {
		if (TripTracker.isAllTimeRecordGroup(event.getGroup()) && event.getKey() != null) {
			// The core plugins save from their own threads; the tracker lives on the client thread
			String group = event.getGroup();
			String key = event.getKey();
			withTracker(tracker -> tracker.allTimeRecordsChanged(group, key));
			return;
		}
		if (!BossTripTrackerConfig.GROUP.equals(event.getGroup())) {
			return;
		}

		if (refreshesView(event.getKey())) {
			withTracker(TripTracker::refreshView);
		}
	}

	/**
	 * Runs an action on the client thread, where the tracker lives, unless the plugin has stopped.
	 */
	private void withTracker(Consumer<TripTracker> action) {
		TripTracker tracker = tripTracker;
		if (tracker != null) {
			clientThread.invokeLater(() -> action.accept(tracker));
		}
	}

	/**
	 * Whether a change to this setting should redraw the panel. Any setting may change what it shows (e.g. the
	 * typical Nex team size changes the luck numbers), except the panel's own remembered state.
	 */
	static boolean refreshesView(String key) {
		return key != null && !NO_REFRESH_KEYS.contains(key);
	}

	/**
	 * Called on the client thread when the player enters a tracked boss's area.
	 */
	private void lairEntered(BossDefinition boss) {
		// Otherwise the panel is left as it is: opened by hand during the trip, it shows the trip
		if (!config.openPanelOnEntry()) {
			return;
		}
		NavigationButton button = navigationButton;
		TrackerPanel trackerPanel = panel;
		SwingUtilities.invokeLater(() -> {
			if (button == null || trackerPanel == null) {
				return;
			}
			clientToolbar.openPanel(button);
			trackerPanel.showTripTab();
		});
	}

	/**
	 * Copies and saves a Wrapped card, or says why there is none. Swing thread.
	 */
	private static void exportWrapped(Wrapped tracked, WrappedPeriod period, Set<WrappedSection> hidden,
		TrackerPanel trackerPanel, ShareCardExporter exporter) {
		if (tracked == null) {
			trackerPanel.showMessage("Wrapped", tooFewTrips(period), false);
			return;
		}
		exporter.share(tracked.without(hidden), message -> trackerPanel.showMessage("Wrapped", message, false),
			trackerPanel::showNotice);
	}

	/**
	 * Why a period has no Wrapped card.
	 */
	private static String tooFewTrips(WrappedPeriod period) {
		return String.format(Texts.get("wrapped.tooFew"), period.isYear() ? "year" : "month", period.getMinTrips(),
			period.minKills());
	}

	/**
	 * A hidden setting: the sections left off the Wrapped and all-time cards, as {@link WrappedSection#save} writes them.
	 */
	private static final String WRAPPED_HIDDEN_KEY = "wrappedHidden";
	private static final String NO_PRICES = Texts.get("BossTripTrackerPlugin.1");
	private static final String NO_RECORDS = Texts.get("BossTripTrackerPlugin.2");

	/**
	 * Copies and saves the all-time card, or says why there is none. Swing thread.
	 */
	private static void exportAllTime(AllTimePvm read, boolean priced, Set<WrappedSection> hidden,
		TrackerPanel trackerPanel, ShareCardExporter exporter) {
		if (!priced) {
			trackerPanel.showMessage(AllTimePvm.TITLE, NO_PRICES, false);
			return;
		}
		if (read == null) {
			trackerPanel.showMessage(AllTimePvm.TITLE, NO_RECORDS, false);
			return;
		}
		exporter.share(read.without(hidden), message -> trackerPanel.showMessage(AllTimePvm.TITLE, message, false),
			trackerPanel::showNotice);
	}

	/**
	 * Panel buttons. Runs on the Swing thread; file dialogs open here, IO runs on the executor and
	 * history access on the client thread.
	 */
	private class Actions implements PanelActions {
		@Override
		public void deleteTrip(String tripId) {
			withTracker(tracker -> tracker.deleteTrip(tripId));
		}

		@Override
		public void setTripSplit(String tripId, int size) {
			withTracker(tracker -> tracker.setTripSplit(tripId, size));
		}

		@Override
		public void addTeamDrop(String tripId, int itemId) {
			withTracker(tracker -> tracker.addTeamDrop(tripId, itemId));
		}

		@Override
		public void removeTeamDrop(String tripId, int index) {
			withTracker(tracker -> tracker.removeTeamDrop(tripId, index));
		}

		@Override
		public void clearHistory() {
			withTracker(TripTracker::clearHistory);
		}

		@Override
		public void setGoal(int target, Long countFrom) {
			withTracker(tracker -> tracker.setGoal(target, countFrom));
		}

		@Override
		public void restartGoalFrom(long countFrom) {
			withTracker(tracker -> tracker.restartGoalFrom(countFrom));
		}

		@Override
		public void togglePause() {
			withTracker(TripTracker::togglePause);
		}

		@Override
		public void selectBoss(String bossId) {
			withTracker(tracker -> tracker.selectBoss(bossId));
		}

		@Override
		public void selectVariant(String variant) {
			withTracker(tracker -> tracker.selectVariant(variant));
		}

		@Override
		public void setLastUniqueKc(Integer killCount) {
			withTracker(tracker -> tracker.setLastUniqueKc(killCount));
		}

		@Override
		public void addPastLostUnique(int itemId, int count) {
			withTracker(tracker -> tracker.addPastLostUnique(itemId, count));
		}

		@Override
		public void clearPastLostUniques() {
			withTracker(TripTracker::clearPastLostUniques);
		}

		@Override
		public void shareCard() {
			TrackerPanel trackerPanel = panel;
			shareCardExporter.share(trackerPanel.getState(), config.shareShowName(), config.shareDetailed(),
				message -> trackerPanel.showMessage("Share card", message, false),
				trackerPanel::showNotice);
		}

		@Override
		public void shareWrapped(boolean year) {
			var today = LocalDate.now();
			shareWrapped(year ? WrappedPeriod.yearFor(today) : WrappedPeriod.monthFor(today), true);
		}

		@Override
		public void shareWrappedMonth(YearMonth month) {
			shareWrapped(WrappedPeriod.month(month), false);
		}

		private void shareWrapped(WrappedPeriod period, boolean fallback) {
			TrackerPanel trackerPanel = panel;
			ShareCardExporter exporter = shareCardExporter;
			boolean showName = config.shareShowName();
			var hidden = wrappedHidden();
			withTracker(tracker -> {
				if (!tracker.pricesLoaded()) {
					SwingUtilities.invokeLater(() -> trackerPanel.showMessage("Wrapped", NO_PRICES, false));
					return;
				}
				var tracked = tracker.wrapped(period, showName, fallback);
				SwingUtilities.invokeLater(() -> exportWrapped(tracked, period, hidden, trackerPanel, exporter));
			});
		}

		@Override
		public void shareAllTime() {
			TrackerPanel trackerPanel = panel;
			ShareCardExporter exporter = shareCardExporter;
			boolean showName = config.shareShowName();
			var hidden = wrappedHidden();
			withTracker(tracker -> {
				boolean priced = tracker.pricesLoaded();
				var read = tracker.allTimePvm(showName);
				SwingUtilities.invokeLater(() -> exportAllTime(read, priced, hidden, trackerPanel, exporter));
			});
		}

		@Override
		public Set<WrappedSection> wrappedHidden() {
			return WrappedSection.parse(configManager.getConfiguration(BossTripTrackerConfig.GROUP, WRAPPED_HIDDEN_KEY));
		}

		@Override
		public void setWrappedHidden(Set<WrappedSection> hidden) {
			// Nothing to save when the choice is the one a card starts with
			String saved = WrappedSection.save(hidden);
			if (saved.isEmpty()) {
				configManager.unsetConfiguration(BossTripTrackerConfig.GROUP, WRAPPED_HIDDEN_KEY);
			}
			else {
				configManager.setConfiguration(BossTripTrackerConfig.GROUP, WRAPPED_HIDDEN_KEY, saved);
			}
		}

		@Override
		public void showTrip(String tripId) {
			withTracker(tracker -> tracker.showTrip(tripId));
		}

		@Override
		public void readScreenshots(java.awt.Component parent) {
			if (JOptionPane.showConfirmDialog(parent, Texts.get("screenshots.consent"), "Import local records",
				JOptionPane.OK_CANCEL_OPTION, JOptionPane.INFORMATION_MESSAGE) != JOptionPane.OK_OPTION) {
				return;
			}
			List<Filepath> chosen = new Filepath.Chooser().setIsOpen().setAcceptsDirectories().setFileHidingEnabled(false)
				.setDialogTitle(Texts.get("screenshots.title")).showDialog(parent);
			if (chosen == null || chosen.isEmpty()) {
				return;
			}
			TrackerPanel trackerPanel = panel;
			withTracker(tracker -> tracker.readScreenshots(chosen.get(0),
				message -> SwingUtilities.invokeLater(() -> trackerPanel.showMessage("Local records", message, false))));
		}

		@Override
		public void exportCsv() {
			// Only the shown boss's trips
			export("Export trips", panel.getBoss().getFileSlug() + "-trips-" + EXPORT_STAMP.format(LocalDateTime.now())
				+ ".csv", "CSV files", "csv", TripTracker::exportCsv);
		}

		private void export(String title, String fileName, String filterName, String extension,
			Function<TripTracker, Supplier<String>> content) {
			List<Filepath> chosen = new Filepath.Chooser()
				.setIsSave()
				.setDialogTitle(title)
				.setFileName(fileName)
				.addExtensionFilter(filterName, extension)
				.setDefaultExtension(extension)
				.showDialog(panel);
			// Null when the dialog is cancelled
			if (chosen == null || chosen.isEmpty()) {
				return;
			}

			var file = chosen.get(0);
			TrackerPanel trackerPanel = panel;
			HistoryStore historyStore = store;
			withTracker(tracker -> {
				var data = content.apply(tracker);
				if (data == null) {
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
	BossTripTrackerConfig provideConfig(ConfigManager configManager) {
		return configManager.getConfig(BossTripTrackerConfig.class);
	}
}
