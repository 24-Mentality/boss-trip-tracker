package com.bosstriptracker.boss;

import com.bosstriptracker.Texts;
import com.bosstriptracker.model.*;
import com.bosstriptracker.tracking.*;
import com.google.common.collect.*;
import java.util.*;
import java.util.function.*;
import java.util.stream.*;
import net.runelite.api.gameval.*;
import net.runelite.http.api.loottracker.*;

/**
 * Everything the tracker needs to know about one boss, from its {@link BossData} entry and its texts and regions in
 * text.properties. Defaults cover a boss without special features, so a new boss only overrides what is different.
 * Definitions are immutable and safe to read from any thread.
 */
public class BossDefinition
{
	/**
	 * The variant of a past unit of unknown number (a wave or a level) from the all-time records.
	 */
	public static final String PAST_RUN = "run";
	/**
	 * Gravestones of any design: "Check" on one, then Unlock, takes the fee from the bank.
	 */
	static final Set<Integer> GRAVESTONES = ImmutableSet.of(NpcID.GRAVESTONE_DEFAULT, NpcID.GRAVESTONE_ANGEL,
		NpcID.GRAVESTONE_DEFAULT_001, NpcID.GRAVESTONE_DEFAULT_002, NpcID.GRAVESTONE_DEFAULT_003,
		NpcID.GRAVESTONE_DEFAULT_004, NpcID.GRAVESTONE_DEFAULT_005, NpcID.GRAVESTONE_DEFAULT_006,
		NpcID.GRAVESTONE_DEFAULT_007, NpcID.GRAVESTONE_DEFAULT_008, NpcID.GRAVESTONE_DEFAULT_009,
		NpcID.GRAVESTONE_DEFAULT_010, NpcID.GRAVESTONE_DEFAULT_011, NpcID.GRAVESTONE_DEFAULT_012,
		NpcID.GRAVESTONE_DEFAULT_013, NpcID.GRAVESTONE_DEFAULT_014, NpcID.GRAVESTONE_DEFAULT_015,
		NpcID.GRAVESTONE_DEFAULT_016, NpcID.GRAVESTONE_DEFAULT_017, NpcID.GRAVESTONE_DEFAULT_018,
		NpcID.GRAVESTONE_DEFAULT_019, NpcID.GRAVESTONE_DEFAULT_020, NpcID.GRAVESTONE_DEFAULT_021,
		NpcID.GRAVESTONE_DEFAULT_022, NpcID.GRAVESTONE_DEFAULT_023, NpcID.GRAVESTONE_DEFAULT_024);
	/**
	 * A raid's team size at the start, as a CSV column.
	 */
	static final TripStat TEAM = new TripStat("Team", "Team size at the start.",
		trip -> Objects.toString(first(trip, Kill::getPartySize), ""));

	private final BossData data;
	private final Set<Integer> regions;
	private final Set<Integer> waitingRegions;
	private final Set<Integer> bossNpcIds;
	private final List<ExpectedDrop> uniques;
	private final Map<Integer, String> lootCategories;
	private final List<AllTimeSource> allTimeSources;
	private final TripStat profitCell;

	public BossDefinition(BossData data)
	{
		this.data = data;
		regions = regions("regions");
		waitingRegions = regions("waitingRegions");
		bossNpcIds = data.getBossNpcIds().isEmpty() ? ImmutableSet.of(data.getNameNpcId()) : data.getBossNpcIds();
		uniques = data.getDrops().stream().filter(drop -> drop.getKind() == DropKind.UNIQUE).collect(Collectors.toList());
		lootCategories = new HashMap<>(data.getLootCategories());
		data.getDrops().stream().filter(drop -> drop.getKind() != DropKind.TERTIARY)
			.forEach(drop -> lootCategories.putIfAbsent(drop.getItemId(), LootCategories.UNIQUES));
		allTimeSources = data.getAllTimeSources().isEmpty()
			? ImmutableList.of(new AllTimeSource("drops_NPC_" + getDisplayName(), getDisplayName().toLowerCase(Locale.ROOT), null))
			: data.getAllTimeSources();
		profitCell = data.getProfitCell() != null ? data.getProfitCell() : new TripStat("Uniques",
			text("profitHelp", "Uniques you received this trip."), trip -> String.valueOf(countUniques(trip)));
	}

