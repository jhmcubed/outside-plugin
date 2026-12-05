package wiki.outside;

import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * A recording's kill times (update 10, 12/04/2026): read from its chat lines as ghillie's replay/times.js reads them
 * (each case here checked against times.js's fromChats and short() in node, 12/04/2026), and carried in the upload's meta
 * so a personal best reaches the owner's Discord as the fight goes up.
 */
public class EncounterTimesTest
{
	private static String upload(String... lines)
	{
		EncounterTimes x = new EncounterTimes();
		for (String l : lines)
		{
			String[] p = l.split("\\|", 3);
			x.chat(Integer.parseInt(p[0]), p[1].isEmpty() ? null : p[1], p[2]);
		}
		List<Object> u = x.forUpload();
		return u == null ? null : EncounterStrip.Js.stringify(u);
	}

	@Test
	public void aKillsTimeAndItsBest()
	{
		assertEquals("[{\"boss\":\"Vorkath\",\"time\":\"1:48\",\"t\":5,\"pb\":\"1:12\"}]",
			upload("5|GAMEMESSAGE|Your Vorkath kill count is: 418.", "5|GAMEMESSAGE|Fight duration: <col=ff0000>1:48</col>. Personal best: 1:12"));
		// (a new best, its count line after it: RuneLite's out-of-order personal best)
		assertEquals("[{\"boss\":\"Zulrah\",\"time\":\"1:10.20\",\"t\":5,\"best\":true}]",
			upload("5|GAMEMESSAGE|Fight duration: <col=ff0000>1:10.20</col> (new personal best)", "6|GAMEMESSAGE|Your Zulrah kill count is: 12."));
		// (the same as the best it names is a best; a trailing full stop tidied; no type read too)
		assertEquals("[{\"boss\":\"Nex\",\"time\":\"2:23.40\",\"t\":2,\"best\":true}]",
			upload("1||Your Nex kill count is: 1,198.", "2|GAMEMESSAGE|Fight duration: 2:23.40.. Personal best: 2:23.40"));
		assertEquals("[{\"boss\":\"Phantom Muspah\",\"time\":\"0:55\",\"t\":1,\"best\":true}]",
			upload("1|GAMEMESSAGE|Subdued in 0:55 (new personal best)", "1|GAMEMESSAGE|Your subdued Phantom Muspah count is: 4."));
	}

	@Test
	public void raids()
	{
		assertEquals("[{\"boss\":\"Chambers of Xeric\",\"time\":\"28:28.80\",\"t\":9,\"best\":true,\"team\":\"3 players\"}]",
			upload("9|FRIENDSCHATNOTIFICATION|Congratulations - your raid is complete! Team size: 3 players Duration: 28:28.80 (new personal best)",
				"9|GAMEMESSAGE|Your completed Chambers of Xeric count is: 50."));
		assertEquals("[{\"boss\":null,\"time\":\"30:01\",\"t\":9,\"pb\":\"28:28.80\",\"team\":\"Solo\"}]",
			upload("9|FRIENDSCHATNOTIFICATION|Congratulations - your raid is complete! Team size: Solo Duration: 30:01 Personal best: 28:28.80"));
		// (a room's own time is a chapter, never a kill)
		assertEquals("[{\"boss\":\"Theatre of Blood\",\"time\":\"20:00.4\",\"t\":90,\"pb\":\"19:00.0\"}]",
			upload("2|GAMEMESSAGE|Wave: 3", "50|GAMEMESSAGE|Wave 'The Maiden of Sugadinti' (Normal Mode) complete! Duration: 1:30.6",
				"90|GAMEMESSAGE|Your completed Theatre of Blood count is: 9.", "90|GAMEMESSAGE|Theatre of Blood completion time: 20:00.4. Personal best: 19:00.0"));
		assertEquals("[{\"boss\":\"Fractured Archive\",\"time\":\"5:00.00\",\"t\":1,\"best\":true}]",
			upload("1|GAMEMESSAGE|The Fractured Archive: Total completion time: 5:00.00 (new personal best)"));
	}

	@Test
	public void nothingTheRelayWouldRefuse()
	{
		// (no time: none in the meta, so the owner's page reads the recording as before)
		assertNull(upload("1|GAMEMESSAGE|Your Vorkath kill count is: 418."));
		// (a player's own words are never the game's)
		assertNull(upload("1|PUBLICCHAT|Fight duration: 1:00 (new personal best)"));
		// (a time the relay wouldn't take would refuse the whole upload: left out, times.js keeps it)
		assertNull(upload("1|GAMEMESSAGE|Your Gauntlet completion count is: 4.", "1|GAMEMESSAGE|Challenge duration: 1.2.3. Personal best: 6:00"));
		// (at most the relay's eight, the last of them)
		String[] many = new String[12];
		for (int i = 0; i < many.length; i++)
		{
			many[i] = i + "|GAMEMESSAGE|Lap duration: 1:" + (10 + i) + ". Personal best: 1:00";
		}
		String u = upload(many);
		assertTrue(u.startsWith("[{\"boss\":null,\"time\":\"1:14\",\"t\":4,"));
		assertEquals(EncounterTimes.MOST, u.split("\"time\"").length - 1);
	}

	@Test
	public void theMetaCarriesThem()
	{
		EncounterStrip.Summary s = EncounterStrip.summary("{\"t\":0,\"c\":1,\"e\":\"header\",\"format\":6,\"label\":\"Vorkath\",\"startedMs\":1795196500541}\n"
			+ "{\"t\":5,\"c\":2,\"e\":\"chat\",\"type\":\"GAMEMESSAGE\",\"text\":\"Your Vorkath kill count is: 418.\"}\n"
			+ "{\"t\":5,\"c\":2,\"e\":\"chat\",\"type\":\"GAMEMESSAGE\",\"text\":\"Fight duration: 1:10 (new personal best)\"}\n");
		String meta = EncounterStrip.meta(s, null);
		assertTrue(meta, meta.contains(",\"times\":[{\"boss\":\"Vorkath\",\"time\":\"1:10\",\"t\":5,\"best\":true}]"));
		// (none read: no times in it)
		assertTrue(!EncounterStrip.meta(EncounterStrip.summary(EncounterStripTest.IN), false).contains("times"));
	}

	static final String MOLE = "{\"t\":0,\"c\":1,\"e\":\"header\",\"format\":6,\"label\":\"Giant Mole\",\"startedMs\":1795196500541}\n"
		+ "{\"t\":0,\"c\":1,\"e\":\"npcdef\",\"def\":{\"id\":5779,\"name\":\"Giant Mole\"}}\n"
		+ "{\"t\":10,\"c\":2,\"e\":\"hit\",\"who\":{\"k\":\"npc\",\"id\":5779},\"amount\":0}\n"
		+ "{\"t\":50,\"c\":3,\"e\":\"hit\",\"who\":{\"k\":\"npc\",\"id\":5779},\"amount\":200}\n"
		+ "{\"t\":93,\"c\":4,\"e\":\"npc_gone\",\"who\":{\"k\":\"npc\",\"id\":5779},\"dead\":true}\n"
		+ "{\"t\":94,\"c\":5,\"e\":\"chat\",\"type\":\"GAMEMESSAGE\",\"text\":\"Your Giant Mole kill count is: 41.\"}\n";

	/** The kill-time fallback (update 10): a lone boss killed with no time line from the game, timed from its first hit
	 *  to its death and marked as Outside's own; never when the game gave one, a chapter came, or the player died. */
	@Test
	public void timedByOutside()
	{
		assertEquals("0:49.80", EncounterTimes.ofTicks(83));
		assertEquals("1:00:00.00", EncounterTimes.ofTicks(6000));
		assertTrue(EncounterTimes.TIME.matcher(EncounterTimes.ofTicks(83)).matches());
		assertNull(EncounterTimes.ofTicks(0));
		String meta = EncounterStrip.meta(EncounterStrip.summary(MOLE), null);
		assertTrue(meta, meta.contains(",\"times\":[{\"boss\":\"Giant Mole\",\"time\":\"0:49.80\",\"t\":93,\"by\":\"outside\"}]"));
		// (the game's own time wins)
		String game = EncounterStrip.meta(EncounterStrip.summary(MOLE + "{\"t\":94,\"c\":5,\"e\":\"chat\",\"type\":\"GAMEMESSAGE\",\"text\":\"Fight duration: 0:50.40 (new personal best)\"}\n"), null);
		assertTrue(game, game.contains("\"time\":\"0:50.40\"") && !game.contains("outside"));
		// (the player died: no time)
		assertTrue(!EncounterStrip.meta(EncounterStrip.summary(MOLE + "{\"t\":95,\"c\":6,\"e\":\"death\",\"who\":{\"k\":\"me\"}}\n"), null).contains("times"));
		// (a wave's line: never timed by Outside)
		assertTrue(!EncounterStrip.meta(EncounterStrip.summary(MOLE + "{\"t\":1,\"c\":6,\"e\":\"chat\",\"type\":\"GAMEMESSAGE\",\"text\":\"Wave: 2\"}\n"), null).contains("times"));
		// (a kill the game didn't credit, another player's: no time; credited, the same kill keeps it)
		assertTrue(!EncounterStrip.meta(EncounterStrip.summary(MOLE + "{\"t\":96,\"c\":7,\"e\":\"end\",\"reason\":\"killed\",\"credit\":false,\"ticks\":96}\n"), null).contains("times"));
		assertTrue(EncounterStrip.meta(EncounterStrip.summary(MOLE + "{\"t\":96,\"c\":7,\"e\":\"end\",\"reason\":\"killed\",\"ticks\":96}\n"), null).contains("\"by\":\"outside\""));
		// (a visits' run, the Corporeal Beast's last visit: no time; a trip of kills keeps it)
		String visit = MOLE.replace("\"startedMs\"", "\"trip\":\"visitXLPHWD3ux\",\"tripNo\":3,\"startedMs\"");
		assertTrue(!EncounterStrip.meta(EncounterStrip.summary(visit), null).contains("times"));
		String trip = MOLE.replace("\"startedMs\"", "\"trip\":\"PbzrBvRIeWhV\",\"tripNo\":1,\"startedMs\"");
		assertTrue(EncounterStrip.meta(EncounterStrip.summary(trip), null).contains("\"by\":\"outside\""));
	}
}
