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
	// Highlights, in the order a card lists them: it shows the first Wrapped.MAX_HIGHLIGHTS that are ticked, have
	// something to say and don't tell a story an earlier one told. More are on to start with than a card holds, so
	// one that drops out has another to take its place
	BEST_BOSS("Most profitable boss (GP/hr)", Kind.HIGHLIGHT, true),
	BEST_TRIP("Most profitable trip", Kind.HIGHLIGHT, true),
	BEST_MONTH("Most profitable month (day, on a month card)", Kind.HIGHLIGHT, true),
	MOST_USED_SUPPLY("Most used food or potion", Kind.HIGHLIGHT, true),
	SUPPLY_BILL("Most spent on one supply", Kind.HIGHLIGHT, true),
	CHARGES_USED("Most charges used", Kind.HIGHLIGHT, true),
	LUCK("Luck on uniques", Kind.HIGHLIGHT, true),
	MOST_DEATHS("Most deaths at one boss", Kind.HIGHLIGHT, true),
	RANK_GAINED("Most hiscore ranks gained (Wise Old Man)", Kind.HIGHLIGHT, true),
	BEST_RANK("Best hiscore rank (Wise Old Man)", Kind.HIGHLIGHT, true),
	// These three in this order, so a year's card and a month's fill a spare place with the same kind of line: most
	// months pass no round kill count
	NEW_LOG_SLOTS("New collection log slots", Kind.HIGHLIGHT, true),
	RETURN_ON_SUPPLIES("Loot for every GP spent", Kind.HIGHLIGHT, true),
	KC_MILESTONE("Kill count milestone passed", Kind.HIGHLIGHT, true),
	MOST_OF_ONE_UNIQUE("Most of one unique", Kind.HIGHLIGHT, false),
	POTIONS_DRUNK("Potions drunk and food eaten", Kind.HIGHLIGHT, false),
	BEST_WEEKDAY("Most profitable weekday", Kind.HIGHLIGHT, false),
	FAVOURITE_WEAPON("Most used weapon", Kind.HIGHLIGHT, false),
	DRIEST_STREAK("Driest streak", Kind.HIGHLIGHT, false),
	DEATHLESS_RUN("Longest run without dying", Kind.HIGHLIGHT, false),
	BEST_DAY("Most profitable day", Kind.HIGHLIGHT, false),
	NEW_BOSSES("Bosses first killed", Kind.HIGHLIGHT, false),
	BEST_TRIP_RATE("Highest GP/hr on a trip", Kind.HIGHLIGHT, false),
	BIGGEST_TRIP("Most kills in one trip", Kind.HIGHLIGHT, false),
	UNIQUES("Most valuable drops and pets", Kind.SECTION, true),
	BIGGEST_DROP("Drop of the month / year", Kind.SECTION, true),
	ALL_TIME_TOP_LOOT("Top bosses by loot", Kind.ALL_TIME, true),
	ALL_TIME_MOST_KILLED("Most killed", Kind.ALL_TIME, true),
	ALL_TIME_BIGGEST_DROPS("Most valuable drops", Kind.ALL_TIME, true),
	ALL_TIME_TOP_DROP("Drop of all-time", Kind.ALL_TIME, true),
	ALL_TIME_HIGHLIGHTS("Highlights", Kind.ALL_TIME, true),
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
