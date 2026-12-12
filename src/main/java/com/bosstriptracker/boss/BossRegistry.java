package com.bosstriptracker.boss;

import com.google.common.collect.*;
import java.util.*;
import java.util.function.*;

/**
 * The bosses shown and tracked. Only finished bosses are listed.
 */
public final class BossRegistry
{
	private final List<BossDefinition> bosses;

	public BossRegistry(List<BossDefinition> bosses)
	{
		this.bosses = ImmutableList.copyOf(bosses);
	}

	public static BossRegistry standard()
	{
		return new BossRegistry(ImmutableList.<BossDefinition>builder()
			.add(new MaggotKingBoss(), new NightmareBoss(), new TheatreOfBloodBoss(), new FracturedArchiveBoss())
			.addAll(ForgottenFourBoss.all())
			.add(new VorkathBoss(), new PhantomMuspahBoss(), new DoomOfMokhaiotlBoss(), new NexBoss(),
				new FortisColosseumBoss(), new YamaBoss())
			.build());
	}

	public List<BossDefinition> all()
	{
		return bosses;
	}

	public BossDefinition first()
	{
		return bosses.get(0);
	}

	/**
	 * @return the boss with this id, or null if it isn't enabled
	 */
	public BossDefinition byId(String id)
	{
		return find(boss -> boss.getId().equals(id));
	}

	/**
	 * @return the boss whose trip area contains this template region, or null
	 */
	public BossDefinition forRegion(int templateRegionId)
	{
		return find(boss -> boss.getRegions().contains(templateRegionId));
	}

	/**
	 * @return the boss with this NPC id (any of its forms), or null
	 */
	public BossDefinition forBossNpc(int npcId)
	{
		return find(boss -> boss.getBossNpcIds().contains(npcId));
	}

	/**
	 * @return the boss that drops this egg, or null
	 */
	public BossDefinition forEgg(int itemId)
	{
		return find(boss -> boss.getEggPetRates().containsKey(itemId));
	}

	/**
	 * @return the boss with this drop to polish or open later, or null
	 */
	public BossDefinition forPendingDrop(int itemId)
	{
		return find(boss -> boss.isPendingDrop(itemId));
	}

	/**
	 * @return the boss that drops this tarnished item, or null
	 */
	public BossDefinition forTarnished(int itemId)
	{
		return find(boss -> boss.getTarnishedItems().contains(itemId));
	}

	private BossDefinition find(Predicate<BossDefinition> matches)
	{
		return bosses.stream().filter(matches).findFirst().orElse(null);
	}
}
