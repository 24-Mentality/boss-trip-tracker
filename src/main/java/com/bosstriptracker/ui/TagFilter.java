package com.bosstriptracker.ui;

import com.bosstriptracker.view.TripTags;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.client.ui.FontManager;

/**
 * "Trips: [All trips v]": limits History and Lifetime to the trips with one tag. Hidden while the boss's trips have
 * no tags to tell them apart.
 */
class TagFilter extends JPanel
{
	static final String ALL = "All trips";

	private final JComboBox<String> choice = new JComboBox<>();
	private final Consumer<String> onSelect;
	private List<TripTags.Count> shown;
	private String shownSelected;
	private final List<String> tags = new ArrayList<>();
	private boolean updating;

	/**
	 * @param onSelect gets the tag picked, or null for every trip
	 */
	TagFilter(Consumer<String> onSelect)
	{
		super(new BorderLayout(4, 0));
		this.onSelect = onSelect;
		setOpaque(false);
		setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));
		setAlignmentX(LEFT_ALIGNMENT);
		JLabel label = new JLabel("Trips");
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(UiFormat.MUTED_TEXT);
		choice.setFont(FontManager.getRunescapeSmallFont());
		choice.setFocusable(false);
		choice.setPrototypeDisplayValue("All trips");
		choice.setToolTipText(UiFormat.tooltip("Show only the trips with one tag: your own (right-click a trip in History"
			+ " to tag it) or one that follows from the trip, such as its mode or team size. The totals, records and"
			+ " charts follow; luck always counts every kill."));
		choice.addActionListener(e ->
		{
			int index = choice.getSelectedIndex();
			if (!updating && index >= 0)
			{
				onSelect.accept(index == 0 ? null : tags.get(index - 1));
			}
		});
		add(label, BorderLayout.WEST);
		add(choice, BorderLayout.CENTER);
		setVisible(false);
	}

	void update(List<TripTags.Count> counts, String selected)
	{
		if (counts == null)
		{
			counts = new ArrayList<>();
		}
		if (counts.equals(shown) && Objects.equals(selected, shownSelected))
		{
			return;
		}
		shown = counts;
		shownSelected = selected;
		updating = true;
		tags.clear();
		DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
		model.addElement(ALL);
		int index = 0;
		for (TripTags.Count count : counts)
		{
			tags.add(count.getTag());
			model.addElement(label(count));
			if (count.getTag().equalsIgnoreCase(selected))
			{
				index = tags.size();
			}
		}
		choice.setModel(model);
		choice.setSelectedIndex(index);
		updating = false;
		setVisible(!counts.isEmpty());
	}

	static String label(TripTags.Count count)
	{
		return count.getTag() + " (" + String.format(Locale.ROOT, "%,d", count.getTrips()) + ")";
	}

	@Override
	public Dimension getMaximumSize()
	{
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}
}
