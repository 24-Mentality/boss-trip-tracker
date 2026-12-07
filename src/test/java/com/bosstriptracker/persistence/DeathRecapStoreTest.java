package com.bosstriptracker.persistence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.model.DeathRecap;
import com.bosstriptracker.model.DeathRecap.HitKind;
import com.google.common.util.concurrent.MoreExecutors;
import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.runelite.client.util.Filepath;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class DeathRecapStoreTest
{
	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private final Gson gson = new Gson();
	private Path root;
	private DeathRecapStore store;

	@Before
	public void setUp()
	{
		root = temp.getRoot().toPath();
		store = new DeathRecapStore(gson, () -> Filepath.Unchecked.getRooted(root), MoreExecutors.newDirectExecutorService());
	}

	@Test
	public void aRecapReadsBackAsItWasWritten() throws Exception
	{
		DeathRecap recap = recap(1_796_000_000_000L);
		store.save(42, recap);

		Path file = root.resolve("death-recaps-42").resolve("recap-1796000000000.json");
		assertTrue(Files.exists(file));
		// Beside the history folder, never in it
		assertFalse(Files.exists(root.resolve("history-42")));
		String json = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
		assertTrue(json, json.contains("\"version\":1"));
		assertTrue(json, json.contains("\"kind\":\"DAMAGE\""));

		List<DeathRecap> loaded = load(42);
		assertEquals(1, loaded.size());
		assertEquals(recap, loaded.get(0));
		// Another account has none
		assertTrue(load(43).isEmpty());
	}

	@Test
	public void onlyTheNewestTwentyAreKeptWithTheirReplays() throws Exception
	{
		Path folder = root.resolve("death-recaps-42");
		for (int i = 1; i <= 23; i++)
		{
			store.save(42, recap(1_000L * i));
			// Each death had a replay
			Files.write(folder.resolve("recap-" + 1_000L * i + ".gif"), new byte[]{1});
		}
		List<DeathRecap> loaded = load(42);
		assertEquals(DeathRecapStore.KEEP, loaded.size());
		// Oldest first: 4 to 23
		assertEquals(4_000L, loaded.get(0).getDiedAt());
		assertEquals(23_000L, loaded.get(19).getDiedAt());
		try (Stream<Path> files = Files.list(folder))
		{
			List<String> names = files.map(path -> path.getFileName().toString()).collect(Collectors.toList());
			assertEquals(names.toString(), 40, names.size());
			assertFalse(names.contains("recap-3000.json"));
			assertFalse(names.contains("recap-3000.gif"));
			assertTrue(names.contains("recap-4000.gif"));
		}
	}

	@Test
	public void aDeletedTripsRecapsGoWithTheirReplays() throws Exception
	{
		store.save(42, recap(1_000L));
		store.save(42, recap(2_000L));
		Path folder = root.resolve("death-recaps-42");
		Files.write(folder.resolve("recap-1000.gif"), new byte[]{1});
		store.delete(42, Arrays.asList(1_000L, 3_000L));
		assertFalse(Files.exists(folder.resolve("recap-1000.json")));
		assertFalse(Files.exists(folder.resolve("recap-1000.gif")));
		assertEquals(1, load(42).size());
		assertEquals(2_000L, load(42).get(0).getDiedAt());
	}

	@Test
	public void replaysSavedWithRecapsAreFoundAgain() throws Exception
	{
		store.save(42, recap(1_000L));
		store.save(42, recap(2_000L));
		Path folder = root.resolve("death-recaps-42");
		Files.write(folder.resolve("recap-2000.gif"), new byte[]{1});
		// A replay whose recap is gone belongs to nothing
		Files.write(folder.resolve("recap-3000.gif"), new byte[]{1});
		java.util.Map<Long, String> found = new java.util.HashMap<>();
		store.load(42, (recaps, replays) -> found.putAll(replays));
		assertEquals(java.util.Collections.singleton(2_000L), found.keySet());
		assertTrue(found.get(2_000L), found.get(2_000L).endsWith("recap-2000.gif"));
		assertEquals(folder.resolve("recap-2000.gif").toString(), store.replayFile(42, 2_000L).toString());
	}

	@Test
	public void filesThatAreNotRecapsAreLeftAlone() throws Exception
	{
		store.save(42, recap(5_000L));
		Path folder = root.resolve("death-recaps-42");
		Files.write(folder.resolve("notes.txt"), "mine".getBytes(StandardCharsets.UTF_8));
		Files.write(folder.resolve("recap-abc.json"), "{}".getBytes(StandardCharsets.UTF_8));
		Files.write(folder.resolve("recap-6000.json"), "not json".getBytes(StandardCharsets.UTF_8));
		Files.write(folder.resolve("recap-7000.json"), "{\"version\":99,\"tripId\":\"t\",\"bossId\":\"b\",\"diedAt\":7000,\"ticks\":[{}]}"
			.getBytes(StandardCharsets.UTF_8));

		List<DeathRecap> loaded = load(42);
		assertEquals(1, loaded.size());
		assertEquals(5_000L, loaded.get(0).getDiedAt());
		assertTrue(Files.exists(folder.resolve("notes.txt")));
	}

	@Test
	public void aDamagedRecapIsPutRight()
	{
		DeathRecap recap = recap(9_000L);
		recap.getTicks().get(0).setHitpoints(-5);
		recap.getTicks().get(0).setPrayer(123_456);
		recap.getTicks().get(1).getHits().add(null);
		recap.getTicks().get(1).getHits().add(new DeathRecap.Hit(1_000_000, HitKind.DAMAGE, String.join("", java.util.Collections.nCopies(100, "x"))));
		recap.getTicks().get(1).getHits().add(new DeathRecap.Hit(5, null, "No kind"));
		recap.getTicks().add(null);
		recap.setMaxHitpoints(0);
		for (int i = 0; i < 40; i++)
		{
			recap.getTicks().add(new DeathRecap.Tick());
		}

		DeathRecap clean = DeathRecapStore.clean(recap);
		assertNotNull(clean);
		assertEquals(DeathRecap.MAX_TICKS, clean.getTicks().size());
		assertEquals(1, clean.getMaxHitpoints());

		DeathRecap small = recap(9_000L);
		small.getTicks().get(0).setHitpoints(-5);
		small.getTicks().get(0).setPrayer(123_456);
		small.getTicks().get(1).getHits().add(null);
		small.getTicks().get(1).getHits().add(new DeathRecap.Hit(1_000_000, HitKind.DAMAGE, String.join("", java.util.Collections.nCopies(100, "x"))));
		small = DeathRecapStore.clean(small);
		assertEquals(0, small.getTicks().get(0).getHitpoints());
		assertEquals(999, small.getTicks().get(0).getPrayer());
		assertEquals(2, small.getTicks().get(1).getHits().size());
		assertEquals(9_999, small.getTicks().get(1).getHits().get(1).getAmount());
		assertEquals(60, small.getTicks().get(1).getHits().get(1).getSource().length());

		assertNull(DeathRecapStore.clean(null));
		DeathRecap noTrip = recap(1L);
		noTrip.setTripId(null);
		assertNull(DeathRecapStore.clean(noTrip));
		DeathRecap noTicks = recap(1L);
		noTicks.setTicks(new ArrayList<>());
		assertNull(DeathRecapStore.clean(noTicks));
	}

	@Test
	public void fileNamesCarryTheTime()
	{
		assertEquals("recap-123.json", DeathRecapStore.fileName(123));
		assertEquals(123, DeathRecapStore.time("recap-123.json"));
		assertEquals(0, DeathRecapStore.time("recap-123.gif"));
		assertEquals(0, DeathRecapStore.time("recap-.json"));
		assertEquals(0, DeathRecapStore.time("recap-123.json.tmp"));
	}

	private List<DeathRecap> load(long accountHash)
	{
		List<DeathRecap> loaded = new ArrayList<>();
		store.load(accountHash, (recaps, replays) -> loaded.addAll(recaps));
		return loaded;
	}

	private static DeathRecap recap(long diedAt)
	{
		DeathRecap recap = new DeathRecap();
		recap.setBossId("vorkath");
		recap.setTripId("trip-" + diedAt);
		recap.setDiedAt(diedAt);
		recap.setMaxHitpoints(99);
		recap.setMaxPrayer(77);
		DeathRecap.Tick first = new DeathRecap.Tick();
		first.setHitpoints(60);
		first.setPrayer(40);
		first.setPrayers(new ArrayList<>(Arrays.asList("PROTECT_FROM_MAGIC", "RIGOUR")));
		first.setConsumed(new ArrayList<>(Arrays.asList(385)));
		DeathRecap.Tick last = new DeathRecap.Tick();
		last.setHits(new ArrayList<>(Arrays.asList(new DeathRecap.Hit(60, HitKind.DAMAGE, "Vorkath"))));
		recap.setTicks(new ArrayList<>(Arrays.asList(first, last)));
		return recap;
	}
}
