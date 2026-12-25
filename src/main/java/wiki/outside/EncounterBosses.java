package wiki.outside;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Every boss, raid and boss-type minigame the game has, and how the encounter recorder starts and ends a recording of
 * each (11/22/2026; its rows are the resources' bosses.txt; plugin/docs/encounter-bosses.md is the table
 * written up, with what was wrong and its sources).
 * Read by Encounters for its decisions (where a recording starts on entering, which NPCs are a place's boss, which count
 * lines end it and which pass by, whose death ends it with no count line, how long a fight may go quiet), and by
 * EncounterBossesTest, which walks every row through those decisions against its own list of what each should do.
 *
 * <p>Where each fact comes from (nothing from memory):
 * <ul>
 * <li>the areas and their regions: RuneLite's DiscordGameEventType (runelite/runelite master, 11/18/2026), as
 * Presence.AREAS holds them; a boss Discord has no area for is placed by its boss's fight instead (its regions here
 * are the OSRS Wiki's map pins, LocLine's x and y, for the write-up only: nothing reads them);</li>
 * <li>the NPC names: the game's cache (OpenRS2's cache 2772, revision 242, 11/18/2026; its NPC configs read with
 * ghillie's replay/3d defs.js), each name exactly as the cache spells it (case is ignored when matching);</li>
 * <li>the count lines: RuneLite's ChatCommandsPlugin (its KILLCOUNT_PATTERN, its boss-name table, and its tests'
 * lines, ChatCommandsPluginTest) and Dink's KillCountNotifier and its tests (pajlads/DinkPlugin, 11/22/2026), quoted in
 * each row; where neither quotes the game's line, the row says so and ends on any count line;</li>
 * <li>how a fight goes (an instance or not, several bosses, a phase that "dies"): the OSRS Wiki's pages, cited in the
 * rows.</li>
 * </ul>
 */
final class EncounterBosses
{
	/** How a recording of it starts. */
	enum Start
	{
		/** on entering its area (a raid, the Inferno, the Fight Cave) */
		ENTRY,
		/** its area: an instance on entering; its open (public) copy with the fight with its boss (11/22/2026, the Mole) */
		PLACE,
		/** with the fight with its boss: a hitsplat either way, or the player attacking it (an open area like Barrows,
		 *  or a boss Discord has no area for, anywhere) */
		FIGHT,
		/** by its own rule elsewhere: a run's way in (Encounters.Run), Doom of Mokhaiotl's forms (DOOM_IDS) */
		OWN,
		/** never by itself: skilling (Wintertodt, Tempoross), a lobby, a raid's part, the Wilderness */
		NEVER
	}

	/** How a recording of it ends (besides the player's death, leaving and logging out). */
	enum End
	{
		/** one kill: its count line ("killed"), or its boss's death with no line */
		KILL,
		/** several bosses: a count line ends it once none of the others fought is still up ("killed") */
		LAST,
		/** waves: only the last boss's count line ends it ("completed"), never a wave's */
		WAVES,
		/** a chest: only the chest's count line or its loot ends it ("looted"), never a boss's kill */
		CHEST,
		/** a run (the Gauntlets, the Colosseum): Encounters.runEnding */
		RUN,
		/** a raid: from entering to leaving its treasure room (Encounters' raid rules) */
		RAID,
		/** a delve of Doom of Mokhaiotl: to the death, or the claim and leaving */
		DELVE,
		/** never recorded by itself */
		NONE
	}

