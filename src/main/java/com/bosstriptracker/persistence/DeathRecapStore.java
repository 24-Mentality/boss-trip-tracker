package com.bosstriptracker.persistence;

import com.bosstriptracker.model.DeathRecap;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.util.Filepath;

/**
 * Death recaps, one small file a death in a death-recaps-&lt;accountHash&gt; folder beside the account's history
 * (never inside it: every folder in there is a boss). Only the newest {@link #KEEP} are kept, each with its replay
 * if one was made. All disk IO runs on the supplied executor; callbacks are invoked on that thread.
 */
@Slf4j
public class DeathRecapStore
{
	/**
	 * The recaps kept for an account; older ones are deleted when a new one is written.
	 */
	public static final int KEEP = 20;
	static final String FOLDER_PREFIX = "death-recaps-";
	static final String FILE_PREFIX = "recap-";
	static final String FILE_SUFFIX = ".json";
	public static final String REPLAY_SUFFIX = ".gif";
	/**
	 * A recap is a few kilobytes; anything much larger isn't one.
	 */
	private static final long MAX_FILE_BYTES = 256 * 1024;

	private final Gson gson;
	private final Callable<Filepath> directorySupplier;
	private final ExecutorService executor;

	public DeathRecapStore(Gson gson, Callable<Filepath> directorySupplier, ExecutorService executor)
	{
		this.gson = gson;
		this.directorySupplier = directorySupplier;
		this.executor = executor;
	}

	/**
	 * Reads the account's recaps, oldest first, and where the replays saved with them are (by the time of the death).
	 */
	public void load(long accountHash, BiConsumer<List<DeathRecap>, Map<Long, String>> callback)
	{
		submit(() ->
		{
			List<DeathRecap> recaps = read(accountHash);
			Map<Long, String> replays = new HashMap<>();
			try
			{
				for (DeathRecap recap : recaps)
				{
					Filepath replay = replayFile(accountHash, recap.getDiedAt());
					if (replay.isFile())
					{
						replays.put(recap.getDiedAt(), replay.toString());
					}
				}
			}
			catch (Exception e)
			{
				log.warn("Unable to look for death replays", e);
			}
			callback.accept(recaps, replays);
		});
	}

	/**
	 * Writes a recap and deletes the ones beyond the newest {@link #KEEP}.
	 */
	public void save(long accountHash, DeathRecap recap)
	{
		submit(() ->
		{
			try
			{
				Filepath folder = folder(accountHash);
				folder.createDirectories();
				HistoryLayout.writeAtomically(folder.joinSegment(fileName(recap.getDiedAt())), gson.toJson(recap));
				prune(folder);
			}
			catch (Exception e)
			{
				log.warn("Unable to save a death recap", e);
			}
		});
	}

	/**
	 * Deletes the recaps of these deaths, and their replays.
	 */
	public void delete(long accountHash, Collection<Long> deaths)
	{
		List<Long> times = new ArrayList<>(deaths);
		submit(() ->
		{
			try
			{
				Filepath folder = folder(accountHash);
				for (long diedAt : times)
				{
					folder.joinSegment(fileName(diedAt)).deleteIfExists();
					folder.joinSegment(FILE_PREFIX + diedAt + REPLAY_SUFFIX).deleteIfExists();
				}
			}
			catch (Exception e)
			{
				log.warn("Unable to delete death recaps", e);
			}
		});
	}

	/**
	 * Where a death's replay goes: beside its recap.
	 */
	public Filepath replayFile(long accountHash, long diedAt) throws Exception
	{
		return folder(accountHash).joinSegment(FILE_PREFIX + diedAt + REPLAY_SUFFIX);
	}

	private Filepath folder(long accountHash) throws Exception
	{
		return directorySupplier.call().joinSegment(FOLDER_PREFIX + accountHash);
	}

	static String fileName(long diedAt)
	{
		return FILE_PREFIX + diedAt + FILE_SUFFIX;
	}

	private List<DeathRecap> read(long accountHash)
	{
		List<DeathRecap> recaps = new ArrayList<>();
		try
		{
			Filepath folder = folder(accountHash);
			if (!folder.isDirectory())
			{
				return recaps;
			}
			for (Filepath file : recapFiles(folder))
			{
				try
				{
					if (file.size() > MAX_FILE_BYTES)
					{
						continue;
					}
					DeathRecap recap = clean(gson.fromJson(HistoryLayout.readString(file), DeathRecap.class));
					if (recap != null)
					{
						recaps.add(recap);
					}
				}
				catch (IOException | JsonParseException e)
				{
					log.debug("Skipping an unreadable death recap: {}", file.getFileName(), e);
				}
			}
		}
		catch (Exception e)
		{
			log.warn("Unable to read death recaps", e);
		}
		recaps.sort(Comparator.comparingLong(DeathRecap::getDiedAt));
		return recaps;
	}

