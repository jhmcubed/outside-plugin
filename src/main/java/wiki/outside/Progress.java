package wiki.outside;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;

/**
 * Quests, achievement diaries, combat achievements and the slayer task (11/15/2026, Jace: "add quests, achievement
 * diaries, combat achievements and slayer tasks to the plugin"), read as the plugins that already read them do:
 * - quests: RuneLite's own Quest list and each one's state (the quest list plugin's way), and the quest points varp;
 * - diaries: each tier's completion varbit, Karamja's first three counting at 2 (0 not started, 1 started, 2 its tasks
 *   done) and the rest at 1, and each area's tasks done and in all from the game's own summary scripts, as Dink reads
 *   them (github.com/pajlads/DinkPlugin, DiaryNotifier and AchievementDiary: "Credits" in the README);
 * - combat achievements: the points varbit, each tier's tasks done and the points that tier needs;
 * - the slayer task: as RuneLite's own slayer plugin reads it, the creature's name from the game's slayer task table
 *   (a boss task's through the boss table), the area a master named from the area table, the amount given with the
 *   game's later changes to it, the points and the streak;
 * - music (12/03/2026, update 9): the tracks unlocked and those the music cape needs, as the game's music tab counts
 *   them from its music table and unlock varps, without the holiday tracks (musicCount).
 * What reads the client runs on the client thread. The shapes are docs/protocol.md's ("quests", "diaries", "combat",
 * "slayer", "music").
 */
final class Progress
{
	static final String[] AREAS = {"Ardougne", "Desert", "Falador", "Fremennik", "Kandarin", "Karamja", "Kourend & Kebos",
		"Lumbridge & Draynor", "Morytania", "Varrock", "Western Provinces", "Wilderness"};
	/** each area's id for the game's diary summary scripts, as Dink has them */
	static final int[] AREA_IDS = {1, 5, 2, 3, 4, 0, 11, 6, 7, 8, 10, 9};
	static final int[][] DIARY = {
		{VarbitID.ARDOUGNE_DIARY_EASY_COMPLETE, VarbitID.ARDOUGNE_DIARY_MEDIUM_COMPLETE, VarbitID.ARDOUGNE_DIARY_HARD_COMPLETE, VarbitID.ARDOUGNE_DIARY_ELITE_COMPLETE},
		{VarbitID.DESERT_DIARY_EASY_COMPLETE, VarbitID.DESERT_DIARY_MEDIUM_COMPLETE, VarbitID.DESERT_DIARY_HARD_COMPLETE, VarbitID.DESERT_DIARY_ELITE_COMPLETE},
		{VarbitID.FALADOR_DIARY_EASY_COMPLETE, VarbitID.FALADOR_DIARY_MEDIUM_COMPLETE, VarbitID.FALADOR_DIARY_HARD_COMPLETE, VarbitID.FALADOR_DIARY_ELITE_COMPLETE},
		{VarbitID.FREMENNIK_DIARY_EASY_COMPLETE, VarbitID.FREMENNIK_DIARY_MEDIUM_COMPLETE, VarbitID.FREMENNIK_DIARY_HARD_COMPLETE, VarbitID.FREMENNIK_DIARY_ELITE_COMPLETE},
		{VarbitID.KANDARIN_DIARY_EASY_COMPLETE, VarbitID.KANDARIN_DIARY_MEDIUM_COMPLETE, VarbitID.KANDARIN_DIARY_HARD_COMPLETE, VarbitID.KANDARIN_DIARY_ELITE_COMPLETE},
		{VarbitID.ATJUN_EASY_DONE, VarbitID.ATJUN_MED_DONE, VarbitID.ATJUN_HARD_DONE, VarbitID.KARAMJA_DIARY_ELITE_COMPLETE},
		{VarbitID.KOUREND_DIARY_EASY_COMPLETE, VarbitID.KOUREND_DIARY_MEDIUM_COMPLETE, VarbitID.KOUREND_DIARY_HARD_COMPLETE, VarbitID.KOUREND_DIARY_ELITE_COMPLETE},
		{VarbitID.LUMBRIDGE_DIARY_EASY_COMPLETE, VarbitID.LUMBRIDGE_DIARY_MEDIUM_COMPLETE, VarbitID.LUMBRIDGE_DIARY_HARD_COMPLETE, VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE},
		{VarbitID.MORYTANIA_DIARY_EASY_COMPLETE, VarbitID.MORYTANIA_DIARY_MEDIUM_COMPLETE, VarbitID.MORYTANIA_DIARY_HARD_COMPLETE, VarbitID.MORYTANIA_DIARY_ELITE_COMPLETE},
		{VarbitID.VARROCK_DIARY_EASY_COMPLETE, VarbitID.VARROCK_DIARY_MEDIUM_COMPLETE, VarbitID.VARROCK_DIARY_HARD_COMPLETE, VarbitID.VARROCK_DIARY_ELITE_COMPLETE},
		{VarbitID.WESTERN_DIARY_EASY_COMPLETE, VarbitID.WESTERN_DIARY_MEDIUM_COMPLETE, VarbitID.WESTERN_DIARY_HARD_COMPLETE, VarbitID.WESTERN_DIARY_ELITE_COMPLETE},
		{VarbitID.WILDERNESS_DIARY_EASY_COMPLETE, VarbitID.WILDERNESS_DIARY_MEDIUM_COMPLETE, VarbitID.WILDERNESS_DIARY_HARD_COMPLETE, VarbitID.WILDERNESS_DIARY_ELITE_COMPLETE},
	};
	/** the game's diary summary scripts: an area's tasks done, and in all (Dink's COMPLETED_AREA_TASKS_SCRIPT_ID, TOTAL_) */
	static final int AREA_DONE_SCRIPT = 4072, AREA_TOTAL_SCRIPT = 4073;

