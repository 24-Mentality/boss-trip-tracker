package com.bosstriptracker;

import javax.inject.Inject;
import com.bosstriptracker.boss.*;
import com.bosstriptracker.model.*;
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
import javax.inject.*;
import javax.swing.*;
import lombok.extern.slf4j.*;
import net.runelite.api.*;
import net.runelite.client.*;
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
public class BossTripTrackerPlugin extends Plugin
{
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
	protected void startUp() throws Exception
	{
		BossRegistry registry = BossRegistry.standard();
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

		store = new HistoryStore(gson, this::getPluginDirectory, executor);
		shareCardExporter = new ShareCardExporter(client, itemManager, spriteManager, imageCapture, chatMessageManager, executor);
		TripTracker tracker = new TripTracker(client, clientThread, config, new PriceService(itemManager), store,
			gson, executor, state ->
			{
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

	@Override
	protected void shutDown() throws Exception
	{
		overlayManager.remove(overlay);
		overlay = null;
		latestState = null;

		TripTracker tracker = tripTracker;
		ScheduledExecutorService historyExecutor = executor;
		eventBus.unregister(tracker);
		tripTracker = null;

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

		if (refreshesView(event.getKey()))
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
	 * typical Nex team size changes the luck numbers), except the panel's own remembered state.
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
		boolean open = config.openPanelOnEntry();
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

	/**
	 * Panel buttons. Runs on the Swing thread; file dialogs open here, IO runs on the executor and
	 * history access on the client thread.
	 */
	/**
	 * Copies and saves a Wrapped card, or says why there is none. Swing thread.
	 */
	private static void exportWrapped(Wrapped tracked, boolean year, WrappedPeriod period,
		TrackerPanel trackerPanel, ShareCardExporter exporter)
	{
		if (tracked == null)
		{
			trackerPanel.showMessage("Wrapped", tooFewTrips(period), false);
			return;
		}
		exporter.share(tracked, message -> trackerPanel.showMessage("Wrapped", message, false),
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

	private static final String NO_PRICES = Texts.get("BossTripTrackerPlugin.1");
	private static final String NO_RECORDS = Texts.get("BossTripTrackerPlugin.2");

	/**
	 * Copies and saves the all-time card, or says why there is none. Swing thread.
	 */
	private static void exportAllTime(AllTimePvm read, boolean priced,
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
		exporter.share(read, message -> trackerPanel.showMessage(AllTimePvm.TITLE, message, false),
			trackerPanel::showNotice);
	}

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
			boolean showName = config.shareShowName();
			clientThread.invokeLater(() ->
			{
				Wrapped tracked = tracker.wrapped(period, showName);
				SwingUtilities.invokeLater(() -> exportWrapped(tracked, year, period, trackerPanel, exporter));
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
			clientThread.invokeLater(() ->
			{
				boolean priced = tracker.pricesLoaded();
				AllTimePvm read = tracker.allTimePvm(showName);
				SwingUtilities.invokeLater(() -> exportAllTime(read, priced, trackerPanel, exporter));
			});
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

		private String fileStamp()
		{
			return EXPORT_STAMP.format(LocalDateTime.now());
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
