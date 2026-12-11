package com.bosstriptracker.persistence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

public class IoHandoverTest
{
	/**
	 * Off and straight back on: the new session's load runs only once the old session's final save has finished.
	 */
	@Test
	public void theNewSessionWaitsForTheLastSave() throws Exception
	{
		List<String> order = new CopyOnWriteArrayList<>();
		CountDownLatch saving = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		ExecutorService old = Executors.newSingleThreadExecutor();
		old.execute(() ->
		{
			saving.countDown();
			try
			{
				release.await(5, TimeUnit.SECONDS);
			}
			catch (InterruptedException e)
			{
				Thread.currentThread().interrupt();
			}
			order.add("final save");
		});
		old.shutdown();
		saving.await(5, TimeUnit.SECONDS);

		ExecutorService next = Executors.newSingleThreadExecutor();
		IoHandover.after(old, next);
		CountDownLatch loaded = new CountDownLatch(1);
		next.execute(() ->
		{
			order.add("load");
			loaded.countDown();
		});
		// The load is queued but the save is still writing
		assertFalse(loaded.await(200, TimeUnit.MILLISECONDS));
		assertEquals(0, order.size());
		release.countDown();
		next.shutdown();
		next.awaitTermination(5, TimeUnit.SECONDS);
		assertEquals(Arrays.asList("final save", "load"), order);
	}

	@Test
	public void nothingToWaitForOnAFirstStart() throws Exception
	{
		ExecutorService next = Executors.newSingleThreadExecutor();
		IoHandover.after(null, next);
		List<String> order = new CopyOnWriteArrayList<>();
		next.execute(() -> order.add("load"));
		next.shutdown();
		next.awaitTermination(5, TimeUnit.SECONDS);
		assertEquals(Arrays.asList("load"), order);
	}
}
