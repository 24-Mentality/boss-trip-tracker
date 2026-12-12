package com.bosstriptracker.boss;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import com.google.common.collect.ImmutableMap;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

/**
 * Which Collection Log page is whose, from the pages drawn on 2026-10-23.
 */
public class CollectionLogPagesTest
{
	private final BossRegistry registry = BossRegistry.standard();



	private BossDefinition owner(String page)
	{
		for (BossDefinition boss : registry.all())
		{
			if (boss.isCollectionLogPage(page))
			{
				return boss;
			}
		}
		return null;
	}
}
