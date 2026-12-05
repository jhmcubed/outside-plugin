package wiki.outside;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.awt.image.IndexColorModel;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;

/**
 * A looping GIF from frames (12/05/2026, MomentCard's turning moment): one palette for every frame, the 256 colours the
 * frames use most (each colour kept to 5 bits a channel while counting), with black, white and the site's lime and teal
 * always in it; each pixel its nearest. Written with the JDK's own GIF writer, the loop in its NETSCAPE2.0 block.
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
			int[] px = f.getRGB(0, 0, f.getWidth(), f.getHeight(), null, 0, f.getWidth());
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
		byte[] r = new byte[256], g = new byte[256], b = new byte[256];
		for (int i = 0; i < 256; i++)
		{
			r[i] = (byte) (pal[i] >> 16);
			g[i] = (byte) (pal[i] >> 8);
			b[i] = (byte) pal[i];
		}
		IndexColorModel cm = new IndexColorModel(8, 256, r, g, b);

		ImageWriter w = ImageIO.getImageWritersByFormatName("gif").next();
		ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 20);
		try (ImageOutputStream ios = ImageIO.createImageOutputStream(out))
		{
			w.setOutput(ios);
			// (the palette as the stream's own colour table, every frame using it)
			BufferedImage proto = new BufferedImage(1, 1, BufferedImage.TYPE_BYTE_INDEXED, cm);
			w.prepareWriteSequence(w.getDefaultStreamMetadata(w.getDefaultWriteParam()));
			boolean first = true;
			for (BufferedImage f : frames)
			{
				int fw = f.getWidth(), fh = f.getHeight();
				BufferedImage ix = new BufferedImage(fw, fh, BufferedImage.TYPE_BYTE_INDEXED, cm);
				byte[] data = ((DataBufferByte) ix.getRaster().getDataBuffer()).getData();
				int[] px = f.getRGB(0, 0, fw, fh, null, 0, fw);
				for (int i = 0; i < px.length; i++)
				{
					data[i] = near[key(px[i])];
				}
				ImageWriteParam param = w.getDefaultWriteParam();
				IIOMetadata meta = w.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(proto), param);
				String fmt = meta.getNativeMetadataFormatName();
				IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(fmt);
				IIOMetadataNode gce = child(root, "GraphicControlExtension");
				gce.setAttribute("disposalMethod", "none");
				gce.setAttribute("userInputFlag", "FALSE");
				gce.setAttribute("transparentColorFlag", "FALSE");
				gce.setAttribute("delayTime", Integer.toString(delay));
				gce.setAttribute("transparentColorIndex", "0");
				// (the palette as each frame's own colour table: the writer's defaults leave it a web-safe one)
				IIOMetadataNode desc = child(root, "ImageDescriptor");
				desc.setAttribute("interlaceFlag", "FALSE");
				IIOMetadataNode lct = new IIOMetadataNode("LocalColorTable");
				lct.setAttribute("sizeOfLocalColorTable", "256");
				lct.setAttribute("sortFlag", "FALSE");
				for (int i = 0; i < 256; i++)
				{
					IIOMetadataNode e = new IIOMetadataNode("ColorTableEntry");
					e.setAttribute("index", Integer.toString(i));
					e.setAttribute("red", Integer.toString(pal[i] >> 16 & 0xff));
					e.setAttribute("green", Integer.toString(pal[i] >> 8 & 0xff));
					e.setAttribute("blue", Integer.toString(pal[i] & 0xff));
					lct.appendChild(e);
				}
				IIOMetadataNode old = child(root, "LocalColorTable");
				root.replaceChild(lct, old);
				if (first)
				{
					IIOMetadataNode apps = child(root, "ApplicationExtensions");
					IIOMetadataNode app = new IIOMetadataNode("ApplicationExtension");
					app.setAttribute("applicationID", "NETSCAPE");
					app.setAttribute("authenticationCode", "2.0");
					app.setUserObject(new byte[]{1, 0, 0});
					apps.appendChild(app);
					first = false;
				}
				meta.setFromTree(fmt, root);
				w.writeToSequence(new IIOImage(ix, null, meta), param);
			}
			w.endWriteSequence();
		}
		finally
		{
			w.dispose();
		}
		return out.toByteArray();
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

	private static IIOMetadataNode child(IIOMetadataNode root, String name)
	{
		for (int i = 0; i < root.getLength(); i++)
		{
			if (root.item(i).getNodeName().equalsIgnoreCase(name))
			{
				return (IIOMetadataNode) root.item(i);
			}
		}
		IIOMetadataNode n = new IIOMetadataNode(name);
		root.appendChild(n);
		return n;
	}
}
