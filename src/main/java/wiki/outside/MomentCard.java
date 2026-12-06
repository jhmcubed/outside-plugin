package wiki.outside;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import javax.imageio.ImageIO;

/**
 * A fight's scene moment drawn as its link's picture (12/05/2026, update 10; Jace: "being able to see the glimpse or
 * encounter moment in discord directly would be cooler than having to go to the profile/link to see it"; and "an
 * animated rotating gif of the moment, just as the moments are on someones outside.wiki profile"): the moment turning
 * once round what it looks at, a looping GIF of 400 by 210 at 12.5 frames a second, a turn in 7.7 s (turning; at half the
 * frames if it came out past 4 MB, and the still picture, 1200 by 630, if even that did: draw), from the camera it was kept with at its anchor frame, as outside.wiki's moment.js draws it (its dots
 * splatted over the nearest surface and resolved through the site's 2 px ordered dither, on the black), the ground
 * items' names, the loot's window and the pet's line as the player's client drew them, and what happened written over
 * it ("new personal best", "new collection log slot", a pet, a level...). Sent with the upload as its "card" part; the
 * relay keeps it beside the moment and posts it to the page's Discord, and outside.wiki's fight preview shows it
 * (outstation's relay/src/discord.ts, "The picture").
 *
 * It reads the moment's own file (ghillie's replay/3d/MOMENT-FORMAT.md), so it draws whatever EncounterScene wrote, and
 * a test draws a real one. The camera is moment.js's keptView and viewMatrix; the splat its two passes and resolve, in
 * software. About two seconds for a turn, on the moments' own thread at the lowest priority, never the client's.
 */
final class MomentCard
{
	static final int W = 1200, H = 630;
	/** a picture at most, as the relay takes it (its CARD_MOST) */
	static final int MOST = 4 * 1024 * 1024;
	/** the view's own height and how far it's lifted, as the relay's sketch frames it (the caption's room below) */
	private static final int VH = 700, LIFT = 40;
	private static final int CELL = 2;
	private static final float COVER = 3.6f;
	private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
	static final Color LIME = new Color(0xb9ff00), TEAL = new Color(0x0494aa);

	private MomentCard()
	{
	}

	/** What happened, for the words over the picture: large, then the line under it. */
	static String[] words(String who, EncounterStrip.Summary s)
	{
		String foe = clean(s.foe instanceof String ? (String) s.foe : "a fight");
		// (a raid by its short name, not the bosses fought in it: 12/06/2026, Jace: "it should probably just say CoX, ToA,
		// TFA, or ToB")
		String raid = raidShort(s.label);
		if (raid != null)
		{
			foe = raid;
		}
		String name = clean(who);
		if (s.glimpse != null)
		{
			switch (s.glimpse)
			{
				case "pet":
					return new String[]{"a pet", line(name, "a pet".equals(foe) ? null : foe)};
				case "slot":
					return new String[]{"new collection log slot", line(name, foe)};
				case "task":
					return new String[]{"combat task", line(name, foe)};
				case "drop":
					return new String[]{"a big drop", line(name, foe)};
				case "purple":
					return new String[]{"a purple", line(name, foe)};
				case "kc":
				{
					java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(.*) kc ([\\d,]+)$").matcher(foe);
					return m.matches() ? new String[]{"kc " + m.group(2), line(name, m.group(1))} : new String[]{foe, name};
				}
				case "clue":
				{
					java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(.*) clue (\\d+)$").matcher(foe);
					// (its big drop named too, when the casket had one: 12/06/2026, Jace: "you could include big drops for clues")
					String drop = null;
					for (Object mk : s.marks)
					{
						if (mk instanceof Map && "drop".equals(((Map<?, ?>) mk).get("kind")) && drop == null)
						{
							drop = clean(String.valueOf(((Map<?, ?>) mk).get("what")));
						}
					}
					return m.matches() ? new String[]{m.group(1) + " clue", line(name, "number " + m.group(2), drop)} : new String[]{"a clue", line(name, foe, drop)};
				}
				case "quest":
					return new String[]{"quest complete", line(name, foe)};
				case "diary":
					return new String[]{"diary complete", line(name, foe)};
				case "xp":
				{
					java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(.*) (\\d+M xp)$").matcher(foe);
					return m.matches() ? new String[]{m.group(2), line(name, m.group(1))} : new String[]{foe, name};
				}
				case "death":
					return new String[]{"the subject fell", name};
				case "level":
				{
					java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(.*) level (\\d+)$").matcher(foe);
					return m.matches() ? new String[]{"level " + m.group(2), line(name, m.group(1))} : new String[]{foe, name};
				}
				default:
					return new String[]{"a glimpse", line(name, foe)};
			}
		}
		String best = null, last = null;
		if (s.times != null)
		{
			for (Object o : s.times)
			{
				if (o instanceof Map)
				{
					Object t = ((Map<?, ?>) o).get("time");
					if (t instanceof String)
					{
						last = (String) t;
						if (Boolean.TRUE.equals(((Map<?, ?>) o).get("best")) && best == null)
						{
							best = (String) t;
						}
					}
				}
			}
		}
		// (update 11: a purple marked on the raid says so first)
		for (Object mk : s.marks)
		{
			if (mk instanceof Map && "purple".equals(((Map<?, ?>) mk).get("kind")))
			{
				return new String[]{"a purple", line(name, foe, clean(String.valueOf(((Map<?, ?>) mk).get("what"))))};
			}
		}
		if (best != null)
		{
			return new String[]{"new personal best", line(name, foe, best)};
		}
		String time = last != null ? last : length((int) Math.round(s.ticks));
		if (!s.slots.isEmpty())
		{
			return new String[]{s.slots.size() > 1 ? "new collection log slots" : "new collection log slot", line(name, foe, String.join(", ", s.slots))};
		}
		// (12/05/2026, ghillie testing update 10: "recovered footage" said again what the top's mark says; an ordinary
		// kill's caption is its kill count, as the game gave it in the fight, so each kind of post has words of its own)
		if (s.diedIn())
		{
			return new String[]{"the subject fell", line(name, foe, time)};
		}
		return new String[]{s.kc > 0 ? "kc " + String.format(java.util.Locale.ROOT, "%,d", s.kc) : "recovered footage", line(name, foe, time)};
	}

