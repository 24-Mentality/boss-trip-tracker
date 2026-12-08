package com.bosstriptracker.ui;

import com.bosstriptracker.view.DeathRecapView;
import com.bosstriptracker.view.PanelState;
import com.bosstriptracker.view.AllTimePvm;
import com.bosstriptracker.view.CardShape;
import com.bosstriptracker.view.Wrapped;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.time.ZoneId;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.client.chat.ChatColorType;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.ui.DrawManager;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.client.util.ImageCapture;

/**
 * Makes a share card: renders it, copies it to the clipboard and saves it with RuneLite's screenshot utility (to
 * the screenshots folder, under "Boss Trip Tracker"), then confirms in the game chat. Nothing is uploaded.
 */
@Slf4j
public class ShareCardExporter
{
	private static final String SCREENSHOT_FOLDER = "Boss Trip Tracker";
	/**
	 * Item icons normally load at once; don't wait longer than this for one that doesn't.
	 */
	private static final int ICON_WAIT_MS = 3000;

	private final Client client;
	private final ItemManager itemManager;
	private final SpriteManager spriteManager;
	private final ImageCapture imageCapture;
	private final ChatMessageManager chatMessageManager;
	private final ExecutorService executor;
	private final ShareCardRenderer renderer = new ShareCardRenderer(ZoneId.systemDefault());
	private final WrappedRenderer wrappedRenderer = new WrappedRenderer(ZoneId.systemDefault());
	private final AllTimePvmRenderer allTimeRenderer = new AllTimePvmRenderer(ZoneId.systemDefault());
	private final DeathRecapRenderer recapRenderer = new DeathRecapRenderer(ZoneId.systemDefault());

	public ShareCardExporter(Client client, ItemManager itemManager, SpriteManager spriteManager, ImageCapture imageCapture,
		ChatMessageManager chatMessageManager, ExecutorService executor)
	{
		this.client = client;
		this.itemManager = itemManager;
		this.spriteManager = spriteManager;
		this.imageCapture = imageCapture;
		this.chatMessageManager = chatMessageManager;
		this.executor = executor;
	}

	/**
	 * Call on the Swing thread.
	 *
	 * @param onMessage shows a message in the panel when the game chat can't (not logged in, or nothing to share)
	 * @param onCopied  called on the Swing thread once the image is on the clipboard
	 */
	public void share(PanelState state, boolean showName, boolean detailed, Consumer<String> onMessage, Runnable onCopied)
	{
		ShareCard card = state == null ? null : ShareCard.from(state, showName, System.currentTimeMillis());
		if (card == null)
		{
			onMessage.accept("Log in first so there is something to share.");
			return;
		}
		withIcons(iconIds(card), Collections.emptySet(), icons -> export(renderer.render(card, icons.items::get, detailed),
			card.getBossName() + " share card", icons.missing, onMessage, onCopied));
	}

	/**
	 * Copies and saves a Wrapped card. Call on the Swing thread.
	 */
	public void share(Wrapped card, CardShape shape, Consumer<String> onMessage, Runnable onCopied)
	{
		// The renderer says which icons it draws, so none it draws goes unloaded
		withIcons(WrappedRenderer.itemIcons(card), WrappedRenderer.spriteIcons(card), icons ->
			export(wrappedRenderer.render(card, shape, icons.items::get, icons.sprites::get), card.getTitle(), icons.missing,
				onMessage, onCopied));
	}

	/**
	 * Copies and saves the all-time card. Call on the Swing thread.
	 */
	public void share(AllTimePvm card, CardShape shape, Consumer<String> onMessage, Runnable onCopied)
	{
		withIcons(AllTimePvmRenderer.itemIcons(card), AllTimePvmRenderer.spriteIcons(card), icons ->
			export(allTimeRenderer.render(card, shape, icons.items::get, icons.sprites::get), AllTimePvm.TITLE, icons.missing,
				onMessage, onCopied));
	}

	/**
	 * Copies and saves a death recap card. Call on the Swing thread.
	 */
	public void share(DeathRecapView recap, Consumer<String> onMessage, Runnable onCopied)
	{
		export(recapRenderer.render(recap), recap.getBossName() + " death recap", 0, onMessage, onCopied);
	}

	/**
	 * After a unique or pet: saves the share card to the screenshots folder (not the clipboard). Call on the Swing
	 * thread.
	 */
	public void saveAutomatically(PanelState state, boolean showName, boolean detailed)
	{
		ShareCard card = state == null ? null : ShareCard.from(state, showName, System.currentTimeMillis());
		if (card != null)
		{
			withIcons(iconIds(card), Collections.emptySet(), icons -> save(renderer.render(card, icons.items::get, detailed),
				card.getBossName() + " share card", card.getBossName() + " share card", "saved to your screenshots folder"));
		}
	}

	/**
	 * After a unique or pet: saves an image of the whole RuneLite window, the sidebar included. Call on the Swing
	 * thread.
	 */
	public void saveWindow(DrawManager drawManager, String bossName)
	{
		WindowScreenshot.capture(drawManager, client.getCanvas(), image ->
			save(image, bossName + " drop", "Screenshot", "of the RuneLite window saved to your screenshots folder"));
	}

