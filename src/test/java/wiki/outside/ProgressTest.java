package wiki.outside;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.Collections;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Quests, diaries, combat achievements and the slayer task (11/15/2026), and the music cape's count (12/03/2026): the
 *  shapes docs/protocol.md gives them. */
public class ProgressTest
{
	@Test
	public void karamjaCountsAtTwo()
	{
		// (Karamja's first three: 0 not started, 1 started, 2 its tasks done; Dink's isComplete)
		assertFalse(Progress.diaryDone(VarbitID.ATJUN_EASY_DONE, 1));
		assertTrue(Progress.diaryDone(VarbitID.ATJUN_EASY_DONE, 2));
		assertFalse(Progress.diaryDone(VarbitID.ATJUN_HARD_DONE, 1));
		assertTrue(Progress.diaryDone(VarbitID.KARAMJA_DIARY_ELITE_COMPLETE, 1));
		assertTrue(Progress.diaryDone(VarbitID.VARROCK_DIARY_EASY_COMPLETE, 1));
		assertFalse(Progress.diaryDone(VarbitID.VARROCK_DIARY_EASY_COMPLETE, 0));
	}

	@Test
	public void anArea()
	{
		JsonArray a = Progress.area(Progress.DIARY[5], new int[]{2, 1, 0, 0}, 23, 81);
		assertEquals("[1,0,0,0,23,81]", a.toString());
		assertEquals(12, Progress.AREAS.length);
		assertEquals(12, Progress.DIARY.length);
		assertEquals(12, Progress.AREA_IDS.length);
		assertEquals("Karamja", Progress.AREAS[5]);
	}

	@Test
	public void combat()
	{
		JsonObject c = Progress.combat(1234, new int[]{33, 41, 30, 12, 2, 0}, new int[]{33, 115, 304, 820, 1465, 2005});
		assertEquals(1234, c.get("points").getAsInt());
		assertEquals(6, c.getAsJsonArray("tiers").size());
		assertEquals("[33,33]", c.getAsJsonArray("tiers").get(0).toString());
		assertEquals("[0,2005]", c.getAsJsonArray("tiers").get(5).toString());
	}

	@Test
	public void quests()
	{
		JsonObject q = Progress.quests(201, 216, Arrays.asList("Cook's Assistant", "Dragon Slayer I"), Collections.singletonList("  Desert   Treasure II "), Collections.singletonList("Sins of the Father"));
		assertEquals(201, q.get("points").getAsInt());
		assertEquals(216, q.get("total").getAsInt());
		assertEquals(2, q.getAsJsonArray("done").size());
		assertEquals("Desert Treasure II", q.getAsJsonArray("started").get(0).getAsString());
		assertEquals("Sins of the Father", q.getAsJsonArray("todo").get(0).getAsString());
	}

	@Test
	public void slayer()
	{
		JsonObject s = Progress.slayer("Abyssal demons", 87, 180, "Catacombs of Kourend", 1450, 312);
		assertEquals("Abyssal demons", s.get("task").getAsString());
		assertEquals(87, s.get("left").getAsInt());
		assertEquals(180, s.get("of").getAsInt());
		assertEquals("Catacombs of Kourend", s.get("area").getAsString());
		// (no task: the points and the streak still go)
		JsonObject none = Progress.slayer(null, 0, 0, null, 1450, 312);
		assertTrue(none.get("task").isJsonNull());
		assertTrue(none.get("area").isJsonNull());
		assertEquals(0, none.get("left").getAsInt());
		assertEquals(312, none.get("streak").getAsInt());
		// (a task whose amount given reads under what's left: never "87 of 50")
		assertEquals(87, Progress.slayer("Hellhounds", 87, 50, null, 0, 0).get("of").getAsInt());
	}

