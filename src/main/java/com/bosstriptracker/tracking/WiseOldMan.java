package com.bosstriptracker.tracking;

import com.bosstriptracker.view.HiscoreRanks;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.util.Text;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Reads the logged-in account's own boss hiscore ranks from Wise Old Man (wiseoldman.net), a third-party tracker,
 * when the player has turned that on. Two read-only requests, each made only when a card is being made: the
 * account's latest snapshot, and what it gained over a card's year or month. Nothing is sent but the account's name
 * in the address; the account is never updated or created there, and no other player is ever looked up.
 */
@Slf4j
public class WiseOldMan
{
	private static final String PLAYERS = "https://api.wiseoldman.net/v2/players";
	/**
	 * Wise Old Man asks every app to say who it is.
	 */
	private static final String USER_AGENT = "boss-trip-tracker (RuneLite plugin)";
	private static final long TIMEOUT_SECONDS = 8;
	/**
	 * An answer is kept this long, so making a card again doesn't ask again.
	 */
	private static final long KEEP_MS = 10 * 60_000L;

	private final OkHttpClient http;
	private final Gson gson;
	private final Map<String, Kept> kept = new ConcurrentHashMap<>();
	private volatile boolean closed;

	private static final class Kept
	{
		final HiscoreRanks ranks;
		final long at;

		Kept(HiscoreRanks ranks, long at)
		{
			this.ranks = ranks;
			this.at = at;
		}
	}

	public WiseOldMan(OkHttpClient http, Gson gson)
	{
		this.http = http.newBuilder().callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS).build();
		this.gson = gson;
	}

	/**
	 * Stops answers that are still on their way from being delivered. Call when the plugin shuts down.
	 */
	public void close()
	{
		closed = true;
		kept.clear();
	}

	/**
	 * The account's ranks now, and over a period where it stood at the start.
	 *
	 * @param onDone given the ranks, or null when the site has none for the name or didn't answer; called on another
	 *               thread, never the client's
	 */
	public void gained(String username, Instant from, Instant until, Consumer<HiscoreRanks> onDone)
	{
		HttpUrl url = player(username).addPathSegment("gained")
			.addQueryParameter("startDate", from.toString())
			.addQueryParameter("endDate", until.toString())
			.build();
		// The end moves with the clock: one answer serves the same day's cards
		ask(url, username + "|" + from + "|" + until.getEpochSecond() / 86_400, WiseOldMan::parseGained, onDone);
	}

	/**
	 * The account's ranks now.
	 */
	public void latest(String username, Consumer<HiscoreRanks> onDone)
	{
		ask(player(username).build(), username, WiseOldMan::parseLatest, onDone);
	}

	private static HttpUrl.Builder player(String username)
	{
		return HttpUrl.get(PLAYERS).newBuilder().addPathSegment(Text.sanitize(username).toLowerCase(Locale.ROOT));
	}

	private interface Parser
	{
		HiscoreRanks parse(JsonObject answer);
	}

	private void ask(HttpUrl url, String key, Parser parser, Consumer<HiscoreRanks> onDone)
	{
		Kept had = kept.get(key);
		if (had != null && System.currentTimeMillis() - had.at < KEEP_MS)
		{
			onDone.accept(had.ranks);
			return;
		}
		Request request = new Request.Builder().url(url).header("User-Agent", USER_AGENT).build();
		http.newCall(request).enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException e)
			{
				log.debug("Wise Old Man didn't answer", e);
				deliver(null);
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				HiscoreRanks ranks = null;
				try (ResponseBody body = response.body())
				{
					if (response.isSuccessful() && body != null)
					{
						ranks = parser.parse(gson.fromJson(body.charStream(), JsonObject.class));
					}
					else
					{
						log.debug("Wise Old Man answered {}", response.code());
					}
				}
				catch (JsonParseException | IllegalStateException | ClassCastException e)
				{
					log.debug("Unreadable answer from Wise Old Man", e);
				}
				if (ranks != null)
				{
					kept.put(key, new Kept(ranks, System.currentTimeMillis()));
				}
				deliver(ranks);
			}

			private void deliver(HiscoreRanks ranks)
			{
				if (!closed)
				{
					onDone.accept(ranks);
				}
			}
		});
	}

	/**
	 * The answer of "Get Player Gains": for each boss, kills and rank as {gained, start, end}.
	 *
	 * @return the ranks, or null when the answer has no bosses
	 */
	static HiscoreRanks parseGained(JsonObject answer)
	{
		JsonObject bosses = object(object(answer, "data"), "bosses");
		if (bosses == null)
		{
			return null;
		}
		List<HiscoreRanks.Boss> ranks = new ArrayList<>();
		for (String metric : bosses.keySet())
		{
			JsonObject values = object(bosses, metric);
			JsonObject kills = object(values, "kills");
			JsonObject rank = object(values, "rank");
			if (kills == null || rank == null)
			{
				continue;
			}
			ranks.add(new HiscoreRanks.Boss(metric, number(kills, "end"), number(rank, "end"), Math.max(0, number(kills, "gained")),
				number(rank, "start")));
		}
		return new HiscoreRanks(ranks);
	}

	/**
	 * The answer of "Get Player Details": the latest snapshot's kills and rank for each boss.
	 */
	static HiscoreRanks parseLatest(JsonObject answer)
	{
		JsonObject bosses = object(object(object(answer, "latestSnapshot"), "data"), "bosses");
		if (bosses == null)
		{
			return null;
		}
		List<HiscoreRanks.Boss> ranks = new ArrayList<>();
		for (String metric : bosses.keySet())
		{
			JsonObject values = object(bosses, metric);
			if (values != null)
			{
				ranks.add(new HiscoreRanks.Boss(metric, number(values, "kills"), number(values, "rank"), 0, -1));
			}
		}
		return new HiscoreRanks(ranks);
	}

	/**
	 * @return the object of that name, or null when there is none or it is something else
	 */
	private static JsonObject object(JsonObject in, String name)
	{
		JsonElement value = in == null ? null : in.get(name);
		return value != null && value.isJsonObject() ? value.getAsJsonObject() : null;
	}

	private static int number(JsonObject values, String name)
	{
		JsonElement value = values.get(name);
		return value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber() ? -1 : value.getAsInt();
	}
}
