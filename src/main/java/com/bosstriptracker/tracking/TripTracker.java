package com.bosstriptracker.tracking;

import com.google.gson.Gson;
import com.bosstriptracker.BossTripTrackerConfig;
import com.bosstriptracker.boss.AllTimeSource;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.boss.DropKind;
import com.bosstriptracker.boss.EntryCost;
import com.bosstriptracker.boss.ExpectedDrop;
import com.bosstriptracker.boss.BossRegistry;
import com.bosstriptracker.boss.KillReport;
import com.bosstriptracker.boss.LootChoice;
import com.bosstriptracker.boss.NexBoss;
import com.bosstriptracker.boss.DoomOfMokhaiotlBoss;
import com.bosstriptracker.boss.FortisColosseumBoss;
import com.bosstriptracker.boss.RunOutlook;
import com.bosstriptracker.model.AccountHistory;
import com.bosstriptracker.model.AllTimeCounts;
import com.bosstriptracker.model.BossHistory;
import com.bosstriptracker.model.CollectionLogSnapshot;
import com.bosstriptracker.model.DeathRecord;
import com.bosstriptracker.model.EggPop;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.KillGoal;
import com.bosstriptracker.model.ProfitGoal;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.TripEndReason;
import com.bosstriptracker.model.TripClock;
import com.bosstriptracker.model.SupplyCorrections;
import com.bosstriptracker.model.TripMath;
import com.bosstriptracker.model.VariantFilter;
import com.bosstriptracker.persistence.HistoryStore;
import com.bosstriptracker.persistence.ImportSanitizer;
import com.bosstriptracker.model.Valuation;
import com.bosstriptracker.pricing.PriceBasis;
import com.bosstriptracker.pricing.PriceService;
import com.bosstriptracker.view.BossOption;
import com.bosstriptracker.view.BossOptions;
import com.bosstriptracker.view.HomeView;
import com.bosstriptracker.view.LifetimeView;
import com.bosstriptracker.view.PanelState;
import com.bosstriptracker.view.ProfitGoalView;
import com.bosstriptracker.view.AllTimePvm;
import com.bosstriptracker.view.Wrapped;
import com.bosstriptracker.view.WrappedPeriod;
import com.bosstriptracker.view.Splits;
import com.bosstriptracker.view.TripTags;
import com.bosstriptracker.view.TripView;
import com.bosstriptracker.view.ViewBuilder;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.ActorSpotAnim;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.Hitsplat;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.SkullIcon;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Player;
import net.runelite.api.TileItem;
import net.runelite.api.WorldType;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GraphicChanged;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ItemDespawned;
import net.runelite.api.events.ItemSpawned;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.ScriptID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.RuneScapeProfileType;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.loottracker.LootReceived;
import net.runelite.client.util.QuantityFormatter;
import net.runelite.client.util.Text;
import java.awt.Rectangle;
import com.bosstriptracker.model.DeathRecap;
import com.bosstriptracker.persistence.DeathRecapStore;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.http.api.loottracker.LootRecordType;

/**
 * Tracks boss trips from game events: trip boundaries, kills, loot, supplies, drops and deaths. What is boss
 * specific comes from the {@link BossDefinition} of the area you're in. All state lives on the client thread. It only listens to events and never creates input or draws anything.
 */
@Slf4j
public class TripTracker
{
	private static final int CLICK_MATCH_TICKS = RecentClicks.MATCH_TICKS;
	/**
	 * Paying the aranei scout goes through dialogue, so allow about a minute after clicking it.
	 */
	private static final int GRAVE_MOVE_WINDOW_TICKS = 100;
	/**
	 * Container changes this soon after respawning are the death itself, not consumption.
	 */
	private static final int POST_DEATH_IGNORE_TICKS = 5;
	private static final long PUSH_INTERVAL_MS = 1_000;
	private static final int HISTORY_PAGE = PanelState.HISTORY_PAGE;
	private static final long ACTIVE_SAVE_INTERVAL_MS = 60_000;
	/**
	 * How long a way in that took something (Nex's door) waits for its trip: the bank lobby is in between.
	 */
	private static final long ENTRY_COST_WINDOW_MS = TimeUnit.MINUTES.toMillis(30);
	/**
	 * The team's pile and MVP come in the kill-count message's tick (Nex, 2026-12-09).
	 */
	private static final int TEAM_LOOT_TICKS = 2;

	private static final String OPTION_DROP = SupplyAccounting.OPTION_DROP;
	private static final String OPTION_POLISH = SupplyAccounting.OPTION_POLISH;

	private final Client client;
	private final ClientThread clientThread;
	private final BossTripTrackerConfig config;
	private final PriceService prices;
	private final ViewBuilder viewBuilder;
	private final HistoryStore store;
	private final Gson gson;
	private final ScheduledExecutorService executor;
	private final Consumer<PanelState> stateListener;
	private final Consumer<String> alerter;
	/**
	 * A unique or pet came in, for the automatic screenshots.
	 */
	private final Consumer<BossDefinition> onNotableDrop;
	private final java.util.function.Consumer<BossDefinition> onLairEntered;
	private final AllTimeRecords allTimeRecords;
	private final PvmRecords pvmRecords;
	private final InventoryLedger ledger;
	private final AttemptCost attemptCost = new AttemptCost();
	private final BossRegistry registry;
	private final RecentClicks recentClicks = new RecentClicks();
	/**
	 * What the parts of the tracker share: the trip in progress, where you are, the loaded history.
	 */
	private final TripSession s = new TripSession();
	private final HistoryKeeper keeper;
	private final RaidSession raids;
	private final LootRecorder loot;
	private final SupplyRecorder supplies;
	private final EggTracker eggTracker;
	private final PolishTracker polishTracker;
	/**
	 * Items any boss converts rather than uses up (eggs, tarnished items), wherever they are converted.
	 */
	private final Set<Integer> convertedItems = new HashSet<>();
	private final Set<Integer> bossNpcIds = new HashSet<>();
	private final Map<String, String> bossNames = new HashMap<>();

	private final LeaveDelay leaveDelay = new LeaveDelay();
	private final EntryEvidence entryEvidence = new EntryEvidence();
	private EntryCost pendingEntryCost;
	private BossDefinition pendingEntryCostBoss;
	private long pendingEntryCostAt;
	private Map<String, Long> teamPile;
	private Kill teamPileKill;
	/**
	 * The most players seen in the area since the boss appeared, for {@link BossDefinition#isTeamCountedInArea()}
	 * bosses: a teammate who leaves or dies before the kill was still in the team (Nex, KC 3,068 of 2026-12-09).
	 */
	private int teamPeak;
	private DeathRecord pendingDeath;
	/**
	 * The trip with {@link #pendingDeath}, and the death's place in it: the trip has ended, so the death is changed
	 * through {@link #pendingDeathForChange()}.
	 */
	private Trip pendingDeathTrip;
	private int pendingDeathIndex;
	private BossDefinition deathBoss;
	private int graveWindowEndTick = -1;
	/**
	 * Whether {@link #pendingDeath}'s fee is an estimate from the gravestone's brackets, to be replaced by what the
	 * game charges.
	 */
	private boolean pendingFeeEstimated;
	/**
	 * Tick of a death that ended the trip on the spot (respawn inside the area), so the death message a few ticks
	 * later isn't a second death.
	 */

	private final ChargeCounter chargeCounter;
	/**
	 * Last time the player dealt a hitsplat in the lair (or entered it), for the idle pause.
	 */
	private long lastActivityAt;
	/**
	 * The Colosseum's between-waves screen as last read, and the trip it was read on.
	 */
	private StakeReading stakeReading;
	private Trip stakeTrip;
	private boolean runeIdsLoaded;

	private long lastPeriodicSave;
	private long lastPushAt;
	/**
	 * RuneLite's all-time records for the shown boss and chip, read again only when they change.
	 */
	private AllTimeCounts allTimeCache;
	private String allTimeCacheKey;
	/**
	 * The boss whose lobby scoreboard is open, read each tick until it closes; null otherwise.
	 */
	private BossDefinition scoreboardBoss;
	/**
	 * Goes up whenever RuneLite's records may have changed, so what is worked out from all of them is read again.
	 */
	private long recordsVersion;
	/**
	 * The Home page, worked out again only when the history, RuneLite's records, the prices used or the day change.
	 */
	private HomeView homeCache;
	private String homeCacheKey;
	private Valuation homeValuation;
	/**
	 * RuneLite's records could be read when the Home page was last worked out (logged in, prices loaded).
	 */
	private boolean homeReadable;
	private List<TripView> historyViews = Collections.emptyList();

	private final DeathRecapStore recapStore;
	private final DeathReplay deathReplay;
	/**
	 * Whether replay frames are being kept, and the death whose replay is written once its last frame is in.
	 */
	private boolean replayRunning;
	private long replayDiedAt;
	private final DeathRecorder deathRecorder = new DeathRecorder();
	/**
	 * This account's death recaps, oldest first.
	 */
	private List<DeathRecap> recaps = new ArrayList<>();
	/**
	 * Where the replays of those deaths were saved, by the time of the death.
	 */
	private final Map<Long, String> replays = new HashMap<>();
	/**
	 * The NPCs attacking or otherwise facing you, read once in a tick in which you are hit.
	 */
	private List<String> facingMe = Collections.emptyList();
	private int facingTick = -1;
	/**
	 * The projectiles aimed at you, and the NPCs whose projectiles land in the tick now running.
	 */
	private final IncomingProjectiles<Projectile> incoming = new IncomingProjectiles<>();
	private List<String> landingOnMe = Collections.emptyList();
	/**
	 * A death in the tick now running: its recap is made when the tick is over.
	 */
	private Trip recapTrip;
	private BossDefinition recapBoss;
	private long recapDiedAt;
	private List<TripTags.Count> historyTags = Collections.emptyList();
	/**
	 * What the finished trips since the profit goal was set have made, and what that was worked out from.
	 */
	private long profitGoalClosed;
	private long profitGoalVersion = -1;
	private long profitGoalSince;
	private Trip profitGoalOpen;
	/**
	 * The shown boss's newest finished trip, whatever tag History is filtered by.
	 */
	private TripView lastFinishedView;
	private int historyTotal;
	private int historyLimit = HISTORY_PAGE;

	public TripTracker(Client client, ClientThread clientThread, BossTripTrackerConfig config,
		PriceService prices, HistoryStore store, DeathRecapStore recapStore, DeathReplay deathReplay, Gson gson,
		ScheduledExecutorService executor,
		Consumer<PanelState> stateListener, Consumer<String> alerter, Consumer<BossDefinition> onNotableDrop,
		java.util.function.Consumer<BossDefinition> onLairEntered, ConfigManager configManager, BossRegistry registry)
	{
		this.onNotableDrop = onNotableDrop;
		this.client = client;
		this.clientThread = clientThread;
		this.config = config;
		this.prices = prices;
		this.viewBuilder = new ViewBuilder(prices);
		this.store = store;
		this.recapStore = recapStore;
		this.deathReplay = deathReplay;
		this.gson = gson;
		this.executor = executor;
		this.stateListener = stateListener;
		this.alerter = alerter;
		this.onLairEntered = onLairEntered;
		this.allTimeRecords = new AllTimeRecords(configManager, gson);
		this.pvmRecords = new PvmRecords(configManager, gson);
		this.keeper = new HistoryKeeper(s, store, gson, executor, clientThread, registry);
		this.ledger = new InventoryLedger(client);
		TrackerHost host = new Host();
		this.eggTracker = new EggTracker(registry, prices, recentClicks, host);
		this.loot = new LootRecorder(s, keeper, client, prices, eggTracker, new LootRecorder.Host()
		{
			@Override
			public void alertForDrop(BossDefinition boss, int itemId, long quantity)
			{
				TripTracker.this.alertForDrop(boss, itemId, quantity);
			}

			@Override
			public void alertPet(String message)
			{
				TripTracker.this.alertPet(message);
			}

			@Override
			public void ownDropPickedUp(int itemId, long quantity)
			{
				supplies.ownDropPickedUp(itemId, quantity);
			}

			@Override
			public void ownAmmoPickedUp(int itemId, long quantity)
			{
				ItemEntries.reduce(s.currentTrip.getSupplies(), itemId, false, quantity);
				s.viewDirty = true;
				keeper.requestSave();
			}
		});
		this.raids = new RaidSession(s, keeper, registry, prices, new RaidSession.Host()
		{
			@Override
			public void recordKill(Integer killCount, String variant, int tick, long now)
			{
				loot.recordKill(killCount, variant, tick, now);
			}

			@Override
			public Kill lootKill()
			{
				return loot.getLootKill();
			}

			@Override
			public void markDead(long now)
			{
				TripTracker.this.markDead(now, false);
			}

			@Override
			public void wiped(long now)
			{
				TripTracker.this.wipedInRaid();
			}

			@Override
			public void expectReclaimFee(DeathRecord death)
			{
				TripTracker.this.expectReclaimFee(death);
			}

			@Override
			public void alertForDrop(BossDefinition boss, int itemId, long quantity)
			{
				TripTracker.this.alertForDrop(boss, itemId, quantity);
			}

			@Override
			public void alertPet(String message)
			{
				TripTracker.this.alertPet(message);
			}

			@Override
			public Integer killCount(String key)
			{
				return allTimeRecords.killCount(key);
			}
		});
		this.chargeCounter = new ChargeCounter(prices::isMeleeWeapon);
		this.registry = registry;
		this.polishTracker = new PolishTracker(registry, prices, host);
		this.supplies = new SupplyRecorder(s, keeper, config, prices, recentClicks, eggTracker, polishTracker, loot, raids,
			convertedItems, this::recordGraveMovePayment);
		supplies.setOnEaten(itemId ->
		{
			if (isRecapping())
			{
				deathRecorder.consumed(itemId);
			}
		});
		for (BossDefinition boss : registry.all())
		{
			convertedItems.addAll(boss.getConvertedItems());
			bossNpcIds.addAll(boss.getBossNpcIds());
		}
		BossDefinition saved = registry.byId(config.selectedBoss());
		s.selectedBoss = saved != null ? saved : registry.first();
	}

	/**
	 * Call on the client thread after registering, to pick up a session that is already logged in.
	 */
	public void start()
	{
		if (client.getGameState() == GameState.LOGGED_IN)
		{
			ensureAccountLoaded();
			ItemContainer worn = client.getItemContainer(InventoryID.WORN);
			chargeCounter.gearChanged(client.getTickCount(), gear(worn));
			supplies.wornChanged(worn);
		}
		pushState();
	}

	/**
	 * Saves now (the trip in progress included) and forgets the session. Client thread.
	 */
	public void shutDown()
	{
		keeper.finalSave(() -> { });
		resetSession();
	}

