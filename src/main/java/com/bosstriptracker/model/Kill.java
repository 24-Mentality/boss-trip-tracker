package com.bosstriptracker.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Data;

@Data
public class Kill
{
	/**
	 * Kill count from the game's kill-count message; null if the message was missed. For the Theatre of Blood, the
	 * Normal and Hard Mode completions together (the raids that can give purples); null for Entry Mode.
	 */
	private Integer killCount;
	private long endedAt;
	/**
	 * Fight duration reported by the game, in milliseconds; null if unknown.
	 */
	private Long durationMs;
	/**
	 * Key of the loot choice made (e.g. "STOMACH" for the Maggot King's Open-stomach); null if the boss has none.
	 */
	private String choice;
	/**
	 * Boss variant id (e.g. Theatre of Blood Hard); null for bosses without variants.
	 */
	private String variant;
	/**
	 * Party size at the start of the kill; null if unknown or the boss is solo-only.
	 */
	private Integer partySize;
	private List<ItemEntry> loot = new ArrayList<>();
	/**
	 * Uniques anyone in the raid received (Theatre of Blood purples, yours included), from the game's broadcast.
	 * Item ids only: who received them is never stored. Added in schema 4.
	 */
	private List<Integer> teamUniques = new ArrayList<>();
	private boolean pet;
	/**
	 * Uniques teammates received on this kill, for splits: the item and its price then, never who got it. From the
	 * game's broadcast where there is one, or entered by you. Null for none. Added in schema 8.
	 */
	private List<ItemEntry> teamDrops;
	/**
	 * Your share of a loot pile split between the team by contribution (Nex: your drop against "Nex dropped: ..."),
	 * from more than 0 to 1; null where the boss has no such pile or the message was missed. Added in schema 9.
	 */
	private Double lootShare;
	/**
	 * Whether the game named you the fight's MVP (Nex); null where it doesn't say. Who it was otherwise is never
	 * stored. Added in schema 9.
	 */
	private Boolean mvp;
	/**
	 * Uniques the run's reward screen showed for this wave or level (the Fortis Colosseum's between-waves screen, the
	 * Doom of Mokhaiotl's end-of-level screen) that weren't claimed: lost to a death, or still at stake while the run
	 * is open. Item ids, one per item. They were rolled, so luck counts them. Null for none. Added in schema 10.
	 */
	private List<Integer> lostUniques;

	/**
	 * @return teammates' uniques, never null (and not to be changed: use {@link #setTeamDrops})
	 */
	public List<ItemEntry> teamDrops()
	{
		return teamDrops == null ? Collections.emptyList() : teamDrops;
	}

	public Kill copy()
	{
		Kill copy = new Kill();
		copy.killCount = killCount;
		copy.endedAt = endedAt;
		copy.durationMs = durationMs;
		copy.choice = choice;
		copy.variant = variant;
		copy.partySize = partySize;
		copy.loot = copies(loot);
		copy.teamUniques = teamUniques == null ? new ArrayList<>() : new ArrayList<>(teamUniques);
		copy.pet = pet;
		copy.teamDrops = teamDrops == null ? null : copies(teamDrops);
		copy.lootShare = lootShare;
		copy.mvp = mvp;
		copy.lostUniques = lostUniques == null ? null : new ArrayList<>(lostUniques);
		return copy;
	}

	static List<ItemEntry> copies(List<ItemEntry> entries)
	{
		List<ItemEntry> copies = new ArrayList<>();
		if (entries != null)
		{
			for (ItemEntry entry : entries)
			{
				copies.add(entry.copy());
			}
		}
		return copies;
	}
}