	// ---- Identity ----

	/**
	 * Stable id used as the key in saved history. Never change it.
	 */
	public String getId()
	{
		return data.getId();
	}

	public String getDisplayName()
	{
		return data.getDisplayName();
	}

	/**
	 * Item whose icon represents the boss in the panel: its pet.
	 */
	public int getIconItemId()
	{
		return getPet().getItemId();
	}

	/**
	 * Built from game logs and the OSRS Wiki but not yet checked through a whole trip in game. The boss dropdown
	 * marks it "beta" and the panel says so while it's shown.
	 */
	public boolean isBeta()
	{
		return data.isBeta();
	}

	public List<BossVariant> getVariants()
	{
		return data.getVariants();
	}

	/**
	 * The variants with a chip under the boss dropdown: those whose kills are tracked. None when fewer than two are,
	 * since a lone chip would show the same as All.
	 */
	public List<BossVariant> getShownVariants()
	{
		List<BossVariant> shown = getVariants().stream().filter(BossVariant::isTracked).collect(Collectors.toList());
		return shown.size() < 2 ? Collections.emptyList() : shown;
	}

	// ---- Detection ----

	/**
	 * Template region ids (from WorldPoint.fromLocalInstance) where a trip is running: "&lt;id&gt;.regions" in
	 * text.properties.
	 */
	public Set<Integer> getRegions()
	{
		return regions;
	}

	/**
	 * Regions just outside where an open trip waits (paused) for a while before it ends: "&lt;id&gt;.waitingRegions".
	 */
	public Set<Integer> getWaitingRegions()
	{
		return waitingRegions;
	}

	public TripModel getTripModel()
	{
		return data.getTripModel();
	}

	/**
	 * Whether the boss is fought alone, with nobody else on screen: only then may a death replay be made (a
	 * picture of a team fight would show other players).
	 */
	public boolean isFoughtAlone()
	{
		return getTripModel() != TripModel.ONE_RAID;
	}

	public Set<Integer> getBossNpcIds()
	{
		return bossNpcIds;
	}

	/**
	 * NPC whose name is used in the kill-count message and by the Loot Tracker, unless {@link #getKillNames()} lists
	 * the names.
	 */
	public int getNameNpcId()
	{
		return data.getNameNpcId();
	}

	/**
	 * Names in the kill-count message ("Your &lt;name&gt; kill count is"), each to the variant its kills belong to
	 * (null for none). Empty means the name of {@link #getNameNpcId()}, with no variant.
	 */
	public Map<String, String> getKillNames()
	{
		return data.getKillNames();
	}

	/**
	 * The game's fight clock starts when the boss spawns (Maggot King). Otherwise see {@link #fightStartDelayMs}.
	 */
	public boolean isFightStartOnSpawn()
	{
		return true;
	}

	/**
	 * The game's fight clock starts at your first hitsplat on the boss, misses included (Vardorvis, who is already
	 * there when you walk in and respawns in place).
	 */
	public boolean isFightStartOnFirstHit()
	{
		return false;
	}

	/**
	 * @param text a game message without colour tags
	 * @return how long after this message the game's fight clock starts, or null if it doesn't start a fight
	 */
	public Long fightStartDelayMs(String text)
	{
		return null;
	}

	/**
	 * @param text a game message without colour tags, seen shortly after clicking a grave helper
	 * @return the fee paid to get items back after a death, or null if the message isn't a payment. By default the
	 * bank payment message ("Payment has been taken from your bank: 60,000 x Coins") at a boss with grave helpers.
	 */
	public Long reclaimFee(String text)
	{
		return getGraveHelperNpcs().isEmpty() ? null : ChatPatterns.bankPayment(text);
	}

	/**
	 * @param text a game message without colour tags
	 * @return a kill the boss reports in its own words (the Doom of Mokhaiotl's "Delve level: 3 duration: ..."), or
	 * null; bosses saying "Your &lt;boss&gt; kill count is" need nothing here
	 */
	public KillReport killReport(String text)
	{
		return null;
	}

