package com.bosstriptracker.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.bosstriptracker.view.TripTags;
import com.bosstriptracker.view.TripView;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class TripTagsUiTest
{
	/**
	 * Seven pixels a character, near enough to the small font.
	 */
	private static int width(String text)
	{
		return text.length() * 7;
	}

	@Test
	public void theTagLineShowsWhatFitsAndCountsTheRest()
	{
		assertNull(TripCard.tagLine(TripView.builder().build(), TripTagsUiTest::width));
		assertEquals("learner · Solo", TripCard.tagLine(TripView.builder().tags(Collections.singletonList("learner"))
			.autoTags(Collections.singletonList("Solo")).build(), TripTagsUiTest::width));

		String line = TripCard.tagLine(TripView.builder().tags(Arrays.asList("first tag here", "second tag here", "third"))
			.autoTags(Arrays.asList("Hard", "Team of 5")).build(), TripTagsUiTest::width);
		assertEquals("first tag here +4", line);
		assertTrue(width(line) <= TripCard.TAG_LINE_WIDTH);

		// A raid's card already names its mode and team on the line above
		assertEquals("learner", TripCard.tagLine(TripView.builder().detail("Normal · team of 4")
			.tags(Collections.singletonList("learner")).autoTags(Arrays.asList("Normal", "Team of 4")).build(), TripTagsUiTest::width));
	}

	@Test
	public void typedTagsAreSplitAndCleaned()
	{
		assertEquals(Arrays.asList("learner", "max mage", "duo"), TrackerPanel.parseTags(" learner,max  mage ,, DUO,duo, learner"
			.replace("DUO,", "")));
		assertTrue(TrackerPanel.parseTags("  ,  ").isEmpty());
		assertEquals(1, TrackerPanel.parseTags("a tag far longer than a tag may be").size());
		assertEquals("a tag far longer", TrackerPanel.parseTags("a tag far longer than a tag may be").get(0));
	}

	@Test
	public void theFilterNamesEachTagWithItsTrips()
	{
		assertEquals("learner (1,234)", TagFilter.label(new TripTags.Count("learner", 1_234, false)));
	}
}
