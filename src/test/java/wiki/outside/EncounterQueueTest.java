package wiki.outside;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.runelite.client.util.Filepath;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Each encounter up by itself (11/21/2026): the sender's answers (EncounterQueue) and its queue in the index
 * (EncounterShelf): a 429 waits its Retry-After, the relay out of reach waits longer each time, a send with no answer is
 * looked for before it's sent again, one on the page is never sent again, one recorded on another character waits.
 */
public class EncounterQueueTest
{
	@Test
	public void answers()
	{
		long now = 1_000_000L;
		EncounterQueue.After a = EncounterQueue.answered(201, null, null, now, 1);
		assertEquals(EncounterQueue.SENT, a.state);
		a = EncounterQueue.answered(429, "120", "60 fights an hour at most: try again later", now, 1);
		assertEquals(EncounterQueue.DUE, a.state);
		assertEquals(now + 120_000L, a.next);
		assertTrue(a.why, a.why.contains("2 min"));
		// (no Retry-After, or nonsense: a minute)
		assertEquals(now + 60_000L, EncounterQueue.answered(429, null, null, now, 1).next);
		assertEquals(now + 60_000L, EncounterQueue.answered(429, "soon", null, now, 1).next);
		a = EncounterQueue.answered(404, null, "fights aren't on here", now, 1);
		assertEquals(EncounterQueue.DUE, a.state);
		assertEquals(now + EncounterQueue.FIGHTS_OFF_WAIT, a.next);
		assertEquals(EncounterQueue.HELD, EncounterQueue.answered(403, null, "wrong key", now, 1).state);
		for (int code : new int[]{400, 413, 415})
		{
			assertEquals(EncounterQueue.REFUSED, EncounterQueue.answered(code, null, "no", now, 1).state);
		}
		// (a failing relay, and one out of reach, wait longer each time, hourly at most)
		assertEquals(now + 60_000L, EncounterQueue.answered(502, null, null, now, 1).next);
		assertEquals(now + 300_000L, EncounterQueue.answered(502, null, null, now, 3).next);
		assertEquals(now + 3_600_000L, EncounterQueue.answered(502, null, null, now, 40).next);
		a = EncounterQueue.lost(now, 2);
		assertEquals(EncounterQueue.SENDING, a.state);
		assertEquals(now + 120_000L, a.next);
	}

	@Test
	public void sameFight()
	{
		Map<String, Object> f = new HashMap<>();
		f.put("at", 1763700000000.0);
		f.put("ticks", 412.0);
		assertTrue(EncounterQueue.sameFight(f, 1763700000000.0, 412));
		assertFalse(EncounterQueue.sameFight(f, 1763700000000.0, 413));
		assertFalse(EncounterQueue.sameFight(f, 0, 412));
		assertFalse(EncounterQueue.sameFight(null, 1763700000000.0, 412));
	}

	private static <T> T await(java.util.function.Consumer<java.util.function.Consumer<T>> job) throws Exception
	{
		CompletableFuture<T> f = new CompletableFuture<>();
		job.accept(f::complete);
		return f.get(10, TimeUnit.SECONDS);
	}

	private static void await(EncounterShelf shelf, java.util.function.Consumer<Runnable> job) throws Exception
	{
		CompletableFuture<Void> f = new CompletableFuture<>();
		job.accept(() -> f.complete(null));
		f.get(10, TimeUnit.SECONDS);
	}

	/** a packed recording in the folder, from the samples EncounterFilesTest writes, with its index entry */
	private static void recording(Path enc, String name, String player, long at) throws IOException
	{
		Files.write(enc.resolve(name), new byte[]{0x1f, (byte) 0x8b});
		JsonObject e = new JsonObject();
		e.addProperty("size", 2);
		e.addProperty("who", "Giant Mole");
		e.addProperty("ticks", 40);
		e.addProperty("at", (double) at);
		if (player != null)
		{
			e.addProperty("player", player);
		}
		Path idx = enc.resolve(EncounterFiles.INDEX);
		JsonObject all = Files.exists(idx) ? new Gson().fromJson(new String(Files.readAllBytes(idx), StandardCharsets.UTF_8), JsonObject.class) : new JsonObject();
		all.add(name, e);
		Files.write(idx, new Gson().toJson(all).getBytes(StandardCharsets.UTF_8));
	}