	/**
	 * Whether being in one of {@link #getRegions()} isn't enough to start a trip: something must also show the area
	 * is this boss's, either {@link #isEntryMessage} or one of {@link #getBossNpcIds()} there (the Nightmare: the
	 * regular fight may share the region of Phosani's dream).
	 */
	public boolean isEntryEvidenceNeeded()
	{
		return false;
	}

	/**
	 * A message box shown on the way in, without tags. Only read for {@link #isEntryEvidenceNeeded()} bosses.
	 */
	public boolean isEntryMessage(String text)
	{
		return false;
	}

	/**
	 * A message that starts a new trip while you're already in the boss's area with no trip running (the Doom of
	 * Mokhaiotl's "Delve level: 1" after a claim or a death in the same lobby).
	 */
	public boolean isTripStartMessage(String text)
	{
		return false;
	}

	/**
	 * The boss's loot event ends the trip (claiming the Doom of Mokhaiotl's rewards ends the run): a run at stake.
	 */
	public boolean isLootEventEndsTrip()
	{
		return isRunAtStake();
	}

	/**
	 * Dying puts you back inside the boss's area (the Doom of Mokhaiotl's lobby, the Fortis Colosseum's), so the trip
	 * ends at the death itself rather than on leaving the area: a run at stake.
	 */
	public boolean isDeathRespawnInside()
	{
		return isRunAtStake();
	}

	/**
	 * Whether a point in one of {@link #getRegions()} is in the trip area, in template coordinates. True everywhere
	 * by default; Nex's bank lobby shares the chamber's region and isn't part of a trip.
	 */
	public boolean isInsideArea(int x, int y, int plane)
	{
		return true;
	}

	/**
	 * For {@link #isFightStartOnSpawn()} bosses: how long after the boss appears the game's fight clock starts (Nex:
	 * 28 ticks, while she calls her mages).
	 */
	public long fightStartAfterSpawnMs()
	{
		return 0;
	}

	/**
	 * The team's size is the most players standing in the area between the boss appearing and the kill, you included
	 * (Nex, on a world where anyone in the chamber fights her). False where the boss has no team or the game says it
	 * some other way.
	 */
	public boolean isTeamCountedInArea()
	{
		return false;
	}

	/**
	 * @param text a game message without colour tags
	 * @return the whole team's loot pile by item name in lower case, from the boss's own message (Nex: "Nex dropped:
	 * 13,407 x Air rune, 659 x Blood rune"), or null
	 */
	public Map<String, Long> teamLootPile(String text)
	{
		return null;
	}

	/**
	 * @param text a game message without colour tags
	 * @param yourName your display name, sanitized; null if not known yet
	 * @return whether the game's MVP message names you, or null if the message isn't one (or doesn't say). Another
	 * player's name is only compared with yours, never kept.
	 */
	public Boolean youWereMvp(String text, String yourName)
	{
		return null;
	}

	/**
	 * @param text a game message without colour tags
	 * @return what the way in took (Nex's door: "The door devours 35 Ancient essence as it opens."), charged to the
	 * next trip, or null
	 */
	public EntryCost entryCost(String text)
	{
		return null;
	}

	/**
	 * A known flat fee for getting items back after a death (Torfinn's 100,000 at Vorkath), recorded at death and
	 * replaced by the payment message if one is seen; 0 for none.
	 */
	public long getDeathFee()
	{
		return 0;
	}

	// ---- Loot ----

	/**
	 * Whether a Loot Tracker event is this boss's loot. {@code bossName} is the name of {@link #getNameNpcId()}. Never
	 * for a raid: each room's boss drops only its book, and the reward comes from the chest ({@link #isRaidLootEvent}).
	 */
	public boolean isLootEvent(String name, LootRecordType type, String bossName)
	{
		return getTripModel() != TripModel.ONE_RAID && type != LootRecordType.EVENT && bossName.equalsIgnoreCase(name);
	}

	/**
	 * NPCs (e.g. a corpse) whose loot options start the loot window for a kill.
	 */
	public Set<Integer> getLootTriggerNpcs()
	{
		return Collections.emptySet();
	}

	/**
	 * Options on the loot trigger NPC. Empty when every kill drops loot the same way.
	 */
	public List<LootChoice> getLootChoices()
	{
		return Collections.emptyList();
	}

