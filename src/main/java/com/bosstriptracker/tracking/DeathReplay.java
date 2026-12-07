package com.bosstriptracker.tracking;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.ui.DrawManager;
import net.runelite.client.util.Filepath;

/**
 * An optional replay of a death: a small picture of the game each tick, the last {@link #FRAMES} kept, made into a GIF
 * when you die. Off unless asked for, and only at solo bosses. A frame is asked for on the client thread and
 * everything else (scaling, keeping, encoding, writing) happens on this class's own thread.
 */
@Slf4j
public class DeathReplay
{
	/**
	 * The frames kept: one a tick, 12 seconds.
	 */
	public static final int FRAMES = 20;
	/**
	 * A frame's width; the height follows the game's shape.
	 */
	public static final int WIDTH = 480;
	/**
	 * A game tick in hundredths of a second, as a GIF counts delays.
	 */
	static final int TICK_DELAY = 60;
	/**
	 * The last frame is held longer before the replay starts again.
	 */
	static final int LAST_DELAY = 200;

	private final DrawManager drawManager;
	private final ExecutorService executor;
	/**
	 * Only touched on the executor's thread.
	 */
	private final Deque<BufferedImage> frames = new ArrayDeque<>();
	/**
	 * A frame has been asked for and not drawn yet: no second request is queued behind it, so requests can't pile up
	 * while the game isn't being drawn.
	 */
	private final AtomicBoolean waiting = new AtomicBoolean();

	public DeathReplay(DrawManager drawManager, ExecutorService executor)
	{
		this.drawManager = drawManager;
		this.executor = executor;
	}

	/**
	 * Asks for the next frame the game draws. Client thread, once a tick.
	 *
	 * @param logical the game's own size, which the hidden areas are measured in (a stretched game is drawn larger)
	 * @param hidden  areas to black out, such as the chatbox; may be empty
	 */
	void capture(Dimension logical, List<Rectangle> hidden)
	{
		List<Rectangle> areas = new ArrayList<>(hidden);
		if (!areas.isEmpty() && (logical == null || logical.width <= 0 || logical.height <= 0))
		{
			// Without the game's size the areas can't be placed: no picture rather than one with the chat showing
			return;
		}
		if (!waiting.compareAndSet(false, true))
		{
			return;
		}
		drawManager.requestNextFrameListener(image ->
		{
			waiting.set(false);
			submit(() -> add(image, logical, areas));
		});
	}

	/**
	 * Forgets the frames kept: the trip is over, or the replay was turned off.
	 */
	void clear()
	{
		submit(frames::clear);
	}

	/**
	 * Makes the frames kept into a GIF and forgets them.
	 *
	 * @param file  where to write it; asked for on this class's thread
	 * @param saved told the file's path once it is written (on this class's thread); not called when nothing was
	 *              written
	 */
	void finish(Callable<Filepath> file, Consumer<String> saved)
	{
		submit(() ->
		{
			List<BufferedImage> replay = new ArrayList<>(frames);
			frames.clear();
			if (replay.size() < 2)
			{
				return;
			}
			try
			{
				Filepath target = file.call();
				target.getParent().createDirectories();
				// Written under another name first: a half-written file is never taken for the replay
				Filepath unfinished = target.getParent().joinSegment(target.getFileName() + ".tmp");
				try (OutputStream out = unfinished.openOutputStream(StandardOpenOption.CREATE,
					StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE))
				{
					encode(replay, out);
				}
				try
				{
					unfinished.moveTo(target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
				}
				catch (IOException e)
				{
					unfinished.moveTo(target, StandardCopyOption.REPLACE_EXISTING);
				}
				saved.accept(target.toString());
			}
			catch (Exception e)
			{
				log.warn("Unable to save the death replay", e);
			}
		});
	}

	private void add(Image image, Dimension logical, List<Rectangle> hidden)
	{
		BufferedImage frame = frame(image, logical, hidden);
		if (frame == null)
		{
			return;
		}
		BufferedImage last = frames.peekLast();
		if (last != null && (last.getWidth() != frame.getWidth() || last.getHeight() != frame.getHeight()))
		{
			// The game was resized: a GIF's frames are all one size
			frames.clear();
		}
		frames.addLast(frame);
		while (frames.size() > FRAMES)
		{
			frames.removeFirst();
		}
	}

	/**
	 * A drawn frame made small, with the hidden areas blacked out.
	 *
	 * @return the frame, or null if the image has no size yet
	 */
	static BufferedImage frame(Image image, Dimension logical, List<Rectangle> hidden)
	{
		int width = image.getWidth(null);
		int height = image.getHeight(null);
		if (width <= 0 || height <= 0)
		{
			return null;
		}
		Dimension size = frameSize(width, height);
		BufferedImage frame = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = frame.createGraphics();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g.drawImage(image, 0, 0, size.width, size.height, null);
			g.setColor(Color.BLACK);
			for (Rectangle area : hidden)
			{
				Rectangle scaled = scale(area, logical, size);
				if (scaled != null)
				{
					g.fillRect(scaled.x, scaled.y, scaled.width, scaled.height);
				}
			}
		}
		finally
		{
			g.dispose();
		}
		return frame;
	}

