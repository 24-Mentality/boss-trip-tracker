package com.bosstriptracker.ui;

import com.bosstriptracker.view.BossOption;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.ListCellRenderer;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.client.util.ImageUtil;

/**
 * The dropdown at the top of the panel: Home first, then each boss's icon and name, with a green dot for the boss
 * whose trip is in progress and, in the open list, a "beta" tag for bosses not yet confirmed in game (the closed
 * dropdown has no room for it beside its arrow: the panel shows a note under it instead). Choosing an entry only
 * changes what the panel shows.
 */
class BossSelector extends JComboBox<BossOption>
{
	static final int ICON_WIDTH = 22;
	private static final int ICON_HEIGHT = 20;
	private static final Color LIVE = ColorScheme.PROGRESS_COMPLETE_COLOR;
	static final String BETA_TAG = "beta";

	private final ItemManager itemManager;
	private final ItemIcons sprites;
	private final Map<Integer, ImageIcon> icons = new HashMap<>();
	private List<BossOption> shown;
	/**
	 * Set while the list is changed from code, so it isn't taken as the user choosing a boss.
	 */
	private boolean updating;
	private BossOption chosen;

	/**
	 * @param sprites where game sprites come from (the Home entry's house); null to draw item icons only
	 */
	BossSelector(ItemManager itemManager, ItemIcons sprites, Consumer<String> onSelect)
	{
		this.itemManager = itemManager;
		this.sprites = sprites;
		setFont(FontManager.getRunescapeFont());
		setForeground(Color.WHITE);
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		setFocusable(false);
		setMaximumRowCount(16);
		setRenderer(new Renderer());
		setToolTipText(UiFormat.tooltip("Home is your account across every boss. A boss shows its Trip, History and"
			+ " Lifetime tabs."));
		addActionListener(e ->
		{
			BossOption option = (BossOption) getSelectedItem();
			if (updating || option == null)
			{
				return;
			}
			if (option.isHeader())
			{
				// A section header can't be chosen: back to the boss that was
				updating = true;
				try
				{
					setSelectedItem(chosen);
				}
				finally
				{
					updating = false;
				}
				return;
			}
			chosen = option;
			onSelect.accept(option.getId());
		});
		// Before the first state arrives there is still something to show
		update(java.util.Collections.emptyList(), BossOption.HOME_ID);
	}

	void update(List<BossOption> options, String selectedId)
	{
		updating = true;
		try
		{
			if (!Objects.equals(options, shown))
			{
				shown = options;
				setModel(new DefaultComboBoxModel<>(withHeaders(options).toArray(new BossOption[0])));
			}
			for (int i = 0; i < getItemCount(); i++)
			{
				BossOption option = getItemAt(i);
				if (!option.isHeader() && option.getId().equals(selectedId) && getSelectedItem() != option)
				{
					setSelectedItem(option);
					chosen = option;
				}
			}
		}
		finally
		{
			updating = false;
		}
	}

	/**
	 * Home first, then the bosses and raids, under their own headers when there are both.
	 */
	static List<BossOption> withHeaders(List<BossOption> options)
	{
		boolean anyRaid = options.stream().anyMatch(BossOption::isRaid);
		boolean anyBoss = options.stream().anyMatch(o -> !o.isRaid());
		List<BossOption> rows = new ArrayList<>();
		rows.add(BossOption.home());
		Boolean lastRaid = null;
		for (BossOption option : options)
		{
			if (anyRaid && anyBoss && (lastRaid == null || lastRaid != option.isRaid()))
			{
				rows.add(BossOption.header(option.isRaid() ? "Raids" : "Bosses", option.isRaid()));
				lastRaid = option.isRaid();
			}
			rows.add(option);
		}
		return rows;
	}

