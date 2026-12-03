package wiki.outside;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The chat's !outside (LogCommand; 12/03/2026): what a line asks, the relay's address, and the line written over it. */
public class LogCommandTest
{
	private static final Gson GSON = new Gson();
	static final long NOW = 1_800_000_000_000L, DAY = 86_400_000L;

	/** each item's icon its id less 26000 (an icon not loaded: none for 26378), its name "item <id>" */
	private static String reply(String json, LogCommand.Ask a)
	{
		JsonObject o = json == null ? null : GSON.fromJson(json, JsonObject.class);
		return LogCommand.reply(o, a, "sburb", id -> id == 26378 ? -1 : id - 26000, id -> "item " + id, NOW);
	}

	@Test
	public void asks()
	{
		LogCommand.Ask a = LogCommand.parse("!outside nex");
		assertEquals("nex", a.page);
		assertFalse(a.missing);
		assertEquals("chambers of xeric", LogCommand.parse("!OUTSIDE   chambers of xeric  ").page);
		assertEquals("", LogCommand.parse("!outside").page);
		assertEquals("", LogCommand.parse("!outside   ").page);
		LogCommand.Ask m = LogCommand.parse("!outside missing Nex");
		assertEquals("Nex", m.page);
		assertTrue(m.missing);
		// (a name with the game's no-break space, and a tag the chat left in)
		assertEquals("fight caves", LogCommand.parse("!outside fight caves<col=ff0000>").page);
		assertEquals(LogCommand.PAGE_MOST, LogCommand.parse("!outside " + new String(new char[200]).replace('\0', 'a')).page.length());
	}

	@Test
	public void notAsks()
	{
		assertNull(LogCommand.parse(null));
		assertNull(LogCommand.parse("!outsider nex"));
		assertNull(LogCommand.parse("!log nex"));
		assertNull(LogCommand.parse("nex !outside"));
		assertNull(LogCommand.parse("!outside missing"));
	}

	@Test
	public void asksForAReplay()
	{
		LogCommand.Ask r = LogCommand.parse("!outside replay");
		assertTrue(r.replay);
		assertEquals("", r.page);
		assertEquals("nex", LogCommand.parse("!Outside Replay  nex ").page);
		assertTrue(LogCommand.parse("!outside replay chambers of xeric").replay);
		assertFalse(LogCommand.parse("!outside replays").replay); // (a page's words)
		assertEquals("https://relay/log/sburb?replay=", LogCommand.url("https://relay", "sburb", r));
		assertEquals("https://relay/log/sburb?replay=kree%27arra", LogCommand.url("https://relay", "sburb", LogCommand.parse("!outside replay kree'arra")));
	}

	@Test
	public void addresses()
	{
		assertEquals("https://relay/log/sburb?page=chambers+of+xeric", LogCommand.url("https://relay", "sburb", LogCommand.parse("!outside chambers of xeric")));
		assertEquals("https://relay/log/oran_berries?page=kree%27arra", LogCommand.url("https://relay", "oran_berries", LogCommand.parse("!outside kree'arra")));
		assertEquals("https://relay/log/sburb", LogCommand.url("https://relay", "sburb", LogCommand.parse("!outside")));
	}

	static final String NEX = "{\"page\": \"Nex\", \"tab\": \"Bosses\", \"items\": [[26348, 1], [26370, 1], [26372, 0], [26374, 0], [26376, 2],"
		+ " [26378, 1], [26380, 0]], \"kc\": [[\"Nex KC\", 1234]], \"at\": 1}";

	@Test
	public void aPage()
	{
		assertEquals("<colHIGHLIGHT>Nex<colNORMAL> (4/7)<colNORMAL>  Nex KC: <colHIGHLIGHT>1,234"
				+ "<colNORMAL>  <img=348><colNORMAL>  <img=370><colNORMAL>  <img=376>x2<colNORMAL>  item 26378",
			reply(NEX, LogCommand.parse("!outside nex")));
	}

	@Test
	public void whatsMissing()
	{
		assertEquals("<colHIGHLIGHT>Nex<colNORMAL> - missing (3/7)<colNORMAL>  Nex KC: <colHIGHLIGHT>1,234"
				+ "<colNORMAL>  <img=372><colNORMAL>  <img=374><colNORMAL>  <img=380>",
			reply(NEX, LogCommand.parse("!outside missing nex")));
		assertEquals("<colHIGHLIGHT>Vorkath<colNORMAL> - completed (1/1)",
			reply("{\"page\": \"Vorkath\", \"items\": [[26992, 1]], \"kc\": []}", LogCommand.parse("!outside missing vorkath")));
	}

	@Test
	public void theWholeLog()
	{
		assertEquals("<colHIGHLIGHT>Outside.wiki/sburb<colNORMAL>  Collection log: <colHIGHLIGHT>648/1,699",
			reply("{\"count\": 648, \"max\": 1699, \"at\": 1}", LogCommand.parse("!outside")));
	}

