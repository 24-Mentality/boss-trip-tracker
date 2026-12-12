package com.bosstriptracker.boss;

import com.bosstriptracker.model.*;
import lombok.*;

/**
 * What a drop chance can depend on: the boss variant (e.g. ToB Hard), the party size and your share of the team's
 * loot.
 */
@Value
@AllArgsConstructor
public class KillContext
{
	public static final KillContext DEFAULT = new KillContext(null, null);

	/**
	 * Variant id, or null for bosses without variants.
	 */
	String variant;
	/**
	 * Party size at the start of the kill, or null if unknown or solo-only.
	 */
	Integer partySize;
	/**
	 * Your share of a loot pile split by contribution (Nex), or null if unknown or the boss has none.
	 */
	Double lootShare;

	public KillContext(String variant, Integer partySize)
	{
		this(variant, partySize, null);
	}

	/**
	 * The party size, or {@code typical} when it isn't known; at least 1.
	 */
	public int teamSize(int typical)
	{
		return partySize == null ? typical : Math.max(1, partySize);
	}

	public static KillContext of(Kill kill)
	{
		return kill.getVariant() == null && kill.getPartySize() == null && kill.getLootShare() == null ? DEFAULT
			: new KillContext(kill.getVariant(), kill.getPartySize(), kill.getLootShare());
	}
}
