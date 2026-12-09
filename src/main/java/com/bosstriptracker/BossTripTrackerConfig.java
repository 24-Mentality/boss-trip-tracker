package com.bosstriptracker;

import com.bosstriptracker.pricing.PriceBasis;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Notification;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(BossTripTrackerConfig.GROUP)
public interface BossTripTrackerConfig extends Config
{
	/**
	 * Kept from when the plugin only tracked the Maggot King, so saved settings carry over.
	 */
	String GROUP = "bosstriptracker";
	/**
	 * The config group before the plugin became the Boss Trip Tracker; settings under it are copied over once
	 * (see BossTripTrackerPlugin#migrateSettings).
	 */
	String LEGACY_GROUP = "maggotkingtriptracker";

	@ConfigSection(
		name = "Trips",
		description = "When trips start and end",
		position = 0
	)
	String tripsSection = "trips";

	@ConfigSection(
		name = "Charges",
		description = "Charged item costs",
		position = 3
	)
	String chargesSection = "charges";

	@ConfigSection(
		name = "Loot alerts",
		description = "Notifications for good drops",
		position = 4
	)
	String alertsSection = "alerts";

	@ConfigSection(
		name = "Display",
		description = "Side panel options",
		position = 5
	)
	String displaySection = "display";

	@ConfigSection(
		name = "Overlay",
		description = "An optional box on the game screen with your kill goal, trip times and profit",
		position = 6
	)
	String overlaySection = "overlay";

	@ConfigSection(
		name = "Theatre of Blood",
		description = "Settings that only apply to the Theatre of Blood",
		position = 1
	)
	String theatreSection = "theatreOfBlood";

	@ConfigSection(
		name = "Nex",
		description = "Settings that only apply to Nex",
		position = 2
	)
	String nexSection = "nex";

	@ConfigSection(
		name = "Screenshots",
		description = "Save images automatically a few seconds after a unique or pet",
		position = 7
	)
	String screenshotSection = "screenshots";

	/**
	 * The death recap and its replay are paused (the user, 2026-12-08: "Pause the death recap for now until we've
	 * thought about it more after the PR"): nothing is recorded, saved or shown, and its settings are hidden. Their keys
	 * stay as they are, so turning it back on keeps what players had chosen. To bring it back: set this to true and put
	 * the section's @ConfigSection back (name "Death recap", position 8, closed by default).
	 */
	boolean DEATH_RECAP_ON = false;

	String deathRecapSection = "deathRecap";

	@ConfigItem(
		keyName = "deathRecap",
		name = "Keep a death recap",
		description = "When you die on a trip, keep your hitpoints, prayer, the hits you took and what you ate over the"
			+ " 12 seconds before, to look at on the trip's card once the trip has ended. Nothing is shown while you"
			+ " fight. The newest 20 are kept.",
		section = deathRecapSection,
		position = 0,
		hidden = !DEATH_RECAP_ON
	)
	default boolean deathRecap()
	{
		return true;
	}

	@ConfigItem(
		keyName = "deathReplay",
		name = "Save a replay GIF",
		description = "Also keep a small picture of the game each tick and save the last 12 seconds as a GIF when you"
			+ " die, next to the recap. Solo bosses only, never raids, and no picture is kept while another player is"
			+ " in view. Needs 'Keep a death recap'. Overlays drawn by other plugins are part of the picture. Taking"
			+ " it reads the whole game frame once a tick, which can cost a few frames per second with the GPU plugin"
			+ " on.",
		section = deathRecapSection,
		position = 1,
		hidden = !DEATH_RECAP_ON
	)
	default boolean deathReplay()
	{
		return false;
	}

	@ConfigItem(
		keyName = "deathReplayHideChat",
		name = "Black out the chat in replays",
		description = "Cover the chatbox, split private chat and the friends, chat-channel and clan lists in the"
			+ " replay's pictures, so no one's name or message ends up in a file you might share",
		section = deathRecapSection,
		position = 2,
		hidden = !DEATH_RECAP_ON
	)
	default boolean deathReplayHideChat()
	{
		return true;
	}

