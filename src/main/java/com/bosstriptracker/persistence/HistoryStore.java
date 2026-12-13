package com.bosstriptracker.persistence;

import com.bosstriptracker.model.*;
import com.google.gson.*;
import java.io.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import java.util.stream.*;
import lombok.*;
import lombok.extern.slf4j.*;
import net.runelite.client.util.*;

/**
 * Reads and writes one history-&lt;accountHash&gt; folder per account in the plugin data folder ({@link HistoryLayout}),
 * moving older single-file histories into it.
 * All disk IO runs on the supplied executor; callbacks are invoked on that executor thread.
 */
@Slf4j
@RequiredArgsConstructor
public class HistoryStore {
	/**
	 * Folders from schemas before this one are copied aside whole before their first write (see backUpFolder).
	 */
	static final int FOLDER_BACKUP_BEFORE = 10;
	private static final DateTimeFormatter BACKUP_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
	static final int KEPT_BACKUPS = 3;
	/**
	 * A write that fails is tried again at once this many times in all, for a file that was only briefly in use.
	 */
	static final int WRITE_ATTEMPTS = 3;

	private final Gson gson;
	private final Callable<Filepath> directorySupplier;
	private final ExecutorService executor;

	// Only touched on the executor thread
	private Filepath directory;
	private boolean saveFailing;

	public void load(long accountHash, Consumer<LoadResult> callback) {
		submit(() -> callback.accept(readHistory(accountHash)));
	}

	/**
	 * Writes what changed: the months in the snapshot, the trips in progress and the account. The snapshot is turned
	 * into JSON here, on the IO thread.
	 *
	 * @param written gets whether everything was written, once the write is done or has failed (false at once if the
	 *                plugin is shutting down). After a failure the caller still holds what wasn't saved and must save
	 *                it again.
	 */
	public void save(long accountHash, HistoryLayout.Snapshot snapshot, Consumer<Boolean> written) {
		if (!submit(() -> written.accept(write(accountHash, snapshot)))) {
			written.accept(false);
		}
	}

	private boolean write(long accountHash, HistoryLayout.Snapshot snapshot) {
		Exception failure = null;
		for (int attempt = 1; attempt <= WRITE_ATTEMPTS; attempt++) {
			try {
				HistoryLayout.write(gson, directory().joinSegment(folderName(accountHash)), snapshot);
				if (saveFailing) {
					saveFailing = false;
					log.info("Trip history is being saved again");
				}
				return true;
			}
			catch (Exception e) {
				failure = e;
			}
		}
		if (saveFailing) {
			log.debug("Still unable to save trip history", failure);
		}
		else {
			// Logged once per run of failures: the caller keeps trying
			saveFailing = true;
			log.warn("Unable to save trip history; it will be tried again", failure);
		}
		return false;
	}

