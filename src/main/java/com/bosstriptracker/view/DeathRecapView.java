package com.bosstriptracker.view;

import com.bosstriptracker.model.DeathRecap;
import com.bosstriptracker.model.DeathRecord;
import com.bosstriptracker.pricing.ItemInfo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import lombok.Value;

/**
 * A death looked back on: what the recap recorded, in the words the panel and the recap card show. It says what
 * happened and nothing about what should have.
 */
@Value
public class DeathRecapView
{
	/**
	 * A game tick, in seconds.
	 */
	public static final double TICK_SECONDS = 0.6;

	public enum LineKind
	{
		HIT,
		HEAL,
		ATE
	}

	/**
	 * The end of a tick, for the graph.
	 */
	@Value
	public static class Point
	{
		int hitpoints;
		int prayer;
		/**
		 * The damage taken in the tick.
		 */
		int damage;
	}

	@Value
	public static class Line
	{
		/**
		 * Ticks before the death; 0 is the tick you died in.
		 */
		int ticksBefore;
		LineKind kind;
		String text;

		/**
		 * "-3.6s", or "0.0s" for the tick of the death.
		 */
		public String time()
		{
			return ticksBefore == 0 ? "0.0s" : String.format(Locale.ROOT, "-%.1fs", ticksBefore * TICK_SECONDS);
		}
	}

	String tripId;
	String bossName;
	long diedAt;
	int maxHitpoints;
	int maxPrayer;
	/**
	 * Oldest first; the last is the tick of the death.
	 */
	List<Point> points;
	List<Line> lines;
	/**
	 * The prayers on in the tick before the death landed, as the prayer book names them; empty for none.
	 */
	List<String> prayers;
	/**
	 * The damage taken over the ticks shown.
	 */
	int damage;
	/**
	 * What the death cost in fees, and in supplies used on the attempt; the second is null when it wasn't recorded.
	 */
	long fee;
	Long attemptSupplies;
	/**
	 * Where the death's replay was saved; null without one.
	 */
	String replayPath;

	public double seconds()
	{
		return points.size() * TICK_SECONDS;
	}

	/**
	 * @param death the trip's record of this death, for its cost; null if the trip no longer has it
	 */
	public static DeathRecapView of(DeathRecap recap, String bossName, DeathRecord death, ItemInfo items, String replayPath)
	{
		List<Point> points = new ArrayList<>();
		List<Line> lines = new ArrayList<>();
		int total = 0;
		int last = recap.getTicks().size() - 1;
		for (int i = 0; i <= last; i++)
		{
			DeathRecap.Tick tick = recap.getTicks().get(i);
			int before = last - i;
			int damage = 0;
			if (tick.getConsumed() != null)
			{
				for (int itemId : tick.getConsumed())
				{
					boolean potion = items.doseInfo(itemId) != null;
					lines.add(new Line(before, LineKind.ATE, (potion ? "Drank " : "Ate ") + withoutDoses(items.name(itemId))));
				}
			}
			if (tick.getHits() != null)
			{
				for (DeathRecap.Hit hit : tick.getHits())
				{
					if (hit.getKind().isDamage())
					{
						damage += hit.getAmount();
					}
					lines.add(new Line(before, hit.getKind() == DeathRecap.HitKind.HEAL ? LineKind.HEAL : LineKind.HIT, text(hit)));
				}
			}
			total += damage;
			points.add(new Point(tick.getHitpoints(), tick.getPrayer(), damage));
		}
		// The tick of the death can already show the prayers dropped by dying: the tick before is what was on
		List<String> prayers = new ArrayList<>();
		DeathRecap.Tick before = recap.getTicks().get(Math.max(0, last - 1));
		if (before.getPrayers() != null)
		{
			for (String prayer : before.getPrayers())
			{
				prayers.add(prayerName(prayer));
			}
		}
		return new DeathRecapView(recap.getTripId(), bossName, recap.getDiedAt(), recap.getMaxHitpoints(), recap.getMaxPrayer(),
			Collections.unmodifiableList(points), Collections.unmodifiableList(lines), Collections.unmodifiableList(prayers),
			total, death == null ? 0 : death.totalCost(), death == null ? null : death.getAttemptSupplyCost(), replayPath);
	}

	private static String text(DeathRecap.Hit hit)
	{
		switch (hit.getKind())
		{
			case DAMAGE:
			case BLOCK:
				return "Hit " + hit.getAmount() + ": " + (hit.getSource() == null ? "source unknown" : hit.getSource());
			case HEAL:
				return "Healed " + hit.getAmount();
			default:
				String kind = hit.getKind().name();
				return kind.charAt(0) + kind.substring(1).toLowerCase(Locale.ROOT) + " " + hit.getAmount();
		}
	}

	/**
	 * "PROTECT_FROM_MAGIC" as "Protect from Magic".
	 */
	static String prayerName(String prayer)
	{
		String name = prayer.startsWith("RP_") ? prayer.substring(3) : prayer;
		StringBuilder words = new StringBuilder();
		for (String word : name.toLowerCase(Locale.ROOT).split("_"))
		{
			if (word.isEmpty())
			{
				continue;
			}
			if (words.length() > 0)
			{
				words.append(' ');
			}
			boolean small = words.length() > 0 && (word.equals("from") || word.equals("of"));
			words.append(small ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1));
		}
		return words.toString();
	}

	/**
	 * "Saradomin brew(4)" as "Saradomin brew".
	 */
	static String withoutDoses(String name)
	{
		return name == null ? "something" : name.replaceAll("\\s*\\(\\d\\)$", "");
	}
}