	@Test
	public void theQueue() throws Exception
	{
		Path root = Files.createTempDirectory("outside");
		Path enc = Files.createDirectories(root.resolve("encounters"));
		recording(enc, "20261121-101500-Giant_Mole.jsonl.gz", "camo field", 1763720100000L);
		recording(enc, "20261121-100000-Giant_Mole.jsonl.gz", "camo field", 1763719200000L);
		recording(enc, "20261121-102000-Vorkath.jsonl.gz", "someone else", 1763720400000L);
		EncounterShelf shelf = new EncounterShelf(new Gson(), () -> Filepath.Unchecked.getRooted(root));
		List<String> files = new ArrayList<>();
		java.io.File[] there = enc.toFile().listFiles();
		for (java.io.File f : there)
		{
			if (f.getName().endsWith(".gz"))
			{
				files.add(f.getName());
			}
		}
		Collections.sort(files);
		for (String f : files)
		{
			await(shelf, done -> shelf.queue(f, done));
		}
		long now = System.currentTimeMillis();
		// (the oldest first, for the character logged in; the other character's waits)
		EncounterShelf.Due d = await(c -> shelf.nextDue(now, "camo field", Collections.emptySet(), c));
		assertEquals("20261121-100000-Giant_Mole.jsonl.gz", d.file);
		assertFalse(d.unsure);
		assertEquals(1763719200000.0, d.at, 0);
		// (sent, no answer: unsure, and not due again till its wait's over)
		await(shelf, done -> shelf.sent(d.file, EncounterQueue.lost(now, 1), null, null, null, done));
		EncounterShelf.Due d2 = await(c -> shelf.nextDue(now, "camo field", Collections.emptySet(), c));
		assertEquals("20261121-101500-Giant_Mole.jsonl.gz", d2.file);
		// (a 429 for it: due again only after its Retry-After)
		await(shelf, done -> shelf.sent(d2.file, EncounterQueue.answered(429, "300", null, now, 1), null, null, null, done));
		assertNull(EncounterQueueTest.<EncounterShelf.Due>await(c -> shelf.nextDue(now, "camo field", Collections.emptySet(), c)));
		// (later: the unsure one comes back marked unsure, so it's looked for on the page before it goes again)
		EncounterShelf.Due d3 = await(c -> shelf.nextDue(now + 61_000L, "camo field", Collections.emptySet(), c));
		assertEquals(d.file, d3.file);
		assertTrue(d3.unsure);
		// (on the page: never sent again, nor queued again)
		await(shelf, done -> shelf.sent(d3.file, EncounterQueue.answered(201, null, null, now, 2), "abc123", "camo_field", true, done));
		await(shelf, done -> shelf.queue(d3.file, done));
		EncounterShelf.Due d4 = await(c -> shelf.nextDue(now + 3_600_000L, "camo field", Collections.emptySet(), c));
		assertEquals(d2.file, d4.file);
		await(shelf, done -> shelf.sent(d4.file, EncounterQueue.answered(201, null, null, now, 1), "def456", "camo_field", null, done));
		assertNull(EncounterQueueTest.<EncounterShelf.Due>await(c -> shelf.nextDue(now + 7_200_000L, "camo field", Collections.emptySet(), c)));
		// (the other character's, once they've logged in)
		EncounterShelf.Due d5 = await(c -> shelf.nextDue(now, "Someone Else", Collections.emptySet(), c));
		assertEquals("20261121-102000-Vorkath.jsonl.gz", d5.file);
		// (the rows say so: on the page with its id; the sender's state)
		List<EncounterShelf.Row> rows = await(c -> shelf.list(Collections.emptySet(), (r, more) -> c.accept(r), null));
		int onPage = 0;
		for (EncounterShelf.Row r : rows)
		{
			onPage += r.fight != null ? 1 : 0;
		}
		assertEquals(2, onPage);
		shelf.shutDown();
	}

	/** (11/21/2026, round three) a crash's leftover packed at the next start goes up by itself (only with the switch on, and
	 *  only for the character it was recorded on); one that names no player never goes by itself */
	@Test
	public void aCrashsLeftoverIsQueuedAtTheStart() throws Exception
	{
		Path root = Files.createTempDirectory("outside");
		Path enc = Files.createDirectories(root.resolve("encounters"));
		Path plain = enc.resolve("20261121-110000-Vorkath.jsonl");
		Files.write(plain, ("{\"t\":0,\"c\":1,\"e\":\"header\",\"label\":\"Vorkath\",\"startedMs\":1763722800000,\"player\":\"camo field\"}\n"
			+ "{\"t\":0,\"c\":2,\"e\":\"tick\"}\n{\"t\":1,\"c\":32,\"e\":\"tick\"}\n").getBytes(StandardCharsets.UTF_8));
		Files.setLastModifiedTime(plain, java.nio.file.attribute.FileTime.fromMillis(System.currentTimeMillis() - EncounterFiles.IDLE_MS - 1000));
		recording(enc, "20261121-100000-Giant_Mole.jsonl.gz", null, 1763719200000L);
		EncounterShelf shelf = new EncounterShelf(new Gson(), () -> Filepath.Unchecked.getRooted(root));
		await(shelf, done -> shelf.tidy(200L << 20, Collections.emptySet(), true, done));
		await(shelf, done -> shelf.queue("20261121-100000-Giant_Mole.jsonl.gz", done));
		long now = System.currentTimeMillis();
		assertNull(EncounterQueueTest.<EncounterShelf.Due>await(c -> shelf.nextDue(now, "Someone Else", Collections.emptySet(), c)));
		EncounterShelf.Due d = await(c -> shelf.nextDue(now, "camo field", Collections.emptySet(), c));
		assertEquals("20261121-110000-Vorkath.jsonl.gz", d.file);
		assertEquals(1763722800000.0, d.at, 0);
		assertEquals(2.0, d.ticks, 0);
		await(shelf, done -> shelf.sent(d.file, EncounterQueue.answered(201, null, null, now, 1), "abc", "camo_field", true, done));
		// (the one naming no player: never by itself)
		assertNull(EncounterQueueTest.<EncounterShelf.Due>await(c -> shelf.nextDue(now, "camo field", Collections.emptySet(), c)));
		shelf.shutDown();
	}

