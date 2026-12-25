package wiki.outside;

import com.google.gson.JsonObject;
import java.util.*;

/**
 * What they're doing, as RuneLite's own Discord plugin shows it (11/16/2026, the Plugin Hub's answer: "matching Discord
 * activity should be okay"; ghillie's claude/outstation.md, "What RuneLite's Discord plugin shares";
 * docs/protocol.md, "The snapshot"), never more:
 * <ul>
 * <li>the skill being trained: the player's own experience going up (the first reading of each skill after a login only
 * remembered), shown till 5 minutes pass with no more of it, Slayer and Fishing above the rest; any skill but
 * Hitpoints, which Discord's never names;</li>
 * <li>the area by Discord's own name and group (AREAS: its DiscordGameEventType's areas and regions, in the resources'
 * areas.txt, written by plugin/discord_areas.py), read at each scene load from the region the player stands in, an instance's as its template
 * lies; Nightmare Zone's region on the ground floor (the King Black Dragon's lair) as no area, as Discord has it;</li>
 * <li>a new scene clears the skill, as Discord's area event does.</li>
 * </ul>
 * Less than Discord: no time or version; on a PvP or Deadman world, in the Wilderness or a PvP area, neither (both null,
 * "in game", as an area off the list), cleared at once. Sent only as it changes, at most once a minute (the latest when
 * the minute's up). With an area, one fixed point of it for the globe (at): the region of it nearest its regions'
 * middle (underground as the place above it, as following counts it), or off the map its entrance (ENTRANCES,
 * following's own), or none. The point is a function of the name, so it never says more than the name does.
 * Kept apart from RuneLite so it can be tested.
 */
