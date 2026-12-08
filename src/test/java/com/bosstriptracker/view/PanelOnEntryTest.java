package com.bosstriptracker.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

public class PanelOnEntryTest
{
	/**
	 * Nothing saved: every boss opens the panel, one added in a later version included.
	 */
	@Test
	public void everyBossOpensThePanelUntilSwitchedOff()
	{
		assertEquals(Collections.emptySet(), PanelOnEntry.parse(null));
		assertEquals(Collections.emptySet(), PanelOnEntry.parse(""));
		assertTrue(PanelOnEntry.opens(true, PanelOnEntry.parse(null), "vorkath"));
		assertTrue(PanelOnEntry.opens(true, PanelOnEntry.parse("fractured_archive"), "a_boss_added_later"));
	}

	@Test
	public void aBossSwitchedOffLeavesThePanelAlone()
	{
		Set<String> off = PanelOnEntry.parse("fractured_archive,theatre_of_blood");
		assertFalse(PanelOnEntry.opens(true, off, "fractured_archive"));
		assertFalse(PanelOnEntry.opens(true, off, "theatre_of_blood"));
		assertTrue(PanelOnEntry.opens(true, off, "doom_of_mokhaiotl"));
	}

	/**
	 * The "Open panel on entry" setting is the master switch: off, nothing opens the panel.
	 */
	@Test
	public void theSettingOffOpensNothing()
	{
		assertFalse(PanelOnEntry.opens(false, Collections.emptySet(), "vorkath"));
	}

	@Test
	public void theChoiceIsSavedInOneOrderAndReadBack()
	{
		Set<String> off = new HashSet<>(Arrays.asList("vorkath", "doom_of_mokhaiotl", "fractured_archive"));
		String saved = PanelOnEntry.save(off);
		assertEquals("doom_of_mokhaiotl,fractured_archive,vorkath", saved);
		assertEquals(off, PanelOnEntry.parse(saved));
		assertEquals("", PanelOnEntry.save(Collections.emptySet()));
		// Spaces and empty entries from a setting edited by hand are ignored
		assertEquals(new HashSet<>(Arrays.asList("vorkath", "nex")), PanelOnEntry.parse(" vorkath, ,nex,"));
	}
}