	/** a recording in the folder as the recorder leaves one: packed (as a crash's leftover is, at the start), its name */
	private static String packedRecording(Path root, Path enc, String name) throws Exception
	{
		Path plain = enc.resolve(name);
		Files.write(plain, ("{\"t\":0,\"c\":1,\"e\":\"header\",\"format\":6,\"label\":\"Phosani's Nightmare\",\"startedMs\":1795646372019,\"player\":\"camo field\"}\n"
			+ "{\"t\":0,\"c\":2,\"e\":\"tick\"}\n{\"t\":1,\"c\":32,\"e\":\"tick\"}\n").getBytes(StandardCharsets.UTF_8));
		Files.setLastModifiedTime(plain, java.nio.file.attribute.FileTime.fromMillis(System.currentTimeMillis() - EncounterFiles.IDLE_MS - 1000));
		EncounterShelf shelf = new EncounterShelf(new Gson(), () -> Filepath.Unchecked.getRooted(root));
		await(shelf, done -> shelf.tidy(200L << 20, Collections.emptySet(), false, done));
		shelf.shutDown();
		assertTrue(Files.exists(enc.resolve(name + EncounterFiles.EXT)));
		return name + EncounterFiles.EXT;
	}

	/**
	 * (11/26/2026, Don Danz's Phosani's Nightmare went up eleven hours after it ended saying only "no moment was made":
	 * its moment's making never finished, and nothing said why) A recording whose moment was coming as RuneLite closed goes
	 * up next time saying so; one whose moment couldn't be made says why; one made says nothing.
	 */
	@Test
	public void aMomentNeverFinishedSaysWhyNextTime() throws Exception
	{
		Path root = Files.createTempDirectory("outside");
		Path enc = Files.createDirectories(root.resolve("encounters"));
		String file = packedRecording(root, enc, "20261125-223932-Sisterhood-Sanctuary.jsonl");
		// (it ends, its moment's coming; the client closes before it's made)
		EncounterShelf shelf = new EncounterShelf(new Gson(), () -> Filepath.Unchecked.getRooted(root));
		shelf.expect(file);
		EncounterQueueTest.<JsonObject>await(c -> shelf.entryOf(file, c));
		shelf.shutDown();
		// (the next start: it goes up saying so, not "no moment was made")
		EncounterShelf next = new EncounterShelf(new Gson(), () -> Filepath.Unchecked.getRooted(root));
		EncounterShelf.Prepared p = await(c -> next.prepare(file, c, null));
		assertNull(p.moment);
		assertEquals("RuneLite closed or the plugin stopped before its moment was made", p.momentWhy);
		// (its making ended with a reason: that reason, and it's no longer due)
		await(next, done -> next.moment(file, EncounterScene.none("the scene's buffer was full"), done));
		p = await(c -> next.prepare(file, c, null));
		assertEquals("the scene's buffer was full", p.momentWhy);
		assertFalse(EncounterQueueTest.<JsonObject>await(c -> next.entryOf(file, c)).has("momentDue"));
		next.shutDown();
		// (nothing expected, nothing known: as before)
		assertEquals("no moment was made", EncounterShelf.noMomentWhy(null, false, false));
		assertEquals("its moment was too big or couldn't be read", EncounterShelf.noMomentWhy(new JsonObject(), true, false));
		JsonObject due = new JsonObject();
		due.addProperty("momentDue", true);
		assertEquals("its moment was still being made", EncounterShelf.noMomentWhy(due, false, true));
	}

