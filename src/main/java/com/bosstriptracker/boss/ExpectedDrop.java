package com.bosstriptracker.boss;

import java.util.function.*;
import lombok.*;

/**
 * A drop the Expected / Received card and the luck numbers follow, with the player's chance per kill.
 */
@Value
public class ExpectedDrop
{
	int itemId;
	DropKind kind;
	/**
	 * The player's chance per loot kill. A function because some bosses depend on mode and team size.
	 */
	ToDoubleFunction<KillContext> chance;

	public static ExpectedDrop unique(int itemId, double rate)
	{
		return new ExpectedDrop(itemId, DropKind.UNIQUE, context -> rate);
	}

	public static ExpectedDrop pet(int itemId, double rate)
	{
		return new ExpectedDrop(itemId, DropKind.PET, context -> rate);
	}

	public static ExpectedDrop tertiary(int itemId, double rate)
	{
		return new ExpectedDrop(itemId, DropKind.TERTIARY, context -> rate);
	}

	public double chance(KillContext context)
	{
		return chance.applyAsDouble(context);
	}
}