	/**
	 * @return the recap with anything a damaged or hand-edited file could hold put right, or null if it isn't one
	 */
	static DeathRecap clean(DeathRecap recap)
	{
		if (recap == null || recap.getVersion() < 1 || recap.getVersion() > DeathRecap.CURRENT_VERSION
			|| recap.getTripId() == null || recap.getBossId() == null || recap.getTicks() == null || recap.getDiedAt() <= 0)
		{
			return null;
		}
		List<DeathRecap.Tick> ticks = new ArrayList<>();
		for (DeathRecap.Tick tick : recap.getTicks())
		{
			if (tick == null)
			{
				continue;
			}
			tick.setHitpoints(clamp(tick.getHitpoints(), 0, 999));
			tick.setPrayer(clamp(tick.getPrayer(), 0, 999));
			if (tick.getHits() != null)
			{
				tick.setHits(tick.getHits().stream()
					.filter(hit -> hit != null && hit.getKind() != null)
					.limit(50)
					.collect(Collectors.toList()));
				for (DeathRecap.Hit hit : tick.getHits())
				{
					hit.setAmount(clamp(hit.getAmount(), 0, 9_999));
					if (hit.getSource() != null && hit.getSource().length() > 60)
					{
						hit.setSource(hit.getSource().substring(0, 60));
					}
				}
			}
			if (tick.getConsumed() != null)
			{
				tick.setConsumed(tick.getConsumed().stream().filter(id -> id != null && id > 0).limit(20).collect(Collectors.toList()));
			}
			if (tick.getPrayers() != null)
			{
				tick.setPrayers(tick.getPrayers().stream().filter(name -> name != null && name.length() <= 40).limit(60)
					.collect(Collectors.toList()));
			}
			ticks.add(tick);
		}
		if (ticks.isEmpty())
		{
			return null;
		}
		recap.setTicks(new ArrayList<>(ticks.subList(Math.max(0, ticks.size() - DeathRecap.MAX_TICKS), ticks.size())));
		recap.setMaxHitpoints(clamp(recap.getMaxHitpoints(), 1, 999));
		recap.setMaxPrayer(clamp(recap.getMaxPrayer(), 1, 999));
		return recap;
	}

	private static int clamp(int value, int min, int max)
	{
		return Math.max(min, Math.min(max, value));
	}

	/**
	 * Deletes the recaps beyond the newest {@link #KEEP}, and the replays of deleted recaps.
	 */
	static void prune(Filepath folder) throws IOException
	{
		List<Filepath> files = recapFiles(folder);
		// Newest first: the name carries the time
		files.sort(Comparator.comparingLong((Filepath file) -> time(file.getFileName())).reversed());
		for (int i = KEEP; i < files.size(); i++)
		{
			Filepath file = files.get(i);
			String name = file.getFileName();
			file.deleteIfExists();
			folder.joinSegment(name.substring(0, name.length() - FILE_SUFFIX.length()) + REPLAY_SUFFIX).deleteIfExists();
		}
	}

	private static List<Filepath> recapFiles(Filepath folder) throws IOException
	{
		try (Stream<Filepath> files = folder.walk(1))
		{
			return files.filter(file -> file.isFile() && time(file.getFileName()) > 0).collect(Collectors.toList());
		}
	}

	/**
	 * @return the time in a recap's file name, or 0 if the name isn't a recap's
	 */
	static long time(String fileName)
	{
		if (!fileName.startsWith(FILE_PREFIX) || !fileName.endsWith(FILE_SUFFIX))
		{
			return 0;
		}
		try
		{
			return Long.parseLong(fileName.substring(FILE_PREFIX.length(), fileName.length() - FILE_SUFFIX.length()));
		}
		catch (NumberFormatException e)
		{
			return 0;
		}
	}

	private void submit(Runnable task)
	{
		try
		{
			executor.execute(task);
		}
		catch (RejectedExecutionException e)
		{
			log.debug("Plugin shutting down; skipped death recap IO");
		}
	}
}
