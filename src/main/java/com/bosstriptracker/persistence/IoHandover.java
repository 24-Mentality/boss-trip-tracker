package com.bosstriptracker.persistence;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/**
 * Turning the plugin off and straight back on: the last session's final save may still be writing on its executor
 * when the new session loads the history. The new executor's first task waits for the old one to finish, on the new
 * IO thread, so the load reads what was saved and two sessions never write at once. Nothing on the client thread or in
 * startUp waits.
 */
@Slf4j
public final class IoHandover
{
	static final long WAIT_SECONDS = 10;

	private IoHandover()
	{
	}

	/**
	 * @param previous the last session's executor, already shut down or about to be; null for none
	 * @param next     the new session's executor, before anything else is queued on it
	 */
	public static void after(ExecutorService previous, Executor next)
	{
		if (previous == null)
		{
			return;
		}
		next.execute(() ->
		{
			try
			{
				if (!previous.awaitTermination(WAIT_SECONDS, TimeUnit.SECONDS))
				{
					log.warn("The last session's saves were still running after {} s", WAIT_SECONDS);
				}
			}
			catch (InterruptedException e)
			{
				// Only the plugin stopping again interrupts this wait; the new executor is being shut down then
				log.debug("Stopped waiting for the last session's saves");
			}
		});
	}
}
