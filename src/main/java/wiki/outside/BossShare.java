package wiki.outside;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Each group boss kill's share of the drop chance (12/04/2026, Jace: "i'm only doing mass nex and the actual drop rate is
 * much different in mass than it is if you doing small team nex ... is there any possible way for us to calculate many
 * nex kills together based on the contribution and amount of players to accurately represent the dryness for nex
 * items?", then "don't hide nex from dry contribution but let's try to make it as accurate as possible", and of the
 * Hueycoatl and the Nightmare: "do all three, keep the mvp at +10 like the calculator"). The page's dryness counts a
 * kill as the share of its chance the player had, not as a whole kill. One class, with a small table of what differs
 * between the bosses (BOSSES), so a boss more is a row, not more code.
 *
 * <p>Nex (the OSRS Wiki's Nex page; Mod Arcane, 23/06/2022: "It is 1/43 divided by contribution"): the share is the
 * player's damage to Nex, her minions and any reavers over everyone's, read as the Nex Droprate Calculator plugin reads
 * it (github.com/MovEaxEax/nex-droprate-calculator, BSD 2-Clause): every hitsplat on an NPC in her chamber counts toward
 * the whole, the player's own (isMine) toward theirs; the MVP line ("You were the MVP for this fight") adds 10 to the
 * share's percent, up to 100, as that plugin takes the wiki's "10% boost". The Nexling's counted the same way.
 *
 * <p>The Hueycoatl (its wiki page): the unique table's chance "is individual per player and is scaled by contribution",
 * and Huberte's 1/400 "is scaled by personal contribution to the kill"; "If the player doesn't do at least 25 damage to
 * the body, the rewards they will receive will be reduced by 95%" (the pet's chance too, its footnote says). The share
 * is the damage on the Hueycoatl's head, tail and body over everyone's, a twentieth of it under 25 on the body.
 *
 * <p>The Nightmare (its wiki page): each unique "a weighting system based on damage dealt determines which player will
 * receive it", and a second roll of both tables with a chance of "(partySize−5)%, clamped between 0 and 75 percent";
 * the Little Nightmare "1/800 for 1, 1/1,600 for 2, 1/2,400 for 3, 1/3,200 for 4, and 1/4,000 for 5 and beyond. The team
 * size is counted when the fight starts". So a kill's uniques count the share times one and the second roll's chance,
 * and its pet one over the team (up to 5): the team counted as the players about at the fight's first hit. Phosani's is
 * fought alone, so it isn't here.
 *
 * <p>Any boss: a heal isn't damage; a kill closes at the game's "Your ... kill count is:" line, and what's hit after it is
 * the next kill's. Kept apart from RuneLite so it's tested: the plugin says which boss a hit is at (forHit) and passes the
 * hits and lines in.
 */
final class BossShare
{
	/** the MVP's bonus to Nex's share (the Nex Droprate Calculator's reading of the wiki's "10% boost") */
	static final double MVP_BONUS = 0.10;
	/** how long either side of the kill's count line the MVP line still belongs to that kill */
	static final long MVP_MS = 10_000;
	/** a quiet this long between hits: the counting before it wasn't this kill's (they left, or the kill's line was missed) */
	static final long GAP_MS = 90_000;
	/** the Hueycoatl's body damage under which a player's rewards are a twentieth */
	static final int HUEY_BODY = 25;

	/** A boss's row: what the counts call it, its kill's line, how its hits are told, and what's different. */
	static final class Boss
	{
		final String name, killLine, mvpLine;
		/** the regions its fight is in (any NPC hit there counts), or empty: only these NPCs' hits count */
		final Set<Integer> regions;
		final Set<String> npcs;
		/** the NPC whose own damage under HUEY_BODY cuts the share to a twentieth (the Hueycoatl's body), or null */
		final String body;
		/** the team counted at the first hit: the Nightmare's second roll and pet */
		final boolean team;

		Boss(String name, String killLine, String mvpLine, List<Integer> regions, List<String> npcs, String body, boolean team)
		{
			this.name = name;
			this.killLine = killLine;
			this.mvpLine = mvpLine;
			this.regions = Collections.unmodifiableSet(new HashSet<>(regions));
			this.npcs = Collections.unmodifiableSet(new HashSet<>(npcs));
			this.body = body;
			this.team = team;
		}
	}

	static final Boss NEX = new Boss("Nex", "Your Nex kill count is:", "You were the MVP for this fight",
		Collections.singletonList(11601), Collections.emptyList(), null, false);
	static final Boss HUEYCOATL = new Boss("Hueycoatl", "Your Hueycoatl kill count is:", null, Collections.emptyList(),
		Arrays.asList("The Hueycoatl", "Hueycoatl tail", "Hueycoatl tail (broken)", "Hueycoatl body"), "Hueycoatl body", false);
	static final Boss NIGHTMARE = new Boss("Nightmare", "Your Nightmare kill count is:", null, Collections.emptyList(),
		Arrays.asList("The Nightmare", "Totem", "Parasite", "Husk", "Sleepwalker"), null, true);
	static final List<Boss> BOSSES = Collections.unmodifiableList(Arrays.asList(NEX, HUEYCOATL, NIGHTMARE));

	/**
	 * Which boss a hit on an NPC counts for: by the NPC's name, else by the region the player's in; null for none. The
	 * Nightmare's adds (her totems, parasites, husks, sleepwalkers) count only while she's about (nightmareAbout).
	 */
	static Boss forHit(String npc, int region, boolean nightmareAbout)
	{
		for (Boss b : BOSSES)
		{
			if (b.regions.contains(region))
			{
				return b;
			}
			if (npc != null && b.npcs.contains(npc) && (b != NIGHTMARE || nightmareAbout))
			{
				return b;
			}
		}
		return null;
	}

	/** A kill closed: its share of the uniques' chance, and of the pet's (the same but where the team decides it). */
	static final class Kill
	{
		final Boss boss;
		final double share, pet;

		Kill(Boss boss, double share, double pet)
		{
			this.boss = boss;
			this.share = share;
			this.pet = pet;
		}
	}

	/** One boss's kill being counted. */
	private static final class Fight
	{
		long own, total, body, hitAt = Long.MIN_VALUE / 2;
		int team;

		void reset()
		{
			own = total = body = 0;
			team = 0;
		}
	}

	private final java.util.Map<Boss, Fight> fights = new java.util.HashMap<>();
	private boolean mvp;
	private long mvpAt = Long.MIN_VALUE / 2, lastAt = Long.MIN_VALUE / 2;
	private double last = -1;
	private boolean lastMvp;

	/**
	 * A hitsplat on an NPC at a boss's fight: its damage, whether it was the player's own, the NPC's name (for the
	 * Hueycoatl's body), and the players about (the Nightmare's team, taken at the fight's first hit).
	 */
	synchronized void hit(Boss b, int amount, boolean mine, String npc, int players, long now)
	{
		if (b == null || amount <= 0)
		{
			return;
		}
		Fight f = fights.computeIfAbsent(b, x -> new Fight());
		if (now - f.hitAt > GAP_MS)
		{
			f.reset();
		}
		f.hitAt = now;
		if (f.team == 0)
		{
			f.team = Math.max(1, players);
		}
		f.total += amount;
		if (mine)
		{
			f.own += amount;
			if (b.body != null && b.body.equals(npc))
			{
				f.body += amount;
			}
		}
	}

	/** Left, or a new scene: what was counted isn't a kill's. */
	synchronized void reset()
	{
		fights.values().forEach(Fight::reset);
		mvp = false;
	}

	/**
	 * A game message: a boss's count line closes its kill and gives its Kill; Nex's MVP line gives a Nex kill just closed
	 * its bonus, as a Kill of the share it adds (pet 0: it's added to the kill's own). Anything else: null.
	 */
	synchronized Kill line(String m, long now)
	{
		if (m == null)
		{
			return null;
		}
		if (NEX.mvpLine != null && m.contains(NEX.mvpLine))
		{
			if (last >= 0 && now - lastAt <= MVP_MS)
			{
				// (the kill just closed: its bonus, once; the line said again is nothing, not the next kill's)
				if (lastMvp)
				{
					return null;
				}
				lastMvp = true;
				double was = last;
				last = Math.min(1, last + MVP_BONUS);
				return new Kill(NEX, last - was, -1);
			}
			mvp = true;
			mvpAt = now;
			return null;
		}
		for (Boss b : BOSSES)
		{
			if (m.startsWith(b.killLine))
			{
				return close(b, now);
			}
		}
		return null;
	}

	private Kill close(Boss b, long now)
	{
		Fight f = fights.get(b);
		if (f == null || f.total <= 0)
		{
			if (f != null)
			{
				f.reset();
			}
			return null;
		}
		double s = Math.min(1, (double) f.own / f.total), pet = s;
		if (b == NEX)
		{
			lastMvp = mvp && now - mvpAt <= MVP_MS;
			if (lastMvp)
			{
				s = pet = Math.min(1, s + MVP_BONUS);
			}
			last = s;
			lastAt = now;
			mvp = false;
		}
		if (b.body != null && f.body < HUEY_BODY)
		{
			s = pet = s / 20;
		}
		if (b.team)
		{
			// (the second roll's chance, (partySize−5)% from 0 to 75; the pet one over the team, up to 5)
			s = s * (1 + Math.max(0, Math.min(75, f.team - 5)) / 100.0);
			pet = 1.0 / Math.min(5, f.team);
		}
		f.reset();
		return new Kill(b, s, pet);
	}

	/** The team the boss's fight counted at its first hit (0 when none's being counted). */
	synchronized int team(Boss b)
	{
		Fight f = fights.get(b);
		return f == null ? 0 : f.team;
	}
}
