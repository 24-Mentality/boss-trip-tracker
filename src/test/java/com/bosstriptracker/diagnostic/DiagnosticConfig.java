package com.bosstriptracker.diagnostic;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(DiagnosticConfig.GROUP)
public interface DiagnosticConfig extends Config
{
	String GROUP = "boss-trip-tracker-diagnostics";

	@ConfigItem(
		keyName = "diagnosticMode",
		name = "Diagnostic mode",
		description = "Append boss related game events (chat, clicks, inventory changes, loot) to diagnostic.log in this"
			+ " plugin's data folder. Other players' names are written as PLAYER1, PLAYER2 and so on.",
		position = 0
	)
	default boolean diagnosticMode()
	{
		return true;
	}

	@ConfigItem(
		keyName = "logEverywhere",
		name = "Log everywhere",
		description = "Record everywhere instead of only around tracked bosses, to collect the data for a new boss.",
		position = 1
	)
	default boolean logEverywhere()
	{
		return false;
	}
}
