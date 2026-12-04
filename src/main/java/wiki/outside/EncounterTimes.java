package wiki.outside;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A recording's kill times, read from its own chat lines as it's summarized, so they go up with the fight
 * (update 10, 12/04/2026; docs/hub-submission.md, "A later update: Discord posting from the plugin": "a personal best
 * posts the moment the fight goes up instead of after a page has read it").
 *
 * <p>The kills half of ghillie's replay/times.js (fromChats), line for line: RuneLite's own ChatCommandsPlugin patterns
 * (KILLCOUNT_PATTERN, KILL_DURATION_PATTERN, NEW_PB_PATTERN, RAIDS_PB_PATTERN, RAIDS_DURATION_PATTERN) with the colour
 * tags made optional (the recorder takes them out), a time line paired with the kill count line of the same tick, before
 * or after it. The chapters' lines (a raid's rooms, a run's waves) are matched only to be passed over, as times.js does
 * first, since a room's "Duration: d (new personal best)" would pass for a kill's.
 *
 * <p>Nothing new leaves the computer: the lines are already in the recording that goes up, and the page reads the same
 * times from it. What's sent is the relay's FightTime (relay/src/fights.ts): {boss, time, t, pb?, best?, team?}, at most
 * {@link #MOST}, each time in the shape the relay takes ({@link #TIME}), so a line read oddly can never refuse the upload.
 */
final class EncounterTimes
{
	/** the relay's MAX_TIMES: past it the whole upload is refused, so only the last this many go */
	static final int MOST = 8;
	/** the relay's TIME_RE: a time it takes */
	static final Pattern TIME = Pattern.compile("^\\d{1,3}(?::\\d{2}){1,2}(?:\\.\\d{1,3})?$");

	// ---- RuneLite's patterns (ChatCommandsPlugin.java), their tags made optional, as times.js has them
	private static final String TEAM = "(\\d+(?:\\+|-\\d+)? players?|Solo)";
	private static final String PREFIX = "(?:(?:Fight |Lap |Challenge |Corrupted challenge )?duration:|Subdued in|(?<!total )completion time:|The Fractured Archive: Total completion time:)";
	static final Pattern KILLCOUNT = Pattern.compile("Your (completion count for |subdued |completed )?(.+?) ((?:(?:kill|harvest|lap|completion|success|Total Ticket) )?(?:count )?)is: ?([0-9,]+)");
	static final Pattern KILL_DURATION = Pattern.compile(PREFIX + " ([0-9:.]+)\\. Personal best: ([0-9:]+(?:\\.[0-9]+)?)", Pattern.CASE_INSENSITIVE);
	static final Pattern NEW_PB = Pattern.compile(PREFIX + " ([0-9:]+(?:\\.[0-9]+)?) \\(new personal best\\)", Pattern.CASE_INSENSITIVE);
	static final Pattern RAIDS_PB = Pattern.compile("Congratulations - your raid is complete!\\s*Team size: " + TEAM + " Duration: ([0-9:]+(?:\\.[0-9]+)?) \\(new personal best\\)");
	static final Pattern RAIDS_DURATION = Pattern.compile("Congratulations - your raid is complete!\\s*Team size: " + TEAM + " Duration: ([0-9:.]+) Personal best: ([0-9:]+(?:\\.[0-9]+)?)");

	// ---- the chapters' lines (passed over)
	private static final String T = "([0-9]+(?::[0-9]{2})+(?:\\.[0-9]+)?)";
	private static final String PB_TAIL = "(?:.*?(?:Personal best: " + T + "|(\\(new personal best\\))))?";
	private static final Pattern STARTED = Pattern.compile("^Challenge started: (.+?)\\.?$");
	private static final Pattern CHALLENGE = Pattern.compile("^Challenge complete: (.+?)\\. Duration: " + T + "\\.?" + PB_TAIL);
	private static final Pattern WAVE_DONE = Pattern.compile("^(?:Wave )?'?(.+?)'?(?: \\((?:Entry|Story|Normal|Hard) Mode\\))? complete!\\s*Duration: " + T + PB_TAIL, Pattern.CASE_INSENSITIVE);
	private static final Pattern FLOOR = Pattern.compile("^Floor (\\d) time: " + T + PB_TAIL);
	private static final Pattern WAVE_START = Pattern.compile("^Wave: (\\d+)\\b");
	private static final Pattern WAVE_TIMED = Pattern.compile("^Wave:? (\\d+)\\b.*?duration: " + T + PB_TAIL, Pattern.CASE_INSENSITIVE);

	/** one kill's time, as times.js keeps it */
	static final class Kill
	{
		String boss;
		final String time;
		final String pb;
		final boolean best;
		final int t;
		final String team;

		Kill(String boss, String time, String pb, boolean best, int t, String team)
		{
			this.boss = boss;
			this.time = time;
			this.pb = pb;
			this.best = best;
			this.t = t;
			this.team = team;
		}
	}

	private final List<Kill> kills = new ArrayList<>();
	/** whether a chapter's line came (a raid's room, a wave): such a recording is never timed by Outside */
	private boolean chapter;
	/** the last kill count line's boss and tick */
	private String kcBoss;
	private int kcT;
	private boolean kcSeen;

	/** times.js's clean(): the game's tags and colour words out, its spaces plain. */
	static String clean(String s)
	{
		String c = s == null ? "" : s;
		c = c.replaceAll("(?i)<br\\s*/?>", " ").replaceAll("<[^>]*>", "").replaceAll("(?i)@[a-z_]+@", "").replace(' ', ' ');
		return c.replaceAll("\\s+", " ").trim();
	}

	/** RuneLite's timeStringToSeconds, as times.js's seconds(). */
	static double seconds(String s)
	{
		try
		{
			String[] p = s.split(":", -1);
			if (p.length == 2)
			{
				return Integer.parseInt(p[0]) * 60 + Double.parseDouble(p[1]);
			}
			if (p.length == 3)
			{
				return Integer.parseInt(p[0]) * 3600 + Integer.parseInt(p[1]) * 60 + Double.parseDouble(p[2]);
			}
			return Double.parseDouble(s);
		}
		catch (NumberFormatException ex)
		{
			return Double.NaN;
		}
	}

	/** A chat line of the recording, in order: its tick, its message type (null: none) and its text. Only the types
	 *  RuneLite's onChatMessage reads are read. */
	void chat(int t, String type, String text)
	{
		if (text == null)
		{
			return;
		}
		if (type != null && !type.isEmpty() && !("GAMEMESSAGE".equals(type) || "SPAM".equals(type) || "TRADE".equals(type)
			|| "FRIENDSCHATNOTIFICATION".equals(type)))
		{
			return;
		}
		String line = clean(text);
		Matcher m = KILLCOUNT.matcher(line);
		if (m.find() && (m.group(1) != null || !m.group(3).isEmpty()))
		{
			String boss = "Barrows chest".equals(m.group(2)) ? "Barrows Chests" : m.group(2);
			kcBoss = boss;
			kcT = t;
			kcSeen = true;
			// (a time line that came first, this tick: RuneLite's "out-of-order personal best")
			for (Kill k : kills)
			{
				if (k.boss == null && Math.abs(k.t - t) <= 1)
				{
					k.boss = boss;
				}
			}
			return;
		}
		// (chapters first, passed over: a room's own "Duration: d (new personal best)" would pass for a kill's)
		if (STARTED.matcher(line).find() || CHALLENGE.matcher(line).find() || WAVE_DONE.matcher(line).find()
			|| FLOOR.matcher(line).find() || WAVE_TIMED.matcher(line).find() || WAVE_START.matcher(line).find())
		{
			chapter = true;
			return;
		}
		String time = null, pb = null, team = null;
		boolean isNew = false;
		if ((m = RAIDS_PB.matcher(line)).find())
		{
			team = m.group(1);
			time = m.group(2);
			isNew = true;
		}
		else if ((m = RAIDS_DURATION.matcher(line)).find())
		{
			team = m.group(1);
			time = m.group(2);
			pb = m.group(3);
		}
		else if ((m = NEW_PB.matcher(line)).find())
		{
			time = m.group(1);
			isNew = true;
		}
		else if ((m = KILL_DURATION.matcher(line)).find())
		{
			time = m.group(1);
			pb = m.group(2);
		}
		if (time == null)
		{
			return;
		}
		time = time.replaceAll("\\.+$", "");
		double sec = seconds(time);
		String boss = line.startsWith("The Fractured Archive:") ? "Fractured Archive" : null;
		if (boss == null && kcSeen && Math.abs(kcT - t) <= 1)
		{
			boss = kcBoss;
		}
		boolean best = isNew || pb != null && Math.abs(seconds(pb) - sec) < 0.005;
		kills.add(new Kill(boss, time, isNew ? time : pb, best, t, team));
	}

	/** Whether a chapter's line came (a raid's room, a wave, a challenge). */
	boolean anyChapter()
	{
		return chapter;
	}

	/** A length in game ticks as the game writes a precise time: "0:49.80", "1:02:03.00" (a tick is 0.6 s); null for
	 *  none or one past the relay's 999 hours. */
	static String ofTicks(int ticks)
	{
		if (ticks <= 0 || ticks > 5_000_000)
		{
			return null;
		}
		long cs = ticks * 60L;
		long h = cs / 360_000, m = cs / 6000 % 60, sec = cs / 100 % 60, frac = cs % 100;
		String tail = String.format(java.util.Locale.ROOT, "%02d.%02d", sec, frac);
		return h > 0 ? String.format(java.util.Locale.ROOT, "%d:%02d:%s", h, m, tail) : String.format(java.util.Locale.ROOT, "%d:%s", m, tail);
	}

	/** Every kill's time read so far, in order. */
	List<Kill> kills()
	{
		return kills;
	}

	/** The upload's {@code times} (times.js's short() of each), the last {@link #MOST}, only those the relay takes; null
	 *  for none, so the meta leaves it out and the owner's page still reads the recording as before. */
	List<Object> forUpload()
	{
		List<Object> out = new ArrayList<>();
		for (Kill k : kills)
		{
			if (!TIME.matcher(k.time).matches())
			{
				continue;
			}
			Map<String, Object> o = new LinkedHashMap<>();
			o.put("boss", k.boss);
			o.put("time", k.time);
			o.put("t", (double) Math.max(0, k.t));
			if (k.pb != null && !k.pb.equals(k.time) && TIME.matcher(k.pb).matches())
			{
				o.put("pb", k.pb);
			}
			if (k.best)
			{
				o.put("best", true);
			}
			if (k.team != null)
			{
				o.put("team", k.team);
			}
			out.add(o);
		}
		if (out.isEmpty())
		{
			return null;
		}
		return out.size() > MOST ? new ArrayList<>(out.subList(out.size() - MOST, out.size())) : out;
	}
}