	/** (11/26/2026) A moment whose making fails anywhere still lets the recording's send go, saying why: a summary that
	 *  can't be read once it's packed (it used to leave the recording marked as building till the client closed, and its
	 *  moment never made), and a moment with nothing in it to build. */
	@Test
	public void aMomentsFailureNeverHoldsTheSend() throws Exception
	{
		Path root = Files.createTempDirectory("outside");
		Path enc = Files.createDirectories(root.resolve("encounters"));
		// (packed, but not a recording a summary can be read from)
		Files.write(enc.resolve("20261126-041049-Nex.jsonl.gz"), new byte[]{1, 2, 3, 4});
		EncounterShelf shelf = new EncounterShelf(new Gson(), () -> Filepath.Unchecked.getRooted(root));
		shelf.expect("20261126-041049-Nex.jsonl.gz");
		await(shelf, done -> shelf.packed("20261126-041049-Nex.jsonl.gz", 200L << 20, Collections.emptySet(), done));
		// (a Taken with nothing in it: its build fails on the moments thread, and says so)
		EncounterScene.Taken empty = new EncounterScene.Taken();
		empty.frames = new ArrayList<>();
		await(shelf, done -> shelf.moment("20261126-041049-Nex.jsonl.gz", empty, done));
		JsonObject e = await(c -> shelf.entryOf("20261126-041049-Nex.jsonl.gz", c));
		assertTrue(e.toString(), e.get("momentWhy").getAsString().startsWith("it couldn't be made"));
		assertFalse(e.has("momentDue"));
		shelf.shutDown();
	}

	@Test
	public void aPageFightNoEntryNamesIsFoundByItsStartAndLength() throws Exception
	{
		// (11/30/2026, Jace's featured raid of 11/21: on the page, its file here, but its entry never named it)
		Path root = Files.createTempDirectory("outside");
		Path enc = Files.createDirectories(root.resolve("encounters"));
		recording(enc, "20261121-154900-Fractured_Archive.jsonl.gz", "sburb", 1763740140000L);
		recording(enc, "20261121-170000-Giant_Mole.jsonl.gz", "sburb", 1763744400000L);
		EncounterShelf shelf = new EncounterShelf(new Gson(), () -> Filepath.Unchecked.getRooted(root));
		Map<String, boolean[]> fights = new HashMap<>();
		fights.put("UV0R_qgP1joM_F9P72cpAw", new boolean[]{true, true, true});
		fights.put("someOtherFightIdXXXXXX", new boolean[]{true, false, false});
		Map<String, double[]> times = new HashMap<>();
		times.put("UV0R_qgP1joM_F9P72cpAw", new double[]{1763740140000.0, 40});
		times.put("someOtherFightIdXXXXXX", new double[]{1763740140000.0, 41});
		await(shelf, done -> shelf.reconcile("sburb", fights, times, new HashMap<>(), done));
		JsonObject raid = await(c -> shelf.entryOf("20261121-154900-Fractured_Archive.jsonl.gz", c));
		assertEquals("UV0R_qgP1joM_F9P72cpAw", raid.get("fight").getAsString());
		assertTrue(raid.get("kept").getAsBoolean());
		assertTrue(raid.get("featured").getAsBoolean());
		JsonObject mole = await(c -> shelf.entryOf("20261121-170000-Giant_Mole.jsonl.gz", c));
		assertFalse(mole.has("fight"));
	}

	@Test
	public void aKeptFightWithNoRecordingHereIsARowOfItsOwn() throws Exception
	{
		// (11/30/2026: Jace's kept raid, its file taken by the folder's size cap: Kept for good shows it from the page)
		Path root = Files.createTempDirectory("outside");
		Path enc = Files.createDirectories(root.resolve("encounters"));
		recording(enc, "20261130-001500-Mad_Angel.jsonl.gz", "sburb", 1764460500000L);
		EncounterShelf shelf = new EncounterShelf(new Gson(), () -> Filepath.Unchecked.getRooted(root));
		Map<String, boolean[]> fights = new HashMap<>();
		fights.put("UV0R_qgP1joM_F9P72cpAw", new boolean[]{true, true, true});
		fights.put("notKeptFightIdXXXXXXXX", new boolean[]{true, false, false});
		Map<String, double[]> times = new HashMap<>();
		times.put("UV0R_qgP1joM_F9P72cpAw", new double[]{1763740140000.0, 7882});
		Map<String, String> foes = new HashMap<>();
		foes.put("UV0R_qgP1joM_F9P72cpAw", "Archive Guardian, Ezekiel and 5 more");
		await(shelf, done -> shelf.reconcile("sburb", fights, times, foes, done));
		List<EncounterShelf.Row> rows = await(c -> shelf.list(Collections.emptySet(), (r, more) -> c.accept(r), p -> c.accept(null)));
		EncounterShelf.Row raid = rows.stream().filter(r -> r.pageOnly).findFirst().orElse(null);
		assertEquals(EncounterShelf.PAGE + "UV0R_qgP1joM_F9P72cpAw", raid.file);
		assertEquals("Archive Guardian, Ezekiel and 5 more", raid.who);
		assertEquals(7882, raid.ticks);
		assertTrue(raid.kept);
		assertTrue(raid.featured);
		assertEquals(1, rows.stream().filter(r -> r.pageOnly).count());
		// (its id found by the hooks as a recording's is)
		JsonObject e = await(c -> shelf.entryOf(raid.file, c));
		assertEquals("UV0R_qgP1joM_F9P72cpAw", e.get("fight").getAsString());
		// (taken down there: gone)
		await(shelf, done -> shelf.onPage(raid.file, null, null, null, done));
		JsonObject after = await(c -> shelf.entryOf(raid.file, c));
		assertNull(after);
	}

