package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

/**
 * The drink messages of the chugging barrel as the diagnostic logs of 2026-10-22 and 2026-12-09 have them.
 */
public class ChuggingBarrelTest
{
	@Test
	public void eachMessageIsADoseOfItsPotion()
	{
		// The loadout of 2026-12-09 at the Fortis Colosseum's bank
		assertEquals(ItemID._4DOSESTATRENEWAL, potion("You drink some of your Menaphite remedy."));
		assertEquals(ItemID._4DOSEANTIPOISON, potion("You drink some of your antipoison potion."));
		assertEquals(ItemID._4DOSE1PRAYER_REGENERATION, potion("You drink some of your prayer regeneration potion."));
		assertEquals(ItemID._4DOSEDIVINERANGE, potion("You drink some of your divine ranging potion."));
		assertEquals(ItemID._4DOSEDIVINECOMBAT, potion("You drink some of your divine combat potion."));
		// The loadout of 2026-10-22: the Anti-venom+'s message has no full stop
		assertEquals(ItemID.ANTIVENOM_4, potion("You drink some of your super antivenom+ potion"));
		assertEquals(ItemID._4DOSESTAMINA, potion("You drink some of your stamina potion."));
		// Paired with the potion going down a dose in the same tick
		assertEquals(ItemID._4DOSEPOTIONOFSARADOMIN, potion("You drink some of the foul liquid."));
		assertEquals(ItemID._4DOSEPRAYERRESTORE, potion("You drink some of your restore prayer potion."));
		assertEquals(ItemID._4DOSE2RESTORE, potion("You drink some of your super restore potion."));
		assertEquals(ItemID.SANFEW_SALVE_4_DOSE, potion("You drink some of your Sanfew Serum."));
	}

	@Test
	public void otherMessagesAreNotDoses()
	{
		assertNull(ChuggingBarrel.drunk("You have 3 doses of potion left."));
		assertNull(ChuggingBarrel.drunk("You eat the anglerfish.<br>It heals some health."));
		assertEquals("weapon poison", ChuggingBarrel.drunk("You drink some of your weapon poison."));
		assertNull(ChuggingBarrel.potion("weapon poison"));
	}

	private static int potion(String message)
	{
		Integer potion = ChuggingBarrel.potion(ChuggingBarrel.drunk(message));
		return potion == null ? -1 : potion;
	}
}
