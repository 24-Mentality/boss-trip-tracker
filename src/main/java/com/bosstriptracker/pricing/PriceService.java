package com.bosstriptracker.pricing;

import java.util.HashMap;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Value;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.game.ItemEquipmentStats;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemVariationMapping;
import net.runelite.client.game.ItemStats;
import net.runelite.http.api.item.ItemPrice;

/**
 * GE prices and potion dose handling. Item names always come from ItemManager at runtime.
 * Must be used on the client thread.
 */
public class PriceService implements ItemInfo
{
	private static final Pattern DOSE_NAME = Pattern.compile("^(.+)\\((\\d)\\)$");

	private final ItemManager itemManager;
	private final Map<Integer, DoseInfo> doseInfoCache = new HashMap<>();
	private final Map<String, FullDose> fullDoseCache = new HashMap<>();
	private final Map<Integer, Boolean> meleeWeaponCache = new HashMap<>();
	private final Map<Integer, Boolean> foodCache = new HashMap<>();
	private final Map<Integer, Boolean> drinkCache = new HashMap<>();
	private final Map<Integer, Boolean> equipableCache = new HashMap<>();
	private final Map<Integer, Boolean> stackableCache = new HashMap<>();

	public PriceService(ItemManager itemManager)
	{
		this.itemManager = itemManager;
	}

	@Override
	public long price(int itemId)
	{
		return itemManager.getItemPrice(itemId);
	}

	/**
	 * A shark always has a GE price, so 0 means the price list hasn't loaded (or failed to fetch).
	 */
	@Override
	public boolean pricesLoaded()
	{
		return itemManager.getItemPrice(ItemID.SHARK) > 0;
	}

	/**
	 * A weapon's base item: the charged, uncharged and ornamented versions of one weapon are the same item here.
	 */
	public int baseWeapon(int itemId)
	{
		return ItemVariationMapping.map(itemId);
	}

	/**
	 * What High Level Alchemy gives for an item; 0 for one it can't be cast on. Client thread only.
	 */
	public long alchPrice(int itemId)
	{
		return Math.max(0, itemManager.getItemComposition(itemId).getHaPrice());
	}

	public boolean isTradeable(int itemId)
	{
		return itemManager.getItemComposition(itemId).isTradeable();
	}

	@Override
	public String name(int itemId)
	{
		return itemManager.getItemComposition(itemId).getName();
	}

	/**
	 * The unnoted item for a bank note (noted drops are saved under the note's id); other items unchanged.
	 */
	public int canonicalize(int itemId)
	{
		return itemManager.canonicalize(itemId);
	}

	/**
	 * Food is anything with an Eat option.
	 */
	@Override
	public boolean isFood(int itemId)
	{
		return foodCache.computeIfAbsent(itemId, id -> hasAction(id, "Eat"));
	}

	/**
	 * Anything with a Drink option, such as potions.
	 */
	public boolean isDrinkable(int itemId)
	{
		return drinkCache.computeIfAbsent(itemId, id -> hasAction(id, "Drink"));
	}

	private boolean hasAction(int itemId, String option)
	{
		for (String action : itemManager.getItemComposition(itemId).getInventoryActions())
		{
			if (option.equalsIgnoreCase(action))
			{
				return true;
			}
		}
		return false;
	}

	/**
	 * A weapon counts as melee when its best melee attack bonus is at least its ranged and magic bonus.
	 * No weapon (unarmed) is melee.
	 */
	public boolean isMeleeWeapon(int itemId)
	{
		if (itemId <= 0)
		{
			return true;
		}
		return cachedWhenKnown(meleeWeaponCache, itemId, id -> meleeWeapon(itemManager.getItemStats(id)));
	}

	/**
	 * @return whether stats are a melee weapon's, or null without stats (RuneLite loads them after startup)
	 */
	static Boolean meleeWeapon(ItemStats stats)
	{
		if (stats == null)
		{
			return null;
		}
		ItemEquipmentStats equipment = stats.getEquipment();
		if (equipment == null)
		{
			return false;
		}
		int melee = Math.max(equipment.getAstab(), Math.max(equipment.getAslash(), equipment.getAcrush()));
		return melee > 0 && melee >= equipment.getArange() && melee >= equipment.getAmagic();
	}

	/**
	 * @return whether stats are wearable gear's, or null without stats
	 */
	static Boolean equipable(ItemStats stats)
	{
		return stats == null ? null : stats.isEquipable();
	}

	/**
	 * An answer from the item's stats, kept once known. Without stats (not loaded yet, or none for the item) the answer
	 * is false and isn't kept, so an item looked up before RuneLite's stats loaded is asked about again.
	 */
	static boolean cachedWhenKnown(Map<Integer, Boolean> cache, int itemId, IntFunction<Boolean> lookup)
	{
		Boolean known = cache.get(itemId);
		if (known != null)
		{
			return known;
		}
		Boolean found = lookup.apply(itemId);
		if (found == null)
		{
			return false;
		}
		cache.put(itemId, found);
		return found;
	}

	/**
	 * Gear that can be worn, such as a salve amulet dropped mid-raid (never a supply cost when dropped).
	 */
	@Override
	public boolean isEquipable(int itemId)
	{
		return cachedWhenKnown(equipableCache, itemId, id -> equipable(itemManager.getItemStats(id)));
	}

	/**
	 * @return the potion family and dose count for a dosed item such as "Prayer potion(3)", or null
	 */
	@Override
	public DoseInfo doseInfo(int itemId)
	{
		return doseInfoCache.computeIfAbsent(itemId, id ->
		{
			Matcher m = DOSE_NAME.matcher(name(id));
			if (!m.matches())
			{
				return DoseInfo.NONE;
			}
			int doses = Integer.parseInt(m.group(2));
			return doses > 0 ? new DoseInfo(m.group(1), doses) : DoseInfo.NONE;
		}).orNull();
	}

	/**
	 * The highest-dose tradeable variant of a family, used for the icon and the per-dose price.
	 * Falls back to the variant that was seen if the family can't be found in the price list.
	 */
	@Override
	public FullDose fullDose(String family, int seenItemId, int seenDoses)
	{
		FullDose cached = fullDoseCache.get(family);
		if (cached != null)
		{
			return cached;
		}

		FullDose best = null;
		for (ItemPrice candidate : itemManager.search(family))
		{
			Matcher m = DOSE_NAME.matcher(candidate.getName());
			if (!m.matches() || !m.group(1).equalsIgnoreCase(family))
			{
				continue;
			}
			int doses = Integer.parseInt(m.group(2));
			if (doses > 0 && (best == null || doses > best.getDoses()))
			{
				best = new FullDose(candidate.getId(), doses);
			}
		}

		if (best == null)
		{
			// Not cached: the search finds nothing until the price list has loaded
			return new FullDose(seenItemId, seenDoses);
		}
		fullDoseCache.put(family, best);
		return best;
	}

	/**
	 * Items that stack in one inventory slot, such as runes, ammo and coins.
	 */
	@Override
	public boolean isStackable(int itemId)
	{
		return stackableCache.computeIfAbsent(itemId, id -> itemManager.getItemComposition(id).isStackable());
	}

	@Value
	public static class DoseInfo
	{
		static final DoseInfo NONE = new DoseInfo(null, 0);

		String family;
		int doses;

		DoseInfo orNull()
		{
			return family == null ? null : this;
		}
	}

	@Value
	public static class FullDose
	{
		int itemId;
		int doses;
	}
}
