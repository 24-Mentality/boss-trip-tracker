package com.bosstriptracker.tracking;

import com.bosstriptracker.boss.AllTimeSource;
import com.bosstriptracker.boss.BossDefinition;
import com.bosstriptracker.pricing.PriceService;
import com.bosstriptracker.view.AllTimePvm;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.hiscore.HiscoreSkill;
import net.runelite.client.hiscore.HiscoreSkillType;

/**
 * Reads everything RuneLite's core plugins have kept about bosses for the logged-in account, whether or not this
 * plugin tracks them: Chat Commands' kill counts, best times and pet list, and the Loot Tracker's NPC and event
 * records. Read only; records of players and pickpockets are never looked at.
 */
@Slf4j
class PvmRecords
{
	private static final String PERSONAL_BEST_GROUP = "personalbest";
	private static final String CHAT_COMMANDS_GROUP = "chatcommands";
	private static final String PETS_KEY = "pets2";
	private static final String NPC_PREFIX = "drops_NPC_";
	private static final String EVENT_PREFIX = "drops_EVENT_";
	/**
	 * On the hiscores as bosses, but skilling: not PvM.
	 */
	private static final Set<HiscoreSkill> SKILLING = EnumSet.of(HiscoreSkill.WINTERTODT, HiscoreSkill.TEMPOROSS, HiscoreSkill.ZALCANO);

	private final ConfigManager configManager;
	private final Gson gson;

	PvmRecords(ConfigManager configManager, Gson gson)
	{
		this.configManager = configManager;
		this.gson = gson;
	}

	/**
	 * @return the all-time card, or null when no account is logged in or RuneLite has no boss records for it
	 */
	AllTimePvm read(List<BossDefinition> bosses, PriceService prices, String playerName, long now)
	{
		String profile = configManager.getRSProfileKey();
		if (profile == null)
		{
			return null;
		}
		Map<String, Integer> killCounts = new HashMap<>();
		for (String key : configManager.getRSProfileConfigurationKeys(AllTimeRecords.KILL_COUNT_GROUP, profile, ""))
		{
			Integer count = parse(configManager.getRSProfileConfiguration(AllTimeRecords.KILL_COUNT_GROUP, key), Integer.class);
			if (count != null)
			{
				killCounts.put(key, count);
			}
		}
		Map<String, Double> personalBests = new HashMap<>();
		for (String key : configManager.getRSProfileConfigurationKeys(PERSONAL_BEST_GROUP, profile, ""))
		{
			Double seconds = parse(configManager.getRSProfileConfiguration(PERSONAL_BEST_GROUP, key), Double.class);
			if (seconds != null && seconds > 0)
			{
				personalBests.put(key, seconds);
			}
		}
		List<AllTimePvm.Record> records = new ArrayList<>();
		for (String key : configManager.getRSProfileConfigurationKeys(AllTimeRecords.LOOT_TRACKER_GROUP, profile, "drops_"))
		{
			boolean event = key.startsWith(EVENT_PREFIX);
			if (!event && !key.startsWith(NPC_PREFIX))
			{
				continue;
			}
			AllTimeRecords.LootTrackerRecord saved = parse(
				configManager.getRSProfileConfiguration(AllTimeRecords.LOOT_TRACKER_GROUP, key), AllTimeRecords.LootTrackerRecord.class);
			if (saved == null || saved.kills <= 0)
			{
				continue;
			}
			Map<Integer, Integer> drops = new HashMap<>();
			if (saved.drops != null)
			{
				for (int i = 0; i + 1 < saved.drops.length; i += 2)
				{
					// A noted drop is the item itself
					drops.merge(prices.canonicalize(saved.drops[i]), saved.drops[i + 1], Integer::sum);
				}
			}
			records.add(new AllTimePvm.Record(event, key.substring((event ? EVENT_PREFIX : NPC_PREFIX).length()), saved.kills,
				saved.first, drops));
		}

		Map<String, String> hiscoreBosses = new HashMap<>();
		for (HiscoreSkill skill : HiscoreSkill.values())
		{
			if (skill.getType() == HiscoreSkillType.BOSS && !SKILLING.contains(skill))
			{
				hiscoreBosses.put(AllTimePvm.key(skill.getName()), skill.getName());
			}
		}
		Map<String, Integer> supportedIcons = new HashMap<>();
		for (BossDefinition boss : bosses)
		{
			for (AllTimeSource source : boss.getAllTimeSources())
			{
				supportedIcons.putIfAbsent(source.getLootTrackerKey(), boss.getIconItemId());
			}
		}
		int[] pets = parse(configManager.getRSProfileConfiguration(CHAT_COMMANDS_GROUP, PETS_KEY), int[].class);
		List<Integer> petIds = new ArrayList<>();
		if (pets != null)
		{
			for (int pet : pets)
			{
				petIds.add(pet);
			}
		}
		return AllTimePvm.of(killCounts, personalBests, records, hiscoreBosses, supportedIcons,
			Collections.unmodifiableList(petIds), prices::price, prices::name, playerName, now);
	}

	/**
	 * A saved value read as JSON (a number, a list, a record); null if there is none or it can't be read.
	 */
	private <T> T parse(String saved, Class<T> type)
	{
		if (saved == null || saved.isEmpty())
		{
			return null;
		}
		try
		{
			return gson.fromJson(saved, type);
		}
		catch (JsonParseException | NumberFormatException e)
		{
			log.debug("Unreadable saved record", e);
			return null;
		}
	}
}
