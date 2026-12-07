package com.bosstriptracker.ui;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * GP amounts as players type them: "250m", "1.5b", "300k", "12,000,000", "12000000 gp".
 */
final class GpInput
{
	private static final Pattern AMOUNT = Pattern.compile("^([0-9]+(?:\\.[0-9]+)?)\\s*([kmb]?)\\s*(?:gp)?$");
	static final long MAX = 1_000_000_000_000L;

	private GpInput()
	{
	}

	/**
	 * @return the amount in GP, or null when the text isn't an amount (an item's name, say) or is out of range
	 */
	static Long parse(String text)
	{
		if (text == null)
		{
			return null;
		}
		Matcher m = AMOUNT.matcher(text.trim().toLowerCase(Locale.ROOT).replace(",", "").replace("_", ""));
		if (!m.matches())
		{
			return null;
		}
		long unit = "k".equals(m.group(2)) ? 1_000L : "m".equals(m.group(2)) ? 1_000_000L
			: "b".equals(m.group(2)) ? 1_000_000_000L : 1L;
		BigDecimal amount = new BigDecimal(m.group(1)).multiply(BigDecimal.valueOf(unit));
		if (amount.compareTo(BigDecimal.ONE) < 0 || amount.compareTo(BigDecimal.valueOf(MAX)) > 0)
		{
			return null;
		}
		return amount.longValue();
	}
}
