package com.bosstriptracker.ui;

import com.bosstriptracker.view.CardShape;
import com.bosstriptracker.view.Wrapped;
import com.bosstriptracker.view.WrappedSection;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * Customize: what goes on the Wrapped and all-time cards, with the year's, the month's and the all-time card drawn
 * beside the choices as they would be exported, again after every change. Nothing is saved until Save.
 */
@Slf4j
class CardCustomizer extends JDialog
{
	/**
	 * How long after a change the card is drawn again, so a run of clicks draws it once.
	 */
	private static final int REDRAW_DELAY_MS = 120;
	private static final String LOADING = "Making the cards...";
	private static final Color GREYED = ColorScheme.MEDIUM_GRAY_COLOR;

	private final transient PanelActions actions;
	private final Map<WrappedSection, JCheckBox> boxes = new EnumMap<>(WrappedSection.class);
	private final JRadioButton wide = new JRadioButton("Wide: two columns, the size a chat's preview shows best");
	private final JRadioButton tall = new JRadioButton("Tall: one column, for a phone");
	private final JCheckBox tiles = new JCheckBox("Most valuable drops as tiles");
	private final JCheckBox actualSize = new JCheckBox("Exported size");
	private final JTabbedPane tabs = new JTabbedPane();
	private final Map<CardPreviews.Kind, JLabel> images = new EnumMap<>(CardPreviews.Kind.class);
	private final Map<CardPreviews.Kind, BufferedImage> drawn = new EnumMap<>(CardPreviews.Kind.class);
	private final JLabel status = new JLabel(LOADING);
	private final JLabel highlightNote = new JLabel();
	private final Timer redraw;
	private Color normal;
	private transient CardPreviews previews;
	/**
	 * Counts the changes, so a drawing finished after a later change is thrown away.
	 */
	private int generation;
	private boolean closed;

