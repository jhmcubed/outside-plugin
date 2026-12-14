package wiki.outside;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * A looping GIF from frames (12/05/2026, MomentCard's turning moment): one palette for every frame, the 256 colours the
 * frames use most (each colour kept to 5 bits a channel while counting), with black, white and the site's lime and teal
 * always in it; each pixel its nearest. Written here (LZW), the loop in its NETSCAPE2.0 block.
 */
final class Gif
{
	private Gif()
	{
	}

	static byte[] write(List<BufferedImage> frames, int delay) throws IOException
	{
		int[] fixed = {0x000000, 0xffffff, MomentCard.LIME.getRGB() & 0xffffff, MomentCard.TEAL.getRGB() & 0xffffff};
		int[] count = new int[1 << 15];
		for (BufferedImage f : frames)
		{
			int[] px = pixels(f);
			for (int c : px)
			{
				count[key(c)]++;
			}
		}
		List<Integer> keys = new ArrayList<>();
		for (int k = 0; k < count.length; k++)
		{
			if (count[k] > 0)
			{
				keys.add(k);
			}
		}
		keys.sort((a, b) -> count[b] - count[a]);
		int[] pal = new int[256];
		int n = 0;
		for (int c : fixed)
		{
			pal[n++] = c;
		}
		for (int k : keys)
		{
			if (n >= 256)
			{
				break;
			}
			int c = unkey(k);
			boolean have = false;
			for (int i = 0; i < 4; i++)
			{
				have |= key(pal[i]) == k;
			}
			if (!have)
			{
				pal[n++] = c;
			}
		}
		// each 5-bit colour's nearest in the palette
		byte[] near = new byte[1 << 15];
		for (int k = 0; k < near.length; k++)
		{
			int c = unkey(k), best = 0, bd = Integer.MAX_VALUE;
			for (int i = 0; i < n; i++)
			{
				int dr = (c >> 16 & 0xff) - (pal[i] >> 16 & 0xff), dg = (c >> 8 & 0xff) - (pal[i] >> 8 & 0xff), db = (c & 0xff) - (pal[i] & 0xff);
				int dd = 2 * dr * dr + 4 * dg * dg + 3 * db * db;
				if (dd < bd)
				{
					bd = dd;
					best = i;
				}
			}
			near[k] = (byte) best;
		}
		// (written here, not by the JDK's GIF writer: 12/06/2026, ghillie's hitch at a kill; its metadata trees and
		// copies came to about 1 MB a frame. One global palette, each frame its delay and LZW codes)
		Out out = new Out(1 << 20);
		int fw = frames.isEmpty() ? 1 : frames.get(0).getWidth(), fh = frames.isEmpty() ? 1 : frames.get(0).getHeight();
		out.ascii("GIF89a");
		out.short16(fw);
		out.short16(fh);
		out.write(0xf7);
		out.write(0);
		out.write(0);
		for (int i = 0; i < 256; i++)
		{
			out.write(pal[i] >> 16 & 0xff);
			out.write(pal[i] >> 8 & 0xff);
			out.write(pal[i] & 0xff);
		}
		// (the loop, for ever: NETSCAPE2.0)
		out.write(0x21);
		out.write(0xff);
		out.write(11);
		out.ascii("NETSCAPE2.0");
		out.write(3);
		out.write(1);
		out.short16(0);
		out.write(0);
		Lzw lzw = new Lzw();
		byte[] data = new byte[fw * fh];
		for (BufferedImage f : frames)
		{
			if (f.getWidth() != fw || f.getHeight() != fh)
			{
				throw new IOException("the frames aren't one size");
			}
			int[] px = pixels(f);
			for (int i = 0; i < px.length; i++)
			{
				data[i] = near[key(px[i])];
			}
			out.write(0x21);
			out.write(0xf9);
			out.write(4);
			out.write(0);
			out.short16(delay);
			out.write(0);
			out.write(0);
			out.write(0x2c);
			out.short16(0);
			out.short16(0);
			out.short16(fw);
			out.short16(fh);
			out.write(0);
			out.write(8);
			lzw.encode(data, out);
		}
		out.write(0x3b);
		return out.toByteArray();
	}

	/** The bytes, written little-endian where they're numbers. */
	static final class Out extends ByteArrayOutputStream
	{
		Out(int size)
		{
			super(size);
		}

		void short16(int v)
		{
			write(v & 0xff);
			write(v >> 8 & 0xff);
		}

		void ascii(String text)
		{
			for (int i = 0; i < text.length(); i++)
			{
				write(text.charAt(i));
			}
		}
	}

	/** GIF's LZW (8-bit pixels): codes from 9 to 12 bits, a clear when the table's full, in blocks of 255 bytes. */
	static final class Lzw
	{
		private static final int HSIZE = 5003, CLEAR = 256, END = 257;
		private final int[] keys = new int[HSIZE], codes = new int[HSIZE];
		private final byte[] block = new byte[255];
		private int fill, bits, acc, size;
		private Out out;

		void encode(byte[] px, Out o)
		{
			out = o;
			fill = 0;
			bits = 0;
			acc = 0;
			size = 9;
			int next = END + 1;
			java.util.Arrays.fill(keys, -1);
			code(CLEAR);
			int prefix = px.length == 0 ? 0 : px[0] & 0xff;
			for (int i = 1; i < px.length; i++)
			{
				int c = px[i] & 0xff, key = prefix << 8 | c;
				int h = (c << 4 ^ prefix) % HSIZE;
				int step = h == 0 ? 1 : HSIZE - h;
				boolean found = false;
				while (keys[h] >= 0)
				{
					if (keys[h] == key)
					{
						prefix = codes[h];
						found = true;
						break;
					}
					h -= step;
					if (h < 0)
					{
						h += HSIZE;
					}
				}
				if (found)
				{
					continue;
				}
				code(prefix);
				if (next < 4096)
				{
					if (next == 1 << size)
					{
						size++;
					}
					keys[h] = key;
					codes[h] = next++;
				}
				else
				{
					code(CLEAR);
					java.util.Arrays.fill(keys, -1);
					size = 9;
					next = END + 1;
				}
				prefix = c;
			}
			code(prefix);
			code(END);
			if (bits > 0)
			{
				put(acc & 0xff);
			}
			if (fill > 0)
			{
				flush();
			}
			out.write(0);
			out = null;
		}

		private void code(int c)
		{
			acc |= c << bits;
			bits += size;
			while (bits >= 8)
			{
				put(acc & 0xff);
				acc >>>= 8;
				bits -= 8;
			}
		}

		private void put(int b)
		{
			block[fill++] = (byte) b;
			if (fill == 255)
			{
				flush();
			}
		}

		private void flush()
		{
			out.write(fill);
			out.write(block, 0, fill);
			fill = 0;
		}
	}

	/** A frame's pixels as 0xRRGGBB: its own array where it's an int RGB image (no copy), else a copy. */
	private static int[] pixels(BufferedImage f)
	{
		if (f.getType() == BufferedImage.TYPE_INT_RGB && f.getRaster().getDataBuffer() instanceof java.awt.image.DataBufferInt
			&& f.getRaster().getDataBuffer().getNumBanks() == 1
			&& ((java.awt.image.DataBufferInt) f.getRaster().getDataBuffer()).getData().length == f.getWidth() * f.getHeight())
		{
			return ((java.awt.image.DataBufferInt) f.getRaster().getDataBuffer()).getData();
		}
		return f.getRGB(0, 0, f.getWidth(), f.getHeight(), null, 0, f.getWidth());
	}

	private static int key(int c)
	{
		return (c >> 19 & 31) << 10 | (c >> 11 & 31) << 5 | (c >> 3 & 31);
	}

	private static int unkey(int k)
	{
		int r = (k >> 10 & 31) << 3 | 4, g = (k >> 5 & 31) << 3 | 4, b = (k & 31) << 3 | 4;
		return r << 16 | g << 8 | b;
	}
}
