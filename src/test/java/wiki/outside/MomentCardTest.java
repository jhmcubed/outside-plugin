package wiki.outside;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.GZIPOutputStream;
import javax.imageio.ImageIO;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * A moment drawn as its link's picture (12/05/2026; MomentCard): the words for each kind of moment, and a moment read
 * and drawn: the one-tick and looping moments EncounterMomentTest's golden files hold, and, with MOMENT_CARD_FILE set to
 * a real moment.bin (a relay's, or the client's .moment), that one drawn to MOMENT_CARD_OUT for a look.
 */
public class MomentCardTest
{
	private static EncounterStrip.Summary summary(String foe)
	{
		EncounterStrip.Summary s = new EncounterStrip.Summary();
		s.foe = foe;
		s.ticks = 80;
		return s;
	}

	private static Map<String, Object> time(String t, boolean best)
	{
		Map<String, Object> o = new LinkedHashMap<>();
		o.put("boss", "Nex");
		o.put("time", t);
		if (best)
		{
			o.put("best", true);
		}
		return o;
	}

	@Test
	public void wordsSayWhatHappened()
	{
		EncounterStrip.Summary pb = summary("Nex");
		pb.times = new java.util.ArrayList<>(java.util.Arrays.asList(time("1:21.00", false), time("0:46.20", true)));
		assertArrayEquals(new String[]{"new personal best", "sburb ✼ Nex ✼ 0:46.20"}, MomentCard.words("sburb", pb));
		EncounterStrip.Summary slot = summary("Nex");
		slot.slots.add("Nexling");
		assertArrayEquals(new String[]{"new collection log slot", "sburb ✼ Nex ✼ Nexling"}, MomentCard.words("sburb", slot));
		EncounterStrip.Summary plain = summary("Nex");
		assertArrayEquals(new String[]{"recovered footage", "sburb ✼ Nex ✼ 0:48"}, MomentCard.words("sburb", plain));
		plain.kc = 1198;
		assertArrayEquals(new String[]{"kc 1,198", "sburb ✼ Nex ✼ 0:48"}, MomentCard.words("sburb", plain));
		EncounterStrip.Summary pet = summary("Heron");
		pet.glimpse = "pet";
		assertArrayEquals(new String[]{"a pet", "sburb ✼ Heron"}, MomentCard.words("sburb", pet));
		EncounterStrip.Summary level = summary("Fishing level 99");
		level.glimpse = "level";
		assertArrayEquals(new String[]{"level 99", "sburb ✼ Fishing"}, MomentCard.words("sburb", level));
	}

	@Test
	public void goldenMomentsDrawn() throws Exception
	{
		for (String hex : new String[]{EncounterMomentTest.GOLDEN_1, EncounterMomentTest.GOLDEN_2})
		{
			byte[] raw = hexBytes(hex);
			ByteArrayOutputStream gz = new ByteArrayOutputStream();
			try (GZIPOutputStream o = new GZIPOutputStream(gz))
			{
				o.write(raw);
			}
			MomentCard.Dots d = MomentCard.read(gz.toByteArray());
			assertEquals(5 + (hex == EncounterMomentTest.GOLDEN_2 ? d.n - 5 : 0), d.n);
			byte[] png = MomentCard.draw(raw, new String[]{"new personal best", "me ✼ Giant Mole ✼ 1:02"}, "outside.wiki/me");
			BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
			assertEquals(MomentCard.W, img.getWidth());
			assertEquals(MomentCard.H, img.getHeight());
			// (and turning: a looping GIF of 400 by 210, every frame, its screen as wide as the relay reads it)
			byte[] gif = MomentCard.turning(raw, new String[]{"a pet", "me \u273c Heron"}, "outside.wiki/me");
			assertEquals("GIF89a", new String(gif, 0, 6, java.nio.charset.StandardCharsets.US_ASCII));
			javax.imageio.ImageReader r = ImageIO.getImageReadersByFormatName("gif").next();
			r.setInput(ImageIO.createImageInputStream(new ByteArrayInputStream(gif)));
			assertEquals(MomentCard.TURN_FRAMES, r.getNumImages(true));
			assertEquals(400, r.getWidth(0));
			assertEquals(210, r.getHeight(0));
			assertEquals(400, (gif[6] & 0xff) | (gif[7] & 0xff) << 8);
			assertEquals(210, (gif[8] & 0xff) | (gif[9] & 0xff) << 8);
		}
	}

