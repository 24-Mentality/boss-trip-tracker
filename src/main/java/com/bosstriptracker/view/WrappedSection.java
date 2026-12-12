package com.bosstriptracker.view;

import java.util.*;
import lombok.*;

/**
 * The parts of a Wrapped card that can be left off it. The names are saved with the choice: never rename one.
 */
@Getter
public enum WrappedSection
{
	// Highlights, in the order a card lists them: it shows the first Wrapped.MAX_HIGHLIGHTS that are ticked, have
	// something to say and don't tell a story an earlier one told
	BEST_BOSS(Kind.HIGHLIGHT),
	BEST_TRIP(Kind.HIGHLIGHT),
	BEST_MONTH(Kind.HIGHLIGHT),
	MOST_USED_SUPPLY(Kind.HIGHLIGHT),
	SUPPLY_BILL(Kind.HIGHLIGHT),
	CHARGES_USED(Kind.HIGHLIGHT),
	LUCK(Kind.HIGHLIGHT),
	MOST_DEATHS(Kind.HIGHLIGHT),
	DRIEST_STREAK(Kind.HIGHLIGHT),
	// These three in this order, so a year's card and a month's fill a spare place with the same kind of line: most
	// months pass no round kill count
	NEW_LOG_SLOTS(Kind.HIGHLIGHT),
	RETURN_ON_SUPPLIES(Kind.HIGHLIGHT),
	KC_MILESTONE(Kind.HIGHLIGHT),
	UNIQUES(Kind.SECTION),
	BIGGEST_DROP(Kind.SECTION);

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
	private final Kind kind;

	WrappedSection(Kind kind)
	{
		this.kind = kind;
	}
}
