package com.bosstriptracker.boss;

import lombok.Value;

/**
 * Items the way into a boss's area takes (Nex's door: Ancient essence), charged to the trip that follows.
 */
@Value
public class EntryCost
{
	int itemId;
	long quantity;
}
