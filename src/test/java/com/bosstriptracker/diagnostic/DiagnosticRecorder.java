package com.bosstriptracker.diagnostic;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Sets;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.BossRegistry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import net.runelite.api.Actor;
import net.runelite.api.ChatMessageType;
import net.runelite.api.ActorSpotAnim;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.Hitsplat;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.FriendsChatManager;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Nameable;
import net.runelite.api.NameableContainer;
import net.runelite.api.Player;
import net.runelite.api.clan.ClanChannel;
import net.runelite.api.clan.ClanChannelMember;
import net.runelite.api.TileItem;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.GraphicChanged;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ItemDespawned;
import net.runelite.api.events.ItemSpawned;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.ScriptID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.loottracker.LootReceived;
import net.runelite.client.util.Filepath;

/**
 * Records raw game events around the tracked bosses to diagnostic.log so detection logic can be built
 * from real data. Only listens to events; it never draws anything or creates input.
 * <p>
 * Recording is active while diagnostic mode is enabled and the player is in a boss's area or the region just
 * outside it, or for {@link #CLICK_WINDOW_TICKS} ticks after clicking a loot source (e.g. the Maggot King's corpse),
 * an egg, a tarnished item, or an NPC that handles death recovery, and for {@link #DEATH_WINDOW_TICKS} ticks after
 * dying in a boss's area. With "log everywhere" on, it records everywhere, to find the regions, NPCs and messages of
 * bosses that aren't tracked yet. When enabled, and at each login, it also lists the saved Loot Tracker and Chat
 * Commands record keys of the bosses planned next.
 * <p>
 * Other players' names never reach the file: names seen nearby, in chat, on menu entries, and in the friends list,
 * friends chat, clan channel and Theatre of Blood party are passed to the log writer, which replaces them with
 * PLAYER1, PLAYER2 and so on. Only built in developer mode.
 */
public class DiagnosticRecorder
{
	private static final int CLICK_WINDOW_TICKS = 10;
	/**
	 * After dying in the lair, keep recording while the player respawns and recovers their gravestone.
	 */
	private static final int DEATH_WINDOW_TICKS = 200;
	/**
	 * How often the friends, friends chat, clan and party lists are read for names to replace.
	 */
	private static final int NAME_LIST_TICKS = 10;
	private static final int[] TOB_PARTY_NAMES = {VarClientID.TOB_CLIENT_NAME0, VarClientID.TOB_CLIENT_NAME1,
		VarClientID.TOB_CLIENT_NAME2, VarClientID.TOB_CLIENT_NAME3, VarClientID.TOB_CLIENT_NAME4,
		// The Fractured Archive's party of up to 8
		VarClientID.TFA_CLIENT_NAME0, VarClientID.TFA_CLIENT_NAME1, VarClientID.TFA_CLIENT_NAME2,
		VarClientID.TFA_CLIENT_NAME3, VarClientID.TFA_CLIENT_NAME4, VarClientID.TFA_CLIENT_NAME5,
		VarClientID.TFA_CLIENT_NAME6, VarClientID.TFA_CLIENT_NAME7};

	private static final Set<Integer> RUNE_POUCH_VARBITS = ImmutableSet.of(
		VarbitID.RUNE_POUCH_TYPE_1, VarbitID.RUNE_POUCH_TYPE_2, VarbitID.RUNE_POUCH_TYPE_3,
		VarbitID.RUNE_POUCH_TYPE_4, VarbitID.RUNE_POUCH_TYPE_5, VarbitID.RUNE_POUCH_TYPE_6,
		VarbitID.RUNE_POUCH_QUANTITY_1, VarbitID.RUNE_POUCH_QUANTITY_2, VarbitID.RUNE_POUCH_QUANTITY_3,
		VarbitID.RUNE_POUCH_QUANTITY_4, VarbitID.RUNE_POUCH_QUANTITY_5, VarbitID.RUNE_POUCH_QUANTITY_6
	);

	private static final Set<Integer> AUTOCAST_VARBITS = ImmutableSet.of(
		VarbitID.AUTOCAST_SET, VarbitID.AUTOCAST_SPELL
	);

	private final Client client;
	private final ItemManager itemManager;
	private final BossRegistry registry;
	private final Set<Integer> waitingRegions = new HashSet<>();
	private final Set<Integer> triggerNpcs = new HashSet<>();
	private final Set<Integer> triggerItems = new HashSet<>();
	private final Set<Integer> encounterNpcs = new HashSet<>();
	private final Set<Integer> bossNpcs = new HashSet<>();
	private final DiagnosticLogWriter writer;

	/**
	 * NPCs whose name contains one of these are logged everywhere while logging everywhere: the Nightmare,
	 * her totems, and the NPCs that return items after a death.
	 */
	private static final String[] EVERYWHERE_NPC_NAMES = {"Nightmare", "Totem", "Sister Senga", "Shura",
		// Theatre of Blood room bosses
		"Maiden of Sugadinti", "Pestilent Bloat", "Nylocas Vasilias", "Sotetseg", "Xarpus", "Verzik Vitur",
		// Fractured Archive challenges, its hub NPCs and the gravestone outside
		"Archive Guardian", "Inert Guardian", "Bork", "Dreadnoth", "Xarth", "Ezekiel", "Moia", "Dagon'hai", "Ocellus",
		"Quartermaster", "Alliance Navigator", "Grave",
		// The Forgotten Four (the Odd Figure is the Whisperer before it's disturbed)
		"Vardorvis", "Duke Sucellus", "Whisperer", "Odd Figure", "Leviathan",
		// Planned diagnostic runs: Vorkath (and his spawn), the Phantom Muspah, the Doom of Mokhaiotl, Nex and her minions
		"Vorkath", "Zombified Spawn", "Muspah", "Mokhaiotl", "Doom", "Nex", "Fumus", "Umbra", "Cruor", "Glacies",
		// Yama: the boss, his Judge and voidflares, and the entrance's NPCs share the name
		"Yama", "Voidflare"};

