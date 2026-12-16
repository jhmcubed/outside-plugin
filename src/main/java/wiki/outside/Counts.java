package wiki.outside;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Kill counts and clue counts as the game's chat says them (11/16/2026, Jace: field reports for Hub players without
 * Dink): "Your Vorkath kill count is: 418", "You have completed 152 hard Treasure Trails." Kept per account on this
 * RuneLite's profile and sent with each update (OutsidePlugin.read, "kc"); the relay reports a count that's gone up.
 * The patterns are Dink's (github.com/pajlads/DinkPlugin: KillCountNotifier, ClueNotifier; BSD 2-Clause, Copyright (c)
 * 2022, pajlads), as the whole plugin's Reports reads them. Kept apart from RuneLite so it's tested.
 */
final class Counts
{
	private static final Pattern KILL = Pattern.compile("^Your (?:completed )?(.+?) (?:(?:kill|chest|completion|harvest|success) )?count is: ?(?:@[A-Za-z0-9_]+@)?([\\d,]+)\\b.*$");
	// (12/16/2026, Jace: "Add them to update 11") an agility course's laps and the Agility Arena's tickets, as Dink's
	// KillCountNotifier reads them ("lap", "Total Ticket"): no kill, kept apart and only at every LAP_EVERY
	static final Pattern LAP = Pattern.compile("^Your (?:completed )?(.+?) (lap|Total Ticket) count is: ?(?:@[A-Za-z0-9_]+@)?([\\d,]+)\\b.*$");
	/** a lap count kept (and so sent, and on the page) only at a multiple of this: a round number, not every lap */
	static final int LAP_EVERY = 100;
	private static final Pattern CLUE = Pattern.compile("^You have completed ([\\d,]+) (beginner|easy|medium|hard|elite|master) Treasure Trails?\\.?\\s*$",
		Pattern.CASE_INSENSITIVE);
	/** at most this many bosses kept (the game has fewer) */
	static final int MOST = 250;
	/** the most a count can say */
	static final int TOP = 10_000_000;
	/** never kept or sent: a Wilderness boss's count says where they've been (the relay's WILDERNESS_BOSSES, the same) */
	private static final String[] WILDERNESS = {"artio", "callisto", "calvar'ion", "chaos elemental", "chaos fanatic",
		"crazy archaeologist", "scorpia", "spindel", "venenatis", "vet'ion", "king black dragon", "revenant"};

	private final Map<String, Integer> kills = new TreeMap<>();
	private final Map<String, Integer> clues = new TreeMap<>();
	/** a course's laps ("Prison of Ræun lap"; the Arena's "Brimhaven Agility Arena Total Ticket"), at a round number */
	private final Map<String, Integer> laps = new TreeMap<>();
	/** (12/04/2026, BossShare) a group boss's kills whose share was measured, those shares added up, and the pet's: what
	 *  the page counts a kill's chance from where the game splits it by contribution (Nex, the Hueycoatl, the Nightmare).
	 *  A share can pass 1 a little (the Nightmare's second roll in a big team), up to SHARE_MOST. */
	private final Map<String, double[]> shares = new TreeMap<>();
	static final double SHARE_MOST = 2;

	/** A kill's share measured (0 to SHARE_MOST) and its pet's (0 to 1): one more kill counted, both added. */
	synchronized void shareKill(String boss, double share, double pet)
	{
		if (!(share >= 0 && share <= SHARE_MOST) || !(pet >= 0 && pet <= 1)
			|| (!shares.containsKey(boss) && shares.size() >= MOST))
		{
			return;
		}
		double[] a = shares.computeIfAbsent(boss, b -> new double[3]);
		if (a[0] >= TOP)
		{
			return;
		}
		a[0] += 1;
		a[1] += share;
		a[2] += pet;
	}

	/** A bonus added to the last kill's share and its pet's (Nex's MVP), never past the kills counted. */
	synchronized void shareMore(String boss, double more)
	{
		double[] a = shares.get(boss);
		if (a != null && more > 0)
		{
			a[1] = Math.min(a[0] * SHARE_MOST, a[1] + more);
			a[2] = Math.min(a[0], a[2] + more);
		}
	}

