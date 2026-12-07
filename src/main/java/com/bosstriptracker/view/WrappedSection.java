package com.bosstriptracker.view;

import java.util.EnumSet;
import java.util.Set;
import java.util.StringJoiner;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The parts of a Wrapped card that can be left off it. The names are saved with the choice: never rename one.
 */
@Getter
@RequiredArgsConstructor
public enum WrappedSection
{
	LOOT_BY_BOSS("Loot by boss", false),
	MOST_PLAYED("Most played bosses", false),
	BEST_BOSS("Best boss by GP/hr", false),
	BEST_TRIP("Best trip", false),
	BIGGEST_DROP("Biggest drop", false),
	MOST_DEATHS("Most deaths", false),
	WORST_DEATH("Most expensive death", false),
	DRIEST_STREAK("Driest streak", false),
	BUSIEST_DAY("Busiest day", false),
	UNIQUES("Uniques and pets", false),
	ALL_TIME_TOP_LOOT("Top bosses by loot", true),
	ALL_TIME_MOST_KILLED("Most killed", true),
	ALL_TIME_BIGGEST_DROPS("Biggest drops", true),
	ALL_TIME_PETS("Pets", true);

	private final String label;
	/**
	 * On the all-time card; the others are on the year and month cards.
	 */
	private final boolean allTime;

	/**
	 * @param saved the sections left off, as {@link #save} wrote them; null or empty for none
	 * @return the sections left off; names it doesn't know (from a newer version) are ignored
	 */
	public static Set<WrappedSection> parse(String saved)
	{
		Set<WrappedSection> hidden = EnumSet.noneOf(WrappedSection.class);
		if (saved == null)
		{
			return hidden;
		}
		for (String name : saved.split(","))
		{
			try
			{
				hidden.add(valueOf(name.trim()));
			}
			catch (IllegalArgumentException e)
			{
				// Not a section this version has
			}
		}
		return hidden;
	}

	public static String save(Set<WrappedSection> hidden)
	{
		StringJoiner names = new StringJoiner(",");
		for (WrappedSection section : values())
		{
			if (hidden.contains(section))
			{
				names.add(section.name());
			}
		}
		return names.toString();
	}
}