	static final String[] CA_TIERS = {"easy", "medium", "hard", "elite", "master", "grandmaster"};
	static final int[] CA_DONE = {VarbitID.CA_TOTAL_TASKS_COMPLETED_EASY, VarbitID.CA_TOTAL_TASKS_COMPLETED_MEDIUM, VarbitID.CA_TOTAL_TASKS_COMPLETED_HARD,
		VarbitID.CA_TOTAL_TASKS_COMPLETED_ELITE, VarbitID.CA_TOTAL_TASKS_COMPLETED_MASTER, VarbitID.CA_TOTAL_TASKS_COMPLETED_GRANDMASTER};
	static final int[] CA_NEEDS = {VarbitID.CA_THRESHOLD_EASY, VarbitID.CA_THRESHOLD_MEDIUM, VarbitID.CA_THRESHOLD_HARD,
		VarbitID.CA_THRESHOLD_ELITE, VarbitID.CA_THRESHOLD_MASTER, VarbitID.CA_THRESHOLD_GRANDMASTER};

	/** RuneLite's slayer plugin's tables and columns: the task table (its name), the boss table, the area table */
	static final int TASK_TABLE = 113, BOSS_TABLE = 116, AREA_TABLE = 115, BOSS_TASK = 98;
	static final int NAME_MAX = 80;

	private Progress()
	{
	}

	/** A tier done, from its varbit's value: Karamja's easy, medium and hard at 2, the rest at 1 (Dink's isComplete). */
	static boolean diaryDone(int varbit, int value)
	{
		if (varbit == VarbitID.ATJUN_EASY_DONE || varbit == VarbitID.ATJUN_MED_DONE || varbit == VarbitID.ATJUN_HARD_DONE)
		{
			return value > 1;
		}
		return value > 0;
	}

	/** One area: its four tiers (1 done, 0 not), then its tasks done and in all. */
	static JsonArray area(int[] varbits, int[] values, int done, int total)
	{
		JsonArray a = new JsonArray();
		for (int i = 0; i < 4; i++)
		{
			a.add(diaryDone(varbits[i], values[i]) ? 1 : 0);
		}
		a.add(Math.max(0, done));
		a.add(Math.max(0, total));
		return a;
	}

	/** Combat achievements: the points, then each tier's [tasks done, points it needs]. */
	static JsonObject combat(int points, int[] done, int[] needs)
	{
		JsonObject o = new JsonObject();
		o.addProperty("points", Math.max(0, points));
		JsonArray tiers = new JsonArray();
		for (int i = 0; i < CA_TIERS.length; i++)
		{
			JsonArray t = new JsonArray();
			t.add(Math.max(0, done[i]));
			t.add(Math.max(0, needs[i]));
			tiers.add(t);
		}
		o.add("tiers", tiers);
		return o;
	}