	@Test
	public void theKillEachCameFrom()
	{
		String got = NEX.replace("\"at\": 1}", "\"got\": {\"26348\": {\"fight\": \"a\", \"at\": 1, \"kc\": 1198}, \"26376\": {\"fight\": \"b\", \"at\": 2},"
			+ " \"26372\": {\"fight\": \"c\", \"at\": 3, \"kc\": 5}, \"26370\": {\"kc\": 9}}, \"at\": 1}");
		assertEquals("<colHIGHLIGHT>Nex<colNORMAL> (4/7)<colNORMAL>  Nex KC: <colHIGHLIGHT>1,234"
				+ "<colNORMAL>  <img=348> at 1,198 kc<colNORMAL>  <img=370><colNORMAL>  <img=376>x2 (recorded)<colNORMAL>  item 26378"
				+ "<colNORMAL>  Watch the kills: <colHIGHLIGHT>Outside.wiki/sburb",
			reply(got, LogCommand.parse("!outside nex")));
		// (what's missing came from no kill)
		assertFalse(reply(got, LogCommand.parse("!outside missing nex")).contains("kc<"));
		assertFalse(reply(got, LogCommand.parse("!outside missing nex")).contains("Watch"));
	}

	@Test
	public void aReplay()
	{
		String r = "{\"replay\": {\"id\": \"x\", \"name\": \"Nex\", \"at\": " + (NOW - 3 * DAY - 5000) + ", \"ticks\": 268, \"died\": false, \"kc\": 1198,"
			+ " \"slots\": [[26348, \"Nihil horn\"], [0, \"Mystery <b>box\"], [26378, \"Zaryte\"]]}}";
		assertEquals("<colHIGHLIGHT>Nex<colNORMAL>  2:41 at <colHIGHLIGHT>1,198<colNORMAL> kc, 3 days ago  New:<colNORMAL> <img=348>"
				+ "<colNORMAL> Mystery <lt>b<gt>box<colNORMAL> Zaryte<colNORMAL>  Watch it: <colHIGHLIGHT>Outside.wiki/sburb",
			reply(r, LogCommand.parse("!outside replay nex")));
		String died = "{\"replay\": {\"name\": \"Vorkath\", \"at\": " + (NOW - 90_000) + ", \"ticks\": 6100, \"died\": true, \"slots\": []}}";
		assertEquals("<colHIGHLIGHT>Vorkath<colNORMAL>  died at 1:01:00, 1 minute ago<colNORMAL>  Watch it: <colHIGHLIGHT>Outside.wiki/sburb",
			reply(died, LogCommand.parse("!outside replay")));
		assertEquals("<colNORMAL>No replays on this Outside page yet.",
			reply("{\"error\": \"No replays on this Outside page yet.\"}", LogCommand.parse("!outside replay")));
		assertNull(reply("{\"replay\": {\"name\": \"Nex\"}}", LogCommand.parse("!outside replay")));
		assertNull(reply(NEX, LogCommand.parse("!outside replay")));
	}

	@Test
	public void timesAsTheGameGivesThem()
	{
		assertEquals("0:00", LogCommand.duration(0));
		assertEquals("2:41", LogCommand.duration(268));
		assertEquals("1:01:00", LogCommand.duration(6100));
		assertEquals("just now", LogCommand.ago(-5000));
		assertEquals("1 minute ago", LogCommand.ago(60_000));
		assertEquals("2 hours ago", LogCommand.ago(2 * 3_600_000L + 5));
		assertEquals("59 days ago", LogCommand.ago(59 * DAY));
		assertEquals("3 months ago", LogCommand.ago(95 * DAY));
		assertEquals("2 years ago", LogCommand.ago(800 * DAY));
	}

	@Test
	public void theRelaysRefusalAsItIs()
	{
		assertEquals("<colNORMAL>This Outside page is friends only.",
			reply("{\"error\": \"This Outside page is friends only.\"}", LogCommand.parse("!outside nex")));
	}

	@Test
	public void noTagFromTheRelayDraws()
	{
		String r = reply("{\"page\": \"<img=1>Nex\", \"items\": [[26348, 1]], \"kc\": [[\"<col=ff0000>x\", 1]]}", LogCommand.parse("!outside nex"));
		assertFalse(r.contains("<img=1>"));
		assertFalse(r.contains("<col=ff0000>"));
		assertTrue(r.contains("<lt>img=1<gt>Nex"));
		assertEquals("<colNORMAL><lt>b<gt> <at>", reply("{\"error\": \"<b>\\n@\"}", LogCommand.parse("!outside nex")));
	}

	@Test
	public void unreadableAnswersLeaveTheLine()
	{
		assertNull(reply(null, LogCommand.parse("!outside nex")));
		assertNull(reply("{}", LogCommand.parse("!outside nex")));
		assertNull(reply("{\"page\": \"Nex\"}", LogCommand.parse("!outside nex")));
		assertNull(reply("{\"page\": \"Nex\", \"items\": [[26348, 1]]}", LogCommand.parse("!outside")));
	}

	@Test
	public void oddSlotsLeftOut()
	{
		assertEquals("<colHIGHLIGHT>Nex<colNORMAL> (1/1)<colNORMAL>  <img=348>",
			reply("{\"page\": \"Nex\", \"items\": [[26348, 1], [0, 1], [\"x\", 1], [26350], [-1, 2]], \"kc\": [[\"a\"], [1, 2]]}", LogCommand.parse("!outside nex")));
	}
}
