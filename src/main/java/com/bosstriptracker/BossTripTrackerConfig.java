package com.bosstriptracker;

import net.runelite.client.config.*;

@ConfigGroup(BossTripTrackerConfig.GROUP)
public interface BossTripTrackerConfig extends Config {
	/**
	 * Kept from when the plugin only tracked the Maggot King, so saved settings carry over.
	 */
	String GROUP = "bosstriptracker";

	@ConfigSection(name = "Trips", description = "When trips start and end", position = 0)
	String tripsSection = "trips";

	@ConfigSection(name = "Charges", description = "Charged item costs", position = 3)
	String chargesSection = "charges";

	@ConfigSection(name = "Display", description = "Side panel options", position = 5)
	String displaySection = "display";

	@ConfigSection(name = "Overlay", description = "Kill goals, trip times and profit", position = 6)
	String overlaySection = "overlay";

	@ConfigSection(name = "Theatre of Blood", description = "Settings that only apply to the Theatre of Blood", position = 1)
	String theatreSection = "theatreOfBlood";

	@ConfigSection(name = "Nex", description = "Settings that only apply to Nex", position = 2)
	String nexSection = "nex";

	@ConfigItem(keyName = "logoutGraceMinutes", name = "Logout grace period",
		description = "Resume a trip if you log back in at the boss within this time.",
		section = tripsSection, position = 0)
	@Range(max = 60)
	@Units(Units.MINUTES)
	default int logoutGraceMinutes() {
		return 5;
	}

	@ConfigItem(keyName = "countPreEntrySupplies", name = "Count supplies used before entry",
		description = "Include supplies and spells used up to 60 seconds before entering.",
		section = tripsSection, position = 3)
	default boolean countPreEntrySupplies() {
		return true;
	}

	@ConfigItem(keyName = "idlePauseSeconds", name = "Idle pause after",
		description = "Pause trip and goal timers after this long without damage. Resume on your next hit. Zero disables it. Raids never pause.",
		section = tripsSection, position = 4)
	@Range(max = 600)
	@Units(Units.SECONDS)
	default int idlePauseSeconds() {
		return 30;
	}

	@ConfigItem(keyName = "outsideGraceMinutes", name = "Outside grace period",
		description = "Keep the trip paused just outside the boss area for this long. Zero ends it immediately.",
		section = tripsSection, position = 5)
	@Range(max = 30)
	@Units(Units.MINUTES)
	default int outsideGraceMinutes() {
		return 5;
	}

	@ConfigItem(keyName = "autoResumeOnAttack", name = "Auto-resume when I attack",
		description = "Resume a manually paused trip on damage.",
		section = tripsSection, position = 6)
	default boolean autoResumeOnAttack() {
		return true;
	}

	@ConfigItem(keyName = "splitByDefault", name = "Split team trips by default",
		description = "Split team uniques equally by default. Right-click a History card to adjust the split. Luck stays personal.",
		section = tripsSection, position = 7)
	default boolean splitByDefault() {
		return false;
	}

	@ConfigItem(keyName = "tobPastTeamSize", name = "Typical team size for past raids",
		description = "Assumed team size for historical Theatre loot. Tracked raids use actual sizes.",
		section = theatreSection, position = 0)
	@Range(min = 1, max = 5)
	default int tobPastTeamSize() {
		return 4;
	}

	@ConfigItem(keyName = "nexPastTeamSize", name = "Typical team size for past kills",
		description = "Assume equal shares for historical Nex loot. Tracked kills use your actual share.",
		section = nexSection, position = 0)
	@Range(min = 1, max = 80)
	default int nexPastTeamSize() {
		return 4;
	}

	@ConfigItem(keyName = "tomePage", name = "Tome of fire pages",
		description = "Page used to price 20 Tome of fire charges.",
		section = chargesSection, position = 0)
	default TomePage tomePage() {
		return TomePage.SEARING;
	}

	@ConfigItem(keyName = "eyeOfAyakCharge", name = "Eye of Ayak charged with",
		description = "Charge material for the Eye of Ayak, one charge per cast.",
		section = chargesSection, position = 1)
	default EyeOfAyakCharge eyeOfAyakCharge() {
		return EyeOfAyakCharge.DEMON_TEARS;
	}

	@ConfigItem(keyName = "blowpipeDarts", name = "Blowpipe darts",
		description = "Price blowpipe darts after ammunition savings.",
		section = chargesSection, position = 2)
	default BlowpipeDart blowpipeDarts() {
		return BlowpipeDart.DRAGON;
	}

	@ConfigItem(keyName = "openPanelOnEntry", name = "Open panel on entry",
		description = "Open the Trip tab when you enter a tracked boss area.",
		section = displaySection, position = 0)
	default boolean openPanelOnEntry() {
		return true;
	}

	@ConfigItem(keyName = "shareShowName", name = "Show my name on share cards",
		description = "Show your display name on share cards.",
		section = displaySection, position = 3)
	default boolean shareShowName() {
		return true;
	}

	@ConfigItem(keyName = "shareDetailed", name = "Detailed share card",
		description = "Include drop chances and your last five trips.",
		section = displaySection, position = 4)
	default boolean shareDetailed() {
		return false;
	}

	@ConfigItem(keyName = "overlayEnabled", name = "Show overlay",
		description = "Show the boss icon and up to three stats. Alt+drag to move.",
		section = overlaySection, position = 0)
	default boolean overlayEnabled() {
		return false;
	}

	@ConfigItem(keyName = "overlayRow1", name = "Row 1",
		description = "Goal and trip stats require a goal or trip. Current kill times from spawn and shows your last time between kills. Luck uses the Luck card tier.",
		section = overlaySection, position = 1)
	default OverlayStat overlayRow1() {
		return OverlayStat.KILLS_PER_HOUR;
	}

	@ConfigItem(keyName = "overlayRow2", name = "Row 2",
		description = "The second row, or nothing",
		section = overlaySection, position = 2)
	default OverlayOptionalStat overlayRow2() {
		return OverlayOptionalStat.CURRENT_KILL;
	}

	@ConfigItem(keyName = "overlayRow3", name = "Row 3",
		description = "The third row, or nothing",
		section = overlaySection, position = 3)
	default OverlayOptionalStat overlayRow3() {
		return OverlayOptionalStat.NET_PROFIT;
	}

	@ConfigItem(keyName = "overlayProgressBar", name = "Goal progress bar",
		description = "Show goal progress, kills and percentage.",
		section = overlaySection, position = 4)
	default boolean overlayProgressBar() {
		return true;
	}

	@ConfigItem(keyName = "overlayOnlyOnTrip", name = "Only during a trip",
		description = "Include paused trips. Disable to show the last trip while logged in.",
		section = overlaySection, position = 5)
	default boolean overlayOnlyOnTrip() {
		return true;
	}

	/**
	 * The boss shown in the side panel.
	 */
	@ConfigItem(keyName = "selectedBoss", name = "", description = "", hidden = true)
	default String selectedBoss() {
		return "";
	}

	@ConfigItem(keyName = "selectedBoss", name = "", description = "", hidden = true)
	void setSelectedBoss(String bossId);

	/**
	 * Which item boxes in the side panel are open, e.g. trip.loot=open,history.supplies=closed.
	 */
	@ConfigItem(keyName = "sectionStates", name = "", description = "", hidden = true)
	default String sectionStates() {
		return "";
	}

	@ConfigItem(keyName = "sectionStates", name = "", description = "", hidden = true)
	void setSectionStates(String states);
}