	/**
	 * Writes a user-chosen export file. The callback gets null on success, or the error.
	 *
	 * @param content made here, on the IO thread (an export of the whole history is turned into JSON here)
	 */
	public void writeFile(Filepath file, Supplier<String> content, Consumer<Exception> callback) {
		submit(() -> {
			try {
				file.write(content.get().getBytes(StandardCharsets.UTF_8),
					StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
				callback.accept(null);
			}
			catch (Exception e) {
				log.warn("Unable to write export", e);
				callback.accept(e);
			}
		});
	}

	/**
	 * Indexes screenshot names and optional NPC and event logs in the directory the player picked.
	 */
	public void readScreenshots(long accountHash, Filepath picked, String profile, String playerName,
		Consumer<ScreenshotLog> callback) {
		submit(() -> {
			try {
				// The .runelite folder, its screenshots folder or the character's own folder in that: go down to the last
				Filepath folder = picked;
				for (String step : new String[]{"screenshots", playerName}) {
					Filepath next = step == null ? null : folder.join(step);
					folder = next != null && next.isDirectory() ? next : folder;
				}
				ScreenshotLog shots = new ScreenshotLog();
				try (Stream<Filepath> files = folder.walk(2)) {
					files.filter(Filepath::isFile).forEach(f -> shots.add(f.getParent().getFileName(), f.getFileName()));
				}
				for (String type : List.of("npc", "event")) {
					Filepath logged = picked.join("loots", String.valueOf(accountHash), type);
					if (logged.isDirectory()) {
						try (Stream<Filepath> files = logged.walk(1)) {
							files.filter(f -> f.isFile() && f.getFileName().endsWith(".log")).forEach(f -> readLoot(shots, f));
						}
					}
				}
				if (profile != null) {
					shots.setBackupProfile(profile);
					try (Stream<Filepath> files = picked.walk(1)) {
						files.filter(f -> f.getFileName().matches("profiles2-backup-[0-9]{8}") && f.isDirectory())
							.forEach(f -> readBackup(shots, f.join("$rsprofile--1.properties"), profile, accountHash));
					}
				}
				shots.finish();
				shots.setReadAt(System.currentTimeMillis());
				boolean found = !shots.getKills().isEmpty() || !shots.getSlots().isEmpty() || !shots.getTasks().isEmpty()
					|| !shots.getPets().isEmpty() || !shots.getDrops().isEmpty() || !shots.getLoot().isEmpty() || !shots.getBackups().isEmpty();
				if (found) {
					Filepath file = directory().join(screenshotsName(accountHash));
					Filepath backup = directory().join(screenshotsName(accountHash) + ".bak");
					if (backup.exists()) {
						backup = directory().join(screenshotsName(accountHash) + ".v3.bak");
					}
					if (backup.exists()) {
						backup = directory().join(screenshotsName(accountHash) + ".v4.bak");
					}
					if (file.exists() && !backup.exists()) {
						file.copyTo(backup);
					}
					file.write(gson.toJson(shots), StandardOpenOption.CREATE,
						StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
				}
				callback.accept(found ? shots : null);
			}
			catch (Exception e) {
				log.warn("Unable to read the screenshots folder", e);
				callback.accept(null);
			}
		});
	}

	// Only read the active RuneScape profile's NPC and event keys. Other profiles can share the same account hash.
	private void readBackup(ScreenshotLog shots, Filepath file, String profile, long hash) {
		String prefix = "loottracker." + profile + ".";
		String account = "rsprofile." + profile + ".accountHash";
		Properties props = new Properties();
		try (BufferedReader in = file.openBufferedReader()) {
			for (String line; (line = in.readLine()) != null; ) {
				if (line.startsWith(account + "=") || line.startsWith(prefix + "drops_NPC_") || line.startsWith(prefix + "drops_EVENT_")) {
					props.load(new StringReader(line));
				}
			}
			if (String.valueOf(hash).equals(props.getProperty(account))) {
				for (String key : props.stringPropertyNames()) {
					if (key.startsWith(prefix)) {
						try {
							LootTrackerRecord record = gson.fromJson(props.getProperty(key), LootTrackerRecord.class);
							if (record != null && record.getKills() > 0 && record.getFirst() > 0 && record.getLast() >= record.getFirst()) {
								shots.getBackups().computeIfAbsent(key.substring(prefix.length()), k -> new ArrayList<>()).add(record);
							}
						}
						catch (JsonParseException e) {
							log.debug("Skipped a malformed backup record", e);
						}
					}
				}
			}
		}
		catch (IOException | IllegalArgumentException e) {
			log.debug("Skipped an unreadable Loot Tracker backup", e);
		}
	}

	private void readLoot(ScreenshotLog shots, Filepath file) {
		try (BufferedReader lines = file.openBufferedReader()) {
			for (String line; (line = lines.readLine()) != null; ) {
				try {
					shots.addLoot(gson.fromJson(line, ScreenshotLog.LoggedKill.class));
				}
				catch (JsonParseException | DateTimeException e) {
					log.debug("Skipped a Loot Logger line", e);
				}
			}
		}
		catch (IOException e) {
			log.debug("Skipped an unreadable Loot Logger file", e);
		}
	}

	/**
	 * The screenshot names last read for the account; the callback gets null if there are none.
	 */
	public void loadScreenshots(long accountHash, Consumer<ScreenshotLog> callback) {
		submit(() -> {
			ScreenshotLog shots = null;
			try {
				Filepath file = directory().join(screenshotsName(accountHash));
				shots = file.exists() ? gson.fromJson(readString(file), ScreenshotLog.class) : null;
			}
			catch (Exception e) {
				log.warn("Unable to read the saved screenshot names", e);
			}
			// Older summaries remain readable. Only reimporting can separate previously merged bonus drops.
			if (shots != null && shots.getVersion() >= 2 && shots.getVersion() < ScreenshotLog.VERSION) {
				shots.setVersion(ScreenshotLog.VERSION);
			}
			callback.accept(shots != null && shots.getVersion() == ScreenshotLog.VERSION ? shots : null);
		});
	}

	private static String screenshotsName(long accountHash) {
		return "screenshots-" + accountHash + ".json";
	}

	/**
	 * @return whether the task was queued (false while the plugin shuts down)
	 */
	private boolean submit(Runnable task) {
		try {
			executor.execute(task);
			return true;
		}
		catch (RejectedExecutionException e) {
			log.debug("Plugin shutting down; skipped history IO");
			return false;
		}
	}

	private LoadResult readHistory(long accountHash) {
		try {
			Filepath oldFile = directory().joinSegment(fileName(accountHash));
			Filepath folder = directory().joinSegment(folderName(accountHash));
			if (oldFile.exists()) {
				// Until it's been moved to a backup, a single-file history is the one to use
				return migrate(accountHash, oldFile, folder);
			}
			// A folder is read even without its account file (moved aside as unreadable, or never written): its trips
			// are the history, and a save would otherwise write over their months
			return readFolderOrEmpty(accountHash, folder, null);
		}
		catch (Exception e) {
			log.warn("Unable to load trip history", e);
			return new LoadResult(emptyHistory(accountHash), true, AccountHistory.CURRENT_SCHEMA_VERSION, null);
		}
	}

	/**
	 * The folder's history, or an empty one when there is no folder.
	 *
	 * @param alsoUnreadable a file moved aside as unreadable, or null
	 */
	private LoadResult readFolderOrEmpty(long accountHash, Filepath folder, String alsoUnreadable) throws IOException {
		return folder.isDirectory() ? readFolder(accountHash, folder, alsoUnreadable)
			: new LoadResult(emptyHistory(accountHash), false, AccountHistory.CURRENT_SCHEMA_VERSION, alsoUnreadable);
	}

	private LoadResult readFolder(long accountHash, Filepath folder, String alsoUnreadable) throws IOException {
		HistoryLayout.Loaded loaded = HistoryLayout.read(gson, folder);
		AccountHistory history = loaded.getHistory();
		history.setAccountHash(accountHash);
		boolean backedUp = true;
		if (history.getSchemaVersion() < AccountHistory.CURRENT_SCHEMA_VERSION) {
			backUpAccountFile(folder, history.getSchemaVersion());
			if (history.getSchemaVersion() < FOLDER_BACKUP_BEFORE) {
				backedUp = backUpFolder(accountHash, folder, history);
			}
		}
		// A folder from a newer plugin version is shown but never written to; nor is one that couldn't be backed up
		// before its first write at a schema that adds to its trips
		boolean newer = history.getSchemaVersion() > AccountHistory.CURRENT_SCHEMA_VERSION;
		return new LoadResult(history, newer || !backedUp, history.getSchemaVersion(), unreadable(loaded, alsoUnreadable));
	}

	private static String unreadable(HistoryLayout.Loaded loaded, String alsoUnreadable) {
		List<String> unreadable = new ArrayList<>(loaded.getUnreadable());
		if (alsoUnreadable != null) {
			unreadable.add(0, alsoUnreadable);
		}
		return unreadable.isEmpty() ? null : String.join(", ", unreadable);
	}

	/**
	 * Moves a single-file history (schema 5 and older) into the folder layout. The folder is read back and its trips
	 * checked against the file before the file is renamed to a backup; if anything fails, the file is left as it is
	 * and the history is shown read-only, to be tried again at the next login. A folder that is already there is
	 * never deleted: the file's trips are added to it ({@link #mergeIntoFolder}).
	 */
	private LoadResult migrate(long accountHash, Filepath oldFile, Filepath folder) throws Exception {
		HistoryCodec.Decoded decoded;
		try {
			decoded = HistoryCodec.decode(gson, readString(oldFile));
		}
		catch (JsonParseException e) {
			Filepath backup = directory().joinSegment(fileName(accountHash) + ".corrupt-" + System.currentTimeMillis());
			log.warn("Trip history for this account is unreadable; moving it to {}", backup.getFileName(), e);
			oldFile.moveTo(backup);
			return readFolderOrEmpty(accountHash, folder, backup.getFileName());
		}
		if (decoded == null) {
			// An empty file
			oldFile.delete();
			return readFolderOrEmpty(accountHash, folder, null);
		}

		AccountHistory history = decoded.getHistory();
		history.setAccountHash(accountHash);
		if (decoded.isNewer()) {
			return new LoadResult(history, true, decoded.getSourceVersion(), null);
		}

		if (folder.isDirectory()) {
			return mergeIntoFolder(accountHash, oldFile, folder, decoded);
		}

		try {
			HistoryLayout.write(gson, folder, HistoryLayout.Snapshot.of(history));
			HistoryLayout.Loaded back = HistoryLayout.read(gson, folder);
			if (!back.getUnreadable().isEmpty() || !HistoryLayout.sameTrips(history, back.getHistory())) {
				log.warn("New history folder didn't read back; old file kept, read-only");
				return new LoadResult(history, true, decoded.getSourceVersion(), null);
			}
			Filepath backup = directory().joinSegment(fileName(accountHash) + ".v" + decoded.getSourceVersion()
				+ "-backup-" + BACKUP_STAMP.format(LocalDateTime.now()));
			oldFile.moveTo(backup);
			pruneBackups(accountHash);
			log.info("History moved from schema {} to {}; old file kept as {}",
				decoded.getSourceVersion(), AccountHistory.CURRENT_SCHEMA_VERSION, backup.getFileName());
		}
		catch (Exception e) {
			log.warn("Couldn't move history to a folder; old file kept, read-only", e);
			return new LoadResult(history, true, decoded.getSourceVersion(), null);
		}
		return new LoadResult(history, false, decoded.getSourceVersion(), null);
	}

	/**
	 * A single-file history beside a folder: an older build of the plugin ran and started a file again, a backup was
	 * put back, or a move into the folder didn't finish. Either may hold trips the other lacks, so nothing in the
	 * folder is deleted: the file's trips that the folder doesn't have (by id) are added to it, and where the folder
	 * has no saved data for a boss (goal, egg pops, polish tallies) the file's is used. The folder is read back and
	 * checked before the file is renamed to a backup; if anything fails both are left as they are and the history is
	 * shown read-only, to be tried again at the next login. Backups aren't pruned here: the file may be a nearly
	 * empty one that would push out a real backup.
	 */
	private LoadResult mergeIntoFolder(long accountHash, Filepath oldFile, Filepath folder, HistoryCodec.Decoded decoded) {
		AccountHistory fromFile = decoded.getHistory();
		HistoryLayout.Loaded loaded;
		try {
			loaded = HistoryLayout.read(gson, folder);
		}
		catch (Exception e) {
			log.warn("Couldn't read the history folder; both kept, read-only", e);
			return new LoadResult(fromFile, true, decoded.getSourceVersion(), null);
		}

		AccountHistory merged = loaded.getHistory();
		merged.setAccountHash(accountHash);
		int folderVersion = merged.getSchemaVersion();
		String unreadable = unreadable(loaded, null);
		if (folderVersion > AccountHistory.CURRENT_SCHEMA_VERSION) {
			// Written by a newer plugin version: shown, never written to, and the file is left alone
			return new LoadResult(merged, true, folderVersion, unreadable);
		}

		Set<String> added = HistoryMerge.addMissing(merged, fromFile, loaded.getAccountBosses());
		try {
			if (folderVersion < AccountHistory.CURRENT_SCHEMA_VERSION) {
				backUpAccountFile(folder, folderVersion);
			}
			HistoryLayout.write(gson, folder, HistoryLayout.Snapshot.of(merged));
			HistoryLayout.Loaded back = HistoryLayout.read(gson, folder);
			if (!back.getUnreadable().isEmpty() || !HistoryLayout.sameTrips(merged, back.getHistory())) {
				log.warn("History folder didn't read back after merging; both kept"
					+ " (read-only this session)");
				return new LoadResult(merged, true, folderVersion, unreadable);
			}
			Filepath backup = directory().joinSegment(fileName(accountHash) + ".v" + decoded.getSourceVersion()
				+ "-backup-" + BACKUP_STAMP.format(LocalDateTime.now()));
			oldFile.moveTo(backup);
			log.info("Merged an older history file: {} trips added;"
				+ " the file is kept as {}", added.size(), backup.getFileName());
		}
		catch (Exception e) {
			log.warn("Couldn't merge an older history file; both kept, read-only", e);
			return new LoadResult(merged, true, folderVersion, unreadable);
		}
		return new LoadResult(merged, false, folderVersion, unreadable, added, decoded.getSourceVersion());
	}

	/**
	 * A folder from an older schema is first written at the current one on the next save: its account file (the
	 * only file whose layout changes between folder schemas) is kept beside it as "account.json.vN-backup", once.
	 */
	private static void backUpAccountFile(Filepath folder, int version) throws IOException {
		Filepath account = folder.joinSegment(HistoryLayout.ACCOUNT_FILE);
		Filepath backup = folder.joinSegment(HistoryLayout.ACCOUNT_FILE + ".v" + version + "-backup");
		if (account.exists() && !backup.exists()) {
			account.copyTo(backup);
			log.info("History at schema {}: account file kept as {}, now {}",
				version, backup.getFileName(), AccountHistory.CURRENT_SCHEMA_VERSION);
		}
	}

	/**
	 * Schemas 8, 9 and 10 add fields to trips, kills and bosses, so month files are written with data an older build doesn't know. Before a
	 * folder from an earlier schema is first written, all of it is copied beside it as "history-N.vM-backup" (not
	 * inside it: every subfolder there is a boss), read back, and its trips counted against the ones just loaded.
	 * Done once: an existing backup is left alone.
	 *
	 * @return false if the copy couldn't be made or doesn't hold every trip; the history is then read-only this session
	 */
	private boolean backUpFolder(long accountHash, Filepath folder, AccountHistory history) {
		String name = folderName(accountHash) + ".v" + history.getSchemaVersion() + "-backup";
		try {
			Filepath backup = directory().joinSegment(name);
			if (backup.exists()) {
				return true;
			}
			// Copied under another name first, so a copy that stopped halfway is never taken for the backup
			Filepath partial = directory().joinSegment(name + ".tmp");
			if (partial.exists()) {
				partial.deleteRecursively();
			}
			HistoryLayout.copyFolder(folder, partial);
			int copied = tripCount(HistoryLayout.read(gson, partial).getHistory());
			int loaded = tripCount(history);
			if (copied != loaded) {
				log.warn("History backup holds {} trips, not {}; not saving this session",
					copied, loaded);
				return false;
			}
			partial.moveTo(backup);
			log.info("History at schema {}: copy kept as {}, now {}",
				history.getSchemaVersion(), name, AccountHistory.CURRENT_SCHEMA_VERSION);
			return true;
		}
		catch (Exception e) {
			log.warn("Unable to back up the trip history folder as {}; nothing will be written this session", name, e);
			return false;
		}
	}

	private static int tripCount(AccountHistory history) {
		return history.getBosses().values().stream().mapToInt(boss -> boss.getTrips().size()).sum();
	}

	/**
	 * Keeps the newest {@link #KEPT_BACKUPS} migration backups of this account's history (".vN-backup-"); other
	 * files, such as unreadable histories moved aside, are never touched.
	 */
	private void pruneBackups(long accountHash) throws Exception {
		List<String> names;
		try (Stream<Filepath> files = directory().walk(1)) {
			names = files.map(Filepath::getFileName).collect(Collectors.toList());
		}
		// Only the migration backups among them are ever deleted
		for (String name : backupsToDelete(fileName(accountHash), names)) {
			directory().joinSegment(name).deleteIfExists();
			log.debug("Deleted old history backup {}", name);
		}
	}

	static boolean isMigrationBackup(String historyFile, String name) {
		return name.startsWith(historyFile + ".v") && name.contains("-backup-");
	}

	/**
	 * @return the migration backups beyond the newest {@link #KEPT_BACKUPS}, by the date and time in their names
	 */
	static List<String> backupsToDelete(String historyFile, List<String> names) {
		List<String> backups = names.stream()
			.filter(n -> isMigrationBackup(historyFile, n))
			.sorted(Comparator.comparing((String n) -> n.substring(n.indexOf("-backup-"))).reversed())
			.collect(Collectors.toList());
		return backups.size() <= KEPT_BACKUPS ? Collections.emptyList() : backups.subList(KEPT_BACKUPS, backups.size());
	}

	private static String readString(Filepath file) throws IOException {
		try (InputStream in = file.openInputStream()) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	private Filepath directory() throws Exception {
		if (directory == null) {
			Filepath resolved = directorySupplier.call();
			resolved.createDirectories();
			directory = resolved;
		}
		return directory;
	}

	private static String fileName(long accountHash) {
		return "history-" + accountHash + ".json";
	}

	private static String folderName(long accountHash) {
		return "history-" + accountHash;
	}

	private static AccountHistory emptyHistory(long accountHash) {
		AccountHistory history = new AccountHistory();
		history.setAccountHash(accountHash);
		return history;
	}

	@Value
	@AllArgsConstructor
	public static class LoadResult {
		AccountHistory history;
		/**
		 * True if the file must not be overwritten (newer schema, or it could not be read).
		 */
		boolean readOnly;
		/**
		 * Schema version of the file as read; the current version for a new history.
		 */
		int sourceVersion;
		/**
		 * The names unreadable history files were moved to (their readable trips were kept), or null.
		 */
		String corruptBackup;
		/**
		 * Ids of trips added from an older single-file history found beside the folder; empty otherwise.
		 */
		Set<String> addedFromOldFile;
		/**
		 * Schema version of that file as read; 0 if there was none.
		 */
		int oldFileVersion;

		public LoadResult(AccountHistory history, boolean readOnly, int sourceVersion, String corruptBackup) {
			this(history, readOnly, sourceVersion, corruptBackup, Collections.emptySet(), 0);
		}
	}
}