	/**
	 * An entry's icon: its sprite where it has one, and until that has loaded its item's.
	 */
	private Icon icon(BossOption option)
	{
		Icon item = icon(option.getIconItemId());
		int spriteId = option.getIconSpriteId();
		if (spriteId <= 0 || sprites == null || !(item instanceof ImageIcon) || ((ImageIcon) item).getImage() == null)
		{
			return item;
		}
		return icons.computeIfAbsent(-spriteId, id ->
		{
			ImageIcon icon = new ImageIcon(((ImageIcon) item).getImage());
			sprites.loadSprite(spriteId, image ->
			{
				if (image != null && image.getWidth() > 0 && image.getHeight() > 0)
				{
					icon.setImage(ImageUtil.resizeImage(image, ICON_WIDTH, ICON_HEIGHT, true));
					repaint();
				}
			});
			return icon;
		});
	}

	private Icon icon(int itemId)
	{
		if (itemManager == null)
		{
			return null;
		}
		return icons.computeIfAbsent(itemId, id ->
		{
			ImageIcon icon = new ImageIcon();
			AsyncBufferedImage image = itemManager.getImage(id);
			Runnable scaled = () ->
			{
				icon.setImage(ImageUtil.resizeImage(image, ICON_WIDTH, ICON_HEIGHT));
				repaint();
			};
			image.onLoaded(scaled);
			scaled.run();
			return icon;
		});
	}

	private class Renderer implements ListCellRenderer<BossOption>
	{
		private final JPanel panel = new JPanel(new BorderLayout(5, 0));
		private final JLabel name = new JLabel();
		private final JLabel beta = new JLabel(BETA_TAG);
		private final JLabel dot = new JLabel(new LiveDot());

		Renderer()
		{
			panel.setBorder(BorderFactory.createEmptyBorder(1, 3, 1, 3));
			name.setFont(FontManager.getRunescapeFont());
			name.setIconTextGap(5);
			beta.setFont(FontManager.getRunescapeSmallFont());
			beta.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			JPanel marks = new JPanel(new BorderLayout(4, 0));
			marks.setOpaque(false);
			marks.add(beta, BorderLayout.CENTER);
			marks.add(dot, BorderLayout.EAST);
			panel.add(name, BorderLayout.CENTER);
			panel.add(marks, BorderLayout.EAST);
		}

		@Override
		public Component getListCellRendererComponent(JList<? extends BossOption> list, BossOption option, int index,
			boolean selected, boolean focused)
		{
			boolean highlighted = selected && index >= 0;
			panel.setBackground(highlighted ? ColorScheme.DARK_GRAY_HOVER_COLOR : ColorScheme.DARKER_GRAY_COLOR);
			name.setForeground(Color.WHITE);
			if (option == null)
			{
				name.setText("");
				name.setIcon(null);
				beta.setVisible(false);
				dot.setVisible(false);
				return panel;
			}
			if (option.isHeader())
			{
				panel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
				name.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
				name.setFont(FontManager.getRunescapeSmallFont());
				name.setText(option.getName().toUpperCase());
				name.setIcon(null);
				beta.setVisible(false);
				dot.setVisible(false);
				return panel;
			}
			name.setFont(FontManager.getRunescapeFont());
			name.setText(option.getName());
			name.setIcon(icon(option));
			// Only in the open list (index -1 is the closed dropdown, which has the arrow to fit as well)
			beta.setVisible(option.isBeta() && index >= 0);
			dot.setVisible(option.isLive());
			dot.setToolTipText(option.isLive() ? "Trip in progress" : null);
			return panel;
		}
	}

	/**
	 * A small green circle marking the boss with a trip in progress.
	 */
	private static class LiveDot implements Icon
	{
		@Override
		public void paintIcon(Component c, Graphics g, int x, int y)
		{
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(LIVE);
			g2.fillOval(x + 1, y + 1, 7, 7);
			g2.dispose();
		}

		@Override
		public int getIconWidth()
		{
			return 9;
		}

		@Override
		public int getIconHeight()
		{
			return 9;
		}
	}

	@Override
	public Dimension getPreferredSize()
	{
		// Room for the icon without the row growing past the tab height
		Dimension size = super.getPreferredSize();
		return new Dimension(size.width, Math.max(size.height, ICON_HEIGHT + 8));
	}
}
