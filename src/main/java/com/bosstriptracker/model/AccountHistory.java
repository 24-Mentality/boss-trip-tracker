package com.bosstriptracker.model;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Data;

/**
 * Everything stored for one account. Serialized with Gson to one JSON file per account.
 * Schema 1 kept the Maggot King's data at the top level; schema 2 keeps each boss's data under its id
 * (see HistoryMigrator); schema 3 is the same layout with Scythe of Vitur charges repriced (see
 * SupplyCorrections); schema 4 adds fields for raids (Kill.teamUniques, BossHistory.gameDryStreak and two trip end
 * reasons) with no change to existing data; schema 5 adds the game's team dry streak (BossHistory.gameTeamDryStreak);
 * schema 6 is the folder layout (HistoryLayout); schema 7 adds the Collection Log page read for each boss
 * (BossHistory.collectionLog) with no change to existing data; schema 8 adds optional fields that are left out of the
 * file while empty (Trip.tags, weaponHits, carriedIn and splitSize, Kill.teamDrops, DeathRecord.attemptSupplyCost,
 * CollectionLogSnapshot.missing and the account's profitGoal), so older data is written back unchanged; schema 9 adds two
 * more such fields to kills (Kill.lootShare and mvp, for Nex); schema 10 adds uniques a run's reward screen showed and
 * that were lost to a death (Kill.lostUniques, BossHistory.pastLostUniques), also left out while empty.
 */
@Data
public class AccountHistory
{
	public static final int CURRENT_SCHEMA_VERSION = 10;

	private int schemaVersion = CURRENT_SCHEMA_VERSION;
	private long accountHash;
	private String lastDisplayName;
	/**
	 * Boss id (BossDefinition#getId) to that boss's data.
	 */
	private Map<String, BossHistory> bosses = new LinkedHashMap<>();
	/**
	 * The account's profit goal; null if none is set. Added in schema 8.
	 */
	private ProfitGoal profitGoal;

	/**
	 * @return this boss's data, created empty if there is none yet
	 */
	public BossHistory boss(String bossId)
	{
		return bosses.computeIfAbsent(bossId, id -> new BossHistory());
	}
}
