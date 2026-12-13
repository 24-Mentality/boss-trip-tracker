package com.bosstriptracker.persistence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.boss.MaggotKingBoss;
import com.bosstriptracker.model.AccountHistory;
import com.bosstriptracker.model.BossHistory;
import com.bosstriptracker.model.CollectionLogSnapshot;
import com.bosstriptracker.model.DeathRecord;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.ProfitGoal;
import com.bosstriptracker.model.Trip;
import com.google.gson.Gson;
import net.runelite.api.gameval.ItemID;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.runelite.client.util.Filepath;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class HistoryLayoutTest
{
	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private final Gson gson = new Gson();
	private AccountHistory history;
	private Path root;
	private Filepath folder;

	@Before
	public void load() throws Exception
	{
		history = HistoryCodec.decode(gson, Fixtures.historyV1()).getHistory();
		root = temp.getRoot().toPath().resolve("history-42");
		folder = Filepath.Unchecked.getRooted(temp.getRoot().toPath()).joinSegment("history-42");
	}

	@Test
	public void writesAndReadsBackEveryTrip() throws Exception
	{
		HistoryLayout.write(gson, folder, HistoryLayout.Snapshot.of(history));
		HistoryLayout.Loaded loaded = HistoryLayout.read(gson, folder);

		assertTrue(loaded.getUnreadable().isEmpty());
		assertEquals(json(history), json(loaded.getHistory()));
		// Finished trips by month, the open one apart
		assertTrue(Files.exists(root.resolve(HistoryLayout.ACCOUNT_FILE)));
		assertTrue(Files.exists(root.resolve(HistoryLayout.OPEN_TRIPS_FILE)));
		assertEquals(2, monthLines(MaggotKingBoss.ID));
	}

	@Test
	public void aMonthIsWrittenAgainWithoutADeletedTrip() throws Exception
	{
		HistoryLayout.write(gson, folder, HistoryLayout.Snapshot.of(history));
		BossHistory boss = history.getBosses().get(MaggotKingBoss.ID);
		Trip deleted = boss.getTrips().remove(0);

		HistoryLayout.write(gson, folder, snapshot(MaggotKingBoss.ID, HistoryLayout.month(deleted), boss.getTrips()));
		AccountHistory back = HistoryLayout.read(gson, folder).getHistory();
		assertEquals(boss.getTrips().size(), back.getBosses().get(MaggotKingBoss.ID).getTrips().size());
		assertFalse(back.getBosses().get(MaggotKingBoss.ID).getTrips().stream().anyMatch(t -> t.getId().equals(deleted.getId())));

		// A month with no trips left has no file
		HistoryLayout.write(gson, folder, snapshot(MaggotKingBoss.ID, HistoryLayout.month(deleted), Collections.emptyList()));
		assertEquals(0, monthLines(MaggotKingBoss.ID));
	}

	@Test
	public void aTripInItsMonthAndStillOpenIsLoadedOnce() throws Exception
	{
		HistoryLayout.write(gson, folder, HistoryLayout.Snapshot.of(history));
		// It ended and its month was written, but the client closed before the open trips were
		Trip open = history.getBosses().get(MaggotKingBoss.ID).getTrips().stream().filter(Trip::isOpen).findFirst().get();
		Trip ended = open.copy();
		ended.setEndedAt(open.getStartedAt() + 1000);
		List<Trip> month = new ArrayList<>();
		for (Trip trip : history.getBosses().get(MaggotKingBoss.ID).getTrips())
		{
			if (!trip.isOpen() && HistoryLayout.month(trip).equals(HistoryLayout.month(ended)))
			{
				month.add(trip);
			}
		}
		month.add(ended);
		Map<String, Map<String, List<Trip>>> months = new LinkedHashMap<>();
		months.computeIfAbsent(MaggotKingBoss.ID, k -> new LinkedHashMap<>()).put(HistoryLayout.month(ended), month);
		Path openFile = root.resolve(HistoryLayout.OPEN_TRIPS_FILE);
		byte[] openTrips = Files.readAllBytes(openFile);
		HistoryLayout.write(gson, folder, new HistoryLayout.Snapshot(HistoryLayout.accountWithoutTrips(history), months,
			Collections.emptyList()));
		Files.write(openFile, openTrips);

		List<Trip> loaded = HistoryLayout.read(gson, folder).getHistory().getBosses().get(MaggotKingBoss.ID).getTrips();
		assertEquals(1, loaded.stream().filter(t -> t.getId().equals(open.getId())).count());
		assertFalse(loaded.stream().filter(t -> t.getId().equals(open.getId())).findFirst().get().isOpen());
	}

	@Test
	public void aDamagedLineKeepsTheRestOfItsMonth() throws Exception
	{
		HistoryLayout.write(gson, folder, HistoryLayout.Snapshot.of(history));
		Path month = monthFiles(MaggotKingBoss.ID).get(0);
		long before = Files.readAllLines(month).size();
		Files.write(month, "{\"id\": \"broken\", \"kills\": [\n".getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);

		HistoryLayout.Loaded loaded = HistoryLayout.read(gson, folder);

		assertEquals(1, loaded.getUnreadable().size());
		assertEquals(3, loaded.getHistory().getBosses().get(MaggotKingBoss.ID).getTrips().size());
		// The damaged file is kept aside and written back clean
		assertEquals(before, Files.readAllLines(month).size());
		assertTrue(HistoryLayout.read(gson, folder).getUnreadable().isEmpty());
		try (Stream<Path> files = Files.list(month.getParent()))
		{
			assertTrue(files.anyMatch(f -> f.getFileName().toString().contains(".corrupt-")));
		}
	}

	@Test
	public void anUnreadableAccountFileKeepsTheTrips() throws Exception
	{
		HistoryLayout.write(gson, folder, HistoryLayout.Snapshot.of(history));
		Files.write(root.resolve(HistoryLayout.ACCOUNT_FILE), "{not json".getBytes(StandardCharsets.UTF_8));

		HistoryLayout.Loaded loaded = HistoryLayout.read(gson, folder);

		assertEquals(1, loaded.getUnreadable().size());
		assertEquals(3, loaded.getHistory().getBosses().get(MaggotKingBoss.ID).getTrips().size());
	}

	/**
	 * Schema 7: a boss's Collection Log page is kept in the account file and comes back the same.
	 */
	@Test
	public void theCollectionLogPageRoundTrips() throws Exception
	{
		CollectionLogSnapshot page = new CollectionLogSnapshot();
		page.setReadAt(1_761_200_000_000L);
		page.getItems().put(ItemID.ELDER_VENATOR_FANG, 6);
		page.getCounts().put("Maggot King kills", 1_007);
		history.getBosses().get(MaggotKingBoss.ID).setCollectionLog(page);

		HistoryLayout.write(gson, folder, HistoryLayout.Snapshot.of(history));
		HistoryLayout.Loaded loaded = HistoryLayout.read(gson, folder);

		CollectionLogSnapshot back = loaded.getHistory().getBosses().get(MaggotKingBoss.ID).getCollectionLog();
		assertEquals(gson.toJson(page), gson.toJson(back));
		assertEquals(6, back.count(ItemID.ELDER_VENATOR_FANG));
		assertEquals(0, back.count(ItemID.CRIMSON_KISTEN));
		assertEquals(AccountHistory.CURRENT_SCHEMA_VERSION, loaded.getHistory().getSchemaVersion());
		assertTrue(new String(Files.readAllBytes(root.resolve(HistoryLayout.ACCOUNT_FILE)), StandardCharsets.UTF_8)
			.contains("\"collectionLog\""));
	}

	@Test
	public void copiesAreComplete()
	{
		for (Trip trip : history.getBosses().get(MaggotKingBoss.ID).getTrips())
		{
			assertEquals(gson.toJson(trip), gson.toJson(trip.copy()));
		}
		BossHistory boss = history.getBosses().get(MaggotKingBoss.ID);
		BossHistory meta = boss.withoutTrips();
		meta.setTrips(boss.getTrips());
		assertEquals(gson.toJson(boss), gson.toJson(meta));
	}

	/**
	 * Everything schema 8 added survives a copy, a write and a read.
	 */
	@Test
	public void schema8FieldsAreCopiedAndRoundTrip() throws Exception
	{
		BossHistory boss = history.getBosses().get(MaggotKingBoss.ID);
		Trip trip = boss.getTrips().get(0);
		trip.setTags(new java.util.ArrayList<>(java.util.Arrays.asList("learner", "max mage")));
		trip.setWeaponHits(new LinkedHashMap<>(Map.of(31113, 212)));
		trip.setCarriedIn(new LinkedHashMap<>(Map.of(13441, 12L)));
		trip.setSplitSize(4);
		Kill kill = trip.getKills().get(0);
		kill.setTeamDrops(new java.util.ArrayList<>(Collections.singletonList(new ItemEntry(22486, 1, 1_500_000_000))));
		// Schema 9
		kill.setLootShare(0.32);
		kill.setMvp(true);
		// Schema 10
		kill.setLostUniques(new java.util.ArrayList<>(Collections.singletonList(28936)));
		boss.setPastLostUniques(new LinkedHashMap<>(Map.of(28939, 1)));
		DeathRecord death = new DeathRecord();
		death.setAt(trip.getStartedAt() + 1000);
		death.setAttemptSupplyCost(54_321L);
		trip.getDeaths().add(death);
		CollectionLogSnapshot page = new CollectionLogSnapshot();
		page.setReadAt(5);
		page.setMissing(new java.util.ArrayList<>(java.util.Arrays.asList(31088, 31099)));
		boss.setCollectionLog(page);
		ProfitGoal goal = new ProfitGoal();
		goal.setTargetGp(250_000_000);
		goal.setItemId(22486);
		goal.setStartedAt(7);
		history.setProfitGoal(goal);

		assertEquals(gson.toJson(trip), gson.toJson(trip.copy()));
		assertEquals(gson.toJson(kill), gson.toJson(kill.copy()));
		assertEquals(gson.toJson(death), gson.toJson(death.copy()));
		assertEquals(gson.toJson(page), gson.toJson(page.copy()));
		assertEquals(gson.toJson(goal), gson.toJson(goal.copy()));
		BossHistory meta = boss.withoutTrips();
		meta.setTrips(boss.getTrips());
		assertEquals(gson.toJson(boss), gson.toJson(meta));
		assertEquals(gson.toJson(goal), gson.toJson(HistoryLayout.accountWithoutTrips(history).getProfitGoal()));
		// A copy shares nothing with what it was made from
		trip.copy().getTags().add("changed");
		trip.copy().getWeaponHits().put(1, 1);
		assertEquals(2, trip.getTags().size());
		assertEquals(1, trip.getWeaponHits().size());

		HistoryLayout.write(gson, folder, HistoryLayout.Snapshot.of(history));
		AccountHistory loaded = HistoryLayout.read(gson, folder).getHistory();

		assertEquals(json(history), json(loaded));
		Trip same = loaded.getBosses().get(MaggotKingBoss.ID).getTrips().stream()
			.filter(t -> t.getId().equals(trip.getId())).findFirst().get();
		assertEquals(java.util.Arrays.asList("learner", "max mage"), same.getTags());
		assertEquals(Integer.valueOf(212), same.getWeaponHits().get(31113));
		assertEquals(Long.valueOf(12), same.getCarriedIn().get(13441));
		// Kept in the file though splits are gone
		assertEquals(1, same.getKills().get(0).getTeamDrops().size());
		assertEquals(0.32, same.getKills().get(0).getLootShare(), 1e-12);
		assertEquals(Boolean.TRUE, same.getKills().get(0).getMvp());
		assertEquals(Collections.singletonList(28936), same.getKills().get(0).getLostUniques());
		assertEquals(Integer.valueOf(1), loaded.getBosses().get(MaggotKingBoss.ID).getPastLostUniques().get(28939));
		assertEquals(Collections.singletonList(28936), trip.copy().getKills().get(0).getLostUniques());
		assertEquals(250_000_000, loaded.getProfitGoal().getTargetGp());
	}

	/**
	 * A trip with none of schema 8's fields is written without them: the line is what schema 7 wrote.
	 */
	@Test
	public void emptySchema8FieldsStayOutOfTheFile()
	{
		Trip trip = history.getBosses().get(MaggotKingBoss.ID).getTrips().get(0);
		String line = gson.toJson(trip);
		for (String field : new String[]{"tags", "weaponHits", "carriedIn", "splitSize", "teamDrops", "attemptSupplyCost",
			"missing", "profitGoal"})
		{
			assertFalse(field, line.contains("\"" + field + "\""));
			assertFalse(field, gson.toJson(HistoryLayout.accountWithoutTrips(history)).contains("\"" + field + "\""));
		}
		assertNull(trip.getTags());
		assertNull(trip.getKills().get(0).getTeamDrops());
	}

	private HistoryLayout.Snapshot snapshot(String bossId, String month, List<Trip> trips)
	{
		List<Trip> inMonth = trips.stream().filter(t -> !t.isOpen() && HistoryLayout.month(t).equals(month))
			.collect(Collectors.toList());
		Map<String, Map<String, List<Trip>>> months = new LinkedHashMap<>();
		months.computeIfAbsent(bossId, k -> new LinkedHashMap<>()).put(month, inMonth);
		List<HistoryLayout.OpenTrip> open = trips.stream().filter(Trip::isOpen)
			.map(t -> new HistoryLayout.OpenTrip(bossId, t)).collect(Collectors.toList());
		return new HistoryLayout.Snapshot(HistoryLayout.accountWithoutTrips(history), months, open);
	}

	private List<Path> monthFiles(String bossId) throws Exception
	{
		Path bossFolder = root.resolve(bossId);
		if (!Files.isDirectory(bossFolder))
		{
			return Collections.emptyList();
		}
		try (Stream<Path> files = Files.list(bossFolder))
		{
			return files.filter(f -> f.getFileName().toString().endsWith(".jsonl")).sorted().collect(Collectors.toList());
		}
	}

	private int monthLines(String bossId) throws Exception
	{
		int lines = 0;
		for (Path file : monthFiles(bossId))
		{
			lines += Files.readAllLines(file).size();
		}
		return lines;
	}

	private String json(AccountHistory history)
	{
		assertNotNull(history);
		return gson.toJson(history);
	}
}