	private static String length(int ticks)
	{
		int sec = Math.round(ticks * 0.6f);
		return sec / 60 + ":" + (sec % 60 < 10 ? "0" : "") + sec % 60;
	}

	private static String clean(String s)
	{
		String t = s == null ? "" : s.replaceAll("[\\u0000-\\u001f\\u007f]", " ").replaceAll("\\s+", " ").trim();
		return t.length() > 60 ? t.substring(0, 60) : t;
	}

	/** A raid's short name, as players say it, from the recording's label (its area), or null: not a raid. */
	static String raidShort(Object label)
	{
		if (!(label instanceof String))
		{
			return null;
		}
		String l = (String) label;
		return l.startsWith("Chambers of Xeric") ? "CoX" : l.startsWith("Theatre of Blood") ? "ToB"
			: l.startsWith("Tombs of Amascut") ? "ToA" : l.startsWith("The Fractured Archive") || l.startsWith("Fractured Archive") ? "TFA" : null;
	}

	private static String line(String... parts)
	{
		StringBuilder b = new StringBuilder();
		for (String p : parts)
		{
			if (p != null && !p.isEmpty())
			{
				b.append(b.length() > 0 ? " ✼ " : "").append(p);
			}
		}
		return clean(b.toString());
	}

	// ---- the file -------------------------------------------------------------------------------------------------

	/** The moment as drawn: every dot shown at the anchor frame, its place, colour, class and size. */
	static final class Dots
	{
		JsonObject meta;
		int n;
		float[] x, y, z, size;
		int[] rgb;
		byte[] cls;
		BufferedImage window, chat;
		/** the names whose ground items are always named and kept in view (the new log slots) */
		java.util.Set<String> marks = java.util.Collections.emptySet();
	}