	@Test
	public void recentCountsATripOnce() throws Exception
	{
		// (12/04/2026: a Nex trip of 25 kills, then one death, then a trip of 4, filled the 30 listed and showed three
		// cards, the older trips on the page only "older in the folder". Recent counts cards, a trip one, so a long trip
		// leaves room for the rest; and a trip is listed whole)
		Path root = Files.createTempDirectory("outside");
		Path enc = Files.createDirectories(root.resolve("encounters"));
		long at = 1764800000000L;
		int n = 0;
		// (oldest first: 40 trips of 3, then one of 25 newest)
		for (int t = 0; t < 40; t++)
		{
			for (int k = 1; k <= 3; k++)
			{
				tripRecording(enc, String.format("20261201-%06d-Nex.jsonl.gz", n++), "trip-" + t, k, at + n * 60_000L);
			}
		}
		for (int k = 1; k <= 25; k++)
		{
			tripRecording(enc, String.format("20261201-%06d-Nex.jsonl.gz", n++), "trip-long", k, at + n * 60_000L);
		}
		EncounterShelf shelf = new EncounterShelf(new Gson(), () -> Filepath.Unchecked.getRooted(root));
		List<Integer> more = new java.util.ArrayList<>();
		List<EncounterShelf.Row> rows = await(c -> shelf.list(Collections.emptySet(), (r, m) -> { more.add(m); c.accept(r); }, p -> c.accept(null)));
		List<EncounterShelf.Row> recent = new java.util.ArrayList<>();
		rows.stream().filter(r -> r.recent).forEach(recent::add);
		assertEquals(EncounterShelf.LISTED, OutsidePanel.viewCount(OutsidePanel.VIEW_RECENT, recent));
		assertEquals(25, recent.stream().filter(r -> "trip-long".equals(r.trip)).count());
		// (the long trip and 29 trips of 3, each whole)
		assertEquals(25 + 29 * 3, recent.size());
		java.util.Map<String, Long> perTrip = new java.util.HashMap<>();
		recent.forEach(r -> perTrip.merge(r.trip, 1L, Long::sum));
		assertTrue(perTrip.toString(), perTrip.entrySet().stream().allMatch(e -> e.getKey().equals("trip-long") ? e.getValue() == 25 : e.getValue() == 3));
		assertEquals(Integer.valueOf(n - recent.size()), more.get(0));
	}

	/** a recording of a trip, already summarized with its trip */
	private static void tripRecording(Path enc, String name, String trip, int no, long at) throws IOException
	{
		recording(enc, name, "sburb", at);
		Path idx = enc.resolve(EncounterFiles.INDEX);
		JsonObject all = new Gson().fromJson(new String(Files.readAllBytes(idx), StandardCharsets.UTF_8), JsonObject.class);
		JsonObject e = all.getAsJsonObject(name);
		e.addProperty("who", "Nex");
		e.addProperty("killed", true);
		e.addProperty("tripRead", true);
		e.addProperty("trip", trip);
		e.addProperty("tripNo", no);
		Files.write(idx, new Gson().toJson(all).getBytes(StandardCharsets.UTF_8));
	}