	/**
	 * What players type or send (public, private, clan and friends chat, trade requests) isn't needed and carries
	 * other players' names and words, so it's never logged. Game messages still are.
	 */
	static final Set<ChatMessageType> PLAYER_CHAT = Sets.immutableEnumSet(ChatMessageType.PUBLICCHAT,
		ChatMessageType.MODCHAT, ChatMessageType.PRIVATECHAT, ChatMessageType.PRIVATECHATOUT,
		ChatMessageType.MODPRIVATECHAT, ChatMessageType.FRIENDSCHAT, ChatMessageType.CLAN_CHAT,
		ChatMessageType.CLAN_MESSAGE, ChatMessageType.CLAN_GUEST_CHAT, ChatMessageType.CLAN_GUEST_MESSAGE,
		ChatMessageType.CLAN_GIM_CHAT, ChatMessageType.CLAN_GIM_MESSAGE, ChatMessageType.AUTOTYPER,
		ChatMessageType.MODAUTOTYPER, ChatMessageType.TRADEREQ, ChatMessageType.TRADE, ChatMessageType.TRADE_SENT,
		ChatMessageType.CHALREQ_TRADE, ChatMessageType.CHALREQ_FRIENDSCHAT, ChatMessageType.CHALREQ_CLANCHAT,
		ChatMessageType.LOGINLOGOUTNOTIFICATION, ChatMessageType.FRIENDNOTIFICATION);

	/**
	 * Theatre of Blood state, for learning how raids, teams and loot look: party status and slots (team size),
	 * supply chest points, the vault chests, and whether loot is due. Logged by name when they change.
	 */
	static final Map<Integer, String> TOB_VARBITS = ImmutableMap.<Integer, String>builder()
		.put(VarbitID.TOB_CLIENT_PARTYSTATUS, "partystatus")
		.put(VarbitID.TOB_CLIENT_PARTYSLOT, "partyslot")
		.put(VarbitID.TOB_CLIENT_P0, "p0")
		.put(VarbitID.TOB_CLIENT_P1, "p1")
		.put(VarbitID.TOB_CLIENT_P2, "p2")
		.put(VarbitID.TOB_CLIENT_P3, "p3")
		.put(VarbitID.TOB_CLIENT_P4, "p4")
		.put(VarbitID.TOB_MIDWAYCHEST_POINTS, "supplychest_points")
		.put(VarbitID.TOB_TREASUREROOM_CHEST_0, "vaultchest0")
		.put(VarbitID.TOB_TREASUREROOM_CHEST_1, "vaultchest1")
		.put(VarbitID.TOB_TREASUREROOM_CHEST_2, "vaultchest2")
		.put(VarbitID.TOB_TREASUREROOM_CHEST_3, "vaultchest3")
		.put(VarbitID.TOB_TREASUREROOM_CHEST_4, "vaultchest4")
		.put(VarbitID.TOB_SHOULD_HAVE_LOOT, "should_have_loot")
		.put(VarbitID.TOB_DAMAGE_TAKEN, "damage_taken")
		.put(VarbitID.TOB_PROGRESS, "progress")
		.build();
	/**
	 * Fractured Archive state (unverified meanings): party status and slots for up to 8, Supply Credits, the vault
	 * chests, whether loot is due, and the path taken. Logged by name when they change.
	 */
	static final Map<Integer, String> TFA_VARBITS = ImmutableMap.<Integer, String>builder()
		.put(VarbitID.TFA_CLIENT_PARTYSTATUS, "partystatus")
		.put(VarbitID.TFA_CLIENT_PARTYSLOT, "partyslot")
		.put(VarbitID.TFA_CLIENT_P0, "p0")
		.put(VarbitID.TFA_CLIENT_P1, "p1")
		.put(VarbitID.TFA_CLIENT_P2, "p2")
		.put(VarbitID.TFA_CLIENT_P3, "p3")
		.put(VarbitID.TFA_CLIENT_P4, "p4")
		.put(VarbitID.TFA_CLIENT_P5, "p5")
		.put(VarbitID.TFA_CLIENT_P6, "p6")
		.put(VarbitID.TFA_CLIENT_P7, "p7")
		.put(VarbitID.TFA_SUPPLY_POINTS, "supply_credits")
		.put(VarbitID.TFA_VAULT_CHEST_0_STATE, "vaultchest0")
		.put(VarbitID.TFA_VAULT_CHEST_1_STATE, "vaultchest1")
		.put(VarbitID.TFA_VAULT_CHEST_2_STATE, "vaultchest2")
		.put(VarbitID.TFA_VAULT_CHEST_3_STATE, "vaultchest3")
		.put(VarbitID.TFA_VAULT_CHEST_4_STATE, "vaultchest4")
		.put(VarbitID.TFA_VAULT_CHEST_5_STATE, "vaultchest5")
		.put(VarbitID.TFA_VAULT_CHEST_6_STATE, "vaultchest6")
		.put(VarbitID.TFA_VAULT_CHEST_7_STATE, "vaultchest7")
		.put(VarbitID.TFA_VAULT_OWN_CHEST, "own_chest")
		.put(VarbitID.TFA_HAS_CLAIMABLE_LOOT, "has_claimable_loot")
		.put(VarbitID.TFA_CLIENT_CURRENT_PATH, "current_path")
		.build();
	/**
	 * Containers logged besides the inventory and equipment: the Fractured Archive's reward chests and the
	 * Quartermaster's shop, to see how the reward and Supply Credit purchases are delivered.
	 */
	private static final Map<Integer, String> EXTRA_CONTAINERS = ImmutableMap.of(
		InventoryID.TFA_CHESTS, "TFA_CHESTS", InventoryID.TFA_MIDRAID_SUPPLIES_SHOP, "TFA_SHOP");
	private static final String LOOT_TRACKER_GROUP = "loottracker";
	private static final String KILL_COUNT_GROUP = "killcount";