	CardCustomizer(Component parent, PanelActions actions, YearMonth month)
	{
		super(parent == null ? null : SwingUtilities.getWindowAncestor(parent), "Customize the share cards", ModalityType.MODELESS);
		this.actions = actions;
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		redraw = new Timer(REDRAW_DELAY_MS, e -> drawShown());
		redraw.setRepeats(false);

		JPanel content = new JPanel(new BorderLayout(10, 0));
		content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		JScrollPane options = new JScrollPane(options(), JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
			JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		options.setBorder(BorderFactory.createEmptyBorder());
		options.getVerticalScrollBar().setUnitIncrement(16);
		options.setPreferredSize(new Dimension(400, 0));
		content.add(options, BorderLayout.WEST);
		content.add(preview(), BorderLayout.CENTER);
		content.add(buttons(), BorderLayout.SOUTH);
		setContentPane(content);
		setSize(1100, 780);
		setLocationRelativeTo(getOwner());

		actions.previewCards(month, loaded ->
		{
			if (closed)
			{
				return;
			}
			previews = loaded;
			for (CardPreviews.Kind kind : CardPreviews.Kind.values())
			{
				tabs.setTitleAt(kind.ordinal(), loaded.tabName(kind, tabs.getTitleAt(kind.ordinal())));
			}
			// Open on a card there is
			if (!loaded.has(shownKind()))
			{
				for (CardPreviews.Kind kind : CardPreviews.Kind.values())
				{
					if (loaded.has(kind))
					{
						tabs.setSelectedIndex(kind.ordinal());
						break;
					}
				}
			}
			drawShown();
		});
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
				highlightNote.setFont(FontManager.getRunescapeSmallFont());
				highlightNote.setAlignmentX(LEFT_ALIGNMENT);
				highlightNote.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
				list.add(highlightNote);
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
					box.addActionListener(e -> changed(section.isAllTime() ? CardPreviews.Kind.ALL_TIME : null));
				}
			}
			JPanel grid = new JPanel(new GridLayout(0, 1));
			grid.setAlignmentX(LEFT_ALIGNMENT);
			group.forEach(grid::add);
			list.add(grid);
		}
		normal = tiles.getForeground();
		wide.addActionListener(e -> changed(shownKind()));
		tall.addActionListener(e -> changed(shownKind()));
		tiles.addActionListener(e -> changed(shownKind()));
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

	private JPanel preview()
	{
		JPanel preview = new JPanel(new BorderLayout(0, 6));
		String[] names = {"Year", "Month", "All-time"};
		for (CardPreviews.Kind kind : CardPreviews.Kind.values())
		{
			JLabel image = new JLabel(LOADING, SwingConstants.CENTER);
			image.setVerticalAlignment(SwingConstants.TOP);
			images.put(kind, image);
			JScrollPane scroll = new JScrollPane(image);
			scroll.getVerticalScrollBar().setUnitIncrement(24);
			scroll.getHorizontalScrollBar().setUnitIncrement(24);
			tabs.addTab(names[kind.ordinal()], scroll);
		}
		tabs.addChangeListener(e -> drawShown());
		preview.add(tabs, BorderLayout.CENTER);
		JPanel foot = new JPanel(new BorderLayout(8, 0));
		status.setFont(FontManager.getRunescapeSmallFont());
		foot.add(status, BorderLayout.CENTER);
		actualSize.setToolTipText("Show the card at the size it is saved and pasted (twice the size shown otherwise)");
		actualSize.addActionListener(e -> show(shownKind()));
		foot.add(actualSize, BorderLayout.EAST);
		preview.add(foot, BorderLayout.SOUTH);
		return preview;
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
			wide.setSelected(true);
			tiles.setSelected(false);
			changed(shownKind());
		});
		JButton cancel = new JButton("Cancel");
		cancel.addActionListener(e -> dispose());
		JButton save = new JButton("Save");
		save.addActionListener(e ->
		{
			actions.setWrappedHidden(hidden());
			actions.setWrappedShape(shape());
			actions.setDropsAsTiles(tiles.isSelected());
			dispose();
		});
		buttons.add(defaults);
		buttons.add(cancel);
		buttons.add(save);
		return buttons;
	}

	@Override
	public void dispose()
	{
		closed = true;
		redraw.stop();
		generation++;
		super.dispose();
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

	private CardShape shape()
	{
		return tall.isSelected() ? CardShape.TALL : CardShape.WIDE;
	}

	private CardPreviews.Kind shownKind()
	{
		int index = Math.max(0, tabs.getSelectedIndex());
		return CardPreviews.Kind.values()[index];
	}

	/**
	 * @param card the card the change is about, shown if it isn't; null for the year or month card, whichever is shown
	 *             (the year's when neither is)
	 */
	private void changed(CardPreviews.Kind card)
	{
		generation++;
		drawn.clear();
		CardPreviews.Kind target = card != null ? card : shownKind() == CardPreviews.Kind.ALL_TIME ? wrappedToShow() : shownKind();
		if (target != shownKind())
		{
			// The tab's own listener draws it
			tabs.setSelectedIndex(target.ordinal());
		}
		redraw.restart();
	}

	private CardPreviews.Kind wrappedToShow()
	{
		return previews != null && !previews.has(CardPreviews.Kind.YEAR) && previews.has(CardPreviews.Kind.MONTH)
			? CardPreviews.Kind.MONTH : CardPreviews.Kind.YEAR;
	}

	/**
	 * Draws the shown card off the Swing thread, unless it is drawn already.
	 */
	private void drawShown()
	{
		CardPreviews.Kind kind = shownKind();
		if (previews == null)
		{
			return;
		}
		if (drawn.containsKey(kind))
		{
			show(kind);
			return;
		}
		if (!previews.has(kind))
		{
			JLabel image = images.get(kind);
			image.setIcon(null);
			image.setText("<html><div style='width:320px;text-align:center'>" + previews.missing(kind) + "</div></html>");
			status.setText(" ");
			showHighlights(null);
			return;
		}
		CardPreviews cards = previews;
		Set<WrappedSection> hidden = hidden();
		CardShape shape = shape();
		boolean asTiles = tiles.isSelected();
		int asked = generation;
		status.setText("Drawing...");
		new SwingWorker<Drawn, Void>()
		{
			@Override
			protected Drawn doInBackground()
			{
				BufferedImage image = cards.render(kind, hidden, shape, asTiles);
				return new Drawn(image, cards.highlights(kind, hidden));
			}

			@Override
			protected void done()
			{
				if (asked != generation || closed)
				{
					return;
				}
				try
				{
					Drawn result = get();
					drawn.put(kind, result.image);
					highlightStates.put(kind, result.highlights);
					show(kind);
				}
				catch (InterruptedException e)
				{
					Thread.currentThread().interrupt();
				}
				catch (ExecutionException e)
				{
					log.warn("Couldn't draw the card preview", e.getCause());
					status.setText("The card couldn't be drawn.");
				}
			}
		}.execute();
	}

	private final Map<CardPreviews.Kind, WrappedRenderer.HighlightState> highlightStates = new EnumMap<>(CardPreviews.Kind.class);

	private static final class Drawn
	{
		final BufferedImage image;
		final WrappedRenderer.HighlightState highlights;

		Drawn(BufferedImage image, WrappedRenderer.HighlightState highlights)
		{
			this.image = image;
			this.highlights = highlights;
		}
	}

	private void show(CardPreviews.Kind kind)
	{
		BufferedImage image = drawn.get(kind);
		if (image == null || kind != shownKind())
		{
			return;
		}
		JLabel label = images.get(kind);
		label.setText(null);
		label.setIcon(new ImageIcon(actualSize.isSelected() ? image : CardPreviews.half(image)));
		label.revalidate();
		StringBuilder line = new StringBuilder(String.format("Saved and pasted at %,d x %,d px", image.getWidth(), image.getHeight()));
		if (kind != CardPreviews.Kind.ALL_TIME && previews.isRanksOnExport())
		{
			line.append(" · the Wise Old Man rank highlights are looked up on export, not here");
		}
		status.setText(line.toString());
		showHighlights(kind == CardPreviews.Kind.ALL_TIME ? null : highlightStates.get(kind));
	}

	/**
	 * Greys the ticked highlights the shown card leaves out, and says why in their tooltips.
	 *
	 * @param state null when the shown card has no highlights (the all-time card, or a card there isn't)
	 */
	private void showHighlights(WrappedRenderer.HighlightState state)
	{
		String card = tabs.getTitleAt(tabs.getSelectedIndex());
		highlightNote.setText(state == null ? " " : "On the " + card + " card: " + state.listed.size()
			+ ". Greyed: ticked, but not on it.");
		boxes.forEach((section, box) ->
		{
			if (section.getKind() != WrappedSection.Kind.HIGHLIGHT)
			{
				return;
			}
			if (state == null || !box.isSelected() || state.listed.contains(section))
			{
				box.setForeground(normal);
				box.setToolTipText(null);
				return;
			}
			box.setForeground(GREYED);
			box.setToolTipText(state.available.contains(section)
				? "Not on the " + card + " card: it already has " + Wrapped.MAX_HIGHLIGHTS + " highlights, or an earlier one tells the same story"
				: "Nothing to show for it on the " + card + " card");
		});
	}
}
