package com.bosstriptracker.ui;

import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.util.AsyncBufferedImage;

/**
 * Where the panel's icons come from: RuneLite's item and sprite managers in the client.
 */
interface ItemIcons
{
	/**
	 * Hands over an item's icon on the Swing thread: at once, and again when it has finished loading.
	 *
	 * @param quantity how many of the item the icon shows (coins draw as a larger pile)
	 */
	void load(int itemId, int quantity, Consumer<BufferedImage> onImage);

	/**
	 * Hands over a game sprite (a boss's icon on the hiscores) on the Swing thread once it has loaded; never, where
	 * there are no sprites to be had.
	 */
	default void loadSprite(int spriteId, Consumer<BufferedImage> onImage)
	{
	}

	/**
	 * @param spriteManager null to draw no sprites
	 * @return null without an item manager (nothing is drawn where an icon would be)
	 */
	static ItemIcons of(ItemManager itemManager, SpriteManager spriteManager)
	{
		if (itemManager == null)
		{
			return null;
		}
		return new ItemIcons()
		{
			@Override
			public void load(int itemId, int quantity, Consumer<BufferedImage> onImage)
			{
				AsyncBufferedImage image = itemManager.getImage(itemId, quantity, false);
				image.onLoaded(() -> SwingUtilities.invokeLater(() -> onImage.accept(image)));
				onImage.accept(image);
			}

			@Override
			public void loadSprite(int spriteId, Consumer<BufferedImage> onImage)
			{
				if (spriteManager != null)
				{
					spriteManager.getSpriteAsync(spriteId, 0, image -> SwingUtilities.invokeLater(() -> onImage.accept(image)));
				}
			}
		};
	}
}