	static Dots read(byte[] file) throws IOException
	{
		byte[] b = file;
		if (b.length > 2 && (b[0] & 0xff) == 0x1f && (b[1] & 0xff) == 0x8b)
		{
			try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(file)))
			{
				// (its size from the gzip's own trailer, so read into one array, not grown and copied: 12/06/2026)
				int size = file.length >= 18 ? ByteBuffer.wrap(file, file.length - 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt() : -1;
				b = size > 0 && size < (1 << 28) ? readExactly(in, size) : readAll(in);
			}
			if (b == null)
			{
				// (more than one gzip member, or a trailer that doesn't say: read as it comes)
				try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(file)))
				{
					b = readAll(in);
				}
			}
		}
		ByteBuffer bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);
		if (bb.getInt(0) != 0x544e4d4f)
		{
			throw new IOException("not a moment");
		}
		int flags = b[5] & 0xff, m = bb.getShort(6) & 0xffff, n = bb.getInt(8);
		JsonObject meta = new JsonParser().parse(new String(b, 12, m, StandardCharsets.UTF_8)).getAsJsonObject();
		int p = 12 + m;
		int anchor = meta.has("frame") ? meta.get("frame").getAsInt() : 0;

		// the still dots
		Dots d = new Dots();
		d.meta = meta;
		int[] still = new int[n];
		float[] sx = new float[n], sy = new float[n], sz = new float[n];
		byte[] sc = new byte[n];
		int vx = 0, vy = 0, vz = 0, r = 0, g = 0, bl = 0;
		for (int j = 0; j < n; j++)
		{
			vx = (short) (vx + unzig((b[p + j] & 0xff) | (b[p + n + j] & 0xff) << 8));
			vy = (short) (vy + unzig((b[p + 2 * n + j] & 0xff) | (b[p + 3 * n + j] & 0xff) << 8));
			vz = (short) (vz + unzig((b[p + 4 * n + j] & 0xff) | (b[p + 5 * n + j] & 0xff) << 8));
			r = (r + b[p + 6 * n + j]) & 0xff;
			g = (g + b[p + 7 * n + j]) & 0xff;
			bl = (bl + b[p + 8 * n + j]) & 0xff;
			sx[j] = vx;
			sy[j] = vy;
			sz[j] = vz;
			still[j] = r << 16 | g << 8 | bl;
			sc[j] = b[p + 9 * n + j];
		}
		p += 10 * n;

		// the moving dots at the anchor frame
		// (unboxed, grown as they fill: 12/06/2026)
		float[] mx = new float[1024], my = new float[1024], mz = new float[1024], ms = new float[1024];
		int[] mc = new int[1024];
		byte[] mk = new byte[1024];
		int mn = 0;
		if ((flags & 1) != 0 && p + 8 <= b.length)
		{
			int tracks = bb.getInt(p);
			int frames = bb.getShort(p + 4) & 0xffff;
			int row = p + 8;
			p = row + 12 * tracks;
			for (int t = 0; t < tracks; t++)
			{
				int from = bb.getShort(row + 12 * t) & 0xffff, len = bb.getShort(row + 12 * t + 2) & 0xffff;
				int tn = bb.getInt(row + 12 * t + 4);
				byte tc = b[row + 12 * t + 8];
				boolean shownPlanes = (b[row + 12 * t + 10] & 1) != 0;
				int thin = b[row + 12 * t + 11] & 0xff;
				float big = (float) Math.min(1.6, Math.sqrt(1 + thin));
				int[] col = new int[tn];
				int cr = 0, cg = 0, cb = 0;
				for (int i = 0; i < tn; i++)
				{
					cr = (cr + b[p + i]) & 0xff;
					cg = (cg + b[p + tn + i]) & 0xff;
					cb = (cb + b[p + 2 * tn + i]) & 0xff;
					col[i] = cr << 16 | cg << 8 | cb;
				}
				p += 3 * tn;
				int nb = (tn + 7) >> 3;
				int[] px = new int[tn], py = new int[tn], pz = new int[tn];
				int k = anchor - from;
				for (int f = 0; f < len; f++)
				{
					int ax = 0, ay = 0, az = 0;
					for (int i = 0; i < tn; i++)
					{
						int dx = unzig((b[p + i] & 0xff) | (b[p + tn + i] & 0xff) << 8);
						int dy = unzig((b[p + 2 * tn + i] & 0xff) | (b[p + 3 * tn + i] & 0xff) << 8);
						int dz = unzig((b[p + 4 * tn + i] & 0xff) | (b[p + 5 * tn + i] & 0xff) << 8);
						if (f == 0)
						{
							ax = (short) (ax + dx);
							ay = (short) (ay + dy);
							az = (short) (az + dz);
							px[i] = ax;
							py[i] = ay;
							pz[i] = az;
						}
						else
						{
							px[i] = (short) (px[i] + dx);
							py[i] = (short) (py[i] + dy);
							pz[i] = (short) (pz[i] + dz);
						}
					}
					p += 6 * tn;
					int vis = p;
					if (shownPlanes)
					{
						p += nb;
					}
					if (f == k)
					{
						for (int i = 0; i < tn; i++)
						{
							if (shownPlanes && ((b[vis + (i >> 3)] >> (i & 7)) & 1) == 0)
							{
								continue;
							}
							if (mn == mx.length)
							{
								int to = mn * 2;
								mx = java.util.Arrays.copyOf(mx, to);
								my = java.util.Arrays.copyOf(my, to);
								mz = java.util.Arrays.copyOf(mz, to);
								ms = java.util.Arrays.copyOf(ms, to);
								mc = java.util.Arrays.copyOf(mc, to);
								mk = java.util.Arrays.copyOf(mk, to);
							}
							mx[mn] = px[i];
							my[mn] = py[i];
							mz[mn] = pz[i];
							mc[mn] = col[i];
							mk[mn] = tc;
							ms[mn] = big;
							mn++;
						}
					}
				}
			}
			// the pictures
			if ((flags & 2) != 0 && p + 4 <= b.length)
			{
				int l = bb.getInt(p);
				d.window = image(b, p + 4, l);
				p += 4 + l;
			}
			if ((flags & 4) != 0 && p + 4 <= b.length)
			{
				int l = bb.getInt(p);
				d.chat = image(b, p + 4, l);
			}
		}
		int all = n + mn;
		d.n = all;
		d.x = new float[all];
		d.y = new float[all];
		d.z = new float[all];
		d.size = new float[all];
		d.rgb = new int[all];
		d.cls = new byte[all];
		System.arraycopy(sx, 0, d.x, 0, n);
		System.arraycopy(sy, 0, d.y, 0, n);
		System.arraycopy(sz, 0, d.z, 0, n);
		System.arraycopy(still, 0, d.rgb, 0, n);
		System.arraycopy(sc, 0, d.cls, 0, n);
		java.util.Arrays.fill(d.size, 0, n, 1f);
		System.arraycopy(mx, 0, d.x, n, mn);
		System.arraycopy(my, 0, d.y, n, mn);
		System.arraycopy(mz, 0, d.z, n, mn);
		System.arraycopy(mc, 0, d.rgb, n, mn);
		System.arraycopy(mk, 0, d.cls, n, mn);
		System.arraycopy(ms, 0, d.size, n, mn);
		return d;
	}

	private static BufferedImage image(byte[] b, int at, int len)
	{
		if (len <= 0 || at + len > b.length)
		{
			return null;
		}
		try
		{
			return ImageIO.read(new ByteArrayInputStream(b, at, len));
		}
		catch (IOException | RuntimeException ex)
		{
			return null;
		}
	}

	private static int unzig(int z)
	{
		return (z >>> 1) ^ -(z & 1);
	}

	private static byte[] readExactly(InputStream in, int size) throws IOException
	{
		byte[] out = new byte[size];
		int at = 0, k;
		while (at < size && (k = in.read(out, at, size - at)) > 0)
		{
			at += k;
		}
		return at < size || in.read() >= 0 ? null : out;
	}

	private static byte[] readAll(InputStream in) throws IOException
	{
		ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 20);
		byte[] buf = new byte[1 << 16];
		int k;
		while ((k = in.read(buf)) > 0)
		{
			out.write(buf, 0, k);
		}
		return out.toByteArray();
	}

	// ---- the camera (moment.js's keptView and viewMatrix; camera.js's sums) ---------------------------------------

	static final class View
	{
		float cy, sy, cp, sp, ex, ey, ez, focal;
		final float[] out = new float[3];

		/** camera space: x right, y down, z ahead */
		float[] at(float x, float y, float z)
		{
			float tx = x - ex, ty = -y - ey, tz = -z - ez;
			float x1 = cy * tx + sy * tz, z1 = -sy * tx + cy * tz;
			out[0] = x1;
			out[1] = cp * ty - sp * z1;
			out[2] = sp * ty + cp * z1;
			return out;
		}
	}

	/** The least the closer framing keeps round the player: 4 tiles (a new pet comes out within 3), and the most it
	 *  brings the camera in: four times the player's own zoom. */
	static final float NEAR_LEAST = 512, NEAR_MOST = 4;

	/**
	 * The camera brought in on the player (12/05/2026; at Discord's size the player's own zoom, out over a whole arena,
	 * left them and their pet a few dots): close enough that everything within NEAR_LEAST of them, and the marked items
	 * on the ground, stay in the picture all the way round the turn, clear of the words at its foot; never further out
	 * than the player had it.
	 */
	static void closer(View v, Dots d)
	{
		float r = NEAR_LEAST;
		JsonObject meta = d.meta;
		List<float[]> seen = new ArrayList<>();
		seen.add(new float[]{0, 0});
		if (!d.marks.isEmpty() && meta.has("labels") && meta.get("labels").isJsonArray())
		{
			int frame = meta.has("frame") ? meta.get("frame").getAsInt() : 0;
			for (JsonElement e : meta.getAsJsonArray("labels"))
			{
				try
				{
					JsonObject l = e.getAsJsonObject();
					int from = l.has("from") ? l.get("from").getAsInt() : 0, to = l.has("to") ? l.get("to").getAsInt() : Integer.MAX_VALUE;
					if (frame < from || frame >= to || !marked(d, l.get("text").getAsString()))
					{
						continue;
					}
					JsonArray at = l.getAsJsonArray("at");
					seen.add(new float[]{at.get(0).getAsFloat(), at.get(2).getAsFloat()});
				}
				catch (RuntimeException ex)
				{
					// (a label it can't read: left out)
				}
			}
		}
		// (turning round the middle of the player and the marked items, far enough out for all of them)
		float tx = 0, tz = 0;
		for (float[] q : seen)
		{
			tx += q[0] / seen.size();
			tz += q[1] / seen.size();
		}
		for (float[] q : seen)
		{
			r = Math.max(r, (float) Math.hypot(q[0] - tx, q[1] - tz) + (q[0] == 0 && q[1] == 0 ? 0 : 160));
		}
		float dist = (float) Math.sqrt(v.ex * v.ex + v.ey * v.ey + v.ez * v.ez);
		v.ex += tx;
		v.ez -= tz;
		// (across: 40% of the width each side; up and down, the ground's depth foreshortened by the pitch: 26% of the
		// height, the words below taking the rest)
		float want = Math.min(0.40f * W * dist / r, 0.26f * H * dist / (r * Math.max(0.2f, v.sp)));
		v.focal = Math.max(v.focal, Math.min(want, v.focal * NEAR_MOST));
	}

	/** Whether a ground item's label (its name, then the price the Ground Items plugin adds) is one of the marks. */
	static boolean marked(Dots d, String text)
	{
		for (String m : d.marks)
		{
			if (m != null && !m.isEmpty() && (text.equals(m) || text.startsWith(m + " (") || text.startsWith(m + " x")))
			{
				return true;
			}
		}
		return false;
	}

	static View kept(JsonObject meta, int h, float turn)
	{
		JsonObject c = meta.has("camera") && meta.get("camera").isJsonObject() ? meta.getAsJsonObject("camera") : null;
		float yaw = (c != null ? c.get("yaw").getAsFloat() : 0f) + turn, pitch = c != null ? c.get("pitch").getAsFloat() : 0.55f;
		int zoom = c != null ? c.get("zoom").getAsInt() : 512;
		int to2048 = (int) Math.floor((float) (pitch * 325.9493f) + 0.5) & 2047;
		int over = Math.max(0, Math.min(100, h - 334));
		int dist = ((64 * over) / 100 + 256) * (to2048 * 3 + 600) / 256;
		int fov = (int) Math.pow(2, 7 + zoom / 256f);
		View v = new View();
		v.focal = (float) (h * fov / 334);
		float fy = 8 + 25 + (25 * zoom) / 256;
		v.cy = (float) Math.cos(yaw);
		v.sy = (float) Math.sin(yaw);
		v.cp = (float) Math.cos(pitch);
		v.sp = (float) Math.sin(pitch);
		// (the eye: back along the pitch and yaw from what it looks at; the client's axes, y down, z north)
		v.ex = v.sy * v.cp * dist;
		v.ey = -fy - v.sp * dist;
		v.ez = -v.cy * v.cp * dist;
		return v;
	}

	// ---- the drawing ----------------------------------------------------------------------------------------------

	/** The moment's still picture as a PNG, with `words` (what happened, and the line under it) and `address` over it. */
	static byte[] draw(byte[] moment, String[] words, String address) throws IOException
	{
		return draw(moment, words, address, java.util.Collections.emptySet());
	}

	/** As above, the ground items named `marks` (a fight's new log slots) always named and kept in view. */
	static byte[] draw(byte[] moment, String[] words, String address, java.util.Set<String> marks) throws IOException
	{
		Dots d = read(moment);
		d.marks = marks;
		BufferedImage img = picture(d, words, address, 0f, CELL);
		ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 18);
		ImageIO.write(img, "png", out);
		return out.toByteArray();
	}

	/** How many frames a turn, each frame's hundredths of a second (a turn in 7.7 s at 12.5 frames a second, 3.75 degrees
	 *  a frame: Jace, 12/05, "would it be possible to make the gif smoother/higher framerate?", then "make the loop a
	 *  little slower while keeping the smoothness"), and each of its pixels in the full picture's (3: 400 by 210, as wide
	 *  as Discord shows an embed's picture, so every pixel fewer is room for frames). The
	 *  dotted moment is all fine detail, so the bytes go by frames times pixels: neither fewer colours, nor writing only
	 *  what changed, nor WebP (lossless or lossy, measured on a real Nex moment) came out much lighter. */
	static final int TURN_FRAMES = 96, TURN_DELAY = 8;
	static final float TURN_CELL = 3f;

	/**
	 * The moment turning once round what it looks at, as a profile's tile turns (12/05/2026, Jace: "an animated rotating
	 * gif of the moment, just as the moments are on someones outside.wiki profile"): a looping GIF, its colours one
	 * palette made from the frames, the words over every frame; at every other frame (as long a turn, half as smooth)
	 * if the whole came out past MOST, as a busier moment can.
	 */
	static byte[] turning(byte[] moment, String[] words, String address) throws IOException
	{
		return turning(moment, words, address, java.util.Collections.emptySet());
	}

	/** As above, the ground items named `marks` (a fight's new log slots) always named and kept in view. */
	static byte[] turning(byte[] moment, String[] words, String address, java.util.Set<String> marks) throws IOException
	{
		Dots d = read(moment);
		d.marks = marks;
		List<BufferedImage> frames = new ArrayList<>();
		// (one set of working arrays for every frame: 12/06/2026, ghillie's hitch at a kill; each frame's own came to
		// about 700 MB for the turn, which the client's memory had to clear)
		Scratch sc = new Scratch();
		for (int k = 0; k < TURN_FRAMES; k++)
		{
			frames.add(picture(d, words, address, (float) (2 * Math.PI * k / TURN_FRAMES), 1, TURN_CELL, sc));
		}
		byte[] gif = Gif.write(frames, TURN_DELAY);
		if (gif.length <= MOST)
		{
			return gif;
		}
		List<BufferedImage> half = new ArrayList<>();
		for (int k = 0; k < frames.size(); k += 2)
		{
			half.add(frames.get(k));
		}
		return Gif.write(half, TURN_DELAY * 2);
	}

	/** The picture at `scale` px a cell (2: 1200 by 630; 1: 600 by 315), the camera turned by `turn` radians. */
	static BufferedImage picture(Dots d, String[] words, String address, float turn, int scale)
	{
		return picture(d, words, address, turn, scale, CELL);
	}

	/** As above, each cell `cell` of the full picture's pixels (2.5 at scale 1: 480 by 252). */
	static BufferedImage picture(Dots d, String[] words, String address, float turn, int scale, float cell)
	{
		return picture(d, words, address, turn, scale, cell, new Scratch());
	}

	/** The working arrays a picture draws with, kept from one frame of a turn to the next. */
	static final class Scratch
	{
		float[] qx = new float[0], qy = qx, qz = qx, qr = qx, depth = qx, wr = qx, wg = qx, wb = qx, ww = qx;
		int[] px = new int[0];

		void dots(int n)
		{
			if (qx.length < n)
			{
				qx = new float[n];
				qy = new float[n];
				qz = new float[n];
				qr = new float[n];
			}
		}

		void cells(int n)
		{
			if (depth.length != n)
			{
				depth = new float[n];
				wr = new float[n];
				wg = new float[n];
				wb = new float[n];
				ww = new float[n];
			}
			else
			{
				java.util.Arrays.fill(wr, 0);
				java.util.Arrays.fill(wg, 0);
				java.util.Arrays.fill(wb, 0);
				java.util.Arrays.fill(ww, 0);
			}
		}

		int[] px(int n)
		{
			if (px.length != n)
			{
				px = new int[n];
			}
			else
			{
				java.util.Arrays.fill(px, 0);
			}
			return px;
		}
	}

	private static BufferedImage picture(Dots d, String[] words, String address, float turn, int scale, float cell, Scratch sc)
	{
		JsonObject meta = d.meta;
		View v = kept(meta, VH, turn);
		closer(v, d);
		float[] spacing = {9, 9, 4, 5};
		if (meta.has("spacing") && meta.get("spacing").isJsonArray())
		{
			JsonArray a = meta.getAsJsonArray("spacing");
			for (int i = 0; i < 4 && i < a.size(); i++)
			{
				spacing[i] = a.get(i).getAsFloat();
			}
		}
		int cw = Math.round(W / cell), ch = Math.round(H / cell);
		float cx0 = W / 2f, cy0 = VH / 2f - LIFT;
		sc.cells(cw * ch);
		float[] depth = sc.depth;
		java.util.Arrays.fill(depth, Float.MAX_VALUE);
		// each dot's place on the picture, in cells, and its radius
		int n = d.n;
		sc.dots(n);
		float[] qx = sc.qx, qy = sc.qy, qz = sc.qz, qr = sc.qr;
		for (int i = 0; i < n; i++)
		{
			float[] c = v.at(d.x[i], d.y[i], d.z[i]);
			if (c[2] < 24)
			{
				qz[i] = -1;
				continue;
			}
			float k = v.focal / c[2];
			qx[i] = (cx0 + c[0] * k) / cell;
			qy[i] = (cy0 + c[1] * k) / cell;
			qz[i] = c[2];
			int cls = d.cls[i] & 3;
			qr[i] = Math.max(0.5f, spacing[cls] * d.size[i] * k / cell);
		}
		// the nearest surface, pushed back a little
		for (int i = 0; i < n; i++)
		{
			if (qz[i] <= 0)
			{
				continue;
			}
			float rr = qr[i] * 0.6f, push = qz[i] + spacing[d.cls[i] & 3] * d.size[i] * 1.5f;
			int x0 = (int) Math.floor(qx[i] - rr), x1 = (int) Math.ceil(qx[i] + rr), y0 = (int) Math.floor(qy[i] - rr), y1 = (int) Math.ceil(qy[i] + rr);
			for (int y = Math.max(0, y0); y <= Math.min(ch - 1, y1); y++)
			{
				for (int x = Math.max(0, x0); x <= Math.min(cw - 1, x1); x++)
				{
					float dx = x + 0.5f - qx[i], dy = y + 0.5f - qy[i];
					if (dx * dx + dy * dy <= rr * rr + 0.25f && push < depth[y * cw + x])
					{
						depth[y * cw + x] = push;
					}
				}
			}
		}
		// every dot within that of it, added in by a gaussian across its disc
		float[] wr = sc.wr, wg = sc.wg, wb = sc.wb, ww = sc.ww;
		for (int i = 0; i < n; i++)
		{
			if (qz[i] <= 0)
			{
				continue;
			}
			float rr = qr[i];
			int x0 = (int) Math.floor(qx[i] - rr), x1 = (int) Math.ceil(qx[i] + rr), y0 = (int) Math.floor(qy[i] - rr), y1 = (int) Math.ceil(qy[i] + rr);
			int c = d.rgb[i];
			float r = (c >> 16 & 0xff) / 255f, g = (c >> 8 & 0xff) / 255f, b = (c & 0xff) / 255f;
			float inv = 1f / Math.max(0.35f, rr * rr);
			for (int y = Math.max(0, y0); y <= Math.min(ch - 1, y1); y++)
			{
				for (int x = Math.max(0, x0); x <= Math.min(cw - 1, x1); x++)
				{
					int at = y * cw + x;
					if (qz[i] > depth[at])
					{
						continue;
					}
					float dx = x + 0.5f - qx[i], dy = y + 0.5f - qy[i];
					float q = (dx * dx + dy * dy) * inv;
					if (q > 1.2f)
					{
						continue;
					}
					float w = (float) Math.exp(-2.5f * q);
					wr[at] += r * w;
					wg[at] += g * w;
					wb[at] += b * w;
					ww[at] += w;
				}
			}
		}
		// the resolve: the weighted colour where enough is covered, by the dither; the edge's fade
		int pw = cw * scale, ph = ch * scale;
		BufferedImage img = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_RGB);
		int[] px = sc.px(pw * ph);
		float fade = 0.035f * Math.min(cw, ch);
		for (int y = 0; y < ch; y++)
		{
			for (int x = 0; x < cw; x++)
			{
				int at = y * cw + x;
				if (ww[at] <= 0)
				{
					continue;
				}
				float cover = 1f - (float) Math.exp(-ww[at] * COVER);
				float edge = Math.min(1f, Math.min(Math.min(x, cw - 1 - x), Math.min(y, ch - 1 - y)) / fade);
				if (cover * edge <= (BAYER[(y & 3) * 4 + (x & 3)] + 0.5f) / 16f)
				{
					continue;
				}
				int r = Math.min(255, Math.round(wr[at] / ww[at] * 255)), g = Math.min(255, Math.round(wg[at] / ww[at] * 255)),
					b = Math.min(255, Math.round(wb[at] / ww[at] * 255));
				int rgb = r << 16 | g << 8 | b;
				for (int yy = 0; yy < scale; yy++)
				{
					java.util.Arrays.fill(px, (y * scale + yy) * pw + x * scale, (y * scale + yy) * pw + x * scale + scale, rgb);
				}
			}
		}
		img.setRGB(0, 0, pw, ph, px, 0, pw);

		Graphics2D g = img.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
		Fonts f = Fonts.get();
		float s = scale / cell;
		labels(g, d, v, cx0, cy0, f, s);
		pictures(g, d, s);
		caption(g, words, address, f, s);
		g.dispose();
		return img;
	}

	/** The ground items' names over their tiles at the anchor frame, as RuneLite's Ground Items plugin writes them. */
	private static void labels(Graphics2D g, Dots d, View v, float cx0, float cy0, Fonts f, float s)
	{
		JsonObject meta = d.meta;
		if (!meta.has("labels") || !meta.get("labels").isJsonArray())
		{
			return;
		}
		int frame = meta.has("frame") ? meta.get("frame").getAsInt() : 0;
		g.setFont(f.small16);
		boolean owned = meta.has("owners") && meta.get("owners").getAsBoolean();
		Map<String, Integer> stacked = new HashMap<>();
		for (JsonElement e : meta.getAsJsonArray("labels"))
		{
			try
			{
				JsonObject l = e.getAsJsonObject();
				// (turning, small, only the names worth a colour and the marked ones (the new log slots): the plain white ones
				// crowd it)
				boolean mine = l.has("own") && l.get("own").getAsBoolean();
				// (a moment that knows whose each item is: only the player's own, never other players' drops, 12/05/2026)
				if (owned && !mine && !marked(d, l.get("text").getAsString()))
				{
					continue;
				}
				if (s < 1 && !owned && "#ffffff".equalsIgnoreCase(l.get("color").getAsString()) && !marked(d, l.get("text").getAsString()))
				{
					continue;
				}
				int from = l.has("from") ? l.get("from").getAsInt() : 0, to = l.has("to") ? l.get("to").getAsInt() : Integer.MAX_VALUE;
				if (frame < from || frame >= to)
				{
					continue;
				}
				JsonArray at = l.getAsJsonArray("at");
				float[] c = v.at(at.get(0).getAsFloat(), at.get(1).getAsFloat(), at.get(2).getAsFloat());
				if (c[2] < 24)
				{
					continue;
				}
				String key = at.get(0).getAsInt() + "," + at.get(2).getAsInt();
				int k = stacked.merge(key, 1, Integer::sum) - 1;
				float z = v.focal / c[2];
				String text = l.get("text").getAsString();
				if (s < 0.5f && text.contains(" (GE:"))
				{
					// (small, the name without the prices the Ground Items plugin adds)
					text = text.substring(0, text.indexOf(" (GE:"));
				}
				int w = g.getFontMetrics().stringWidth(text);
				int x = Math.round((cx0 + c[0] * z) * s - w / 2f), y = Math.round((cy0 + c[1] * z) * s) - 15 * k;
				g.setColor(Color.BLACK);
				g.drawString(text, x + 1, y + 1);
				g.setColor(Color.decode(l.get("color").getAsString()));
				g.drawString(text, x, y);
			}
			catch (RuntimeException ex)
			{
				// (a label it can't read: left out)
			}
		}
	}

	/** The loot's window centred, and the pet's line low on the left, as the player's client drew them. */
	private static void pictures(Graphics2D g, Dots d, float s)
	{
		if (d.window != null)
		{
			double k = s * Math.min(1, Math.min(W * 0.42 / d.window.getWidth(), H * 0.42 / d.window.getHeight()));
			int w = (int) Math.round(d.window.getWidth() * k), h = (int) Math.round(d.window.getHeight() * k);
			g.drawImage(d.window, Math.round((W * s - w) / 2), Math.round((H * s - h) / 2 - 30 * s), w, h, null);
		}
		if (d.chat != null)
		{
			double k = s * Math.min(1, Math.min((W - 72) / (double) d.chat.getWidth(), H / 5.0 / d.chat.getHeight()));
			int w = (int) Math.round(d.chat.getWidth() * k), h = (int) Math.round(d.chat.getHeight() * k);
			g.drawImage(d.chat, Math.round(36 * s), Math.round((H - 150) * s) - h, w, h, null);
		}
	}

	/** The words: whose file, what happened large in lime, the line under it, the page's address. Small (turning, for
	 *  Discord), one line at the foot instead, what happened in lime and the line after it, the address up top, so the
	 *  moment keeps the picture (12/05/2026). */
	private static void caption(Graphics2D g, String[] words, String address, Fonts f, float s)
	{
		if (s < 0.5f)
		{
			slim(g, words, address, f, s);
			return;
		}
		boolean half = s < 1;
		int w0 = Math.round(W * s), h0 = Math.round(H * s), m = Math.round(36 * s);
		Font small = half ? f.small16 : f.small32, smallFb = half ? f.fallback16 : f.fallback32;
		Font line = half ? f.bold16 : f.bold32, lineFb = half ? f.fallback16 : f.fallback32;
		Font big = half ? f.bold32 : f.bold48, bigFb = half ? f.fallback24 : f.fallback48;
		int sh = half ? 1 : 2;
		g.setPaint(new GradientPaint(0, h0 - 230 * s, new Color(0, 0, 0, 0), 0, h0 - 100 * s, new Color(0, 0, 0, 220)));
		g.fillRect(0, Math.round(h0 - 230 * s), w0, Math.round(230 * s) + 1);
		g.setColor(Color.BLACK);
		g.fillRect(0, Math.round(h0 - 40 * s), w0, Math.round(40 * s) + 1);
		String head = "⊂λ,ｍ⊙ recovered footage ✼ ";
		mixed(g, head, m, Math.round(54 * s), small, smallFb, new Color(0x9a9a9a), sh);
		mixed(g, "Outside", m + width(g, head, small, smallFb), Math.round(54 * s), small, smallFb, TEAL, sh);
		mixed(g, words[0], m, Math.round(h0 - 100 * s), big, bigFb, LIME, half ? 2 : 3);
		mixed(g, words.length > 1 ? words[1] : "", m, Math.round(h0 - 48 * s), line, lineFb, Color.WHITE, sh);
		if (address != null)
		{
			int w = width(g, address, small, smallFb);
			mixed(g, address, w0 - m - w, Math.round(h0 - 48 * s), small, smallFb, TEAL, sh);
		}
	}

	private static void slim(Graphics2D g, String[] words, String address, Fonts f, float s)
	{
		int w0 = Math.round(W * s), h0 = Math.round(H * s), m = 8;
		g.setPaint(new GradientPaint(0, h0 - 44, new Color(0, 0, 0, 0), 0, h0 - 16, new Color(0, 0, 0, 230)));
		g.fillRect(0, h0 - 44, w0, 45);
		g.setPaint(new GradientPaint(0, 0, new Color(0, 0, 0, 200), 0, 24, new Color(0, 0, 0, 0)));
		g.fillRect(0, 0, w0, 24);
		mixed(g, "⊂λ,ｍ⊙ recovered footage", m, 15, f.small16, f.fallback16, new Color(0x9a9a9a), 1);
		if (address != null)
		{
			mixed(g, address, w0 - m - width(g, address, f.small16, f.fallback16), 15, f.small16, f.fallback16, TEAL, 1);
		}
		int x = m, y = h0 - 8;
		mixed(g, words[0], x, y, f.bold16, f.fallback16, LIME, 1);
		x += width(g, words[0], f.bold16, f.fallback16) + 8;
		String rest = words.length > 1 && words[1] != null ? words[1] : "";
		while (rest.length() > 2 && x + width(g, rest, f.small16, f.fallback16) > w0 - m)
		{
			rest = rest.substring(0, rest.length() - 2).trim() + "…";
		}
		mixed(g, rest, x, y, f.small16, f.fallback16, Color.WHITE, 1);
	}

	/** Text in the game's font, any letter it hasn't in the fallback, with a shadow `sh` px down and right. */
	private static void mixed(Graphics2D g, String text, int x, int y, Font font, Font fallback, Color colour, int sh)
	{
		for (int pass = 0; pass < 2; pass++)
		{
			int cx = pass == 0 ? x + sh : x, cy = pass == 0 ? y + sh : y;
			g.setColor(pass == 0 ? Color.BLACK : colour);
			for (String[] run : runs(text, font))
			{
				Font use = run[1] != null ? font : fallback;
				g.setFont(use);
				g.drawString(run[0], cx, cy);
				cx += g.getFontMetrics().stringWidth(run[0]);
			}
		}
	}

	private static int width(Graphics2D g, String text, Font font, Font fallback)
	{
		int w = 0;
		for (String[] run : runs(text, font))
		{
			g.setFont(run[1] != null ? font : fallback);
			w += g.getFontMetrics().stringWidth(run[0]);
		}
		return w;
	}

	/** The text in runs the font can draw ([text, "y"]) and runs it can't ([text, null]). */
	private static List<String[]> runs(String text, Font font)
	{
		List<String[]> out = new ArrayList<>();
		StringBuilder b = new StringBuilder();
		Boolean can = null;
		for (int i = 0; i < text.length(); )
		{
			int cp = text.codePointAt(i);
			boolean c = font.canDisplay(cp);
			if (can != null && c != can)
			{
				out.add(new String[]{b.toString(), can ? "y" : null});
				b.setLength(0);
			}
			can = c;
			b.appendCodePoint(cp);
			i += Character.charCount(cp);
		}
		if (b.length() > 0)
		{
			out.add(new String[]{b.toString(), can != null && can ? "y" : null});
		}
		return out;
	}

	/** The game's fonts as RuneLite has them (FontManager), at whole multiples of their own size, else the JVM's. */
	static final class Fonts
	{
		Font small16, small32, bold16, bold32, bold48, fallback16, fallback24, fallback32, fallback48;
		private static Fonts made;

		static synchronized Fonts get()
		{
			if (made != null)
			{
				return made;
			}
			Fonts f = new Fonts();
			Font small, bold;
			try
			{
				small = net.runelite.client.ui.FontManager.getRunescapeSmallFont();
				bold = net.runelite.client.ui.FontManager.getRunescapeBoldFont();
			}
			catch (Throwable ex)
			{
				small = new Font(Font.SANS_SERIF, Font.PLAIN, 16);
				bold = new Font(Font.SANS_SERIF, Font.BOLD, 16);
			}
			f.small16 = small.deriveFont(16f);
			f.small32 = small.deriveFont(32f);
			f.bold16 = bold.deriveFont(16f);
			f.bold32 = bold.deriveFont(32f);
			f.bold48 = bold.deriveFont(48f);
			f.fallback16 = new Font(Font.SANS_SERIF, Font.BOLD, 12);
			f.fallback24 = new Font(Font.SANS_SERIF, Font.BOLD, 18);
			f.fallback32 = new Font(Font.SANS_SERIF, Font.BOLD, 24);
			f.fallback48 = new Font(Font.SANS_SERIF, Font.BOLD, 36);
			made = f;
			return f;
		}
	}
}
