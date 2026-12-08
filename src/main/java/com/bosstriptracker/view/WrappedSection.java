package com.bosstriptracker.view;

import java.util.EnumSet;
import java.util.Set;
import java.util.StringJoiner;
import lombok.Getter;

/**
 * The parts of a Wrapped card that can be left off it. The names are saved with the choice: never rename one.
 */
@Getter
public enum WrappedSection
{
	LOOT_BY_BOSS("Loot by boss", Kind.SECTION, true),
	MOST_PLAYED("Most played bosses", Kind.SECTION, true),
	// Highlights, in the order a card lists them: it shows the first Wrapped.MAX_HIGHLIGHTS that are ticked. The ones
	// on to start with are as many as a card holds, the most telling first
	BEST_BOSS("Most profitable boss (GP/hr)", Kind.HIGHLIGHT, true),
	BEST_TRIP("Most profitable trip", Kind.HIGHLIGHT, true),
	BIGGEST_DROP("Most valuable drop", Kind.HIGHLIGHT, true),
	LUCKIEST_DROP("Luckiest drop", Kind.HIGHLIGHT, true),
	DRIEST_STREAK("Driest streak", Kind.HIGHLIGHT, true),
	MOST_DEATHS("Most deaths at one boss", Kind.HIGHLIGHT, true),
	WORST_DEATH("Most expensive death", Kind.HIGHLIGHT, true),
	BUSIEST_DAY("Busiest day", Kind.HIGHLIGHT, true),
	FASTEST_KILL("Fastest kill", Kind.HIGHLIGHT, false),
	DEATHLESS_RUN("Longest run without dying", Kind.HIGHLIGHT, false),
	BEST_DAY("Most profitable day", Kind.HIGHLIGHT, false),
	NEW_BOSSES("Bosses first killed", Kind.HIGHLIGHT, false),
	LUCK("Luck on uniques", Kind.HIGHLIGHT, false),
	BEST_MONTH("Most profitable month (year card)", Kind.HIGHLIGHT, false),
	BEST_TRIP_RATE("Highest GP/hr on a trip", Kind.HIGHLIGHT, false),
	BIGGEST_TRIP("Most kills in one trip", Kind.HIGHLIGHT, false),
	RICHEST_BOSS("Most loot per kill", Kind.HIGHLIGHT, false),
	CHEAPEST_BOSS("Lowest cost per kill", Kind.HIGHLIGHT, false),
	WORST_TRIP("Biggest loss on a trip", Kind.HIGHLIGHT, false),
	MOST_USED_SUPPLY("Most used food or potion", Kind.HIGHLIGHT, false),
	SUPPLY_BILL("Most spent on one supply", Kind.HIGHLIGHT, false),
	CHARGES_USED("Most charges used", Kind.HIGHLIGHT, false),
	FAVOURITE_WEAPON("Most used weapon", Kind.HIGHLIGHT, false),
	BUSIEST_HOUR("Busiest hour of the day", Kind.HIGHLIGHT, false),
	LONGEST_DAY("Most time fighting in a day", Kind.HIGHLIGHT, false),
	UNIQUES("Uniques and pets", Kind.SECTION, true),
	ALL_TIME_TOP_LOOT("Top bosses by loot", Kind.ALL_TIME, true),
	ALL_TIME_MOST_KILLED("Most killed", Kind.ALL_TIME, true),
	ALL_TIME_BIGGEST_DROPS("Most valuable drops", Kind.ALL_TIME, true),
	ALL_TIME_PETS("Pets", Kind.ALL_TIME, true);

	public enum Kind
	{
		/**
		 * A block of the year and month cards.
		 */
		SECTION,
		/**
		 * One line of their Highlights.
		 */
		HIGHLIGHT,
		/**
		 * A block of the all-time card.
		 */
		ALL_TIME,
	}

	/**
	 * In the saved choice, before the name of a section that is off unless ticked.
	 */
	private static final String TICKED = "+";

	private final String label;
	private final Kind kind;
	/**
	 * On a card unless unticked; the others are off until ticked.
	 */
	private final boolean defaultOn;

	WrappedSection(String label, Kind kind, boolean defaultOn)
	{
		this.label = label;
		this.kind = kind;
		this.defaultOn = defaultOn;
	}

	/**
	 * On the all-time card; the others are on the year and month cards.
	 */
	public boolean isAllTime()
	{
		return kind == Kind.ALL_TIME;
	}

	/**
	 * @return the sections left off when nothing has been chosen
	 */
	public static Set<WrappedSection> defaults()
	{
		Set<WrappedSection> hidden = EnumSet.noneOf(WrappedSection.class);
		for (WrappedSection section : values())
		{
			if (!section.defaultOn)
			{
				hidden.add(section);
			}
		}
		return hidden;
	}

	/**
	 * @param saved the choice as {@link #save} wrote it: the names of sections unticked, and "+" with the name of each
	 *              ticked one that is off by default; null or empty for no choice made
	 * @return the sections left off; names it doesn't know (from a newer version) are ignored
	 */
	public static Set<WrappedSection> parse(String saved)
	{
		Set<WrappedSection> hidden = defaults();
		if (saved == null)
		{
			return hidden;
		}
		for (String name : saved.split(","))
		{
			String trimmed = name.trim();
			try
			{
				if (trimmed.startsWith(TICKED))
				{
					hidden.remove(valueOf(trimmed.substring(TICKED.length())));
				}
				else if (!trimmed.isEmpty())
				{
					hidden.add(valueOf(trimmed));
				}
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
			if (section.defaultOn && hidden.contains(section))
			{
				names.add(section.name());
			}
			else if (!section.defaultOn && !hidden.contains(section))
			{
				names.add(TICKED + section.name());
			}
		}
		return names.toString();
	}
}
