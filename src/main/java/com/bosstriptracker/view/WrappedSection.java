package com.bosstriptracker.view;

import com.bosstriptracker.Texts;
import java.util.*;
import lombok.*;

/**
 * The parts of a Wrapped card that can be left off it. The names are saved with the choice: never rename one.
 */
@Getter
@RequiredArgsConstructor
public enum WrappedSection {
	LOOT_BY_BOSS(Kind.SECTION, true),
	// Highlights, in the order a card lists them: it shows the first Wrapped.MAX_HIGHLIGHTS that are ticked, have
	// something to say and don't tell a story an earlier one told. More are on to start with than a card holds, so
	// one that drops out has another to take its place
	BEST_BOSS,
	BEST_TRIP,
	BEST_MONTH,
	MOST_USED_SUPPLY,
	SUPPLY_BILL,
	CHARGES_USED,
	LUCK,
	MOST_DEATHS,
	DRIEST_STREAK,
	// These three in this order, so a year's card and a month's fill a spare place with the same kind of line: most
	// months pass no round kill count
	NEW_LOG_SLOTS,
	RETURN_ON_SUPPLIES,
	KC_MILESTONE,
	MOST_OF_ONE_UNIQUE(false),
	POTIONS_DRUNK(false),
	BEST_WEEKDAY(false),
	FAVOURITE_WEAPON(false),
	DEATHLESS_RUN(false),
	BEST_DAY(false),
	NEW_BOSSES(false),
	BEST_TRIP_RATE(false),
	BIGGEST_TRIP(false),
	UNIQUES(Kind.SECTION, true),
	BIGGEST_DROP(Kind.SECTION, true),
	ALL_TIME_TOP_LOOT(Kind.ALL_TIME, true),
	ALL_TIME_MOST_KILLED(Kind.ALL_TIME, true),
	ALL_TIME_BIGGEST_DROPS(Kind.ALL_TIME, true),
	ALL_TIME_TOP_DROP(Kind.ALL_TIME, true),
	ALL_TIME_HIGHLIGHTS(Kind.ALL_TIME, true),
	ALL_TIME_PETS(Kind.ALL_TIME, true);

	WrappedSection() {
		this(true);
	}

	WrappedSection(boolean defaultOn) {
		this(Kind.HIGHLIGHT, defaultOn);
	}

	public enum Kind {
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

	public String getLabel() {
		return Texts.get("wrapped." + name());
	}

	private final Kind kind;
	/**
	 * On a card unless unticked; the others are off until ticked.
	 */
	private final boolean defaultOn;

	/**
	 * @return the sections left off when nothing has been chosen
	 */
	public static Set<WrappedSection> defaults() {
		var hidden = EnumSet.noneOf(WrappedSection.class);
		Arrays.stream(values()).filter(section -> !section.defaultOn).forEach(hidden::add);
		return hidden;
	}

	/**
	 * @param saved the choice as {@link #save} wrote it: the names of sections unticked, and "+" with the name of each
	 *              ticked one that is off by default; null or empty for no choice made
	 * @return the sections left off; names it doesn't know (from a newer or older version) are ignored
	 */
	public static Set<WrappedSection> parse(String saved) {
		var hidden = defaults();
		for (var name : saved == null ? new String[0] : saved.split(",")) {
			String trimmed = name.trim();
			boolean ticked = trimmed.startsWith(TICKED);
			try {
				WrappedSection section = valueOf(ticked ? trimmed.substring(TICKED.length()) : trimmed);
				if (ticked) {
					hidden.remove(section);
				}
				else {
					hidden.add(section);
				}
			}
			catch (IllegalArgumentException e) {
				// Not a section this version has
			}
		}
		return hidden;
	}

	/**
	 * @return the choice as saved: empty when it is the one a card starts with
	 */
	public static String save(Set<WrappedSection> hidden) {
		var names = new StringJoiner(",");
		for (var section : values()) {
			if (section.defaultOn == hidden.contains(section)) {
				names.add(section.defaultOn ? section.name() : TICKED + section.name());
			}
		}
		return names.toString();
	}
}