	@Test
	public void questsGroupedAsTheGameHasThem()
	{
		// (11/16/2026: free, members and miniquests, and each one's points, from the game's quest table)
		JsonObject q = Progress.quests(3, Arrays.asList(
			new Progress.Q("Cook's Assistant", 2, false, false, 1),
			new Progress.Q("The Corsair Curse", 1, false, false, 2),
			new Progress.Q("Dragon Slayer II", 0, true, false, 5),
			new Progress.Q("Bear Your Soul", 1, true, true, 0)));
		assertEquals(4, q.get("total").getAsInt());
		assertEquals("[\"Cook's Assistant\"]", q.getAsJsonArray("done").toString());
		assertEquals("[\"Dragon Slayer II\"]", q.getAsJsonArray("started").toString());
		assertEquals("[\"The Corsair Curse\",\"Bear Your Soul\"]", q.getAsJsonArray("todo").toString());
		assertEquals("[\"Cook's Assistant\",\"The Corsair Curse\"]", q.getAsJsonArray("free").toString());
		assertEquals("[\"Bear Your Soul\"]", q.getAsJsonArray("mini").toString());
		assertEquals(5, q.getAsJsonObject("qp").get("Dragon Slayer II").getAsInt());
		assertTrue(!q.getAsJsonObject("qp").has("Bear Your Soul"));
	}

	/** A track: hidden, holiday, release type, restricted, unlocked from the start, [index, bit]. */
	private static Progress.Track track(boolean hidden, int holiday, int release, boolean restricted, boolean automatic, int index, int bit)
	{
		return new Progress.Track(hidden, holiday, release, restricted, automatic, index, bit);
	}

	@Test
	public void theMusicCapesCountIsTheTabsWithoutTheHolidayTracks()
	{
		// (12/03/2026, update 9: the music tab's "Unlocked: X / Y" (the game's proc 9290), without holiday types 1 to 3)
		int[] varps = new int[Progress.MUSIC_VARPS.length];
		varps[0] = 0b101;          // (MUSICMULTI_1: bits 0 and 2)
		varps[27] = 1 << 31;       // (MUSICMULTI_28: bit 31)
		assertEquals("[4,7]", Progress.music(Progress.musicCount(Arrays.asList(
			track(false, -1, 1, false, false, 1, 0),    // unlocked
			track(false, -1, 1, false, false, 1, 1),    // not
			track(false, -1, 1, false, false, 28, 31),  // unlocked, in the last varp
			track(false, -1, 1, false, true, 1, 1),     // unlocked from the start
			track(false, -1, 1, false, false, -1, -1),  // no varp: unlocked, as the game has it
			track(false, -1, 1, true, false, 1, 2),     // restricted on this world: needed, never counted unlocked
			track(false, 4, 1, false, false, 1, 3),     // Museum Medley (the birthday's, 4): needed
			track(false, 3, 1, false, false, 1, 0),     // a Christmas track, unlocked: not needed, not counted
			track(false, 1, 1, false, false, 1, 0),     // an Easter one
			track(true, -1, 1, false, false, 1, 0)      // hidden: not listed
		), varps)).toString());
		// (not out yet, release type 0: needed, never unlocked; as the game's Y counts it)
		assertEquals("[0,1]", Progress.music(Progress.musicCount(Collections.singletonList(track(false, -1, 0, false, false, 1, 0)), varps)).toString());
		assertEquals("[0,0]", Progress.music(Progress.musicCount(Collections.emptyList(), varps)).toString());
	}

	@Test
	public void aTrackInAVarpPastThoseKnownSendsNothing()
	{
		// (the game has added a varp: rather nothing than a wrong count; though a holiday or hidden one isn't looked at)
		int[] varps = new int[Progress.MUSIC_VARPS.length];
		assertEquals(null, Progress.musicCount(Collections.singletonList(track(false, -1, 1, false, false, 29, 0)), varps));
		assertEquals("[0,0]", Progress.music(Progress.musicCount(Collections.singletonList(track(true, -1, 1, false, false, 29, 0)), varps)).toString());
		assertEquals(28, Progress.MUSIC_VARPS.length);
		assertEquals(20, Progress.MUSIC_VARPS[0]);
		assertEquals(6014, Progress.MUSIC_VARPS[27]);
	}