	/**
	 * @return a frame's size for a game drawn this large: {@link #WIDTH} wide at most, the same shape, never enlarged
	 */
	static Dimension frameSize(int width, int height)
	{
		if (width <= WIDTH)
		{
			return new Dimension(width, height);
		}
		return new Dimension(WIDTH, Math.max(1, (int) Math.round((double) height * WIDTH / width)));
	}

	/**
	 * An area of the game in a frame's pixels, a pixel wider all round so that rounding never leaves an edge showing.
	 *
	 * @param logical the size the area is measured in
	 * @return the area in the frame, or null if it lies outside it or the sizes aren't known
	 */
	static Rectangle scale(Rectangle area, Dimension logical, Dimension frame)
	{
		if (area == null || logical == null || logical.width <= 0 || logical.height <= 0 || area.isEmpty())
		{
			return null;
		}
		double sx = (double) frame.width / logical.width;
		double sy = (double) frame.height / logical.height;
		int left = (int) Math.floor(area.x * sx) - 1;
		int top = (int) Math.floor(area.y * sy) - 1;
		int right = (int) Math.ceil((area.x + area.width) * sx) + 1;
		int bottom = (int) Math.ceil((area.y + area.height) * sy) + 1;
		Rectangle scaled = new Rectangle(left, top, right - left, bottom - top).intersection(new Rectangle(frame));
		return scaled.isEmpty() ? null : scaled;
	}

	/**
	 * Writes frames as a GIF that loops, a tick a frame, pausing on the last.
	 */
	static void encode(List<BufferedImage> frames, OutputStream out) throws IOException
	{
		Iterator<ImageWriter> writers = ImageIO.getImageWritersBySuffix("gif");
		if (!writers.hasNext())
		{
			throw new IOException("No GIF writer");
		}
		ImageWriter writer = writers.next();
		// In memory: ImageIO's own cache would write temporary files elsewhere
		try (ImageOutputStream stream = new MemoryCacheImageOutputStream(out))
		{
			writer.setOutput(stream);
			ImageWriteParam param = writer.getDefaultWriteParam();
			writer.prepareWriteSequence(null);
			for (int i = 0; i < frames.size(); i++)
			{
				BufferedImage frame = frames.get(i);
				IIOMetadata metadata = writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(frame), param);
				String format = metadata.getNativeMetadataFormatName();
				IIOMetadataNode root = (IIOMetadataNode) metadata.getAsTree(format);
				IIOMetadataNode control = child(root, "GraphicControlExtension");
				control.setAttribute("disposalMethod", "none");
				control.setAttribute("userInputFlag", "FALSE");
				control.setAttribute("transparentColorFlag", "FALSE");
				control.setAttribute("delayTime", String.valueOf(i == frames.size() - 1 ? LAST_DELAY : TICK_DELAY));
				control.setAttribute("transparentColorIndex", "0");
				if (i == 0)
				{
					// Loop for ever
					IIOMetadataNode extension = new IIOMetadataNode("ApplicationExtension");
					extension.setAttribute("applicationID", "NETSCAPE");
					extension.setAttribute("authenticationCode", "2.0");
					extension.setUserObject(new byte[]{1, 0, 0});
					child(root, "ApplicationExtensions").appendChild(extension);
				}
				metadata.setFromTree(format, root);
				writer.writeToSequence(new IIOImage(frame, null, metadata), param);
			}
			writer.endWriteSequence();
		}
		finally
		{
			writer.dispose();
		}
	}

	private static IIOMetadataNode child(IIOMetadataNode root, String name)
	{
		for (int i = 0; i < root.getLength(); i++)
		{
			if (root.item(i).getNodeName().equalsIgnoreCase(name))
			{
				return (IIOMetadataNode) root.item(i);
			}
		}
		IIOMetadataNode node = new IIOMetadataNode(name);
		root.appendChild(node);
		return node;
	}

	private void submit(Runnable task)
	{
		try
		{
			executor.execute(task);
		}
		catch (RejectedExecutionException e)
		{
			// The plugin is shutting down
		}
	}
}
