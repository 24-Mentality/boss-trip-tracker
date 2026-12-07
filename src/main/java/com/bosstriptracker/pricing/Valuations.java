package com.bosstriptracker.pricing;

import com.bosstriptracker.model.ChargeType;
import com.bosstriptracker.model.ItemEntry;
import com.bosstriptracker.model.Kill;
import com.bosstriptracker.model.Trip;
import com.bosstriptracker.model.Valuation;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntToLongFunction;
import net.runelite.api.gameval.ItemID;

/**
 * The ways a saved line can be valued other than at its recorded price.
 */
public final class Valuations
{
	private Valuations()
	{
	}

	/**
	 * Loot and costs at today's Grand Exchange prices. A line whose item has no price today (an untradeable, or
	 * the price list not loaded) keeps its recorded value.
	 */
	public static Valuation today(ItemInfo items)
	{
		return new Valuation()
		{
			@Override
			public long loot(ItemEntry entry)
			{
				return todayValue(items, entry);
			}

			@Override
			public long cost(ItemEntry entry)
			{
				return todayValue(items, entry);
			}
		};
	}

	/**
	 * Loot at its high alchemy value, for accounts that can't sell it; costs stay at the recorded Grand Exchange
	 * price, since nobody alchs a brew they are about to drink.
	 *
	 * @param alchPrice an item's high alchemy value; 0 for one that can't be alched
	 */
	public static Valuation highAlch(IntToLongFunction alchPrice)
	{
		return new Valuation()
		{
			@Override
			public long loot(ItemEntry entry)
			{
				if (entry.isPending())
				{
					return 0;
				}
				// Coins are worth themselves; anything else what the spell gives
				long each = entry.getItemId() == ItemID.COINS ? 1
					: entry.getItemId() == ItemID.PLATINUM ? 1_000 : Math.max(0, alchPrice.applyAsLong(entry.getItemId()));
				return entry.getQuantity() * each;
			}

			@Override
			public long cost(ItemEntry entry)
			{
				return entry.totalValue();
			}
		};
	}

	/**
	 * A trip as the views should show it under a valuation: a copy whose lines carry the valuation's price instead
	 * of the recorded one, so everything that adds a trip up needs no change. The saved trip is never touched.
	 *
	 * @return the trip itself when values are as recorded
	 */
	public static Trip reprice(Trip trip, Valuation valuation)
	{
		if (valuation == Valuation.RECORDED || trip == null)
		{
			return trip;
		}
		Trip copy = trip.copy();
		for (Kill kill : copy.getKills())
		{
			for (ItemEntry entry : kill.getLoot())
			{
				setValue(entry, valuation.loot(entry));
			}
			for (ItemEntry entry : kill.teamDrops())
			{
				setValue(entry, valuation.loot(entry));
			}
		}
		for (ItemEntry entry : copy.getSupplies())
		{
			setValue(entry, valuation.cost(entry));
		}
		for (ItemEntry entry : copy.getDropped())
		{
			setValue(entry, valuation.cost(entry));
		}
		return copy;
	}

	public static List<Trip> reprice(List<Trip> trips, Valuation valuation)
	{
		if (valuation == Valuation.RECORDED)
		{
			return trips;
		}
		List<Trip> copies = new ArrayList<>(trips.size());
		for (Trip trip : trips)
		{
			copies.add(reprice(trip, valuation));
		}
		return copies;
	}

	/**
	 * Gives a line the price each that makes its total the value asked for (to the nearest coin per item).
	 */
	private static void setValue(ItemEntry entry, long value)
	{
		if (entry.isPending() || entry.getQuantity() <= 0)
		{
			return;
		}
		entry.setPriceEach(entry.isCharges()
			? Math.round((double) value * entry.getChargesPerItem() / entry.getQuantity())
			: Math.round((double) value / entry.getQuantity()));
	}

	/**
	 * A line at today's prices: potions per dose from their full-dose item, charges from everything one recharge
	 * takes, as they were priced when recorded.
	 */
	static long todayValue(ItemInfo items, ItemEntry entry)
	{
		if (entry.isPending())
		{
			return 0;
		}
		if (entry.isCharges())
		{
			ChargeType type = ChargeType.forLine(entry.getItemId(), entry.getChargeItemId());
			if (type == null)
			{
				return entry.totalValue();
			}
			long recharge = 0;
			for (ChargeType.Component component : type.getComponents())
			{
				// The first is the one saved on the line: the page or dart chosen in the settings
				int itemId = component == type.getComponents().get(0) ? entry.getChargeItemId() : component.getItemId();
				recharge += component.getQuantity() * items.price(itemId);
			}
			return recharge <= 0 ? entry.totalValue()
				: Math.round((double) entry.getQuantity() * recharge / entry.getChargesPerItem());
		}
		long price = items.price(entry.getItemId());
		if (price <= 0)
		{
			return entry.totalValue();
		}
		if (entry.isPerDose())
		{
			PriceService.DoseInfo dose = items.doseInfo(entry.getItemId());
			int doses = dose == null ? 1 : Math.max(1, dose.getDoses());
			return Math.round((double) entry.getQuantity() * price / doses);
		}
		return entry.getQuantity() * price;
	}
}