	/**
	 * Items that land on the floor next to you after a loot click are loot (full inventory overflow).
	 */
	public boolean isGroundOverflowLoot()
	{
		return false;
	}

	/**
	 * The loot box category of an item from this boss's drop table (OSRS Wiki groups), or null to fall back to the
	 * generic rules (coins, runes, gear, consumables, other). A polished drop goes with the tarnished item it came
	 * from, so no list of polish outcomes is needed.
	 *
	 * @param itemId the unnoted item id
	 * @param polishedFrom the tarnished (or opened) item a drop came from, or 0
	 */
	public String lootCategory(int itemId, int polishedFrom)
	{
		return lootCategories.get(getTarnishedItems().contains(polishedFrom) ? polishedFrom : itemId);
	}

	/**
	 * Unnoted item id to loot box category; see {@link #lootCategory}.
	 */
	protected Map<Integer, String> getLootCategoryMap()
	{
		return lootCategories;
	}

	public LootChoice choiceForOption(String option)
	{
		return choice(choice -> choice.getOption().equalsIgnoreCase(option));
	}

	// ---- Odds ----

	/**
	 * Uniques first, then the pet, then tertiaries, in the order the panel shows them.
	 */
	public List<ExpectedDrop> getDrops()
	{
		return data.getDrops();
	}

	/**
	 * The player's chance of any unique per loot kill.
	 */
	public double anyUniqueChance(KillContext context)
	{
		return data.getDropModel().anyUniqueChance(uniques, context);
	}

	/**
	 * Whether a kill can roll uniques, so it counts toward luck and the dry streak.
	 */
	public boolean countsForLuck(Kill kill)
	{
		if (getLootChoices().isEmpty())
		{
			return true;
		}
		LootChoice choice = choice(c -> c.getKey().equals(kill.getChoice()));
		return choice != null && choice.isCountsForLuck();
	}

	/**
	 * What luck is counted over, e.g. "Open-stomach kills"; used in tooltips.
	 */
	public String getLuckKillsName()
	{
		return text("luckKills", "kills");
	}

	public ExpectedDrop getPet()
	{
		return getDrops().stream().filter(drop -> drop.getKind() == DropKind.PET).findFirst().orElse(null);
	}

	/**
	 * Uniques and the pet: highlighted with a gold border and alerted on.
	 */
	public Set<Integer> getHighlightedItems()
	{
		return getDrops().stream().filter(drop -> drop.getKind() != DropKind.TERTIARY).map(ExpectedDrop::getItemId)
			.collect(Collectors.toCollection(LinkedHashSet::new));
	}

	public boolean isUnique(int itemId)
	{
		return uniques.stream().anyMatch(drop -> drop.getItemId() == itemId);
	}

	// ---- Boss-specific features ----

	/**
	 * Eggs that can be popped for a pet, lowest tier first, to their pet chance. Empty turns egg tracking off.
	 */
	public Map<Integer, Double> getEggPetRates()
	{
		return Collections.emptyMap();
	}

	/**
	 * Drops whose value is only known once polished. Empty turns polish tracking off.
	 */
	public Set<Integer> getTarnishedItems()
	{
		return Collections.emptySet();
	}

	/**
	 * Drops worth what's inside them (Yama's Forgotten lockbox): recorded as pending, like a tarnished drop, and
	 * turned into their contents when opened ("Open"), wherever that happens.
	 */
	public Set<Integer> getOpenedItems()
	{
		return Collections.emptySet();
	}

	/**
	 * A drop whose value is only known later: tarnished (polished) or opened.
	 */
	public boolean isPendingDrop(int itemId)
	{
		return getTarnishedItems().contains(itemId) || getOpenedItems().contains(itemId);
	}

	/**
	 * Items thrown from your equipment onto the floor and usually picked back up (the Nightmare's blisterwood
	 * stakes): handled like dropped items, so only the ones left behind count, as "Dropped".
	 */
	public Set<Integer> getRecoverableItems()
	{
		return Collections.emptySet();
	}

	/**
	 * Items that leave the inventory by being converted into something else, never as a supply.
	 */
	public Set<Integer> getConvertedItems()
	{
		return Collections.emptySet();
	}

