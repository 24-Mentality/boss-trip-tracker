package com.bosstriptracker.diagnostic;

import com.bosstriptracker.boss.BossRegistry;
import com.google.inject.Provides;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

/**
 * Development only: the diagnostic log used to work out a boss from the game's events. It lives with the tests, so
 * it is never part of the plugin itself; ./gradlew run loads it beside Boss Trip Tracker.
 */
@PluginDescriptor(
	name = "Boss Trip Tracker diagnostics",
	description = "Development only: logs boss related game events to diagnostic.log",
	// The log goes in ~/.runelite/plugin-data/boss-trip-tracker-diagnostics/
	internalName = DiagnosticConfig.GROUP,
	developerPlugin = true
)
public class DiagnosticPlugin extends Plugin
{
	@Inject
	private Client client;
	@Inject
	private ClientThread clientThread;
	@Inject
	private ItemManager itemManager;
	@Inject
	private ConfigManager configManager;
	@Inject
	private EventBus eventBus;
	@Inject
	private DiagnosticConfig config;

	private DiagnosticRecorder recorder;

	@Provides
	DiagnosticConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(DiagnosticConfig.class);
	}

	@Override
	protected void startUp()
	{
		DiagnosticRecorder started = new DiagnosticRecorder(client, itemManager, BossRegistry.standard(), configManager,
			this::getPluginDirectory);
		recorder = started;
		eventBus.register(started);
		boolean enabled = config.diagnosticMode();
		boolean everywhere = config.logEverywhere();
		clientThread.invokeLater(() ->
		{
			started.setLogEverywhere(everywhere);
			started.setEnabled(enabled);
		});
	}

	@Override
	protected void shutDown()
	{
		if (recorder != null)
		{
			eventBus.unregister(recorder);
			recorder.shutDown();
			recorder = null;
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		DiagnosticRecorder started = recorder;
		if (started == null || !DiagnosticConfig.GROUP.equals(event.getGroup()))
		{
			return;
		}
		boolean enabled = config.diagnosticMode();
		boolean everywhere = config.logEverywhere();
		clientThread.invokeLater(() ->
		{
			started.setLogEverywhere(everywhere);
			started.setEnabled(enabled);
		});
	}
}
