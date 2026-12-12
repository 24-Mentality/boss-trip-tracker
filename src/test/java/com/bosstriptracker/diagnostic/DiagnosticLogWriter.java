package com.bosstriptracker.diagnostic;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.runelite.client.util.Filepath;

/**
 * Appends diagnostic lines to diagnostic.log in the plugin data directory. Lines are queued from the
 * client thread and written by a dedicated background thread, so no disk IO happens on the client thread.
 * <p>
 * Other players' names are replaced with PLAYER1, PLAYER2 and so on as lines are written. Each run of the plugin
 * starts a new file (the previous one moves to diagnostic.log.1), and so does each rotation, so a stand-in means the
 * same player throughout one file.
 */
class DiagnosticLogWriter
{
	private static final Logger log = LoggerFactory.getLogger(DiagnosticLogWriter.class);

	static final String FILE_NAME = "diagnostic.log";
	/**
	 * Rotated files kept: diagnostic.log.1 (newest) to .3. Each stays under 10 MB, small enough to share on its own,
	 * and together they hold a whole raid with "log everywhere" on.
	 */
	static final int ROTATED_FILES = 3;
	private static final long MAX_FILE_BYTES = 10L * 1024 * 1024;
	private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

	private final Callable<Filepath> directorySupplier;
	private final Queue<String[]> pending = new ConcurrentLinkedQueue<>();
	private final Queue<String> learnedNames = new ConcurrentLinkedQueue<>();
	private final AtomicBoolean drainScheduled = new AtomicBoolean();
	private final ExecutorService executor = Executors.newSingleThreadExecutor(r ->
	{
		Thread thread = new Thread(r, "boss-trip-tracker-diagnostic");
		thread.setDaemon(true);
		return thread;
	});

	// Only touched on the executor thread
	private Filepath directory;
	private final PlayerNameScrubber scrubber = new PlayerNameScrubber();
	private boolean newFileStarted;

	DiagnosticLogWriter(Callable<Filepath> directorySupplier)
	{
		this.directorySupplier = directorySupplier;
	}

	/**
	 * Replace this player's name in every line written from now on.
	 */
	void learnName(String name)
	{
		learnedNames.add(name);
	}

	/**
	 * @param prefix  written as is (tick, region, category)
	 * @param details scrubbed of other players' names
	 */
	void append(String prefix, String details)
	{
		pending.add(new String[]{LocalDateTime.now().format(TIMESTAMP) + ' ' + prefix, details});
		if (drainScheduled.compareAndSet(false, true))
		{
			try
			{
				executor.execute(this::drain);
			}
			catch (RejectedExecutionException e)
			{
				// Shutting down; drop the line
				pending.clear();
			}
		}
	}

	void shutDown()
	{
		executor.shutdownNow();
	}

	private void drain()
	{
		drainScheduled.set(false);
		String name;
		while ((name = learnedNames.poll()) != null)
		{
			scrubber.learn(name);
		}
		if (pending.isEmpty())
		{
			return;
		}

		try
		{
			Filepath logFile = logFile();
			try (BufferedWriter writer = logFile.openBufferedWriter(StandardOpenOption.CREATE, StandardOpenOption.APPEND))
			{
				String[] line;
				while ((line = pending.poll()) != null)
				{
					writer.write(line[0] + ' ' + scrubber.scrub(line[1]));
					writer.newLine();
				}
			}
		}
		catch (Exception e)
		{
			pending.clear();
			log.warn("Unable to write the diagnostic log", e);
		}
	}

	private Filepath logFile() throws Exception
	{
		if (directory == null)
		{
			// getPluginDirectory() only creates plugin-data, not this plugin's folder inside it
			Filepath resolved = directorySupplier.call();
			resolved.createDirectories();
			directory = resolved;
		}

		Filepath logFile = directory.joinSegment(FILE_NAME);
		rotateIfNeeded(logFile);
		return logFile;
	}

	private void rotateIfNeeded(Filepath logFile) throws IOException
	{
		boolean firstWrite = !newFileStarted;
		newFileStarted = true;
		if (!logFile.exists() || logFile.size() == 0 || (!firstWrite && logFile.size() <= MAX_FILE_BYTES))
		{
			return;
		}
		scrubber.startNewFile();
		for (String[] move : rotationMoves())
		{
			Filepath from = directory.joinSegment(move[0]);
			if (from.exists())
			{
				from.moveTo(directory.joinSegment(move[1]), StandardCopyOption.REPLACE_EXISTING);
			}
		}
	}

	/**
	 * The renames for one rotation, oldest first so nothing is overwritten before it has moved:
	 * .2 to .3, .1 to .2, then the log to .1. Whatever was in .3 is replaced.
	 */
	static List<String[]> rotationMoves()
	{
		List<String[]> moves = new ArrayList<>();
		for (int n = ROTATED_FILES - 1; n >= 1; n--)
		{
			moves.add(new String[]{rotatedName(n), rotatedName(n + 1)});
		}
		moves.add(new String[]{FILE_NAME, rotatedName(1)});
		return moves;
	}

	static String rotatedName(int n)
	{
		return FILE_NAME + "." + n;
	}
}
