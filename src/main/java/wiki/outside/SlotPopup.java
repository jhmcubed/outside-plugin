package wiki.outside;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * A new collection log slot from the game's pop-up (12/16/2026; Jace, on Oran Berries' Iasor seed, Hespori's first
 * kill, that reached his page as a count with no name and no glimpse: "can you help me figure out why a glimpse for
 * Oran Berry's new collection log was not recorded as a glimpse").
 *
 * <p>The game tells a new slot one of two ways, by its setting "Collection log - New addition notification": a chat
 * line ("New item added to your collection log: Iasor seed"), or a pop-up whose title is "Collection log" and whose
 * text is "New item:" and the item. Everything the plugin does with a slot (a glimpse, the fight's slots, the names
 * the next update carries, the goal item, the log's own read) read only the chat line, so a player who has the pop-up
 * alone gave none of it. The pop-up is read here as Dink's CollectionNotifier reads it (the game's notification
 * script starting, then its delay script, its title and text in the client's strings) and turned into the chat line's
 * own words, which then go wherever the chat line goes.
 *
 * <p>With both on, the chat line and the pop-up name the same slot: a pop-up waits {@link #WAIT} ticks, and one whose
 * item the chat named within {@link #NEAR} ticks of it is dropped, so a slot is taken once, the chat line's way.
 */
final class SlotPopup
{
	/** the chat line's own words, which the pop-up's item is turned into */
	static final String LINE = "New item added to your collection log: ";
	/** ticks a pop-up's slot waits for the chat line naming it */
	static final int WAIT = 2;
	/** ticks apart within which the chat line and the pop-up are the same slot */
	static final int NEAR = 5;
	/** at most this many waiting (a raid's chest names a few at most) */
	static final int MOST = 8;

	/** The item a notification's title and text name as a new collection log slot, or null for any other pop-up. */
	static String item(String title, String text)
	{
		if (title == null || text == null || !"collection log".equals(clean(title).toLowerCase(Locale.ROOT)))
		{
			return null;
		}
		String t = clean(text);
		String head = "new item:";
		if (!t.toLowerCase(Locale.ROOT).startsWith(head))
		{
			return null;
		}
		String name = t.substring(head.length()).trim();
		return name.isEmpty() ? null : name;
	}

	/** a string as the game draws it, its tags and odd spaces taken out */
	private static String clean(String s)
	{
		return s.replaceAll("<br>", " ").replaceAll("<[^>]*>", "").replace(' ', ' ').replaceAll("\\s+", " ").trim();
	}

	private static final class Seen
	{
		final String name;
		final int tick;

		Seen(String name, int tick)
		{
			this.name = name;
			this.tick = tick;
		}
	}

	/** whether the game's notification script has started (its delay script reads the strings it set) */
	private boolean started;
	private final List<Seen> waiting = new ArrayList<>();
	private final List<Seen> chat = new ArrayList<>();

	/** The game's notification script started. */
	void start()
	{
		started = true;
	}

	/** Its delay script: a slot's pop-up waits to be taken; true if it was one. */
	boolean shown(String title, String text, int tick)
	{
		if (!started)
		{
			return false;
		}
		started = false;
		String name = item(title, text);
		if (name == null || waiting.size() >= MOST)
		{
			return false;
		}
		waiting.add(new Seen(name, tick));
		return true;
	}

	/** The chat named a slot (its item, or null for any other line). */
	void chat(String name, int tick)
	{
		if (name == null)
		{
			return;
		}
		chat.removeIf(s -> tick - s.tick > NEAR);
		if (chat.size() < MOST)
		{
			chat.add(new Seen(name, tick));
		}
	}

	/** Each tick: the pop-ups' slots that have waited and that the chat didn't name, as the chat line's words. */
	List<String> due(int tick)
	{
		List<String> out = new ArrayList<>();
		for (Iterator<Seen> it = waiting.iterator(); it.hasNext(); )
		{
			Seen p = it.next();
			if (tick - p.tick < WAIT)
			{
				continue;
			}
			it.remove();
			boolean named = false;
			for (Seen c : chat)
			{
				if (c.name.equalsIgnoreCase(p.name) && Math.abs(c.tick - p.tick) <= NEAR)
				{
					named = true;
					break;
				}
			}
			if (!named)
			{
				out.add(LINE + p.name);
			}
		}
		return out;
	}

	/** Logged out or hopped: nothing carries over. */
	void reset()
	{
		started = false;
		waiting.clear();
		chat.clear();
	}
}