	/**
	 * Forgets everything tied to the game session: the dead flag, pending drops and ground items, the current kill's
	 * loot state and every tick-based window (corpse, gravestone, polishing, eggs). Trips and history are kept. Call
	 * on logout, account switch, shutdown and when the live trip is deleted.
	 */
	private void resetSession()
	{
		s.dead = false;
		s.deathTick = -1;
		s.deathEndsTripAt = null;
		s.ignoreDeltasUntilTick = -1;
		graveWindowEndTick = -1;
		supplies.reset();
		loot.resetKillState();
		leaveDelay.inside();
		entryEvidence.clear();
		loot.resetFight();
		recentClicks.clear();
		ledger.reset();
		attemptCost.reset();
		chargeCounter.reset();
		polishTracker.reset();
		eggTracker.reset();
		raids.reset();
		deathRecorder.clear();
		forgetAttackers();
		recapTrip = null;
		replayDiedAt = 0;
		stopReplay();
	}

	/**
	 * Saves now (the trip in progress included). Client thread.
	 *
	 * @param written runs once the file is written (or at once if there is nothing to save)
	 */
	public void finalSave(Runnable written)
	{
		keeper.finalSave(written);
	}

	/**
	 * @return this account's full history (every boss) as JSON, made when called (on the IO thread), or null if none
	 * is loaded. Client thread.
	 */
	public Supplier<String> exportJson()
	{
		return keeper.exportJson();
	}

	/**
	 * @return the shown boss's completed trips as CSV, or null if no history is loaded. Client thread.
	 */
	public Supplier<String> exportCsv()
	{
		priceBasis();
		return keeper.exportCsv(viewBuilder::shown);
	}

	/**
	 * The bosses this version tracks, for checking an import. Any thread.
	 */
	public Set<String> knownBossIds()
	{
		return keeper.knownBossIds();
	}

	/**
	 * Describes what importing would do, or returns an error message starting with "!". Client thread.
	 */
	public String describeImport(AccountHistory imported)
	{
		return keeper.describeImport(imported);
	}

	// ---- Panel actions (call on the client thread) ----

	/**
	 * Shows this boss's trips and stats in the panel. Tracking carries on whatever is shown.
	 */
	public void selectBoss(String bossId)
	{
		BossDefinition boss = registry.byId(bossId);
		if (boss == null || boss == s.selectedBoss)
		{
			return;
		}
		s.selectedBoss = boss;
		s.selectedVariant = null;
		s.selectedTag = null;
		historyLimit = HISTORY_PAGE;
		config.setSelectedBoss(boss.getId());
		historyChanged();
		pushState();
	}

	/**
	 * @param variant a variant id of the shown boss, or null for All
	 */
	public void selectVariant(String variant)
	{
		s.selectedVariant = variant;
		historyLimit = HISTORY_PAGE;
		historyChanged();
		pushState();
	}

	/**
	 * Sets the account's profit goal, counted from now. An item's target is its price whenever it's shown; the
	 * price now is kept for when the price list isn't loaded.
	 *
	 * @param targetGp the GP to earn; ignored with an item
	 * @param itemId   the item to save for, or 0; both 0 removes the goal
	 */
	public void setProfitGoal(long targetGp, int itemId)
	{
		if (s.history == null || s.readOnly)
		{
			return;
		}
		long target = itemId > 0 ? prices.price(itemId) : targetGp;
		if (target <= 0)
		{
			s.history.setProfitGoal(null);
		}
		else
		{
			ProfitGoal goal = new ProfitGoal();
			goal.setTargetGp(Math.min(target, ImportSanitizer.MAX_GOAL));
			goal.setItemId(Math.max(0, itemId));
			goal.setStartedAt(System.currentTimeMillis());
			s.history.setProfitGoal(goal);
		}
		profitGoalVersion = -1;
		s.viewDirty = true;
		keeper.requestSave();
		pushState();
	}

	/**
	 * The profit goal as shown: what the trips since it was set have made, and how far that is at the shown boss.
	 */
	private Valuation profitGoalValuation;
	private Valuation shownValuation;
	/**
	 * The account type varbit (VarbitID.IRONMAN) as last read while logged in; 0 (not an ironman) until then.
	 */
	private int accountType;

	/**
	 * The boss's uniques by name, for picking a teammate's drop.
	 */
	private Map<Integer, String> uniqueNames(BossDefinition boss)
	{
		return uniqueNames.computeIfAbsent(boss.getId(), id ->
		{
			Map<Integer, String> names = new LinkedHashMap<>();
			for (ExpectedDrop drop : boss.getDrops())
			{
				if (drop.getKind() == DropKind.UNIQUE)
				{
					names.put(drop.getItemId(), prices.name(drop.getItemId()));
				}
			}
			return Collections.unmodifiableMap(names);
		});
	}

	private final Map<String, Map<Integer, String>> uniqueNames = new HashMap<>();

	/**
	 * A trip's net profit as the panel shows it: at the chosen prices, with its split.
	 */
	private long shownNet(String bossId, Trip trip)
	{
		BossDefinition boss = bossId == null ? null : registry.byId(bossId);
		return TripMath.netProfit(boss == null ? trip : viewBuilder.shown(boss, trip));
	}

	private ProfitGoalView profitGoal(BossDefinition boss, LifetimeView lifetime)
	{
		ProfitGoal goal = s.history == null ? null : s.history.getProfitGoal();
		if (goal == null)
		{
			return null;
		}
		Valuation valuation = viewBuilder.getValuation();
		if (profitGoalVersion != s.historyVersion || profitGoalSince != goal.getStartedAt() || profitGoalOpen != s.currentTrip
			|| profitGoalValuation != valuation)
		{
			profitGoalValuation = valuation;
			// Finished trips only change with the history; the trip in progress is added as it stands
			profitGoalVersion = s.historyVersion;
			profitGoalSince = goal.getStartedAt();
			profitGoalOpen = s.currentTrip;
			profitGoalClosed = ProfitGoalView.earned(s.history, goal.getStartedAt(), s.currentTrip, this::shownNet);
		}
		long earned = profitGoalClosed + (s.currentTrip != null && s.currentTrip.getStartedAt() >= goal.getStartedAt()
			? shownNet(s.tripBoss == null ? null : s.tripBoss.getId(), s.currentTrip) : 0);
		long price = goal.getItemId() > 0 ? prices.price(goal.getItemId()) : 0;
		long perHour = lifetime == null ? 0 : TripMath.gpPerHour(lifetime.getNetProfit(), lifetime.getActiveMs());
		int finished = lifetime == null ? 0 : lifetime.getNetPerTrip().size();
		long perTrip = finished == 0 ? 0 : lifetime.getNetPerTrip().stream().mapToLong(Long::longValue).sum() / finished;
		return new ProfitGoalView(price > 0 ? price : goal.getTargetGp(), goal.getItemId(),
			goal.getItemId() > 0 ? prices.name(goal.getItemId()) : null, earned, goal.getStartedAt(),
			Math.max(0, perHour), Math.max(0, perTrip), boss.getDisplayName());
	}

	/**
	 * @param tag a tag on the shown boss's trips (yours or an automatic one), or null for every trip
	 */
	public void selectTag(String tag)
	{
		s.selectedTag = tag == null || tag.trim().isEmpty() ? null : tag.trim();
		historyLimit = HISTORY_PAGE;
		historyChanged();
		pushState();
	}

	/**
	 * Replaces a trip's own tags (cleaned as an import's would be); none removes them.
	 */
	public void setTripTags(String tripId, List<String> tags)
	{
		if (s.history == null || s.readOnly)
		{
			return;
		}
		for (BossHistory boss : s.history.getBosses().values())
		{
			Trip trip = keeper.editable(HistoryKeeper.findTrip(boss, tripId));
			if (trip != null)
			{
				trip.setTags(ImportSanitizer.cleanTags(tags));
				if (s.selectedTag != null && boss == s.history.boss(s.selectedBoss.getId())
					&& boss.getTrips().stream().noneMatch(t -> !t.isOpen() && TripTags.matches(s.selectedBoss, t, s.selectedTag, viewBuilder.getSetups())))
				{
					// The last trip with the tag shown lost it
					s.selectedTag = null;
				}
				historyChanged();
				keeper.requestSave();
				pushState();
				return;
			}
		}
	}

	/**
	 * Marks a trip's uniques as split between this many people, or not split for fewer than two.
	 */
	public void setTripSplit(String tripId, int size)
	{
		editTrip(tripId, (boss, trip) ->
		{
			trip.setSplitSize(size < 2 ? null : Math.min(size, Splits.MAX_SIZE));
			return true;
		});
	}

	/**
	 * Adds a unique a teammate got to a trip's last kill: the item and its price now, never whose it was.
	 *
	 * @param itemId one of the trip's boss's uniques
	 */
	public void addTeamDrop(String tripId, int itemId)
	{
		editTrip(tripId, (boss, trip) ->
		{
			boolean unique = boss.getDrops().stream()
				.anyMatch(drop -> drop.getKind() == DropKind.UNIQUE && drop.getItemId() == itemId);
			return unique && Splits.addTeamDrop(trip, itemId, prices.price(itemId));
		});
	}

	/**
	 * Takes a teammate's unique off a trip again.
	 *
	 * @param index its place among the trip's teammates' drops, as the trip's card lists them
	 */
	public void removeTeamDrop(String tripId, int index)
	{
		editTrip(tripId, (boss, trip) -> Splits.removeTeamDrop(trip, index));
	}

	/**
	 * Changes a saved trip from its card, then saves and redraws.
	 *
	 * @param change returns whether it changed anything
	 */
	private void editTrip(String tripId, java.util.function.BiPredicate<BossDefinition, Trip> change)
	{
		if (s.history == null || s.readOnly)
		{
			return;
		}
		for (Map.Entry<String, BossHistory> e : s.history.getBosses().entrySet())
		{
			BossDefinition boss = registry.byId(e.getKey());
			Trip trip = boss == null ? null : keeper.editable(HistoryKeeper.findTrip(e.getValue(), tripId));
			if (trip != null)
			{
				if (change.test(boss, trip))
				{
					historyChanged();
					keeper.requestSave();
					pushState();
				}
				return;
			}
		}
	}

	/**
	 * Shows the next page of older trips in History.
	 */
	public void showMoreHistory()
	{
		historyLimit += HISTORY_PAGE;
		s.historyDirty = true;
		pushState();
	}

	/**
	 * Makes sure a finished trip of the shown boss is among the History cards, paging in older ones if needed.
	 */
	public void showTrip(String tripId)
	{
		BossHistory bossHistory = s.history == null ? null : s.history.getBosses().get(s.selectedBoss.getId());
		if (bossHistory == null)
		{
			return;
		}
		int position = 0;
		List<Trip> trips = bossHistory.getTrips();
		for (int i = trips.size() - 1; i >= 0; i--)
		{
			Trip trip = trips.get(i);
			if (trip.isOpen() || !VariantFilter.matches(trip, s.selectedVariant))
			{
				continue;
			}
			position++;
			if (trip.getId().equals(tripId))
			{
				if (position > historyLimit)
				{
					historyLimit = ((position + HISTORY_PAGE - 1) / HISTORY_PAGE) * HISTORY_PAGE;
					s.historyDirty = true;
					pushState();
				}
				return;
			}
		}
	}

	/**
	 * Whether RuneLite's price list has loaded; before it has, every item is worth 0. Client thread.
	 */
	public boolean pricesLoaded()
	{
		return prices.pricesLoaded();
	}