	@Test
	public void thePageKeepsBestsAndLogSlotsByThemselves() throws Exception
	{
		// (12/03/2026, the side tab's views: a boss's best and a fight that filled a collection log slot are kept by the
		// page itself, so the tab lists them however old, spares their files, and shows one with no recording here)
		Path root = Files.createTempDirectory("outside");
		Path enc = Files.createDirectories(root.resolve("encounters"));
		recording(enc, "20261101-100000-Vorkath.jsonl.gz", "sburb", 1761991200000L);
		recording(enc, "20261102-100000-Nex.jsonl.gz", "sburb", 1762077600000L);
		for (int i = 0; i < EncounterShelf.LISTED + 1; i++)
		{
			recording(enc, String.format("20261120-10%02d00-Giant_Mole.jsonl.gz", i), "sburb", 1763632800000L + i * 60_000L);
		}
		EncounterShelf shelf = new EncounterShelf(new Gson(), () -> Filepath.Unchecked.getRooted(root));
		Map<String, boolean[]> fights = new HashMap<>();
		fights.put("vorkathBestIdXXXXXXXXX", new boolean[]{true, false, false, true});
		fights.put("nexSlotIdXXXXXXXXXXXXX", new boolean[]{true, false, false, false});
		fights.put("pageOnlyBestIdXXXXXXXX", new boolean[]{false, false, false, true});
		fights.put("plainOldFightIdXXXXXXX", new boolean[]{true, false, false, false});
		Map<String, double[]> times = new HashMap<>();
		times.put("vorkathBestIdXXXXXXXXX", new double[]{1761991200000.0, 40});
		times.put("nexSlotIdXXXXXXXXXXXXX", new double[]{1762077600000.0, 40});
		times.put("pageOnlyBestIdXXXXXXXX", new double[]{1700000000000.0, 90});
		Map<String, String> foes = new HashMap<>();
		foes.put("pageOnlyBestIdXXXXXXXX", "Zulrah");
		Map<String, List<String>> slots = new HashMap<>();
		slots.put("nexSlotIdXXXXXXXXXXXXX", java.util.Arrays.asList("Nihil horn", "Torva full helm (damaged)"));
		await(shelf, done -> shelf.reconcile("sburb", fights, times, foes, slots, done));
		List<EncounterShelf.Row> rows = await(c -> shelf.list(Collections.emptySet(), (r, more) -> c.accept(r), p -> c.accept(null)));
		EncounterShelf.Row vork = rows.stream().filter(r -> r.file.contains("Vorkath")).findFirst().orElse(null);
		EncounterShelf.Row nex = rows.stream().filter(r -> r.file.contains("Nex")).findFirst().orElse(null);
		EncounterShelf.Row zul = rows.stream().filter(r -> r.pageOnly).findFirst().orElse(null);
		assertTrue(vork.best && !vork.recent && vork.stays() && !vork.kept);
		assertEquals(java.util.Arrays.asList("Nihil horn", "Torva full helm (damaged)"), nex.slots);
		assertTrue(!nex.recent && nex.stays() && !nex.best);
		assertEquals(EncounterShelf.PAGE + "pageOnlyBestIdXXXXXXXX", zul.file);
		assertTrue(zul.best && !zul.recent);
		assertEquals("Zulrah", zul.who);
		// (the newest LISTED are Recent, whatever they are; the oldest mole, past them and kept by nothing, isn't listed)
		assertEquals(EncounterShelf.LISTED, rows.stream().filter(r -> r.recent).count());
		assertFalse(rows.stream().anyMatch(r -> r.file.equals("20261120-100000-Giant_Mole.jsonl.gz")));
		// (the folder's cap: the oldest go, never a best's or a log slot's)
		await(shelf, done -> shelf.packed("20261120-103000-Giant_Mole.jsonl.gz", 6, Collections.emptySet(), done));
		assertTrue(Files.exists(enc.resolve("20261101-100000-Vorkath.jsonl.gz")));
		assertTrue(Files.exists(enc.resolve("20261102-100000-Nex.jsonl.gz")));
		assertFalse(Files.exists(enc.resolve("20261120-100000-Giant_Mole.jsonl.gz")));
		// (beaten, and the slots' fight's marks gone: the page no longer keeps them by themselves)
		fights.put("vorkathBestIdXXXXXXXXX", new boolean[]{true, false, false, false});
		slots.clear();
		await(shelf, done -> shelf.reconcile("sburb", fights, times, foes, slots, done));
		JsonObject v = await(c -> shelf.entryOf("20261101-100000-Vorkath.jsonl.gz", c));
		JsonObject n = await(c -> shelf.entryOf("20261102-100000-Nex.jsonl.gz", c));
		assertFalse(v.toString(), v.has("best"));
		assertFalse(n.toString(), n.has("slots"));
		assertEquals("vorkathBestIdXXXXXXXXX", v.get("fight").getAsString());
	}

