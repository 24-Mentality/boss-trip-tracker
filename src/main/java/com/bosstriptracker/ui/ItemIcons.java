package com.bosstriptracker.ui;

import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import net.runelite.client.game.ItemManager;
import net.runelite.client.util.AsyncBufferedImage;

/**
 * Where the panel's item icons come from: RuneLite's item manager in the client.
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
	 * @return null without an item manager (nothing is drawn where an icon would be)
	 */
	static ItemIcons of(ItemManager itemManager)
	{
		if (itemManager == null)
		{
			return null;
		}
		return (itemId, quantity, onImage) ->
		{
			AsyncBufferedImage image = itemManager.getImage(itemId, quantity, false);
			image.onLoaded(() -> SwingUtilities.invokeLater(() -> onImage.accept(image)));
			onImage.accept(image);
		};
	}
}
