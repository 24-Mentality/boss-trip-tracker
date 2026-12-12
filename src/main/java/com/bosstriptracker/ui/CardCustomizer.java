package com.bosstriptracker.ui;

import com.bosstriptracker.view.*;
import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import net.runelite.client.ui.*;

/**
 * Customize: what goes on the Wrapped and all-time cards, and their shape. Nothing is saved until Save.
 */
class CardCustomizer extends JDialog
{
	private final transient PanelActions actions;
	private final Map<WrappedSection, JCheckBox> boxes = new EnumMap<>(WrappedSection.class);
	private final JRadioButton wide = new JRadioButton("Wide: two columns, the size a chat's preview shows best");
	private final JRadioButton tall = new JRadioButton("Tall: one column, for a phone");
	private final JCheckBox tiles = new JCheckBox("Most valuable drops as tiles");

	CardCustomizer(Component parent, PanelActions actions)
	{
		super(parent == null ? null : SwingUtilities.getWindowAncestor(parent), "Customize the share cards", ModalityType.MODELESS);
		this.actions = actions;
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);

		JPanel content = new JPanel(new BorderLayout(0, 0));
		content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		JScrollPane options = new JScrollPane(options(), JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
			JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		options.setBorder(BorderFactory.createEmptyBorder());
		options.getVerticalScrollBar().setUnitIncrement(16);
		content.add(options, BorderLayout.CENTER);
		content.add(buttons(), BorderLayout.SOUTH);
		setContentPane(content);
		setSize(440, 720);
		setLocationRelativeTo(getOwner());
	}

	private JPanel options()
	{
		JPanel list = new JPanel();
		list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
		list.add(heading("Every card", 0));
		boolean isTall = actions.wrappedShape() == CardShape.TALL;
		wide.setSelected(!isTall);
		tall.setSelected(isTall);
		ButtonGroup shapes = new ButtonGroup();
		for (JRadioButton shape : new JRadioButton[]{wide, tall})
		{
			shapes.add(shape);
			add(list, shape);
		}
		tiles.setSelected(actions.dropsAsTiles());
		add(list, tiles);

		Set<WrappedSection> hidden = actions.wrappedHidden();
		for (WrappedSection.Kind kind : WrappedSection.Kind.values())
		{
			String title = kind == WrappedSection.Kind.SECTION ? "Year and month cards"
				: kind == WrappedSection.Kind.HIGHLIGHT ? "Their highlights" : "All-time card";
			list.add(heading(title, 10));
			if (kind == WrappedSection.Kind.HIGHLIGHT)
			{
				JLabel note = new JLabel("A card lists the first " + Wrapped.MAX_HIGHLIGHTS + " ticked with something new to show.");
				note.setFont(FontManager.getRunescapeSmallFont());
				note.setAlignmentX(LEFT_ALIGNMENT);
				list.add(note);
			}
			List<JCheckBox> group = new ArrayList<>();
			for (WrappedSection section : WrappedSection.values())
			{
				if (section.getKind() == kind)
				{
					JCheckBox box = new JCheckBox(section.getLabel(), !hidden.contains(section));
					box.setFont(FontManager.getRunescapeSmallFont());
					boxes.put(section, box);
					group.add(box);
				}
			}
			JPanel grid = new JPanel(new GridLayout(0, 1));
			grid.setAlignmentX(LEFT_ALIGNMENT);
			group.forEach(grid::add);
			list.add(grid);
		}
		JPanel top = new JPanel(new BorderLayout());
		top.add(list, BorderLayout.NORTH);
		return top;
	}

	private static JLabel heading(String text, int above)
	{
		JLabel heading = new JLabel(text);
		heading.setFont(FontManager.getRunescapeBoldFont());
		heading.setForeground(ColorScheme.BRAND_ORANGE);
		heading.setBorder(BorderFactory.createEmptyBorder(above, 0, 2, 0));
		heading.setAlignmentX(LEFT_ALIGNMENT);
		return heading;
	}

	private static void add(JPanel list, JComponent component)
	{
		component.setAlignmentX(LEFT_ALIGNMENT);
		list.add(component);
	}

	private JPanel buttons()
	{
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
		buttons.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
		JButton defaults = new JButton("Defaults");
		defaults.setToolTipText("Tick everything a card can show; Save keeps it");
		defaults.addActionListener(e ->
		{
			boxes.values().forEach(box -> box.setSelected(true));
			wide.setSelected(true);
			tiles.setSelected(false);
		});
		JButton cancel = new JButton("Cancel");
		cancel.addActionListener(e -> dispose());
		JButton save = new JButton("Save");
		save.addActionListener(e ->
		{
			actions.setWrappedHidden(hidden());
			actions.setWrappedShape(tall.isSelected() ? CardShape.TALL : CardShape.WIDE);
			actions.setDropsAsTiles(tiles.isSelected());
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