	@Test
	public void aRealMomentDrawn() throws Exception
	{
		String file = System.getenv("MOMENT_CARD_FILE");
		if (file == null)
		{
			return;
		}
		long t0 = System.nanoTime();
		byte[] png = MomentCard.draw(Files.readAllBytes(new File(file).toPath()),
			new String[]{"new personal best", "sburb ✼ Nex ✼ 0:46.20"}, "outside.wiki/sburb");
		System.out.println("drawn in " + (System.nanoTime() - t0) / 1_000_000 + " ms, " + png.length + " bytes");
		assertTrue(png.length > 1000);
		String out = System.getenv("MOMENT_CARD_OUT");
		if (out != null)
		{
			Files.write(new File(out).toPath(), png);
		}
		t0 = System.nanoTime();
		// (MOMENT_CARD_WORDS "what|line" and MOMENT_CARD_MARKS "a|b" for another moment's words and log slots)
		String[] words = System.getenv("MOMENT_CARD_WORDS") != null ? System.getenv("MOMENT_CARD_WORDS").split("\\|")
			: new String[]{"new personal best", "sburb \u273c Nex \u273c 0:46.20"};
		java.util.Set<String> marks = new java.util.HashSet<>();
		if (System.getenv("MOMENT_CARD_MARKS") != null)
		{
			marks.addAll(java.util.Arrays.asList(System.getenv("MOMENT_CARD_MARKS").split("\\|")));
		}
		byte[] raw = Files.readAllBytes(new File(file).toPath());
		long a0 = allocated();
		byte[] gif = MomentCard.turning(raw, words, "outside.wiki/sburb", marks);
		System.out.println("turned in " + (System.nanoTime() - t0) / 1_000_000 + " ms, " + gif.length + " bytes, "
			+ (allocated() - a0) / (1 << 20) + " MB allocated");
		if (out != null)
		{
			Files.write(new File(out.replace(".png", ".gif")).toPath(), gif);
		}
	}

	private static byte[] hexBytes(String hex)
	{
		byte[] b = new byte[hex.length() / 2];
		for (int i = 0; i < b.length; i++)
		{
			b[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
		}
		return b;
	}

	/** The GIF's own LZW (12/06/2026, written here for the client's memory): every frame read back by the JDK's reader
	 *  pixel for pixel, through a noisy frame (the table filled and cleared many times) and a plain one. */
	@Test
	public void theGifReadsBackExactly() throws Exception
	{
		java.util.Random rnd = new java.util.Random(7);
		int[] colours = new int[200];
		for (int i = 0; i < colours.length; i++)
		{
			colours[i] = (rnd.nextInt(32) << 3 | 4) << 16 | (rnd.nextInt(32) << 3 | 4) << 8 | (rnd.nextInt(32) << 3 | 4);
		}
		java.util.List<BufferedImage> frames = new java.util.ArrayList<>();
		for (int k = 0; k < 3; k++)
		{
			BufferedImage f = new BufferedImage(401, 211, BufferedImage.TYPE_INT_RGB);
			for (int y = 0; y < f.getHeight(); y++)
			{
				for (int x = 0; x < f.getWidth(); x++)
				{
					f.setRGB(x, y, k == 1 ? colours[(x / 7 + y / 5) % 3] : colours[rnd.nextInt(colours.length)]);
				}
			}
			frames.add(f);
		}
		byte[] gif = Gif.write(frames, 8);
		javax.imageio.ImageReader r = ImageIO.getImageReadersByFormatName("gif").next();
		r.setInput(ImageIO.createImageInputStream(new ByteArrayInputStream(gif)));
		assertEquals(3, r.getNumImages(true));
		for (int k = 0; k < 3; k++)
		{
			BufferedImage back = r.read(k);
			for (int y = 0; y < 211; y++)
			{
				for (int x = 0; x < 401; x++)
				{
					assertEquals("frame " + k + " at " + x + "," + y, frames.get(k).getRGB(x, y) & 0xffffff, back.getRGB(x, y) & 0xffffff);
				}
			}
		}
	}

	/** This thread's bytes allocated so far (the JDK's own count), -1 where it can't say. */
	static long allocated()
	{
		java.lang.management.ThreadMXBean b = java.lang.management.ManagementFactory.getThreadMXBean();
		return b instanceof com.sun.management.ThreadMXBean
			? ((com.sun.management.ThreadMXBean) b).getThreadAllocatedBytes(Thread.currentThread().getId()) : -1;
	}
}
