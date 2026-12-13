package com.bosstriptracker.ui;

import com.bosstriptracker.*;
import com.bosstriptracker.view.*;
import java.awt.*;
import java.util.*;
import javax.swing.*;
import net.runelite.client.ui.*;

/**
 * Customize: what goes on the Wrapped and all-time cards, a tick for each section and highlight. Nothing is saved
 * until Save.
 */
class CardCustomizer extends JDialog
{
	private final transient PanelActions actions;
	private final Map<WrappedSection, JCheckBox> boxes = new EnumMap<>(WrappedSection.class);

	CardCustomizer(Component parent, PanelActions actions)
	{
		super(parent == null ? null : SwingUtilities.getWindowAncestor(parent), "Customize the share cards", ModalityType.MODELESS);
		this.actions = actions;
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);

		JPanel content = new JPanel(new BorderLayout());
		content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		JScrollPane options = new JScrollPane(options(), ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
			ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		options.setBorder(BorderFactory.createEmptyBorder());
		options.getVerticalScrollBar().setUnitIncrement(16);
		content.add(options, BorderLayout.CENTER);
		content.add(buttons(), BorderLayout.SOUTH);
		setContentPane(content);
		setSize(440, 720);
		setLocationRelativeTo(getOwner());
	}

	/**
	 * A tick for every section, under a heading for each card or list it belongs to.
	 */
	private JPanel options()
	{
		JPanel list = new JPanel();
		list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
		Set<WrappedSection> hidden = actions.wrappedHidden();
		for (WrappedSection.Kind kind : WrappedSection.Kind.values())
		{
			JLabel heading = UiFormat.heading(kind == WrappedSection.Kind.SECTION ? "Year and month cards"
				: kind == WrappedSection.Kind.HIGHLIGHT ? "Their highlights" : "All-time card");
			heading.setForeground(ColorScheme.BRAND_ORANGE);
			heading.setBorder(BorderFactory.createEmptyBorder(list.getComponentCount() == 0 ? 0 : 10, 0, 2, 0));
			list.add(heading);
			if (kind == WrappedSection.Kind.HIGHLIGHT)
			{
				JLabel note = new JLabel("A card lists the first " + Wrapped.MAX_HIGHLIGHTS + " ticked with something new to show.");
				note.setFont(FontManager.getRunescapeSmallFont());
				note.setAlignmentX(LEFT_ALIGNMENT);
				list.add(note);
			}
			JPanel grid = new JPanel(new GridLayout(0, 1));
			grid.setAlignmentX(LEFT_ALIGNMENT);
			for (WrappedSection section : WrappedSection.values())
			{
				if (section.getKind() == kind)
				{
					JCheckBox box = new JCheckBox(section.getLabel(), !hidden.contains(section));
					box.setFont(FontManager.getRunescapeSmallFont());
					boxes.put(section, box);
					grid.add(box);
				}
			}
			list.add(grid);
		}
		JPanel top = new JPanel(new BorderLayout());
		top.add(list, BorderLayout.NORTH);
		return top;
	}

	private JPanel buttons()
	{
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
		buttons.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
		JButton defaults = new JButton("Defaults");
		defaults.setToolTipText("Tick what a card shows to start with; Save keeps it");
		defaults.addActionListener(e ->
		{
			Set<WrappedSection> start = WrappedSection.defaults();
			boxes.forEach((section, box) -> box.setSelected(!start.contains(section)));
		});
		JButton screenshots = new JButton("Fill in from screenshots...");
		screenshots.setToolTipText(Texts.get("screenshots.tip"));
		screenshots.addActionListener(e -> actions.readScreenshots(this));
		buttons.add(screenshots);
		JButton cancel = new JButton("Cancel");
		cancel.addActionListener(e -> dispose());
		JButton save = new JButton("Save");
		save.addActionListener(e ->
		{
			actions.setWrappedHidden(hidden());
			dispose();
		});
		buttons.add(defaults);
		buttons.add(cancel);
		buttons.add(save);
		return buttons;
	}

	/**
	 * @return the sections left off, as ticked now
	 */
	Set<WrappedSection> hidden()
	{
		Set<WrappedSection> hidden = EnumSet.noneOf(WrappedSection.class);
		boxes.forEach((section, box) ->
		{
			if (!box.isSelected())
			{
				hidden.add(section);
			}
		});
		return hidden;
	}
}
