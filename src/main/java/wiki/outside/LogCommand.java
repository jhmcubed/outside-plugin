package wiki.outside;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.function.IntUnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.client.chat.ChatColorType;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.util.Text;

/**
 * The chat's !outside (12/03/2026, Jace: RuneProfile's "!log nex" shows a player's kill count and what they've had from
 * a boss, from the log they synced; "how do we do that for Outside?"). A player types "!outside nex" ("!outside missing
 * nex" for what they haven't had yet, "!outside" alone for their whole log's count), and each player who sees the line
 * with Outside asks the relay for that page of the typer's collection log as Outside keeps it (GET /log/<channel>?page=,
 * the relay's log.ts: the log their Outside button sent, with the kill counts their updates sent) and writes the answer
 * over the line in their own chat, as RuneProfile's plugin does for !log (CollectionLogCommand): the page, how many of
 * its slots they have, its kill counts, and each item had as its icon, "x3" past one. What the relay refuses (no page,
 * no log yet, friends only, not proven theirs) is its own line, shown as it is.
 *
 * Watch the kill a drop came from (12/03/2026, Jace: "yes, go on with number 1"; no other plugin has the fight itself):
 * each slot had whose filling a recorded fight on their page holds (the game's "New item added to your collection log"
 * line in it, EncounterStrip's slots) says the kill count it came at ("at 1,198 kc"), and "!outside replay [boss]" names
 * their newest fight shown to anyone (of that boss, with words): how long, the kill count, when, and the slots it filled,
 * to watch on their page. Only fights shown to anyone: the relay never names one kept to themselves or unlisted.
 *
 * Its own command, not "!log": RuneLite keeps one command a name (ChatCommandManager's map), so a second plugin's !log
 * would take RuneProfile's away from everyone who has both, and switching either off would take it from both.
 * Kept apart from RuneLite so it's tested.
 */
final class LogCommand
{
	static final String COMMAND = "!outside";
	private static final Pattern LINE = Pattern.compile("^!outside(?:\\s+(.*?))?\\s*$", Pattern.CASE_INSENSITIVE);
	private static final Pattern MISSING = Pattern.compile("^missing(?:\\s+(.+))?$", Pattern.CASE_INSENSITIVE);
	/** "replay" before a boss's words, or alone ("last" and "fight" would be pages' words: Last Man Standing, Fight
	 *  Caves) */
	private static final Pattern REPLAY = Pattern.compile("^replay(?:\\s+(.+))?$", Pattern.CASE_INSENSITIVE);
	/** at most this many characters of a page's words asked */
	static final int PAGE_MOST = 60;
	/** at most this many item icons on a line (the game's busiest page, All Pets, has about 70) */
	static final int ITEMS_MOST = 100;
	/** an answer's kept this long, so a line seen twice (or typed twice) asks once */
	static final long FRESH_MS = 30_000L;
	/** at most this many asked a minute, whoever types it */
	static final int ASKS_A_MINUTE = 30;
	static final String GAP = "  ";

	/** What a line asks: a page's words ("" for the whole log's count) and whether only what's missing from it; or, with
	 *  replay, a fight's (a boss's words, "" for the newest). */
	static final class Ask
	{
		final String page;
		final boolean missing;
		final boolean replay;

		Ask(String page, boolean missing)
		{
			this(page, missing, false);
		}

		Ask(String page, boolean missing, boolean replay)
		{
			this.page = page;
			this.missing = missing;
			this.replay = replay;
		}
	}

	/** The line as an ask, or null when it isn't one ("!outsider", "!outside missing" with no page). */
	static Ask parse(String message)
	{
		if (message == null)
		{
			return null;
		}
		Matcher m = LINE.matcher(Text.removeTags(message).replace(' ', ' ').trim());
		if (!m.matches())
		{
			return null;
		}
		String words = m.group(1) == null ? "" : m.group(1).trim();
		Matcher replay = REPLAY.matcher(words);
		if (replay.matches())
		{
			return new Ask(replay.group(1) == null ? "" : clip(replay.group(1).trim()), false, true);
		}
		Matcher miss = MISSING.matcher(words);
		if (miss.matches())
		{
			if (miss.group(1) == null)
			{
				return null;
			}
			return new Ask(clip(miss.group(1).trim()), true);
		}
		return new Ask(clip(words), false);
	}

	private static String clip(String s)
	{
		return s.length() > PAGE_MOST ? s.substring(0, PAGE_MOST) : s;
	}

	/** The relay's address for an ask about a channel. */
	static String url(String relay, String channel, Ask a)
	{
		String words = java.net.URLEncoder.encode(a.page, java.nio.charset.StandardCharsets.UTF_8);
		return relay + "/log/" + channel + (a.replay ? "?replay=" + words : a.page.isEmpty() ? "" : "?page=" + words);
	}