	/**
	 * @return a caveat for this charge type's count at this boss, shown in the supply tooltip; null if none
	 */
	public String getChargeNote(ChargeType type)
	{
		return null;
	}

	// ---- Deaths and supplies ----

	/**
	 * NPCs that move or return your gravestone for a payment after dying here: by default the gravestones, where
	 * {@link #isGravestoneFeeEstimated()}.
	 */
	public Set<Integer> getGraveHelperNpcs()
	{
		return isGravestoneFeeEstimated() ? GRAVESTONES : Collections.emptySet();
	}

	/**
	 * Dying leaves your items in an ordinary gravestone, so the fee is estimated from what you carried by the
	 * gravestone's brackets as soon as you die, and replaced by the payment message when the grave is checked. False
	 * where the fee is fixed (Sister Senga's 60,000) or free.
	 */
	public boolean isGravestoneFeeEstimated()
	{
		return data.isGravestoneFeeEstimated();
	}

	/**
	 * What the grave helpers accept as payment.
	 */
	public Set<Integer> getGravePaymentItems()
	{
		return Collections.emptySet();
	}

	/**
	 * Supplies obtained inside (Theatre of Blood supply chest purchases, the Fractured Archive's Quartermaster, items
	 * picked up) are free: only use beyond them is paid for, per item and per dose. True in raids.
	 */
	public boolean isAcquiredInsideFree()
	{
		return getTripModel() == TripModel.ONE_RAID;
	}

	/**
	 * Dropped items left behind are used supplies (per dose for potions), except equipment, which is never a cost
	 * (the salve amulet after Bloat). Otherwise they are a "Dropped" cost at their item price. True in raids.
	 */
	public boolean isDroppedSupplyUsed()
	{
		return getTripModel() == TripModel.ONE_RAID;
	}

	/**
	 * Dying ends the trip (items go to a grave). False in raids, where you keep your items and carry on (Theatre of
	 * Blood rooms: you rejoin when the team clears the room; the Fractured Archive: "You will respawn when your party
	 * completes or fails the challenge.").
	 */
	public boolean isDeathEndsTrip()
	{
		return getTripModel() != TripModel.ONE_RAID;
	}

	// ---- Raids (TripModel.ONE_RAID) ----

	/**
	 * @param text a game message without colour tags
	 * @return the variant a message names for the raid you're in (entering it, completing a room), or null
	 */
	public String raidMode(String text)
	{
		return null;
	}

	/**
	 * A room of the raid was cleared ("Wave '...' complete!").
	 */
	public boolean isRaidRoomComplete(String text)
	{
		return false;
	}

	/**
	 * @return the completion-count message's mode and count, or null
	 */
	public RaidCompletion raidCompletion(String text)
	{
		return null;
	}

	/**
	 * The kill count stored on a completed raid, on the same scale as {@link #getAllTimeSources()} kill counts.
	 *
	 * @param killCounts reads a Chat Commands kill count by key; null if unknown
	 * @return the kill count, or null if this raid isn't counted on that scale
	 */
	public Integer raidKillCount(RaidCompletion completion, Function<String, Integer> killCounts)
	{
		return completion.getCount();
	}

	/**
	 * @return the raid's total time from its completion-time message, or null
	 */
	public Long raidTimeMs(String text)
	{
		return null;
	}

	/**
	 * Your own death in the raid (not a teammate's).
	 */
	public boolean isOwnRaidDeath(String text)
	{
		return false;
	}

	/**
	 * The game says the raid is over because the whole team died ("You failed to survive the Fractured Archive."). Your
	 * items go to a gravestone, so container changes until you're back outside are the wipe, not supplies. Raids
	 * without such a message (the Theatre of Blood) are taken as wiped when you leave after dying in the room.
	 */
	public boolean isRaidFailed(String text)
	{
		return false;
	}

	/**
	 * You gave the raid up ("You abandon the raid and leave the Fractured Archive."): leaving afterwards is neither a
	 * wipe nor a completion, even after dying in the room.
	 */
	public boolean isRaidAbandoned(String text)
	{
		return false;
	}

	/**
	 * @return the item name from a broadcast of a unique anyone in the raid received, or null
	 */
	public String teamUniqueName(String text)
	{
		return null;
	}