	@ConfigItem(
		keyName = "logoutGraceMinutes",
		name = "Logout grace period",
		description = "After logging out during a trip, the trip continues if you are back at the boss within this time",
		section = tripsSection,
		position = 0
	)
	@Range(max = 60)
	@Units(Units.MINUTES)
	default int logoutGraceMinutes()
	{
		return 5;
	}

	@ConfigItem(
		keyName = "countPreEntrySupplies",
		name = "Count supplies used before entry",
		description = "Add food, potions and spells used in the 60 seconds before entering a boss's area to the trip",
		section = tripsSection,
		position = 3
	)
	default boolean countPreEntrySupplies()
	{
		return true;
	}

	@ConfigItem(
		keyName = "idlePauseSeconds",
		name = "Idle pause after",
		description = "During a trip, stop the trip and goal clocks after this long without dealing damage (the idle"
			+ " time isn't counted). They restart on your next hit. 0 turns it off. Raids never pause: the time"
			+ " between rooms is part of the raid.",
		section = tripsSection,
		position = 4
	)
	@Range(max = 600)
	@Units(Units.SECONDS)
	default int idlePauseSeconds()
	{
		return 30;
	}

	@ConfigItem(
		keyName = "outsideGraceMinutes",
		name = "Outside grace period",
		description = "After walking out (e.g. out of the Maggot King's lair), the trip stays open (paused) while you stay"
			+ " just outside for this long, so going back in continues it. 0 ends the trip when you walk out.",
		section = tripsSection,
		position = 5
	)
	@Range(max = 30)
	@Units(Units.MINUTES)
	default int outsideGraceMinutes()
	{
		return 5;
	}

	@ConfigItem(
		keyName = "autoResumeOnAttack",
		name = "Auto-resume when I attack",
		description = "After pressing Pause, resume as soon as you damage the boss",
		section = tripsSection,
		position = 6
	)
	default boolean autoResumeOnAttack()
	{
		return true;
	}

	@ConfigItem(
		keyName = "splitByDefault",
		name = "Split team trips by default",
		description = "When a trip with a team ends, mark it as a split between that team: your uniques and your"
			+ " teammates' count for your share of their value. You can change or remove a trip's split from its"
			+ " History card (right-click). Luck is not affected.",
		section = tripsSection,
		position = 7
	)
	default boolean splitByDefault()
	{
		return false;
	}

	@ConfigItem(
		keyName = "tobPastTeamSize",
		name = "Typical team size for past raids",
		description = "Theatre of Blood raids from RuneLite's all-time records don't say the team size; luck assumes"
			+ " this one. Raids this plugin tracks use their own team size.",
		section = theatreSection,
		position = 0
	)
	@Range(min = 1, max = 5)
	default int tobPastTeamSize()
	{
		return 4;
	}

	@ConfigItem(
		keyName = "nexPastTeamSize",
		name = "Typical team size for past kills",
		description = "Nex kills from RuneLite's all-time records don't say the team size; luck assumes this one, with an"
			+ " equal share each. Kills this plugin tracks use your own share of each kill's loot.",
		section = nexSection,
		position = 0
	)
	@Range(min = 1, max = 80)
	default int nexPastTeamSize()
	{
		return 4;
	}

	@ConfigItem(
		keyName = "tomePage",
		name = "Tome of fire pages",
		description = "Which page's GE price is used for Tome of fire charges (20 charges per page)",
		section = chargesSection,
		position = 0
	)
	default TomePage tomePage()
	{
		return TomePage.SEARING;
	}

	@ConfigItem(
		keyName = "eyeOfAyakCharge",
		name = "Eye of Ayak charged with",
		description = "What your Eye of Ayak is charged with, for pricing its charges (one per cast)",
		section = chargesSection,
		position = 1
	)
	default EyeOfAyakCharge eyeOfAyakCharge()
	{
		return EyeOfAyakCharge.DEMON_TEARS;
	}

	@ConfigItem(
		keyName = "blowpipeDarts",
		name = "Blowpipe darts",
		description = "Which darts are in your Toxic blowpipe, for pricing the darts it uses (an Ava's device or Dizana's"
			+ " quiver saves most of them)",
		section = chargesSection,
		position = 2
	)
	default BlowpipeDart blowpipeDarts()
	{
		return BlowpipeDart.DRAGON;
	}