	/**
	 * The line shown in place of the typed one, in RuneLite's chat colours (setRuneLiteFormatMessage), from the relay's
	 * answer; null for an answer it can't read (the typed line stays). `icon` gives an item's chat icon (-1: none yet,
	 * its name in its place). Every word from the relay goes through ChatMessageBuilder.append, which escapes it, so no tag in it draws.
	 * `now` (unix ms) for how long ago a fight was.
	 */
	static String reply(JsonObject o, Ask a, String channel, IntUnaryOperator icon, java.util.function.IntFunction<String> name, long now)
	{
		if (o == null)
		{
			return null;
		}
		if (o.has("error") && o.get("error").isJsonPrimitive())
		{
			return new ChatMessageBuilder().append(ChatColorType.NORMAL).append(plain(o.get("error").getAsString(), 200)).build();
		}
		if (a.replay)
		{
			return replay(o, channel, icon, now);
		}
		if (a.page.isEmpty())
		{
			if (!whole(o.get("count")))
			{
				return null;
			}
			ChatMessageBuilder b = new ChatMessageBuilder().append(ChatColorType.HIGHLIGHT).append("Outside.wiki/" + channel)
				.append(ChatColorType.NORMAL).append(GAP + "Collection log: ").append(ChatColorType.HIGHLIGHT)
				.append(number(o.get("count").getAsLong()) + (whole(o.get("max")) ? "/" + number(o.get("max").getAsLong()) : ""));
			return b.build();
		}
		if (!o.has("page") || !o.get("page").isJsonPrimitive() || !o.has("items") || !o.get("items").isJsonArray())
		{
			return null;
		}
		JsonArray items = o.getAsJsonArray("items");
		int total = 0, had = 0;
		for (JsonElement e : items)
		{
			if (slot(e) != null)
			{
				total++;
				had += slot(e)[1] > 0 ? 1 : 0;
			}
		}
		ChatMessageBuilder b = new ChatMessageBuilder().append(ChatColorType.HIGHLIGHT).append(plain(o.get("page").getAsString(), 60))
			.append(ChatColorType.NORMAL);
		if (!a.missing)
		{
			b.append(" (" + had + "/" + total + ")");
		}
		else if (had == total)
		{
			b.append(" - completed (" + total + "/" + total + ")");
		}
		else
		{
			b.append(" - missing (" + (total - had) + "/" + total + ")");
		}
		if (o.has("kc") && o.get("kc").isJsonArray())
		{
			for (JsonElement e : o.getAsJsonArray("kc"))
			{
				if (e.isJsonArray() && e.getAsJsonArray().size() == 2 && e.getAsJsonArray().get(0).isJsonPrimitive()
					&& e.getAsJsonArray().get(0).getAsJsonPrimitive().isString() && whole(e.getAsJsonArray().get(1)))
				{
					b.append(ChatColorType.NORMAL).append(GAP + plain(e.getAsJsonArray().get(0).getAsString(), 60) + ": ")
						.append(ChatColorType.HIGHLIGHT).append(number(e.getAsJsonArray().get(1).getAsLong()));
				}
			}
		}
		JsonObject got = !a.missing && o.has("got") && o.get("got").isJsonObject() ? o.getAsJsonObject("got") : new JsonObject();
		int shown = 0;
		boolean recorded = false;
		for (JsonElement e : items)
		{
			int[] s = slot(e);
			if (s == null || (a.missing ? s[1] > 0 : s[1] < 1) || shown++ >= ITEMS_MOST)
			{
				continue;
			}
			b.append(ChatColorType.NORMAL).append(GAP);
			item(b, s[0], icon, name);
			if (s[1] > 1)
			{
				b.append("x" + number(s[1]));
			}
			// (the kill it came from, recorded: its count, if the fight had one)
			JsonElement g = got.get(String.valueOf(s[0]));
			if (g != null && g.isJsonObject() && g.getAsJsonObject().has("fight"))
			{
				recorded = true;
				JsonElement kc = g.getAsJsonObject().get("kc");
				b.append(whole(kc) && kc.getAsLong() > 0 ? " at " + number(kc.getAsLong()) + " kc" : " (recorded)");
			}
		}
		if (recorded)
		{
			b.append(ChatColorType.NORMAL).append(GAP + "Watch the kills: ").append(ChatColorType.HIGHLIGHT).append("Outside.wiki/" + channel);
		}
		return b.build();
	}