	private final ConfigManager configManager;
	private boolean enabled;
	private boolean everywhere;
	private boolean keysPending = true;
	private boolean inLair;
	private boolean nearLair;
	private int templateRegionId = -1;
	private int clickWindowEndTick = -1;
	private final Map<Integer, Map<Integer, Integer>> containerSnapshots = new HashMap<>();
	/**
	 * Names already passed to the writer, normalised.
	 */
	private final Set<String> learnedNames = new HashSet<>();
	/**
	 * Names seen before the local player's own name is known, so it isn't replaced by mistake.
	 */
	private final Set<String> deferredNames = new LinkedHashSet<>();

	public DiagnosticRecorder(Client client, ItemManager itemManager, BossRegistry registry, ConfigManager configManager,
		Callable<Filepath> directorySupplier)
	{
		this.client = client;
		this.configManager = configManager;
		this.itemManager = itemManager;
		this.registry = registry;
		// The Maggot King's eggs, wherever they are popped
		triggerItems.addAll(Arrays.asList(ItemID.MAGGOT_EGG, ItemID.SICKLY_MAGGOT_EGG, ItemID.WARM_MAGGOT_EGG,
			ItemID.PULSATING_MAGGOT_EGG, ItemID.WRIGGLING_MAGGOT_EGG, ItemID.WRITHING_MAGGOT_EGG));
		for (BossDefinition boss : registry.all())
		{
			waitingRegions.addAll(boss.getWaitingRegions());
			triggerNpcs.addAll(boss.getLootTriggerNpcs());
			triggerNpcs.addAll(boss.getGraveHelperNpcs());
			triggerItems.addAll(boss.getTarnishedItems());
			triggerItems.addAll(boss.getOpenedItems());
			bossNpcs.addAll(boss.getBossNpcIds());
			encounterNpcs.addAll(boss.getBossNpcIds());
			encounterNpcs.addAll(boss.getLootTriggerNpcs());
		}
		this.writer = new DiagnosticLogWriter(directorySupplier);
	}

	public void shutDown()
	{
		if (enabled)
		{
			record("SESSION", "diagnostic recording stopped (plugin shut down)");
		}
		writer.shutDown();
	}

	public void setEnabled(boolean enabled)
	{
		if (this.enabled == enabled)
		{
			return;
		}

		if (!enabled)
		{
			record("SESSION", "diagnostic mode disabled");
		}
		this.enabled = enabled;
		if (enabled)
		{
			record("SESSION", "diagnostic mode enabled; boss template regions " + registry.all().stream().flatMap(b -> b.getRegions().stream()).collect(java.util.stream.Collectors.toSet())
				+ (everywhere ? "; logging everywhere" : ""));
			if (inLair || everywhere)
			{
				recordContainerSnapshots();
			}
			if (everywhere && client.getGameState() == GameState.LOGGED_IN)
			{
				recordTobSnapshot();
			}
			recordRecordKeys();
		}
	}

	/**
	 * Record everywhere, not only around tracked bosses. Only has an effect while diagnostic mode is on.
	 */
	public void setLogEverywhere(boolean everywhere)
	{
		if (this.everywhere == everywhere)
		{
			return;
		}
		this.everywhere = everywhere;
		if (enabled)
		{
			record("SESSION", everywhere ? "logging everywhere" : "logging only around tracked bosses");
			if (everywhere && client.getGameState() == GameState.LOGGED_IN)
			{
				recordContainerSnapshots();
				recordTobSnapshot();
			}
		}
	}