	/**
	 * @return the game's own count of raids since your last unique, or null
	 */
	public Integer gameDryStreak(String text)
	{
		return null;
	}

	/**
	 * @return the game's own count of raids since you last saw a unique for anyone in the team, or null
	 */
	public Integer gameTeamDryStreak(String text)
	{
		return null;
	}

	/**
	 * Show a team dry streak (raids since anyone in the team got a unique) next to your own.
	 */
	public boolean hasTeamDryStreak()
	{
		return false;
	}

	/**
	 * Whether a Loot Tracker event is this raid's reward, which can be claimed after the raid has ended.
	 */
	public boolean isRaidLootEvent(String name, LootRecordType type)
	{
		return false;
	}

	/**
	 * What a wipe costs (the reclaim fee), added when a raid ends in one. 0 when the fee is read from the payment
	 * message instead, after the gravestone is checked (see {@link #getGraveHelperNpcs()} and {@link #reclaimFee}).
	 */
	public long getWipeFee()
	{
		return 0;
	}

	/**
	 * Whether the boss's drop rates are known. False while Jagex hasn't published them (the Fractured Archive at
	 * release): uniques are still counted, but nothing is expected and there is no luck tier.
	 */
	public boolean hasPublishedRates()
	{
		return true;
	}

	/**
	 * The AS RUCK luck tiers need at least this many uniques expected; 0 for any. In raids your share of the team's
	 * unique chance is an estimate (equal contribution, no deaths), so they wait for 3, enough raids to mean something.
	 */
	public double getMinExpectedForRuckTiers()
	{
		return getTripModel() == TripModel.ONE_RAID ? 3 : 0;
	}

	/**
	 * Luck rests on assumptions (e.g. an equal share of a team's chance), so it's labelled approximate.
	 */
	public boolean isLuckApproximate()
	{
		return data.isLuckApproximate();
	}

	/**
	 * The pet's rate when it can't be one number (it depends on mode and personal performance); null to show the
	 * average rate.
	 */
	public String getPetRateNote()
	{
		return text("petNote", null);
	}

	/**
	 * Varbits that are set for each player in the team (the Theatre of Blood's health bar slots), to count the
	 * team size at the start of a raid. Empty for solo bosses.
	 */
	public List<Integer> getTeamSlotVarbits()
	{
		return Collections.emptyList();
	}

	/**
	 * Whether you're in the boss's area as a participant rather than a spectator. The Fractured Archive's Strategy
	 * board lets anyone in the lobby spectate a raid from inside its rooms; a spectator's party status is 0, so no trip
	 * starts for them. Checked when the area is entered.
	 *
	 * @param varbits reads a varbit
	 */
	public boolean isParticipant(IntUnaryOperator varbits)
	{
		return true;
	}

	/**
	 * Whether the game says you're still inside although the region isn't one of {@link #getRegions()} (a raid room
	 * that isn't listed). Only keeps you inside; it never takes you in.
	 *
	 * @param varbits reads a varbit
	 * @param instanced whether you're in an instance
	 */
	public boolean isStillInside(IntUnaryOperator varbits, int region, boolean instanced)
	{
		return false;
	}

	/**
	 * Whether this template region of the boss's is only its area when instanced (the Fortis Colosseum's arena shares
	 * its template region with Varlamore's surface outside).
	 */
	public boolean isInstanceRequired(int region)
	{
		return false;
	}

	/**
	 * A run whose rewards build up and are lost on a death until claimed (the Fortis Colosseum's waves, the Doom of
	 * Mokhaiotl's levels): the Trip tab shows what's at stake and what going on would bring. Never saved as loot.
	 */
	public boolean isRunAtStake()
	{
		return false;
	}

	/**
	 * What a run at stake holds and what going on would bring.
	 *
	 * @param atStake       what's at stake now, from the game's screen
	 * @param unitsDone     units completed so far
	 * @param nextUnitShown the next unit's loot as the game shows it, or null if it doesn't
	 * @return the outlook, or null for a boss without runs at stake
	 */
	public RunOutlook runOutlook(long atStake, int unitsDone, Long nextUnitShown)
	{
		return null;
	}

