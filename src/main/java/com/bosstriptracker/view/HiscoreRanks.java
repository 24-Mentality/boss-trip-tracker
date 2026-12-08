package com.bosstriptracker.view;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.UnaryOperator;
import lombok.Value;

/**
 * The account's own places on the game's boss hiscores, as a tracking site reported them: where it stands now and,
 * over a period, where it stood at the start. Only ever the logged-in account's; nobody else's is asked for or kept.
 */
@Value
public class HiscoreRanks
{
	@Value
	public static class Boss
	{
		/**
		 * The site's name for the boss, such as "phantom_muspah".
		 */
		String metric;
		/**
		 * Kills and rank now; -1 for a boss the account isn't ranked at.
		 */
		int kills;
		int rank;
		/**
		 * Kills gained over the period, and the rank at its start; 0 and -1 when no period was asked for.
		 */
		int killsGained;
		int rankBefore;

		/**
		 * Places climbed over the period; 0 when the account wasn't ranked at both ends or didn't climb.
		 */
		public int ranksGained()
		{
			return rank > 0 && rankBefore > 0 ? Math.max(0, rankBefore - rank) : 0;
		}
	}

	List<Boss> bosses;

	/**
	 * @return the boss ranked highest, or null when the account is ranked at none
	 */
	public Boss best()
	{
		Boss best = null;
		for (Boss boss : bosses)
		{
			if (boss.getRank() > 0 && (best == null || boss.getRank() < best.getRank()))
			{
				best = boss;
			}
		}
		return best;
	}

	/**
	 * The highlights of a year or month: the best rank among the bosses killed in it, and the boss most places were
	 * climbed at.
	 *
	 * @param names a boss's name from the site's
	 */
	public List<Wrapped.Fact> facts(UnaryOperator<String> names)
	{
		Boss best = null;
		Boss climbed = null;
		for (Boss boss : bosses)
		{
			if (boss.getRank() > 0 && boss.getKillsGained() > 0 && (best == null || boss.getRank() < best.getRank()))
			{
				best = boss;
			}
			if (boss.ranksGained() > 0 && (climbed == null || boss.ranksGained() > climbed.ranksGained()))
			{
				climbed = boss;
			}
		}
		List<Wrapped.Fact> facts = new ArrayList<>();
		if (climbed != null)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.RANK_GAINED).name(names.apply(climbed.getMetric()))
				.amount(climbed.ranksGained()).other(climbed.getRank()).build());
		}
		if (best != null)
		{
			facts.add(Wrapped.Fact.builder().section(WrappedSection.BEST_RANK).name(names.apply(best.getMetric()))
				.amount(best.getRank()).other(best.getKills()).build());
		}
		return facts;
	}

	/**
	 * @param known bosses' names as the game and this plugin write them
	 * @return a boss's name from the site's ("phosanis_nightmare" is "Phosani's Nightmare"): the known name it matches,
	 * else the site's own with spaces and capitals
	 */
	public static UnaryOperator<String> namer(Collection<String> known)
	{
		Map<String, String> byKey = new HashMap<>();
		for (String name : known)
		{
			byKey.put(key(name), name);
		}
		return metric ->
		{
			String name = byKey.get(key(metric));
			return name != null ? name : plain(metric);
		};
	}

	/**
	 * A name with only its letters and digits, and no leading "the": the same for the site's and the game's spelling.
	 */
	static String key(String name)
	{
		String key = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
		return key.startsWith("the") && key.length() > 3 ? key.substring(3) : key;
	}

	private static String plain(String metric)
	{
		StringBuilder name = new StringBuilder();
		for (String word : metric.split("_"))
		{
			if (word.isEmpty())
			{
				continue;
			}
			boolean small = name.length() > 0 && (word.equals("of") || word.equals("the"));
			name.append(name.length() > 0 ? " " : "").append(small ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1));
		}
		return name.toString();
	}
}