	/** One row. */
	static final class Boss
	{
		/** its own name (the hiscores' or the wiki's), and the area's when Discord names one */
		final String name;
		/** "boss", "raid", "minigame", "wilderness", "skilling" */
		final String kind;
		/** Discord's area for it, or null: a place of its own, named for it */
		final String area;
		/** the regions: Discord's (Presence's) for an area, the wiki's map pins for one Discord misses (the write-up's) */
		final int[] regions;
		final Start start;
		final End end;
		/** its boss's names (lower case): a fight with one starts it where it starts by the fight */
		final Set<String> npcs;
		/** the names whose death ends it with no count line (lower case; empty: never, the line always comes) */
		final Set<String> deaths;
		/** NPC ids whose death is only a phase (the Kalphite Queen's first form) */
		final Set<Integer> phases;
		/** the count lines' names (as counted() gives them) that end it; null: any count line */
		final Set<String> ends;
		/** ticks with no hitsplat on or from the player before it ends ("the fight stopped"), where it started by the
		 *  fight; 0: never */
		final int idle;
		/** a place of its own: ticks with none of its NPCs in sight before it's left; 0: never */
		final int gone;
		/** ticks out of its area (in no named area) before it's left */
		final int grace;
		/** a place of its own (area null): the recording's area, named for it; else null */
		final Presence.Area place;

		/** From its row: {@code f} is what differs from the usual (bosses.txt says what that is). */
		private Boss(String name, String kind, Map<String, String> f)
		{
			this.name = name;
			this.kind = kind;
			area = f.get("area");
			Presence.Area p = area == null ? null : discord(area);
			regions = p == null ? Table.ints(f.getOrDefault("regions", "")) : p.regions;
			start = Start.valueOf(f.getOrDefault("start", "PLACE"));
			end = End.valueOf(f.getOrDefault("end", "KILL"));
			npcs = names(f.getOrDefault("npcs", area));
			deaths = f.containsKey("deaths") ? names(f.get("deaths")) : npcs;
			phases = Arrays.stream(Table.ints(f.getOrDefault("phases", ""))).boxed().collect(Collectors.toSet());
			ends = f.containsKey("ends") ? names(f.get("ends")) : null;
			idle = Integer.parseInt(f.getOrDefault("idle", "" + Encounters.OPEN_IDLE));
			gone = Integer.parseInt(f.getOrDefault("gone", "0"));
			grace = Integer.parseInt(f.getOrDefault("grace", "" + Encounters.LEFT_BOSS));
			place = area == null && start == Start.FIGHT ? new Presence.Area(name, Presence.BOSS, regions) : null;
		}

		/** Whether it starts the tick they're in its area (an instance, as RuneLite's top-level world view says). */
		boolean startsOnEntry(boolean instance)
		{
			return start == Start.ENTRY || start == Start.PLACE && instance;
		}

		/** Whether it starts with the fight with its boss, not on entering. */
		boolean startsByFight(boolean instance)
		{
			return start == Start.FIGHT || start == Start.PLACE && !instance;
		}

		/** Whether an NPC of this name is its boss (any case; a non-breaking space as the game sends it). */
		boolean isBoss(String npc)
		{
			return npc != null && npcs.contains(norm(npc));
		}

		/** Whether an NPC of this name is one whose death ends it with no count line. */
		boolean isDeath(String npc)
		{
			return npc != null && deaths.contains(norm(npc));
		}

		/** Whether this NPC's death (its id and name) ends it with no count line: one of its deaths, not a phase. */
		boolean diesTo(int id, String npc)
		{
			return isDeath(npc) && !phases.contains(id);
		}

		/** Whether a count line naming {@code counted} (as counted() gives it) is one that ends it. */
		boolean endsOn(String counted)
		{
			return ends == null || counted != null && ends.contains(norm(counted));
		}

		/** A count line naming {@code counted}: why it ends the recording, or null for one that passes by (a wave's, a
		 *  sub-boss's, a moon's before the chest; one of several bosses with another fought still up: {@code otherUp}).
		 *  A raid's, a run's and a delve's count lines are their own rules' (null here). */
		String killEnds(String counted, boolean otherUp)
		{
			switch (end)
			{
				case KILL:
				case NONE:
					return endsOn(counted) ? "killed" : null;
				case LAST:
					return endsOn(counted) && !otherUp ? "killed" : null;
				case WAVES:
					return endsOn(counted) ? "completed" : null;
				case CHEST:
					return endsOn(counted) ? "looted" : null;
				default:
					return null;
			}
		}

		/** Whether a fight that's gone quiet ends it: {@code idle} ticks since the last hitsplat on or from the player,
		 *  where it started by the fight (an open area, or a place of its own; never an instance entered). */
		boolean idleEnds(boolean instance, int now, int lastFight)
		{
			return idle > 0 && (area == null || startsByFight(instance)) && now >= lastFight + idle;
		}