	/**
	 * Every boss RuneLite has a kill count or loot for, on one card: it needs nothing this plugin tracked, so it works
	 * on the day of install. Null when logged out, before RuneLite's prices have loaded, or when RuneLite has no boss
	 * records for the account. Client thread.
	 *
	 * @param showName whether the card carries the account's name
	 */
	public AllTimePvm allTimePvm(boolean showName)
	{
		// Priced as everything else here is: ItemManager's price for the item, which takes a bank note as its item and
		// an untradeable drop (the Elder venator fang) as the tradeable item RuneLite maps it to
		if (!prices.pricesLoaded())
		{
			return null;
		}
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return null;
		}
		String name = !showName ? null : s.history != null && s.history.getLastDisplayName() != null
			? s.history.getLastDisplayName() : client.getLocalPlayer() != null ? client.getLocalPlayer().getName() : null;
		List<AllTimePvm.Luck> luck = new ArrayList<>();
		for (BossDefinition boss : registry.all())
		{
			BossHistory bossHistory = s.history == null ? null : s.history.getBosses().get(boss.getId());
			AllTimePvm.Luck bossLuck = viewBuilder.allTimeLuck(boss, bossHistory, everything(boss, bossHistory));
			if (bossLuck != null)
			{
				luck.add(bossLuck);
			}
		}
		AllTimePvm card = pvmRecords.read(registry.all(), prices, name, System.currentTimeMillis(), luck);
		return card == null ? null : card.toBuilder().combatTasks(combatTasks()).logSlots(client.getVarpValue(VarPlayerID.COLLECTION_COUNT))
			.logSlotsMax(client.getVarpValue(VarPlayerID.COLLECTION_COUNT_MAX)).build();
	}

	/**
	 * Combat achievement tasks done, every tier together, as the game counts them.
	 */
	private int combatTasks()
	{
		return client.getVarbitValue(VarbitID.CA_TOTAL_TASKS_COMPLETED_EASY) + client.getVarbitValue(VarbitID.CA_TOTAL_TASKS_COMPLETED_MEDIUM)
			+ client.getVarbitValue(VarbitID.CA_TOTAL_TASKS_COMPLETED_HARD) + client.getVarbitValue(VarbitID.CA_TOTAL_TASKS_COMPLETED_ELITE)
			+ client.getVarbitValue(VarbitID.CA_TOTAL_TASKS_COMPLETED_MASTER)
			+ client.getVarbitValue(VarbitID.CA_TOTAL_TASKS_COMPLETED_GRANDMASTER);
	}

	/**
	 * A boss's all-time records, every mode together: RuneLite's Loot Tracker and Chat Commands, with the boss's
	 * Collection Log page where one was read. Null when there is neither.
	 */
	private AllTimeCounts everything(BossDefinition boss, BossHistory bossHistory)
	{
		AllTimeCounts record = AllTimeRecords.inUnits(allTimeRecords.read(boss.getAllTimeSources(), null), boss.recordKillUnits());
		CollectionLogSnapshot log = bossHistory == null ? null : bossHistory.getCollectionLog();
		return SharedLogDrops.add(ScoreboardCounts.apply(CollectionLogMerge.merge(record, log, boss, null), boss, log,
			trackedKills(bossHistory)), sharedLogDrops(boss));
	}

	/**
	 * Every boss with drops that several Collection Log pages list, as {@link SharedLogDrops} reads them.
	 */
	private List<SharedLogDrops.Page> sharedLogPages()
	{
		List<SharedLogDrops.Page> pages = new ArrayList<>();
		for (BossDefinition other : registry.all())
		{
			if (!SharedLogDrops.hasShared(other))
			{
				continue;
			}
			BossHistory history = s.history == null ? null : s.history.getBosses().get(other.getId());
			Integer killCount = null;
			for (AllTimeSource source : other.getAllTimeSources())
			{
				Integer saved = allTimeRecords.killCount(source.getKillCountKey());
				if (saved != null)
				{
					killCount = killCount == null ? saved : Integer.valueOf(killCount + saved);
				}
			}
			pages.add(new SharedLogDrops.Page(other, AllTimeRecords.inUnits(allTimeRecords.read(other.getAllTimeSources(), null),
				other.recordKillUnits()), killCount, history == null ? null : history.getCollectionLog()));
		}
		return pages;
	}

	/**
	 * What the Collection Log has of a boss's shared drops beyond every Loot Tracker record, when this boss is where it
	 * most likely dropped; null for a boss with no such drops.
	 */
	private Map<Integer, Integer> sharedLogDrops(BossDefinition boss)
	{
		return SharedLogDrops.hasShared(boss) ? SharedLogDrops.credit(sharedLogPages()).get(boss.getId()) : null;
	}

	/**
	 * Every boss's trips in a year or month as a Wrapped card: the period asked for or, when it has too few trips,
	 * the one before it. Null when neither has enough, or no history is loaded. Client thread.
	 *
	 * @param showName whether the card carries the account's name
	 */
	public Wrapped wrapped(WrappedPeriod period, boolean showName)
	{
		Wrapped card = wrappedIn(period, showName);
		return card != null ? card : wrappedIn(period.previous(), showName);
	}

	/**
	 * The Wrapped card of exactly this period; null when it has too few trips, or no history is loaded.
	 */
	private Wrapped wrappedIn(WrappedPeriod period, boolean showName)
	{
		if (s.history == null)
		{
			return null;
		}
		List<Wrapped.Source> sources = new ArrayList<>();
		boolean loggedIn = client.getGameState() == GameState.LOGGED_IN;
		priceBasis();
		for (BossDefinition boss : registry.all())
		{
			BossHistory bossHistory = s.history.getBosses().get(boss.getId());
			if (bossHistory != null)
			{
				List<Trip> shown = new ArrayList<>();
				for (Trip trip : bossHistory.getTrips())
				{
					shown.add(viewBuilder.shown(boss, trip));
				}
				// What the account has ever had of the boss's drops says which of the period's were firsts
				AllTimeCounts ever = loggedIn ? everything(boss, bossHistory) : null;
				sources.add(new Wrapped.Source(boss, shown, ever == null ? null : ever.getDrops()));
			}
		}
		String name = showName ? s.history.getLastDisplayName() : null;
		long now = System.currentTimeMillis();
		// What RuneLite's Loot Tracker has for the account, any boss: the card takes the records that fall in its period
		Wrapped.Records records = client.getGameState() == GameState.LOGGED_IN && prices.pricesLoaded()
			? new Wrapped.Records(pvmRecords.bossRecords(registry.all(), prices), prices::price, prices::canonicalize)
			: Wrapped.Records.NONE;
		Wrapped card = Wrapped.of(sources, records, period, ZoneId.systemDefault(), name, now, prices::name, prices::isFood);
		// The card travels without the settings beside it, so it says what its tracked loot is valued at
		return card == null ? null : card.withValuedAt(s.priceBasis.wrappedNote()).toBuilder()
			.combatTasks(loggedIn ? combatTasks() : 0).build();
	}

	/**
	 * Sets (or with null clears) the kill count of your last unique from before tracking, for the shown boss.
	 */
	/**
	 * Adds uniques lost to a death on runs before tracking to the shown boss.
	 */
	public void addPastLostUnique(int itemId, int count)
	{
		BossHistory boss = writableHistory(s.selectedBoss);
		if (boss == null || count <= 0 || !s.selectedBoss.isUnique(itemId))
		{
			return;
		}
		if (boss.getPastLostUniques() == null)
		{
			boss.setPastLostUniques(new LinkedHashMap<>());
		}
		boss.getPastLostUniques().merge(itemId, Math.min(count, 1000), (a, b) -> Math.min(1000, a + b));
		historyChanged();
		keeper.saveNow();
		pushState();
	}

	/**
	 * Forgets the shown boss's uniques entered as lost before tracking.
	 */
	public void clearPastLostUniques()
	{
		BossHistory boss = writableHistory(s.selectedBoss);
		if (boss == null || boss.getPastLostUniques() == null)
		{
			return;
		}
		boss.setPastLostUniques(null);
		historyChanged();
		keeper.saveNow();
		pushState();
	}

	public void setLastUniqueKc(Integer killCount)
	{
		BossHistory boss = writableHistory(s.selectedBoss);
		if (boss == null)
		{
			return;
		}
		boss.setLastUniqueKc(killCount);
		historyChanged();
		keeper.saveNow();
		pushState();
	}

	public void deleteTrip(String tripId)
	{
		if (s.history == null || s.readOnly)
		{
			return;
		}

		for (BossHistory boss : s.history.getBosses().values())
		{
			Trip trip = HistoryKeeper.findTrip(boss, tripId);
			if (trip == null)
			{
				continue;
			}
			boss.getTrips().remove(trip);
			forgetRecaps(recap -> recap.getTripId().equals(trip.getId()));
			if (trip == s.currentTrip)
			{
				forgetCurrentTrip();
				resetSession();
			}
			else
			{
				keeper.monthChanged(keeper.bossIdOf(boss), trip);
			}
			if (trip == s.lastEndedTrip)
			{
				s.lastEndedTrip = null;
			}
			if (pendingDeathTrip != null && pendingDeathTrip.getId().equals(trip.getId()))
			{
				pendingDeath = null;
				pendingDeathTrip = null;
			}
		}
		historyChanged();
		keeper.saveNow();
		pushState();
	}

	/**
	 * Deletes every trip of the shown boss.
	 */
	public void clearHistory()
	{
		BossHistory boss = writableHistory(s.selectedBoss);
		if (boss == null)
		{
			return;
		}

		for (Trip trip : boss.getTrips())
		{
			keeper.monthChanged(s.selectedBoss.getId(), trip);
		}
		boss.getTrips().clear();
		String clearedBoss = s.selectedBoss.getId();
		forgetRecaps(recap -> recap.getBossId().equals(clearedBoss));
		if (s.tripBoss == s.selectedBoss)
		{
			forgetCurrentTrip();
			pendingDeath = null;
			pendingDeathTrip = null;
			resetSession();
		}
		if (s.lastEndedBoss == s.selectedBoss)
		{
			s.lastEndedTrip = null;
		}
		historyChanged();
		keeper.saveNow();
		pushState();
	}

	private void forgetCurrentTrip()
	{
		s.currentTrip = null;
		s.tripBoss = null;
		s.suspendedAt = null;
		s.suspendedOutside = false;
		s.inLairPause = null;
		loot.forgetKill();
	}

	/**
	 * Adds trips, egg pops and polish outcomes from an export that aren't already here, boss by boss. Client thread.
	 */
	public void importHistory(AccountHistory imported, int sourceVersion)
	{
		if (keeper.describeImport(imported).startsWith("!"))
		{
			return;
		}
		if (sourceVersion < SupplyCorrections.SCYTHE_FIXED_IN_SCHEMA)
		{
			SupplyCorrections.repriceScythe(imported, prices.price(ItemID.BLOODRUNE));
		}

		imported.getBosses().forEach((bossId, theirs) ->
		{
			BossHistory mine = s.history.boss(bossId);
			for (Trip trip : theirs.getTrips())
			{
				if (HistoryKeeper.isImportable(trip, mine))
				{
					mine.getTrips().add(trip);
					keeper.monthChanged(bossId, trip);
				}
			}
			mine.getTrips().sort(Comparator.comparingLong(Trip::getStartedAt));

			for (EggPop pop : theirs.getEggPops())
			{
				boolean known = mine.getEggPops().stream()
					.anyMatch(p -> p.getAt() == pop.getAt() && p.getEggItemId() == pop.getEggItemId());
				if (!known)
				{
					mine.getEggPops().add(pop);
				}
			}
			mine.getEggPops().sort(Comparator.comparingLong(EggPop::getAt));

			// The game's own dry streak counts: keep the most recent
			if (theirs.getGameDryStreakKc() != null
				&& (mine.getGameDryStreakKc() == null || theirs.getGameDryStreakKc() > mine.getGameDryStreakKc()))
			{
				mine.setGameDryStreak(theirs.getGameDryStreak());
				mine.setGameDryStreakKc(theirs.getGameDryStreakKc());
			}
			if (theirs.getGameTeamDryStreakAt() != null
				&& (mine.getGameTeamDryStreakAt() == null || theirs.getGameTeamDryStreakAt() > mine.getGameTeamDryStreakAt()))
			{
				mine.setGameTeamDryStreak(theirs.getGameTeamDryStreak());
				mine.setGameTeamDryStreakAt(theirs.getGameTeamDryStreakAt());
			}

			// Tallies can't be told apart, so keep the larger count rather than adding (re-importing is safe)
			theirs.getPolishOutcomes().forEach((tarnished, outcomes) ->
			{
				Map<Integer, Integer> tally = mine.getPolishOutcomes().computeIfAbsent(tarnished, k -> new LinkedHashMap<>());
				outcomes.forEach((result, count) -> tally.merge(result, count, Math::max));
			});
		});

		historyChanged();
		keeper.saveNow();
		pushState();
	}

	/**
	 * Sets the shown boss's kill goal target. 0 or less removes it.
	 *
	 * @param countFrom when the count starts: now or a trip's start (that trip and every later one count). Null
	 *                  keeps a running goal's count; a new goal then counts from this boss's trip in progress, so
	 *                  its kills so far aren't lost, or else from now.
	 */
	public void setGoal(int target, Long countFrom)
	{
		BossHistory boss = writableHistory(s.selectedBoss);
		if (boss == null)
		{
			return;
		}
		if (target <= 0)
		{
			boss.setGoal(null);
		}
		else if (boss.getGoal() == null || countFrom != null)
		{
			long startedAt;
			if (countFrom != null)
			{
				startedAt = countFrom;
			}
			else
			{
				boolean onTrip = s.currentTrip != null && s.tripBoss == s.selectedBoss;
				startedAt = onTrip ? s.currentTrip.getStartedAt() : System.currentTimeMillis();
			}
			boss.setGoal(KillGoal.startingAt(target, startedAt, boss.getTrips()));
		}
		else
		{
			boss.getGoal().setTarget(target);
		}
		s.viewDirty = true;
		keeper.saveNow();
		pushState();
	}

	/**
	 * Pause or resume the trip clock (and with it the goal clock) while in the boss's area on a trip.
	 */
	public void togglePause()
	{
		if (!s.inArea || s.currentTrip == null || s.suspendedAt != null)
		{
			return;
		}
		long now = System.currentTimeMillis();
		if (s.inLairPause == null)
		{
			pauseInLair(TripSession.InLairPause.MANUAL, now);
		}
		else
		{
			resumeInLair(now);
		}
	}

	/**
	 * @param end when the clock stops; for an idle pause this is the last hit, so the idle time is left out
	 */
	private void pauseInLair(TripSession.InLairPause reason, long end)
	{
		TripClock.stop(s.currentTrip, goal(), end);
		s.currentTrip.setLastActiveAt(end);
		s.inLairPause = reason;
		s.viewDirty = true;
		keeper.requestSave();
		pushState();
	}

	private void resumeInLair(long now)
	{
		s.inLairPause = null;
		lastActivityAt = now;
		TripClock.start(s.currentTrip, now);
		s.currentTrip.setLastActiveAt(now);
		s.viewDirty = true;
		keeper.requestSave();
		pushState();
	}

	/**
	 * The goal whose clock runs with the current trip.
	 */
	private KillGoal goal()
	{
		return s.history == null || s.tripBoss == null ? null : s.history.boss(s.tripBoss.getId()).getGoal();
	}

	private long idlePauseMs()
	{
		return TimeUnit.SECONDS.toMillis(config.idlePauseSeconds());
	}

	/**
	 * Restarts the shown boss's goal kill count and clock from {@code countFrom}: now, or a trip's start.
	 */
	public void restartGoalFrom(long countFrom)
	{
		BossHistory boss = writableHistory(s.selectedBoss);
		if (boss == null || boss.getGoal() == null)
		{
			return;
		}
		boss.setGoal(KillGoal.startingAt(boss.getGoal().getTarget(), countFrom, boss.getTrips()));
		s.viewDirty = true;
		keeper.saveNow();
		pushState();
	}

	public void refreshView()
	{
		allTimeRecordsInvalid();
		historyChanged();
		pushState();
	}

	/**
	 * RuneLite's Loot Tracker or Chat Commands saved a record, which it does some seconds after a drop or kill.
	 * The luck numbers read those records, so show the new values.
	 */
	public void allTimeRecordsChanged(String group, String key)
	{
		allTimeRecordsInvalid();
		for (BossDefinition boss : registry.all())
		{
			for (AllTimeSource source : boss.getAllTimeSources())
			{
				boolean match = AllTimeRecords.LOOT_TRACKER_GROUP.equals(group) ? source.getLootTrackerKey().equals(key)
					: key.equals(source.getKillCountKey());
				if (match && boss == s.selectedBoss)
				{
					s.viewDirty = true;
					pushState();
					return;
				}
			}
		}
		// Another boss's record: the Home page's totals take it in. A Loot Tracker record only counts when the game keeps
		// a kill count under its name, which it doesn't for the monsters killed between bosses
		if (!AllTimeRecords.LOOT_TRACKER_GROUP.equals(group) || hasKillCount(key))
		{
			s.viewDirty = true;
		}
	}

	private boolean hasKillCount(String lootTrackerKey)
	{
		for (String prefix : new String[]{"drops_NPC_", "drops_EVENT_"})
		{
			if (lootTrackerKey.startsWith(prefix))
			{
				return allTimeRecords.killCount(lootTrackerKey.substring(prefix.length()).toLowerCase(Locale.ROOT)) != null;
			}
		}
		return false;
	}

	/**
	 * @return whether a config change in this group can be one of the records the luck numbers read
	 */
	public static boolean isAllTimeRecordGroup(String group)
	{
		return AllTimeRecords.LOOT_TRACKER_GROUP.equals(group) || AllTimeRecords.KILL_COUNT_GROUP.equals(group);
	}

	// ---- Events ----

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		switch (event.getGameState())
		{
			case LOGGED_IN:
				// RuneLite's records are kept per RuneScape profile
				allTimeRecordsInvalid();
				s.untrackedWorld = RuneScapeProfileType.getCurrent(client) != RuneScapeProfileType.STANDARD
					|| client.getWorldType().contains(WorldType.TOURNAMENT_WORLD);
				ensureAccountLoaded();
				pushState();
				break;
			case LOGIN_SCREEN:
			case HOPPING:
				if (s.inArea)
				{
					suspendTrip(System.currentTimeMillis());
				}
				resetSession();
				// Unclaimed raid rewards are lost on logout
				raids.loggedOut();
				pushState();
				break;
			default:
				break;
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

		int tick = client.getTickCount();
		long now = System.currentTimeMillis();
		readScoreboard();

		// The player's name isn't available yet when the history loads at login
		String name = player.getName();
		if (s.history != null && name != null && !name.equals(s.history.getLastDisplayName()))
		{
			s.history.setLastDisplayName(name);
			s.viewDirty = true;
			keeper.requestSave();
		}

		if (!runeIdsLoaded)
		{
			loadRuneIds();
		}

		supplies.pricesTick();

		// Attacks from the previous tick are complete, including gear switched in that tick
		chargeCounter.process(tick - 1, (type, used) -> supplies.chargesUsed(type, used, tick), this::weaponHit);

		// Changes are attributed to where the player was before any region change this tick
		Map<Integer, Long> delta = ledger.poll();
		if (!delta.isEmpty())
		{
			supplies.processDelta(delta, tick, now);
		}
		loot.applyLootFallback(tick);
		polishTracker.tick(tick);
		attemptCost.tick(s.currentTrip, tick);
		recapTick();
		if (s.deathEndsTripAt != null)
		{
			// The tick you died in has been counted: the trip ends where you stand
			endTripAtDeath(tick, s.deathEndsTripAt);
		}

		WorldPoint at = WorldPoint.fromLocalInstance(client, player.getLocalLocation());
		int region = at.getRegionID();
		BossDefinition regionBoss = s.untrackedWorld ? null : registry.forRegion(region);
		if (regionBoss != null && !regionBoss.isInsideArea(at.getX(), at.getY(), at.getPlane()))
		{
			// The part of the region that isn't the trip area (Nex's bank lobby)
			regionBoss = null;
		}
		if (regionBoss != null && regionBoss.isInstanceRequired(region) && !client.getTopLevelWorldView().isInstance())
		{
			// The same template region outside the instance (Varlamore's surface outside the Fortis Colosseum)
			regionBoss = null;
		}
		if (s.inArea && regionBoss == null
			&& s.areaBoss.isStillInside(client::getVarbitValue, region, client.getTopLevelWorldView().isInstance()))
		{
			// An unlisted room of a raid you're still in
			regionBoss = s.areaBoss;
		}
		if (regionBoss != null && !s.inArea && !regionBoss.isParticipant(client::getVarbitValue))
		{
			// Spectating a raid from inside its rooms (the Fractured Archive's Strategy board): not a trip
			regionBoss = null;
		}
		if (regionBoss != null && !s.inArea && regionBoss.isEntryEvidenceNeeded()
			&& !entryEvidence.has(regionBoss.getId(), tick))
		{
			// In the region, but nothing has shown it's this boss's (a regular Nightmare fight, if it shares the region
			// of Phosani's dream)
			regionBoss = null;
		}
		if (s.inArea && regionBoss != s.areaBoss)
		{
			Long leftAt = leaveDelay.outside(now, s.dead);
			if (leftAt != null)
			{
				// Left the area (or went straight into another boss's)
				s.inArea = false;
				s.areaBoss = null;
				entryEvidence.clear();
				leaveLair(region, tick, leftAt);
			}
		}
		else
		{
			leaveDelay.inside();
		}
		if (regionBoss != null && !s.inArea)
		{
			s.inArea = true;
			s.areaBoss = regionBoss;
			enterLair(regionBoss, now);
			onLairEntered.accept(regionBoss);
		}

		if (!s.inArea && s.currentTrip != null && s.suspendedAt != null)
		{
			if (s.suspendedOutside)
			{
				// The trip only waits while you stay just outside
				if (!s.tripBoss.getWaitingRegions().contains(region)
					|| now - s.suspendedAt > TimeUnit.MINUTES.toMillis(config.outsideGraceMinutes()))
				{
					endTrip(TripEndReason.WALKED_OUT, s.suspendedAt);
				}
			}
			else if (now - s.suspendedAt > TimeUnit.MINUTES.toMillis(config.logoutGraceMinutes()))
			{
				endTrip(TripEndReason.LOGOUT, s.suspendedAt);
			}
		}

		if (s.inArea && s.currentTrip != null && RaidSession.isRaid(s.tripBoss))
		{
			raids.tick(client::getVarbitValue);
		}
		if (s.inArea && s.currentTrip != null && s.tripBoss.isRunAtStake())
		{
			readRunStake();
		}
		if (s.inArea && s.currentTrip != null && s.tripBoss.isTeamCountedInArea() && loot.getFightStartedAt() != null)
		{
			teamPeak = Math.max(teamPeak, playersInArea(s.tripBoss));
		}

		// Raids don't pause while idle: the time between rooms is part of the raid
		if (s.inArea && s.currentTrip != null && s.suspendedAt == null && s.inLairPause == null && !RaidSession.isRaid(s.tripBoss)
			&& TripClock.idle(lastActivityAt, now, idlePauseMs()))
		{
			pauseInLair(TripSession.InLairPause.IDLE, lastActivityAt);
		}

		if (s.inArea && s.currentTrip != null && now - lastPeriodicSave > ACTIVE_SAVE_INTERVAL_MS)
		{
			lastPeriodicSave = now;
			keeper.requestSave();
		}

		prune(tick, now);
		if (homeCache != null && !homeReadable && prices.pricesLoaded())
		{
			// RuneLite's prices arrive a little after login: the Home page's boss kills and loot can be read now
			s.viewDirty = true;
		}
		// At most once a second: charges and supplies change on almost every tick in a fight
		if ((s.viewDirty || s.historyDirty) && now - lastPushAt >= PUSH_INTERVAL_MS)
		{
			pushState();
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		int containerId = event.getContainerId();
		if (containerId == InventoryID.INV || containerId == InventoryID.WORN)
		{
			ledger.markDirty();
		}
		if (containerId == InventoryID.WORN)
		{
			chargeCounter.gearChanged(client.getTickCount(), gear(event.getItemContainer()));
			supplies.wornChanged(event.getItemContainer());
		}
		else if (containerId == InventoryID.BANK)
		{
			supplies.bankOpened(client.getTickCount());
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (InventoryLedger.RUNE_POUCH_VARBITS.contains(event.getVarbitId())
			|| InventoryLedger.QUIVER_VARPS.contains(event.getVarpId()))
		{
			ledger.markDirty();
		}
		if (event.getVarpId() == VarPlayerID.SA_ENERGY)
		{
			chargeCounter.specialEnergy(client.getTickCount(), event.getValue());
		}
	}

	@Subscribe
	public void onAnimationChanged(AnimationChanged event)
	{
		Actor actor = event.getActor();
		if (actor == client.getLocalPlayer() && actor.getAnimation() != -1)
		{
			chargeCounter.animation(client.getTickCount(), actor.getAnimation());
		}
	}

	@Subscribe
	public void onGraphicChanged(GraphicChanged event)
	{
		Actor actor = event.getActor();
		if (actor != client.getLocalPlayer())
		{
			return;
		}

		Set<Integer> ids = new HashSet<>();
		for (ActorSpotAnim spotAnim : actor.getSpotAnims())
		{
			ids.add(spotAnim.getId());
		}
		chargeCounter.spotAnimsChanged(client.getTickCount(), ids);
	}

	@Subscribe
	public void onHitsplatApplied(HitsplatApplied event)
	{
		Hitsplat hitsplat = event.getHitsplat();
		if (event.getActor() == client.getLocalPlayer())
		{
			if (isRecapping())
			{
				deathRecorder.hit(hitsplat.getHitsplatType(), hitsplat.getAmount(), landingOnMe, facingNames());
				DeathRecap.HitKind kind = DeathRecorder.kind(hitsplat.getHitsplatType());
				if (kind != null && !kind.isOwnSource())
				{
					incoming.hitLanded();
				}
			}
			return;
		}
		if (hitsplat.isMine() && event.getActor() instanceof NPC)
		{
			chargeCounter.hitsplat(client.getTickCount(), hitsplat.getHitsplatType(), hitsplat.getAmount());
			if (s.inArea && s.currentTrip != null && s.suspendedAt == null)
			{
				long now = System.currentTimeMillis();
				lastActivityAt = now;
				boolean bossNpc = s.tripBoss.getBossNpcIds().contains(((NPC) event.getActor()).getId());
				boolean onBoss = bossNpc && hitsplat.getAmount() > 0;
				if (bossNpc && s.tripBoss.isFightStartOnFirstHit() && loot.getFightStartedAt() == null)
				{
					// Vardorvis: the game's fight clock runs from your first hitsplat on him, a miss included
					loot.fightStarts(now);
				}
				if (s.inLairPause == TripSession.InLairPause.IDLE
					|| (s.inLairPause == TripSession.InLairPause.MANUAL && config.autoResumeOnAttack() && onBoss))
				{
					resumeInLair(now);
				}
			}
		}
	}

	/**
	 * Your hits landed this tick with this weapon: counted on the trip, for telling setups apart later.
	 */
	private void weaponHit(int weaponItemId)
	{
		if (!s.inArea || s.currentTrip == null || s.suspendedAt != null)
		{
			return;
		}
		Map<Integer, Integer> hits = s.currentTrip.getWeaponHits();
		if (hits == null)
		{
			hits = new LinkedHashMap<>();
			s.currentTrip.setWeaponHits(hits);
		}
		hits.merge(weaponItemId, 1, Integer::sum);
	}

	private static ChargeCounter.Gear gear(ItemContainer worn)
	{
		if (worn == null)
		{
			return ChargeCounter.Gear.NONE;
		}
		return new ChargeCounter.Gear(
			SupplyRecorder.wornId(worn, EquipmentInventorySlot.WEAPON),
			SupplyRecorder.wornId(worn, EquipmentInventorySlot.SHIELD),
			SupplyRecorder.wornId(worn, EquipmentInventorySlot.AMULET),
			SupplyRecorder.wornId(worn, EquipmentInventorySlot.CAPE));
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		int tick = client.getTickCount();
		String option = event.getMenuOption();
		int itemId = event.getItemId();
		recentClicks.add(tick, option, itemId);
		polishTracker.menuClicked(option, itemId, tick);
		eggTracker.menuClicked(option, itemId, tick);

		NPC npc = event.getMenuEntry().getNpc();
		if (npc == null)
		{
			return;
		}

		if (s.inArea && s.currentTrip != null && s.tripBoss.getLootTriggerNpcs().contains(npc.getId()))
		{
			LootChoice choice = s.tripBoss.choiceForOption(option);
			if (choice == null && !s.tripBoss.getLootChoices().isEmpty())
			{
				return;
			}

			loot.corpseClicked(choice, tick);
		}
		else if (pendingDeath != null && deathBoss.getGraveHelperNpcs().contains(npc.getId()))
		{
			graveWindowEndTick = tick + GRAVE_MOVE_WINDOW_TICKS;
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		String message = event.getMessage();
		if (event.getType() == ChatMessageType.FRIENDSCHATNOTIFICATION)
		{
			// The Theatre of Blood sends its damage summaries this way, and the purple broadcast may be one of them
			// (unverified). Nothing else is read from them: another player's notification is never yours.
			raids.friendsChat(Text.removeTags(message));
			return;
		}
		if (event.getType() == ChatMessageType.MESBOX)
		{
			// Only read for the message on the way into an area whose region alone doesn't say whose it is
			entryMessage(Text.removeTags(message));
			return;
		}
		if (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM)
		{
			return;
		}

		long now = System.currentTimeMillis();
		int tick = client.getTickCount();

		if (ChatPatterns.isDeathMessage(message))
		{
			markDead(now, false);
			return;
		}
		if (ChatPatterns.isPetMessage(message))
		{
			// A raid's pet comes with its reward; any other right after the kill, the corpse or an egg
			if (!raids.petMessage(tick))
			{
				loot.petMessage(tick);
			}
			return;
		}
		if (event.getType() == ChatMessageType.SPAM && barrelDose(message, tick, now))
		{
			return;
		}
		if (ChatPatterns.isQuiverFilled(message))
		{
			supplies.quiverFilled(tick);
			return;
		}
		Boolean thrall = ChatPatterns.thrall(message);
		if (thrall != null)
		{
			// A thrall's hitsplats look like the player's own; blood fury counting leaves them out
			chargeCounter.thrallChanged(tick, thrall);
			return;
		}
		String text = Text.removeTags(message);
		if (raids.message(text, tick, now))
		{
			return;
		}
		if (pendingDeath != null && tick <= graveWindowEndTick)
		{
			// Some reclaim fees come out of the bank, so only the message shows them (Sister Senga)
			Long fee = deathBoss.reclaimFee(text);
			if (fee != null)
			{
				DeathRecord death = pendingDeathForChange();
				// What the game charged replaces an estimate made at death
				death.setReclaimFee(pendingFeeEstimated ? fee : death.getReclaimFee() + fee);
				pendingFeeEstimated = false;
				historyChanged();
				keeper.requestSave();
				return;
			}
		}
		if (s.inArea && s.currentTrip == null && s.areaBoss != null && s.history != null && s.areaBoss.isTripStartMessage(text))
		{
			// Still in the area after a claim or a death there (the Doom of Mokhaiotl's lobby): a new run begins,
			// with nothing left over from the last one's death (only entering or leaving the area clears it otherwise)
			s.dead = false;
			s.deathTick = -1;
			s.ignoreDeltasUntilTick = -1;
			s.inLairPause = null;
			lastActivityAt = now;
			loot.resetKillState();
			openTrip(s.areaBoss, now);
		}
		if (!s.inArea)
		{
			entryCost(text, now);
		}
		if (!s.inArea || s.currentTrip == null)
		{
			return;
		}

		Long fightDelay = s.tripBoss.fightStartDelayMs(text);
		if (fightDelay != null)
		{
			loot.fightStarts(now + fightDelay);
			return;
		}

		KillReport report = s.tripBoss.killReport(text);
		if (report != null)
		{
			Long fightStart = loot.getFightStartedAt();
			loot.recordKill(report.getKillCount(), report.getVariant(), tick, now);
			if (report.getDurationMs() != null)
			{
				loot.fightDuration(report.getDurationMs(), tick);
			}
			else if (fightStart != null)
			{
				// The message has no time of its own: the plugin's clock from the fight's start
				loot.fightDuration(Math.max(0, now - fightStart), tick);
			}
			return;
		}

		ChatPatterns.KillCount killCount = ChatPatterns.killCount(message);
		if (killCount != null && isKillName(s.tripBoss, killCount.getName()))
		{
			loot.recordKill(killCount.getCount(), variantForKillName(s.tripBoss, killCount.getName()), tick, now);
			if (s.tripBoss.isTeamCountedInArea() && loot.getLootKill() != null)
			{
				loot.getLootKill().setPartySize(Math.max(teamPeak, playersInArea(s.tripBoss)));
				teamPeak = 0;
			}
			return;
		}

		if (teamLootMessage(text, tick))
		{
			return;
		}

		Long duration = ChatPatterns.fightDurationMs(message);
		if (duration != null)
		{
			loot.fightDuration(duration, tick);
			return;
		}

	}

	@Subscribe
	public void onLootReceived(LootReceived event)
	{
		if (raids.loot(event, client.getTickCount(), System.currentTimeMillis()))
		{
			return;
		}
		boolean bossLoot = s.inArea && s.currentTrip != null
			&& s.tripBoss.isLootEvent(event.getName(), event.getType(), bossName(s.tripBoss));
		if (!bossLoot)
		{
			if (event.getType() == LootRecordType.EVENT)
			{
				polishTracker.lootEvent(event, client.getTickCount());
			}
			return;
		}

		Map<Integer, Long> items = new HashMap<>();
		for (ItemStack stack : event.getItems())
		{
			items.merge(stack.getId(), (long) stack.getQuantity(), Long::sum);
		}
		loot.lootEvent(items);
		teamShareFromLoot();
		if (s.tripBoss.isRunAtStake())
		{
			// Claimed uniques are loot now, not lost
			RunUniques.claimed(s.currentTrip.getKills(), items, s.tripBoss::isUnique);
		}
		if (s.tripBoss.isLootEventEndsTrip())
		{
			// Claiming the rewards ends the run (the Doom of Mokhaiotl)
			endTrip(TripEndReason.COMPLETED, System.currentTimeMillis());
		}
	}

	@Subscribe
	public void onActorDeath(ActorDeath event)
	{
		Actor actor = event.getActor();
		if (actor == client.getLocalPlayer())
		{
			markDead(System.currentTimeMillis(), true);
		}
		else if (actor instanceof NPC && bossNpcIds.contains(((NPC) actor).getId()))
		{
			loot.bossDied(System.currentTimeMillis());
		}
	}

	/**
	 * The way into a boss's area took something (Nex's door: 35 Ancient essence, taken from outside the inventory, so
	 * only the message shows it): charged to that boss's next trip if it starts soon after.
	 */
	private void entryCost(String text, long now)
	{
		for (BossDefinition boss : registry.all())
		{
			EntryCost cost = boss.entryCost(text);
			if (cost != null)
			{
				pendingEntryCost = cost;
				pendingEntryCostBoss = boss;
				pendingEntryCostAt = now;
				return;
			}
		}
	}

	private void chargeEntryCost(BossDefinition boss, long now)
	{
		EntryCost cost = pendingEntryCost;
		boolean charged = cost != null && pendingEntryCostBoss == boss && now - pendingEntryCostAt <= ENTRY_COST_WINDOW_MS;
		pendingEntryCost = null;
		pendingEntryCostBoss = null;
		if (charged)
		{
			ItemEntries.merge(s.currentTrip.getSupplies(), new ItemEntry(cost.getItemId(), cost.getQuantity(),
				prices.price(cost.getItemId())));
		}
	}

	/**
	 * Players standing in the boss's trip area, you included: the team on a world where everyone there fights (Nex).
	 * Only counted, never named.
	 */
	private int playersInArea(BossDefinition boss)
	{
		int count = 0;
		for (Player p : client.getTopLevelWorldView().players())
		{
			if (p == null)
			{
				continue;
			}
			WorldPoint at = WorldPoint.fromLocalInstance(client, p.getLocalLocation());
			if (boss.getRegions().contains(at.getRegionID()) && boss.isInsideArea(at.getX(), at.getY(), at.getPlane()))
			{
				count++;
			}
		}
		return Math.max(1, count);
	}

	/**
	 * The team's whole loot pile and the fight's MVP, in the kill's own tick (Nex). The MVP's name is only compared with
	 * yours.
	 *
	 * @return whether the message was one of them
	 */
	private boolean teamLootMessage(String text, int tick)
	{
		Kill kill = loot.getLootKill();
		boolean thisKill = kill != null && tick - loot.getLastKillTick() <= TEAM_LOOT_TICKS;
		Map<String, Long> pile = s.tripBoss.teamLootPile(text);
		if (pile != null)
		{
			if (thisKill)
			{
				teamPile = pile;
				teamPileKill = kill;
				teamShareFromLoot();
			}
			return true;
		}
		Player player = client.getLocalPlayer();
		String yourName = player == null || player.getName() == null ? null : Text.sanitize(player.getName());
		Boolean mvp = s.tripBoss.youWereMvp(text, yourName);
		if (mvp != null)
		{
			if (thisKill)
			{
				kill.setMvp(mvp);
				s.viewDirty = true;
				keeper.requestSave();
			}
			return true;
		}
		return false;
	}

	/**
	 * Your share of the kill's pile, once both the pile and your drop are in (the drop's loot event comes after the
	 * pile's message in the same tick).
	 */
	private void teamShareFromLoot()
	{
		Kill kill = teamPileKill;
		if (kill == null || kill != loot.getLootKill() || kill.getLoot().isEmpty())
		{
			return;
		}
		Map<String, Long> yours = new HashMap<>();
		for (ItemEntry entry : kill.getLoot())
		{
			String name = prices.name(entry.getItemId());
			if (name != null)
			{
				yours.merge(name, entry.getQuantity(), Long::sum);
			}
		}
		Double share = TeamLootShare.share(teamPile, yours);
		if (share != null)
		{
			kill.setLootShare(share);
			s.viewDirty = true;
			keeper.requestSave();
		}
	}

	/**
	 * The message box on the way into a boss's area (the Pool of Nightmares'): the area that loads next is that boss's.
	 */
	private void entryMessage(String text)
	{
		if (s.inArea)
		{
			return;
		}
		for (BossDefinition boss : registry.all())
		{
			if (boss.isEntryEvidenceNeeded() && boss.isEntryMessage(text))
			{
				entryEvidence.seen(boss.getId(), client.getTickCount());
				return;
			}
		}
	}

	/**
	 * One of a boss's own NPCs standing in its region shows whose area it is (Phosani's Nightmare has its own NPC ids,
	 * so a regular Nightmare never counts).
	 */
	private void bossNpcSeen(BossDefinition boss, NPC npc)
	{
		if (boss != null && !s.inArea && boss.isEntryEvidenceNeeded()
			&& boss.getRegions().contains(WorldPoint.fromLocalInstance(client, npc.getLocalLocation()).getRegionID()))
		{
			entryEvidence.seen(boss.getId(), client.getTickCount());
		}
	}

	/**
	 * Deleted trips take their death recaps (and replays) with them.
	 */
	private void forgetRecaps(Predicate<DeathRecap> gone)
	{
		List<Long> deaths = new ArrayList<>();
		for (DeathRecap recap : recaps)
		{
			if (gone.test(recap))
			{
				deaths.add(recap.getDiedAt());
			}
		}
		if (deaths.isEmpty())
		{
			return;
		}
		recaps.removeIf(gone);
		deaths.forEach(replays::remove);
		viewBuilder.setRecaps(recaps, replays);
		recapStore.delete(s.accountHash, deaths);
	}

	/**
	 * Whether the ticks of this trip are being kept for a death recap.
	 */
	private boolean isRecapping()
	{
		return BossTripTrackerConfig.DEATH_RECAP_ON && s.inArea && s.currentTrip != null && config.deathRecap();
	}

	/**
	 * The end of a tick, for the death recap: your hitpoints and prayer, and whose projectiles land on you next tick.
	 */
	private void recapTick()
	{
		if (replayDiedAt != 0)
		{
			// The frame asked for in the tick of the death has been drawn by now
			saveReplay();
		}
		if (!isRecapping())
		{
			if (!deathRecorder.isEmpty())
			{
				deathRecorder.clear();
			}
			forgetAttackers();
			recapTrip = null;
			stopReplay();
			return;
		}
		deathRecorder.tick(client.getBoostedSkillLevel(Skill.HITPOINTS), client.getBoostedSkillLevel(Skill.PRAYER),
			activePrayers());
		if (config.deathReplay() && s.tripBoss.isFoughtAlone())
		{
			replayRunning = true;
			List<Rectangle> hidden = config.deathReplayHideChat() ? chatAreas() : Collections.emptyList();
			// No picture with another player in view, or with chat that can't be found to black it out
			if (hidden != null && !isAnyoneElseInView())
			{
				deathReplay.capture(client.getRealDimensions(), hidden);
			}
		}
		else
		{
			stopReplay();
		}
		if (recapTrip != null)
		{
			finishRecap();
		}

		List<Projectile> flying = null;
		Player me = client.getLocalPlayer();
		for (Projectile projectile : client.getProjectiles())
		{
			if (projectile.getTargetActor() == me && projectile.getSourceActor() instanceof NPC)
			{
				if (flying == null)
				{
					flying = new ArrayList<>();
				}
				flying.add(projectile);
			}
		}
		if (flying == null)
		{
			incoming.clear();
			landingOnMe = Collections.emptyList();
			return;
		}
		int cycle = client.getGameCycle();
		List<String> landing = new ArrayList<>();
		for (Projectile projectile : incoming.endOfTick(flying, p -> p.getEndCycle() - cycle))
		{
			landing.add(npcName((NPC) projectile.getSourceActor()));
		}
		landingOnMe = landing;
	}

	private void forgetAttackers()
	{
		facingMe = Collections.emptyList();
		facingTick = -1;
		incoming.clear();
		landingOnMe = Collections.emptyList();
	}

	private void stopReplay()
	{
		if (replayRunning)
		{
			replayRunning = false;
			deathReplay.clear();
		}
	}

	/**
	 * Where other people's names and messages are drawn besides the chatbox, when open: split private chat and the
	 * friends, ignore, chat-channel and clan side panels.
	 */
	private static final int[] NAME_AREAS = {
		InterfaceID.PmChat.CONTAINER,
		InterfaceID.Friends.UNIVERSE,
		InterfaceID.Ignore.UNIVERSE,
		InterfaceID.SideChannels.UNIVERSE,
		InterfaceID.ChatchannelCurrent.UNIVERSE,
		InterfaceID.ClansSidepanel.UNIVERSE,
		InterfaceID.ClansGuestSidepanel.UNIVERSE,
	};

	/**
	 * Where chat and names are drawn, which a replay blacks out.
	 *
	 * @return the areas, or null when the chatbox can't be found (so there is nothing to black it out by)
	 */
	private List<Rectangle> chatAreas()
	{
		Widget chatbox = client.getWidget(InterfaceID.Chatbox.UNIVERSE);
		if (chatbox == null)
		{
			return null;
		}
		List<Rectangle> areas = new ArrayList<>();
		// Covered even when the game says it is hidden
		areas.add(chatbox.getBounds());
		for (int component : NAME_AREAS)
		{
			Widget widget = client.getWidget(component);
			if (widget != null && !widget.isHidden())
			{
				areas.add(widget.getBounds());
			}
		}
		return areas;
	}

	/**
	 * A solo boss's area isn't always your own (the Doom's lobby, Vardorvis, Vorkath): a replay never pictures
	 * another player.
	 */
	private boolean isAnyoneElseInView()
	{
		Player me = client.getLocalPlayer();
		for (Player player : client.getTopLevelWorldView().players())
		{
			if (player != me)
			{
				return true;
			}
		}
		return false;
	}

	/**
	 * Writes the frames kept as the replay of a death, then tells the panel where it is.
	 */
	private void saveReplay()
	{
		long diedAt = replayDiedAt;
		long hash = s.accountHash;
		replayDiedAt = 0;
		replayRunning = false;
		deathReplay.finish(() -> recapStore.replayFile(hash, diedAt), path -> clientThread.invokeLater(() ->
		{
			if (hash != s.accountHash)
			{
				// Another account by now: the file is found when this one's recaps are next loaded
				return;
			}
			if (recaps.stream().anyMatch(recap -> recap.getDiedAt() == diedAt))
			{
				replays.put(diedAt, path);
				viewBuilder.setRecaps(recaps, replays);
				s.historyDirty = true;
			}
			else
			{
				// The trip was deleted while the replay was being written: it goes too
				recapStore.delete(hash, Collections.singletonList(diedAt));
			}
		}));
	}

	private List<String> activePrayers()
	{
		List<String> on = null;
		for (Prayer prayer : Prayer.values())
		{
			if (client.isPrayerActive(prayer))
			{
				if (on == null)
				{
					on = new ArrayList<>();
				}
				on.add(prayer.name());
			}
		}
		return on;
	}

	/**
	 * The NPCs attacking or otherwise facing you now, your own pet and other followers left out. Only read in a tick
	 * in which you are hit, and once in that tick.
	 */
	private List<String> facingNames()
	{
		int tick = client.getTickCount();
		if (facingTick == tick)
		{
			return facingMe;
		}
		facingTick = tick;
		List<String> names = null;
		Player me = client.getLocalPlayer();
		NPC follower = client.getFollower();
		for (NPC npc : client.getTopLevelWorldView().npcs())
		{
			if (npc.getInteracting() != me || npc == follower)
			{
				continue;
			}
			NPCComposition composition = npc.getComposition();
			if (composition != null && composition.isFollower())
			{
				continue;
			}
			if (names == null)
			{
				names = new ArrayList<>();
			}
			names.add(npcName(npc));
		}
		facingMe = names == null ? Collections.emptyList() : names;
		return facingMe;
	}

	private static String npcName(NPC npc)
	{
		String name = npc.getName();
		return name == null ? null : Text.removeTags(name);
	}

	/**
	 * You died on a trip: its last ticks become a recap, at the end of the tick when the death is happening now.
	 */
	private void recapDeath(Trip trip, BossDefinition boss, long diedAt, boolean atTickEnd)
	{
		if (!BossTripTrackerConfig.DEATH_RECAP_ON || !config.deathRecap() || deathRecorder.isEmpty())
		{
			return;
		}
		recapTrip = trip;
		recapBoss = boss;
		recapDiedAt = diedAt;
		if (!atTickEnd)
		{
			// The death message, ticks after the death itself: the tick it comes in isn't over, and isn't needed
			finishRecap();
		}
	}

	private void finishRecap()
	{
		DeathRecap recap = deathRecorder.build(recapBoss.getId(), recapTrip.getId(), recapDiedAt,
			client.getRealSkillLevel(Skill.HITPOINTS), client.getRealSkillLevel(Skill.PRAYER));
		recapTrip = null;
		recapBoss = null;
		if (recap == null)
		{
			return;
		}
		recaps.add(recap);
		while (recaps.size() > DeathRecapStore.KEEP)
		{
			replays.remove(recaps.remove(0).getDiedAt());
		}
		if (replayRunning)
		{
			replayDiedAt = recap.getDiedAt();
		}
		viewBuilder.setRecaps(recaps, replays);
		recapStore.save(s.accountHash, recap);
		s.historyDirty = true;
		s.viewDirty = true;
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		BossDefinition boss = registry.forBossNpc(event.getNpc().getId());
		bossNpcSeen(boss, event.getNpc());
		if (boss != null && boss.isFightStartOnSpawn())
		{
			loot.fightStarts(System.currentTimeMillis() + boss.fightStartAfterSpawnMs());
			if (boss.isTeamCountedInArea())
			{
				// A new fight's team
				teamPeak = 0;
			}
		}
	}

	/**
	 * A boss that appears by turning from something else (the Whisperer from the Odd Figure) starts its fight the same
	 * way; a change between two of its own forms doesn't.
	 */
	@Subscribe
	public void onNpcChanged(NpcChanged event)
	{
		BossDefinition boss = registry.forBossNpc(event.getNpc().getId());
		bossNpcSeen(boss, event.getNpc());
		if (boss != null && boss.isFightStartOnSpawn() && event.getOld() != null
			&& !boss.getBossNpcIds().contains(event.getOld().getId()))
		{
			loot.fightStarts(System.currentTimeMillis() + boss.fightStartAfterSpawnMs());
		}
	}

	@Subscribe
	public void onItemSpawned(ItemSpawned event)
	{
		TileItem item = event.getItem();
		if (!s.inArea || s.currentTrip == null || item.getOwnership() != TileItem.OWNERSHIP_SELF)
		{
			return;
		}

		int tick = client.getTickCount();
		boolean ownDrop = recentClicks.has(OPTION_DROP, item.getId(), tick)
			|| s.tripBoss.getRecoverableItems().contains(item.getId());
		// Fired and landed: costed when fired, so picking it up makes up for it. In a raid, anything picked up
		// already does (FreeSupplies)
		boolean ownAmmo = supplies.isWornAmmo(item.getId()) && !s.tripBoss.isAcquiredInsideFree();
		loot.itemSpawned(item.getId(), item.getQuantity(), event.getTile().getWorldLocation(), ownDrop, ownAmmo, tick);
	}

	@Subscribe
	public void onItemDespawned(ItemDespawned event)
	{
		TileItem item = event.getItem();
		loot.itemDespawned(item.getId(), item.getQuantity(), event.getTile().getWorldLocation(), client.getTickCount());
	}

	// ---- Trip lifecycle ----

	private void enterLair(BossDefinition boss, long now)
	{
		// Entering a boss's area shows that boss
		if (boss != s.selectedBoss)
		{
			s.selectedBoss = boss;
			s.selectedVariant = null;
			s.selectedTag = null;
			config.setSelectedBoss(boss.getId());
			historyChanged();
		}

		if (s.history == null)
		{
			// Picked up in onHistoryLoaded
			return;
		}

		s.dead = false;
		s.deathTick = -1;
		s.deathEndsTripAt = null;
		s.ignoreDeltasUntilTick = -1;
		pendingDeath = null;
		graveWindowEndTick = -1;
		s.inLairPause = null;
		lastActivityAt = now;
		loot.resetKillState();
		openTrip(boss, now);
	}

	/**
	 * Continues the trip left open for this boss within its grace period, or starts a new one.
	 */
	private void openTrip(BossDefinition boss, long now)
	{
		if (s.currentTrip != null && (s.tripBoss != boss || (s.suspendedAt != null && (RaidSession.isRaid(boss) || now - s.suspendedAt > TimeUnit.MINUTES.toMillis(
			s.suspendedOutside ? config.outsideGraceMinutes() : config.logoutGraceMinutes())))
			|| TripRules.runLostOnLogout(boss, s.currentTrip, s.suspendedAt != null && !s.suspendedOutside)))
		{
			// Past the grace period, a different boss's trip left open, a raid left open by a client exit (you can't
			// rejoin a raid), or a run that a logout lost (the Fortis Colosseum)
			endTrip(s.suspendedOutside ? TripEndReason.WALKED_OUT : TripEndReason.LOGOUT,
				s.suspendedAt != null ? s.suspendedAt : now);
		}
		List<Trip> trips = s.history.boss(boss.getId()).getTrips();
		boolean newTrip = false;

		if (s.currentTrip != null)
		{
			// Back from just outside the lair, or from logging out, within the grace period
			s.suspendedAt = null;
			s.suspendedOutside = false;
		}
		else
		{
			s.currentTrip = new Trip();
			s.currentTrip.setId(UUID.randomUUID().toString());
			s.currentTrip.setStartedAt(now);
			trips.add(s.currentTrip);
			newTrip = true;
		}
		s.tripBoss = boss;
		s.lastEndedTrip = null;
		s.lastEndedBoss = null;
		if (RaidSession.isRaid(boss))
		{
			raids.entered(client.getTickCount());
		}
		TripClock.start(s.currentTrip, now);
		s.currentTrip.setLastActiveAt(now);
		lastPeriodicSave = now;

		supplies.entered(now);
		if (newTrip)
		{
			supplies.carriedIn(ledger.current());
			chargeEntryCost(boss, now);
		}

		historyChanged();
		keeper.requestSave();
	}

	private void leaveLair(int region, int tick, long now)
	{
		loot.fightEnded();
		TripEndReason reason = s.dead ? TripEndReason.DEATH
			: s.tripBoss != null && s.tripBoss.getWaitingRegions().contains(region) ? TripEndReason.WALKED_OUT
			: TripEndReason.TELEPORT;
		if (s.dead)
		{
			s.dead = false;
			s.deathTick = -1;
			s.deathEndsTripAt = null;
			s.ignoreDeltasUntilTick = tick + POST_DEATH_IGNORE_TICKS;
		}

		if (s.currentTrip == null)
		{
			return;
		}

		if (RaidSession.isRaid(s.tripBoss))
		{
			reason = raids.left(reason, loot.getLootKill(), now);
		}

		// The instance is gone either way, so anything left on the floor is lost
		supplies.finalizeDrops();
		commitSegment(now);
		s.inLairPause = null;
		if (reason == TripEndReason.WALKED_OUT && config.outsideGraceMinutes() > 0)
		{
			// AFK just outside: the trip stays open, paused, until you go back in or the grace period ends
			s.suspendedAt = now;
			s.suspendedOutside = true;
			loot.resetKillState();
			s.viewDirty = true;
			keeper.requestSave();
			return;
		}
		endTrip(reason, now);
	}

	private void suspendTrip(long now)
	{
		if (s.deathEndsTripAt != null)
		{
			// Logged out in the tick of a death that ends the trip on the spot
			endTripAtDeath(client.getTickCount(), s.deathEndsTripAt);
		}
		loot.fightEnded();
		s.inArea = false;
		s.areaBoss = null;
		if (s.currentTrip == null)
		{
			return;
		}

		supplies.finalizeDrops();
		commitSegment(now);
		s.inLairPause = null;
		if (RaidSession.isRaid(s.tripBoss))
		{
			// Logging out leaves the raid
			endTrip(TripEndReason.LOGOUT, now);
			keeper.saveNow();
			return;
		}
		s.suspendedAt = now;
		s.suspendedOutside = false;
		loot.resetKillState();
		s.viewDirty = true;
		keeper.saveNow();
	}

	private void endTrip(TripEndReason reason, long at)
	{
		// A trip that ends where you stand (a death or a claim at the Doom of Mokhaiotl or the Fortis Colosseum) still
		// has its drops to settle: the instance's floor is lost all the same. Already done when leaving the area
		supplies.finalizeDrops();
		// ... and its clock running
		TripClock.stop(s.currentTrip, goal(), at);
		attemptCost.finish(s.currentTrip);
		s.inLairPause = null;
		s.suspendedOutside = false;
		s.currentTrip.setEndedAt(at);
		s.currentTrip.setEndReason(reason);
		s.currentTrip.setLastActiveAt(at);
		// Without prices, supplies can't be valued against the threshold yet
		if (TripMath.isEmpty(s.currentTrip) && (prices.pricesLoaded() || s.currentTrip.getSupplies().isEmpty()))
		{
			// Nothing happened (e.g. walked in and straight back out): don't keep it
			s.history.boss(s.tripBoss.getId()).getTrips().remove(s.currentTrip);
			s.lastEndedTrip = null;
			s.lastEndedBoss = null;
		}
		else
		{
			s.lastEndedTrip = s.currentTrip;
			s.lastEndedBoss = s.tripBoss;
			int team = Splits.teamSize(s.currentTrip);
			if (config.splitByDefault() && s.currentTrip.getSplitSize() == null && team > 1)
			{
				s.currentTrip.setSplitSize(Math.min(team, Splits.MAX_SIZE));
			}
			// Finished: it's never changed in place again, and goes into its month's file
			keeper.monthChanged(s.tripBoss.getId(), s.currentTrip);
		}
		s.currentTrip = null;
		s.tripBoss = null;
		s.suspendedAt = null;
		loot.resetKillState();
		historyChanged();
		keeper.requestSave();
	}

	private void commitSegment(long now)
	{
		TripClock.stop(s.currentTrip, goal(), now);
		s.currentTrip.setLastActiveAt(now);
	}

	/**
	 * The raid ended with the whole team dead (the Fractured Archive's "You failed to survive"): your items go to a
	 * gravestone outside in the same tick, so container changes from here until shortly after you're out are the
	 * wipe, never supplies. The deaths themselves were recorded as they happened.
	 */
	private void wipedInRaid()
	{
		if (!s.inArea || s.dead)
		{
			return;
		}
		s.dead = true;
		s.deathTick = -1;
		loot.fightEnded();
		s.ignoreDeltasUntilTick = Integer.MAX_VALUE;
	}

	/**
	 * The wipe's reclaim fee is paid at the gravestone outside the raid (the Fractured Archive: "Check" on the grave,
	 * then the bank payment message), after the trip has ended: watch for it on this death, as after dying at the
	 * Nightmare.
	 */
	private void expectReclaimFee(DeathRecord death)
	{
		deathBoss = s.tripBoss;
		pendingFeeEstimated = false;
		pendingDeath = death;
		pendingDeathTrip = s.currentTrip;
		pendingDeathIndex = s.currentTrip.getDeaths().indexOf(death);
	}

	/**
	 * @param diedNow the death itself (the ActorDeath event), ticks before the respawn, rather than a message that
	 *                comes with the respawn: only then is the rest of this tick still counted
	 */
	private void markDead(long now, boolean diedNow)
	{
		if (s.dead || !s.inArea)
		{
			return;
		}
		if (!s.areaBoss.isDeathEndsTrip())
		{
			// You keep your items and carry on (a Theatre of Blood room); only a wipe costs anything
			if (s.currentTrip != null && raids.died(client.getTickCount()))
			{
				DeathRecord death = new DeathRecord();
				death.setAt(now);
				s.currentTrip.getDeaths().add(death);
				recapDeath(s.currentTrip, s.tripBoss, now, diedNow);
				s.viewDirty = true;
				keeper.requestSave();
			}
			return;
		}
		if (!DeathRules.isNewDeath(s.currentTrip != null, s.areaBoss.isDeathRespawnInside()))
		{
			// The death message after the ActorDeath event, for a death that already ended the trip. It comes with the
			// respawn, when everything carried leaves for the grave: never use, whatever was clicked just before
			s.ignoreDeltasUntilTick = Math.max(s.ignoreDeltasUntilTick, client.getTickCount() + POST_DEATH_IGNORE_TICKS);
			return;
		}
		int tick = client.getTickCount();
		s.dead = true;
		s.deathTick = diedNow ? tick : -1;
		loot.fightEnded();
		s.ignoreDeltasUntilTick = Integer.MAX_VALUE;
		if (s.currentTrip != null)
		{
			deathBoss = s.tripBoss;
			DeathRecord death = new DeathRecord();
			death.setAt(now);
			pendingFeeEstimated = s.tripBoss.isGravestoneFeeEstimated();
			if (pendingFeeEstimated)
			{
				// The items are still in the containers at the death message; they go in the respawn tick
				death.setReclaimFee(estimateGravestoneFee());
			}
			else if (s.tripBoss.getDeathFee() > 0)
			{
				death.setReclaimFee(s.tripBoss.getDeathFee());
				pendingFeeEstimated = true;
			}
			s.currentTrip.getDeaths().add(death);
			recapDeath(s.currentTrip, s.tripBoss, now, diedNow);
			pendingDeath = death;
			pendingDeathTrip = s.currentTrip;
			pendingDeathIndex = s.currentTrip.getDeaths().size() - 1;
			if (s.tripBoss.isDeathRespawnInside())
			{
				// You respawn inside the area (the Doom of Mokhaiotl's lobby), so leaving won't end the trip: it ends
				// here, and the items vanishing and coming back from the grave are outside any trip
				if (diedNow)
				{
					// At the end of this tick, so that what was eaten or used in it is still on the trip
					s.deathEndsTripAt = now;
					s.viewDirty = true;
					keeper.requestSave();
					return;
				}
				endTripAtDeath(tick, now);
				return;
			}
			s.viewDirty = true;
			keeper.requestSave();
		}
	}

	private void endTripAtDeath(int tick, long diedAt)
	{
		s.deathEndsTripAt = null;
		s.dead = false;
		s.deathTick = -1;
		s.ignoreDeltasUntilTick = tick + POST_DEATH_IGNORE_TICKS;
		if (s.currentTrip != null)
		{
			endTrip(TripEndReason.DEATH, diedAt);
		}
	}

	// ---- Kills and loot ----

	private void loadRuneIds()
	{
		EnumComposition runeEnum = client.getEnum(EnumID.RUNEPOUCH_RUNE);
		if (runeEnum == null)
		{
			return;
		}
		Set<Integer> ids = new HashSet<>();
		for (int id : runeEnum.getIntVals())
		{
			if (id > 0)
			{
				ids.add(id);
			}
		}
		viewBuilder.setRuneIds(ids);
		runeIdsLoaded = true;
		s.viewDirty = true;
	}

	// ---- Alerts ----

	private void alertForDrop(BossDefinition boss, int itemId, long quantity)
	{
		if (boss.isUnique(itemId))
		{
			onNotableDrop.accept(boss);
			if (config.alertUniques())
			{
				alerter.accept(boss.getDisplayName() + " unique: " + prices.name(itemId) + "!");
			}
			return;
		}
		if (boss.getHighlightedItems().contains(itemId) || boss.isPendingDrop(itemId))
		{
			return;
		}

		long value = quantity * prices.price(itemId);
		if (config.alertValue() > 0 && value >= config.alertValue())
		{
			alerter.accept(boss.getDisplayName() + " drop: " + (quantity > 1 ? QuantityFormatter.formatNumber(quantity) + " x " : "")
				+ prices.name(itemId) + " (" + QuantityFormatter.quantityToStackSize(value) + " gp)");
		}
	}

	private void alertPet(String message)
	{
		onNotableDrop.accept(s.tripBoss != null ? s.tripBoss : s.selectedBoss);
		if (config.alertPet())
		{
			alerter.accept(message);
		}
	}

	// ---- Inventory changes ----

	/**
	 * The gravestone's fee for everything in the inventory and worn right now, less the items kept on death.
	 */
	private long estimateGravestoneFee()
	{
		List<GravestoneFee.Stack> carried = new ArrayList<>();
		for (int containerId : new int[]{InventoryID.INV, InventoryID.WORN})
		{
			ItemContainer container = client.getItemContainer(containerId);
			if (container == null)
			{
				continue;
			}
			for (Item item : container.getItems())
			{
				if (item.getId() > 0 && item.getQuantity() > 0)
				{
					int id = prices.canonicalize(item.getId());
					long price = prices.isTradeable(id) ? prices.price(id) : 0;
					carried.add(new GravestoneFee.Stack(id, item.getQuantity(), price));
				}
			}
		}
		Player me = client.getLocalPlayer();
		boolean skulled = me != null && me.getSkullIcon() != SkullIcon.NONE;
		boolean protectItem = client.getVarbitValue(VarbitID.PRAYER_PROTECTITEM) == 1;
		boolean ironman = GravestoneFee.hasIronmanDiscount(client.getVarbitValue(VarbitID.IRONMAN));
		return GravestoneFee.estimate(carried, GravestoneFee.keptUnits(skulled, protectItem), ironman);
	}

	private void recordGraveMovePayment(Map<Integer, Long> removed, int tick)
	{
		if (pendingDeath == null || tick > graveWindowEndTick || s.inArea)
		{
			return;
		}

		for (int itemId : deathBoss.getGravePaymentItems())
		{
			Long quantity = removed.remove(itemId);
			if (quantity != null)
			{
				DeathRecord death = pendingDeathForChange();
				death.setGraveMoveCost(death.getGraveMoveCost() + quantity * prices.price(itemId));
				historyChanged();
				keeper.requestSave();
			}
		}
	}

	// ---- Helpers ----

	private void prune(int tick, long now)
	{
		recentClicks.prune(tick);
		loot.prune(tick);
		supplies.prune(now);
		if (pendingDeath != null && !s.inArea && graveWindowEndTick >= 0 && tick > graveWindowEndTick)
		{
			graveWindowEndTick = -1;
		}
	}

	/**
	 * The boss's name as the game shows it in kill-count messages and Loot Tracker events.
	 */
	private String bossName(BossDefinition boss)
	{
		return bossNames.computeIfAbsent(boss.getId(), id -> client.getNpcDefinition(boss.getNameNpcId()).getName());
	}

	/**
	 * Whether a kill-count message's name is this boss's (one of its variants', or its NPC name).
	 */
	private boolean isKillName(BossDefinition boss, String name)
	{
		if (boss.getKillNames().isEmpty())
		{
			return name.equalsIgnoreCase(bossName(boss));
		}
		for (String killName : boss.getKillNames().keySet())
		{
			if (killName.equalsIgnoreCase(name))
			{
				return true;
			}
		}
		return false;
	}

	private static String variantForKillName(BossDefinition boss, String name)
	{
		for (Map.Entry<String, String> e : boss.getKillNames().entrySet())
		{
			if (e.getKey().equalsIgnoreCase(name))
			{
				return e.getValue();
			}
		}
		return null;
	}

	private BossHistory writableHistory(BossDefinition boss)
	{
		return s.writableHistory(boss);
	}

	// ---- Accounts and persistence ----

	private void ensureAccountLoaded()
	{
		long hash = client.getAccountHash();
		if (hash == -1 || hash == s.accountHash)
		{
			return;
		}

		if (s.history != null)
		{
			if (s.currentTrip != null)
			{
				endTrip(TripEndReason.LOGOUT, s.suspendedAt != null ? s.suspendedAt : System.currentTimeMillis());
			}
			keeper.saveNow();
		}

		resetSession();
		s.accountHash = hash;
		s.history = null;
		s.readOnly = false;
		s.corruptBackup = null;
		s.loading = true;
		s.currentTrip = null;
		s.tripBoss = null;
		s.suspendedAt = null;
		s.lastEndedTrip = null;
		s.lastEndedBoss = null;
		pendingDeath = null;
		pendingDeathTrip = null;
		keeper.clearPending();
		historyViews = Collections.emptyList();
		historyTags = Collections.emptyList();
		lastFinishedView = null;
		s.selectedTag = null;
		store.load(hash, result -> clientThread.invokeLater(() -> onHistoryLoaded(hash, result)));
		recaps = new ArrayList<>();
		replays.clear();
		viewBuilder.setRecaps(recaps, replays);
		// Paused: recaps already saved stay on disk, unread and unshown
		if (!BossTripTrackerConfig.DEATH_RECAP_ON)
		{
			return;
		}
		recapStore.load(hash, (loaded, loadedReplays) -> clientThread.invokeLater(() ->
		{
			if (hash == s.accountHash)
			{
				loadedReplays.forEach(replays::putIfAbsent);
				// A death since the load began is already in the list
				loaded.removeIf(recap -> recaps.stream().anyMatch(kept -> kept.getDiedAt() == recap.getDiedAt()));
				loaded.addAll(recaps);
				recaps = loaded;
				viewBuilder.setRecaps(recaps, replays);
				s.historyDirty = true;
			}
		}));
	}

	private void onHistoryLoaded(long hash, HistoryStore.LoadResult result)
	{
		if (hash != s.accountHash)
		{
			return;
		}

		s.history = result.getHistory();
		s.readOnly = result.isReadOnly();
		s.loading = false;
		supplies.historyLoaded();
		s.corruptBackup = result.getCorruptBackup();
		if (s.readOnly)
		{
			log.warn("Trip history is read-only (newer format or unreadable); changes will not be saved");
		}

		Player player = client.getLocalPlayer();
		if (player != null && player.getName() != null)
		{
			s.history.setLastDisplayName(player.getName());
		}
		if (!s.readOnly && result.getSourceVersion() < SupplyCorrections.SCYTHE_FIXED_IN_SCHEMA)
		{
			int fixed = SupplyCorrections.repriceScythe(s.history, prices.price(ItemID.BLOODRUNE));
			if (fixed > 0)
			{
				log.info("Repriced {} Scythe of Vitur charge lines (200 blood runes per 100 charges, not 300)", fixed);
				keeper.allMonthsChanged();
				keeper.saveNow();
			}
		}
		if (!s.readOnly && !result.getAddedFromOldFile().isEmpty())
		{
			log.info("Added {} trips from an older history file found beside the history folder",
				result.getAddedFromOldFile().size());
			if (result.getOldFileVersion() < SupplyCorrections.SCYTHE_FIXED_IN_SCHEMA)
			{
				// Those trips were saved with the old scythe recipe; the folder's own were corrected long ago
				long bloodRune = prices.price(ItemID.BLOODRUNE);
				s.history.getBosses().forEach((bossId, boss) ->
				{
					for (Trip trip : boss.getTrips())
					{
						if (result.getAddedFromOldFile().contains(trip.getId())
							&& SupplyCorrections.repriceScythe(trip, bloodRune) > 0 && !trip.isOpen())
						{
							keeper.monthChanged(bossId, trip);
						}
					}
				});
				keeper.saveNow();
			}
		}

		if (!s.readOnly)
		{
			// Trips saved as finished with their clock still running (ended in place, before endTrip stopped it): the
			// time from the segment's start to the trip's end is theirs
			boolean repaired = false;
			for (Map.Entry<String, BossHistory> e : s.history.getBosses().entrySet())
			{
				for (Trip trip : e.getValue().getTrips())
				{
					if (TripClock.closeFinished(trip, e.getValue().getGoal()))
					{
						keeper.monthChanged(e.getKey(), trip);
						repaired = true;
					}
				}
			}
			if (repaired)
			{
				log.info("Closed the clock of finished trips that were saved with it running");
				keeper.saveNow();
			}
		}

		// Trips left open by a client exit: close all but the most recent, which may resume within the grace period
		Trip open = null;
		BossDefinition openBoss = null;
		for (BossDefinition boss : registry.all())
		{
			for (Trip trip : s.history.boss(boss.getId()).getTrips())
			{
				if (!trip.isOpen())
				{
					continue;
				}
				if (trip.getSegmentStartedAt() != null)
				{
					long end = Math.max(trip.getSegmentStartedAt(), trip.getLastActiveAt());
					trip.setActiveMs(trip.getActiveMs() + end - trip.getSegmentStartedAt());
					trip.setSegmentStartedAt(null);
				}
				Trip older = trip;
				BossDefinition olderBoss = boss;
				if (open == null || trip.getLastActiveAt() >= open.getLastActiveAt())
				{
					older = open;
					olderBoss = openBoss;
					open = trip;
					openBoss = boss;
				}
				if (older != null)
				{
					older.setEndedAt(older.getLastActiveAt());
					older.setEndReason(TripEndReason.LOGOUT);
					keeper.monthChanged(olderBoss.getId(), older);
				}
			}
		}
		if (open != null)
		{
			s.currentTrip = open;
			s.tripBoss = openBoss;
			s.suspendedAt = open.getLastActiveAt();
		}

		if (!s.readOnly && result.getSourceVersion() < AccountHistory.CURRENT_SCHEMA_VERSION)
		{
			// Written in the new format straight away, so the next login doesn't migrate (and back up) again
			keeper.saveNow();
		}

		historyChanged();
		if (s.inArea)
		{
			enterLair(s.areaBoss, System.currentTimeMillis());
		}
		pushState();
	}

	/**
	 * The death waiting for its reclaim fee or grave move, in a trip that has usually ended.
	 */
	private DeathRecord pendingDeathForChange()
	{
		Trip trip = keeper.editable(pendingDeathTrip);
		if (trip == null || pendingDeathIndex >= trip.getDeaths().size())
		{
			// Its trip was deleted: nothing to record the cost on
			return new DeathRecord();
		}
		pendingDeathTrip = trip;
		pendingDeath = trip.getDeaths().get(pendingDeathIndex);
		return pendingDeath;
	}

	/**
	 * Settles what loot and costs are valued at from the setting and the kind of account, and tells the views.
	 * Today's prices are read again every ten minutes.
	 *
	 * @return the valuation, the same object for as long as its values hold
	 */
	private Valuation priceBasis()
	{
		PriceBasis basis = config.priceBasis();
		// The game's varbits can't be read before it has loaded them (the client throws when the plugin starts with the
		// client), and the account type only means something once logged in: until then the last one read is kept
		if (client.getGameState() == GameState.LOGGED_IN)
		{
			accountType = client.getVarbitValue(VarbitID.IRONMAN);
		}
		s.priceBasis = (basis == null ? PriceBasis.AUTOMATIC : basis).resolve(accountType);
		viewBuilder.setPriceBasis(s.priceBasis, s.priceBasis == PriceBasis.TODAY ? System.currentTimeMillis() / 600_000L : 0);
		s.valuation = viewBuilder.getValuation();
		return s.valuation;
	}

	private void historyChanged()
	{
		s.historyChanged();
	}

	private void pushState()
	{
		lastPushAt = System.currentTimeMillis();
		BossDefinition boss = s.selectedBoss;
		viewBuilder.setPastTeamSize(config.tobPastTeamSize());
		viewBuilder.setPastTeamSize(NexBoss.ID, config.nexPastTeamSize());
		viewBuilder.setTagFilter(s.selectedTag);
		Valuation valuation = priceBasis();
		if (valuation != shownValuation)
		{
			// Every card in History is valued again
			shownValuation = valuation;
			s.historyDirty = true;
		}
		BossHistory bossHistory = s.history == null ? null : s.history.boss(boss.getId());
		// The Trip tab only shows the live trip for its own boss; others keep tracking in the background
		boolean live = s.currentTrip != null && s.tripBoss == boss;

		if (s.historyDirty && bossHistory != null)
		{
			// Views only for the trips shown: a page at a time
			List<TripView> views = new ArrayList<>();
			int total = 0;
			Trip latestFinished = null;
			List<Trip> trips = bossHistory.getTrips();
			for (int i = trips.size() - 1; i >= 0; i--)
			{
				Trip trip = trips.get(i);
				if (!trip.isOpen() && VariantFilter.matches(trip, s.selectedVariant))
				{
					if (latestFinished == null)
					{
						latestFinished = trip;
					}
					if (TripTags.matches(boss, trip, s.selectedTag, viewBuilder.getSetups()) && total++ < historyLimit)
					{
						views.add(viewBuilder.trip(boss, trip));
					}
				}
			}
			historyViews = Collections.unmodifiableList(views);
			historyTotal = total;
			historyTags = TripTags.inUse(boss, trips, viewBuilder.getSetups());
			// The Trip tab shows the last trip whatever History is filtered by
			lastFinishedView = latestFinished == null ? null
				: !views.isEmpty() && views.get(0).getId().equals(latestFinished.getId()) ? views.get(0)
				: viewBuilder.trip(boss, latestFinished);
		}
		s.historyDirty = false;
		s.viewDirty = false;

		PanelState.Status status;
		TripView shown = null;
		if (s.history == null)
		{
			status = s.loading ? PanelState.Status.LOADING : PanelState.Status.LOGGED_OUT;
		}
		else if (live)
		{
			status = s.suspendedAt != null && !s.suspendedOutside ? PanelState.Status.PAUSED
				: s.suspendedAt != null || s.inLairPause != null ? PanelState.Status.AFK_PAUSED
				: PanelState.Status.IN_TRIP;
			shown = viewBuilder.trip(boss, s.currentTrip);
		}
		else
		{
			status = s.untrackedWorld ? PanelState.Status.UNTRACKED_WORLD : PanelState.Status.IDLE;
			shown = lastFinishedView;
		}

		List<BossOption> options = BossOptions.of(registry.all(), b -> s.currentTrip != null && s.tripBoss == b);

		long now = System.currentTimeMillis();
		boolean fighting = live && s.inArea && s.suspendedAt == null;
		LifetimeView lifetime = bossHistory == null ? null : viewBuilder.lifetime(boss, bossHistory, s.selectedVariant,
			allTime(boss), config.showCurrentValue() && valuation == Valuation.RECORDED, now, live ? s.currentTrip : null,
			s.historyVersion);
		PanelState state = PanelState.builder()
			.boss(boss)
			.bosses(options)
			.variant(s.selectedVariant)
			.tags(bossHistory == null ? Collections.emptyList() : historyTags)
			.tagFilter(s.selectedTag)
			.status(status)
			.currentTrip(shown)
			.history(historyViews)
			.historyTotal(historyTotal)
			.lifetime(lifetime)
			.profitGoal(profitGoal(boss, lifetime))
			.home(home(valuation))
			.valueNote(s.history == null ? null : s.priceBasis.note())
			.lootCaption(s.priceBasis.lootCaption())
			.uniqueNames(uniqueNames(boss))
			.goal(bossHistory == null ? null : viewBuilder.goal(bossHistory, live ? s.currentTrip : null, now, s.historyVersion))
			.pauseText(live ? pauseText() : null)
			.pausedInLair(live && s.inLairPause != null)
			.canPause(fighting)
			.readOnly(s.readOnly)
			.corruptBackup(s.corruptBackup)
			.unsaved(s.unsaved)
			.killStartedAt(fighting ? loot.getFightStartedAt() : null)
			.runStake(live ? runStake() : null)
			.playerName(s.history == null ? null : s.history.getLastDisplayName())
			.build();
		stateListener.accept(state);
	}

	/**
	 * A dose drunk from the chugging barrel: one drink message per potion it holds, in the "Drink" click's tick or the
	 * next. The same messages come from drinking a potion itself, whose dose the inventory already shows.
	 *
	 * @return whether the message was one
	 */
	private boolean barrelDose(String message, int tick, long now)
	{
		String name = ChuggingBarrel.drunk(Text.removeTags(message));
		if (name == null || !recentClicks.hasWithin("Drink", ChuggingBarrel.ITEM_ID, tick, ChuggingBarrel.MESSAGE_TICKS))
		{
			return false;
		}
		Integer potion = ChuggingBarrel.potion(name);
		if (potion == null)
		{
			log.debug("Unknown potion from the chugging barrel: {}", name);
			return true;
		}
		supplies.barrelDose(potion, tick, now);
		return true;
	}

	/**
	 * Reads what's at stake from the run's screen while it's open (the Fortis Colosseum's between-waves screen, the Doom
	 * of Mokhaiotl's end-of-level screen). Kept until the next reading or the end of the trip; never saved.
	 */
	private void readRunStake()
	{
		if (stakeTrip != s.currentTrip)
		{
			stakeTrip = s.currentTrip;
			stakeReading = null;
		}
		StakeReading reading = DoomOfMokhaiotlBoss.ID.equals(s.tripBoss.getId()) ? DoomScreen.read(client)
			: ColosseumScreen.read(client);
		if (reading != null && !reading.equals(stakeReading))
		{
			stakeReading = reading;
			s.viewDirty = true;
		}
		readRunUniques(reading);
	}

	/**
	 * Uniques the run's screen shows go on their wave's or level's kill until claimed; any left when the run ends were
	 * lost to a death, and luck counts them all (the drop was rolled).
	 */
	private void readRunUniques(StakeReading reading)
	{
		if (s.currentTrip == null || !s.tripBoss.isRunAtStake())
		{
			return;
		}
		List<Kill> kills = s.currentTrip.getKills();
		boolean changed;
		if (DoomOfMokhaiotlBoss.ID.equals(s.tripBoss.getId()))
		{
			Map<Integer, Integer> loot = DoomScreen.loot(client);
			changed = loot != null && RunUniques.cumulative(kills, RunUniques.uniques(loot, s.tripBoss::isUnique));
		}
		else
		{
			Map<Integer, Integer> loot = ColosseumScreen.lastWaveItems(client);
			changed = loot != null && reading != null && reading.getUnitsDone() > 0
				&& RunUniques.wave(kills, FortisColosseumBoss.variantFor(reading.getUnitsDone()),
				RunUniques.uniques(loot, s.tripBoss::isUnique));
		}
		if (changed)
		{
			log.debug("Run uniques on {}: {}", s.tripBoss.getId(), kills.stream().map(Kill::getLostUniques).collect(Collectors.toList()));
			s.viewDirty = true;
			keeper.requestSave();
		}
	}

	/**
	 * The open trip's run at stake, from the last screen read on it; null if none was read.
	 */
	private RunOutlook runStake()
	{
		if (s.currentTrip == null || stakeTrip != s.currentTrip || stakeReading == null || !s.tripBoss.isRunAtStake())
		{
			return null;
		}
		int done = stakeReading.getUnitsDone() >= 0 ? stakeReading.getUnitsDone() : s.currentTrip.getKills().size();
		BossHistory bossHistory = s.history == null ? null : s.history.getBosses().get(s.tripBoss.getId());
		return s.tripBoss.runOutlook(stakeReading.getAtStake(), done, stakeReading.getNextUnitValue(), prices::price,
			bossHistory == null ? Collections.emptyList() : bossHistory.getTrips());
	}

	/**
	 * All-time records from RuneLite's Loot Tracker and Chat Commands for the shown boss and variant.
	 */
	private AllTimeCounts allTime(BossDefinition boss)
	{
		BossHistory history = s.history == null ? null : s.history.getBosses().get(boss.getId());
		CollectionLogSnapshot log = history == null ? null : history.getCollectionLog();
		// A boss whose drops are on other bosses' pages too reads those pages as well
		boolean shared = s.selectedVariant == null && SharedLogDrops.hasShared(boss);
		boolean scoreboard = s.selectedVariant == null && boss.getScoreboardGroup() >= 0;
		String key = boss.getId() + "/" + s.selectedVariant + "/" + (log == null ? 0 : log.getReadAt())
			+ (shared ? "/" + sharedLogReadAt() : "")
			// Tracked kills since the scoreboard was read are added to it
			+ (scoreboard ? "/" + s.historyVersion + "/" + (log == null || log.getCounts() == null ? null : log.getCounts().get(ScoreboardCounts.READ_AT)) : "");
		if (!key.equals(allTimeCacheKey))
		{
			// The Collection Log page fills in what the Loot Tracker has lost (it forgets a boss a year after the last drop)
			AllTimeCounts record = AllTimeRecords.inUnits(allTimeRecords.read(boss.getAllTimeSources(), s.selectedVariant),
				boss.recordKillUnits());
			AllTimeCounts merged = CollectionLogMerge.merge(record, log, boss, s.selectedVariant);
			if (scoreboard)
			{
				merged = ScoreboardCounts.apply(merged, boss, log, trackedKills(history));
			}
			allTimeCache = shared ? SharedLogDrops.add(merged, sharedLogDrops(boss)) : merged;
			allTimeCacheKey = key;
		}
		return allTimeCache;
	}

	/**
	 * When the pages with drops shared between bosses were read, as one number that changes when any is read again.
	 */
	private long sharedLogReadAt()
	{
		long readAt = 0;
		for (BossDefinition other : registry.all())
		{
			BossHistory history = s.history == null || !SharedLogDrops.hasShared(other) ? null : s.history.getBosses().get(other.getId());
			if (history != null && history.getCollectionLog() != null)
			{
				readAt = 31 * readAt + history.getCollectionLog().getReadAt();
			}
		}
		return readAt;
	}

	/**
	 * The Collection Log drawing a page: when it's a tracked boss's, the page is kept as that boss's all-time count of
	 * uniques and kills.
	 */
	@Subscribe
	public void onScriptPostFired(ScriptPostFired event)
	{
		if (event.getScriptId() != ScriptID.COLLECTION_DRAW_LIST || s.history == null || s.readOnly)
		{
			return;
		}
		List<String> header = new ArrayList<>();
		Widget headerWidget = client.getWidget(InterfaceID.Collection.HEADER_TEXT);
		Widget[] texts = headerWidget != null ? headerWidget.getChildren() : null;
		if (texts != null)
		{
			for (Widget text : texts)
			{
				if (text != null)
				{
					header.add(text.getText());
				}
			}
		}
		List<CollectionLogPage.Slot> slots = new ArrayList<>();
		Widget itemsWidget = client.getWidget(InterfaceID.Collection.ITEMS_CONTENTS);
		Widget[] children = itemsWidget != null ? itemsWidget.getChildren() : null;
		if (children != null)
		{
			for (Widget slot : children)
			{
				if (slot != null && slot.getItemId() > 0)
				{
					slots.add(new CollectionLogPage.Slot(slot.getItemId(), slot.getItemQuantity(), slot.getOpacity() == 0));
				}
			}
		}
		CollectionLogPage page = CollectionLogPage.parse(header, slots);
		if (page == null)
		{
			return;
		}
		for (BossDefinition boss : registry.all())
		{
			if (boss.isCollectionLogPage(page.getName()))
			{
				CollectionLogSnapshot earlier = s.history.boss(boss.getId()).getCollectionLog();
				CollectionLogSnapshot snapshot = new CollectionLogSnapshot();
				snapshot.setReadAt(System.currentTimeMillis());
				snapshot.setMissing(new ArrayList<>(page.getMissing()));
				snapshot.setItems(new HashMap<>(page.getItems()));
				Map<String, Integer> counts = new LinkedHashMap<>(page.getCounts());
				// The lobby scoreboard's counts are saved with the page's
				counts.putAll(ScoreboardCounts.kept(boss, earlier == null ? null : earlier.getCounts()));
				snapshot.setCounts(counts);
				s.history.boss(boss.getId()).setCollectionLog(snapshot);
				log.debug("Collection Log page for {} read: {} items, {}", boss.getId(), page.getItems().size(), page.getCounts());
				allTimeRecordsInvalid();
				historyChanged();
				keeper.requestSave();
				return;
			}
		}
	}

	/**
	 * A boss's lobby scoreboard being opened: its personal counts are read each tick while it's open (the game's scripts
	 * fill them in after it loads) and saved with the boss's Collection Log page counts.
	 */
	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		for (BossDefinition boss : registry.all())
		{
			if (boss.getScoreboardGroup() == event.getGroupId())
			{
				scoreboardBoss = boss;
				return;
			}
		}
	}

	private void readScoreboard()
	{
		BossDefinition boss = scoreboardBoss;
		if (boss == null || s.history == null || s.readOnly)
		{
			return;
		}
		Map<String, Integer> read = new LinkedHashMap<>();
		for (Map.Entry<String, Integer> field : boss.getScoreboardCounts().entrySet())
		{
			Widget widget = client.getWidget(field.getValue());
			if (widget == null || widget.isHidden())
			{
				// Closed: stop reading
				scoreboardBoss = null;
				return;
			}
			Integer count = ScoreboardCounts.parse(widget.getText());
			if (count == null)
			{
				// Not filled in yet
				return;
			}
			read.put(field.getKey(), count);
		}
		CollectionLogSnapshot saved = s.history.boss(boss.getId()).getCollectionLog();
		if (saved != null && !ScoreboardCounts.changes(saved.getCounts(), read))
		{
			return;
		}
		CollectionLogSnapshot snapshot = saved == null ? new CollectionLogSnapshot() : saved.copy();
		snapshot.setCounts(ScoreboardCounts.withReading(snapshot.getCounts(), read, System.currentTimeMillis()));
		s.history.boss(boss.getId()).setCollectionLog(snapshot);
		log.debug("Scoreboard for {} read: {}", boss.getId(), read);
		allTimeRecordsInvalid();
		historyChanged();
		keeper.requestSave();
	}

	private static List<Kill> trackedKills(BossHistory history)
	{
		List<Kill> kills = new ArrayList<>();
		if (history != null)
		{
			for (Trip trip : history.getTrips())
			{
				kills.addAll(trip.getKills());
			}
		}
		return kills;
	}

	private void allTimeRecordsInvalid()
	{
		allTimeCacheKey = null;
		recordsVersion++;
	}

	/**
	 * The Home page: the account across every boss, from the finished trips as they are shown and RuneLite's records.
	 * Null while no history is loaded.
	 */
	private HomeView home(Valuation valuation)
	{
		if (s.history == null)
		{
			return null;
		}
		boolean readable = client.getGameState() == GameState.LOGGED_IN && prices.pricesLoaded();
		// The game's task and log slot counts can arrive after login, and change without a trip
		String key = s.historyVersion + "/" + recordsVersion + "/" + readable + "/" + LocalDate.now()
			+ (readable ? "/" + combatTasks() + "/" + client.getVarpValue(VarPlayerID.COLLECTION_COUNT) : "");
		if (homeCache == null || !key.equals(homeCacheKey) || homeValuation != valuation)
		{
			List<Wrapped.Source> sources = new ArrayList<>();
			for (BossDefinition boss : registry.all())
			{
				BossHistory bossHistory = s.history.getBosses().get(boss.getId());
				if (bossHistory == null)
				{
					continue;
				}
				List<Trip> shown = new ArrayList<>();
				for (Trip trip : bossHistory.getTrips())
				{
					if (!trip.isOpen())
					{
						shown.add(viewBuilder.shown(boss, trip));
					}
				}
				sources.add(new Wrapped.Source(boss, shown));
			}
			// This calendar year's Wrapped card says what RuneLite's records add to the year's tracked kills and loot
			Wrapped yearCard = readable ? wrappedIn(WrappedPeriod.year(LocalDate.now().getYear()), false) : null;
			Wrapped monthCard = readable ? wrappedIn(WrappedPeriod.monthFor(LocalDate.now()), false) : null;
			homeCache = HomeView.of(sources, readable ? allTimePvm(false) : null, yearCard, monthCard, ZoneId.systemDefault(),
				System.currentTimeMillis());
			homeCacheKey = key;
			homeValuation = valuation;
			homeReadable = readable;
		}
		return homeCache;
	}

	private String pauseText()
	{
		if (s.currentTrip == null)
		{
			return null;
		}
		if (s.suspendedAt != null)
		{
			return s.suspendedOutside ? "Trip paused (outside the " + s.tripBoss.getAreaNoun() + ")" : "Trip paused (logged out)";
		}
		if (s.inLairPause == TripSession.InLairPause.MANUAL)
		{
			return "Trip paused (AFK)";
		}
		if (s.inLairPause == TripSession.InLairPause.IDLE)
		{
			return "Trip paused (idle)";
		}
		return null;
	}

	/**
	 * Lets the egg and polish trackers reach the history and alerts.
	 */
	private class Host implements TrackerHost
	{
		@Override
		public BossHistory writableHistory(BossDefinition boss)
		{
			return TripTracker.this.writableHistory(boss);
		}

		@Override
		public void historyChanged()
		{
			TripTracker.this.historyChanged();
			keeper.requestSave();
		}

		@Override
		public Trip editable(Trip trip)
		{
			return keeper.editable(trip);
		}

		@Override
		public void alertPet(String message)
		{
			TripTracker.this.alertPet(message);
		}

		@Override
		public void alertForDrop(BossDefinition boss, int itemId, long quantity)
		{
			TripTracker.this.alertForDrop(boss, itemId, quantity);
		}
	}

	// ---- Small records ----

}