	/**
	 * The logged-in account's saved records for the bosses planned next, with their kill counts, so their exact
	 * keys are known before they are implemented.
	 */
	private void recordRecordKeys()
	{
		if (!enabled || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		String profile = configManager.getRSProfileKey();
		if (profile == null)
		{
			return;
		}
		int found = 0;
		for (String key : configManager.getRSProfileConfigurationKeys(LOOT_TRACKER_GROUP, profile, "drops_"))
		{
			if (RecordKeys.isPlannedBoss(key))
			{
				Integer kills = RecordKeys.lootTrackerKills(configManager.getRSProfileConfiguration(LOOT_TRACKER_GROUP, key));
				record("RECORDKEY", "group=" + LOOT_TRACKER_GROUP + " key=\"" + key + "\" kills=" + kills);
				found++;
			}
		}
		for (String key : configManager.getRSProfileConfigurationKeys(KILL_COUNT_GROUP, profile, ""))
		{
			if (RecordKeys.isPlannedBoss(key))
			{
				record("RECORDKEY", "group=" + KILL_COUNT_GROUP + " key=\"" + key + "\" value="
					+ configManager.getRSProfileConfiguration(KILL_COUNT_GROUP, key));
				found++;
			}
		}
		record("RECORDKEY", found + " record keys found for the Nightmare, Nex, Theatre of Blood, Fractured Archive"
			+ " and the Forgotten Four");
	}

	/**
	 * The screens a run's rewards are shown on before they're claimed: the Colosseum's between-waves screen (this
	 * wave's loot and the next one's), its reward screens and chest, and the Doom's end-of-level screen; and the two
	 * lobbies' scoreboards (your completions and best times). Each group with its root component.
	 */
	private static final Map<Integer, Integer> REWARD_SCREENS = ImmutableMap.<Integer, Integer>builder()
		.put(InterfaceID.COLOSSEUM_INTERMISSION_2, InterfaceID.ColosseumIntermission2.INFINITY)
		.put(InterfaceID.COLOSSEUM_REWARD, InterfaceID.ColosseumReward.FRAME)
		.put(InterfaceID.COLOSSEUM_REWARD_CHEST, InterfaceID.ColosseumRewardChest.UNIVERSE)
		.put(InterfaceID.COLOSSEUM_REWARD_CHEST_2, InterfaceID.ColosseumRewardChest2.INFINITY)
		.put(InterfaceID.DOM_END_LEVEL_UI, InterfaceID.DomEndLevelUi.UNIVERSE)
		.put(InterfaceID.COLOSSEUM_SCOREBOARD, InterfaceID.ColosseumScoreboard.UNIVERSE)
		.put(InterfaceID.DOM_SCOREBOARD, InterfaceID.DomScoreboard.UNIVERSE)
		.build();
	/**
	 * What each open reward screen held when last written, so a screen is written once and again only when it changes.
	 */
	private final Map<Integer, String> rewardScreens = new HashMap<>();

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		if (enabled && REWARD_SCREENS.containsKey(event.getGroupId()))
		{
			record("SCREEN", "opened group=" + event.getGroupId());
		}
	}

	/**
	 * Writes each open reward screen's texts and items (component, then the text or the item), when they change. The
	 * items are filled in by the game's scripts after the screen opens, so it's read every tick while open.
	 */
	private void recordRewardScreens()
	{
		for (Map.Entry<Integer, Integer> screen : REWARD_SCREENS.entrySet())
		{
			int group = screen.getKey();
			Widget root = client.getWidget(screen.getValue());
			if (root == null || root.isHidden())
			{
				rewardScreens.remove(group);
				continue;
			}
			StringBuilder sb = new StringBuilder();
			describeWidget(root, sb, 0);
			String contents = sb.toString();
			if (!contents.equals(rewardScreens.put(group, contents)))
			{
				record("SCREEN", "group=" + group + " [" + contents + "]");
			}
		}
	}