	/**
	 * Whether a kill is on the kill-count scale used for the dry streak (Entry Mode raids have their own count).
	 */
	public boolean countsTowardKillCount(Kill kill)
	{
		return true;
	}

	/**
	 * The chance context for past kills from the all-time records, which don't say the mode or team size.
	 *
	 * @param variant the mode, or null for the boss's usual one
	 * @param pastTeamSize the "Typical team size for past raids" setting
	 */
	public KillContext pastKillContext(String variant, int pastTeamSize)
	{
		return KillContext.DEFAULT;
	}

	/**
	 * Whether logging out mid-run loses the run, so a trip left open by a logout with waves done is over rather than
	 * continued at the next login (the Fortis Colosseum).
	 */
	public boolean isRunLostOnLogout()
	{
		return false;
	}

	/**
	 * The interface group of the boss's lobby scoreboard, whose personal counts luck can be counted over; -1 for none.
	 */
	public int getScoreboardGroup()
	{
		return -1;
	}

	/**
	 * The scoreboard's personal counts to keep: the label they're saved under (with the Collection Log page's counts)
	 * to the component holding the number. Empty for none.
	 */
	public Map<String, Integer> getScoreboardCounts()
	{
		return Collections.emptyMap();
	}

	/**
	 * Past kills by variant from the saved page and scoreboard counts, each counted at its variant's rate
	 * ({@link #pastKillContext}) instead of an average. Empty when the counts don't give them.
	 *
	 * @param counts      the saved page and scoreboard counts
	 * @param trackedRead the tracked kills that the scoreboard's counts already hold (those before it was read)
	 */
	public Map<String, Integer> pastKillsByVariant(Map<String, Integer> counts, List<Kill> trackedRead)
	{
		return Collections.emptyMap();
	}

	/**
	 * How many of the boss's kill units one kill in RuneLite's Loot Tracker record stands for: 1 for a boss whose
	 * record counts kills, more where the record counts something larger (the Doom of Mokhaiotl's record counts claims,
	 * each taken as a 7-level run, while its kill unit and Collection Log count levels).
	 */
	public int recordKillUnits()
	{
		return 1;
	}

	/**
	 * A short description of a trip for the History card (e.g. "Normal · team of 4"); null to show the
	 * kill count.
	 */
	public String tripDetail(Trip trip)
	{
		return null;
	}

	// ---- Panel ----

	/**
	 * The third cell of the profit card: by default the uniques this trip.
	 */
	public TripStat getProfitCell()
	{
		return profitCell;
	}

	/**
	 * Extra CSV columns, written after the kills column.
	 */
	public List<TripStat> getCsvColumns()
	{
		return Collections.emptyList();
	}

	/**
	 * Shown on the Trip tab before the first trip.
	 */
	public String getEmptyStateText()
	{
		return text("empty", "No trips yet. Go to " + getDisplayName() + " to start one.");
	}

	/**
	 * What one of the boss's kill-count units is called: "kill", or "raid" for a raid.
	 */
	public String getUnitNoun()
	{
		return text("unit", "kill");
	}

	/**
	 * What the trip area is called, e.g. "lair", as in "Trip paused (outside the lair)".
	 */
	public String getAreaNoun()
	{
		return text("area", "area");
	}

	/**
	 * Why uniques only come from some kills, e.g. "Uniques and the kill pet only come from Open-stomach."; empty
	 * when every kill counts.
	 */
	public String getLuckNote()
	{
		return text("luckNote", "");
	}

	/**
	 * Short label for the kills luck is counted over, e.g. "Stomach kills".
	 */
	public String getLuckKillsLabel()
	{
		return text("luckLabel", "Kills");
	}

	/**
	 * The boss's text in text.properties under "&lt;id&gt;.&lt;key&gt;", or the fallback when there is none.
	 */
	protected String text(String key, String fallback)
	{
		String text = Texts.get(getId() + "." + key);
		return text.isEmpty() ? fallback : text;
	}

	// ---- All-time records ----

	public List<AllTimeSource> getAllTimeSources()
	{
		return allTimeSources;
	}

	/**
	 * Whether a Collection Log page is this boss's. Pages are named like the boss, some with "The" in front ("The
	 * Leviathan", "The Nightmare", "The Fractured Archive").
	 */
	public boolean isCollectionLogPage(String pageName)
	{
		return stripThe(pageName).equalsIgnoreCase(stripThe(getDisplayName()));
	}