	/** Quests: the points, how many there are, and the names of those done, those started and the rest (the game's
	 *  quest list, green, yellow and red). */
	static JsonObject quests(int points, int total, List<String> done, List<String> started, List<String> todo)
	{
		JsonObject o = new JsonObject();
		o.addProperty("points", Math.max(0, points));
		o.addProperty("total", Math.max(0, total));
		o.add("done", names(done));
		o.add("started", names(started));
		o.add("todo", names(todo));
		return o;
	}

	/** One quest as the game's quest table has it (11/16/2026): its name, done (2), started (0) or not (1), free or members,
	 *  a miniquest or not, and its quest points. */
	static final class Q
	{
		final String name;
		final int state;
		final boolean members;
		final boolean mini;
		final int points;

		Q(String name, int state, boolean members, boolean mini, int points)
		{
			this.name = name;
			this.state = state;
			this.members = members;
			this.mini = mini;
			this.points = points;
		}
	}

	/**
	 * The quests as the game's own list groups them (11/16/2026, Jace: "it's nice being able to see which are free quests,
	 * which are members' quests, and which are mini-quests"): the names done, started and not, as before, and with them
	 * "free" (the free quests' names), "mini" (the miniquests') and "qp" (each quest's points, those with any), from which
	 * the page groups the list as the game does and writes the points in all. In the order given (the game's sort names).
	 */
	static JsonObject quests(int points, List<Q> list)
	{
		List<String> done = new java.util.ArrayList<>(), started = new java.util.ArrayList<>(), todo = new java.util.ArrayList<>();
		List<String> free = new java.util.ArrayList<>(), mini = new java.util.ArrayList<>();
		JsonObject qp = new JsonObject();
		for (Q q : list)
		{
			(q.state == 2 ? done : q.state == 1 ? todo : started).add(q.name);
			if (q.mini)
			{
				mini.add(q.name);
			}
			else if (!q.members)
			{
				free.add(q.name);
			}
			if (q.points > 0)
			{
				qp.addProperty(clip(q.name), q.points);
			}
		}
		JsonObject o = quests(points, list.size(), done, started, todo);
		o.add("free", names(free));
		o.add("mini", names(mini));
		o.add("qp", qp);
		return o;
	}

	/** The slayer task: null task when there's none (the points and streak still go). */
	static JsonObject slayer(String task, int left, int of, String area, int points, int streak)
	{
		JsonObject o = new JsonObject();
		boolean on = task != null && !task.isEmpty() && left > 0;
		o.add("task", on ? new com.google.gson.JsonPrimitive(clip(task)) : JsonNull.INSTANCE);
		o.addProperty("left", on ? left : 0);
		o.addProperty("of", on ? Math.max(left, of) : 0);
		o.add("area", on && area != null && !area.isEmpty() ? new com.google.gson.JsonPrimitive(clip(area)) : JsonNull.INSTANCE);
		o.addProperty("points", Math.max(0, points));
		o.addProperty("streak", Math.max(0, streak));
		return o;
	}

	/** The quests done in `now` and not in `before` (none when there's no before: the first read of a session). */
	static List<String> newlyDone(JsonObject before, JsonObject now)
	{
		List<String> out = new java.util.ArrayList<>();
		if (before == null || now == null)
		{
			return out;
		}
		java.util.Set<String> had = new java.util.HashSet<>();
		before.getAsJsonArray("done").forEach(e -> had.add(e.getAsString()));
		now.getAsJsonArray("done").forEach(e ->
		{
			if (!had.contains(e.getAsString()))
			{
				out.add(e.getAsString());
			}
		});
		return out;
	}

	/** A quest's points: its own, or (with none) its subquests' added up. */
	static int ownOrParts(int own, Integer parts)
	{
		return own > 0 ? own : parts == null ? 0 : Math.max(0, parts);
	}