	@Test
	public void theTabsViews()
	{
		// (12/03/2026: the side tab's list, one view at a time, each with how many it holds; a trip one in Recent)
		List<String> views = OutsidePanel.fightViews();
		assertEquals(java.util.Arrays.asList(OutsidePanel.VIEW_RECENT, OutsidePanel.VIEW_KEPT, OutsidePanel.VIEW_BEST), views.subList(0, 3));
		assertEquals(OutsidePanel.VIEW_LOG, views.get(3));
		List<EncounterShelf.Row> rows = new ArrayList<>();
		for (int i = 0; i < 4; i++)
		{
			EncounterShelf.Row r = new EncounterShelf.Row("f" + i, "Vorkath", java.time.LocalDateTime.now(), 90, false, true, null, null, null, null);
			r.trip = i < 3 ? "tripIdXXXXXX" : null;
			rows.add(r);
		}
		assertEquals(2, OutsidePanel.viewCount(OutsidePanel.VIEW_RECENT, rows));
		assertEquals(4, OutsidePanel.viewCount(OutsidePanel.VIEW_BEST, rows));
		rows.get(1).trip = "otherTripXXX";
		assertEquals(3, OutsidePanel.viewCount(OutsidePanel.VIEW_RECENT, rows)); // (a trip of one is a row of its own)
		assertTrue(OutsidePanel.emptyView(OutsidePanel.VIEW_BEST).contains("quickest"));
		assertTrue(OutsidePanel.emptyView(OutsidePanel.VIEW_LOG).contains("New addition notification"));
	}

	@Test
	public void theFoldersCapSparesWhatsKeptOnThePage() throws Exception
	{
		// (11/30/2026: the cap had taken Jace's kept raid; the oldest go, never one kept for good or featured)
		Path root = Files.createTempDirectory("outside");
		Path enc = Files.createDirectories(root.resolve("encounters"));
		recording(enc, "20261121-154900-Fractured_Archive.jsonl.gz", "sburb", 1763740140000L);
		recording(enc, "20261122-100000-Giant_Mole.jsonl.gz", "sburb", 1763805600000L);
		recording(enc, "20261130-001500-Mad_Angel.jsonl.gz", "sburb", 1764460500000L);
		EncounterShelf shelf = new EncounterShelf(new Gson(), () -> Filepath.Unchecked.getRooted(root));
		await(shelf, done -> shelf.onPage("20261121-154900-Fractured_Archive.jsonl.gz", "sburb", "UV0R_qgP1joM_F9P72cpAw", true, done));
		await(shelf, done -> shelf.marks("20261121-154900-Fractured_Archive.jsonl.gz", true, true, done));
		// (room for two: the oldest not kept goes, the mole; the kept raid, older still, stays)
		await(shelf, done -> shelf.packed("20261130-001500-Mad_Angel.jsonl.gz", 4, Collections.emptySet(), done));
		assertTrue(Files.exists(enc.resolve("20261121-154900-Fractured_Archive.jsonl.gz")));
		assertFalse(Files.exists(enc.resolve("20261122-100000-Giant_Mole.jsonl.gz")));
		assertTrue(Files.exists(enc.resolve("20261130-001500-Mad_Angel.jsonl.gz")));
	}

	private static JsonObject saved(Path enc) throws Exception
	{
		return new Gson().fromJson(new String(Files.readAllBytes(enc.resolve(EncounterFiles.INDEX)), StandardCharsets.UTF_8), JsonObject.class);
	}

	/** two RuneLites open on the one folder (outside-plugin#44): neither's save loses what the other wrote */
	@Test
	public void twoClientsOneIndex() throws Exception
	{
		Path root = Files.createTempDirectory("outside");
		Path enc = Files.createDirectories(root.resolve("encounters"));
		String a = "20261121-100000-Giant_Mole.jsonl.gz", b = "20261121-101500-Vorkath.jsonl.gz";
		recording(enc, a, "camo field", 1763719200000L);
		recording(enc, b, "someone else", 1763720100000L);
		EncounterShelf one = new EncounterShelf(new Gson(), () -> Filepath.Unchecked.getRooted(root));
		EncounterShelf two = new EncounterShelf(new Gson(), () -> Filepath.Unchecked.getRooted(root));
		// (both have read it before either writes)
		await(one, done -> one.queue(a, done));
		await(two, done -> two.queue(b, done));
		await(one, done -> one.marks(a, true, null, done));
		assertTrue(saved(enc).has(a));
		assertTrue(saved(enc).has(b));
		// (the same recording changed by each: both changes kept)
		await(two, done -> two.sent(a, EncounterQueue.answered(201, null, null, 1L, 1), "abc", "camo_field", true, done));
		await(one, done -> one.marks(a, null, true, done));
		JsonObject e = saved(enc).getAsJsonObject(a);
		assertEquals("abc", e.get("fight").getAsString());
		assertTrue(e.get("kept").getAsBoolean());
		assertTrue(e.get("featured").getAsBoolean());
		// (deleted in one: not brought back by the other)
		await(two, done -> two.delete(b, Collections.emptySet(), done, why -> { }));
		await(one, done -> one.marks(a, false, null, done));
		assertFalse(saved(enc).has(b));
		one.shutDown();
		two.shutDown();
	}

