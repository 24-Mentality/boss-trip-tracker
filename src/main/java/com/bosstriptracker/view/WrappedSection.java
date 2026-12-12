package com.bosstriptracker.view;

import java.util.*;
import lombok.*;

/**
 * The parts of a Wrapped card that can be left off it. The names are saved with the choice: never rename one.
 */
@Getter
public enum WrappedSection
{
	LOOT_BY_BOSS("Loot by boss", Kind.SECTION),
	// Highlights, in the order a card lists them: it shows the first Wrapped.MAX_HIGHLIGHTS that are ticked, have
	// something to say and don't tell a story an earlier one told
	BEST_BOSS("Most profitable boss per hour", Kind.HIGHLIGHT),
	BEST_TRIP("Most profitable trip", Kind.HIGHLIGHT),
	BEST_MONTH("Most profitable month (day, on a month card)", Kind.HIGHLIGHT),
	MOST_USED_SUPPLY("Most used food or potion", Kind.HIGHLIGHT),
	SUPPLY_BILL("Most spent on one supply", Kind.HIGHLIGHT),
	CHARGES_USED("Most charges used", Kind.HIGHLIGHT),
	LUCK("Luck on uniques", Kind.HIGHLIGHT),
	MOST_DEATHS("Most deaths at one boss", Kind.HIGHLIGHT),
	DRIEST_STREAK("Driest streak", Kind.HIGHLIGHT),
	// These three in this order, so a year's card and a month's fill a spare place with the same kind of line: most
	// months pass no round kill count
	NEW_LOG_SLOTS("New collection log slots", Kind.HIGHLIGHT),
	RETURN_ON_SUPPLIES("Loot for every GP spent", Kind.HIGHLIGHT),
	KC_MILESTONE("KC milestone passed", Kind.HIGHLIGHT),
	UNIQUES("Most valuable drops and pets", Kind.SECTION),
	BIGGEST_DROP("Drop of the month / year", Kind.SECTION),
	ALL_TIME_TOP_LOOT("Top bosses by loot", Kind.ALL_TIME),
	ALL_TIME_MOST_KILLED("Most killed", Kind.ALL_TIME),
	ALL_TIME_BIGGEST_DROPS("Most valuable drops", Kind.ALL_TIME),
	ALL_TIME_TOP_DROP("Drop of all-time", Kind.ALL_TIME),
	ALL_TIME_HIGHLIGHTS("Highlights", Kind.ALL_TIME),
	ALL_TIME_PETS("Pets", Kind.ALL_TIME);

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
	private final String label;
	private final Kind kind;

	WrappedSection(String label, Kind kind)
	{
		this.label = label;
		this.kind = kind;
	}

	public boolean isAllTime()
	{
		return kind == Kind.ALL_TIME;
	}

	/**
	 * The sections switched off, by name; a name this version doesn't have (and "+NAME", the ticks of highlights that are
	 * gone) is passed over.
	 */
	public static Set<WrappedSection> parse(String saved)
	{
		Set<WrappedSection> hidden = EnumSet.noneOf(WrappedSection.class);
		for (String name : saved == null ? new String[0] : saved.split(","))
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