final class Presence
{
	static final String BOSS = "boss", CITY = "city", DUNGEON = "dungeon", MINIGAME = "minigame", RAID = "raid",
		REGION = "region";
	/** a skill shows this long after its last experience drop (Discord's "Activity timeout": 5 minutes by default) */
	static final long SKILL_MS = 5 * 60_000L;
	/** a change goes at most this often (the latest when it's up); clearing somewhere dangerous goes at once */
	static final long EVERY_MS = 60_000L;
	/** Nightmare Zone's region, which the King Black Dragon's lair shares on the ground floor */
	static final int NMZ = 9033;
	/** the skills Discord names (all but Hitpoints and the total) */
	static final Set<String> SKILLS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList("Attack", "Defence",
		"Strength", "Ranged", "Prayer", "Magic", "Cooking", "Woodcutting", "Fletching", "Fishing", "Firemaking", "Crafting",
		"Smithing", "Mining", "Herblore", "Agility", "Thieving", "Slayer", "Farming", "Runecraft", "Hunter", "Construction",
		"Sailing")));

	/** An area as Discord names it: its name, its group, its regions, and the globe's point for it (or null). */
	static final class Area
	{
		final String name, kind;
		final int[] regions;
		int[] at;

		Area(String name, String kind, int[] regions)
		{
			this.name = name;
			this.kind = kind;
			this.regions = regions;
		}
	}

	/** RuneLite's DiscordGameEventType's areas (runelite/runelite master, read 11/16/2026; BSD 2-Clause, Copyright (c)
	 *  2018, Tomas Slusny: README.md, "Credits"): areas.txt, written by plugin/discord_areas.py, never by hand. */
	static final Area[] AREAS = Table.rows("areas.txt")
		.map(r -> new Area(r[0], r[1], Table.ints(r[2]))).toArray(Area[]::new);

	/** Off the map, where its entrance is (following's own list, Follow.ENTRANCES, by the area's name). */
	static final Map<String, int[]> ENTRANCES;
	/** the main map's bounds, underground's offset, and Sailing's southern islands' caves (Follow's, the same) */
	static final int X0 = 960, X1 = 4096, Y0 = 2048, Y1 = 4224, UNDER = 6400, UNDER_Y0 = 2496;
	static final Set<Integer> SEA_CAVES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(8840, 10374, 10375,
		10634, 10890, 12426, 12682, 12938, 13194)));
	/** Prifddinas's tiles and where the world map draws them (Follow's PX0... PDY) */
	static final int PX0 = 3136, PX1 = 3392, PY0 = 5952, PY1 = 6208, PDX = 1024, PDY = 2752;
	static final int[] ZANARIS = {2368, 4416};
	static final Map<Integer, Area> BY_REGION;

	static
	{
		Map<String, int[]> e = new HashMap<>();
		for (String n : new String[]{"The Inferno", "Tzhaar Fight Caves", "Tzhaar Fight Pits", "Mor Ul Rek"})
		{
			e.put(n, new int[]{2880, 3136});   // (TzHaar's way in, inside the Karamja volcano)
		}
		e.put("Chambers of Xeric", new int[]{1216, 3520});   // (Mount Quidamortem)
		e.put("Theatre of Blood", new int[]{3648, 3264});   // (Ver Sinhaza)
		e.put("Tombs of Amascut", new int[]{3392, 2752});   // (the Jaltevas pyramid, in the Necropolis)
		e.put("Osmumten's Burial Chamber", new int[]{3392, 2752});
		e.put("Grotesque Guardians", new int[]{3392, 3520});   // (the Slayer Tower's roof)
		for (String n : new String[]{"The Gauntlet", "Corrupted Gauntlet", "Zalcano"})
		{
			e.put(n, new int[]{2240, 3328});   // (Prifddinas's middle, where the world map draws it)
		}
		e.put("Giant Mole", new int[]{3008, 3392});   // (Falador Park)
		// (11/16/2026, Jace: a friend at the Guardians of the Rift stood in the Murkshore Sea, as a boat: the place above
		// its region is no way in. These three were the ones whose place above was far from their way in)
		e.put("Guardians of the Rift", new int[]{3104, 3168});   // (the Wizards' Tower, whose basement holds the portal)
		e.put("Kalphite Queen", new int[]{3232, 3104});   // (the Kalphite Lair's way in, in the desert)
		e.put("Temple Trekking", new int[]{3424, 3488});   // (Paterdomus, where the treks start)
		for (String n : new String[]{"General Graardor", "Kree'arra", "Commander Zilyana", "K'ril Tsutsaroth", "Nex"})
		{
			e.put(n, new int[]{2880, 3776});   // (the God Wars Dungeon's way in, in Trollheim)
		}
		ENTRANCES = Collections.unmodifiableMap(e);
		Map<Integer, Area> by = new HashMap<>();
		for (Area area : AREAS)
		{
			area.at = place(area);
			for (int r : area.regions)
			{
				by.put(r, area);
			}
		}
		BY_REGION = Collections.unmodifiableMap(by);
	}

	/** The area's point for the globe: the region of it on the map nearest the middle of those on the map (each
	 *  region's middle, underground as the place above it, Prifddinas where the world map draws it), Zanaris as its one
	 *  place, or off the map its entrance; null for none. */
	static int[] place(Area area)
	{
		if (area.name.equals("Zanaris"))
		{
			return ZANARIS.clone();
		}
		int n = 0;
		long sx = 0, sy = 0;
		int[][] on = new int[area.regions.length][];
		for (int i = 0; i < area.regions.length; i++)
		{
			int r = area.regions[i];
			on[i] = onMap((r >> 8) * 64 + 32, (r & 255) * 64 + 32, r);
			if (on[i] != null)
			{
				n++;
				sx += on[i][0];
				sy += on[i][1];
			}
		}
		// (a known way in first, since 11/16/2026: the place above an underground region can be nowhere near it)
		int[] at = ENTRANCES.get(area.name);
		if (at != null)
		{
			return at.clone();
		}
		if (n == 0)
		{
			return null;
		}
		double mx = (double) sx / n, my = (double) sy / n, best = Double.MAX_VALUE;
		int[] pick = null;
		for (int[] p : on)
		{
			if (p != null)
			{
				double d = (p[0] - mx) * (p[0] - mx) + (p[1] - my) * (p[1] - my);
				if (d < best)
				{
					best = d;
					pick = p;
				}
			}
		}
		return pick;
	}

	/** A region's middle on the main map: itself, underground the place above it, Prifddinas's tiles where the world
	 *  map draws them; null off the map. */
	static int[] onMap(int x, int y, int region)
	{
		if (x >= PX0 && x < PX1 && y >= PY0 && y < PY1)
		{
			x -= PDX;
			y -= PDY;
		}
		if ((y >= UNDER_Y0 + UNDER && y < Y1 + UNDER) || (y >= Y0 + UNDER && y < Y1 + UNDER && SEA_CAVES.contains(region)))
		{
			y -= UNDER;
		}
		return x < X0 || x >= X1 || y < Y0 || y >= Y1 ? null : new int[]{x, y};
	}

	/** The area for a region, or null (Discord's "In Game"): Nightmare Zone's on the ground floor is no area. */
	static Area area(int region, int plane)
	{
		Area a = BY_REGION.get(region);
		return a != null && region == NMZ && plane == 0 ? null : a;
	}

	// ---- the player's own, on the client's thread

	private final Map<String, Integer> xp = new HashMap<>();
	private final Map<String, Long> trained = new HashMap<>();
	private Area here;
	private JsonObject sent;
	private long sentAt = Long.MIN_VALUE / 2;

	/** Logged out (or another character): everything forgotten, and nothing taken as sent. */
	void loggedOut()
	{
		xp.clear();
		trained.clear();
		here = null;
		sent = null;
		sentAt = Long.MIN_VALUE / 2;
	}

	/** A skill's experience as the game tells it (StatChanged): above what was last seen, it's being trained. */
	void experience(String skill, int exp, long now)
	{
		Integer was = xp.put(skill, exp);
		if (was != null && was < exp && SKILLS.contains(skill))
		{
			trained.put(skill, now);
		}
	}

	/** A scene loaded where the player stands (the region, an instance's as its template lies, and the floor): its
	 *  area, and the skill cleared, as Discord's area event clears it. */
	void scene(int region, int plane)
	{
		here = area(region, plane);
		trained.clear();
	}

	/** What it says now: {"skill", "area", "kind"}, with "x" and "y" when the area has a point; somewhere dangerous,
	 *  all null. */
	JsonObject now(long now, boolean danger)
	{
		String skill = null;
		long best = Long.MIN_VALUE;
		int rank = -1;
		for (Map.Entry<String, Long> e : trained.entrySet())
		{
			if (now - e.getValue() > SKILL_MS)
			{
				continue;
			}
			int r = e.getKey().equals("Slayer") || e.getKey().equals("Fishing") ? 1 : 0;
			if (r > rank || (r == rank && e.getValue() > best))
			{
				rank = r;
				best = e.getValue();
				skill = e.getKey();
			}
		}
		Area a = danger ? null : here;
		JsonObject o = new JsonObject();
		o.addProperty("skill", danger ? null : skill);
		o.addProperty("area", a == null ? null : a.name);
		o.addProperty("kind", a == null ? null : a.kind);
		if (a != null && a.at != null)
		{
			o.addProperty("x", a.at[0]);
			o.addProperty("y", a.at[1]);
		}
		return o;
	}

	/** What to send now, or null: what it says when that's changed, at most once every EVERY_MS (the latest once it's
	 *  up), or at once when somewhere dangerous clears what was sent. */
	JsonObject due(long now, boolean danger)
	{
		JsonObject cur = now(now, danger);
		if (cur.equals(sent))
		{
			return null;
		}
		if (danger && sent != null)
		{
			return cur;
		}
		return now - sentAt >= EVERY_MS ? cur : null;
	}

	/** What due() (or a snapshot) gave went. */
	void took(JsonObject o, long now)
	{
		sent = o;
		sentAt = now;
	}

	/** Switched off, or the page cleared: nothing counts as sent. */
	void unsent()
	{
		sent = null;
	}
}