	/** A game message read: true when it changed a count. */
	synchronized boolean take(String line)
	{
		if (line == null)
		{
			return false;
		}
		String m = line.trim();
		Matcher l = LAP.matcher(m);
		if (l.matches())
		{
			int n = number(l.group(3));
			return n > 0 && n % LAP_EVERY == 0 && put(laps, l.group(1).trim() + " " + l.group(2), n);
		}
		Matcher k = KILL.matcher(m);
		if (k.matches())
		{
			String boss = k.group(1).trim();
			return !wilderness(boss) && put(kills, boss, number(k.group(2)));
		}
		Matcher c = CLUE.matcher(m);
		if (c.matches())
		{
			return put(clues, c.group(2).toLowerCase(Locale.ROOT), number(c.group(1)));
		}
		return false;
	}

	/** Whether a count's name is a course's laps or the Arena's tickets, as LAP names them. */
	static boolean lap(String name)
	{
		return name.endsWith(" lap") || name.endsWith(" Total Ticket");
	}

	static boolean wilderness(String boss)
	{
		String b = boss.toLowerCase(Locale.ROOT);
		for (String w : WILDERNESS)
		{
			if (b.startsWith(w))
			{
				return true;
			}
		}
		return false;
	}

	private static boolean put(Map<String, Integer> to, String name, int n)
	{
		if (name.isEmpty() || name.length() > 60 || n < 0 || n > TOP || (!to.containsKey(name) && to.size() >= MOST))
		{
			return false;
		}
		Integer was = to.put(name, n);
		return was == null || was != n;
	}

	private static int number(String s)
	{
		try
		{
			return Integer.parseInt(s.replace(",", ""));
		}
		catch (NumberFormatException e)
		{
			return -1;
		}
	}

	/** {"kills": {boss: n}, "clues": {tier: n}, "laps": {course lap: n}}, or null with none. */
	synchronized JsonObject json()
	{
		if (kills.isEmpty() && clues.isEmpty() && laps.isEmpty() && shares.isEmpty())
		{
			return null;
		}
		JsonObject o = new JsonObject(), k = new JsonObject(), c = new JsonObject();
		kills.forEach(k::addProperty);
		clues.forEach(c::addProperty);
		o.add("kills", k);
		o.add("clues", c);
		// (always there, so the relay knows the plugin keeps laps apart and tells a course's first round number)
		JsonObject l = new JsonObject();
		laps.forEach(l::addProperty);
		o.add("laps", l);
		// ({"Nex": [kills measured, their shares added up, their pet's]}, the sums to four places)
		if (!shares.isEmpty())
		{
			JsonObject sh = new JsonObject();
			shares.forEach((b, a) ->
			{
				com.google.gson.JsonArray x = new com.google.gson.JsonArray();
				x.add((int) a[0]);
				x.add(Math.round(a[1] * 10000) / 10000.0);
				x.add(Math.round(a[2] * 10000) / 10000.0);
				sh.add(b, x);
			});
			o.add("shares", sh);
		}
		return o;
	}

	/** The counts as kept (json()'s shape); anything else leaves them empty. */
	synchronized void load(JsonObject o)
	{
		kills.clear();
		clues.clear();
		laps.clear();
		shares.clear();
		if (o == null)
		{
			return;
		}
		if (o.has("shares") && o.get("shares").isJsonObject())
		{
			for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("shares").entrySet())
			{
				try
				{
					com.google.gson.JsonArray a = e.getValue().getAsJsonArray();
					int m = a.get(0).getAsInt();
					double sum = a.get(1).getAsDouble(), pet = a.size() > 2 ? a.get(2).getAsDouble() : Math.min(m, sum);
					if (m > 0 && m <= TOP && sum >= 0 && sum <= m * SHARE_MOST && pet >= 0 && pet <= m && shares.size() < MOST)
					{
						shares.put(e.getKey(), new double[]{m, sum, pet});
					}
				}
				catch (RuntimeException ignored)
				{
					// (not its shape: left out)
				}
			}
		}
		for (String part : new String[]{"kills", "clues", "laps"})
		{
			if (!o.has(part) || !o.get(part).isJsonObject())
			{
				continue;
			}
			for (Map.Entry<String, JsonElement> e : o.getAsJsonObject(part).entrySet())
			{
				try
				{
					// (a lap kept as a kill before 12/16/2026, "Prison of Ræun lap": left out of the kills)
					if (part.equals("kills") ? !wilderness(e.getKey()) && !lap(e.getKey()) : true)
					{
						put(part.equals("kills") ? kills : part.equals("clues") ? clues : laps, e.getKey(), e.getValue().getAsInt());
					}
				}
				catch (RuntimeException ignored)
				{
				}
			}
		}
	}
}
