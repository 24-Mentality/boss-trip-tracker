package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ShareCardFoldersTest
{
	private static final String ROOT = "Boss Trip Tracker";

	/**
	 * Each boss's images go in a folder of its own under the plugin's, and the cards that cover every boss in "Wrapped".
	 */
	@Test
	public void eachBossHasItsOwnFolder()
	{
		assertEquals(ROOT + "/" + "Maggot King", ShareCardExporter.folder("Maggot King"));
		assertEquals(ROOT + "/" + "Phosani's Nightmare", ShareCardExporter.folder("Phosani's Nightmare"));
	}

	/**
	 * A name is never a way out of the plugin's folder, and never something a file system refuses.
	 */
	@Test
	public void aNameCannotLeaveTheFolder()
	{
		assertEquals(ROOT + "/" + "A B C", ShareCardExporter.folder("A/B\\C"));
		assertEquals(ROOT + "/" + "Tombs of Amascut Expert", ShareCardExporter.folder("Tombs of Amascut: Expert"));
		assertEquals(ROOT, ShareCardExporter.folder(".."));
		assertEquals(ROOT + "/" + "etc", ShareCardExporter.folder("../etc"));
		assertEquals(ROOT, ShareCardExporter.folder(""));
		assertEquals(ROOT, ShareCardExporter.folder(null));
	}
}