	/** The varps a music track's unlock is a bit of: the music table's [index, bit] is bit `bit` of the index'th, 1 to 28
	 *  (the game's proc 7305, ^music_varpcount 28). */
	static final int[] MUSIC_VARPS = {VarPlayerID.MUSICMULTI_1, VarPlayerID.MUSICMULTI_2, VarPlayerID.MUSICMULTI_3, VarPlayerID.MUSICMULTI_4,
		VarPlayerID.MUSICMULTI_5, VarPlayerID.MUSICMULTI_6, VarPlayerID.MUSICMULTI_7, VarPlayerID.MUSICMULTI_8, VarPlayerID.MUSICMULTI_9,
		VarPlayerID.MUSICMULTI_10, VarPlayerID.MUSICMULTI_11, VarPlayerID.MUSICMULTI_12, VarPlayerID.MUSICMULTI_13, VarPlayerID.MUSICMULTI_14,
		VarPlayerID.MUSICMULTI_15, VarPlayerID.MUSICMULTI_16, VarPlayerID.MUSICMULTI_17, VarPlayerID.MUSICMULTI_18, VarPlayerID.MUSICMULTI_19,
		VarPlayerID.MUSICMULTI_20, VarPlayerID.MUSICMULTI_21, VarPlayerID.MUSICMULTI_22, VarPlayerID.MUSICMULTI_23, VarPlayerID.MUSICMULTI_24,
		VarPlayerID.MUSICMULTI_25, VarPlayerID.MUSICMULTI_26, VarPlayerID.MUSICMULTI_27, VarPlayerID.MUSICMULTI_28};
	/** the music table's holiday types the cape doesn't need, 1 to 3 (Easter, Halloween, Christmas: the 20 tracks the wiki's
	 *  Music cape page lists, only its trim needs them). 4, the birthday's, is Museum Medley alone, which the Old School
	 *  Museum unlocks any time: the wiki doesn't leave it out, so it counts. */
	static final int HOLIDAY_FIRST = 1, HOLIDAY_LAST = 3;
	/** the music table's restricted content that's Sailing (the game's proc 8951: 1, restricted while the server's
	 *  CONTENT_RESTRICT_SAILING_SERVERSIDE is 1 or more; any other, never) */
	static final int RESTRICT_SAILING = 1;

	/** A music track as the game's music table (DBTableID.Music) has it, what the count reads. */
	static final class Track
	{
		final boolean hidden;
		final int holiday;
		final int release;
		final boolean restricted;
		final boolean automatic;
		final int index;
		final int bit;

		Track(boolean hidden, int holiday, int release, boolean restricted, boolean automatic, int index, int bit)
		{
			this.hidden = hidden;
			this.holiday = holiday;
			this.release = release;
			this.restricted = restricted;
			this.automatic = automatic;
			this.index = index;
			this.bit = bit;
		}
	}

	/**
	 * The music cape's count (12/03/2026, update 9, for the page's music badge): [tracks unlocked, tracks the cape needs].
	 * As the game's music tab counts its "Unlocked: X / Y" (its proc 9290): Y the tracks it lists (those not hidden), X
	 * those of them unlocked that are out (release type 1) and not restricted on this world, at most Y; both here without
	 * the holiday tracks, which the cape doesn't need ("obtainable by players who have unlocked all non-holiday music
	 * tracks", the wiki's Music cape page). Null when a track's unlock is in a varp past the 28 known: the game has added
	 * more, and nothing goes rather than a wrong count.
	 */
	static int[] musicCount(List<Track> tracks, int[] varps)
	{
		int unlocked = 0, needed = 0;
		for (Track t : tracks)
		{
			if (t.hidden || t.holiday >= HOLIDAY_FIRST && t.holiday <= HOLIDAY_LAST)
			{
				continue;
			}
			needed++;
			if (t.release != 1 || t.restricted)
			{
				continue;
			}
			Boolean u = unlocked(t, varps);
			if (u == null)
			{
				return null;
			}
			if (u)
			{
				unlocked++;
			}
		}
		return new int[]{Math.min(unlocked, needed), needed};
	}

	/** One track unlocked, as the game's music_isunlocked (proc 252) has it: one unlocked from the start is; one whose
	 *  varp is past those known, null; one with no varp (an index under 1 or a bit under 0) is; else its bit. */
	static Boolean unlocked(Track t, int[] varps)
	{
		if (t.automatic)
		{
			return true;
		}
		if (t.index > varps.length)
		{
			return null;
		}
		if (t.index < 1 || t.bit < 0)
		{
			return true;
		}
		return t.bit < 32 && (varps[t.index - 1] >>> t.bit & 1) == 1;
	}

	static JsonArray music(int[] count)
	{
		JsonArray a = new JsonArray();
		a.add(count[0]);
		a.add(count[1]);
		return a;
	}