	/** a merge where both sides changed since the last read */
	@Test
	public void theIndexMerged()
	{
		Gson g = new Gson();
		JsonObject base = g.fromJson("{\"a\":{\"x\":1,\"y\":1},\"gone\":{\"x\":1},\"mine\":{\"x\":1}}", JsonObject.class);
		JsonObject mine = g.fromJson("{\"a\":{\"x\":2,\"y\":1},\"gone\":{\"x\":1},\"new\":{\"x\":3}}", JsonObject.class);
		JsonObject theirs = g.fromJson("{\"a\":{\"x\":1,\"y\":5},\"mine\":{\"x\":1},\"other\":{\"x\":4}}", JsonObject.class);
		EncounterShelf.merge(base, mine, theirs);
		assertEquals(g.fromJson("{\"a\":{\"x\":2,\"y\":5},\"new\":{\"x\":3},\"other\":{\"x\":4}}", JsonObject.class), mine);
	}

	private static EncounterShelf.Row of(String player, String channel)
	{
		return new EncounterShelf.Row("f", "Nex", java.time.LocalDateTime.now(), 12, false, false, player, channel == null ? null : "id", channel, true);
	}

	/** (12/25/2026, ghillie's two RuneLites: every account's recordings are in one folder, each said to be its own's) */
	@Test
	public void whoseRecordingItIs()
	{
		assertTrue(OutsidePanel.ofMe(of("sburb", "sburb"), "sburb"));
		assertFalse(OutsidePanel.ofMe(of("sburb", "sburb"), "jhmcubed"));
		assertFalse(OutsidePanel.ofMe(of("sburb", null), "jhmcubed"));
		assertTrue(OutsidePanel.ofMe(of("Camo Field", "camo_field"), "camo\u00a0field"));
		// (recorded under a name since changed, its page moved with it; one on the page only names no player)
		assertTrue(OutsidePanel.ofMe(of("kingdruuu", "drux"), "Drux"));
		assertTrue(OutsidePanel.ofMe(of(null, "camo_field"), "Camo Field"));
		assertFalse(OutsidePanel.ofMe(of(null, "sburb"), "jhmcubed"));
		assertTrue(OutsidePanel.ofMe(of(null, null), "jhmcubed"));
		assertEquals("on your page", OutsidePanel.onWhose(null));
		assertEquals("on sburb's page", OutsidePanel.onWhose("sburb"));
		assertEquals("https://outside.wiki/sburb/fight/hwrLfiyWBSG-VqJjId9uAA", Attach.fightPageOf("sburb", "hwrLfiyWBSG-VqJjId9uAA"));
	}

	/** a page moved to a new name: its fights here follow, another account's don't */
	@Test
	public void aMovedPagesFightsFollowIt() throws Exception
	{
		Path root = Files.createTempDirectory("outside");
		Path enc = Files.createDirectories(root.resolve("encounters"));
		String a = "20261121-100000-Giant_Mole.jsonl.gz", b = "20261121-101500-Vorkath.jsonl.gz";
		recording(enc, a, "kingdruuu", 1763719200000L);
		recording(enc, b, "sburb", 1763720100000L);
		EncounterShelf shelf = new EncounterShelf(new Gson(), () -> Filepath.Unchecked.getRooted(root));
		await(shelf, done -> shelf.onPage(a, "kingdruuu", "movedFight", true, done));
		await(shelf, done -> shelf.onPage(b, "sburb", "othersFight", true, done));
		Map<String, boolean[]> fights = new HashMap<>();
		fights.put("movedFight", new boolean[]{true, false, false});
		await(shelf, done -> shelf.reconcile("drux", fights, done));
		assertEquals("drux", saved(enc).getAsJsonObject(a).get("channel").getAsString());
		assertEquals("sburb", saved(enc).getAsJsonObject(b).get("channel").getAsString());
		assertEquals("othersFight", saved(enc).getAsJsonObject(b).get("fight").getAsString());
		shelf.shutDown();
	}

	/** a drop is told from a logout by the server's silence before it */
	@Test
	public void aLostConnectionSaid()
	{
		assertNull(Encounters.lostLine(31, "Chambers of Xeric", 1, 900, 0, 200));
		assertEquals("outside: connection lost: no game tick for 15 s (recording Chambers of Xeric, part 3, 292 ticks in; its longest work on the client's thread 240 ms; 0 being packed)",
			Encounters.lostLine(752, "Chambers of Xeric", 3, 292, 0, 240));
		assertEquals("outside: connection lost: no game tick for 15 s (not recording; 1 being packed)", Encounters.lostLine(752, null, 1, -1, 1, 0));
	}
}
