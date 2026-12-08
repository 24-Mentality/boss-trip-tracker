package com.bosstriptracker.view;

/**
 * How a Wrapped or all-time card is laid out. The names are saved with the choice: never rename one.
 */
public enum CardShape
{
	/**
	 * Its sections side by side, close to the shape a chat app shows a picture in before it is clicked.
	 */
	WIDE,
	/**
	 * One column, as wide as the side panel: a long picture, as a phone shows one.
	 */
	TALL;

	/**
	 * @param saved the name as saved; null, empty or unknown for no choice made
	 */
	public static CardShape parse(String saved)
	{
		return TALL.name().equals(saved) ? TALL : WIDE;
	}
}