	/** A field's first value, or null when the row has none. */
	private static Object field(Client c, int row, int column)
	{
		Object[] v = c.getDBTableField(row, column, 0);
		return v == null || v.length == 0 ? null : v[0];
	}

	private static int intOf(Object v, int otherwise)
	{
		return v instanceof Number ? ((Number) v).intValue() : otherwise;
	}

	private static boolean boolOf(Object v, boolean otherwise)
	{
		return v instanceof Boolean ? (Boolean) v : v instanceof Number ? ((Number) v).intValue() != 0 : otherwise;
	}

	private static JsonArray names(List<String> list)
	{
		JsonArray a = new JsonArray();
		for (String s : list)
		{
			a.add(clip(s));
		}
		return a;
	}

	private static String clip(String s)
	{
		String one = s.replaceAll("\\s+", " ").trim();
		return one.length() > NAME_MAX ? one.substring(0, NAME_MAX) : one;
	}

	// ---- read from the client (the client thread only) ----

	/** Everything the quest and diary reads depend on, cheaply: when it changes, they're read again. */
	static long signature(Client c)
	{
		long h = c.getVarpValue(VarPlayerID.QP);
		for (int[] tiers : DIARY)
		{
			for (int v : tiers)
			{
				h = h * 31 + c.getVarbitValue(v);
			}
		}
		return h;
	}

	/** The game's quest status script, as RuneLite's Quest.getState runs it: 2 done, 1 not started, else started. */
	static final int QUEST_STATUS = 4029;

	/**
	 * The quests from the game's own quest table (DBTableID.Quest), as its quest list shows them: every row but those it
	 * hides (its release type 0, not out yet) and the subquests (a parent quest: Recipe for Disaster's parts), each one's
	 * state by the game's status script; free or members, quest or miniquest (its type 1, the game's quest_is_miniquest)
	 * and quest points from the row. New quests come with the game, before RuneLite's Quest list has them. Sorted by the
	 * game's sort names ("Corsair Curse, The"). If the table can't be read, RuneLite's Quest list, ungrouped.
	 */
	static JsonObject readQuests(Client c)
	{
		try
		{
			List<Integer> rows = c.getDBTableRows(DBTableID.Quest.ID);
			if (rows != null && !rows.isEmpty())
			{
				List<Object[]> sorted = new java.util.ArrayList<>();
				// (a quest made of subquests has no points of its own: they're its subquests', which the list hides, so
				// they're added up for it; 11/16/2026, Jace's page said 342/339 for the game's 342/349: Recipe for Disaster's 10)
				java.util.Map<Integer, Integer> fromParts = new java.util.HashMap<>();
				for (int row : rows)
				{
					Object parent = field(c, row, DBTableID.Quest.COL_PARENT_QUEST);
					if (parent instanceof Number && !Integer.valueOf(0).equals(intOf(field(c, row, DBTableID.Quest.COL_RELEASE_TYPE), -1)))
					{
						fromParts.merge(((Number) parent).intValue(), Math.max(0, intOf(field(c, row, DBTableID.Quest.COL_QUESTPOINTS_OVERRIDE), 0)), Integer::sum);
					}
				}
				for (int row : rows)
				{
					if (Integer.valueOf(0).equals(intOf(field(c, row, DBTableID.Quest.COL_RELEASE_TYPE), -1)) || field(c, row, DBTableID.Quest.COL_PARENT_QUEST) != null)
					{
						continue;
					}
					Object name = field(c, row, DBTableID.Quest.COL_DISPLAYNAME), sort = field(c, row, DBTableID.Quest.COL_SORTNAME);
					if (!(name instanceof String) || ((String) name).isEmpty())
					{
						continue;
					}
					c.runScript(QUEST_STATUS, row);
					int st = c.getIntStack()[0];
					Q q = new Q((String) name, st == 2 ? 2 : st == 1 ? 1 : 0, boolOf(field(c, row, DBTableID.Quest.COL_MEMBERS), true),
						intOf(field(c, row, DBTableID.Quest.COL_TYPE), 0) == 1, ownOrParts(intOf(field(c, row, DBTableID.Quest.COL_QUESTPOINTS_OVERRIDE), 0), fromParts.get(row)));
					sorted.add(new Object[]{sort instanceof String ? sort : name, q});
				}
				sorted.sort((a, b) -> ((String) a[0]).compareToIgnoreCase((String) b[0]));
				List<Q> list = new java.util.ArrayList<>();
				for (Object[] e : sorted)
				{
					list.add((Q) e[1]);
				}
				if (!list.isEmpty())
				{
					return quests(c.getVarpValue(VarPlayerID.QP), list);
				}
			}
		}
		catch (RuntimeException e)
		{
			// (the table not as expected: RuneLite's own list below)
		}
		List<String> done = new java.util.ArrayList<>(), started = new java.util.ArrayList<>(), todo = new java.util.ArrayList<>();
		Quest[] all = Quest.values();
		for (Quest q : all)
		{
			QuestState s = q.getState(c);
			if (s == QuestState.FINISHED)
			{
				done.add(q.getName());
			}
			else if (s == QuestState.IN_PROGRESS)
			{
				started.add(q.getName());
			}
			else
			{
				todo.add(q.getName());
			}
		}
		return quests(c.getVarpValue(VarPlayerID.QP), all.length, done, started, todo);
	}