	@ConfigItem(
		keyName = "alertUniques",
		name = "Unique drops",
		description = "Notify when you get a unique drop",
		section = alertsSection,
		position = 0
	)
	default boolean alertUniques()
	{
		return true;
	}

	@ConfigItem(
		keyName = "alertPet",
		name = "Pet",
		description = "Notify when you get a boss pet (for the Maggot King, from a kill or an egg)",
		section = alertsSection,
		position = 1
	)
	default boolean alertPet()
	{
		return true;
	}

	@ConfigItem(
		keyName = "alertValue",
		name = "Drops worth at least",
		description = "Notify for any boss drop (including polished tarnished items) worth at least this"
			+ " many gp. 0 turns it off.",
		section = alertsSection,
		position = 2
	)
	default int alertValue()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "alertNotification",
		name = "Notification",
		description = "How loot alerts are shown",
		section = alertsSection,
		position = 3
	)
	default Notification alertNotification()
	{
		return Notification.ON;
	}

	@ConfigItem(
		keyName = "openPanelOnEntry",
		name = "Open panel on entry",
		description = "Open this plugin's side panel on the boss's Trip tab when you enter a tracked boss's area."
			+ " Which bosses do is chosen on the panel's Home page: click a boss's icon under Bosses.",
		section = displaySection,
		position = 0
	)
	default boolean openPanelOnEntry()
	{
		return true;
	}

	@ConfigItem(
		keyName = "priceBasis",
		name = "Value items at",
		description = "What loot and costs are valued at in the panel, on share cards, the overlay and CSV exports."
			+ " GE price then: the price recorded when it dropped or was used. GE price today: everything at today's"
			+ " prices. High alchemy: loot at its alch value, supplies still at the recorded GE price."
			+ " Automatic: GE price then, or high alchemy on an ironman. Your saved history isn't changed.",
		section = displaySection,
		position = 1
	)
	default PriceBasis priceBasis()
	{
		return PriceBasis.AUTOMATIC;
	}

	@ConfigItem(
		keyName = "showCurrentValue",
		name = "Show today's value",
		description = "On the Lifetime tab, also show all loot valued at today's GE prices (when items are valued at the"
			+ " GE price then)",
		section = displaySection,
		position = 2
	)
	default boolean showCurrentValue()
	{
		return false;
	}

	@ConfigItem(
		keyName = "shareShowName",
		name = "Show my name on share cards",
		description = "Put your display name on share cards made with the camera button",
		section = displaySection,
		position = 3
	)
	default boolean shareShowName()
	{
		return true;
	}

	@ConfigItem(
		keyName = "shareDetailed",
		name = "Detailed share card",
		description = "Add the drop chances and your last 5 trips to share cards; the compact card has your luck and totals",
		section = displaySection,
		position = 4
	)
	default boolean shareDetailed()
	{
		return false;
	}

	@ConfigItem(
		keyName = "wiseOldManRanks",
		name = "Hiscore ranks from Wise Old Man",
		description = "When you make a Wrapped or all-time card, look up your own boss hiscore ranks on wiseoldman.net"
			+ " (your name is sent; nobody else's is looked up) for the rank highlights. Your account has to be tracked there.",
		warning = "This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers",
		section = displaySection,
		position = 5
	)
	default boolean wiseOldManRanks()
	{
		return false;
	}

	@ConfigItem(
		keyName = "overlayEnabled",
		name = "Show overlay",
		description = "A small box on the game screen like RuneLite's XP tracker box, with the boss icon and up to three"
			+ " rows picked below. Alt+drag the box to move it.",
		section = overlaySection,
		position = 0
	)
	default boolean overlayEnabled()
	{
		return false;
	}

	@ConfigItem(
		keyName = "overlayRow1",
		name = "Row 1",
		description = "The first row. Goal stats are hidden while no goal is set, trip stats while no trip is shown."
			+ " Current kill counts from the boss spawning, like the game's Fight duration, and shows the last kill's"
			+ " time between kills. Luck status is the tier from the Luck card. Profit goal is how far along the goal set"
			+ " on the Home page is.",
		section = overlaySection,
		position = 1
	)
	default OverlayStat overlayRow1()
	{
		return OverlayStat.KILLS_PER_HOUR;
	}

	@ConfigItem(
		keyName = "overlayRow2",
		name = "Row 2",
		description = "The second row, or nothing",
		section = overlaySection,
		position = 2
	)
	default OverlayOptionalStat overlayRow2()
	{
		return OverlayOptionalStat.CURRENT_KILL;
	}

	@ConfigItem(
		keyName = "overlayRow3",
		name = "Row 3",
		description = "The third row, or nothing",
		section = overlaySection,
		position = 3
	)
	default OverlayOptionalStat overlayRow3()
	{
		return OverlayOptionalStat.NET_PROFIT;
	}

	@ConfigItem(
		keyName = "overlayProgressBar",
		name = "Goal progress bar",
		description = "With a goal set, a progress bar at the bottom with kills done, the percentage and your goal",
		section = overlaySection,
		position = 4
	)
	default boolean overlayProgressBar()
	{
		return true;
	}

	@ConfigItem(
		keyName = "overlayOnlyOnTrip",
		name = "Only during a trip",
		description = "Only show the overlay while a trip is in progress (including paused or waiting just outside)."
			+ " Off shows it whenever you're logged in, with your last trip.",
		section = overlaySection,
		position = 5
	)
	default boolean overlayOnlyOnTrip()
	{
		return true;
	}

	@ConfigItem(
		keyName = "screenshotShareCard",
		name = "Save share card",
		description = "After a unique or pet, save the share card to your screenshots folder (Boss Trip Tracker, under the boss's name)",
		section = screenshotSection,
		position = 0
	)
	default boolean screenshotShareCard()
	{
		return false;
	}

	@ConfigItem(
		keyName = "screenshotWindow",
		name = "Screenshot the window",
		description = "After a unique or pet, save an image of the whole RuneLite window, with the side panel that's"
			+ " open (e.g. this plugin's), to your screenshots folder (Boss Trip Tracker, under the boss's name)",
		section = screenshotSection,
		position = 1
	)
	default boolean screenshotWindow()
	{
		return false;
	}

	@Range(min = 2, max = 15)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "screenshotDelaySeconds",
		name = "Wait before saving",
		description = "Seconds after the drop before the images are saved, so the Loot Tracker and this panel have"
			+ " caught up with it",
		section = screenshotSection,
		position = 2
	)
	default int screenshotDelaySeconds()
	{
		return 5;
	}

	/**
	 * Hidden: only switched in developer mode, from the side panel's Lifetime tab. Other players' names in the log are
	 * replaced with PLAYER1, PLAYER2 and so on.
	 */
	@ConfigItem(
		keyName = "diagnosticMode",
		name = "Diagnostic mode",
		description = "Append boss related game events (chat, clicks, inventory changes, loot) to diagnostic.log"
			+ " in this plugin's data folder. Leave off unless you are collecting data for development.",
		hidden = true
	)
	default boolean diagnosticMode()
	{
		return false;
	}

	@ConfigItem(
		keyName = "diagnosticLogEverywhere",
		name = "Log everywhere",
		description = "With diagnostic mode on, record everywhere instead of only around tracked bosses, to collect"
			+ " data for bosses that aren't supported yet. The log grows quickly; turn it off after the run.",
		hidden = true
	)
	default boolean diagnosticLogEverywhere()
	{
		return false;
	}

	@ConfigItem(
		keyName = "selectedBoss",
		name = "",
		description = "The boss shown in the side panel",
		hidden = true
	)
	default String selectedBoss()
	{
		return "";
	}

	@ConfigItem(
		keyName = "selectedBoss",
		name = "",
		description = "",
		hidden = true
	)
	void setSelectedBoss(String bossId);

	@ConfigItem(
		keyName = "sectionStates",
		name = "",
		description = "Which item boxes in the side panel are open, e.g. trip.loot=open,history.supplies=closed",
		hidden = true
	)
	default String sectionStates()
	{
		return "";
	}

	@ConfigItem(
		keyName = "sectionStates",
		name = "",
		description = "",
		hidden = true
	)
	void setSectionStates(String states);
}
