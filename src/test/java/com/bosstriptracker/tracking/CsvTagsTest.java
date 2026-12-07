package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class CsvTagsTest
{
	@Test
	public void tagsAreOneQuotedField()
	{
		assertEquals("", HistoryKeeper.csvTags(Collections.emptyList()));
		assertEquals("\"learner\"", HistoryKeeper.csvTags(Collections.singletonList("learner")));
		assertEquals("\"max mage; duo, with \"\"a friend\"\"\"", HistoryKeeper.csvTags(Arrays.asList("max mage", "duo, with \"a friend\"")));
		// Never a formula in a spreadsheet, whatever an imported file held
		assertEquals("\"'=1+1; ok\"", HistoryKeeper.csvTags(Arrays.asList("=1+1", "ok")));
	}
}