	private void save(BufferedImage image, String fileName, String what, String done)
	{
		try
		{
			executor.execute(() ->
			{
				if (client.getGameState() != GameState.LOGGED_IN)
				{
					return;
				}
				imageCapture.saveScreenshot(image, fileName, SCREENSHOT_FOLDER, false, false);
				chatMessageManager.queue(QueuedMessage.builder()
					.type(ChatMessageType.GAMEMESSAGE)
					.runeLiteFormattedMessage(new ChatMessageBuilder()
						.append(ChatColorType.HIGHLIGHT)
						.append(what)
						.append(ChatColorType.NORMAL)
						.append(" " + done + " (" + SCREENSHOT_FOLDER + ").")
						.build())
					.build());
			});
		}
		catch (RejectedExecutionException e)
		{
			// Plugin is shutting down
		}
	}

	private static Set<Integer> iconIds(ShareCard card)
	{
		Set<Integer> ids = new LinkedHashSet<>();
		ids.add(card.getIconItemId());
		for (ShareCard.Drop drop : card.getDrops())
		{
			ids.add(drop.getItemId());
		}
		return ids;
	}

	/**
	 * The icons a card is drawn with.
	 */
	private static final class Icons
	{
		final Map<Integer, Image> items = new ConcurrentHashMap<>();
		/**
		 * By sprite id: the hiscores' icons of bosses.
		 */
		final Map<Integer, Image> sprites = new ConcurrentHashMap<>();
		/**
		 * How many hadn't loaded when the wait for them ended: the card is drawn without those.
		 */
		int missing;
	}

	/**
	 * @param items   item ids
	 * @param sprites sprite ids
	 * @param then    called on the Swing thread once every icon has loaded, or after a short wait
	 */
	private void withIcons(Set<Integer> items, Set<Integer> sprites, Consumer<Icons> then)
	{
		Icons icons = new Icons();
		if (items.isEmpty() && sprites.isEmpty())
		{
			then.accept(icons);
			return;
		}

		// Icons load asynchronously, on the client thread
		AtomicInteger pending = new AtomicInteger(items.size() + sprites.size());
		AtomicBoolean done = new AtomicBoolean();
		Runnable finish = () ->
		{
			if (done.compareAndSet(false, true))
			{
				icons.missing = pending.get();
				then.accept(icons);
			}
		};
		Runnable loaded = () ->
		{
			if (pending.decrementAndGet() == 0)
			{
				SwingUtilities.invokeLater(finish);
			}
		};
		for (int id : items)
		{
			AsyncBufferedImage image = itemManager.getImage(id);
			icons.items.put(id, image);
			image.onLoaded(loaded);
		}
		for (int id : sprites)
		{
			spriteManager.getSpriteAsync(id, 0, image ->
			{
				icons.sprites.put(id, image);
				loaded.run();
			});
		}
		Timer fallback = new Timer(ICON_WAIT_MS, e -> finish.run());
		fallback.setRepeats(false);
		fallback.start();
	}

	/**
	 * @param what         the image's name, in the chat message and as its file name, e.g. "Vorkath share card"
	 * @param missingIcons how many of its icons hadn't loaded when it was drawn
	 */
	private void export(BufferedImage image, String what, int missingIcons, Consumer<String> onMessage, Runnable onCopied)
	{
		try
		{
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new ImageSelection(image), null);
		}
		catch (IllegalStateException e)
		{
			log.warn("Clipboard unavailable for the share card", e);
			onMessage.accept("The clipboard is busy; try again.");
			return;
		}
		onCopied.run();
		if (missingIcons > 0)
		{
			onMessage.accept(missingIcons + (missingIcons == 1 ? " icon hadn't" : " icons hadn't") + " loaded when the card was drawn, so"
				+ " it is missing from the picture. Share it again in a moment.");
		}

		String fileName = what;
		try
		{
			executor.execute(() ->
			{
				// The screenshot utility refuses on the login screen, and the chat isn't visible there either
				if (client.getGameState() != GameState.LOGGED_IN)
				{
					SwingUtilities.invokeLater(() -> onMessage.accept("Copied to the clipboard. Log in to also save it to"
						+ " your screenshots folder."));
					return;
				}
				imageCapture.saveScreenshot(image, fileName, SCREENSHOT_FOLDER, false, false);
				chatMessageManager.queue(QueuedMessage.builder()
					.type(ChatMessageType.GAMEMESSAGE)
					.runeLiteFormattedMessage(new ChatMessageBuilder()
						.append(ChatColorType.HIGHLIGHT)
						.append(what)
						.append(ChatColorType.NORMAL)
						.append(" copied to your clipboard and saved to your screenshots folder (" + SCREENSHOT_FOLDER + ").")
						.build())
					.build());
			});
		}
		catch (RejectedExecutionException e)
		{
			// Plugin is shutting down; the clipboard copy still happened
		}
	}

	/**
	 * An image on the clipboard.
	 */
	private static class ImageSelection implements Transferable
	{
		private final Image image;

		ImageSelection(Image image)
		{
			this.image = image;
		}

		@Override
		public DataFlavor[] getTransferDataFlavors()
		{
			return new DataFlavor[]{DataFlavor.imageFlavor};
		}

		@Override
		public boolean isDataFlavorSupported(DataFlavor flavor)
		{
			return DataFlavor.imageFlavor.equals(flavor);
		}

		@Override
		public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException
		{
			if (!isDataFlavorSupported(flavor))
			{
				throw new UnsupportedFlavorException(flavor);
			}
			return image;
		}
	}
}
