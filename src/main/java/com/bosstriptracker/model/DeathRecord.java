package com.bosstriptracker.model;

import lombok.Data;

@Data
public class DeathRecord
{
	private long at;
	private long reclaimFee;
	/**
	 * Value of what was paid to the aranei scout to move the gravestone.
	 */
	private long graveMoveCost;
	/**
	 * The value of the supplies used between the kill (or death, or start) before this death and the death; null
	 * for deaths recorded before schema 8, where it is estimated instead.
	 */
	private Long attemptSupplyCost;

	public long totalCost()
	{
		return reclaimFee + graveMoveCost;
	}

	public DeathRecord copy()
	{
		DeathRecord copy = new DeathRecord();
		copy.at = at;
		copy.reclaimFee = reclaimFee;
		copy.graveMoveCost = graveMoveCost;
		copy.attemptSupplyCost = attemptSupplyCost;
		return copy;
	}
}
