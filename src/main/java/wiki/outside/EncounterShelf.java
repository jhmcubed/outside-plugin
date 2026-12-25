package wiki.outside;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import net.runelite.client.util.Filepath;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The encounters on this computer as the side tab's Encounters tab lists them (11/21/2026; ghillie's
 * claude/outstation.md, "Encounters on Outside: the night's design"): the recordings in .runelite/plugin-data/outside/
 * encounters, newest first, each with who it was against, when, how long, and whether it was a kill or a death (the
 * summary EncounterStrip makes of it, the same strip.js's summary() makes), and whether it's on the page.
 *
 * Every file job runs here, one at a time, on a thread of its own (never the client's or Swing's): listing, reading a
 * recording whole for its summary or to strip it, deleting one, the size cap, and the index (index.json beside them:
 * each file's summary, so a list needn't unpack each again, and what's on the page from it: its fight's id there, the
 * page's channel, and shown or kept). An index lost or broken is only work again: the summaries are made anew, and what
 * was on the page is read back from the relay's list (reconcile) the next time the tab's opened.
 */
final class EncounterShelf
{
	private static final Logger log = LoggerFactory.getLogger(EncounterShelf.class);
	/** at most this many listed in the side tab's Recent, a trip counted once as its card is (the folder keeps more,
	 *  within its size cap). Counted in recordings until 12/04/2026, when one long Nex trip of 25 kills left room for
	 *  only two more cards ("why cannot i see all of my nex trips in the plugin that are on my outside.wiki profile?") */
	static final int LISTED = 30;

	/** A recording as the side tab shows it. */
	static final class Row
	{
		final String file;
		final String who;
		final LocalDateTime when;
		final int ticks;
		final boolean died, killed;
		final String player;
		/** its fight's id on the page (null: not on it), the page's channel, shown to anyone */
		final String fight, channel;
		final Boolean shown;
		/** (11/21/2026, round two) kept for good on the page, the page's featured one; the sender's state for it
		 *  (EncounterQueue: due, sending, sent, refused, held; null: never queued) and why; whether it has a moment */
		boolean kept, featured, moment;
		String send, why;
		/** (update 8, 11/28/2026: the side tab's trips) its trip's id (null: none), its number in it, how the trip ended
		 *  with it (null: it didn't) */
		String trip, tripEnd;
		int tripNo;
		/** (12/05/2026) the player's own hit landed on its boss (EncounterStrip's struck): a trip's end without it is the way out */
		boolean struck;
		/** (11/30/2026) on the page only, its recording no longer on this computer (file: PAGE + its id) */
		boolean pageOnly;
		/** (12/03/2026, the side tab's views: Jace, "yes, please proceed") the page keeps it by itself, as its list says:
		 *  it holds a boss's best time, or it filled these collection log slots (empty: none); and whether it's among the
		 *  newest LISTED here (the Recent view) */
		boolean best, recent;
		List<String> slots = java.util.Collections.emptyList();
		/** (update 10, 12/04/2026) the glimpse it is (pet, level, slot, task), or null: an encounter */
		String glimpse;
		/** (update 11, 12/06/2026) what else it caught, each {kind, what}: a glimpse's other kinds, an encounter's purple
		 *  or kill count (Jace: "sure" to showing them on the card as the page's tile does) */
		List<String[]> marks = java.util.Collections.emptyList();

		/** Whether the page keeps it past its days, for any reason: kept for good, featured, a boss's best, a log slot's. */
		boolean stays()
		{
			return kept || featured || best || !slots.isEmpty();
		}

		Row(String file, String who, LocalDateTime when, int ticks, boolean died, boolean killed, String player, String fight,
			String channel, Boolean shown)
		{
			this.file = file;
			this.who = who;
			this.when = when;
			this.ticks = ticks;
			this.died = died;
			this.killed = killed;
			this.player = player;
			this.fight = fight;
			this.channel = channel;
			this.shown = shown;
		}
	}

	/** What goes on the page from a recording: the stripped copy gzipped, its summary, and what was taken out; and its
	 *  scene moment (null: none) and the moment's tick. */
	static final class Prepared
	{
		final String file;
		final byte[] gz;
		final EncounterStrip.Summary summary;
		final Map<String, Integer> removed;
		byte[] moment;
		int momentTick = -1;
		/** (round eight) why it has no moment, for the upload's meta; null with one */
		String momentWhy;

		Prepared(String file, byte[] gz, EncounterStrip.Summary summary, Map<String, Integer> removed)
		{
			this.file = file;
			this.gz = gz;
			this.summary = summary;
			this.removed = removed;
		}
	}

	interface Folder
	{
		Filepath get() throws IOException;
	}

	private final Gson gson;
	private final Folder folder;
	private final ExecutorService files = Executors.newSingleThreadExecutor(r ->
	{
		Thread t = new Thread(r, "outside-encounters");
		t.setDaemon(true);
		return t;
	});
	/** the scene moments' building (11/21/2026): seconds each, so a thread of their own, the lowest priority, one at a time */
	private final ExecutorService moments = Executors.newSingleThreadExecutor(r ->
	{
		Thread t = new Thread(r, "outside-moments");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		return t;
	});
	/** the recordings whose moment is still being built (the sender waits for it) */
	private final Set<String> building = java.util.concurrent.ConcurrentHashMap.newKeySet();
	/** the index, kept here (only on the files thread), whether it's changed since it was saved, and as the file last had
	 *  it: another RuneLite open on the same folder writes the file too, so each job reads what's new in it first, and a
	 *  save puts only what changed here over it (12/22/2026, outside-plugin#44: the older copy one client held was saved
	 *  over the other's newer entries) */
	private JsonObject index;
	private JsonObject indexBase;
	private String indexText;
	private boolean indexStale;
	private boolean dirty;

	/** Work as slow as a moment's (MomentCard's picture, 12/05/2026) on the moments' thread, the lowest priority. */
	void slowly(Runnable r)
	{
		moments.execute(r);
	}

	EncounterShelf(Gson gson, Folder folder)
	{
		this.gson = gson;
		this.folder = folder;
	}

	void shutDown()
	{
		files.shutdown();
		moments.shutdownNow();
	}

	/** A recording's moment file, beside it (11/21/2026): its name and ".moment" (not a recording's name, so the
	 *  folder's lists pass it by). */
	static String momentName(String file)
	{
		return file + ".moment";
	}

	/** A file job, its failure logged and said (none once the plugin's off). */
	void run(String what, Job job, Consumer<String> problem)
	{
		if (files.isShutdown())
		{
			return;
		}
		files.execute(() ->
		{
			try
			{
				indexStale = true;   // (another RuneLite may have written it since the last job)
				job.run();
			}
			catch (IOException | RuntimeException e)
			{
				log.warn("outside: encounters: {}", what, e);
				if (problem != null)
				{
					problem.accept(what + ": " + e.getMessage());
				}
			}
		});
	}

	interface Job
	{
		void run() throws IOException;
	}

	private Filepath dir() throws IOException
	{
		Filepath d = folder.get().joinSegment("encounters");
		d.createDirectories();
		return d;
	}

	// ---- the index (the files thread only)

	private JsonObject index() throws IOException
	{
		if (index == null || indexStale)
		{
			try (FileChannel lock = lockIndex())
			{
				readIndex();
			}
		}
		return index;
	}

	private void saveIndex() throws IOException
	{
		try (FileChannel lock = lockIndex())
		{
			readIndex();
			String text = gson.toJson(index);
			EncounterFiles.writeAtomically(dir().joinSegment(EncounterFiles.INDEX), text);
			indexBase = index.deepCopy();
			indexText = text;
		}
		dirty = false;
	}

	/** The index's lock, a file beside it, held while it's read or written, so two RuneLites never do so at once (its
	 *  closing lets it go, as does the client's). */
	private FileChannel lockIndex() throws IOException
	{
		FileChannel c = dir().joinSegment(EncounterFiles.INDEX + ".lock").openFileChannel(StandardOpenOption.CREATE, StandardOpenOption.WRITE);
		try
		{
			c.lock();
		}
		catch (IOException | OverlappingFileLockException e)
		{
			// (a folder that can't be locked: as before there was one)
			log.debug("outside: couldn't lock the encounters' index", e);
		}
		return c;
	}

	/** What the file has that's new brought into the index kept here, under the lock; a file missing or unreadable
	 *  changes nothing kept. */
	private void readIndex() throws IOException
	{
		indexStale = false;
		if (index == null)
		{
			index = new JsonObject();
			indexBase = new JsonObject();
		}
		Filepath f = dir().joinSegment(EncounterFiles.INDEX);
		if (!f.isFile())
		{
			return;
		}
		try (InputStream in = f.openInputStream())
		{
			String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
			if (text.equals(indexText))
			{
				return;
			}
			JsonObject o = gson.fromJson(text, JsonObject.class);
			if (o != null)
			{
				merge(indexBase, index, o);
				indexBase = o;
				indexText = text;
			}
		}
		catch (JsonParseException | IOException e)
		{
			log.warn("outside: the encounters' index couldn't be read; it's made again", e);
		}
	}

	/** {@code theirs} brought into {@code mine}, in place, both changed from {@code base}: what only they changed is
	 *  taken, what changed here stays, and a recording's entry changed by both is merged field by field. */
	static void merge(JsonObject base, JsonObject mine, JsonObject theirs)
	{
		Set<String> keys = new HashSet<>(mine.keySet());
		keys.addAll(theirs.keySet());
		for (String k : keys)
		{
			JsonElement b = base.get(k), m = mine.get(k), t = theirs.get(k);
			if (java.util.Objects.equals(m, t) || java.util.Objects.equals(t, b))
			{
				continue;
			}
			if (m != null && t != null && m.isJsonObject() && t.isJsonObject())
			{
				merge(b != null && b.isJsonObject() ? b.getAsJsonObject() : new JsonObject(), m.getAsJsonObject(), t.getAsJsonObject());
			}
			else if (java.util.Objects.equals(m, b))
			{
				if (t == null)
				{
					mine.remove(k);
				}
				else
				{
					mine.add(k, t.deepCopy());
				}
			}
		}
	}

	private JsonObject entry(String file) throws IOException
	{
		if (file != null && file.startsWith(PAGE))
		{
			return pageOnly.get(file);
		}
		JsonElement e = index().get(file);
		return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
	}

	/** (11/30/2026, Jace's Fractured Archive raid, kept for good on his page but gone from this computer: the folder's
	 *  size cap had taken it) A fight kept for good or featured on the page with no recording here: a row of its own,
	 *  named PAGE + its id, from the page's list (the side tab's Kept for good shows it, Open and its marks work by its
	 *  id); never in the index, never a file. */
	static final String PAGE = "page:";
	private final Map<String, JsonObject> pageOnly = new java.util.LinkedHashMap<>();

	/** What the size cap leaves: those being written or packed, and what the page keeps past its days: kept for good,
	 *  featured, a boss's best or a fight that filled a collection log slot (the page has them anyway, but the files of a
	 *  player's best fights are worth keeping here; 11/30/2026, and 12/03/2026 for the bests and the slots'). */
	private Collection<String> spared(Collection<String> busy) throws IOException
	{
		Set<String> keep = new HashSet<>(busy);
		for (Map.Entry<String, JsonElement> en : index().entrySet())
		{
			if (en.getValue().isJsonObject() && stays(en.getValue().getAsJsonObject()))
			{
				keep.add(en.getKey());
				// (a kept recording's earlier parts with it)
				for (Filepath part : EncounterFiles.chain(dir(), en.getKey()))
				{
					keep.add(part.getFileName());
				}
			}
		}
		return keep;
	}

	/** A recording's summary in the index (made now if it's missing or the file's changed since). */
	private JsonObject summarized(Filepath f) throws IOException
	{
		JsonObject e = entry(f.getFileName());
		long size = f.size();
		// (an entry summarized before update 8 read no trips: "tripRead" says it has; 11/28/2026)
		if (e != null && e.has("size") && e.get("size").getAsLong() == size && e.has("who") && e.has("tripRead")
			// (a trip's recording summarized before only its boss's death counted read again, once: the way out of a Nex
			// trip, a Blood Reaver dying in the corridor, had been a third kill; 12/05/2026)
			&& (e.has("bossRead") || !e.has("tripNo")))
		{
			return e;
		}
		EncounterStrip.Summarizer z = new EncounterStrip.Summarizer();
		boolean old = e != null && e.has("size") && e.get("size").getAsLong() == size && e.has("who");
		try
		{
			EncounterFiles.eachLine(f, z::line);
		}
		catch (IOException | RuntimeException ex)
		{
			// (an entry from before update 8, read again only for its trip: kept as it was when its file won't read)
			if (old)
			{
				return e;
			}
			throw ex;
		}
		EncounterStrip.Summary s = z.finish();
		JsonObject n = e != null ? e : new JsonObject();
		n.addProperty("size", size);
		n.addProperty("who", s.who());
		n.addProperty("ticks", (int) s.ticks);
		n.addProperty("died", s.diedIn());
		n.addProperty("killed", s.killed);
		n.addProperty("struck", s.struck);
		n.addProperty("tripRead", true);
		n.addProperty("bossRead", true);
		n.remove("trip");
		n.remove("tripNo");
		n.remove("tripEnd");
		if (s.trip != null)
		{
			n.addProperty("trip", s.trip);
			n.addProperty("tripNo", s.tripNo);
		}
		if (s.tripEnd != null)
		{
			n.addProperty("tripEnd", s.tripEnd);
		}
		if (s.label instanceof String)
		{
			n.addProperty("label", (String) s.label);
		}
		if (s.started instanceof Double)
		{
			n.addProperty("at", (Double) s.started);
		}
		if (s.player != null)
		{
			n.addProperty("player", s.player);
		}
		if (s.follows != null)
		{
			n.addProperty("follows", s.follows);
		}
		n.remove("glimpse");
		if (s.glimpse != null)
		{
			n.addProperty("glimpse", s.glimpse);
		}
		n.remove("marks");
		if (!s.marks.isEmpty())
		{
			com.google.gson.JsonArray ms = new com.google.gson.JsonArray();
			for (Object m : s.marks)
			{
				if (m instanceof java.util.Map)
				{
					JsonObject o = new JsonObject();
					o.addProperty("kind", String.valueOf(((java.util.Map<?, ?>) m).get("kind")));
					o.addProperty("what", String.valueOf(((java.util.Map<?, ?>) m).get("what")));
					ms.add(o);
				}
			}
			n.add("marks", ms);
		}
		index().add(f.getFileName(), n);
		dirty = true;
		return n;
	}

	// ---- jobs

	/** At the start: what a crash left behind packed (and, {@code send}, queued to go up by itself: Jace, 11/21/2026,
	 *  round three), the size cap kept, the index's entries for files gone dropped. */
	void tidy(long most, Collection<String> busy, boolean send, Runnable then)
	{
		run("tidying the encounters' folder", () ->
		{
			Filepath d = dir();
			for (String left : EncounterFiles.finishLeftovers(d, System.currentTimeMillis()))
			{
				if (send)
				{
					queueNow(left);
				}
			}
			EncounterFiles.cap(d, most, spared(busy));
			Set<String> there = new HashSet<>(EncounterFiles.names(d));
			boolean changed = index().entrySet().removeIf(en -> !there.contains(en.getKey())
				// (one another RuneLite is still writing or packing, already queued under its packed name)
				&& !(en.getKey().endsWith(EncounterFiles.EXT) && there.contains(en.getKey().substring(0, en.getKey().length() - EncounterFiles.EXT.length()))));
			// (a scene moment whose recording's gone goes too: 11/21/2026)
			try (java.util.stream.Stream<Filepath> all = d.walk(1))
			{
				for (Filepath f : (Iterable<Filepath>) all::iterator)
				{
					String n = f.getFileName();
					if (n.endsWith(".moment") && !there.contains(n.substring(0, n.length() - ".moment".length())))
					{
						f.deleteIfExists();
					}
				}
			}
			if (changed)
			{
				saveIndex();
			}
			then.run();
		}, null);
	}

	/** A recording just packed: summarized now, the size cap kept. */
	void packed(String file, long most, Collection<String> busy, Runnable then)
	{
		run("summarizing " + file, () ->
		{
			// (then runs however this goes, 11/26/2026: it's what builds the moment and lets the send go; a summary that
			// failed here left the recording marked as building till the client closed, and no moment)
			try
			{
				Filepath d = dir();
				Filepath f = d.joinSegment(file);
				if (f.isFile())
				{
					summarized(f);
				}
				for (String gone : EncounterFiles.cap(d, most, spared(busy)))
				{
					index().remove(gone);
				}
				saveIndex();
			}
			finally
			{
				then.run();
			}
		}, null);
	}

	/** The rows, newest first (LISTED cards at most in Recent), summarizing any not yet summarized; and how many more the folder has. */
	void list(Collection<String> busy, java.util.function.BiConsumer<List<Row>, Integer> rows, Consumer<String> problem)
	{
		run("reading the encounters", () ->
		{
			List<Filepath> all = EncounterFiles.list(dir());
			List<Row> out = new ArrayList<>();
			// (round three: a recording's earlier parts aren't rows of their own; the last part's row is all of it)
			Set<String> followed = new HashSet<>();
			for (Map.Entry<String, JsonElement> en : index().entrySet())
			{
				if (en.getValue().isJsonObject() && str(en.getValue().getAsJsonObject(), "follows") != null)
				{
					followed.add(str(en.getValue().getAsJsonObject(), "follows"));
				}
			}
			// (Recent: the newest LISTED cards, a trip's recordings one card as the side tab draws them, and a trip begun
			// in them listed whole; 12/04/2026)
			int cards = 0;
			Set<String> recentTrips = new HashSet<>();
			boolean lastRecent = false;
			for (Filepath f : all)
			{
				boolean room = cards < LISTED;
				if (!room)
				{
					// (past the newest, the rest of a trip begun in them, and only what the page keeps past its days: the
					// side tab's Kept for good, Best times and Collection log show them however old; 11/30/2026, Jace:
					// "my 'the fractured archive' encounter that i kept ... does not appear at the top")
					JsonObject old = entry(f.getFileName());
					String oldTrip = old == null ? null : str(old, "trip");
					boolean unread = lastRecent && (old == null || !old.has("tripRead"));
					if (!(oldTrip != null && recentTrips.contains(oldTrip)) && !unread && (old == null || !stays(old)))
					{
						lastRecent = false;
						continue;
					}
				}
				if (busy.contains(f.getFileName()) || !EncounterFiles.isPacked(f.getFileName()) || followed.contains(f.getFileName()))
				{
					continue;
				}
				JsonObject e;
				try
				{
					e = summarized(f);
				}
				catch (IOException | RuntimeException ex)
				{
					log.debug("outside: couldn't read encounter {}", f.getFileName(), ex);
					continue;
				}
				if (str(e, "follows") != null)
				{
					// (a part read for the first time just now names the one before: that one's row goes)
					followed.add(str(e, "follows"));
					out.removeIf(r -> followed.contains(r.file));
				}
				Row r = row(f, e);
				if (str(e, "follows") != null)
				{
					r = withTicks(r, (int) chainSummary(dir(), f.getFileName())[1]);
				}
				boolean newest = room || r.trip != null && recentTrips.contains(r.trip);
				lastRecent = newest;
				if (!newest && !r.stays())
				{
					continue;
				}
				if (newest && (r.trip == null || recentTrips.add(r.trip)))
				{
					cards++;
				}
				r.recent = newest;
				out.add(r);
			}
			int files = out.size();
			for (Map.Entry<String, JsonObject> en : pageOnly.entrySet())
			{
				JsonObject e = en.getValue();
				double at = e.has("at") ? e.get("at").getAsDouble() : 0;
				Row r = new Row(en.getKey(), str(e, "who"), LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli((long) at),
					java.time.ZoneId.systemDefault()), e.has("ticks") ? e.get("ticks").getAsInt() : 0, false, false, null,
					str(e, "fight"), str(e, "channel"), e.has("shown") ? e.get("shown").getAsBoolean() : null);
				r.kept = bool(e, "kept");
				r.featured = bool(e, "featured");
				r.best = bool(e, "best");
				r.slots = strs(e, "slots");
				r.pageOnly = true;
				out.add(r);
			}
			if (dirty)
			{
				saveIndex();
			}
			rows.accept(out, Math.max(0, all.size() - files));
		}, problem);
	}

	private static Row row(Filepath f, JsonObject e) throws IOException
	{
		LocalDateTime when = EncounterFiles.stamp(f.getFileName());
		if (when == null)
		{
			when = LocalDateTime.ofInstant(f.getLastModifiedTime().toInstant(), java.time.ZoneId.systemDefault());
		}
		Row r = new Row(f.getFileName(), str(e, "who"), when, e.has("ticks") ? e.get("ticks").getAsInt() : 0,
			bool(e, "died"), bool(e, "killed"), str(e, "player"), str(e, "fight"), str(e, "channel"),
			e.has("shown") ? e.get("shown").getAsBoolean() : null);
		r.kept = bool(e, "kept");
		r.featured = bool(e, "featured");
		r.best = bool(e, "best");
		r.slots = strs(e, "slots");
		r.send = str(e, "send");
		r.why = str(e, "why");
		r.moment = f.getParent().joinSegment(momentName(f.getFileName())).isFile();
		r.trip = str(e, "trip");
		r.tripNo = e.has("tripNo") ? e.get("tripNo").getAsInt() : 0;
		r.tripEnd = str(e, "tripEnd");
		r.struck = bool(e, "struck");
		r.glimpse = str(e, "glimpse");
		if (e.has("marks") && e.get("marks").isJsonArray())
		{
			List<String[]> ms = new java.util.ArrayList<>();
			for (com.google.gson.JsonElement m : e.getAsJsonArray("marks"))
			{
				if (m.isJsonObject() && str(m.getAsJsonObject(), "kind") != null)
				{
					ms.add(new String[]{str(m.getAsJsonObject(), "kind"), str(m.getAsJsonObject(), "what")});
				}
			}
			r.marks = ms;
		}
		return r;
	}

	/** A row with the whole recording's length (its parts'). */
	private static Row withTicks(Row r, int ticks)
	{
		Row n = new Row(r.file, r.who, r.when, ticks, r.died, r.killed, r.player, r.fight, r.channel, r.shown);
		n.kept = r.kept;
		n.featured = r.featured;
		n.best = r.best;
		n.slots = r.slots;
		n.recent = r.recent;
		n.send = r.send;
		n.why = r.why;
		n.moment = r.moment;
		n.trip = r.trip;
		n.tripNo = r.tripNo;
		n.tripEnd = r.tripEnd;
		n.struck = r.struck;
		return n;
	}

	/** A recording's start and length as the page has them, its parts joined: {the first part's start (ms), every part's
	 *  ticks added up} (EncounterFiles.eachJoined counts them so). The files thread. */
	private double[] chainSummary(Filepath d, String file) throws IOException
	{
		double at = 0, ticks = 0;
		List<Filepath> parts = EncounterFiles.chain(d, file);
		for (int i = 0; i < parts.size(); i++)
		{
			Filepath p = parts.get(i);
			JsonObject e = EncounterFiles.isPacked(p.getFileName()) ? summarized(p) : null;
			if (e == null)
			{
				continue;
			}
			if (i == 0)
			{
				at = e.has("at") ? e.get("at").getAsDouble() : 0;
			}
			ticks += e.has("ticks") ? e.get("ticks").getAsDouble() : 0;
		}
		if (parts.isEmpty())
		{
			JsonObject e = entry(file);
			at = e != null && e.has("at") ? e.get("at").getAsDouble() : 0;
			ticks = e != null && e.has("ticks") ? e.get("ticks").getAsDouble() : 0;
		}
		return new double[]{at, ticks};
	}

	private static String str(JsonObject e, String k)
	{
		return e.has(k) && e.get(k).isJsonPrimitive() ? e.get(k).getAsString() : null;
	}

	private static boolean bool(JsonObject e, String k)
	{
		return e.has(k) && e.get(k).isJsonPrimitive() && e.get(k).getAsBoolean();
	}

	/** An entry's list of words (none: empty). */
	private static List<String> strs(JsonObject e, String k)
	{
		if (!e.has(k) || !e.get(k).isJsonArray())
		{
			return java.util.Collections.emptyList();
		}
		List<String> out = new ArrayList<>();
		for (JsonElement x : e.getAsJsonArray(k))
		{
			if (x.isJsonPrimitive())
			{
				out.add(x.getAsString());
			}
		}
		return java.util.Collections.unmodifiableList(out);
	}

	/** Whether the page keeps an entry's fight past its days (Row.stays, from the index). */
	private static boolean stays(JsonObject e)
	{
		return bool(e, "kept") || bool(e, "featured") || bool(e, "best") || !strs(e, "slots").isEmpty();
	}

	/** The page's own marks on an entry (12/03/2026): a boss's best, the log slots it filled; set or taken off. */
	private static boolean pageMarks(JsonObject e, boolean best, List<String> slots)
	{
		boolean changed = best ? set(e, "best", true) : e.remove("best") != null;
		if (slots == null || slots.isEmpty())
		{
			changed |= e.remove("slots") != null;
		}
		else if (!slots.equals(strs(e, "slots")))
		{
			com.google.gson.JsonArray a = new com.google.gson.JsonArray();
			slots.forEach(a::add);
			e.add("slots", a);
			changed = true;
		}
		return changed;
	}

	/**
	 * A recording stripped for the page (EncounterStrip, as the page's strip.js), gzipped, with its summary: read twice,
	 * a line at a time (first every other player's name in it, then each line stripped and packed as it comes), so a long
	 * raid is never whole in memory.
	 */
	void prepare(String file, Consumer<Prepared> ready, Consumer<String> problem)
	{
		run("reading " + file, () ->
		{
			Filepath f = dir().joinSegment(file);
			if (!f.isFile())
			{
				throw new IOException("it isn't there any more");
			}
			if (!EncounterFiles.isHeader(EncounterFiles.firstLine(f)))
			{
				throw new IOException("it isn't an encounter recording");
			}
			// (a recording past the length limit: its parts joined, the ticks running on; round three)
			List<Filepath> parts = EncounterFiles.chain(dir(), file);
			if (parts.isEmpty())
			{
				parts = java.util.Collections.singletonList(f);
			}
			EncounterStrip.Names names = new EncounterStrip.Names();
			EncounterFiles.eachJoined(parts, names::line);
			EncounterStrip.Stripper st = new EncounterStrip.Stripper(names.pattern());
			EncounterStrip.Summarizer z = new EncounterStrip.Summarizer();
			EncounterFiles.Packer packer = new EncounterFiles.Packer();
			IOException[] failed = new IOException[1];
			EncounterFiles.eachJoined(parts, line ->
			{
				String kept = st.line(line);
				if (kept != null && failed[0] == null)
				{
					z.line(kept);
					try
					{
						packer.line(kept);
					}
					catch (IOException e)
					{
						failed[0] = e;
					}
				}
			});
			if (failed[0] != null)
			{
				throw failed[0];
			}
			EncounterStrip.Summary s = z.finish();
			Prepared p = new Prepared(file, packer.finish((int) s.ticks), s, st.removed);
			// (its scene moment, if one was made: its tick read from its own meta, as the relay reads it)
			Filepath mf = dir().joinSegment(momentName(file));
			if (mf.isFile() && mf.size() <= 3 * 1024 * 1024)
			{
				try (InputStream in = mf.openInputStream())
				{
					byte[] b = in.readAllBytes();
					EncounterMoment.Moment m = EncounterMoment.decode(b);
					int tick = (int) EncounterMoment.num(m.meta.get("tick"));
					if (tick >= 0 && tick <= s.ticks)
					{
						p.moment = b;
						p.momentTick = tick;
					}
				}
				catch (IOException | RuntimeException e)
				{
					log.warn("outside: the moment beside {} couldn't be read; it goes without", file, e);
				}
			}
			if (p.moment == null)
			{
				// (round eight: why it goes without, said in the upload's meta)
				p.momentWhy = noMomentWhy(entry(file), mf.isFile(), building.contains(file));
			}
			ready.accept(p);
		}, problem);
	}

	/** What's on the page from a recording (fight null: nothing), or the choice of shown or kept before it goes. */
	void onPage(String file, String channel, String fight, Boolean shown, Runnable then)
	{
		run("noting " + file, () ->
		{
			if (file.startsWith(PAGE))
			{
				// (a fight on the page only: taken down, it goes; else its shown follows)
				JsonObject p = pageOnly.get(file);
				if (fight == null && shown == null)
				{
					pageOnly.remove(file);
				}
				else if (p != null && shown != null)
				{
					p.addProperty("shown", shown);
				}
				then.run();
				return;
			}
			JsonObject e = entry(file);
			if (e == null)
			{
				e = new JsonObject();
				index().add(file, e);
			}
			if (fight == null)
			{
				e.remove("fight");
				e.remove("channel");
				e.remove("kept");
				e.remove("featured");
				e.remove("best");
				e.remove("slots");
			}
			else
			{
				e.addProperty("fight", fight);
				e.addProperty("channel", channel);
			}
			if (shown != null)
			{
				e.addProperty("shown", shown);
			}
			saveIndex();
			then.run();
		}, null);
	}

	/**
	 * The page's own list (GET /fights/<channel>, as its owner: every fight on it) against what the index says went up
	 * from here for that channel: one taken down on the page, or gone with its days, is no longer on it; one shown or
	 * kept on the page is shown or kept here.
	 */
	void reconcile(String channel, Map<String, boolean[]> fights, Runnable then)
	{
		reconcile(channel, fights, new java.util.HashMap<>(), new java.util.HashMap<>(), then);
	}

	/** As above, and a page fight no entry names found by its start and length ({@code times}: id to {at, ticks}, as the
	 *  page's list has them): a recording that went up before the index kept its id, or whose answer never came, is that
	 *  fight's (11/30/2026, Jace's featured Fractured Archive raid of 11/21, not in Kept for good). */
	void reconcile(String channel, Map<String, boolean[]> fights, Map<String, double[]> times, Map<String, String> foes, Runnable then)
	{
		reconcile(channel, fights, times, foes, new java.util.HashMap<>(), then);
	}

	/** As above, each fight's marks {shown, kept for good, featured, a boss's best} (the fourth may be left off: false),
	 *  and the collection log slots each filled ({@code slots}: id to names, as the page's list has them; 12/03/2026). */
	void reconcile(String channel, Map<String, boolean[]> fights, Map<String, double[]> times, Map<String, String> foes,
		Map<String, List<String>> slots, Runnable then)
	{
		run("reading what's on the page", () ->
		{
			boolean changed = false;
			// (a page moved to the player's new name has its fights with it: theirs under the new name here too)
			for (Map.Entry<String, JsonElement> kv : index().entrySet())
			{
				JsonObject e = kv.getValue().isJsonObject() ? kv.getValue().getAsJsonObject() : new JsonObject();
				if (str(e, "fight") != null && !channel.equals(str(e, "channel")) && fights.containsKey(str(e, "fight")))
				{
					e.addProperty("channel", channel);
					changed = true;
				}
			}
			Set<String> claimed = new HashSet<>();
			for (Map.Entry<String, JsonElement> kv : index().entrySet())
			{
				JsonElement v = kv.getValue();
				if (v.isJsonObject() && channel.equals(str(v.getAsJsonObject(), "channel")) && str(v.getAsJsonObject(), "fight") != null)
				{
					claimed.add(str(v.getAsJsonObject(), "fight"));
				}
			}
			Map<String, double[]> open = new java.util.HashMap<>();
			for (Map.Entry<String, double[]> t : times.entrySet())
			{
				if (!claimed.contains(t.getKey()) && t.getValue()[0] > 0)
				{
					open.put(t.getKey(), t.getValue());
				}
			}
			if (!open.isEmpty())
			{
				Set<String> followed = new HashSet<>();
				for (Map.Entry<String, JsonElement> kv : index().entrySet())
				{
					JsonElement v = kv.getValue();
					if (v.isJsonObject() && str(v.getAsJsonObject(), "follows") != null)
					{
						followed.add(str(v.getAsJsonObject(), "follows"));
					}
				}
				Filepath d = dir();
				List<String> files = new ArrayList<>();
				for (Map.Entry<String, JsonElement> kv : index().entrySet())
				{
					files.add(kv.getKey());
				}
				for (String file : files)
				{
					JsonElement v = index().get(file);
					if (open.isEmpty())
					{
						break;
					}
					if (!v.isJsonObject() || str(v.getAsJsonObject(), "fight") != null || followed.contains(file)
						|| !d.joinSegment(file).isFile())
					{
						continue;
					}
					double[] whole;
					try
					{
						whole = chainSummary(d, file);
					}
					catch (IOException | RuntimeException ex)
					{
						continue;
					}
					String found = null;
					for (Map.Entry<String, double[]> t : open.entrySet())
					{
						if (whole[0] > 0 && t.getValue()[0] == whole[0] && t.getValue()[1] == whole[1])
						{
							found = t.getKey();
							break;
						}
					}
					if (found != null)
					{
						JsonObject e = index().get(file).getAsJsonObject();
						e.addProperty("fight", found);
						e.addProperty("channel", channel);
						open.remove(found);
						changed = true;
					}
				}
			}
			for (Map.Entry<String, JsonElement> en : index().entrySet())
			{
				if (!en.getValue().isJsonObject())
				{
					continue;
				}
				JsonObject e = en.getValue().getAsJsonObject();
				String id = str(e, "fight");
				if (id == null || !channel.equals(str(e, "channel")))
				{
					continue;
				}
				// (each: shown, kept for good, featured, a boss's best)
				boolean[] on = fights.get(id);
				if (on == null)
				{
					e.remove("fight");
					e.remove("channel");
					e.remove("kept");
					e.remove("featured");
					e.remove("best");
					e.remove("slots");
					// (taken down there: never sent again by itself)
					if (EncounterQueue.SENT.equals(str(e, "send")))
					{
						e.addProperty("why", "taken down from your page");
					}
					changed = true;
					continue;
				}
				changed |= set(e, "shown", on[0]) | set(e, "kept", on[1]) | set(e, "featured", on[2])
					| pageMarks(e, on.length > 3 && on[3], slots.get(id));
			}
			// (what the page keeps past its days that no recording here is: its own row, from the page's list)
			Set<String> here = new HashSet<>();
			for (Map.Entry<String, JsonElement> en : index().entrySet())
			{
				if (en.getValue().isJsonObject() && channel.equals(str(en.getValue().getAsJsonObject(), "channel")))
				{
					String id = str(en.getValue().getAsJsonObject(), "fight");
					if (id != null)
					{
						here.add(id);
					}
				}
			}
			pageOnly.clear();
			for (Map.Entry<String, boolean[]> f : fights.entrySet())
			{
				boolean[] on = f.getValue();
				boolean best = on.length > 3 && on[3];
				List<String> filled = slots.getOrDefault(f.getKey(), java.util.Collections.emptyList());
				if (here.contains(f.getKey()) || !(on[1] || on[2] || best || !filled.isEmpty()))
				{
					continue;
				}
				JsonObject e = new JsonObject();
				e.addProperty("fight", f.getKey());
				e.addProperty("channel", channel);
				e.addProperty("shown", on[0]);
				e.addProperty("kept", on[1] || on[2]);
				e.addProperty("featured", on[2]);
				pageMarks(e, best, filled);
				e.addProperty("who", foes.getOrDefault(f.getKey(), "a fight"));
				double[] t = times.get(f.getKey());
				if (t != null)
				{
					e.addProperty("at", t[0]);
					e.addProperty("ticks", (int) t[1]);
				}
				pageOnly.put(PAGE + f.getKey(), e);
			}
			if (changed)
			{
				saveIndex();
			}
			then.run();
		}, null);
	}

	private static boolean set(JsonObject e, String k, boolean v)
	{
		if (e.has(k) && e.get(k).isJsonPrimitive() && e.get(k).getAsBoolean() == v)
		{
			return false;
		}
		e.addProperty(k, v);
		return true;
	}

	/** Kept for good, or the page's featured one, as the relay answered (the featured one is always kept; a page has
	 *  one featured, so the others' marks go). */
	void marks(String file, Boolean kept, Boolean featured, Runnable then)
	{
		run("noting " + file, () ->
		{
			JsonObject e = entry(file);
			if (e == null)
			{
				return;
			}
			if (Boolean.TRUE.equals(featured))
			{
				for (Map.Entry<String, JsonElement> en : index().entrySet())
				{
					if (en.getValue().isJsonObject())
					{
						en.getValue().getAsJsonObject().remove("featured");
					}
				}
			}
			if (kept != null)
			{
				e.addProperty("kept", kept);
			}
			if (featured != null)
			{
				e.addProperty("featured", featured);
			}
			saveIndex();
			then.run();
		}, null);
	}

	// ---- each encounter up by itself (11/21/2026; EncounterQueue)

	/** A recording finished with "Put each encounter on my page" on: due to go up (once its moment's made). */
	void queue(String file, Runnable then)
	{
		run("queueing " + file, () ->
		{
			queueNow(file);
			then.run();
		}, null);
	}

	/** Queued on the files thread (one on the page already, or queued once before: never twice). The file may not be
	 *  packed yet (round three: queued as the recording ends, so a client closed while it packs still sends it). */
	private void queueNow(String file) throws IOException
	{
		JsonObject e = entry(file);
		if (e == null)
		{
			e = new JsonObject();
			index().add(file, e);
		}
		if (e.has("fight") || e.has("send"))
		{
			return;
		}
		e.addProperty("send", EncounterQueue.DUE);
		e.addProperty("next", 0L);
		e.addProperty("tries", 0);
		saveIndex();
	}

	/** A recording whose moment is still to be made (its scene was taken as it ended): the sender waits for it. Called
	 *  on the client's thread as it ends, before it's packed. */
	void expect(String file)
	{
		building.add(file);
		// (and kept in the index till it's made or said why not, 11/26/2026: a client closed meanwhile sends it next time
		// saying so, not "no moment was made")
		run("noting " + file + "'s moment is coming", () ->
		{
			JsonObject e = entry(file);
			if (e == null)
			{
				e = new JsonObject();
				index().add(file, e);
			}
			if (!e.has("momentWhy") && !dir().joinSegment(momentName(file)).isFile())
			{
				e.addProperty("momentDue", true);
				saveIndex();
			}
		}, null);
	}

	/** A send to make now: its file, its index entry as it was, and whether its last send went unanswered. */
	static final class Due
	{
		final String file;
		final boolean unsure;
		final double at, ticks;

		Due(String file, boolean unsure, double at, double ticks)
		{
			this.file = file;
			this.unsure = unsure;
			this.at = at;
			this.ticks = ticks;
		}
	}

	/**
	 * The oldest recording due to go up now, for the character logged in ({@code me}; one recorded on another waits),
	 * its moment made; marked "sending" (and its tries counted) before anything leaves, so a crash mid-send is known to
	 * be unsure. Null when none is due. The files thread.
	 */
	void nextDue(long now, String me, Collection<String> busy, Consumer<Due> found)
	{
		run("finding what's due to go up", () ->
		{
			Filepath d = dir();
			String best = null;
			LocalDateTime bestWhen = null;
			for (Map.Entry<String, JsonElement> en : index().entrySet())
			{
				if (!en.getValue().isJsonObject())
				{
					continue;
				}
				JsonObject e = en.getValue().getAsJsonObject();
				String st = str(e, "send");
				if (!EncounterQueue.DUE.equals(st) && !EncounterQueue.SENDING.equals(st) || e.has("fight"))
				{
					continue;
				}
				if (e.has("next") && e.get("next").getAsLong() > now || busy.contains(en.getKey()) || building.contains(en.getKey()))
				{
					continue;
				}
				if (!d.joinSegment(en.getKey()).isFile())
				{
					continue;
				}
				// (only on the character it was recorded on: its player read from its header first, if it hasn't been;
				// one that names no player (not this recorder's) never goes by itself; round three)
				if (!e.has("who"))
				{
					try
					{
						e = summarized(d.joinSegment(en.getKey()));
					}
					catch (IOException | RuntimeException ex)
					{
						continue;
					}
				}
				String player = str(e, "player");
				if (player == null || me == null || !OutsidePanel.sameName(player, me))
				{
					continue;
				}
				LocalDateTime when = EncounterFiles.stamp(en.getKey());
				if (best == null || when != null && bestWhen != null && when.isBefore(bestWhen))
				{
					best = en.getKey();
					bestWhen = when;
				}
			}
			if (best == null)
			{
				found.accept(null);
				return;
			}
			JsonObject e = entry(best);
			boolean unsure = EncounterQueue.SENDING.equals(str(e, "send"));
			e.addProperty("send", EncounterQueue.SENDING);
			e.addProperty("tries", (e.has("tries") ? e.get("tries").getAsInt() : 0) + 1);
			saveIndex();
			// (the page's list has the parts joined: the first part's start, every part's ticks; round three)
			double[] whole = chainSummary(d, best);
			found.accept(new Due(best, unsure, whole[0], whole[1]));
		}, null);
	}

	/** A send's end: its state and when it's due again; on the page, its id and the page's channel too. */
	void sent(String file, EncounterQueue.After after, String fight, String channel, Boolean shown, Runnable then)
	{
		run("noting " + file, () ->
		{
			JsonObject e = entry(file);
			if (e == null)
			{
				return;
			}
			e.addProperty("send", after.state);
			e.addProperty("next", after.next);
			if (after.why == null)
			{
				e.remove("why");
			}
			else
			{
				e.addProperty("why", after.why);
			}
			if (fight != null)
			{
				e.addProperty("fight", fight);
				e.addProperty("channel", channel);
				e.addProperty("tries", 0);
			}
			if (shown != null)
			{
				e.addProperty("shown", shown);
			}
			saveIndex();
			then.run();
		}, null);
	}

	/** How many tries a recording's send has had. */
	int triesOf(JsonObject e)
	{
		return e != null && e.has("tries") ? e.get("tries").getAsInt() : 0;
	}

	// ---- the scene moments (11/21/2026; EncounterScene)

	/**
	 * A recording's moment built from what its scene took (on the moments thread), once the recording's packed and
	 * summarized: its foes and label from the summary (never a player's name), then written beside it. {@code then}
	 * runs either way (made or not: the sender waits on it).
	 */
	void moment(String file, EncounterScene.Taken taken, Runnable then)
	{
		if (taken == null || taken.none != null)
		{
			// (round eight, 11/21/2026: why there's none, kept with it for the upload's meta)
			String why = taken == null ? null : taken.none;
			run("noting why " + file + " has no moment", () ->
			{
				try
				{
					noteNoMoment(file, why);
				}
				finally
				{
					building.remove(file);
					then.run();
				}
			}, null);
			return;
		}
		building.add(file);
		run("reading " + file + "'s summary", () ->
		{
			Map<String, Object> base = new java.util.LinkedHashMap<>();
			Filepath target;
			try
			{
				JsonObject e = entry(file);
				base.put("fight", null);
				base.put("foes", e != null && e.has("who") ? e.get("who").getAsString() : null);
				base.put("label", e != null && e.has("label") ? e.get("label").getAsString() : null);
				base.put("at", e != null && e.has("at") ? (Object) e.get("at").getAsDouble() : null);
				target = dir().joinSegment(momentName(file));
			}
			catch (IOException | RuntimeException ex)
			{
				// (11/26/2026: this used to end here silently, the recording marked as building till the client closed,
				// and its send waiting with it; now it says why and goes)
				log.warn("outside: {}'s moment couldn't be begun; it goes without", file, ex);
				try
				{
					noteNoMoment(file, "its moment couldn't be begun: " + (ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName()));
				}
				finally
				{
					building.remove(file);
					then.run();
				}
				return;
			}
			try
			{
				moments.execute(() ->
				{
					try
					{
						long t0 = System.nanoTime();
						byte[] bytes = EncounterScene.build(taken, base, file.hashCode());
						long ms = (System.nanoTime() - t0) / 1_000_000;
						run("writing " + file + "'s moment", () ->
						{
							try
							{
								target.write(bytes, java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.TRUNCATE_EXISTING,
									java.nio.file.StandardOpenOption.WRITE);
								noteMomentMade(file);
								log.info("outside: {}'s moment: {} KB, built in {} ms; the client thread's share {} ms over {} frames taken ({} us a frame), the still scene {} ms, the buffer {} KB, {} frames kept; the tracks about {} KB, built at {} KB (frames {}x apart, {} dots a model at most; made smaller {} times for memory)",
									file, bytes.length / 1024, ms, taken.clientNanos / 1_000_000, taken.framesTaken,
									taken.framesTaken == 0 ? 0 : taken.clientNanos / 1000 / taken.framesTaken, taken.stillNanos / 1_000_000,
									taken.bufferBytes / 1024, taken.frames.size(), taken.trackBytes / 1024, taken.trackBytesBuilt / 1024, taken.spacing, taken.trackMost,
									taken.smaller);
							}
							finally
							{
								building.remove(file);
								then.run();
							}
						}, null);
					}
					catch (IOException | RuntimeException | Error ex)
					{
						// (any Error too, 11/26/2026: one that wasn't OutOfMemoryError ended this thread with nothing said, the
						// recording marked as building and its send waiting till the client closed)
						if (ex instanceof EncounterMoment.NoMoment)
						{
							log.info("outside: {}'s moment couldn't be made ({}); it goes without", file, ex.getMessage());
						}
						else
						{
							log.warn("outside: {}'s moment couldn't be made; it goes without", file, ex);
						}
						String why = "it couldn't be made: " + (ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName());
						run("noting why " + file + " has no moment", () ->
						{
							try
							{
								noteNoMoment(file, why);
							}
							finally
							{
								building.remove(file);
								then.run();
							}
						}, null);
					}
				});
			}
			catch (java.util.concurrent.RejectedExecutionException ex)
			{
				// (the plugin stopping: the index keeps momentDue, so its send says why, next time)
				building.remove(file);
			}
		}, null);
	}

	/** Why a recording has no moment (round eight), in its index entry ("momentWhy"), on the files thread; null: none
	 *  known, nothing written. */
	private void noteNoMoment(String file, String why) throws IOException
	{
		JsonObject e = entry(file);
		if (why == null)
		{
			// (none known: no longer due, all the same)
			if (e != null && e.remove("momentDue") != null)
			{
				saveIndex();
			}
			return;
		}
		if (e == null)
		{
			e = new JsonObject();
			index().add(file, e);
		}
		e.addProperty("momentWhy", why);
		e.remove("momentDue");
		saveIndex();
	}

	/** Its moment written: no longer due (11/26/2026), on the files thread. */
	private void noteMomentMade(String file) throws IOException
	{
		JsonObject e = entry(file);
		if (e != null && (e.remove("momentDue") != null | e.remove("momentWhy") != null))
		{
			saveIndex();
		}
	}

	/** Why a recording that goes up has no moment, from its index entry ({@code e}, or null) and whether its moment's file
	 *  is there but unread ({@code unread}) or still being made ({@code making}): the reason noted when it couldn't be
	 *  made; else, due and never made, RuneLite closed (or the plugin stopped) before it was (11/26/2026, Don Danz's
	 *  Phosani's Nightmare: "no moment was made", its moment's making never finished before the client closed or never
	 *  said why); else as before. */
	static String noMomentWhy(JsonObject e, boolean unread, boolean making)
	{
		if (e != null && e.has("momentWhy"))
		{
			return e.get("momentWhy").getAsString();
		}
		if (unread)
		{
			return "its moment was too big or couldn't be read";
		}
		if (making)
		{
			return "its moment was still being made";
		}
		if (e != null && e.has("momentDue"))
		{
			return "RuneLite closed or the plugin stopped before its moment was made";
		}
		return "no moment was made";
	}

	/** What the index says of one recording (null: nothing), on the files thread. */
	void entryOf(String file, Consumer<JsonObject> found)
	{
		run("reading the index", () -> found.accept(entry(file)), null);
	}

	/** ✕: the recording's file deleted from this computer (one being written or packed left alone). */
	void delete(String file, Collection<String> busy, Runnable then, Consumer<String> problem)
	{
		run("deleting " + file, () ->
		{
			if (busy.contains(file) || !EncounterFiles.isRecordingName(file))
			{
				return;
			}
			// (its earlier parts with it: they're one recording; round three)
			for (Filepath p : EncounterFiles.chain(dir(), file))
			{
				String n = p.getFileName();
				if (busy.contains(n) || !EncounterFiles.isRecordingName(n))
				{
					continue;
				}
				p.deleteIfExists();
				dir().joinSegment(momentName(n)).deleteIfExists();
				index().remove(n);
			}
			dir().joinSegment(file).deleteIfExists();
			dir().joinSegment(momentName(file)).deleteIfExists();
			index().remove(file);
			saveIndex();
			then.run();
		}, problem);
	}

	/** The folder's place, for pasting into a file manager (a plugin may not open folders itself). */
	void where(Consumer<String> found, Consumer<String> problem)
	{
		run("finding the encounters' folder", () -> found.accept(dir().toString()), problem);
	}
}
