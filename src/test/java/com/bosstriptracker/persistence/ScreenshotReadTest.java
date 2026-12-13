package com.bosstriptracker.persistence;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import com.bosstriptracker.model.ScreenshotLog;
import com.google.common.util.concurrent.MoreExecutors;
import com.google.gson.Gson;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import net.runelite.client.util.Filepath;
import net.runelite.api.gameval.ItemID;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ScreenshotReadTest
{
	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private Path dotRunelite;
	private HistoryStore store;

	@Before
	public void setUp() throws Exception
	{
		dotRunelite = temp.newFolder(".runelite").toPath();
		Path pluginData = Files.createDirectories(dotRunelite.resolve("plugin-data/boss-trip-tracker"));
		store = new HistoryStore(new Gson(), () -> Filepath.Unchecked.getRooted(pluginData), MoreExecutors.newDirectExecutorService());
		// Two characters' screenshots: only the logged-in one's are read
		shot("24 Mentality", "Boss Kills", "Vorkath(4342) 2026-12-07_13-05-22.png");
		shot("24 Mentality", "Collection Log", "Collection log (Vorkath's head) 2026-12-07_13-05-30.png");
		shot("Other Name", "Boss Kills", "Zulrah(10) 2026-12-07_13-05-22.png");
	}

	private void shot(String character, String folder, String name) throws Exception
	{
		Path dir = Files.createDirectories(dotRunelite.resolve("screenshots").resolve(character).resolve(folder));
		Files.createFile(dir.resolve(name));
	}

	private ScreenshotLog read(Path picked, String player)
	{
		AtomicReference<ScreenshotLog> result = new AtomicReference<>();
		store.readScreenshots(42, Filepath.Unchecked.getRooted(picked), "rsprofile.main", player, result::set);
		return result.get();
	}

	@Test
	public void findsTheCharactersScreenshotsFromWhicheverFolderIsPicked()
	{
		for (Path picked : new Path[]{dotRunelite, dotRunelite.resolve("screenshots"), dotRunelite.resolve("screenshots/24 Mentality")})
		{
			ScreenshotLog log = read(picked, "24 Mentality");
			assertNotNull(picked.toString(), log);
			assertEquals(1, log.getKills().size());
			assertArrayEquals(new int[]{1, 4342, 4342}, log.killsIn(day -> true).get("Vorkath"));
			assertEquals(1, log.slotsIn(day -> true).size());
		}
	}

	@Test
	public void anotherCharactersFolderCannotReplaceTheActiveImport()
	{
		read(dotRunelite, "24 Mentality");
		Path other = dotRunelite.resolve("screenshots/Other Name");
		assertNull(read(other, "24 Mentality"));
		assertNull(read(other, null));
		AtomicReference<ScreenshotLog> saved = new AtomicReference<>();
		store.loadScreenshots(42, saved::set);
		assertEquals(java.util.Set.of("Vorkath"), saved.get().getKills().keySet());
	}

	@Test
	public void keepsWhatWasReadForTheNextLogin()
	{
		read(dotRunelite, "24 Mentality");
		AtomicReference<ScreenshotLog> loaded = new AtomicReference<>();
		store.loadScreenshots(42, loaded::set);
		assertArrayEquals(new int[]{1, 4342, 4342}, loaded.get().killsIn(day -> true).get("Vorkath"));
	}

	@Test
	public void findsNothingWithoutTheCharactersName()
	{
		// Without a name it can't tell the characters apart, so it reads neither
		assertNull(read(dotRunelite, null));
		assertNull(read(dotRunelite, "Nobody"));
	}

	@Test
	public void readsOnlyThisAccountsNpcAndEventLogsAndIgnoresBadAndDuplicateLines() throws Exception
	{
		String kill = "{\"name\":\"Vorkath\",\"date\":\"Dec 7, 2026, 1:08:28 PM\",\"killCount\":4342,"
			+ "\"drops\":[{\"id\":" + ItemID.DRAGON_BONES_SUPERIOR + ",\"quantity\":2,\"price\":18000}]}";
		for (String path : new String[]{"42/player", "42/pickpocket", "42/unknown", "43/npc"})
		{
			Files.writeString(Files.createDirectories(dotRunelite.resolve("loots/" + path)).resolve("bad.log"),
				kill.replace("Vorkath", "Other"));
		}
		Path npc = Files.createDirectories(dotRunelite.resolve("loots/42/npc"));
		Files.writeString(npc.resolve("vorkath.log"), "null\n{\n" + kill.replace("Dec", "Foo") + "\n" + kill + "\n" + kill);
		Files.writeString(Files.createDirectories(dotRunelite.resolve("loots/42/event")).resolve("raid.log"),
			kill.replace("Vorkath", "Theatre of Blood").replace("Dec 7, 2026", "Jul 31, 2025"));
		assertEquals(0, read(dotRunelite.resolve("screenshots"), "24 Mentality").getLoot().size());
		assertEquals(2, read(dotRunelite, "24 Mentality").getLoot().size());
		AtomicReference<ScreenshotLog> loaded = new AtomicReference<>();
		store.loadScreenshots(42, loaded::set);
		ScreenshotLog.Loot loot = loaded.get().getLoot().get("Vorkath").get("2026-12");
		assertEquals(1, loot.getKills());
		assertEquals(36_000L, loot.getItems().get(ItemID.DRAGON_BONES_SUPERIOR).getValue());
		assertEquals(1, loaded.get().getLoot().get("Theatre of Blood").get("2025-07").getKills());
	}

	@Test
	public void olderIndexesStillWorkAndAreBackedUpOnRefresh() throws Exception
	{
		Path index = dotRunelite.resolve("plugin-data/boss-trip-tracker/screenshots-42.json");
		String old = "{\"version\":2,\"kills\":{\"Yama\":{\"2026-08-21\":[1,19,19]}}}";
		Files.writeString(index, old);
		AtomicReference<ScreenshotLog> loaded = new AtomicReference<>();
		store.loadScreenshots(42, loaded::set);
		assertEquals(ScreenshotLog.VERSION, loaded.get().getVersion());
		assertArrayEquals(new int[]{1, 19, 19}, loaded.get().killsIn(day -> true).get("Yama"));
		assertEquals(0, loaded.get().getLoot().size());
		assertEquals(0, loaded.get().getDrops().size());
		read(dotRunelite, "24 Mentality");
		assertEquals(old, Files.readString(index.resolveSibling("screenshots-42.json.bak")));
	}

	@Test
	public void importsOnlyMatchingProfileAndAccountFromDatedBackups() throws Exception
	{
		String loot = "{\"first\":1,\"last\":2,\"kills\":25,\"drops\":[" + ItemID.BANDOS_SKIRT + ",1]}\n";
		String profile = "rsprofile.rsprofile.main.accountHash=42\n"
			+ "loottracker.rsprofile.main.drops_NPC_General\\ Graardor=" + loot
			+ "loottracker.rsprofile.other.drops_NPC_Zulrah=" + loot
			+ "loottracker.rsprofile.main.drops_PLAYER_Other=" + loot
			+ "loottracker.rsprofile.main.drops_EVENT_Bad={\n";
		for (String folder : new String[]{"profiles2", "profiles2-backup-20261211", "profiles2-backup-20261212"})
		{
			Path file = Files.createDirectories(dotRunelite.resolve(folder)).resolve("$rsprofile--1.properties");
			Files.writeString(file, folder.endsWith("12") ? profile.replace("=42", "=43") : profile);
		}
		assertEquals(0, read(dotRunelite.resolve("screenshots"), "24 Mentality").getBackups().size());
		assertEquals(1, read(dotRunelite, "24 Mentality").getBackups().size());
		AtomicReference<ScreenshotLog> result = new AtomicReference<>();
		store.loadScreenshots(42, result::set);
		assertEquals("rsprofile.main", result.get().getBackupProfile());
		var old = result.get().getBackups().get("drops_NPC_General Graardor");
		assertEquals(1, old.size());
		assertEquals(25, old.get(0).getKills());
		assertEquals(Integer.valueOf(1), old.get(0).dropMap(id -> id).get(ItemID.BANDOS_SKIRT));
	}

	@Test
	public void versionThreeIndexAndEarlierBackupSurviveRefresh() throws Exception
	{
		Path index = dotRunelite.resolve("plugin-data/boss-trip-tracker/screenshots-42.json");
		String old = "{\"version\":3,\"loot\":{\"Yama\":{\"2026-08\":{\"kills\":28}}}}";
		Files.writeString(index, old);
		Path backup = index.resolveSibling("screenshots-42.json.bak");
		Files.writeString(backup, "earlier");
		AtomicReference<ScreenshotLog> loaded = new AtomicReference<>();
		store.loadScreenshots(42, loaded::set);
		assertEquals(28, loaded.get().getLoot().get("Yama").get("2026-08").getKills());
		assertEquals(0, loaded.get().getBackups().size());
		read(dotRunelite, "24 Mentality");
		assertEquals(old, Files.readString(index.resolveSibling("screenshots-42.json.v3.bak")));
		assertEquals("earlier", Files.readString(backup));
	}

	@Test
	public void refreshPreservesVersionFourAndDeduplicatesBonusLootOnReload() throws Exception
	{
		Path index = dotRunelite.resolve("plugin-data/boss-trip-tracker/screenshots-42.json");
		String old = "{\"version\":4,\"loot\":{\"Vorkath\":{\"2026-12\":{\"kills\":2}}}}";
		Files.writeString(index, old);
		Files.writeString(index.resolveSibling("screenshots-42.json.bak"), "first");
		Files.writeString(index.resolveSibling("screenshots-42.json.v3.bak"), "third");
		AtomicReference<ScreenshotLog> loaded = new AtomicReference<>();
		store.loadScreenshots(42, loaded::set);
		assertEquals(2, loaded.get().getLoot().get("Vorkath").get("2026-12").getKills());
		String row = "{\"name\":\"Vorkath\",\"date\":\"Dec 7, 2026, 1:08:28 PM\",\"killCount\":90,"
			+ "\"drops\":[{\"id\":" + ItemID.DRAGON_BONES_SUPERIOR + ",\"quantity\":2,\"price\":18000}]}";
		Files.writeString(Files.createDirectories(dotRunelite.resolve("loots/42/npc")).resolve("vorkath.log"),
			row + "\n" + row.replace(":28 PM", ":29 PM").replace("quantity\":2", "quantity\":1"));
		read(dotRunelite, "24 Mentality");
		store.loadScreenshots(42, loaded::set);
		assertEquals(ScreenshotLog.VERSION, loaded.get().getVersion());
		ScreenshotLog.Loot loot = loaded.get().getLoot().get("Vorkath").get("2026-12");
		assertEquals(1, loot.getKills());
		assertEquals(3, loot.getItems().get(ItemID.DRAGON_BONES_SUPERIOR).getQuantity());
		assertEquals(old, Files.readString(index.resolveSibling("screenshots-42.json.v4.bak")));
		assertEquals("third", Files.readString(index.resolveSibling("screenshots-42.json.v3.bak")));
	}

	@Test
	public void versionFiveCanBeRefreshedWithoutLosingThePreviousIndex() throws Exception
	{
		Path index = dotRunelite.resolve("plugin-data/boss-trip-tracker/screenshots-42.json");
		String old = "{\"version\":5,\"kills\":{\"Vorkath\":{\"2026-12-01\":[1,77,77]}}}";
		Files.writeString(index, old);
		for (String suffix : new String[]{".bak", ".v3.bak", ".v4.bak"})
		{
			Files.writeString(index.resolveSibling(index.getFileName() + suffix), "older");
		}
		AtomicReference<ScreenshotLog> loaded = new AtomicReference<>();
		store.loadScreenshots(42, loaded::set);
		assertEquals(77, loaded.get().killsIn(day -> true).get("Vorkath")[2]);
		read(dotRunelite, "24 Mentality");
		assertEquals(old, Files.readString(index.resolveSibling(index.getFileName() + ".v5.bak")));
		assertEquals(6, new Gson().fromJson(Files.readString(index), ScreenshotLog.class).getVersion());
	}

	@Test
	public void valuableDropsAloneCanBeImported() throws Exception
	{
		shot("Third", "Valuable Drops", "Valuable drop Uncut onyx (2,139,981 coins) 2026-12-12_00-22-00.png");
		assertEquals(2_139_981L, read(dotRunelite, "Third").getDrops().get(0).getValue());
	}
}