	/**
	 * A client answering the music table as RuneLite 1.13.7 did in the local world (12/03/2026): a two-value column a value
	 * at a time (`variable` [24, 4]: tuple 0 [24], tuple 1 [4]), an unset column with a default as that default and one
	 * without as nothing; `pairWhole`, the pair at tuple 0 instead. Rows: {hidden, holiday, automatic, index, bit}.
	 */
	private static net.runelite.api.Client fakeClient(int[][] rows, int[] varps, boolean pairWhole)
	{
		return (net.runelite.api.Client) java.lang.reflect.Proxy.newProxyInstance(ProgressTest.class.getClassLoader(),
			new Class<?>[]{net.runelite.api.Client.class}, (proxy, method, a) ->
			{
				switch (method.getName())
				{
					case "getDBTableRows":
						java.util.List<Integer> ids = new java.util.ArrayList<>();
						for (int i = 0; i < rows.length; i++)
						{
							ids.add(i);
						}
						return ids;
					case "getDBTableField":
						int[] r = rows[(Integer) a[0]];
						int col = (Integer) a[1], tuple = (Integer) a[2];
						if (col == net.runelite.api.gameval.DBTableID.Music.COL_VARIABLE)
						{
							if (r[3] < 0)
							{
								return new Object[]{-1};
							}
							return pairWhole ? new Object[]{r[3], r[4]} : new Object[]{tuple == 0 ? r[3] : r[4]};
						}
						if (col == net.runelite.api.gameval.DBTableID.Music.COL_HIDDEN)
						{
							return new Object[]{r[0]};
						}
						if (col == net.runelite.api.gameval.DBTableID.Music.COL_HOLIDAY)
						{
							return new Object[]{r[1]};
						}
						if (col == net.runelite.api.gameval.DBTableID.Music.COL_AUTOMATIC_UNLOCK)
						{
							return new Object[]{r[2]};
						}
						if (col == net.runelite.api.gameval.DBTableID.Music.COL_RELEASE_TYPE)
						{
							return new Object[]{1};
						}
						return new Object[0];
					case "getVarpValue":
						int id = (Integer) a[0];
						for (int i = 0; i < Progress.MUSIC_VARPS.length; i++)
						{
							if (Progress.MUSIC_VARPS[i] == id)
							{
								return varps[i];
							}
						}
						return 0;
					case "getVarbitValue":
						return 0;
					default:
						throw new UnsupportedOperationException(method.getName());
				}
			});
	}

	@Test
	public void theMusicTableIsReadAsRuneLiteGivesIt()
	{
		// (12/03/2026: read with the pair whole at tuple 0, every track came out unlocked, [846, 846] in the local world
		// against the game's 23 / 866; each value is its own tuple)
		int[][] rows = {
			{0, -1, 0, 24, 4},   // in MUSICMULTI_24, bit 4: unlocked below
			{0, -1, 0, 1, 1},    // not
			{0, -1, 1, 1, 3},    // unlocked from the start
			{0, -1, 0, -1, -1},  // no varp
			{0, 3, 0, 1, 0},     // a Christmas track, unlocked: not counted
			{1, -1, 0, 1, 0},    // hidden
		};
		int[] varps = new int[Progress.MUSIC_VARPS.length];
		varps[23] = 1 << 4;
		varps[0] = 1;
		for (boolean whole : new boolean[]{false, true})
		{
			net.runelite.api.Client c = fakeClient(rows, varps, whole);
			assertEquals("[24,4]", Arrays.toString(Progress.musicVar(c, 0)).replace(" ", ""));
			assertEquals("[-1,-1]", Arrays.toString(Progress.musicVar(c, 3)).replace(" ", ""));
			assertEquals("[3,4]", Progress.readMusic(c).toString());
		}
	}

	@Test
	public void aQuestOfSubquestsHasTheirPoints()
	{
		assertEquals(2, Progress.ownOrParts(2, 10));
		assertEquals(10, Progress.ownOrParts(0, 10));
		assertEquals(0, Progress.ownOrParts(0, null));
	}
}
