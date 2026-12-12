package com.bosstriptracker;

import com.bosstriptracker.diagnostic.DiagnosticPlugin;
import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class BossTripTrackerPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(BossTripTrackerPlugin.class, DiagnosticPlugin.class);
		RuneLite.main(args);
	}
}
