package com.bosstriptracker.tracking;

import lombok.*;
import com.bosstriptracker.boss.*;
import com.bosstriptracker.pricing.*;
import com.bosstriptracker.model.*;
import java.time.*;
import com.bosstriptracker.view.*;
import com.google.gson.*;
import java.util.*;
import lombok.extern.slf4j.*;
import net.runelite.client.config.*;

/**
 * Reads everything RuneLite's core plugins have kept about bosses for the logged-in account, whether or not this
 * plugin tracks them: Chat Commands' kill counts, best times and pet list, and the Loot Tracker's NPC and event
 * records. Read only; records of players and pickpockets are never looked at.
 */
@Slf4j
@AllArgsConstructor
class PvmRecords {
	private static final String PERSONAL_BEST_GROUP = "personalbest";
	private static final String CHAT_COMMANDS_GROUP = "chatcommands";
	private static final String PETS_KEY = "pets2";
	private static final String NPC_PREFIX = "drops_NPC_";
	private static final String EVENT_PREFIX = "drops_EVENT_";
	private final ConfigManager configManager;
	private final Gson gson;

	/**
	 * What the two plugins have saved for the account, as {@link AllTimePvm} takes it.
	 */
	private static final class Saved {
		final Map<String, Integer> killCounts = new HashMap<>();
		final Map<String, Double> personalBests = new HashMap<>();
		final List<AllTimePvm.Record> records = new ArrayList<>();
		final Map<String, String> hiscoreBosses = new HashMap<>();
		final Map<String, Integer> hiscoreSprites = new HashMap<>();
		final Map<String, Integer> supportedIcons = new HashMap<>();
	}

	/**
	 * @return the all-time card, or null when no account is logged in or RuneLite has no boss records for it
	 */
	AllTimePvm read(List<BossDefinition> bosses, PriceService prices, String playerName, long now, List<AllTimePvm.Luck> luck) {
		var saved = load(bosses, prices, null, null, null);
		if (saved == null) {
			return null;
		}
		int[] pets = pets();
		var petIds = new ArrayList<Integer>();
		if (pets != null) {
			for (int pet : pets) {
				petIds.add(pet);
			}
		}
		return AllTimePvm.of(saved.killCounts, saved.personalBests, saved.records, saved.hiscoreBosses, saved.hiscoreSprites, saved.supportedIcons,
			Collections.unmodifiableList(petIds), prices::price, prices::name, playerName, now, luck);
	}

	/**
	 * @return the account's pets as RuneLite's Chat Commands saved them (item ids); null if it has none
	 */
	int[] pets() {
		return parse(configManager.getRSProfileConfiguration(CHAT_COMMANDS_GROUP, PETS_KEY), int[].class);
	}

	/**
	 * @return each boss the Loot Tracker has loot for, tracked here or not; empty when no account is logged in
	 */
	List<AllTimePvm.BossRecord> bossRecords(List<BossDefinition> bosses, PriceService prices, ScreenshotLog shots, WrappedPeriod period,
		Map<String, List<LootTrackerRecord>> months) {
		var saved = load(bosses, prices, shots, period, months);
		return saved == null ? Collections.emptyList()
			: AllTimePvm.bossRecords(saved.killCounts, saved.records, saved.hiscoreBosses, saved.hiscoreSprites, saved.supportedIcons);
	}

	String profile() {
		return configManager.getRSProfileKey();
	}

	private Saved load(List<BossDefinition> bosses, PriceService prices, ScreenshotLog shots, WrappedPeriod period,
		Map<String, List<LootTrackerRecord>> months) {
		String profile = profile();
		if (profile == null) {
			return null;
		}
		var out = new Saved();
		for (var key : configManager.getRSProfileConfigurationKeys(AllTimeRecords.KILL_COUNT_GROUP, profile, "")) {
			Integer count = parse(configManager.getRSProfileConfiguration(AllTimeRecords.KILL_COUNT_GROUP, key), Integer.class);
			if (count != null) {
				out.killCounts.put(key, count);
			}
		}
		for (var key : configManager.getRSProfileConfigurationKeys(PERSONAL_BEST_GROUP, profile, "")) {
			Double seconds = parse(configManager.getRSProfileConfiguration(PERSONAL_BEST_GROUP, key), Double.class);
			if (seconds != null && seconds > 0) {
				out.personalBests.put(key, seconds);
			}
		}
		Map<String, List<LootTrackerRecord>> backups = shots != null && profile.equals(shots.getBackupProfile())
			? shots.getBackups() : Collections.emptyMap();
		var keys = new LinkedHashSet<String>(configManager.getRSProfileConfigurationKeys(
			AllTimeRecords.LOOT_TRACKER_GROUP, profile, "drops_"));
		keys.addAll(backups.keySet());
		for (var key : keys) {
			boolean event = key.startsWith(EVENT_PREFIX);
			if (!event && !key.startsWith(NPC_PREFIX)) {
				continue;
			}
			LootTrackerRecord saved = parse(
				configManager.getRSProfileConfiguration(AllTimeRecords.LOOT_TRACKER_GROUP, key), LootTrackerRecord.class);
			// Capture every snapshot for the month picker before selecting the year's best record.
			String name = key.substring((event ? EVENT_PREFIX : NPC_PREFIX).length());
			if (months != null) {
				var candidates = months.computeIfAbsent(name, k -> new ArrayList<>());
				candidates.addAll(backups.getOrDefault(key, List.of()));
				if (saved != null) {
					candidates.add(saved);
				}
			}
			if (backups.containsKey(key)) {
				saved = select(saved, backups.get(key), period, ZoneId.systemDefault());
			}
			if (saved == null || saved.getKills() <= 0) {
				continue;
			}
			// A noted drop is the item itself
			out.records.add(new AllTimePvm.Record(event, name, saved.getKills(),
				saved.getFirst(), saved.getLast(), saved.dropMap(prices::canonicalize)));
		}

		AllTimePvm.HISCORES.forEach((key, skill) -> {
			out.hiscoreBosses.put(key, skill.getName());
			out.hiscoreSprites.put(key, skill.getSpriteId());
		});
		for (var boss : bosses) {
			for (var source : boss.getAllTimeSources()) {
				out.supportedIcons.putIfAbsent(source.getLootTrackerKey(), boss.getIconItemId());
			}
		}
		return out;
	}

	// A mixed-year record is unusable for a month or year. A smaller snapshot may still be fully dated.
	static LootTrackerRecord select(LootTrackerRecord live, List<LootTrackerRecord> backups, WrappedPeriod period, ZoneId zone) {
		for (var record : backups) {
			if (period.covers(record.getFirst(), record.getLast(), zone)
				&& (live == null || !period.covers(live.getFirst(), live.getLast(), zone) || record.getKills() > live.getKills())) {
				live = record;
			}
		}
		return live;
	}

	/**
	 * A saved value read as JSON (a number, a list, a record); null if there is none or it can't be read.
	 */
	private <T> T parse(String saved, Class<T> type) {
		if (saved == null || saved.isEmpty()) {
			return null;
		}
		try {
			return gson.fromJson(saved, type);
		}
		catch (JsonParseException | NumberFormatException e) {
			log.debug("Unreadable saved record", e);
			return null;
		}
	}
}
