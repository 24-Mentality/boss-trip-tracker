package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;

import java.io.File;
import org.junit.Test;

public class ShareCardFoldersTest
{
	private static final String ROOT = "Boss Trip Tracker";

	/**
	 * Each boss's images go in a folder of its own under the plugin's, and the cards that cover every boss in "Wrapped".
	 */
	@Test
	public void eachBossAndWrappedHaveTheirOwnFolder()
	{
		assertEquals(ROOT + File.separator + "Maggot King", ShareCardExporter.folder("Maggot King"));
		assertEquals(ROOT + File.separator + "Phosani's Nightmare", ShareCardExporter.folder("Phosani's Nightmare"));
		assertEquals(ROOT + File.separator + "Wrapped", ShareCardExporter.folder(ShareCardExporter.WRAPPED_FOLDER));
	}

	/**
	 * A name is never a way out of the plugin's folder, and never something a file system refuses.
	 */
	@Test
	public void aNameCannotLeaveTheFolder()
	{
		assertEquals(ROOT + File.separator + "A B C", ShareCardExporter.folder("A/B\\C"));
		assertEquals(ROOT + File.separator + "Tombs of Amascut Expert", ShareCardExporter.folder("Tombs of Amascut: Expert"));
		assertEquals(ROOT, ShareCardExporter.folder(".."));
		assertEquals(ROOT + File.separator + "etc", ShareCardExporter.folder("../etc"));
		assertEquals(ROOT, ShareCardExporter.folder(""));
		assertEquals(ROOT, ShareCardExporter.folder(null));
	}
}