	/** "!outside replay [boss]": the fight's line ("Nex  2:41 at 1,198 kc, 3 days ago  New: [icons]  Watch it:
	 *  Outside.wiki/<channel>"), or null for an answer it can't read. */
	private static String replay(JsonObject o, String channel, IntUnaryOperator icon, long now)
	{
		if (!o.has("replay") || !o.get("replay").isJsonObject())
		{
			return null;
		}
		JsonObject r = o.getAsJsonObject("replay");
		if (!r.has("name") || !r.get("name").isJsonPrimitive() || !whole(r.get("ticks")) || !whole(r.get("at")))
		{
			return null;
		}
		boolean died = r.has("died") && r.get("died").isJsonPrimitive() && r.get("died").getAsJsonPrimitive().isBoolean()
			&& r.get("died").getAsBoolean();
		ChatMessageBuilder b = new ChatMessageBuilder().append(ChatColorType.HIGHLIGHT).append(plain(r.get("name").getAsString(), 60))
			.append(ChatColorType.NORMAL).append(GAP + (died ? "died at " : "") + duration(r.get("ticks").getAsLong()));
		if (whole(r.get("kc")) && r.get("kc").getAsLong() > 0)
		{
			b.append(" at ").append(ChatColorType.HIGHLIGHT).append(number(r.get("kc").getAsLong())).append(ChatColorType.NORMAL).append(" kc");
		}
		b.append(", " + ago(now - r.get("at").getAsLong()));
		if (r.has("slots") && r.get("slots").isJsonArray() && r.getAsJsonArray("slots").size() > 0)
		{
			b.append(GAP + "New:");
			int n = 0;
			for (JsonElement e : r.getAsJsonArray("slots"))
			{
				// ([item, its name]: an item of 0 has no icon, its name in its place)
				if (n >= ITEMS_MOST || !e.isJsonArray() || e.getAsJsonArray().size() != 2 || !whole(e.getAsJsonArray().get(0))
					|| !e.getAsJsonArray().get(1).isJsonPrimitive() || !e.getAsJsonArray().get(1).getAsJsonPrimitive().isString())
				{
					continue;
				}
				long id = e.getAsJsonArray().get(0).getAsLong();
				String said = plain(e.getAsJsonArray().get(1).getAsString(), 60);
				b.append(ChatColorType.NORMAL).append(" ");
				item(b, id > 0 && id < 200_000 ? (int) id : -1, icon, x -> said);
				n++;
			}
		}
		return b.append(ChatColorType.NORMAL).append(GAP + "Watch it: ").append(ChatColorType.HIGHLIGHT).append("Outside.wiki/" + channel).build();
	}

	/** An item as its icon, else its name (an item of -1: its name). */
	private static void item(ChatMessageBuilder b, int id, IntUnaryOperator icon, java.util.function.IntFunction<String> name)
	{
		int i = id > 0 ? icon.applyAsInt(id) : -1;
		if (i >= 0)
		{
			b.img(i);
		}
		else
		{
			b.append(plain(name.apply(id), 60));
		}
	}

	/** A fight's length as the game gives its times: m:ss, h:mm:ss past an hour (a tick is 0.6 seconds). */
	static String duration(long ticks)
	{
		long sec = Math.round(ticks * 0.6);
		return sec >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60)
			: String.format(Locale.ROOT, "%d:%02d", sec / 60, sec % 60);
	}

	/** How long ago, in its largest whole unit ("just now", "5 minutes ago", "3 days ago"...). */
	static String ago(long ms)
	{
		long min = Math.max(0, ms) / 60_000L, h = min / 60, d = h / 24;
		return min < 1 ? "just now" : h < 1 ? unit(min, "minute") : d < 1 ? unit(h, "hour") : d < 60 ? unit(d, "day")
			: d < 730 ? unit(d / 30, "month") : unit(d / 365, "year");
	}

	private static String unit(long n, String what)
	{
		return n + " " + what + (n == 1 ? "" : "s") + " ago";
	}

	/** An [item, how many] slot from the relay, or null when it isn't one. */
	private static int[] slot(JsonElement e)
	{
		if (!e.isJsonArray() || e.getAsJsonArray().size() != 2 || !whole(e.getAsJsonArray().get(0)) || !whole(e.getAsJsonArray().get(1)))
		{
			return null;
		}
		long id = e.getAsJsonArray().get(0).getAsLong(), n = e.getAsJsonArray().get(1).getAsLong();
		return id > 0 && id < 200_000 && n < Integer.MAX_VALUE ? new int[]{(int) id, (int) n} : null;
	}

	private static boolean whole(JsonElement e)
	{
		if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber())
		{
			return false;
		}
		double d = e.getAsDouble();
		return d >= 0 && d == Math.floor(d) && d < 1e15; // (a time in unix ms is about 1.8e12)
	}

	/** Words from the relay as a line holds them: one line, at most `most` long (ChatMessageBuilder.append escapes any
	 *  tag in them, Text.escapeJagex, so none draws). */
	static String plain(String s, int most)
	{
		String t = s == null ? "" : s.replaceAll("[\\x00-\\x1f\\x7f]", " ").trim();
		return t.length() > most ? t.substring(0, most) : t;
	}

	static String number(long n)
	{
		return String.format(Locale.ROOT, "%,d", n);
	}
}
