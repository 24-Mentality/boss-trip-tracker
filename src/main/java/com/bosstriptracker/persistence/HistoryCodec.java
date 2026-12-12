package com.bosstriptracker.persistence;

import com.bosstriptracker.model.*;
import com.google.gson.*;
import java.util.*;
import lombok.*;

/**
 * Turns saved history JSON (any schema version) into an {@link AccountHistory}. No IO, so it can be tested.
 */
public final class HistoryCodec
{
	private HistoryCodec()
	{
	}

	@Value
	public static class Decoded
	{
		AccountHistory history;
		/**
		 * Schema version of the JSON as read, before migration.
		 */
		int sourceVersion;

		/**
		 * From a newer plugin version: it may hold data this version doesn't understand.
		 */
		public boolean isNewer()
		{
			return sourceVersion > AccountHistory.CURRENT_SCHEMA_VERSION;
		}
	}

	/**
	 * @return the decoded history, or null if the JSON is empty
	 * @throws JsonParseException if it isn't a history file
	 */
	public static Decoded decode(Gson gson, String json)
	{
		return decode(gson, gson.fromJson(json, JsonObject.class));
	}

	/**
	 * The same from JSON already parsed, which is migrated in place.
	 *
	 * @return the decoded history, or null for no JSON
	 */
	public static Decoded decode(Gson gson, JsonObject root)
	{
		if (root == null)
		{
			return null;
		}
		int from = HistoryMigrator.migrate(root);
		AccountHistory history = gson.fromJson(root, AccountHistory.class);
		fillBosses(history);
		history.getBosses().values().forEach(BossHistory::fillMissing);
		return new Decoded(history, from);
	}

	/**
	 * Gives a history read from JSON a boss map, without empty entries. A file without one can only be from a newer
	 * format (read-only anyway) or a damaged account file.
	 */
	static void fillBosses(AccountHistory history)
	{
		if (history.getBosses() == null)
		{
			history.setBosses(new LinkedHashMap<>());
		}
		history.getBosses().values().removeIf(Objects::isNull);
	}
}
