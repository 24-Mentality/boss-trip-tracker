package com.bosstriptracker.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.google.common.util.concurrent.MoreExecutors;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import net.runelite.client.ui.DrawManager;
import net.runelite.client.util.Filepath;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.w3c.dom.Node;

public class DeathReplayTest
{
	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	@Test
	public void twentyFramesReadBackAsALoopingGif() throws Exception
	{
		List<BufferedImage> frames = new ArrayList<>();
		for (int i = 0; i < DeathReplay.FRAMES; i++)
		{
			frames.add(picture(480, 270, new Color(i * 12, 40, 200 - i * 9)));
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		DeathReplay.encode(frames, out);

		ImageReader reader = ImageIO.getImageReadersBySuffix("gif").next();
		try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(out.toByteArray())))
		{
			reader.setInput(in);
			assertEquals(DeathReplay.FRAMES, reader.getNumImages(true));
			assertEquals(480, reader.getWidth(0));
			assertEquals(270, reader.getHeight(0));
			// A tick a frame, a pause on the last, and it loops
			assertEquals("60", attribute(reader, 0, "GraphicControlExtension", "delayTime"));
			assertEquals("60", attribute(reader, 18, "GraphicControlExtension", "delayTime"));
			assertEquals("200", attribute(reader, 19, "GraphicControlExtension", "delayTime"));
			assertEquals("NETSCAPE", attribute(reader, 0, "ApplicationExtension", "applicationID"));
			// The first frame's colour survives the palette
			Color first = new Color(reader.read(0).getRGB(10, 10));
			assertTrue(first.toString(), Math.abs(first.getBlue() - 200) < 12 && first.getRed() < 12);
		}
		finally
		{
			reader.dispose();
		}
	}

	@Test
	public void aFrameIsMadeSmallAndNeverLarger()
	{
		assertEquals(new Dimension(480, 270), DeathReplay.frameSize(1920, 1080));
		assertEquals(new Dimension(480, 270), DeathReplay.frameSize(3840, 2160));
		// The fixed-size game: 765 x 503
		assertEquals(new Dimension(480, 316), DeathReplay.frameSize(765, 503));
		assertEquals(new Dimension(400, 300), DeathReplay.frameSize(400, 300));
		assertEquals(new Dimension(480, 1), DeathReplay.frameSize(100_000, 1));
	}

	@Test
	public void theChatboxIsBlackedOutWhateverTheGameIsStretchedTo()
	{
		Rectangle chatbox = new Rectangle(0, 338, 519, 165);
		Dimension logical = new Dimension(765, 503);
		// Not stretched: frame 480 x 316 of a 765 x 503 game
		Rectangle plain = DeathReplay.scale(chatbox, logical, new Dimension(480, 316));
		assertTrue(plain.toString(), plain.x == 0 && plain.y <= 212 && plain.x + plain.width >= 326 && plain.y + plain.height == 316);

		// Stretched to 1530 x 1006 on screen: the frame is the same picture, so the same area
		BufferedImage drawn = picture(1530, 1006, Color.WHITE);
		BufferedImage frame = DeathReplay.frame(drawn, logical, Collections.singletonList(chatbox));
		assertEquals(480, frame.getWidth());
		assertEquals(316, frame.getHeight());
		assertEquals(Color.BLACK.getRGB(), frame.getRGB(5, 300));
		assertEquals(Color.BLACK.getRGB(), frame.getRGB(320, 215));
		assertEquals(Color.WHITE.getRGB(), frame.getRGB(5, 200));
		assertEquals(Color.WHITE.getRGB(), frame.getRGB(340, 300));

		// Nothing to hide, or nothing known about the game's size: the picture as it is
		assertEquals(Color.WHITE.getRGB(), DeathReplay.frame(drawn, logical, Collections.emptyList()).getRGB(5, 300));
		assertNull(DeathReplay.scale(chatbox, null, new Dimension(480, 316)));
		assertNull(DeathReplay.scale(chatbox, new Dimension(0, 0), new Dimension(480, 316)));
		assertNull(DeathReplay.scale(new Rectangle(900, 900, 10, 10), logical, new Dimension(480, 316)));
		assertNull(DeathReplay.scale(new Rectangle(0, 0, 0, 0), logical, new Dimension(480, 316)));
	}

	@Test
	public void theLastTwentyFramesBecomeTheFile() throws Exception
	{
		List<Consumer<Image>> requests = new ArrayList<>();
		DrawManager drawManager = new DrawManager()
		{
			@Override
			public void requestNextFrameListener(Consumer<Image> listener)
			{
				requests.add(listener);
			}
		};
		DeathReplay replay = new DeathReplay(drawManager, MoreExecutors.newDirectExecutorService());
		Path root = temp.getRoot().toPath();
		Filepath file = Filepath.Unchecked.getRooted(root).joinSegment("death-recaps-1").joinSegment("recap-5.gif");
		List<String> saved = new ArrayList<>();

		// Chat to hide but no game size to place it by: no picture is asked for
		replay.capture(null, Arrays.asList(new Rectangle(0, 338, 519, 165)));
		assertTrue(requests.isEmpty());

		// A picture asked for and not yet drawn: no second request queues up behind it
		replay.capture(new Dimension(765, 503), Collections.emptyList());
		replay.capture(new Dimension(765, 503), Collections.emptyList());
		assertEquals(1, requests.size());
		requests.remove(0).accept(picture(765, 503, Color.RED));
		replay.clear();

		// One frame is no replay
		replay.capture(new Dimension(765, 503), Collections.emptyList());
		requests.remove(0).accept(picture(765, 503, Color.RED));
		replay.finish(() -> file, saved::add);
		assertTrue(saved.isEmpty());

		for (int i = 0; i < 25; i++)
		{
			replay.capture(new Dimension(765, 503), Arrays.asList(new Rectangle(0, 338, 519, 165)));
			requests.remove(0).accept(picture(765, 503, Color.GREEN));
		}
		replay.finish(() -> file, saved::add);
		assertEquals(1, saved.size());
		assertTrue(saved.get(0), saved.get(0).endsWith("recap-5.gif"));
		byte[] gif = Files.readAllBytes(root.resolve("death-recaps-1").resolve("recap-5.gif"));
		// Written under another name and moved into place: nothing half-written is left behind
		try (java.util.stream.Stream<Path> files = Files.list(root.resolve("death-recaps-1")))
		{
			assertEquals(1, files.count());
		}
		ImageReader reader = ImageIO.getImageReadersBySuffix("gif").next();
		try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(gif)))
		{
			reader.setInput(in);
			assertEquals(DeathReplay.FRAMES, reader.getNumImages(true));
			assertEquals(480, reader.getWidth(0));
		}
		finally
		{
			reader.dispose();
		}

		// The frames were used up: nothing is left for another file
		saved.clear();
		replay.finish(() -> file, saved::add);
		assertTrue(saved.isEmpty());

		// Cleared frames aren't a replay either, and a resized game starts over
		replay.capture(new Dimension(765, 503), Collections.emptyList());
		requests.remove(0).accept(picture(765, 503, Color.GREEN));
		replay.capture(new Dimension(765, 503), Collections.emptyList());
		requests.remove(0).accept(picture(765, 503, Color.GREEN));
		replay.capture(new Dimension(1000, 700), Collections.emptyList());
		requests.remove(0).accept(picture(1000, 700, Color.GREEN));
		replay.finish(() -> file, saved::add);
		assertTrue(saved.isEmpty());
		replay.capture(new Dimension(765, 503), Collections.emptyList());
		requests.remove(0).accept(picture(765, 503, Color.GREEN));
		replay.capture(new Dimension(765, 503), Collections.emptyList());
		requests.remove(0).accept(picture(765, 503, Color.GREEN));
		replay.clear();
		replay.finish(() -> file, saved::add);
		assertTrue(saved.isEmpty());
		assertNotNull(file);
	}

	private static String attribute(ImageReader reader, int frame, String node, String attribute) throws Exception
	{
		IIOMetadataNode root = (IIOMetadataNode) reader.getImageMetadata(frame).getAsTree("javax_imageio_gif_image_1.0");
		Node found = find(root, node);
		return found == null ? null : found.getAttributes().getNamedItem(attribute).getNodeValue();
	}

	private static Node find(Node node, String name)
	{
		if (node.getNodeName().equals(name))
		{
			return node;
		}
		for (int i = 0; i < node.getChildNodes().getLength(); i++)
		{
			Node found = find(node.getChildNodes().item(i), name);
			if (found != null)
			{
				return found;
			}
		}
		return null;
	}

	private static BufferedImage picture(int width, int height, Color color)
	{
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setColor(color);
		g.fillRect(0, 0, width, height);
		g.dispose();
		return image;
	}
}