	/**
	 * Whether a drop is also on other bosses' Collection Log pages. The log keeps one count for an item wherever it is
	 * listed, so such a count is every boss's together and can't be taken as this boss's own.
	 */
	public boolean isCollectionLogShared(int itemId)
	{
		return false;
	}

	/**
	 * The kill count on the boss's Collection Log page that luck is counted over, for a variant (null for all of the
	 * boss): by default the page's one "&lt;name&gt; kills" or "&lt;name&gt; completions" line. Null when the page has
	 * none, or when it counts something other than the kills luck uses (the Maggot King's page counts every kill,
	 * luck only Open-stomach ones).
	 *
	 * @param counts the page's header counts by label
	 */
	public Integer collectionLogKills(Map<String, Integer> counts, String variant)
	{
		Integer found = null;
		for (Map.Entry<String, Integer> e : counts.entrySet())
		{
			String label = e.getKey();
			if ((label.endsWith(" kills") || label.endsWith(" completions")) && !label.contains("("))
			{
				if (found != null)
				{
					return null;
				}
				found = e.getValue();
			}
		}
		return found;
	}

	/**
	 * Two of a page's counts together, either missing taken as 0; null when both are.
	 */
	static Integer sum(Integer first, Integer second)
	{
		return first == null && second == null ? null : Integer.valueOf((first == null ? 0 : first) + (second == null ? 0 : second));
	}

	private static String stripThe(String name)
	{
		String trimmed = name == null ? "" : name.trim();
		return trimmed.regionMatches(true, 0, "The ", 0, 4) ? trimmed.substring(4).trim() : trimmed;
	}

	/**
	 * File name part for exports, e.g. "maggot-king".
	 */
	public String getFileSlug()
	{
		return getId().replace('_', '-');
	}

	private long countUniques(Trip trip)
	{
		return trip.getKills().stream().flatMap(kill -> kill.getLoot().stream()).filter(entry -> isUnique(entry.getItemId()))
			.mapToLong(ItemEntry::getQuantity).sum();
	}

	/**
	 * Template regions in text.properties under "&lt;id&gt;.&lt;key&gt;"; none when there are none.
	 */
	private Set<Integer> regions(String key)
	{
		return values(getId() + "." + key).map(Integer::valueOf).collect(ImmutableSet.toImmutableSet());
	}

	private LootChoice choice(Predicate<LootChoice> matches)
	{
		return getLootChoices().stream().filter(matches).findFirst().orElse(null);
	}

	/**
	 * The comma-separated values in text.properties under a key, trimmed; none when it's missing.
	 */
	static Stream<String> values(String key)
	{
		return Arrays.stream(Texts.get(key).split(",")).map(String::trim).filter(value -> !value.isEmpty());
	}

	/**
	 * Chances by unit of a run (a wave, a level), index 0 up, from their denominators in text.properties ("310" for
	 * 1/310, "0" for none).
	 */
	static double[] rates(String key)
	{
		return values(key).mapToDouble(Double::parseDouble).map(denominator -> denominator == 0 ? 0 : 1 / denominator)
			.toArray();
	}

	/**
	 * A chance at one unit of a run from its table by unit ({@link #rates}). A past unit of unknown number, from the
	 * all-time records ({@link #PAST_RUN}), gets the average over the units of a typical run, so a run's worth of
	 * them expects what the run would.
	 *
	 * @param unitOf the unit a kill's variant stands for, 0 for none
	 */
	static double runRate(double[] rates, String variant, ToIntFunction<String> unitOf, int runUnits)
	{
		if (PAST_RUN.equals(variant))
		{
			double sum = 0;
			for (int unit = 1; unit <= runUnits; unit++)
			{
				sum += rates[unit];
			}
			return sum / runUnits;
		}
		return rates[unitOf.applyAsInt(variant)];
	}

	/**
	 * The first value a trip's kills have (a raid's mode or team size), or null.
	 */
	static <T> T first(Trip trip, Function<Kill, T> value)
	{
		return trip.getKills().stream().map(value).filter(Objects::nonNull).findFirst().orElse(null);
	}
}