	static JsonObject readDiaries(Client c)
	{
		JsonObject o = new JsonObject();
		for (int i = 0; i < AREAS.length; i++)
		{
			int[] values = new int[4];
			for (int t = 0; t < 4; t++)
			{
				values[t] = c.getVarbitValue(DIARY[i][t]);
			}
			c.runScript(AREA_DONE_SCRIPT, AREA_IDS[i]);
			int done = c.getIntStack()[0];
			c.runScript(AREA_TOTAL_SCRIPT, AREA_IDS[i]);
			int total = c.getIntStack()[0];
			o.add(AREAS[i], area(DIARY[i], values, done, total));
		}
		return o;
	}

	static JsonObject readCombat(Client c)
	{
		int[] done = new int[CA_TIERS.length], needs = new int[CA_TIERS.length];
		for (int i = 0; i < CA_TIERS.length; i++)
		{
			done[i] = c.getVarbitValue(CA_DONE[i]);
			needs[i] = c.getVarbitValue(CA_NEEDS[i]);
		}
		return combat(c.getVarbitValue(VarbitID.CA_POINTS), done, needs);
	}

	/** What the music count depends on, cheaply: the unlock varps and the Sailing restriction. Counted again when it changes. */
	static long musicKey(Client c)
	{
		long h = c.getVarbitValue(VarbitID.CONTENT_RESTRICT_SAILING_SERVERSIDE);
		for (int v : MUSIC_VARPS)
		{
			h = h * 31 + c.getVarpValue(v);
		}
		return h;
	}

	/** The music cape's count (musicCount) from the game's music table and the unlock varps; null when the table can't be
	 *  read as expected. */
	static JsonArray readMusic(Client c)
	{
		try
		{
			List<Integer> rows = c.getDBTableRows(DBTableID.Music.ID);
			if (rows == null || rows.isEmpty())
			{
				return null;
			}
			boolean sailingOff = c.getVarbitValue(VarbitID.CONTENT_RESTRICT_SAILING_SERVERSIDE) >= 1;
			List<Track> tracks = new java.util.ArrayList<>();
			for (int row : rows)
			{
				// (unset columns as the table's defaults: not hidden, no holiday, release type 1, not unlocked from the start,
				// no varp [-1, -1])
				int[] varbit = musicVar(c, row);
				int index = varbit[0], bit = varbit[1];
				tracks.add(new Track(boolOf(field(c, row, DBTableID.Music.COL_HIDDEN), false), intOf(field(c, row, DBTableID.Music.COL_HOLIDAY), -1),
					intOf(field(c, row, DBTableID.Music.COL_RELEASE_TYPE), 1), sailingOff && sailing(c, row),
					boolOf(field(c, row, DBTableID.Music.COL_AUTOMATIC_UNLOCK), false), index, bit));
			}
			int[] varps = new int[MUSIC_VARPS.length];
			for (int i = 0; i < varps.length; i++)
			{
				varps[i] = c.getVarpValue(MUSIC_VARPS[i]);
			}
			int[] count = musicCount(tracks, varps);
			return count == null ? null : music(count);
		}
		catch (RuntimeException e)
		{
			return null;
		}
	}

