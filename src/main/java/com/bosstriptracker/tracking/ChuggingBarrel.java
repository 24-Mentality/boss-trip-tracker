package com.bosstriptracker.tracking;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.api.gameval.ItemID;

/**
 * The chugging barrel (item MM_PREPOT_DEVICE): it holds up to five potions, filled at a bank, and one "Drink" takes a
 * dose of each. The doses never pass through the inventory, so the only sign of them is each potion's own drink
 * message in the click's tick or the next ("You drink some of your Menaphite remedy.", "You drink some of the foul
 * liquid."): one message, one dose. Seen on every barrel drink in the diagnostic logs (2026-10-22 and 2026-12-09).
 */
public final class ChuggingBarrel
{
	public static final int ITEM_ID = ItemID.MM_PREPOT_DEVICE;
	/**
	 * The drink messages come in the click's tick or the next.
	 */
	public static final int MESSAGE_TICKS = 1;

	/**
	 * "You drink some of your super restore potion." The Anti-venom+'s ends without a full stop.
	 */
	private static final Pattern DRINK = Pattern.compile("^You drink some of (?:your |the )(.+?)\\.?$");

	/**
	 * Each potion's name in its drink message, to its 4-dose item. Paired in the diagnostic logs with the same tick's
	 * potion going down a dose: foul liquid (Saradomin brew, 155 times), super restore, restore prayer (Prayer potion),
	 * ranging, divine ranging, super combat, divine combat (Divine super combat), Sanfew Serum, extended super antifire.
	 * Only ever seen from the barrel, so taken from the name (unverified): Menaphite remedy, stamina, prayer
	 * regeneration, super antivenom+ (Anti-venom+) and antipoison (Antipoison).
	 */
	private static final Map<String, Integer> POTIONS = ImmutableMap.<String, Integer>builder()
		.put("foul liquid", ItemID._4DOSEPOTIONOFSARADOMIN)
		.put("super restore potion", ItemID._4DOSE2RESTORE)
		.put("restore prayer potion", ItemID._4DOSEPRAYERRESTORE)
		.put("ranging potion", ItemID._4DOSERANGERSPOTION)
		.put("divine ranging potion", ItemID._4DOSEDIVINERANGE)
		.put("super combat potion", ItemID._4DOSE2COMBAT)
		.put("divine combat potion", ItemID._4DOSEDIVINECOMBAT)
		.put("sanfew serum", ItemID.SANFEW_SALVE_4_DOSE)
		.put("extended super antifire potion", ItemID._4DOSE4ANTIDRAGON)
		.put("menaphite remedy", ItemID._4DOSESTATRENEWAL)
		.put("stamina potion", ItemID._4DOSESTAMINA)
		.put("prayer regeneration potion", ItemID._4DOSE1PRAYER_REGENERATION)
		.put("super antivenom+ potion", ItemID.ANTIVENOM_4)
		.put("antipoison potion", ItemID._4DOSEANTIPOISON)
		.build();

	private ChuggingBarrel()
	{
	}

	/**
	 * @return the name of the potion a drink message is about ("super restore potion", "foul liquid"), or null
	 */
	public static String drunk(String text)
	{
		Matcher m = DRINK.matcher(text);
		return m.matches() ? m.group(1) : null;
	}

	/**
	 * @return the 4-dose item of a potion named in a drink message, or null if it isn't known
	 */
	public static Integer potion(String name)
	{
		return name == null ? null : POTIONS.get(name.toLowerCase());
	}
}
