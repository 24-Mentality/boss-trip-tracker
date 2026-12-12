package com.bosstriptracker.model;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EggPop
{
	private int eggItemId;
	private long at;
	private boolean pet;

	public EggPop copy()
	{
		return new EggPop(eggItemId, at, pet);
	}
}
