package com.bosstriptracker.model;

import java.util.*;
import java.util.function.*;
import lombok.*;

/**
 * The fields of the Loot Tracker's saved record that are used here.
 */
@Getter
public class LootTrackerRecord {
	int kills;
	long first;
	long last;
	/**
	 * Item id and quantity pairs.
	 */
	int[] drops;

	/**
	 * @param itemId the item a drop is counted as
	 * @return item id to quantity, a drop listed more than once added up
	 */
	public Map<Integer, Integer> dropMap(IntUnaryOperator itemId) {
		Map<Integer, Integer> map = new HashMap<>();
		if (drops != null) {
			for (int i = 0; i + 1 < drops.length; i += 2) {
				map.merge(itemId.applyAsInt(drops[i]), drops[i + 1], Integer::sum);
			}
		}
		return map;
	}
}