		/** A place of its own: whether it's left, none of its NPCs seen since {@code seenAt}. */
		boolean goneEnds(int now, int seenAt)
		{
			return area == null && gone > 0 && now >= seenAt + gone;
		}

		@Override
		public String toString()
		{
			return name;
		}
	}

	/** every row, in the table's order (bosses.txt) */
	static final List<Boss> ALL = Table.rows("bosses.txt").map(r ->
	{
		Map<String, String> f = new HashMap<>();
		for (int i = 2; i < r.length; i++)
		{
			String[] kv = r[i].split("=", 2);
			f.put(kv[0], kv[1]);
		}
		return new Boss(r[0], r[1], f);
	}).collect(Collectors.toUnmodifiableList());
	/** by Discord's area name, and a place of its own by its name */
	private static final Map<String, Boss> BY_AREA = new HashMap<>();
	/** a place of its own's rows by their bosses' names (lower case) */
	private static final Map<String, Boss> BY_NPC = new HashMap<>();
	/** rows made for a boss or raid area of Discord's the table doesn't know (a new one discord_areas.py brought in) */
	private static final Map<String, Boss> MADE = new ConcurrentHashMap<>();

	static
	{
		for (Boss b : ALL)
		{
			if (b.area != null)
			{
				BY_AREA.put(b.area, b);
			}
			else if (b.place != null)
			{
				BY_AREA.put(b.name, b);
				for (String n : b.npcs)
				{
					BY_NPC.put(n, b);
				}
			}
		}
	}

	/** The row for an area: Discord's (or a place of its own, by its name); a boss or raid area of Discord's the table
	 *  hasn't a row for gets the plain one (PLACE and one kill; a raid's whole), so a new area still records. */
	static Boss forArea(Presence.Area a)
	{
		if (a == null)
		{
			return null;
		}
		Boss b = BY_AREA.get(a.name);
		if (b != null || !(Presence.BOSS.equals(a.kind) || Presence.RAID.equals(a.kind)))
		{
			return b;
		}
		return MADE.computeIfAbsent(a.name, n -> new Boss(n, a.kind, Presence.RAID.equals(a.kind)
			? Map.of("area", n, "start", "ENTRY", "end", "RAID", "idle", "0") : Map.of("area", n)));
	}

	/** The row by its own name, or null. */
	static Boss named(String name)
	{
		for (Boss b : ALL)
		{
			if (b.name.equals(name))
			{
				return b;
			}
		}
		return null;
	}

	/** A boss Discord has no area for whose fight starts a recording wherever it is: its row, by the NPC's name, or null. */
	static Boss placeless(String npc)
	{
		return npc == null ? null : BY_NPC.get(norm(npc));
	}

	/** A count line's name as KILL_LINE's first group gives it, as the rows' ends are written: the chests a boss's count
	 *  is of taken off ("Bryophyta chests opened" is Bryophyta's). */
	static String counted(String group)
	{
		if (group == null)
		{
			return null;
		}
		String s = group.replace(' ', ' ').trim();
		for (String tail : new String[]{" chests opened", " opened"})
		{
			if (s.toLowerCase(Locale.ROOT).endsWith(tail))
			{
				s = s.substring(0, s.length() - tail.length());
			}
		}
		return s;
	}

	static String norm(String s)
	{
		return s.replace(' ', ' ').trim().toLowerCase(Locale.ROOT);
	}

	/** names with ", " between, as they're matched */
	private static Set<String> names(String list)
	{
		return list.isEmpty() ? Set.of() : Arrays.stream(list.split(", ")).map(EncounterBosses::norm).collect(Collectors.toUnmodifiableSet());
	}
	/** Discord's area of this name, or null */
	static Presence.Area discord(String name)
	{
		for (Presence.Area a : Presence.AREAS)
		{
			if (a.name.equals(name))
			{
				return a;
			}
		}
		return null;
	}

	private EncounterBosses()
	{
	}
}