	private void describeWidget(Widget widget, StringBuilder sb, int depth)
	{
		if (widget == null || widget.isHidden() || depth > 10)
		{
			return;
		}
		String text = widget.getText();
		boolean item = widget.getItemId() > 0 && widget.getItemQuantity() > 0;
		if ((text != null && !text.isEmpty()) || item)
		{
			sb.append(sb.length() == 0 ? "" : ", ").append(widget.getId() & 0xFFFF);
			if (widget.getIndex() >= 0)
			{
				sb.append('.').append(widget.getIndex());
			}
			sb.append('=');
			if (item)
			{
				sb.append(describeItem(widget.getItemId(), widget.getItemQuantity()));
			}
			else
			{
				sb.append('"').append(text).append('"');
			}
		}
		for (Widget[] children : new Widget[][]{widget.getStaticChildren(), widget.getDynamicChildren(), widget.getNestedChildren()})
		{
			if (children != null)
			{
				for (Widget child : children)
				{
					describeWidget(child, sb, depth + 1);
				}
			}
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		Player player = client.getLocalPlayer();
		if (player == null)
		{
			return;
		}

		if (enabled)
		{
			learnNames(player);
			recordRewardScreens();
		}

		LocalPoint localPoint = player.getLocalLocation();
		int region = WorldPoint.fromLocalInstance(client, localPoint).getRegionID();
		if (region != templateRegionId)
		{
			int previous = templateRegionId;
			templateRegionId = region;
			if (isRecording() || registry.forRegion(region) != null)
			{
				record("REGION", "template region " + previous + " -> " + region
					+ " instance=" + client.getTopLevelWorldView().isInstance()
					+ " actual region=" + WorldPoint.fromLocal(client, localPoint).getRegionID());
			}
		}

		boolean nowNearLair = waitingRegions.contains(region);
		if (nowNearLair != nearLair)
		{
			nearLair = nowNearLair;
			record("ENTRANCE", nearLair ? "entered region outside the lair" : "left region outside the lair");
		}

		BossDefinition regionBoss = registry.forRegion(region);
		// The Fortis Colosseum's arena shares its template region with Varlamore's surface: only the instance counts
		boolean nowInLair = regionBoss != null
			&& (!regionBoss.isInstanceRequired(region) || client.getTopLevelWorldView().isInstance());
		if (nowInLair != inLair)
		{
			inLair = nowInLair;
			record("LAIR", inLair ? "entered" : "left");
			if (inLair)
			{
				recordContainerSnapshots();
			}
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		GameState state = event.getGameState();
		if (isRecording())
		{
			record("GAMESTATE", state.name());
		}
		// The game reports LOGGED_IN again after every loading screen; list the keys once per login
		if (state == GameState.LOGGED_IN && keysPending)
		{
			keysPending = false;
			recordRecordKeys();
			if (enabled && everywhere)
			{
				// Turned on before logging in: note what's carried so later changes can be followed
				recordContainerSnapshots();
				recordTobSnapshot();
			}
		}
		else if (state == GameState.LOGIN_SCREEN || state == GameState.HOPPING)
		{
			keysPending = true;
		}

		if (state == GameState.LOGIN_SCREEN || state == GameState.HOPPING)
		{
			if (inLair)
			{
				record("LAIR", "left (" + state.name() + ")");
			}
			inLair = false;
			nearLair = false;
			templateRegionId = -1;
			clickWindowEndTick = -1;
			containerSnapshots.clear();
		}
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		MenuEntry entry = event.getMenuEntry();
		NPC npc = entry.getNpc();
		int itemId = event.getItemId();

		if (enabled && entry.getPlayer() != null)
		{
			learnName(entry.getPlayer().getName());
		}

		boolean trigger = (npc != null && triggerNpcs.contains(npc.getId())) || triggerItems.contains(itemId);
		if (trigger)
		{
			clickWindowEndTick = client.getTickCount() + CLICK_WINDOW_TICKS;
		}

		if (!isRecording())
		{
			return;
		}

		StringBuilder sb = new StringBuilder()
			.append("option=\"").append(event.getMenuOption()).append('"')
			.append(" target=\"").append(event.getMenuTarget()).append('"')
			.append(" action=").append(event.getMenuAction())
			.append(" id=").append(event.getId())
			.append(" itemId=").append(itemId)
			.append(" itemOp=").append(event.getItemOp())
			.append(" param0=").append(event.getParam0())
			.append(" param1=").append(event.getParam1());
		if (npc != null)
		{
			sb.append(" npcId=").append(npc.getId()).append(" npcName=\"").append(npc.getName()).append('"');
		}
		if (trigger)
		{
			sb.append(" [opens ").append(CLICK_WINDOW_TICKS).append("-tick window]");
		}
		record("MENU", sb.toString());
		if (event.getMenuAction().name().startsWith("GAME_OBJECT"))
		{
			recordWhere("object click");
		}
	}

	/**
	 * While logging everywhere: where you stand (in the template's coordinates) and how many other players are
	 * around, never who. Tells a boss's room from a lobby in the same region (Nex's bank and chamber), and a team's
	 * size where no message gives it.
	 */
	private void recordWhere(String why)
	{
		Player player = client.getLocalPlayer();
		if (!enabled || !everywhere || player == null)
		{
			return;
		}
		WorldPoint at = WorldPoint.fromLocalInstance(client, player.getLocalLocation());
		int others = -1;
		for (Player ignored : client.getTopLevelWorldView().players())
		{
			others++;
		}
		record("WHERE", why + " at=" + at.getX() + "," + at.getY() + "," + at.getPlane()
			+ " otherPlayers=" + Math.max(0, others));
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (!isRecording() || PLAYER_CHAT.contains(event.getType()))
		{
			return;
		}

		learnName(event.getName());
		learnName(event.getSender());
		record("CHAT", "type=" + event.getType()
			+ " name=\"" + event.getName() + '"'
			+ " sender=\"" + event.getSender() + '"'
			+ " message=\"" + event.getMessage() + '"');
		if (event.getMessage().contains("kill count is"))
		{
			recordWhere("kill");
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		int containerId = event.getContainerId();
		if (EXTRA_CONTAINERS.containsKey(containerId))
		{
			if (isRecording())
			{
				recordContainer(EXTRA_CONTAINERS.get(containerId), event.getItemContainer());
			}
			return;
		}
		if (containerId != InventoryID.INV && containerId != InventoryID.WORN)
		{
			return;
		}

		Map<Integer, Integer> current = toQuantities(event.getItemContainer());
		Map<Integer, Integer> previous = containerSnapshots.put(containerId, current);
		if (!isRecording() || previous == null)
		{
			return;
		}

		String diff = describeDiff(previous, current);
		if (!diff.isEmpty())
		{
			record(containerName(containerId), diff);
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (!isRecording())
		{
			return;
		}

		if (RUNE_POUCH_VARBITS.contains(event.getVarbitId()))
		{
			record("RUNEPOUCH", "varbit=" + event.getVarbitId() + " value=" + event.getValue());
			return;
		}
		if (AUTOCAST_VARBITS.contains(event.getVarbitId()))
		{
			record("AUTOCAST", "varbit=" + event.getVarbitId() + " value=" + event.getValue());
			return;
		}
		if (event.getVarpId() == VarPlayerID.DIZANAS_QUIVER_TEMP_AMMO
			|| event.getVarpId() == VarPlayerID.DIZANAS_QUIVER_TEMP_AMMO_AMOUNT)
		{
			// The ammo in a Dizana's quiver's own slot, to check it against the inventory changes around it
			record("QUIVER", "item=" + client.getVarpValue(VarPlayerID.DIZANAS_QUIVER_TEMP_AMMO)
				+ " count=" + client.getVarpValue(VarPlayerID.DIZANAS_QUIVER_TEMP_AMMO_AMOUNT));
			return;
		}
		if (event.getVarpId() == VarPlayerID.SA_ENERGY)
		{
			record("SPEC", "energy=" + event.getValue());
			return;
		}
		String tob = TOB_VARBITS.get(event.getVarbitId());
		if (tob != null)
		{
			record("TOB", tob + "=" + event.getValue());
			return;
		}
		String tfa = TFA_VARBITS.get(event.getVarbitId());
		if (tfa != null)
		{
			record("TFA", tfa + "=" + event.getValue());
		}

	}

	@Subscribe
	public void onItemSpawned(ItemSpawned event)
	{
		recordGroundItem("spawned", event.getItem(), event.getTile().getLocalLocation());
	}

	@Subscribe
	public void onItemDespawned(ItemDespawned event)
	{
		recordGroundItem("despawned", event.getItem(), event.getTile().getLocalLocation());
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		recordEncounterNpc("spawned", event.getNpc());
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		recordEncounterNpc("despawned", event.getNpc());
	}

	/**
	 * An NPC turning into another form (the Odd Figure into the Whisperer, Duke Sucellus waking), to find when the
	 * game's fight clock starts.
	 */
	@Subscribe
	public void onNpcChanged(NpcChanged event)
	{
		recordEncounterNpc("changed from id=" + (event.getOld() != null ? event.getOld().getId() : -1), event.getNpc());
	}

	@Subscribe
	public void onActorDeath(ActorDeath event)
	{
		if (!isRecording())
		{
			return;
		}

		Actor actor = event.getActor();
		if (actor == client.getLocalPlayer())
		{
			record("DEATH", "local player died; recording for " + DEATH_WINDOW_TICKS + " ticks");
			clickWindowEndTick = Math.max(clickWindowEndTick, client.getTickCount() + DEATH_WINDOW_TICKS);
		}
		else if (actor instanceof NPC && bossNpcs.contains(((NPC) actor).getId()))
		{
			record("DEATH", "boss died");
		}
	}

	@Subscribe
	public void onAnimationChanged(AnimationChanged event)
	{
		Actor actor = event.getActor();
		if (!isRecording() || actor != client.getLocalPlayer() || actor.getAnimation() == -1)
		{
			return;
		}

		Actor target = actor.getInteracting();
		record("ANIM", "id=" + actor.getAnimation()
			+ " target=" + describeActor(target)
			+ ' ' + describeGear()
			+ " autocast=" + client.getVarbitValue(VarbitID.AUTOCAST_SPELL)
			+ " spec=" + client.getVarpValue(VarPlayerID.SA_ENERGY));
	}

	@Subscribe
	public void onHitsplatApplied(HitsplatApplied event)
	{
		Hitsplat hitsplat = event.getHitsplat();
		if (isRecording() && event.getActor() == client.getLocalPlayer())
		{
			// For checking the death recap: what hit you, your hitpoints and prayer, and the NPCs it could be from
			// (those facing you, and those whose projectiles aimed at you are in flight, with the cycles left)
			StringBuilder facing = new StringBuilder();
			for (NPC npc : client.getTopLevelWorldView().npcs())
			{
				if (npc.getInteracting() == client.getLocalPlayer())
				{
					facing.append(facing.length() == 0 ? "" : ", ").append(npc.getName());
				}
			}
			StringBuilder projectiles = new StringBuilder();
			for (net.runelite.api.Projectile projectile : client.getProjectiles())
			{
				if (projectile.getTargetActor() == client.getLocalPlayer() && projectile.getSourceActor() instanceof NPC)
				{
					projectiles.append(projectiles.length() == 0 ? "" : ", ").append(projectile.getSourceActor().getName())
						.append(' ').append(projectile.getEndCycle() - client.getGameCycle());
				}
			}
			record("HITME", "type=" + hitsplat.getHitsplatType()
				+ " amount=" + hitsplat.getAmount()
				+ " hp=" + client.getBoostedSkillLevel(net.runelite.api.Skill.HITPOINTS)
				+ " prayer=" + client.getBoostedSkillLevel(net.runelite.api.Skill.PRAYER)
				+ " facing=[" + facing + "] projectiles=[" + projectiles + "]");
			return;
		}
		if (!isRecording() || !hitsplat.isMine() || event.getActor() == client.getLocalPlayer())
		{
			return;
		}

		record("HITSPLAT", "type=" + hitsplat.getHitsplatType()
			+ " amount=" + hitsplat.getAmount()
			+ " target=" + describeActor(event.getActor())
			+ ' ' + describeGear());
	}

	@Subscribe
	public void onGraphicChanged(GraphicChanged event)
	{
		Actor actor = event.getActor();
		if (!isRecording() || actor != client.getLocalPlayer())
		{
			return;
		}

		StringBuilder sb = new StringBuilder("spotanims=[");
		boolean first = true;
		for (ActorSpotAnim spotAnim : actor.getSpotAnims())
		{
			if (!first)
			{
				sb.append(", ");
			}
			first = false;
			sb.append(spotAnim.getId());
		}
		record("GRAPHIC", sb.append(']').toString());
	}

	/**
	 * The Collection Log page being shown, each time the game draws it: the header texts (the page's name, obtained
	 * count and kill count) and every item with its count and whether it's obtained. Recorded wherever the log is
	 * opened, so a boss's all-time uniques can be read from it later.
	 */
	@Subscribe
	public void onScriptPostFired(ScriptPostFired event)
	{
		if (!enabled || event.getScriptId() != ScriptID.COLLECTION_DRAW_LIST)
		{
			return;
		}
		StringBuilder sb = new StringBuilder("header=[");
		Widget header = client.getWidget(InterfaceID.Collection.HEADER_TEXT);
		Widget[] texts = header != null ? header.getChildren() : null;
		if (texts != null)
		{
			boolean first = true;
			for (Widget text : texts)
			{
				if (text == null || text.getText() == null || text.getText().isEmpty())
				{
					continue;
				}
				sb.append(first ? "" : ", ").append('"').append(text.getText()).append('"');
				first = false;
			}
		}
		sb.append("] items=[");
		Widget items = client.getWidget(InterfaceID.Collection.ITEMS_CONTENTS);
		Widget[] slots = items != null ? items.getChildren() : null;
		if (slots != null)
		{
			boolean first = true;
			for (Widget slot : slots)
			{
				if (slot == null || slot.getItemId() <= 0)
				{
					continue;
				}
				sb.append(first ? "" : ", ").append(describeItem(slot.getItemId(), slot.getItemQuantity()))
					.append(slot.getOpacity() == 0 ? " obtained" : " missing");
				first = false;
			}
		}
		record("CLOG", sb.append(']').toString());
	}

	@Subscribe
	public void onLootReceived(LootReceived event)
	{
		if (!isRecording())
		{
			return;
		}

		StringBuilder sb = new StringBuilder()
			.append("name=\"").append(event.getName()).append('"')
			.append(" type=").append(event.getType())
			.append(" combatLevel=").append(event.getCombatLevel())
			.append(" amount=").append(event.getAmount())
			.append(" items=[");
		boolean first = true;
		for (ItemStack stack : event.getItems())
		{
			if (!first)
			{
				sb.append(", ");
			}
			first = false;
			sb.append(describeItem(stack.getId(), stack.getQuantity()));
		}
		sb.append(']');
		record("LOOT", sb.toString());
	}

	private String describeGear()
	{
		ItemContainer worn = client.getItemContainer(InventoryID.WORN);
		return "weapon=" + wornId(worn, EquipmentInventorySlot.WEAPON)
			+ " shield=" + wornId(worn, EquipmentInventorySlot.SHIELD)
			+ " amulet=" + wornId(worn, EquipmentInventorySlot.AMULET);
	}

	private static int wornId(ItemContainer worn, EquipmentInventorySlot slot)
	{
		if (worn == null)
		{
			return -1;
		}
		Item item = worn.getItem(slot.getSlotIdx());
		return item == null ? -1 : item.getId();
	}

	private static String describeActor(Actor actor)
	{
		if (actor == null)
		{
			return "none";
		}
		if (actor instanceof NPC)
		{
			return "npc:" + ((NPC) actor).getId();
		}
		return "player";
	}

	private void recordGroundItem(String what, TileItem item, LocalPoint localPoint)
	{
		if (!enabled || !(inLair || nearLair || everywhere))
		{
			return;
		}

		WorldPoint location = WorldPoint.fromLocalInstance(client, localPoint);
		record("GROUND", what + " " + describeItem(item.getId(), item.getQuantity())
			+ " ownership=" + item.getOwnership()
			+ " at=" + location.getX() + "," + location.getY() + "," + location.getPlane());
	}

	private void recordEncounterNpc(String what, NPC npc)
	{
		int id = npc.getId();
		if (isRecording() && (encounterNpcs.contains(id) || (everywhere && hasEverywhereName(npc))))
		{
			record("NPC", what + " id=" + id + " name=\"" + npc.getName() + "\" index=" + npc.getIndex());
			if (everywhere && !encounterNpcs.contains(id))
			{
				recordWhere("npc " + what);
			}
		}
	}

	/**
	 * The Theatre of Blood varbits as they are now, so later changes have a starting point.
	 */
	private void recordTobSnapshot()
	{
		record("TOB", varbitSnapshot(TOB_VARBITS));
		record("TFA", varbitSnapshot(TFA_VARBITS));
	}

	private String varbitSnapshot(Map<Integer, String> varbits)
	{
		StringBuilder sb = new StringBuilder("snapshot");
		for (Map.Entry<Integer, String> e : varbits.entrySet())
		{
			sb.append(' ').append(e.getValue()).append('=').append(client.getVarbitValue(e.getKey()));
		}
		return sb.toString();
	}

	/**
	 * Everything in a container, for the raid chests whose contents are the loot.
	 */
	private void recordContainer(String name, ItemContainer container)
	{
		StringBuilder sb = new StringBuilder("contents [");
		boolean first = true;
		for (Map.Entry<Integer, Integer> e : toQuantities(container).entrySet())
		{
			if (!first)
			{
				sb.append(", ");
			}
			first = false;
			sb.append(describeItem(e.getKey(), e.getValue()));
		}
		record(name, sb.append(']').toString());
	}

	private boolean isRecording()
	{
		return enabled && (everywhere || inLair || nearLair || client.getTickCount() <= clickWindowEndTick);
	}

	private static boolean hasEverywhereName(NPC npc)
	{
		String name = npc.getName();
		if (name == null)
		{
			return false;
		}
		for (String part : EVERYWHERE_NPC_NAMES)
		{
			if (name.contains(part))
			{
				return true;
			}
		}
		return false;
	}

	private void recordContainerSnapshots()
	{
		if (!enabled)
		{
			return;
		}

		for (int containerId : new int[]{InventoryID.INV, InventoryID.WORN})
		{
			ItemContainer container = client.getItemContainer(containerId);
			Map<Integer, Integer> quantities = toQuantities(container);
			containerSnapshots.put(containerId, quantities);
			StringBuilder sb = new StringBuilder("snapshot [");
			boolean first = true;
			for (Map.Entry<Integer, Integer> e : quantities.entrySet())
			{
				if (!first)
				{
					sb.append(", ");
				}
				first = false;
				sb.append(describeItem(e.getKey(), e.getValue()));
			}
			record(containerName(containerId), sb.append(']').toString());
		}
	}

	private void record(String category, String details)
	{
		if (!enabled)
		{
			return;
		}

		String prefix = "tick=" + client.getTickCount()
			+ " region=" + templateRegionId
			+ " inLair=" + inLair
			+ ' ' + category;
		writer.append(prefix, details.replace("\r", "\\r").replace("\n", "\\n"));
	}

	/**
	 * Passes the names of players nearby to the writer every tick, and those in the friends list, friends chat, clan
	 * channel and Theatre of Blood party every few ticks.
	 */
	private void learnNames(Player localPlayer)
	{
		if (localPlayer.getName() != null && !deferredNames.isEmpty())
		{
			List<String> deferred = new ArrayList<>(deferredNames);
			deferredNames.clear();
			deferred.forEach(this::learnName);
		}

		for (Player player : client.getTopLevelWorldView().players())
		{
			learnName(player.getName());
		}

		if (client.getTickCount() % NAME_LIST_TICKS != 0)
		{
			return;
		}
		learnNames(client.getFriendContainer());
		FriendsChatManager friendsChat = client.getFriendsChatManager();
		learnNames(friendsChat);
		if (friendsChat != null)
		{
			learnName(friendsChat.getOwner());
		}
		for (ClanChannel channel : new ClanChannel[]{client.getClanChannel(), client.getGuestClanChannel()})
		{
			if (channel != null)
			{
				for (ClanChannelMember member : channel.getMembers())
				{
					learnName(member.getName());
				}
			}
		}
		for (int varc : TOB_PARTY_NAMES)
		{
			learnName(client.getVarcStrValue(varc));
		}
	}

	private void learnNames(NameableContainer<? extends Nameable> container)
	{
		if (container == null)
		{
			return;
		}
		for (Nameable member : container.getMembers())
		{
			if (member != null)
			{
				learnName(member.getName());
			}
		}
	}

	private void learnName(String name)
	{
		String key = PlayerNameScrubber.normalize(name);
		if (key.isEmpty() || learnedNames.contains(key))
		{
			return;
		}
		Player localPlayer = client.getLocalPlayer();
		String localName = localPlayer == null ? null : localPlayer.getName();
		if (localName == null)
		{
			deferredNames.add(name);
			return;
		}
		if (key.equals(PlayerNameScrubber.normalize(localName)))
		{
			return;
		}
		learnedNames.add(key);
		writer.learnName(name);
	}

	private String describeDiff(Map<Integer, Integer> previous, Map<Integer, Integer> current)
	{
		Set<Integer> ids = new TreeSet<>(previous.keySet());
		ids.addAll(current.keySet());

		StringBuilder sb = new StringBuilder();
		for (int id : ids)
		{
			int delta = current.getOrDefault(id, 0) - previous.getOrDefault(id, 0);
			if (delta == 0)
			{
				continue;
			}
			if (sb.length() > 0)
			{
				sb.append(", ");
			}
			sb.append(delta > 0 ? '+' : '-').append(describeItem(id, Math.abs(delta)));
		}
		return sb.toString();
	}

	private String describeItem(int itemId, int quantity)
	{
		return itemManager.getItemComposition(itemId).getName() + " (" + itemId + ") x" + quantity;
	}

	private static Map<Integer, Integer> toQuantities(ItemContainer container)
	{
		Map<Integer, Integer> quantities = new HashMap<>();
		if (container == null)
		{
			return quantities;
		}

		for (Item item : container.getItems())
		{
			if (item.getId() >= 0)
			{
				quantities.merge(item.getId(), item.getQuantity(), Integer::sum);
			}
		}
		return quantities;
	}

	private static String containerName(int containerId)
	{
		return containerId == InventoryID.INV ? "INVENTORY" : "EQUIPMENT";
	}
}