	/** A track's [index, bit] (its `variable`), [-1, -1] with none. RuneLite gives a two-value column a value at a time
	 *  (12/03/2026, the local world: getDBTableField(row, variable, 0) [24], (…, 1) [4], for the cache's [24, 4]); the pair
	 *  whole at 0 is taken too. */
	static int[] musicVar(Client c, int row)
	{
		Object[] v = c.getDBTableField(row, DBTableID.Music.COL_VARIABLE, 0);
		if (v != null && v.length > 1)
		{
			return new int[]{intOf(v[0], -1), intOf(v[1], -1)};
		}
		int index = v == null || v.length == 0 ? -1 : intOf(v[0], -1);
		if (index < 0)
		{
			return new int[]{-1, -1};
		}
		Object[] b;
		try
		{
			b = c.getDBTableField(row, DBTableID.Music.COL_VARIABLE, 1);
		}
		catch (RuntimeException e)
		{
			b = null;
		}
		return new int[]{index, b == null || b.length == 0 ? -1 : intOf(b[0], -1)};
	}

	/** A track restricted to Sailing (any of its restricted content RESTRICT_SAILING, as the game's proc 8943 reads them). */
	private static boolean sailing(Client c, int row)
	{
		for (int i = 0; i < 8; i++)
		{
			Object[] v;
			try
			{
				v = c.getDBTableField(row, DBTableID.Music.COL_RESTRICTED_CONTENT, i);
			}
			catch (RuntimeException e)
			{
				break;   // (past the row's last)
			}
			if (v == null || v.length == 0)
			{
				break;
			}
			if (intOf(v[0], 0) == RESTRICT_SAILING)
			{
				return true;
			}
		}
		return false;
	}

	/** What the slayer reads depend on, as a key: the names are looked up again only when it changes. */
	static String slayerKey(Client c)
	{
		return c.getVarpValue(VarPlayerID.SLAYER_COUNT) + ":" + c.getVarpValue(VarPlayerID.SLAYER_TARGET) + ":" + c.getVarpValue(VarPlayerID.SLAYER_AREA)
			+ ":" + c.getVarbitValue(VarbitID.SLAYER_TARGET_BOSSID) + ":" + c.getVarpValue(4258) + ":" + c.getVarbitValue(15776) + ":" + c.getVarbitValue(15777)
			+ ":" + c.getVarbitValue(15778) + ":" + c.getVarbitValue(VarbitID.SLAYER_POINTS) + ":" + c.getVarbitValue(VarbitID.SLAYER_TASKS_COMPLETED);
	}

	/** RuneLite's slayer plugin's updateTask, read the same way. */
	static JsonObject readSlayer(Client c)
	{
		int left = c.getVarpValue(VarPlayerID.SLAYER_COUNT);
		int points = c.getVarbitValue(VarbitID.SLAYER_POINTS), streak = c.getVarbitValue(VarbitID.SLAYER_TASKS_COMPLETED);
		if (left <= 0)
		{
			return slayer(null, 0, 0, null, points, streak);
		}
		int target = c.getVarpValue(VarPlayerID.SLAYER_TARGET);
		int row;
		if (target == BOSS_TASK)
		{
			List<Integer> boss = c.getDBRowsByValue(BOSS_TABLE, 1, 0, c.getVarbitValue(VarbitID.SLAYER_TARGET_BOSSID));
			if (boss.isEmpty())
			{
				return slayer(null, 0, 0, null, points, streak);
			}
			row = (Integer) c.getDBTableField(boss.get(0), 4, 0)[0];
		}
		else
		{
			List<Integer> rows = c.getDBRowsByValue(TASK_TABLE, 0, 0, target);
			if (rows.isEmpty())
			{
				return slayer(null, 0, 0, null, points, streak);
			}
			row = rows.get(0);
		}
		String name = (String) c.getDBTableField(row, 10, 0)[0];
		String area = null;
		int areaId = c.getVarpValue(VarPlayerID.SLAYER_AREA);
		if (areaId > 0)
		{
			List<Integer> a = c.getDBRowsByValue(AREA_TABLE, 0, 0, areaId);
			if (!a.isEmpty())
			{
				area = (String) c.getDBTableField(a.get(0), 3, 0)[0];
			}
		}
		// (the amount given, with the game's later changes to it: the slayer plugin's initialAmount)
		int of = c.getVarpValue(4258);
		if (c.getVarbitValue(15776) == 2)
		{
			int by = c.getVarbitValue(15777);
			of += c.getVarbitValue(15778) == 1 ? -by : by;
		}
		return slayer(name, left, of, area, points, streak);
	}
}
