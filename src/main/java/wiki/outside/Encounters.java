/*
 * Encounter Recorder's EncounterRecorderPlugin.java and Names.java (github.com/mrgnomnom/encounter-recorder, the Plugin
 * Hub's commit 3570026), ported into Outside on 11/21/2026 and changed as the comments below say, under their licence:
 *
 * BSD 2-Clause License
 *
 * Copyright (c) 2026, Mr Gnome
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 *
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
 * FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
 * DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
 * SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
 * CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
 * OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
 * OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package wiki.outside;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.api.Actor;
import net.runelite.api.Animation;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.CollisionData;
import net.runelite.api.DecorativeObject;
import net.runelite.api.DynamicObject;
import net.runelite.api.FriendsChatManager;
import net.runelite.api.FriendsChatMember;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GraphicsObject;
import net.runelite.api.GroundObject;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.PlayerComposition;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Renderable;
import net.runelite.api.Scene;
import net.runelite.api.Skill;
import net.runelite.api.Tile;
import net.runelite.api.TileItem;
import net.runelite.api.TileObject;
import net.runelite.api.WallObject;
import net.runelite.api.WorldType;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.AreaSoundEffectPlayed;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.DecorativeObjectDespawned;
import net.runelite.api.events.DecorativeObjectSpawned;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GraphicChanged;
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.InteractingChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ItemDespawned;
import net.runelite.api.events.ItemSpawned;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.OverheadTextChanged;
import net.runelite.api.events.PlayerChanged;
import net.runelite.api.events.PlayerDespawned;
import net.runelite.api.events.PlayerSpawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.events.SoundEffectPlayed;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.VarClientIntChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WallObjectDespawned;
import net.runelite.api.events.WallObjectSpawned;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.util.Filepath;
import net.runelite.client.util.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Outside's encounter recorder (11/21/2026; ghillie's claude/outstation.md, "Encounters on Outside: the night's design"):
 * Encounter Recorder by Mr Gnome (the Plugin Hub's encounter-recorder, BSD 2-Clause, its notice above; plugin/README.md,
 * "Credits") folded into Outside so a player needs only this plugin, writing his file format (his docs/FORMAT.md,
 * format 6), so his replay and Outside's read each other's files. One JSON line per event: "t" the recording's tick,
 * "c" the client cycle (20 ms) it arrived on; events the server sends for a tick share its "t" with the tick line
 * written at the end of it. Registered on RuneLite's event bus by OutsidePlugin; every listener runs on the client's
 * thread, and nothing here touches the disk (EncounterFiles' threads do) or the network (nothing here sends: putting an
 * encounter on the page is OutsidePlugin's, on the player's press).
 *
 * <p>What's Outside's own, beside his:
 * <ul>
 * <li>The header says whose recorder it was ("recorder": "outside", "recorderVersion"), whose game ("player": the
 * player's own name, for the side tab to offer it only to that character's page), what started it ("area") and, for a
 * recording split at the length limit, which part it is ("part", "follows": the part before's file).</li>
 * <li><b>The starting state</b> (the test fight: the boss's HP bar set before the recording began stayed unknown until it
 * changed): every varp that isn't 0 as a var line (varbit -1, the varp's whole value, as his own lines give a varp
 * change), the ground items already lying in the scene as item lines, the graphics already on tiles as gfx lines and
 * the projectiles already in flight as proj lines, each marked "init": true as his own start snapshot marks its
 * npc_spawn and obj lines.</li>
 * <li><b>An animation restarted</b> (the same animation sent again: the client puts its frame back to 0 and RuneLite
 * posts no AnimationChanged, so his files show it only in the tick lines): watched each client cycle, an anim line with
 * "restart": true when an actor's frame goes back while the animation is the same and hadn't reached its end (a loop
 * wraps only from its last frame).</li>
 * <li><b>Objects' animation changes</b> (the server animating an object already there: the client gives it a new
 * DynamicObject, and RuneLite posts nothing): the scene round the player read each tick, an obj_anim line (a new kind:
 * id, kind, anim and the tile) when an object's renderable becomes a new animated one.</li>
 * <li><b>Projectiles over in a cycle</b> (one gone before it ever moves never posts ProjectileMoved): the client's list
 * of projectiles read each client cycle too, any not seen yet written as his proj line.</li>
 * <li><b>The raids' completion lines</b> (friends-chat notifications, which his list of chat types drops): kept when they
 * are a completion or a time ("your raid is complete", "Team size", "Duration", "Personal best", "completion time",
 * "Challenge complete"), every other player's name the client knows (the scene's, the friends chat's) taken out first.</li>
 * <li><b>The length limit splits</b> rather than stops: at 5,000 ticks a part ends ("split: the length limit") and the
 * next starts at once with its own starting state.</li>
 * <li><b>Starting and ending by themselves</b>, with "Record my encounters" on and a page for the character: at a boss's
 * or a raid's area as RuneLite's Discord plugin names them (Presence.AREAS), and for the NPC ids listed in the settings
 * as his auto-record list (a listed NPC appearing or another NPC turning into one, as well as spawning); ended by the
 * kill (the game's kill or completion count line), the player's death (not in a raid, which goes on), or leaving (the
 * area, or no listed NPC, or one that turned from one, for 50 ticks). By hand from the side tab: started and stopped
 * there only.</li>
 * <li><b>An open boss area</b> (11/22/2026; Jace at the Giant Mole: "recording started when i entered moles lair ...
 * people spend hours here so probably not ideal"): a boss's area that isn't an instance starts nothing on entering; the
 * fight with its boss does (their hitsplat on it, its on them, their attacking it; BOSS_NPCS where Discord's name isn't
 * the boss's), each kill its own recording; with no leaving there, 90 s with no hitsplat on or from them ends it too.
 * And the boss they fought dying ends it with no count line (Jace: "it looks like the recording is not stopping after i
 * kill the mole": another player's hit came first, so no kill credit and no line), once they're out of combat a few
 * ticks: "killed", its end line "credit": false.</li>
 * <li><b>Every boss in one table</b> (11/22/2026, later; EncounterBosses, plugin/docs/encounter-bosses.md): each boss,
 * raid and boss-type minigame the game has, from Discord's areas, the hiscores' bosses, the cache's names and RuneLite's
 * and Dink's count lines, says how it starts (on entering; with the fight, in its open area; with its boss's fight
 * wherever it is, for those Discord has no area for; by its own rule; never) and how it ends (one kill; the last of
 * several; the last wave's line; its chest; a run's, a raid's or a delve's rules). The Inferno and the Fight Cave are one
 * recording each, wave to Zuk's or Jad's line; Barrows and the Moons of Peril run to their chest; the Dagannoth Kings
 * end with the last one fought; the Kalphite Queen's first form falling is a phase.
 * EncounterBossesTest walks every row.</li>
 * <li><b>Never in the Wilderness, a PvP area or on a PvP or Deadman world</b> (the snapshot's rule, OutsidePlugin.held):
 * none starts there, and one running stops the tick it's found there, that tick's lines never written.</li>
 * <li><b>Round four</b> (11/21/2026; ghillie's claude/outstation.md, "Encounters, round four"): a delve of Doom of
 * Mokhaiotl one recording from its first level (Doom's forms start it: no area of RuneLite's names its arena) through
 * every level's kill, window and descent, ended only by the player's death, or the claim (the game's claim script) and
 * the burrow's Leave (or the claim and out of the delve's instance); a corpse's forfeit (Araxxor's Destroy, the Royal
 * Titans' Sacrifice) as a loot line with nothing, "choice" saying which; and a pet: the game's line (a `pet` line), the
 * pet seen beside them or in the backpack (`pet_seen`), its chat line's picture, and the moment with it in.</li>
 * <li>Not his: mouse presses, clicks as he writes them (the option, the target's name, the cursor), their screen positions,
 * the interface layout and markers are never recorded (a replay doesn't need them and the page's strip would take them
 * out anyway), and there's no overlay or hotkey. Round five (11/21/2026) adds only which kind of click the game answered
 * with its cross ("walk" or "act") and where in the scene (the tile, or who by index), as a `mark` line: never the
 * cursor.</li>
 * <li>Round five (11/21/2026): each reward window as the player's client drew it (`window` and `window_close` lines: a
 * reward chest each time it opens, Doom's burrow at every level and its claim, the pet's chat line), for the replay to
 * lay over its view at that tick; a corpse's loot is the inventory's own lines, no picture.</li>
 * </ul>
 */
final class Encounters
{
	private static final Logger log = LoggerFactory.getLogger(Encounters.class);

	/** the end line's reason for a part split at the length limit (the plugin sends only the last part, the parts joined) */
	static final String SPLIT = "split: the length limit";
	/** the end line's reason for a recording at RAID_MOST (a run's starts again at once: runStopped) */
	static final String TIME_LIMIT = "the time limit";

	/** Encounter Recorder's format these files keep to */
	static final int FORMAT_VERSION = 6;
	/** ticks a part runs before the next is split off (his length limit's default: 50 minutes) */
	static final int PART_TICKS = 5000;
	/** after the kill (its count line) or the player's death, how many ticks more are kept: the death and the loot */
	static final int AFTER_KILL = 5, AFTER_DEATH = 6;
	/** after a kill with no drop yet, how long the recording waits for one (11/21/2026: the scene moment holds on the
	 *  drop landing, and a long death animation drops it past AFTER_KILL); a drop seen keeps it to AFTER_KILL past it */
	static final int DROP_WAIT = 12;
	/** an automatic recording started for listed NPCs stops this many ticks after the last of them is seen (his) */
	static final int WATCHED_GONE = 50;
	/** ticks outside the area that started it before it counts as left: in a region no area names (a raid's room the
	 *  list misses, a map loading), a raid gets longer */
	static final int LEFT_BOSS = 2, LEFT_RAID = 50;
	/** Discord's bosses that are skilling: no recording starts by itself there */
	static final Set<String> SKILLING = Collections.unmodifiableSet(new HashSet<>(java.util.Arrays.asList("Wintertodt", "Tempoross")));
	/** how far round the player objects' animations are watched, in tiles */
	static final int OBJ_RADIUS = 32;

	// ---- raids whole, and loot from a chest, a reward window or a corpse (11/21/2026, round three; ghillie's
	// claude/outstation.md, "Encounters, round three"). Jace: "it should be the whole raid when it's a raid", and "A raid
	// should record from entering through clicking the door to leave the treasure/chest room at the end of every raid".

	/** after the loot of a boss outside a raid (a chest, a reward window, a corpse looted), ticks more kept */
	static final int LOOT_AFTER = 6;
	/** a raid completed: the most it waits for the player to leave the treasure room, in ticks (30 minutes) */
	static final int RAID_AFTER = 3000;
	/** a raid's whole recording, every part, at most (three hours): a safety end */
	static final int RAID_MOST = 18000;
	/** a kill with no drop on the ground and a corpse to loot: the most it waits for the corpse to be looted or go */
	static final int CORPSE_WAIT = 300;
	/** after the click on a corpse, the ticks within which the inventory's gain is its loot */
	static final int CORPSE_TAKE = 6;
	/** Discord's raid areas that are a part of another raid (the area that started it counts them as in it): Tombs of
	 *  Amascut's treasure room, Osmumten's Burial Chamber (region 14672, beside the raid's own 14674 and 14676) */
	static final Map<String, String> RAID_PARTS = Collections.singletonMap("Osmumten's Burial Chamber", "Tombs of Amascut");
	/** Discord's raid areas that are a lobby, not a raid: no recording starts by itself there (Tombs of Amascut's, in the
	 *  Jaltevas pyramid), and walking out to one is leaving */
	static final Set<String> LOBBIES = Collections.singleton("Jaltevas Pyramid");

	/**
	 * The rewards that come in a window, as RuneLite's Loot Tracker reads them (LootTrackerPlugin.onWidgetLoaded, 1.13.7):
	 * the window's interface, the inventory the game fills with the reward, and whether it's a raid's. Read straight
	 * from the game here (WidgetLoaded and ItemContainerChanged), so the Loot Tracker needn't be on. Doom of Mokhaiotl's
	 * pile is claimed by a script, not a window (the Loot Tracker's onScriptPreFired, DOM_LOOT_CLAIM); its window is the
	 * level's end (DOM_END_LEVEL_UI), whose title names the level.
	 */
	static final class Chest
	{
		final String source;
		final int window, inv;
		final boolean raid;

		Chest(String source, int window, int inv, boolean raid)
		{
			this.source = source;
			this.window = window;
			this.inv = inv;
			this.raid = raid;
		}
	}

	static final Chest[] CHESTS = {
		new Chest("Chambers of Xeric", InterfaceID.RAIDS_REWARDS, InventoryID.RAIDS_REWARDS, true),
		new Chest("Theatre of Blood", InterfaceID.TOB_CHESTS, InventoryID.TOB_CHESTS, true),
		new Chest("Tombs of Amascut", InterfaceID.TOA_CHESTS, InventoryID.TOA_CHESTS, true),
		new Chest("The Fractured Archive", InterfaceID.TFA_CHESTS, InventoryID.TFA_CHESTS, true),
		new Chest("Barrows", InterfaceID.BARROWS_REWARD, InventoryID.TRAIL_REWARDINV, false),
		new Chest("Lunar Chest", InterfaceID.PMOON_REWARD, InventoryID.PMOON_REWARDINV, false),
		new Chest("Fortis Colosseum", InterfaceID.COLOSSEUM_REWARD_CHEST_2, InventoryID.COLOSSEUM_REWARDS, false),
		new Chest("Doom of Mokhaiotl", InterfaceID.DOM_END_LEVEL_UI, InventoryID.DOM_LOOTPILE, false),
		// (update 11, 12/06/2026, Jace: "does the clue glimpse include the clue loot interface in the gif?": the casket's
		// reward window, the clue glimpse's moment as a chest's is, the window laid over; taken only in a clue glimpse)
		new Chest("a clue casket", InterfaceID.TRAIL_REWARDSCREEN, InventoryID.TRAIL_REWARDINV, false),
	};
	/** the client script the game runs as Doom of Mokhaiotl's pile is claimed (RuneLite's ScriptID.DOM_LOOT_CLAIM) */
	static final int DOM_LOOT_CLAIM = 7928;
	/** Theatre of Blood's treasure room and lobby (the Loot Tracker's THEATRE_OF_BLOOD_REGION and _LOBBY: its chests'
	 *  window is taken only there) */
	static final int TOB_CHEST_REGION = 12867, TOB_LOBBY = 14642;
	/** a menu option that opens or loots something (a chest, a corpse): where the loot came from is what was clicked */
	static final Set<String> LOOT_OPTIONS = Collections.unmodifiableSet(new HashSet<>(java.util.Arrays.asList(
		"Open", "Search", "Loot", "Harvest", "Claim", "Take", "Take-loot", "Collect", "Grab", "Plunder",
		// (round four: the Royal Titans' third choice, their desiccated pages into the inventory, the wiki's "Take pages")
		"Take pages",
		// (11/22/2026: the Maggot King's corpse, "Maggot King Corpse": the wiki's "Open-stomach, Take-eggs")
		"Open-stomach", "Take-eggs")));
	/** a corpse's option that gives up its loot for a better chance at the pet (round four, 11/21/2026; the wiki):
	 *  Araxxor's "Destroy" (a prompt after), the Royal Titans' "Sacrifice" */
	static final Set<String> FORFEIT_OPTIONS = Collections.unmodifiableSet(new HashSet<>(java.util.Arrays.asList("Destroy", "Sacrifice")));

	// ---- round four (11/21/2026; ghillie's claude/outstation.md, "Encounters, round four"): Doom of Mokhaiotl's delve
	// whole, Araxxor's corpse harvested or destroyed, and a pet as the moment.

	/** Doom of Mokhaiotl as each of its forms (RuneLite's NpcID.DOM_BOSS, _SHIELDED, _BURROWED): no area of RuneLite's
	 *  names its arena, so one of them appearing starts a delve's recording */
	static final Set<Integer> DOOM_IDS = Collections.unmodifiableSet(new HashSet<>(java.util.Arrays.asList(
		net.runelite.api.gameval.NpcID.DOM_BOSS, net.runelite.api.gameval.NpcID.DOM_BOSS_SHIELDED,
		net.runelite.api.gameval.NpcID.DOM_BOSS_BURROWED)));
	static final String DOOM = "Doom of Mokhaiotl";
	/** a delve: ticks out of the delve's instance before it counts as left (unclaimed: a teleport out; claimed: 2) */
	static final int DELVE_OUT = 50, DELVE_LEFT = 2;
	/** the game's pet lines, as Dink's PetNotifier reads them: "You have a funny feeling like you're being followed.",
	 *  "You have a funny feeling like you would have been followed..." (one already owned), "You feel something weird
	 *  sneaking into your backpack." (a follower already out) */
	static final Pattern PET_LINE = Pattern.compile("^You (?:have a funny feeling like you|feel something weird sneaking).*");
	/** the game's lines that can name the pet a few ticks after (Dink's: the collection log's, an untradeable drop's) */
	static final Pattern PET_NAMED = Pattern.compile("^(?:New item added to your collection log|Untradeable drop): (.+?)\\s*$");
	/** ticks after a pet's line within which it appears (beside them, or in the backpack) */
	static final int PET_WAIT = 8;
	// ---- glimpses (update 10, 12/04/2026; ghillie's claude/outstation-log.md, "For update 7 (saved 11/21/2026, not
	// built): more than fights as encounters"; Jace picked the name: "glimpses"): a moment outside a fight that the
	// player ticked (a pet, a level, a collection log slot, a combat task), recorded from the game's own line for
	// GLIMPSE_TICKS (a pet's till it's seen), with its scene moment, and sent as an encounter is, marked a glimpse.
	// Never during an encounter (the encounter has it already), never in the Wilderness or PvP.
	static final String GLIMPSE_PET = "pet", GLIMPSE_LEVEL = "level", GLIMPSE_SLOT = "slot", GLIMPSE_TASK = "task";
	/** ticks a glimpse records after its line (about 4 seconds: a level's fireworks, a slot's item, a pet coming) */
	static final int GLIMPSE_TICKS = 7;
	/** the game's level-up line ("Congratulations, you've just advanced your Fishing level. You are now level 99.") */
	static final Pattern LEVEL_LINE = Pattern.compile("^Congratulations, you've just advanced your (.+?) level\\. You are now level (\\d+)\\.?.*$");
	/** the game's combat task line ("Congratulations, you've completed an elite combat task: Perfect Zulrah (2 points).") */
	static final Pattern TASK_LINE = Pattern.compile("^Congratulations, you've completed an? (easy|medium|hard|elite|master|grandmaster) combat task: (.+?)(?: \\(\\d+ points?\\))?\\.?$");
	/** the collection log's line (EncounterStrip's SLOT_LINE) */
	static final Pattern SLOT_LINE = Pattern.compile("^New item added to your collection log: (.+?)\\s*$");

	/** A game message as a glimpse: {kind, label, level (0 but for a level)}, or null for none. */
	static Object[] glimpseOf(String text)
	{
		if (text == null)
		{
			return null;
		}
		if (PET_LINE.matcher(text).matches())
		{
			return new Object[]{GLIMPSE_PET, "a pet", 0};
		}
		Matcher m = LEVEL_LINE.matcher(text);
		if (m.matches())
		{
			int level;
			try
			{
				level = Integer.parseInt(m.group(2));
			}
			catch (NumberFormatException ex)
			{
				return null;
			}
			return new Object[]{GLIMPSE_LEVEL, m.group(1) + " level " + level, level};
		}
		m = SLOT_LINE.matcher(text);
		if (m.matches())
		{
			return new Object[]{GLIMPSE_SLOT, m.group(1), 0};
		}
		m = TASK_LINE.matcher(text);
		if (m.matches())
		{
			return new Object[]{GLIMPSE_TASK, m.group(2), 0};
		}
		m = CLUE_LINE.matcher(text);
		if (m.matches())
		{
			int n = count(m.group(1));
			String tier = m.group(2).toLowerCase(java.util.Locale.ROOT);
			return n < 0 ? null : new Object[]{GLIMPSE_CLUE, tier + " clue " + n, n};
		}
		m = DIARY_LINE.matcher(text);
		if (m.matches())
		{
			return new Object[]{GLIMPSE_DIARY, m.group(1).toLowerCase(java.util.Locale.ROOT) + " " + m.group(2) + " diary", 0};
		}
		if (!NOT_A_KILL.matcher(text).matches())
		{
			m = KILL_LINE.matcher(text);
			if (!m.matches())
			{
				m = CHALLENGE_LINE.matcher(text);
			}
			if (m.matches())
			{
				int n = count(m.group(2));
				return n < 0 ? null : new Object[]{GLIMPSE_KC, m.group(1) + " kc " + n, n};
			}
		}
		return null;
	}

	/** a count as the game writes it ("1,198"), or -1 */
	private static int count(String s)
	{
		try
		{
			return Integer.parseInt(s.replace(",", ""));
		}
		catch (NumberFormatException ex)
		{
			return -1;
		}
	}
	// ---- update 11's glimpses (12/05/2026; ghillie: "maybe we could also include the option to capture a drop over a
	// certain value? kind of similar to dink's options", then "kc milestones, definitely purples, clues maybe but that
	// might overlap and send more than one if value of loot is more than threshold or you get a clog, virtual levels, or
	// just build all of them and we can subtract from there"). One moment is one recording: a second kind while a glimpse
	// records is a mark on it (a clue casket that's also a big drop and a log slot), and a kind while an encounter
	// records is a mark on the encounter (a purple, a kill count milestone, a big drop at a boss), so nothing goes up or
	// to Discord twice. A drop or a purple just after an encounter ends is the encounter's own: none (DROP_AFTER).
	static final String GLIMPSE_DROP = "drop", GLIMPSE_KC = "kc", GLIMPSE_PURPLE = "purple", GLIMPSE_CLUE = "clue",
		GLIMPSE_QUEST = "quest", GLIMPSE_DIARY = "diary", GLIMPSE_XP = "xp", GLIMPSE_DEATH = "death";
	/** ticks after an encounter ends within which a drop or a purple is taken as its own, not a glimpse */
	static final int DROP_AFTER = 10;
	/** a clue casket's reward window, as a chest's source (its loot line and its moment; CHESTS has it as written) */
	static final String CLUE_CASKET = "a clue casket";
	/** the most marks one recording carries */
	static final int MARKS_MOST = 12;
	/** the game's clue line ("You have completed 412 elite Treasure Trails.", Dink's ClueNotifier) */
	static final Pattern CLUE_LINE = Pattern.compile("^You have completed ([\\d,]+) (beginner|easy|medium|hard|elite|master) Treasure Trails?\\.?\\s*$",
		Pattern.CASE_INSENSITIVE);
	/** the clue tiers, lowest first (the setting "Clues from" counts from 1, beginner) */
	static final java.util.List<String> CLUE_TIERS = java.util.Arrays.asList("beginner", "easy", "medium", "hard", "elite", "master");
	/** a diary's tier done ("Congratulations! You have completed all of the elite tasks in the Ardougne area.", Dink's
	 *  DiaryNotifier; a message box's, and a game message's) */
	static final Pattern DIARY_LINE = Pattern.compile("^Congratulations! You have completed all of the (.+?) tasks in the (.+?) area\\b.*$");
	/** the quest scroll's title ("You have completed Dragon Slayer II!") */
	static final Pattern QUEST_TITLE = Pattern.compile("^You have completed (?:the )?(.+?)[!.]?$", Pattern.CASE_INSENSITIVE);

	/** The raids' reward chests (the Loot Tracker's names) and their purples, by item name. */
	static final Map<String, Set<String>> PURPLES;
	static
	{
		Map<String, Set<String>> p = new java.util.LinkedHashMap<>();
		p.put("Chambers of Xeric", new HashSet<>(java.util.Arrays.asList("Dexterous prayer scroll", "Arcane prayer scroll",
			"Twisted buckler", "Dragon hunter crossbow", "Dinh's bulwark", "Ancestral hat", "Ancestral robe top",
			"Ancestral robe bottom", "Dragon claws", "Elder maul", "Kodai insignia", "Twisted bow")));
		p.put("Theatre of Blood", new HashSet<>(java.util.Arrays.asList("Avernic defender hilt", "Ghrazi rapier",
			"Sanguinesti staff (uncharged)", "Justiciar faceguard", "Justiciar chestguard", "Justiciar legguards",
			"Scythe of vitur (uncharged)")));
		p.put("Tombs of Amascut", new HashSet<>(java.util.Arrays.asList("Osmumten's fang", "Lightbearer", "Elidinis' ward",
			"Masori mask", "Masori body", "Masori chaps", "Tumeken's shadow (uncharged)")));
		PURPLES = Collections.unmodifiableMap(p);
	}

	/** The purple in a raid's reward (its source as the Loot Tracker names it, its modes too: "Theatre of Blood: Hard
	 *  Mode"), or null: none, or not a raid's. */
	static String purpleOf(String source, java.util.Collection<String> items)
	{
		if (source == null || items == null)
		{
			return null;
		}
		for (Map.Entry<String, Set<String>> r : PURPLES.entrySet())
		{
			if (source.startsWith(r.getKey()))
			{
				for (String i : items)
				{
					if (i != null && r.getValue().contains(i))
					{
						return i;
					}
				}
			}
		}
		return null;
	}

	/** A quest's name from the quest scroll's title, or null. */
	static String questOf(String title)
	{
		if (title == null)
		{
			return null;
		}
		Matcher m = QUEST_TITLE.matcher(Text.removeTags(title).trim());
		return m.matches() ? m.group(1) : null;
	}

	/** What a skill's experience going from {@code was} to {@code now} reached: {level past 99, or 0; the millions of a
	 *  milestone every {@code every} million past 99 (200 at the cap), or 0}. */
	static int[] pastMax(int was, int now, int every)
	{
		int[] r = new int[2];
		if (now <= was || now < net.runelite.api.Experience.getXpForLevel(99))
		{
			return r;
		}
		int lv = Math.min(net.runelite.api.Experience.getLevelForXp(now), 126), lw = net.runelite.api.Experience.getLevelForXp(was);
		if (lv > 99 && lv > lw)
		{
			r[0] = lv;
		}
		if (every > 0)
		{
			long step = every * 1_000_000L;
			if (now / step > was / step)
			{
				r[1] = (int) (now / step * every);
			}
			if (now >= net.runelite.api.Experience.MAX_SKILL_XP && was < net.runelite.api.Experience.MAX_SKILL_XP)
			{
				r[1] = 200;
			}
		}
		return r;
	}

	/** A drop's glimpse label: the item, its count past one, and what it's worth ("Abyssal whip worth 1.4M",
	 *  "Rune arrow x 2,000 worth 380K"). */
	static String dropLabel(String item, int quantity, long worth)
	{
		return item + (quantity > 1 ? " x " + String.format(java.util.Locale.ROOT, "%,d", quantity) : "") + " worth " + coins(worth);
	}

	/** Coins as the game's stacks say them, a little finer: 950, 120K, 1.4M, 12.6M, 2.1B. */
	static String coins(long n)
	{
		if (n < 1_000)
		{
			return Long.toString(n);
		}
		if (n < 1_000_000)
		{
			return (n / 1_000) + "K";
		}
		if (n < 1_000_000_000)
		{
			return tenths(n / 100_000) + "M";
		}
		return tenths(n / 100_000_000) + "B";
	}

	private static String tenths(long t)
	{
		return t % 10 == 0 || t >= 1000 ? Long.toString(t / 10) : (t / 10) + "." + (t % 10);
	}
	/** after the click on a corpse's Destroy, the ticks within which its going is the destroying (a prompt answered) */
	static final int DESTROY_WAIT = 100;

	// ---- round six (11/21/2026; ghillie's claude/outstation.md, "Encounters, round six"): the Gauntlet, the Corrupted
	// Gauntlet and the Fortis Colosseum, each run one recording. Jace: they should "start recording upon entering the
	// instance. each one has an object to click on to enter." None of the three is a boss or raid area of Discord's (all
	// three are its minigames), so nothing started them before.

	/**
	 * A run in an instance entered by an object: its name, the region its instance is copied from (where the player
	 * stands, read as its template), whether it's a Gauntlet. The ids were read, not guessed (11/21/2026): RuneLite
	 * 1.13.7's Discord areas (MG_GAUNTLET 12127 and 7512, MG_CORRUPTED_GAUNTLET 7768, MG_FORTIS_COLOSSEUM 7216,
	 * MG_FORTIS_COLOSSEUM_LOBBY 7316) and its Screenshot plugin (GAUNTLET_REGION 7512, CORRUPTED_GAUNTLET_REGION 7768,
	 * isInsideGauntlet: an instance of either); the objects from revision 242's cache (its object definitions and map
	 * squares, read with RuneLite's cache library): the Gauntlet's way in is 37340 in the lobby (region 12127), a
	 * multiloc showing as "The Gauntlet" 36083 ("Enter") or 36084 ("Enter", "Enter-corrupted"); the Colosseum's arena is
	 * entered by "Entrance" 50751 ("Enter") in its lobby (region 7316); the arena is an instance of 7216, whose plain
	 * copy is the city's ground outside the Colosseum (its "Colosseum entrance" 50749 down to the lobby), so only an
	 * instance counts.
	 */
	static final class Run
	{
		final String name;
		final int region;
		final boolean gauntlet;

		Run(String name, int region, boolean gauntlet)
		{
			this.name = name;
			this.region = region;
			this.gauntlet = gauntlet;
		}
	}

	static final Run GAUNTLET = new Run("The Gauntlet", 7512, true);
	static final Run CORRUPTED = new Run("The Corrupted Gauntlet", 7768, true);
	static final Run COLOSSEUM = new Run("Fortis Colosseum", 7216, false);
	static final Run[] RUNS = {GAUNTLET, CORRUPTED, COLOSSEUM};
	/** the objects that take the player in (ObjectID.GAUNTLET_ENTRANCE and the two it shows as, COLOSSEUM_ENTRANCE) */
	static final Set<Integer> RUN_ENTRANCES = Collections.unmodifiableSet(new HashSet<>(java.util.Arrays.asList(
		net.runelite.api.gameval.ObjectID.GAUNTLET_ENTRANCE, net.runelite.api.gameval.ObjectID.GAUNTLET_ENTRANCE_HM_DISABLED,
		net.runelite.api.gameval.ObjectID.GAUNTLET_ENTRANCE_HM_ENABLED, net.runelite.api.gameval.ObjectID.COLOSSEUM_ENTRANCE)));
	/** the Gauntlet's reward chest in its lobby (ObjectID.GAUNTLET_CHEST, a multiloc, and GAUNTLET_CHEST_CLOSED, the one
	 *  with "Open", as it shows with a reward in it); no window: its loot goes straight into the inventory (the wiki's
	 *  Reward Chest (The Gauntlet); RuneLite's Screenshot plugin takes it as "You find some treasure in the chest!" in
	 *  region 12127, the Loot Tracker not at all), so it's taken as a corpse's is, by what the inventory gained */
	static final Set<Integer> GAUNTLET_CHESTS = Collections.unmodifiableSet(new HashSet<>(java.util.Arrays.asList(
		net.runelite.api.gameval.ObjectID.GAUNTLET_CHEST, net.runelite.api.gameval.ObjectID.GAUNTLET_CHEST_CLOSED)));
	/** the Gauntlet's lobby, where the player is sent after the Hunllef dies (or they die) and its chest stands */
	static final int GAUNTLET_LOBBY = 12127;
	/** a click on the way in counts for this many ticks: the map loading after it is the run's start */
	static final int RUN_ARMED = 50;
	/** ticks out of the run's instance (no kill, nothing claimed) before it counts as left: the teleport platform, the
	 *  barrier's Escape, an escape crystal, the Colosseum's way out */
	static final int RUN_LEFT = 5;
	/** the Hunllef killed: the most it waits for the chest (5 minutes) */
	static final int RUN_CHEST_WAIT = 500;
	/** a fight ended by its chest (Barrows' brothers, then their chest; the Moons of Peril twice this): ticks with no
	 *  hitsplat on or from the player before it's given up, for the tunnels and the walks between (11/22/2026) */
	static final int RUN_IDLE = 500;

	/** the game's kill and completion count lines ("Your Vorkath kill count is: 418.", "Your completed Chambers of Xeric
	 *  count is: 12."), as Counts reads them; the count may open with one of the game's colour macros, "@mes_hl_red@",
	 *  which Text.removeTags leaves (11/21/2026, round six: RuneLite 1.13.7's chat commands and Dink allow it; DropTracker
	 *  dates it to the game's 08/26/2026 update) */
	static final Pattern KILL_LINE = Pattern.compile("^Your (?:completed )?(.+?) (?:(?:kill|chest|completion|harvest|success) )?count is: ?(?:@[A-Za-z0-9_]+@)?([\\d,]+)\\b.*$");
	/** TzHaar-Ket-Rak's challenges' count line, which KILL_LINE's form doesn't take ("Your completion count for
	 *  TzHaar-Ket-Rak's First Challenge is: 1.", RuneLite's ChatCommandsPluginTest; its KILLCOUNT_PATTERN's "completion
	 *  count for "): its groups as KILL_LINE's (11/22/2026) */
	static final Pattern CHALLENGE_LINE = Pattern.compile("^Your completion count for (.+?) is: ?(?:@[A-Za-z0-9_]+@)?([\\d,]+)\\b.*$");
	/** the count lines that are no fight's: an agility course's laps, the Agility Arena's tickets, the herbiboar's
	 *  harvests (KILL_LINE takes them; RuneLite's chat commands and Dink tell them by these words; 11/22/2026) */
	static final Pattern NOT_A_KILL = Pattern.compile("^Your .+ (?:lap|Total Ticket|harvest) count is\\b.*$");
	/** the raids' friends-chat lines kept: a completion or a time (everything else there can be about other players) */
	static final Pattern COMPLETION = Pattern.compile("(?i)raid is complete|team size|duration|personal best|completion time|challenge complete|congratulations");

	/** what the recorder needs from the plugin */
	interface Host
	{
		/** the plugin's own folder for its files (Plugin.getPluginDirectory) */
		Filepath folder() throws IOException;

		/** whether the character logged in has an Outside page (recording needs one) */
		boolean hasPage();

		/** "Record my encounters" */
		boolean autoOn();

		/** "Players around you" */
		boolean otherPlayers();

		/** the NPC ids listed to start one */
		String npcIds();

		/** the folder's size cap, in bytes */
		long most();

		/** the plugin's version, for the header */
		String version();

		/** a recording's started, is running (its words) or stopped: the side tab's line (null: none running) */
		void recording(String words, boolean running);

		/** a recording's packed (its file name), or files changed: the side tab's list read again */
		void filesChanged(String packed);

		/** a ground item's name, colour and value as RuneLite's Ground Items plugin shows them ({text, "#rrggbb", value as a
		 *  Long}), or null; on the client's thread (11/21/2026, the scene moment's labels) */
		Object[] itemLabel(int id, int qty);

		/** a recording's ended: its file once packed ({@code packed}), why, what its scene moment is made from (null:
		 *  none, as for one stopped in the Wilderness), and whether it goes to the page by itself with "Put each encounter
		 *  on my page" on ({@link #sendsByItself}); on the client's thread (11/21/2026, "Encounters, round two") */
		void ended(String packed, EncounterScene.Taken taken, String reason, boolean byItself);

		/** an item's GE price (RuneLite's own) and high alchemy value, each, as the Ground Items plugin reads them (a
		 *  noted item's, the item it notes): {ge, ha}; on the client's thread (11/21/2026, round three) */
		long[] prices(int id);

		/** the next frame the client draws, cropped to {@code bounds} on the canvas, as PNG bytes to {@code done} (null:
		 *  none); asked on the client's thread, answered on whichever (11/21/2026, round three: the reward window as the
		 *  player saw it) */
		void picture(java.awt.Rectangle bounds, java.util.function.Consumer<byte[]> done);

		/** whether a glimpse of this kind is ticked ("Glimpses" and its kind's switch; a level from the setting's level up) */
		default boolean glimpse(String kind, int level)
		{
			return false;
		}

		/** whether a glimpse of this kind is ticked, with its words (a clue's tier, from "Clues from") */
		default boolean glimpse(String kind, int level, String what)
		{
			return glimpse(kind, level);
		}

		/** "Experience every": millions past 99 between milestones, or 0 */
		default int xpEvery()
		{
			return 0;
		}
	}

	private final Client client;
	private final net.runelite.client.callback.ClientThread clientThread;
	private final Gson gson;
	private final Host host;

	/** a server silent this many client cycles (20 ms each) before the login screen dropped them: they didn't log out
	 *  (the client itself gives up at 750, 15 s) */
	static final int LOST_CYCLES = 500;
	/** the client's cycle at the last game tick (-1: none since the login), for lostLine */
	private int lastTickCycle = -1;
	/** the longest this recording's map read or split has held the client's thread, in ms */
	private long longestMs;

	private volatile EncounterFiles.Writer recording;
	/** the recording's scene, for its moment (11/21/2026; EncounterScene): its frames kept on this thread */
	private EncounterScene scene;
	/** recordings stopped but still being packed: closing the client waits for them */
	private final Set<EncounterFiles.Writer> finishing = ConcurrentHashMap.newKeySet();
	private final Set<Integer> definedNpcs = new HashSet<>();
	private final Set<Integer> definedObjects = new HashSet<>();
	private final Set<Integer> definedItems = new HashSet<>();
	private final Map<Actor, Integer> moveSets = new WeakHashMap<>();
	private final Set<Projectile> seenProjectiles = Collections.newSetFromMap(new WeakHashMap<>());
	private boolean players;
	private boolean bankPinOpen;
	private boolean sceneDirty;
	private LocalPoint lastDestination;
	/** each actor's animation and frame at the last client cycle (anim << 32 | frame), for restarts */
	private final Map<Actor, Long> lastFrames = new WeakHashMap<>();
	/** each animated object's renderable at the last look, by its hash and floor; objects spawned this tick */
	private final Map<Long, Renderable> animated = new HashMap<>();
	private final Set<Long> spawnedThisTick = new HashSet<>();

	// (what started the recording running, and how it's to end)
	private boolean automatic;
	private Presence.Area area;
	private Set<Integer> watchedIds = Collections.emptySet();
	/** NPC indices that were a listed NPC, so one turning into another form still counts */
	private final Set<Integer> watchedIndices = new HashSet<>();
	private int sinceWatched, outside;
	/** the tick the recording ends on (the kill, a death), and why; -1 none due */
	private int endAt = -1;
	private String endWhy;
	/** (11/22/2026) the area's boss NPCs the player fought (their indices), the tick (the whole recording's) one of them
	 *  died with no count line yet and its name, the last hitsplat on or from the player, and a kill ended without the
	 *  count line (no kill credit: the end line's "credit": false) */
	private final Set<Integer> bossFought = new HashSet<>();
	private int bossDeadAt = -1, bossDeadIndex = -1, lastFight = -1;
	/** (11/22/2026) a boss's own place (no area of Discord's): the tick (the whole recording's) one of its NPCs was last
	 *  in sight */
	private int bossSeenAt;
	private String bossDeadName;
	private boolean noCredit;
	private String label;
	private int part;
	// (between recordings: the area last stood in; one stopped by hand there, or ended by its kill, waits)
	private Presence.Area lastArea;
	private Presence.Area handStopped;
	private Presence.Area afterKill;
	// (update 8, trips, 11/23/2026; Jace: "People consider instances with bosses that respawn a 'trip' with multiple kills
	// in succession over a period of 1-3 hours"; plugin/docs/hub-submission.md, "Trips"): each kill its own recording,
	// the next begun as the last ends while they stay in a boss's instance, so played end to end a trip is whole; each
	// carries the trip's id and its number in it (the header's "trip", "tripNo"), and the one a trip ends with says how
	// ("tripEnd" in its end line: left, died, logged out...). Null: no trip going.
	private String tripId;
	private int tripNo;
	private Presence.Area tripArea;
	/** the region the trip began in (an instance's template's): where a boss with no area of Discord's (the Mad Angel,
	 *  Brutus, the King Black Dragon...) has its trip go on; 11/28/2026, Jace at the Mad Angel on update 8's build: "each
	 *  kill is still separated and not 'one trip'" (bossArea() is null there, so no kill went on) */
	private int tripRegion = -1;
	// (visits, 11/28/2026, Jace: "the meta strategy for killing the Corporeal Beast is to teleport in, lower his defence,
	// and then teleport out, and repeat this many times ... How can we make it so these short trips don't spam someone's
	// profile?"): a recording at a boss outside an instance that ends with the player leaving it alive keeps a trip open,
	// and the next at the same boss within VISIT_GAP_MS joins it, the kill too; the page shows the run as one tile in
	// visits. Its id starts "visit" (newVisitId), so the page knows it from a trip of kills.
	static final long VISIT_GAP_MS = 10 * 60_000L;
	private String visitTrip;
	private int visitNo;
	private Presence.Area visitArea;
	private long visitLeftMs;
	/** the area the recording going on began in (null: none's going on, or it began in none), and whether it began in an
	 *  instance (asked as it ends, the player may have left it: a walk out of Vorkath's isn't a visit) */
	private Presence.Area recArea;
	private boolean recInstance;
	private int tickNow;
	// (round three, 11/21/2026: a raid whole and its loot)
	/** the ticks of the parts before this one (the scene counts the whole recording's ticks) */
	private int partBase;
	/** the tick (the whole recording's) a raid's completion line came, or -1 */
	private int raidDone = -1;
	/** (round eight) the raid's over for the player (RAID_OVER_LINE): the first ticks out end it */
	private boolean raidOver;
	/** the loot written this recording, by source (one each: the window's opened again, an item taken, makes none) */
	private final Set<String> looted = new HashSet<>();
	/** a reward window open with its inventory still empty: written when the inventory fills, a few ticks at most */
	private Chest waitingFor;
	private int waitingUntil;
	/** what the player last chose to open or loot (a menu option on an object or an NPC: never written, only its place
	 *  kept for the loot line): its tile, floor, id, kind ("obj" or "npc"), name, NPC index, and the tick */
	private LocalPoint clickedAt;
	private int clickedPlane, clickedId, clickedIndex = -1, clickedTick = -1000;
	private String clickedKind, clickedName, clickedOption;
	/** the inventory as it was, item by item (id to count), for a corpse's loot (what it gained after the click) */
	private Map<Integer, Long> invBefore = new HashMap<>();
	/** the inventory and the worn equipment at the click on a corpse, then as of each change after it: what a change
	 *  gained is worked out against them (corpseLoot) */
	private Map<Integer, Long> invSeen = new HashMap<>(), wornSeen = new HashMap<>();
	/** the windows being taken as the client draws them (their `window` lines and the moment's picture; round five),
	 *  their pictures as they come back from the frame, and those written and still open (for their `window_close`) */
	private final List<Shot> shots = new ArrayList<>();
	private final java.util.concurrent.ConcurrentLinkedQueue<Shot> shotsTaken = new java.util.concurrent.ConcurrentLinkedQueue<>();
	private final List<Shot> shown = new ArrayList<>();
	private int shotNo;
	/** a boss's corpse waiting to be looted (its name; the kill's tick), or null */
	private String corpseOf;
	private int corpseSince;
	// (round four, 11/21/2026)
	/** a delve of Doom of Mokhaiotl: one recording from its first level to the death, or the claim and the leaving */
	private boolean delve, delveClaimed;
	/** ticks out of an instance in a delve; the tick the burrow's Leave was pressed (-1 not) */
	private int delveOut, delveLeave = -1;
	/** a delve stopped by hand: none starts again till they're out of its instance */
	private boolean delveStopped;
	/** a pet's line came (its tick, -1 none) and it's still to be seen: the follower that was out before it (its index,
	 *  -1 none), the inventory as it was */
	private int petAt = -1;
	private boolean petWaiting;
	private int followerBefore = -1;
	private Map<Integer, Long> invAtPet = new HashMap<>();
	/** the pet's chat line, its picture to be taken (round four: as the reward window's) */
	private EncounterScene.Window petChat;
	/** Destroy chosen on a corpse: its NPC index and the tick (-1 none), the inventory then */
	private int destroyIndex = -1, destroyTick = -1;
	private String destroyName;
	private int destroyId;
	private Map<Integer, Long> invAtDestroy = new HashMap<>();
	// (round six, 11/21/2026)
	/** the run this recording is (the Gauntlet, the Corrupted Gauntlet, the Colosseum), or null */
	private Run run;
	/** the way in clicked (the run it leads to by the option, and the tick, between recordings), or null */
	private Run armed;
	private int armedAt = -1000;
	/** the run's kill (the Hunllef's count line or its death; Sol Heredit's count line), the whole recording's tick, or -1 */
	private int runKill = -1;
	/** ticks out of the run's instance */
	private int runOut;
	/** a run ended (or stopped by hand): none starts again till they're out of its instance */
	private boolean runStopped;
	/** a "Record now" named after a place no boss is of (Zul-Andra, the Sisterhood Sanctuary): renamed after the first
	 *  boss's area it reaches or the first boss of a place of its own that fights them (update 11, 12/05/2026) */
	private boolean placeLabel;
	/** the glimpse this recording is (its kind), or null; the glimpse asked for by the next start(); its end's tick */
	private String glimpse, glimpseNext;
	private int glimpseEnd = -1;
	/** the game's tick an encounter (not a glimpse) last ended at, or -1 */
	private int encounterEnded = -1;
	/** each skill's experience last seen (a level past 99 or a milestone is one it passed since) */
	private final Map<Skill, Integer> xpSeen = new java.util.EnumMap<>(Skill.class);
	/** the marks on the recording running (kind and words), and the glimpse's own words */
	private final Set<String> marks = new HashSet<>();
	private String glimpseWhat;

	Encounters(Client client, net.runelite.client.callback.ClientThread clientThread, Gson gson, Host host)
	{
		this.client = client;
		this.clientThread = clientThread;
		this.gson = gson;
		this.host = host;
	}

	boolean running()
	{
		return recording != null;
	}

	/** the file being written now, or null */
	String writing()
	{
		EncounterFiles.Writer r = recording;
		return r == null ? null : r.fileName();
	}

	/** the files being written or packed (the size cap and the side tab's ✕ leave them alone) */
	Set<String> busy()
	{
		Set<String> s = new HashSet<>();
		EncounterFiles.Writer r = recording;
		if (r != null)
		{
			s.add(r.fileName());
		}
		for (EncounterFiles.Writer f : finishing)
		{
			s.add(f.fileName());
		}
		return s;
	}

	/** the packing still under way (closing the client waits for it) */
	List<Future<?>> packing()
	{
		List<Future<?>> l = new ArrayList<>();
		for (EncounterFiles.Writer f : finishing)
		{
			if (f.finished() != null)
			{
				l.add(f.finished());
			}
		}
		return l;
	}

	// ---- starting and stopping (the client's thread)

	/** "Record now" (the side tab, on the client's thread): a recording by hand, named after where they are. Returns why
	 *  not, or null. */
	String startByHand()
	{
		if (recording != null)
		{
			return null;
		}
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return "log in first";
		}
		if (danger())
		{
			return "never in the Wilderness, a PvP area or on a PvP world";
		}
		handStopped = null;
		start(unnamedLabel(), false, null, Collections.emptySet(), 1, null, null, 0);
		Presence.Area at = here();
		placeLabel = at != null && recordedArea(at) == null;
		return null;
	}

	/** "Stop" (the side tab): the recording running stopped; one started by an area doesn't start again till they've
	 *  left it. */
	void stopByHand()
	{
		if (recording != null)
		{
			if (automatic && area != null)
			{
				handStopped = area;
			}
			stop("stopped by hand", false);
		}
	}

	/** The plugin's off, or the client's closing: the recording stops. */
	void shutDown(String why)
	{
		if (recording != null)
		{
			stop(why, false);
		}
	}

	/** A new recording; for the next part of one split at the length limit, {@code keep} is its scene (its frames and
	 *  anchors go on: the moment is the whole recording's) and {@code base} the ticks of the parts before. */
	private void start(String name, boolean auto, Presence.Area at, Set<Integer> watched, int partNo, String follows,
		EncounterScene keep, int base)
	{
		if (name == null || name.trim().isEmpty())
		{
			name = unnamedLabel();
		}
		label = name;
		placeLabel = false;
		relabelled = null;
		automatic = auto;
		area = at;
		watchedIds = watched;
		watchedIndices.clear();
		sinceWatched = 0;
		outside = 0;
		endAt = -1;
		endWhy = null;
		part = partNo;
		partBase = base;
		if (keep == null)
		{
			// (a new encounter: nothing of the last one's raid or loot)
			longestMs = 0;
			raidDone = -1;
			raidOver = false;
			looted.clear();
			// (and the last click with it: the tick count starts again at 0, so a click left from the last fight read as
			// one a few ticks ago, and the next fight's first potion drunk as its corpse's loot. 11/25/2026, Jace of
			// BigSneezi's Araxxor kills: "dragonwarhammer is showing up as his loot")
			clickedKind = null;
			clickedOption = null;
			clickedAt = null;
			clickedTick = -1000;
			corpseOf = null;
			waitingFor = null;
			delve = false;
			delveClaimed = false;
			delveOut = 0;
			delveLeave = -1;
			petAt = -1;
			petWaiting = false;
			petChat = null;
			destroyIndex = -1;
			destroyTick = -1;
			runKill = -1;
			runOut = 0;
			bossFought.clear();
			bossDeadAt = -1;
			bossDeadIndex = -1;
			bossDeadName = null;
			lastFight = -1;
			bossSeenAt = 0;
			noCredit = false;
			shots.clear();
			shotsTaken.clear();
			shown.clear();
			shotNo = 0;
		}
		recording = new EncounterFiles.Writer(gson, () -> host.folder().joinSegment("encounters"), name, LocalDateTime.now());
		scene = keep != null ? keep : new EncounterScene(client, host::itemLabel, host.otherPlayers(), name);
		definedNpcs.clear();
		definedObjects.clear();
		definedItems.clear();
		moveSets.clear();
		lastFrames.clear();
		// Fixed for the whole recording, so a file never switches halfway between with and without players
		players = host.otherPlayers();
		seenProjectiles.clear();
		lastDestination = null;

		JsonObject header = emit("header");
		header.addProperty("format", FORMAT_VERSION);
		header.addProperty("label", name);
		header.addProperty("automatic", auto);
		header.addProperty("revision", client.getRevision());
		header.addProperty("world", client.getWorld());
		JsonArray worldTypes = new JsonArray();
		client.getWorldType().forEach(type -> worldTypes.add(type.name()));
		header.add("worldTypes", worldTypes);
		header.addProperty("startedMs", System.currentTimeMillis());
		header.addProperty("startTick", client.getTickCount());
		header.addProperty("otherPlayers", players);
		header.addProperty("playerNames", true);
		header.addProperty("localChat", true);
		header.addProperty("sceneLayout", true);
		header.addProperty("vars", true);
		header.addProperty("canvasW", client.getCanvasWidth());
		header.addProperty("canvasH", client.getCanvasHeight());
		header.addProperty("resized", client.isResized());
		// (Outside's own fields)
		header.addProperty("recorder", "outside");
		header.addProperty("recorderVersion", host.version());
		Player me = client.getLocalPlayer();
		if (me != null && me.getName() != null)
		{
			header.addProperty("player", Text.removeTags(me.getName()).replace(' ', ' '));
		}
		if (at != null)
		{
			header.addProperty("area", at.name);
		}
		else if (run != null)
		{
			// (a run's: its own name, as the area is a boss's; round six)
			header.addProperty("area", run.name);
		}
		glimpse = glimpseNext;
		glimpseNext = null;
		marks.clear();
		glimpseWhat = glimpse != null ? label : null;
		if (glimpse != null)
		{
			header.addProperty("glimpse", glimpse);
		}
		if (partNo > 1)
		{
			header.addProperty("part", partNo);
			header.addProperty("follows", follows);
		}
		// (a trip: the next of one going on, or a new one in a boss's instance; a part past the length limit is the same
		// recording, so the same number)
		if (keep == null)
		{
			recArea = at;
			recInstance = instance();
			if (tripId == null && auto && visitJoins(visitTrip, visitArea, visitLeftMs, at, System.currentTimeMillis()))
			{
				// (back at the boss left alive a little while ago: the next visit of its run)
				tripId = visitTrip;
				tripNo = visitNo + 1;
				tripArea = at;
				visitTrip = null;
			}
			else if (tripId != null && auto && sameArea(at, tripArea))
			{
				tripNo++;
			}
			else if (auto && tripPlace(at))
			{
				tripId = newTripId();
				tripNo = 1;
				tripArea = at;
				tripRegion = hereRegion();
			}
			else
			{
				tripId = null;
			}
		}
		if (tripId != null)
		{
			header.addProperty("trip", tripId);
			header.addProperty("tripNo", tripNo);
		}

		if (client.getGameState() == GameState.LOGGED_IN)
		{
			startingState();
		}
		log.debug("outside: encounter {} started", recording.fileName());
		host.recording(words(), true);
	}

	/** What the game is as the recording begins: his start snapshot, then Outside's starting state. */
	private void startingState()
	{
		dumpScene();
		WorldView wv = client.getTopLevelWorldView();
		for (NPC npc : wv.npcs())
		{
			npcSpawned(npc, true);
		}
		if (client.getLocalPlayer() != null)
		{
			look(client.getLocalPlayer());
		}
		if (players)
		{
			for (Player player : wv.players())
			{
				if (player != client.getLocalPlayer())
				{
					JsonObject spawn = emit("player_spawn");
					spawn.add("who", EncounterSnap.ref(client, player));
					nameOf(spawn, player);
					look(player);
				}
			}
		}
		emit("ui_tab").addProperty("tab", client.getVarcIntValue(VarClientID.TOPLEVEL_PANEL));
		containers(client.getItemContainer(InventoryID.INV), "inv");
		containers(client.getItemContainer(InventoryID.WORN), "worn");
		invBefore = counts(client.getItemContainer(InventoryID.INV));
		for (Skill skill : Skill.values())
		{
			JsonObject s = emit("stat");
			s.addProperty("skill", skill.name());
			s.addProperty("xp", client.getSkillExperience(skill));
			s.addProperty("level", client.getRealSkillLevel(skill));
			s.addProperty("boosted", client.getBoostedSkillLevel(skill));
		}
		// (Outside's: the varps already set, as var lines of a whole varp)
		if (!bankPinShowing())
		{
			int[] varps = client.getVarps();
			for (int i = 0; varps != null && i < varps.length; i++)
			{
				if (varps[i] != 0)
				{
					JsonObject v = emit("var");
					v.addProperty("varp", i);
					v.addProperty("varbit", -1);
					v.addProperty("value", varps[i]);
					v.addProperty("init", true);
				}
			}
		}
		// (the ground items already lying in the scene, as his item lines)
		Scene scene = wv.getScene();
		Tile[][][] tiles = scene.getTiles();
		for (Tile[][] plane : tiles)
		{
			for (Tile[] column : plane)
			{
				for (Tile tile : column)
				{
					List<TileItem> items = tile == null ? null : tile.getGroundItems();
					if (items == null)
					{
						continue;
					}
					for (TileItem item : items)
					{
						defineItem(item.getId());
						JsonObject line = emit("item");
						line.addProperty("id", item.getId());
						line.addProperty("qty", item.getQuantity());
						EncounterSnap.tile(line, wv, tile.getLocalLocation(), tile.getPlane());
						line.addProperty("init", true);
					}
				}
			}
		}
		// (the graphics already on tiles, and the projectiles already in flight)
		for (GraphicsObject gfx : wv.getGraphicsObjects())
		{
			if (!gfx.finished())
			{
				gfxLine(gfx).addProperty("init", true);
			}
		}
		for (Projectile proj : client.getProjectiles())
		{
			if (seenProjectiles.add(proj))
			{
				JsonObject line = emit("proj");
				EncounterSnap.projectile(line, client, wv, proj);
				line.addProperty("init", true);
			}
		}
		// (each animated object as it is now, so only a change from here is written)
		animated.clear();
		scanObjects(false);
	}

	/**
	 * Stops the recording: its end line, then it's closed and packed on its own thread. {@code dropTick}: the lines of
	 * the tick under way never written (somewhere dangerous).
	 */
	private void stop(String reason, boolean dropTick)
	{
		stop(reason, dropTick, false);
	}

	/**
	 * Whether a recording that ended so goes to the page by itself, with "Put each encounter on my page" on (11/22/2026,
	 * Jace: "upload by itself only when the fight had a result"; "i would consider teleporting out when the boss is alive
	 * a failure"). A result: a kill (with credit or without), a completion, a chest looted or claimed, the player's death,
	 * a run failed, and leaving once they'd fought (any hitsplat on them or by them in it: a teleport out with the boss
	 * up). Not one: the open area's quiet ("the fight stopped"), leaving before any fight (an instance walked into and
	 * out of), watched NPCs gone, the three-hour limit, logging out or hopping, the client closed, the plugin turned off.
	 * One started by hand (Record now) goes however it ended: they chose to record it. Never from anywhere dangerous.
	 * Every recording stays on the computer either way, for Put on my page.
	 */
	static boolean sendsByItself(String reason, boolean automatic, boolean fought)
	{
		if (reason == null || "the Wilderness or PvP".equals(reason) || SPLIT.equals(reason))
		{
			return false;
		}
		if (!automatic)
		{
			return true;
		}
		switch (reason)
		{
			case "killed":
			case "completed":
			case "looted":
			case "claimed":
			case "died":
			case "failed":
			case "stopped by hand":
			case "glimpsed":
				return true;
			case "left":
			// (12/05/2026, Goji Berries' Colosseum run: two hours waiting before Sol, and it never reached his page; the time
			// limit's end stayed on his computer. Every fight goes up: one cut off by the time limit or a logout goes as a
			// leaving does, once fought)
			case TIME_LIMIT:
			case "logged out or hopped":
				return fought;
			default:
				return false;
		}
	}

	/** {@code split}: the part ends at the length limit and the next goes on (its scene kept, no moment yet, and nothing
	 *  sent: the parts go up joined, as one, once the last has ended; EncounterShelf.prepare). */
	private void stop(String reason, boolean dropTick, boolean split)
	{
		EncounterFiles.Writer stopped = recording;
		if (dropTick)
		{
			stopped.dropPending();
		}
		JsonObject end = emit("end");
		end.addProperty("reason", reason);
		if (noCredit && "killed".equals(reason))
		{
			// (the boss died with no count line: another player's kill credit; 11/22/2026)
			end.addProperty("credit", false);
		}
		end.addProperty("ticks", stopped.ticks());
		end.addProperty("endedMs", System.currentTimeMillis());
		if (relabelled != null)
		{
			// (the header's place, renamed for the boss it turned out to be: EncounterStrip reads it over the header's)
			end.addProperty("label", relabelled);
		}
		// (a trip ends with this one, unless it's a kill with the next to begin at once, or a part at the length limit)
		boolean tripGoesOn = tripId != null && (split || tripGoesOn(reason));
		// (a visit: left alive at a boss outside an instance; its trip stays open for the next, VISIT_GAP_MS)
		boolean visit = !split && !dropTick && automatic && "left".equals(reason) && !recInstance && visitPlace(recArea);
		if (visit && tripId == null)
		{
			// (the run's first: its trip given at its end, as its header was written before anyone knew)
			tripId = newVisitId();
			tripNo = 1;
			tripArea = recArea;
			end.addProperty("trip", tripId);
			end.addProperty("tripNo", tripNo);
		}
		if (tripId != null && !tripGoesOn && !visit)
		{
			end.addProperty("tripEnd", reason);
		}
		if (visit)
		{
			visitTrip = tripId;
			visitNo = tripNo;
			visitArea = recArea;
			visitLeftMs = System.currentTimeMillis();
		}
		else if (!split && !"glimpsed".equals(reason))
		{
			// (a glimpse between a run's visits leaves the run as it was)
			visitTrip = null;
		}
		// (its scene moment's makings: nothing from anywhere dangerous; the rest built on the plugin's moment thread)
		EncounterScene.Taken taken = null;
		if (scene != null && !dropTick && !split)
		{
			try
			{
				taken = scene.finish(partBase + stopped.ticks() - 1);
			}
			catch (RuntimeException e)
			{
				log.warn("outside: the encounter's scene couldn't be taken", e);
				taken = EncounterScene.none("its scene couldn't be taken: " + e);
			}
		}
		else if (!dropTick && !split)
		{
			taken = EncounterScene.none("no scene was taken");
		}
		if (taken != null && taken.none != null)
		{
			// (round eight: the upload says why, and the owner's page makes one from the recording when it can)
			log.info("outside: encounter {} has no scene moment: {}", stopped.fileName(), taken.none);
		}
		else if (taken != null && taken.cutFrom >= 0)
		{
			log.info("outside: encounter {}'s moment cut at a map load to ticks {}-{}", stopped.fileName(), taken.cutFrom, taken.cutTo);
		}
		if (!split)
		{
			scene = null;
			// (a delve ended, however: Doom's forms still about while the player falls or leaves start none again till
			// they're out of its instance; round four)
			if (delve)
			{
				delveStopped = true;
			}
			// (a run ended, however: none starts again till they're out of its instance; round six. Except at the time
			// limit: the run's still going, so the next tick starts its next recording and the rest of it (Sol Heredit's
			// fight, 12/05/2026) is kept too)
			if (run != null)
			{
				runStopped = !TIME_LIMIT.equals(reason);
				run = null;
			}
		}
		host.ended(stopped.fileName() + EncounterFiles.EXT, taken, reason, !split && (sendsByItself(reason, automatic, lastFight >= 0)
			|| tripTail(reason, tripId != null && !visit ? tripNo : 0)));
		if (!tripGoesOn)
		{
			tripId = null;
		}
		finishing.add(stopped);
		if (glimpse == null)
		{
			encounterEnded = client.getTickCount();
		}
		recording = null;
		stopped.close(packed ->
		{
			finishing.remove(stopped);
			host.filesChanged(packed);
		});
		log.debug("outside: encounter {} stopped: {}", stopped.fileName(), reason);
		host.recording(null, false);
	}

	private void worked(long fromNanos)
	{
		longestMs = Math.max(longestMs, (System.nanoTime() - fromNanos) / 1_000_000);
	}

	/** A part at the length limit ended, and the next begun at once (Outside's: his stops there). */
	private void split()
	{
		// (the part before as it'll be once packed, a moment from now)
		String follows = recording.fileName() + EncounterFiles.EXT;
		boolean auto = automatic;
		Presence.Area at = area;
		Set<Integer> watched = watchedIds;
		Set<Integer> indices = new HashSet<>(watchedIndices);
		String name = label;
		int next = part + 1;
		int base = partBase + recording.ticks();
		EncounterScene kept = scene;
		stop(SPLIT, false, true);
		start(name, auto, at, watched, next, follows, kept, base);
		watchedIndices.addAll(indices);
	}

	private String words()
	{
		EncounterFiles.Writer r = recording;
		if (r == null)
		{
			return null;
		}
		int s = r.ticks() * 6 / 10;
		return String.format("%s%s · %d:%02d · %,d KB%s", label, part > 1 ? " (part " + part + ")" : "", s / 60, s % 60,
			r.bytesWritten() / 1024, r.hasFailed() ? " · writing failed: see the client's log" : "");
	}

	// ---- where they are

	/** In the Wilderness, a PvP area, or on a PvP or Deadman world (OutsidePlugin.held, the snapshot's rule). */
	private boolean danger()
	{
		Player me = client.getLocalPlayer();
		WorldPoint at = OutsidePlugin.here(client, me);
		int x = at == null ? -1 : at.getX(), y = at == null ? -1 : at.getY(), region = at == null ? -1 : at.getRegionID();
		EnumSet<WorldType> types = client.getWorldType();
		boolean pvpWorld = WorldType.isPvpWorld(types) || types.contains(WorldType.DEADMAN);
		boolean wild = OutsidePlugin.wilderness(x, y, client.getVarbitValue(VarbitID.INSIDE_WILDERNESS) == 1);
		boolean pvpArea = OutsidePlugin.pvpArea(x, y, region, client.getVarbitValue(VarbitID.PVP_AREA_CLIENT) == 1);
		return OutsidePlugin.held(pvpWorld, wild, pvpArea);
	}

	/** The boss's or raid's area they stand in, as Discord names it (an instance's by its template), or null; not the
	 *  skilling bosses Discord lists with the rest, where a recording would run as long as they skill. */
	private Presence.Area bossArea()
	{
		return recordedArea(here());
	}

	/**
	 * Whether an area of Discord's is one a recording starts at by itself (11/22/2026, the table, EncounterBosses): a boss's
	 * or a raid's, and the minigames that are a boss fight (Barrows, the Inferno, the Fight Cave); not the skilling bosses,
	 * a lobby, a raid's part, or a run's minigame (the Gauntlets and the Colosseum start by their own rule). The area, or
	 * null.
	 */
	static Presence.Area recordedArea(Presence.Area a)
	{
		EncounterBosses.Boss b = EncounterBosses.forArea(a);
		return b != null && b.area != null && b.start != EncounterBosses.Start.NEVER && b.start != EncounterBosses.Start.OWN
			&& !SKILLING.contains(a.name) && !LOBBIES.contains(a.name) && !RAID_PARTS.containsKey(a.name) ? a : null;
	}

	/** Whether where they are ({@code now}) is the area a recording started at: the same, one of the same name, or a part
	 *  of it (Tombs of Amascut's treasure room). */
	static boolean sameArea(Presence.Area now, Presence.Area area)
	{
		return now != null && area != null && (now == area || now.name.equals(area.name) || area.name.equals(RAID_PARTS.get(now.name)));
	}

	/** The raid they're in, for the recording's endings: the one that started it, else the raid they stand in (a part of
	 *  one as the raid itself; a lobby isn't one), or null. */
	private Presence.Area raidArea()
	{
		if (area != null)
		{
			return Presence.RAID.equals(area.kind) ? area : null;
		}
		Presence.Area h = here();
		return h != null && Presence.RAID.equals(h.kind) && !LOBBIES.contains(h.name) ? h : null;
	}

	/** Whether a count line in a raid is the raid's own completion ("Your completed Chambers of Xeric count is: 12."),
	 *  not a boss's inside it. */
	static boolean raidCompletion(String text, String counted, String raid)
	{
		if (text != null && text.startsWith("Your completed "))
		{
			return true;
		}
		String c = counted == null ? "" : counted.toLowerCase().replaceFirst("^the ", "");
		String r = raid == null ? "" : raid.toLowerCase().replaceFirst("^the ", "");
		return !c.isEmpty() && !r.isEmpty() && (c.contains(r) || r.contains(c));
	}

	private Presence.Area here()
	{
		Player me = client.getLocalPlayer();
		WorldPoint at = OutsidePlugin.here(client, me);
		WorldView wv = client.getTopLevelWorldView();
		return at == null ? null : areaAt(at.getRegionID(), at.getPlane(), wv != null && wv.isInstance());
	}

	/**
	 * A raid's rooms Discord's list misses (11/21/2026, round eight; Jace: "Sometimes it also seems like the plugin doesn't
	 * start automatically recording when I enter the fractured archive", and his raids came up in two halves): the
	 * Fractured Archive's first room (the Archive Guardian's) and its Nexus between the bosses are one instanced region,
	 * 16471 (WorldPoint.fromLocalInstance's template; his recordings' scene lines), which RuneLite's Discord plugin
	 * (DiscordGameEventType.RAIDS_THE_FRACTURED_ARCHIVE, 1.13.7: 16214, 16726, 16215, 16727, 16216, 16728, 16472, 16474)
	 * doesn't name. So entering the raid started nothing until the second boss's room, and a wait at the Nexus past
	 * LEFT_RAID's 50 ticks (the Quartermaster's shop) ended it as "left", the rest a recording of its own. Counted only in
	 * an instance (the region's own ground outside one is the raid's lobby's neighbour). Each maps to a region of the raid
	 * Discord does name.
	 */
	static final Map<Integer, Integer> RAID_ROOMS = Collections.singletonMap(16471, 16214);

	/** The area for a region (its template's in an instance), Discord's or a raid's room it misses (RAID_ROOMS). */
	static Presence.Area areaAt(int region, int plane, boolean instance)
	{
		Presence.Area a = Presence.area(region, plane);
		if (a == null && instance && RAID_ROOMS.containsKey(region))
		{
			a = Presence.area(RAID_ROOMS.get(region), plane);
		}
		return a;
	}

	/**
	 * Whether the game itself says the player is still in a raid (11/21/2026, round eight), wherever it's put them: a
	 * raid's own state, as RuneLite's plugins read it. Chambers of Xeric's RAIDS_CLIENT_INDUNGEON (the Raids plugin's
	 * Varbits.IN_RAID) is 1 inside; Theatre of Blood's TOB_CLIENT_PARTYSTATUS (Varbits.THEATRE_OF_BLOOD) is 2 inside and
	 * 3 dead and spectating. Tombs of Amascut and the Fractured Archive have no such state in RuneLite: a dead raider stays
	 * in the room's instance, spectating, until the room ends, then goes on with the party (his files: "You will respawn
	 * when your party completes or fails the challenge", the Nexus next), which the regions cover.
	 */
	private boolean raidSays(Presence.Area raid)
	{
		if (raid == null)
		{
			return false;
		}
		switch (raid.name)
		{
			case "Chambers of Xeric":
				return client.getVarbitValue(VarbitID.RAIDS_CLIENT_INDUNGEON) == 1;
			case "Theatre of Blood":
				int st = client.getVarbitValue(VarbitID.TOB_CLIENT_PARTYSTATUS);
				return st == 2 || st == 3;
			default:
				return false;
		}
	}

	/** The game's lines that end a raid for the player while the party may go on without them (11/21/2026, round eight;
	 *  his Fractured Archive files): every raider dead ("You failed to survive the Fractured Archive."), or one put out of
	 *  it ("You were unable to rejoin your party."). The first ticks out of the raid after one is the end. */
	static final Pattern RAID_OVER_LINE = Pattern.compile("^(?:You failed to survive the .+\\.|You were unable to rejoin your party\\.)$");

	/**
	 * A name for a recording: the area they're in, as Discord names it, or else the highest-level NPC around (usually the
	 * boss), or else the nearest NPC; empty if there's none of those ("session"). (His names a place from his own copy of
	 * the Discord plugin's list; this one is Presence's.)
	 */
	private String unnamedLabel()
	{
		Player me = client.getLocalPlayer();
		WorldView wv = client.getTopLevelWorldView();
		if (me == null || wv == null)
		{
			return "";
		}
		Presence.Area a = here();
		if (a != null)
		{
			return a.name;
		}
		NPC strongest = null;
		NPC nearest = null;
		int nearestDistance = Integer.MAX_VALUE;
		for (NPC npc : wv.npcs())
		{
			String name = npc.getName();
			if (name == null || name.equals("null"))
			{
				continue;
			}
			if (npc.getCombatLevel() > 0 && (strongest == null || npc.getCombatLevel() > strongest.getCombatLevel()))
			{
				strongest = npc;
			}
			int distance = npc.getWorldLocation().distanceTo(me.getWorldLocation());
			if (distance < nearestDistance)
			{
				nearest = npc;
				nearestDistance = distance;
			}
		}
		NPC named = strongest != null ? strongest : nearest;
		return named == null ? "" : Text.removeTags(named.getName());
	}

	static Set<Integer> parseIds(String text)
	{
		Set<Integer> ids = new HashSet<>();
		for (String part : Text.fromCSV(text == null ? "" : text))
		{
			try
			{
				ids.add(Integer.parseInt(part.trim()));
			}
			catch (NumberFormatException e)
			{
				// (not a number: left out)
			}
		}
		return Collections.unmodifiableSet(ids);
	}

	/** May one start by itself now: switched on, a page, logged in, nowhere dangerous. */
	private boolean mayStart()
	{
		return recording == null && host.autoOn() && host.hasPage() && client.getGameState() == GameState.LOGGED_IN && !danger();
	}

	/** the whole recording's tick (every part's): the scene's and the endings' clock */
	private int whole()
	{
		return partBase + (recording == null ? 0 : recording.ticks());
	}

	private JsonObject emit(String event)
	{
		JsonObject line = EncounterSnap.line(event, recording.ticks(), client.getGameCycle());
		recording.add(line);
		return line;
	}

	/**
	 * Closing the window doesn't log out first, so a recording still running is stopped here. The client waits (up to
	 * 10 seconds, shared with other plugins) for it and any still packing to finish; if it can't, the plain file is left
	 * whole and packed the next time the plugin starts (his)
	 */
	@Subscribe
	public void onClientShutdown(net.runelite.client.events.ClientShutdown event)
	{
		java.util.concurrent.CompletableFuture<Void> stopped = new java.util.concurrent.CompletableFuture<>();
		clientThread.invoke(() ->
		{
			if (recording != null)
			{
				stop("client closed", false);
			}
			// Queued before stopped completes, so the client waits for these too
			for (Future<?> packed : packing())
			{
				event.waitFor(packed);
			}
			stopped.complete(null);
		});
		event.waitFor(stopped);
	}

	// ---- each tick and each client cycle

	@Subscribe
	public void onGameTick(GameTick event)
	{
		tickNow++;
		lastTickCycle = client.getGameCycle();
		if (recording == null)
		{
			autoStartByArea();
			return;
		}
		// (somewhere dangerous: stopped, this tick's lines never written)
		if (danger())
		{
			stop("the Wilderness or PvP", true);
			return;
		}
		WorldView wv = client.getTopLevelWorldView();
		if (scene != null)
		{
			scene.tick(whole());
		}
		JsonObject tick = emit("tick");
		tick.addProperty("abs", client.getTickCount());
		tick.addProperty("ms", System.currentTimeMillis());

		Player me = client.getLocalPlayer();
		if (me != null)
		{
			tick.add("me", self(me));
			moves(me);
		}
		tick.add("ui", ui());
		relabel();

		boolean watchedSeen = false;
		// (a boss's own place: whether any of its NPCs is in sight, for its leaving; 11/22/2026)
		EncounterBosses.Boss own = automatic && placeless(area) ? EncounterBosses.forArea(area) : null;
		JsonArray npcs = new JsonArray();
		for (NPC npc : wv.npcs())
		{
			npcs.add(EncounterSnap.actor(client, npc));
			moves(npc);
			if (own != null && own.isBoss(nameOf(npc)))
			{
				bossSeenAt = whole();
			}
			if (watchedIds.contains(npc.getId()))
			{
				watchedIndices.add(npc.getIndex());
			}
			// (Doom of Mokhaiotl about: a delve, however this recording started; round four)
			delve |= DOOM_IDS.contains(npc.getId());
			watchedSeen |= watchedIds.contains(npc.getId()) || watchedIndices.contains(npc.getIndex());
		}
		tick.add("npcs", npcs);

		if (players)
		{
			JsonArray others = new JsonArray();
			for (Player player : wv.players())
			{
				if (player != me)
				{
					others.add(EncounterSnap.actor(client, player));
					moves(player);
				}
			}
			tick.add("players", others);
		}
		scanObjects(true);
		spawnedThisTick.clear();
		recording.endTick();

		// (a reward window open whose inventory hadn't filled yet: read again, then let go; round three)
		if (waitingFor != null)
		{
			Chest w = waitingFor;
			List<int[]> got = itemsOf(client.getItemContainer(w.inv));
			if (!got.isEmpty())
			{
				loot(w.source, got, w.window, false);
			}
			else if (whole() > waitingUntil)
			{
				waitingFor = null;
				// (its window was shown all the same, empty as it was drawn: its `window` line; round five)
				shoot("chest", w.window, null, new ArrayList<>(), -1, false, null);
			}
		}

		// (a chat line's or the inventory's picture let go by now; round five)
		shotsExpire();

		// (a pet's line: the pet looked for beside them, as the follower that wasn't out before; round four)
		if (petWaiting)
		{
			petLook();
		}

		// (a glimpse: its few ticks, and a pet's till it's seen; nothing else ends it)
		if (glimpse != null)
		{
			if (whole() >= glimpseEnd && !petHolds())
			{
				stop("glimpsed", false);
			}
			return;
		}
		// (how it ends: the kill or a death a few ticks on, leaving, the listed NPCs gone)
		if (endAt >= 0 && whole() >= endAt && petHolds())
		{
			// (a pet's come: held till it's seen and a few ticks more, so the moment has it; round four)
		}
		else if (endAt >= 0 && whole() >= endAt)
		{
			// (a kill with no drop yet: held a little for it, the moment's anchor (11/21/2026); and a corpse to loot, till
			// it's looted or goes (round three: Araxxor's, as the game's own loot needs a click on what's left))
			boolean unlooted = "killed".equals(endWhy) && scene != null && scene.killed() && !scene.dropped() && !scene.looted();
			boolean waiting = unlooted && (whole() < scene.killTick() + DROP_WAIT || corpseWaiting());
			if (!waiting)
			{
				stopAuto(endWhy);
				return;
			}
		}
		if (automatic && delve)
		{
			// (a delve (Jace, 11/21/2026): every level one recording, through each level's end, its window and the descent;
			// it ends with the player's death (above), or the claim and the burrow's Leave a few ticks on (its click),
			// or the claim and out of the delve's instance; unclaimed and out of it a while, a teleport: left)
			delveOut = client.getTopLevelWorldView().isInstance() ? 0 : delveOut + 1;
			if (endAt < 0 && delveClaimed && delveOut > DELVE_LEFT)
			{
				stopAuto("claimed");
				return;
			}
			if (endAt < 0 && !delveClaimed && delveOut > DELVE_OUT)
			{
				stopAuto("left");
				return;
			}
			if (whole() >= RAID_MOST)
			{
				stopAuto(TIME_LIMIT);
				return;
			}
		}
		else if (automatic && run != null)
		{
			String why = runEnds();
			if (why != null)
			{
				stopAuto(why);
				return;
			}
		}
		else if (automatic && area != null && own != null)
		{
			// (a boss Discord has no area for, started by its fight: left once none of its NPCs has been in sight a while
			// (the moons aren't between fights: not theirs); then as a boss's area below; 11/22/2026)
			// (on a trip in its instance (update 8, 11/28/2026: the Mad Angel's): left by leaving the instance's region, a
			// few ticks out as an area's leaving; waiting for its respawn, out of sight, is still the trip)
			if (tripId != null && tripRegion >= 0 && placeless(area))
			{
				boolean in = instance() && hereRegion() == tripRegion;
				outside = in ? 0 : outside + 1;
				if (!in && outside > LEFT_BOSS)
				{
					stopAuto(endAt >= 0 && endWhy != null ? endWhy : "left");
					return;
				}
			}
			else if (endAt < 0 && own.goneEnds(whole(), bossSeenAt))
			{
				stopAuto("left");
				return;
			}
			if (bossEnds(own))
			{
				return;
			}
		}
		else if (automatic && area != null)
		{
			Presence.Area now = here();
			boolean raid = Presence.RAID.equals(area.kind);
			EncounterBosses.Boss row = EncounterBosses.forArea(area);
			// (a raid's own state counts as in it, wherever a dead raider's been put; round eight)
			// (on a trip begun in the boss's instance, out of the instance is out, though the area's name goes on: Nex's
			// teleport to safety lands in the Ancient Prison's lobby, the same area, so the walk out after the trip's last
			// kill had ended as "the fight stopped" and stayed on the computer; 12/05/2026)
			boolean outOfTrip = leftTripInstance(tripId != null && !raid, recInstance, instance());
			boolean in = !outOfTrip && sameArea(now, area) || raid && !raidOver && raidSays(area);
			outside = in ? 0 : outside + 1;
			// (a raid is whole from entering to leaving its treasure room (Jace, 11/21/2026): its completion line, a
			// room's "Challenge complete", a sub-boss's count, the loot and a death all go on; once it's completed or
			// looted, the first ticks out of it are the end, the click on the exit and the map leaving the raid)
			boolean done = raid && (raidDone >= 0 || !looted.isEmpty());
			// (the raid over for them, failed or put out of it: the first ticks out are the end too; round eight)
			if (!in && raid && raidOver && now == null && outside > LEFT_BOSS)
			{
				stopAuto("failed");
				return;
			}
			// (in an area of another name: left at once; where no area's named, after a few ticks, a raid's longer
			// before it's done: a room the list misses, a map loading)
			// (a kill or a death already due ends as itself: the Fight Cave's Jad, then out of the cave before the kill's
			// few ticks were up, is a kill, not a leaving; 11/22/2026. The Inferno's and the Fight Cave's waves wait longer
			// in no named area, as a raid does: the table's grace)
			if (!in && (now != null && !sameArea(now, area) || outside > (raid && !done ? LEFT_RAID : row != null ? row.grace : LEFT_BOSS)))
			{
				stopAuto(done ? "completed" : endAt >= 0 && endWhy != null ? endWhy : "left");
				return;
			}
			if (raid && raidDone >= 0 && whole() >= raidDone + RAID_AFTER)
			{
				stopAuto("completed");
				return;
			}
			if (raid && whole() >= RAID_MOST)
			{
				stopAuto(TIME_LIMIT);
				return;
			}
			if (!raid && bossEnds(row))
			{
				return;
			}
		}
		else if (automatic)
		{
			sinceWatched = watchedSeen ? 0 : sinceWatched + 1;
			if (sinceWatched >= WATCHED_GONE)
			{
				stopAuto("watched NPCs gone");
				return;
			}
		}
		if (recording.ticks() >= PART_TICKS)
		{
			long from = System.nanoTime();
			split();
			worked(from);
			return;
		}
		if (recording.ticks() % 5 == 0)
		{
			host.recording(words(), true);
		}
	}

	/** the label a "Record now" named after a place was renamed to (relabel), or null */
	private String relabelled;

	/**
	 * A "Record now" pressed at a place no boss is of, renamed for the boss it's of (update 11, 12/05/2026; the relay's
	 * FEED_AS counted "Zul-Andra" and "Poison Waste" under Zulrah, "Sisterhood Sanctuary" under the Nightmare, after
	 * Phas3r_IM's, Boulder Bros' and Don Danz's hand recordings): the first boss's or raid's area of Discord's they stand
	 * in (Zulrah's shrine, the Nightmare's arena), else the first boss of a place of its own that fights them. Once.
	 */
	private void relabel()
	{
		if (!placeLabel)
		{
			return;
		}
		Presence.Area b = bossArea();
		NPC own = b == null ? bossOnMe(null) : null;
		String name = b != null ? b.name : nameOf(own);
		if (name == null || name.trim().isEmpty())
		{
			return;
		}
		placeLabel = false;
		label = name;
		relabelled = name;
	}

	/** An automatic recording's end: after the kill or a death in the area, the next starts only with the next fight. */
	private void stopAuto(String why)
	{
		Presence.Area a = area;
		boolean next = tripId != null && tripGoesOn(why);
		stop(why, false);
		if (next)
		{
			// (a trip: the next kill's recording from this tick, the respawn's wait and the re-gearing in it)
			start(a.name, true, a, Collections.emptySet(), 1, null, null, 0);
			return;
		}
		if (a != null && ("killed".equals(why) || "died".equals(why) || "completed".equals(why) || "looted".equals(why)
			|| "claimed".equals(why)))
		{
			afterKill = a;
		}
	}

	/** Whether a trip goes on past a recording that ends so: a kill (with or without its drop), still in the boss's
	 *  instance, where one may start. */
	private boolean tripGoesOn(String why)
	{
		// (mayStart's, but for the recording this one is: asked as it ends)
		return ("killed".equals(why) || "looted".equals(why)) && automatic && instance() && stillTripPlace(bossArea(), tripArea,
			hereRegion(), tripRegion) && host.autoOn() && host.hasPage() && client.getGameState() == GameState.LOGGED_IN && !danger();
	}

	/** Whether where they stand is still the trip's place: its area of Discord's; or, for a boss with none (its own place,
	 *  placeOf's: the Mad Angel, Brutus...), the same region the trip began in. */
	static boolean stillTripPlace(Presence.Area now, Presence.Area tripArea, int region, int tripRegion)
	{
		return sameArea(now, tripArea) || now == null && placeless(tripArea) && region >= 0 && region == tripRegion;
	}

	/** The region they stand in (an instance's template's), or -1. */
	private int hereRegion()
	{
		WorldPoint at = OutsidePlugin.here(client, client.getLocalPlayer());
		return at == null ? -1 : at.getRegionID();
	}

	/** Whether a place starts a trip: a boss's area (not a raid's, a minigame's, a delve's or a run's: each of those is one
	 *  recording already) in an instance, where the boss comes again. */
	private boolean tripPlace(Presence.Area a)
	{
		return a != null && Presence.BOSS.equals(a.kind) && instance() && !delve && run == null;
	}

	/** Whether a place's recordings left alive make visits: a boss's area (the Corporeal Beast's cave), not a raid's, a
	 *  delve's or a run's; outside an instance, which the recording's start says (in one the boss is gone when you leave). */
	private boolean visitPlace(Presence.Area a)
	{
		return a != null && Presence.BOSS.equals(a.kind) && !delve && run == null;
	}

	/** Whether a recording beginning at {@code at} now joins the visits' run left open at {@code area}: the same boss's
	 *  area, within VISIT_GAP_MS of leaving it. */
	static boolean visitJoins(String trip, Presence.Area area, long leftMs, Presence.Area at, long nowMs)
	{
		return trip != null && area != null && sameArea(at, area) && nowMs - leftMs >= 0 && nowMs - leftMs <= VISIT_GAP_MS;
	}

	/** A visits' run's trip id: "visit" and 9 characters of base64url, random (14 in all; the relay takes 8 to 22). */
	static String newVisitId()
	{
		return "visit" + newTripId().substring(0, 9);
	}

	/** Whether a trip's recording has left the boss: it began in an instance and they're out of it now, wherever the
	 *  area's name says they are (12/05/2026: Nex's lobby is the same area as its instance). */
	static boolean leftTripInstance(boolean onTrip, boolean begunInInstance, boolean inInstance)
	{
		return onTrip && begunInInstance && !inInstance;
	}

	/** Whether the recording a trip ends with goes up although nothing in it would send it by itself: the walk out after
	 *  two kills or more (the trip's last part, so played end to end it's whole and says how it ended). After one kill it
	 *  stays on the computer, as any walk out with no fight: a trip of one kill is shown as that kill. */
	static boolean tripTail(String reason, int tripNo)
	{
		return tripNo > 2 && "left".equals(reason);
	}

	private static final java.security.SecureRandom TRIP_RANDOM = new java.security.SecureRandom();

	/** A trip's id: 12 characters of base64url, random. */
	static String newTripId()
	{
		byte[] b = new byte[9];
		TRIP_RANDOM.nextBytes(b);
		return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b);
	}

	/**
	 * A boss's area's (or its own place's) endings each tick, besides leaving it: the boss they fought dead with no count
	 * line (no kill credit, 11/22/2026), and the player out of combat a few ticks: killed all the same, held for a drop
	 * as a count line's kill is (only where the table lets a death end it: not a phase, a wave, a brother before the
	 * chest); and where it started by the fight, the fight given up, the boss never killed ("the fight stopped",
	 * 11/22/2026: an open area has no leaving). Whether it stopped.
	 */
	private boolean bossEnds(EncounterBosses.Boss row)
	{
		if (row == null)
		{
			return false;
		}
		if (endAt < 0 && !row.deaths.isEmpty() && bossDown(whole(), bossDeadAt, lastFight) && !otherBossUp(null))
		{
			endAt = whole();
			endWhy = "killed";
			noCredit = true;
			if (scene != null)
			{
				scene.kill(bossDeadAt, bossDeadName);
			}
		}
		if (endAt < 0 && row.idleEnds(instance(), whole(), lastFight))
		{
			stopAuto("the fight stopped");
			return true;
		}
		return false;
	}

	/** Not recording: at a boss's or a raid's area, one starts (not again where one was stopped by hand, or just ended by
	 *  its kill, till the next fight there). */
	private void autoStartByArea()
	{
		if (autoStartRun())
		{
			return;
		}
		if (delveStopped && client.getGameState() == GameState.LOGGED_IN && !client.getTopLevelWorldView().isInstance())
		{
			delveStopped = false;
		}
		Presence.Area a = client.getGameState() == GameState.LOGGED_IN ? bossArea() : null;
		if (a == null || lastArea == null || !a.name.equals(lastArea.name))
		{
			// (left, or somewhere new: what waited there is forgotten; a boss's own place stopped by hand, once none of its
			// NPCs is in sight: it has no area to leave, 11/22/2026)
			if (!placeless(handStopped) || !placeAround(handStopped))
			{
				handStopped = null;
			}
			afterKill = null;
		}
		lastArea = a;
		if (a == null || !mayStart() || a == handStopped || a == afterKill || !startsOnEntry(a, instance()))
		{
			return;
		}
		start(a.name, true, a, Collections.emptySet(), 1, null, null, 0);
	}

	// ---- an open boss area, and the boss's own death (11/22/2026; Jace at the Giant Mole on update 6's build:
	// "recording started when i entered moles lair (non-instanced location with option of instance, i entered
	// non-instanced location) ... people spend hours here so probably not ideal", and "it looks like the recording is not
	// stopping after i kill the mole": someone else had hit the Mole first, so his ironman got no kill credit and no
	// count line, and nothing else ends a recording in a lair with no leaving)
	//
	// (11/22/2026, later: every boss, raid and boss-type minigame in one table, EncounterBosses, read for each decision
	// below; plugin/docs/encounter-bosses.md. What it changed: the Inferno, the Fight Cave and Barrows record (Discord
	// names them minigames, so nothing started there); the bosses Discord has no area for (Scurrius, the Hueycoatl,
	// Amoxliatl, the Moons of Peril, the King Black Dragon, Brutus, the Mad Angel, the Maggot King, the shellbane gryphon,
	// Obor, Bryophyta, the Mimic, the Deranged archaeologist, TzHaar-Ket-Rak's challenges) start with their fight,
	// wherever it is; the Dagannoth Kings (a count line a king) end with the last one fought, and a corpse to loot (a
	// Royal Titan's) is never a boss still up;
	// a wave's or a moon's count line, or a brother's death, never ends a run whose end is its last boss or its chest; the
	// Kalphite Queen's first form falling is a phase, not her death; a kill whose leaving came before its few ticks were
	// up ends as the kill, not "left"; an agility lap's count line is no kill)

	/** the NPCs that are an area's boss where Discord's name for the area isn't theirs (any other area's boss is the NPC
	 *  of the area's own name): Discord's boss areas' rows in the table (EncounterBosses), the cache's names */
	static final Map<String, Set<String>> BOSS_NPCS;

	static
	{
		Map<String, Set<String>> m = new HashMap<>();
		for (EncounterBosses.Boss b : EncounterBosses.ALL)
		{
			Presence.Area d = b.area == null ? null : EncounterBosses.discord(b.area);
			if (d != null && Presence.BOSS.equals(d.kind) && !b.npcs.equals(Collections.singleton(EncounterBosses.norm(b.area))))
			{
				m.put(b.area, b.npcs);
			}
		}
		BOSS_NPCS = Collections.unmodifiableMap(m);
	}

	/** after the boss the player fought dies with no count line (no kill credit: another player's hit first), the ticks
	 *  before the recording ends, and the ticks with no hitsplat on or from the player (out of combat) it also needs */
	static final int BOSS_DOWN = 5, QUIET = 8;
	/** in an open boss area, ticks with no hitsplat on or from the player before the fight counts as given up ("the
	 *  fight stopped"): the Mole dug in and chased takes 40 s or so (ActivityTest), and they may stay for hours */
	static final int OPEN_IDLE = 150;

	/** An open boss area: a boss's (not a raid's) and not an instance (the Giant Mole's lair entered without its
	 *  instance's option), or one whose boss's fight always starts it (Barrows, a boss's own place: the table's FIGHT).
	 *  There a recording starts with the fight with the boss, not on entering. */
	static boolean openArea(Presence.Area a, boolean instance)
	{
		EncounterBosses.Boss b = EncounterBosses.forArea(a);
		return b != null && b.startsByFight(instance);
	}

	/** Whether an area starts its recording the tick they're in it: a raid, a boss's in an instance, the Inferno and the
	 *  Fight Cave. */
	static boolean startsOnEntry(Presence.Area a, boolean instance)
	{
		EncounterBosses.Boss b = EncounterBosses.forArea(a);
		return b != null && b.startsOnEntry(instance);
	}

	/** Whether an NPC of this name is the area's boss (the table's names, else the area's own name), any case. */
	static boolean bossOf(Presence.Area a, String npc)
	{
		EncounterBosses.Boss b = EncounterBosses.forArea(a);
		return b != null && b.isBoss(npc);
	}

	/** Whether a fight (the player's hitsplat on it, its hitsplat on the player, the player attacking it) with an NPC of
	 *  this name starts a recording: an open boss area's boss. */
	static boolean startsByFight(Presence.Area a, boolean instance, String npc)
	{
		return openArea(a, instance) && bossOf(a, npc);
	}

	/** A boss Discord has no area for, whose fight starts a recording wherever it is (11/22/2026: Scurrius, the Hueycoatl,
	 *  the Moons of Peril, the King Black Dragon...): the place named for it that the recording is of, or null. Never in
	 *  the Wilderness (mayStart). */
	static Presence.Area placeOf(String npc)
	{
		EncounterBosses.Boss b = EncounterBosses.placeless(npc);
		return b == null ? null : b.place;
	}

	/** Whether an area is a boss's own place (placeOf's), not one of Discord's. */
	static boolean placeless(Presence.Area a)
	{
		EncounterBosses.Boss b = EncounterBosses.forArea(a);
		return b != null && b.place != null && b.place == a;
	}

	/** The name a count line counts ("Your Vorkath kill count is: 418." counts "Vorkath"; "Your Bryophyta chests opened
	 *  count is: 5." counts "Bryophyta"; "Your completion count for TzHaar-Ket-Rak's First Challenge is: 1." counts the
	 *  challenge), or null: not a count line, or one that's no fight's (a lap's, a ticket's, a harvest's). */
	static String killName(String text)
	{
		if (text == null || NOT_A_KILL.matcher(text).matches())
		{
			return null;
		}
		Matcher m = KILL_LINE.matcher(text);
		if (!m.matches())
		{
			m = CHALLENGE_LINE.matcher(text);
			if (!m.matches())
			{
				return null;
			}
		}
		return EncounterBosses.counted(m.group(1));
	}

	/** A count line in a recording started at {@code a} (null: by hand, or by a listed NPC): why it ends it ("killed",
	 *  "completed" for the last wave's, "looted" for a chest's), or null: no count line, a wave's, a sub-boss's, a moon's
	 *  before the chest, one of several bosses with another fought still up ({@code otherUp}), or a raid's, a run's or a
	 *  delve's (their own rules'). */
	static String killEnds(Presence.Area a, String text, boolean otherUp)
	{
		String counted = killName(text);
		if (counted == null)
		{
			return null;
		}
		EncounterBosses.Boss b = EncounterBosses.forArea(a);
		return b == null ? "killed" : b.killEnds(counted, otherUp);
	}

	/** Whether this NPC's death (its id and name), fought, ends a recording started at {@code a} with no count line: one of
	 *  its bosses whose death is the end, not a phase (the Kalphite Queen's first form), and never where the line always
	 *  comes or the end is a chest's (the waves, Barrows' brothers, the moons, Obor's and Bryophyta's chests). */
	static boolean deathEnds(Presence.Area a, int id, String npc)
	{
		EncounterBosses.Boss b = EncounterBosses.forArea(a);
		return b != null && !Presence.RAID.equals(b.kind) && b.diesTo(id, npc);
	}

	/** Whether a recording started at {@code a} ends for the fight given up ("the fight stopped"): where it started by the
	 *  fight, the row's idle ticks with no hitsplat on or from the player (OPEN_IDLE in an open boss area). */
	static boolean idleEnds(Presence.Area a, boolean instance, int now, int lastFight)
	{
		EncounterBosses.Boss b = EncounterBosses.forArea(a);
		return b != null && b.idleEnds(instance, now, lastFight);
	}

	/** Whether a recording whose boss died with no count line ({@code deadAt}, the whole recording's tick, -1 none) ends
	 *  now: BOSS_DOWN ticks after the death and QUIET after the last hitsplat on or from the player ({@code lastFight}). */
	static boolean bossDown(int now, int deadAt, int lastFight)
	{
		return deadAt >= 0 && now >= deadAt + BOSS_DOWN && now >= lastFight + QUIET;
	}

	/** Whether a recording in an open boss area ends for the fight given up: OPEN_IDLE ticks with no hitsplat on or from
	 *  the player ({@code lastFight}, the whole recording's tick). */
	static boolean fightStopped(int now, int lastFight)
	{
		return now >= lastFight + OPEN_IDLE;
	}

	private boolean instance()
	{
		WorldView wv = client.getTopLevelWorldView();
		return wv != null && wv.isInstance();
	}

	private static String nameOf(Actor a)
	{
		return a == null || a.getName() == null ? null : Text.removeTags(a.getName());
	}

	/** The area's boss fighting the player (interacting with them), or null; with no area, a boss whose own place starts
	 *  by its fight (placeOf). */
	private NPC bossOnMe(Presence.Area a)
	{
		Player me = client.getLocalPlayer();
		WorldView wv = client.getTopLevelWorldView();
		if (me == null || wv == null)
		{
			return null;
		}
		for (NPC npc : wv.npcs())
		{
			if (npc.getInteracting() == me && (a != null ? bossOf(a, nameOf(npc)) : placeOf(nameOf(npc)) != null))
			{
				return npc;
			}
		}
		return null;
	}

	/** Not recording, in an open boss area (or by a boss whose own place it is, by its name): the fight with its boss
	 *  ({@code npc}) starts one; each kill there its own (not again where one was stopped by hand, till they've left). */
	private void fightOpen(NPC npc)
	{
		if (npc == null || !mayStart())
		{
			return;
		}
		Presence.Area a = bossArea();
		if (a == null)
		{
			// (no recorded area of Discord's here: a boss whose own place it is, by its name; 11/22/2026)
			a = placeOf(nameOf(npc));
		}
		if (a == null || a == handStopped || !startsByFight(a, instance(), nameOf(npc)))
		{
			return;
		}
		afterKill = null;
		start(a.name, true, a, Collections.emptySet(), 1, null, null, 0);
		bossFought.add(npc.getIndex());
		lastFight = whole();
		bossSeenAt = whole();
	}

	/** A recording started by a boss's area (or its own place): an NPC the player fought, the area's boss, is noted. */
	private void fought(NPC npc)
	{
		if (npc != null && automatic && area != null && !Presence.RAID.equals(area.kind) && bossOf(area, nameOf(npc)))
		{
			bossFought.add(npc.getIndex());
		}
	}

	/** The boss the player fought has died (its death, or gone dead): noted for the ending with no count line. */
	private void bossDied(NPC npc)
	{
		if (bossDeadAt < 0 && endAt < 0 && automatic && area != null && bossFought.contains(npc.getIndex())
			&& deathEnds(area, npc.getId(), nameOf(npc)))
		{
			bossDeadAt = whole();
			bossDeadIndex = npc.getIndex();
			bossDeadName = nameOf(npc);
		}
	}

	/** Another of the area's bosses they fought still up beside the dead one (the Dagannoth Kings' brothers, Dusk after
	 *  Dawn, a Royal Titan after the other): the fight goes on. {@code counted}: a count line's name, the one it counts
	 *  (its kill) not counting as up (null: none). */
	private boolean otherBossUp(String counted)
	{
		WorldView wv = client.getTopLevelWorldView();
		EncounterBosses.Boss b = EncounterBosses.forArea(area);
		if (wv == null || b == null)
		{
			return false;
		}
		for (NPC npc : wv.npcs())
		{
			String n = nameOf(npc);
			if (npc.getIndex() != bossDeadIndex && bossFought.contains(npc.getIndex()) && !npc.isDead() && b.isDeath(n)
				&& (counted == null || !EncounterBosses.norm(n).equals(EncounterBosses.norm(counted))) && !isCorpse(npc))
			{
				return true;
			}
		}
		return false;
	}

	/** Whether an NPC is a corpse to loot (a loot option, no Attack: the Royal Titans' and Araxxor's, by its name still),
	 *  not a boss up (11/22/2026; as corpseWaiting tells them). */
	private static boolean isCorpse(NPC npc)
	{
		net.runelite.api.NPCComposition def = npc.getTransformedComposition();
		if (def == null || def.getActions() == null)
		{
			return false;
		}
		boolean loot = false, attack = false;
		for (String act : def.getActions())
		{
			if (act != null)
			{
				String a = Text.removeTags(act);
				loot |= LOOT_OPTIONS.contains(a) || FORFEIT_OPTIONS.contains(a);
				attack |= "Attack".equals(a);
			}
		}
		return loot && !attack;
	}

	/** One of a boss's own place's NPCs (placeless's) in sight now. */
	private boolean placeAround(Presence.Area place)
	{
		EncounterBosses.Boss b = EncounterBosses.forArea(place);
		WorldView wv = client.getTopLevelWorldView();
		if (b == null || wv == null)
		{
			return false;
		}
		for (NPC npc : wv.npcs())
		{
			if (b.isBoss(nameOf(npc)))
			{
				return true;
			}
		}
		return false;
	}

	/** After a kill in the area: the next fight (a hitsplat on them, or on an NPC from them) starts the next one (not in
	 *  an open area, where only the boss's own fight does: fightOpen). */
	private void fightAgain()
	{
		if (afterKill != null && recording == null && mayStart() && bossArea() == afterKill && !openArea(afterKill, instance()))
		{
			Presence.Area a = afterKill;
			afterKill = null;
			start(a.name, true, a, Collections.emptySet(), 1, null, null, 0);
		}
	}

	// ---- a run (round six, 11/21/2026): the Gauntlet, the Corrupted Gauntlet, the Fortis Colosseum

	/** The run whose instance a region (the player's, read as its template) is, or null: only in an instance. */
	static Run runAt(int region, boolean instance)
	{
		if (!instance)
		{
			return null;
		}
		for (Run r : RUNS)
		{
			if (r.region == region)
			{
				return r;
			}
		}
		return null;
	}

	/** The run a click on a way in leads to (the Gauntlet's "Enter-corrupted" is the Corrupted Gauntlet), or null. */
	static Run runEntered(int objectId, String option)
	{
		if (!RUN_ENTRANCES.contains(objectId) || option == null || !option.startsWith("Enter"))
		{
			return null;
		}
		if (objectId == net.runelite.api.gameval.ObjectID.COLOSSEUM_ENTRANCE)
		{
			return COLOSSEUM;
		}
		return "Enter-corrupted".equals(option) ? CORRUPTED : GAUNTLET;
	}

	/** the run's instance the player stands in, or null */
	private Run runHere()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return null;
		}
		Player me = client.getLocalPlayer();
		WorldPoint at = OutsidePlugin.here(client, me);
		return at == null ? null : runAt(at.getRegionID(), client.getTopLevelWorldView().isInstance());
	}

	/**
	 * Not recording: in a run's instance, its recording starts (Jace, 11/21/2026: "start recording upon entering the
	 * instance"): the click on its way in, then the map of its instance; arriving without the click seen (the plugin
	 * switched on inside, say) starts it all the same. Not again in the instance a run was ended or stopped in. Whether
	 * they're in one (a listed NPC there doesn't start a recording of its own).
	 */
	private boolean autoStartRun()
	{
		Run r = runHere();
		if (r == null)
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				runStopped = false;
			}
			return false;
		}
		if (!runStopped && mayStart())
		{
			armed = null;
			run = r;
			start(r.name, true, null, Collections.emptySet(), 1, null, null, 0);
		}
		return true;
	}

	/**
	 * Each tick of a run: why it ends now, or null. A Gauntlet: the Hunllef's kill sends them to the lobby, and the run
	 * waits there for the chest (its loot ends it, by loot()), leaving the lobby, or RUN_CHEST_WAIT; out of the instance
	 * with no kill (the platform, the barrier's Escape, an escape crystal): left. The Colosseum: every wave, Sol Heredit's
	 * count line and the claim's window go on (the claim ends it once its window shuts, by onWidgetClosed); out of the
	 * arena: "claimed" after the claim, else left. A death ends either (onActorDeath, as for a boss).
	 */
	private String runEnds()
	{
		boolean in = runHere() == run;
		runOut = in ? 0 : runOut + 1;
		Player me = client.getLocalPlayer();
		WorldPoint at = OutsidePlugin.here(client, me);
		boolean lobby = at != null && at.getRegionID() == GAUNTLET_LOBBY;
		return runEnding(run, in, lobby, runOut, runKill, whole(), !looted.isEmpty(), endAt, endWhy);
	}

	/** runEnds's rule, apart from the game (so the tests can walk a run through it): {@code out} ticks out of the
	 *  instance; {@code lobby} in the Gauntlet's lobby; {@code kill} the run's kill (-1 none); {@code now} the whole
	 *  recording's tick; {@code looted} its loot written; {@code endAt} and {@code endWhy} an ending already due. */
	static String runEnding(Run run, boolean in, boolean lobby, int out, int kill, int now, boolean looted, int endAt,
		String endWhy)
	{
		if (endAt >= 0)
		{
			// (an ending due: the Colosseum's claim made, and out of the arena already, ends it now)
			return "claimed".equals(endWhy) && out > RUN_LEFT ? "claimed" : null;
		}
		if (now >= RAID_MOST)
		{
			return TIME_LIMIT;
		}
		if (run.gauntlet && kill >= 0)
		{
			// (killed: the instance left for the lobby is the way to the chest, not leaving)
			return !in && !lobby && out > RUN_LEFT || now >= kill + RUN_CHEST_WAIT ? "completed" : null;
		}
		if (out > RUN_LEFT)
		{
			return looted ? "claimed" : "left";
		}
		return null;
	}

	/** A kill in a run (its count line, or the Hunllef's death): noted, nothing ended. */
	private void runKilled(String counted)
	{
		if (runKill < 0)
		{
			runKill = whole();
		}
		if (scene != null && !scene.killed())
		{
			scene.kill(whole(), counted);
		}
	}

	@Subscribe
	public void onClientTick(ClientTick event)
	{
		if (recording == null)
		{
			return;
		}
		// (the scene moment's frames: the moving things as the client poses them, every 2 cycles; 11/21/2026)
		if (scene != null)
		{
			scene.cycle();
		}
		// (the windows as the player sees them, each taken from the next frame the client draws once it's laid out: the
		// loot's window for the moment as in round three, and every reward-type window for its `window` line; round five)
		shotsCycle();
		// Where the client is walking you, each time it changes: the tile it puts the red flag on (his dest line,
		// without the click it came from: clicks aren't recorded here)
		LocalPoint destination = client.getLocalDestinationLocation();
		boolean changed = destination != null && !destination.equals(lastDestination);
		lastDestination = destination;
		if (changed && !bankPinShowing())
		{
			JsonObject line = emit("dest");
			EncounterSnap.tile(line, client.getTopLevelWorldView(), destination);
			line.remove("lx");
			line.remove("ly");
		}
		// (Outside's: a projectile over before it moves posts no ProjectileMoved; the client's list has it a cycle)
		WorldView wv = client.getTopLevelWorldView();
		for (Projectile proj : client.getProjectiles())
		{
			if (seenProjectiles.add(proj))
			{
				EncounterSnap.projectile(emit("proj"), client, wv, proj);
			}
		}
		// (Outside's: an animation sent again restarts with no event: its frame back while it hadn't reached its end)
		for (NPC npc : wv.npcs())
		{
			restart(npc);
		}
		Player me = client.getLocalPlayer();
		if (me != null)
		{
			restart(me);
		}
		if (players)
		{
			for (Player p : wv.players())
			{
				if (p != me)
				{
					restart(p);
				}
			}
		}
	}

	private void restart(Actor actor)
	{
		int a = actor.getAnimation(), f = actor.getAnimationFrame();
		Long was = lastFrames.put(actor, ((long) a << 32) | (f & 0xffffffffL));
		if (was == null || a == -1 || (int) (was >> 32) != a)
		{
			return;
		}
		int before = (int) (long) was;
		if (f >= before || f > 1)
		{
			return;
		}
		Animation anim = client.loadAnimation(a);
		int last = anim == null ? Integer.MAX_VALUE : anim.isMayaAnim() ? anim.getDuration() - 1 : anim.getNumFrames() - 1;
		if (isRestart(before, f, last))
		{
			JsonObject line = emit("anim");
			line.add("who", EncounterSnap.ref(client, actor));
			line.addProperty("a", a);
			line.addProperty("o", actor.getCurrentOrientation());
			EncounterSnap.actorTile(line, actor);
			line.addProperty("restart", true);
		}
	}

	/** Whether an animation's frame going from {@code before} to {@code now} (the same animation, the next cycle) is a
	 *  restart: back near its start from short of its last frame ({@code last}), where a loop wraps only from its last. */
	static boolean isRestart(int before, int now, int last)
	{
		return now < before && now <= 1 && before < last;
	}

	/**
	 * Objects whose animation changed since the last look (Outside's obj_anim lines): the scene within OBJ_RADIUS
	 * tiles, each object drawn by a DynamicObject other than the one last seen (the client makes a new one for each
	 * animation the server sends it). {@code write}: lines written, else only noted (the starting state).
	 */
	private void scanObjects(boolean write)
	{
		Player me = client.getLocalPlayer();
		WorldView wv = client.getTopLevelWorldView();
		if (me == null || wv == null)
		{
			return;
		}
		LocalPoint at = me.getLocalLocation();
		if (at == null || at.getWorldView() != wv.getId())
		{
			at = OutsidePlugin.onMainWorld(wv, at);
		}
		if (at == null)
		{
			return;
		}
		Tile[][][] tiles = wv.getScene().getTiles();
		int cx = at.getSceneX(), cy = at.getSceneY();
		Set<Long> seen = new HashSet<>();
		for (int z = 0; z < tiles.length; z++)
		{
			for (int x = Math.max(0, cx - OBJ_RADIUS); x <= Math.min(tiles[z].length - 1, cx + OBJ_RADIUS); x++)
			{
				for (int y = Math.max(0, cy - OBJ_RADIUS); y <= Math.min(tiles[z][x].length - 1, cy + OBJ_RADIUS); y++)
				{
					Tile tile = tiles[z][x][y];
					if (tile == null)
					{
						continue;
					}
					for (GameObject obj : tile.getGameObjects())
					{
						if (obj != null && obj.getSceneMinLocation().equals(tile.getSceneLocation()))
						{
							objectAnim(obj, write, seen);
						}
					}
					objectAnim(tile.getWallObject(), write, seen);
					objectAnim(tile.getDecorativeObject(), write, seen);
					objectAnim(tile.getGroundObject(), write, seen);
				}
			}
		}
		animated.keySet().retainAll(seen);
	}

	/** An object's key among those watched: its hash (where it is and what) and its floor */
	private static long objectKey(TileObject obj)
	{
		return (obj.getHash() << 2) ^ obj.getPlane();
	}

	private void objectAnim(TileObject obj, boolean write, Set<Long> seen)
	{
		if (obj == null)
		{
			return;
		}
		Renderable r = EncounterSnap.renderable(obj);
		if (!(r instanceof DynamicObject))
		{
			return;
		}
		long key = objectKey(obj);
		seen.add(key);
		Renderable was = animated.put(key, r);
		if (!write || was == r || spawnedThisTick.contains(key))
		{
			return;
		}
		int anim = EncounterSnap.animation(r);
		if (anim == -1)
		{
			return;
		}
		JsonObject line = emit("obj_anim");
		line.addProperty("id", obj.getId());
		line.addProperty("kind", EncounterSnap.kind(obj));
		line.addProperty("anim", anim);
		EncounterSnap.tile(line, obj.getWorldView(), obj.getLocalLocation(), obj.getPlane());
		line.addProperty("pl", obj.getPlane());
	}

	// ---- his tick lines

	/**
	 * Writes an actor's stand, walk, run and turn animations when they first appear and whenever they change
	 */
	private void moves(Actor actor)
	{
		JsonArray set = EncounterSnap.moveSet(actor);
		Integer hash = set.hashCode();
		if (!hash.equals(moveSets.put(actor, hash)))
		{
			JsonObject line = emit("moves");
			line.add("who", EncounterSnap.ref(client, actor));
			line.add("anims", set);
		}
	}

	private JsonObject self(Player me)
	{
		JsonObject m = EncounterSnap.actor(client, me);
		m.addProperty("hpNow", client.getBoostedSkillLevel(Skill.HITPOINTS));
		m.addProperty("hpMax", client.getRealSkillLevel(Skill.HITPOINTS));
		m.addProperty("prayNow", client.getBoostedSkillLevel(Skill.PRAYER));
		m.addProperty("prayMax", client.getRealSkillLevel(Skill.PRAYER));
		// Both are stored by the game in tenths or hundredths: 10000 run energy is 100%, 1000 spec is 100%
		m.addProperty("run", client.getEnergy());
		m.addProperty("spec", client.getVarpValue(VarPlayerID.SA_ENERGY));
		JsonArray prayers = new JsonArray();
		for (Prayer prayer : Prayer.values())
		{
			if (client.getVarbitValue(prayer.getVarbit()) == 1)
			{
				prayers.add(prayer.name());
			}
		}
		m.add("prayers", prayers);
		LocalPoint destination = client.getLocalDestinationLocation();
		if (destination != null)
		{
			JsonObject dest = new JsonObject();
			EncounterSnap.tile(dest, client.getTopLevelWorldView(), destination);
			m.add("dest", dest);
		}
		return m;
	}

	/** The side panel and settings a replay needs to draw the interface as it was */
	private JsonObject ui()
	{
		JsonObject u = new JsonObject();
		u.addProperty("tab", client.getVarcIntValue(VarClientID.TOPLEVEL_PANEL));
		u.addProperty("spellbook", client.getVarbitValue(VarbitID.SPELLBOOK));
		u.addProperty("quickPrayers", client.getVarbitValue(VarbitID.QUICKPRAYER_ACTIVE));
		u.addProperty("style", client.getVarpValue(VarPlayerID.COM_MODE));
		u.addProperty("weaponType", client.getVarbitValue(VarbitID.COMBAT_WEAPON_CATEGORY));
		u.addProperty("autoRetaliate", client.getVarpValue(VarPlayerID.OPTION_NODEF) == 0);
		u.addProperty("runOn", client.getVarpValue(VarPlayerID.OPTION_RUN) == 1);
		return u;
	}

	@Subscribe
	public void onVarClientIntChanged(VarClientIntChanged event)
	{
		// Tab switches by hotkey never pass through a menu click, so this is the only record of them
		if (recording != null && event.getIndex() == VarClientID.TOPLEVEL_PANEL && !bankPinShowing())
		{
			emit("ui_tab").addProperty("tab", client.getVarcIntValue(VarClientID.TOPLEVEL_PANEL));
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			// (another account may log in next: its experience is seen afresh)
			xpSeen.clear();
		}
		switch (event.getGameState())
		{
			case LOADING:
				sceneDirty = true;
				animated.clear();
				// (another map: a moment never crosses one; round eight)
				if (scene != null)
				{
					scene.mapLoaded();
				}
				break;
			case LOGGED_IN:
				if (sceneDirty && recording != null)
				{
					long from = System.nanoTime();
					dumpScene();
					scanObjects(false);
					worked(from);
				}
				sceneDirty = false;
				// (the way into a run clicked, and a map loaded: the run's instance starts it now, before its first tick;
				// round six)
				if (recording == null && armed != null && tickNow - armedAt <= RUN_ARMED)
				{
					autoStartRun();
				}
				break;
			case CONNECTION_LOST:
				sayLost();
				break;
			case LOGIN_SCREEN:
			case HOPPING:
				sayLost();
				lastArea = null;
				handStopped = null;
				afterKill = null;
				if (recording != null)
				{
					stop("logged out or hopped", false);
				}
				break;
			default:
				break;
		}
	}

	/** A dropped connection said in the client's log, with what the recorder was doing (12/22/2026, outside-plugin#44:
	 *  drops deep into long raids, and nothing in the log to tell the recorder's work from the network's). Once a drop. */
	private void sayLost()
	{
		String line = lastTickCycle < 0 ? null : lostLine(client.getGameCycle() - lastTickCycle, label, part,
			recording == null ? -1 : recording.ticks(), finishing.size(), longestMs);
		lastTickCycle = -1;
		if (line != null)
		{
			log.info(line);
		}
	}

	/** The log's line for a login screen reached {@code cycles} after the last game tick; null for an ordinary logout.
	 *  {@code ticks}: the recording's part's so far, -1 for none running. */
	static String lostLine(int cycles, String label, int part, int ticks, int packing, long longestMs)
	{
		if (cycles < LOST_CYCLES)
		{
			return null;
		}
		return "outside: connection lost: no game tick for " + cycles / 50 + " s ("
			+ (ticks < 0 ? "not recording" : "recording " + label + ", part " + part + ", " + ticks + " ticks in; its longest work on the client's thread "
			+ longestMs + " ms") + "; " + packing + " being packed)";
	}

	/**
	 * Where the player is and what the arena is made of. Written at the start and after every map load. Arrays are
	 * indexed [plane][sceneX][sceneY].
	 */
	private void dumpScene()
	{
		WorldView wv = client.getTopLevelWorldView();
		Scene scene = wv.getScene();
		JsonObject s = emit("scene");
		s.addProperty("baseX", wv.getBaseX());
		s.addProperty("baseY", wv.getBaseY());
		s.addProperty("plane", wv.getPlane());
		s.addProperty("instance", wv.isInstance());
		s.add("regions", EncounterSnap.ints(wv.getMapRegions()));
		if (wv.isInstance())
		{
			// Each entry packs the real-world chunk an instance chunk was copied from: see WorldPoint.fromLocalInstance
			JsonArray templates = new JsonArray();
			for (int[][] plane : wv.getInstanceTemplateChunks())
			{
				templates.add(EncounterSnap.grid(plane));
			}
			s.add("templates", templates);
		}

		JsonArray collision = new JsonArray();
		CollisionData[] maps = wv.getCollisionMaps();
		if (maps != null)
		{
			for (CollisionData map : maps)
			{
				collision.add(map == null ? new JsonArray() : EncounterSnap.grid(map.getFlags()));
			}
		}
		s.add("collision", collision);
		if (!wv.isInstance())
		{
			// Outside instances the terrain and objects are the game cache's own map for these regions
			return;
		}

		JsonArray heights = new JsonArray();
		for (int[][] plane : wv.getTileHeights())
		{
			heights.add(EncounterSnap.grid(plane));
		}
		s.add("heights", heights);

		JsonArray settings = new JsonArray();
		for (byte[][] plane : wv.getTileSettings())
		{
			JsonArray rows = new JsonArray();
			for (byte[] row : plane)
			{
				JsonArray cells = new JsonArray();
				for (byte cell : row)
				{
					cells.add(cell);
				}
				rows.add(cells);
			}
			settings.add(rows);
		}
		s.add("settings", settings);

		Tile[][][] tiles = scene.getTiles();
		for (Tile[][] plane : tiles)
		{
			for (Tile[] column : plane)
			{
				for (Tile tile : column)
				{
					if (tile == null)
					{
						continue;
					}
					for (GameObject obj : tile.getGameObjects())
					{
						// Big objects sit in every tile they cover: only write them from their own tile
						if (obj != null && obj.getSceneMinLocation().equals(tile.getSceneLocation()))
						{
							objectSeen(obj, true);
						}
					}
					if (tile.getWallObject() != null)
					{
						objectSeen(tile.getWallObject(), true);
					}
					if (tile.getDecorativeObject() != null)
					{
						objectSeen(tile.getDecorativeObject(), true);
					}
					if (tile.getGroundObject() != null)
					{
						objectSeen(tile.getGroundObject(), true);
					}
					// Under a bridge: the plane below's own tile, which the client hangs under the bridge it moves down a
					// plane (its objects aren't in the scene's tiles at all: the Nylocas room's web, the Leviathan's
					// plateau; 11/26/2026). Written with "below" and plane 0, the map's own plane for them.
					Tile below = tile.getBridge();
					if (below != null)
					{
						for (GameObject obj : below.getGameObjects())
						{
							if (obj != null && obj.getSceneMinLocation().equals(below.getSceneLocation()))
							{
								objectBelow(obj);
							}
						}
						objectBelow(below.getWallObject());
						objectBelow(below.getDecorativeObject());
						objectBelow(below.getGroundObject());
					}
				}
			}
		}
	}

	/** An object on the tile under a bridge, written once with the map loaded (see the scene's own scan) */
	private void objectBelow(TileObject obj)
	{
		if (obj == null)
		{
			return;
		}
		if (definedObjects.add(obj.getId()))
		{
			emit("objdef").add("def", EncounterSnap.objectDefinition(client.getObjectDefinition(obj.getId())));
		}
		JsonObject o = EncounterSnap.object(obj);
		o.addProperty("init", true);
		o.addProperty("below", true);
		o.addProperty("pl", 0);
		JsonObject line = emit("obj");
		o.entrySet().forEach(entry -> line.add(entry.getKey(), entry.getValue()));
	}

	private void objectSeen(TileObject obj, boolean initial)
	{
		if (definedObjects.add(obj.getId()))
		{
			emit("objdef").add("def", EncounterSnap.objectDefinition(client.getObjectDefinition(obj.getId())));
		}
		JsonObject o = EncounterSnap.object(obj);
		o.addProperty("init", initial);
		JsonObject line = emit("obj");
		o.entrySet().forEach(entry -> line.add(entry.getKey(), entry.getValue()));
		if (!initial)
		{
			// (its animation is in this line: a change is only one after it)
			spawnedThisTick.add(objectKey(obj));
			Renderable r = EncounterSnap.renderable(obj);
			if (r instanceof DynamicObject)
			{
				animated.put(objectKey(obj), r);
			}
		}
	}

	private void objectGone(TileObject obj)
	{
		JsonObject line = emit("obj_gone");
		line.addProperty("id", obj.getId());
		EncounterSnap.tile(line, obj.getWorldView(), obj.getLocalLocation(), obj.getPlane());
		line.addProperty("pl", obj.getPlane());
	}

	/** Map loads respawn every object in the scene, which the scene dump already lists */
	private boolean recordingObjects()
	{
		return recording != null && client.getGameState() == GameState.LOGGED_IN;
	}

	@Subscribe
	public void onGameObjectSpawned(GameObjectSpawned event)
	{
		if (recordingObjects())
		{
			objectSeen(event.getGameObject(), false);
		}
	}

	@Subscribe
	public void onGameObjectDespawned(GameObjectDespawned event)
	{
		if (recordingObjects())
		{
			objectGone(event.getGameObject());
		}
	}

	@Subscribe
	public void onWallObjectSpawned(WallObjectSpawned event)
	{
		if (recordingObjects())
		{
			objectSeen(event.getWallObject(), false);
		}
	}

	@Subscribe
	public void onWallObjectDespawned(WallObjectDespawned event)
	{
		if (recordingObjects())
		{
			objectGone(event.getWallObject());
		}
	}

	@Subscribe
	public void onDecorativeObjectSpawned(DecorativeObjectSpawned event)
	{
		if (recordingObjects())
		{
			objectSeen(event.getDecorativeObject(), false);
		}
	}

	@Subscribe
	public void onDecorativeObjectDespawned(DecorativeObjectDespawned event)
	{
		if (recordingObjects())
		{
			objectGone(event.getDecorativeObject());
		}
	}

	@Subscribe
	public void onGroundObjectSpawned(GroundObjectSpawned event)
	{
		if (recordingObjects())
		{
			objectSeen(event.getGroundObject(), false);
		}
	}

	@Subscribe
	public void onGroundObjectDespawned(GroundObjectDespawned event)
	{
		if (recordingObjects())
		{
			objectGone(event.getGroundObject());
		}
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		NPC npc = event.getNpc();
		if (recording == null)
		{
			autoStartFor(npc);
			return;
		}
		npcSpawned(npc, false);
		petSpawned(npc);
		delve |= DOOM_IDS.contains(npc.getId());
	}

	/** A listed NPC appeared, or another turned into one: one starts (his auto-record list; a form change is Outside's). */
	private void autoStartFor(NPC npc)
	{
		// (in a run's instance: the run's recording, never one of a listed NPC's own; round six)
		if (autoStartRun())
		{
			return;
		}
		// (Doom of Mokhaiotl: no area of RuneLite's names its arena, so its forms start a delve's recording; round four)
		if (DOOM_IDS.contains(npc.getId()) && !delveStopped && mayStart())
		{
			start(DOOM, true, null, DOOM_IDS, 1, null, null, 0);
			delve = true;
			watchedIndices.add(npc.getIndex());
			return;
		}
		Set<Integer> ids = parseIds(host.npcIds());
		if (ids.contains(npc.getId()) && mayStart())
		{
			// The start snapshot includes this NPC, so it isn't written twice
			start(Text.removeTags(npc.getName()), true, null, ids, 1, null, null, 0);
			watchedIndices.add(npc.getIndex());
		}
	}

	private void npcSpawned(NPC npc, boolean initial)
	{
		defineNpc(npc);
		JsonObject line = emit("npc_spawn");
		EncounterSnap.actor(client, npc).entrySet().forEach(entry -> line.add(entry.getKey(), entry.getValue()));
		line.addProperty("init", initial);
		EncounterSnap.overrides(line, npc);
	}

	private void defineNpc(NPC npc)
	{
		if (definedNpcs.add(npc.getId()))
		{
			emit("npcdef").add("def", EncounterSnap.npcDefinition(npc));
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		NPC npc = event.getNpc();
		if (recording == null)
		{
			return;
		}
		watchedIndices.remove(npc.getIndex());
		JsonObject line = emit("npc_gone");
		line.add("who", EncounterSnap.ref(client, npc));
		line.addProperty("dead", npc.isDead());
		EncounterSnap.actorTile(line, npc);
		corpseGone(npc);
		// (gone dead: its death, if ActorDeath missed it; one dug in or out of sight isn't: 11/22/2026)
		if (npc.isDead())
		{
			bossDied(npc);
		}
	}

	/** The corpse Destroy was chosen on went (or turned into something else) within DESTROY_WAIT ticks, unlooted: it
	 *  was destroyed. A loot line with nothing (but what came into the inventory meanwhile: the elite clue it can still
	 *  give), "choice": "destroy"; the moment is the kill and the destroying (round four). */
	private void corpseGone(NPC npc)
	{
		if (destroyIndex < 0 || npc.getIndex() != destroyIndex || whole() - destroyTick > DESTROY_WAIT || looted.contains("corpse"))
		{
			return;
		}
		destroyIndex = -1;
		clickedTick = Math.max(clickedTick, whole() - 30);
		loot("corpse", gained(invAtDestroy, itemsOf(client.getItemContainer(InventoryID.INV))), -1, "destroyed");
	}

	@Subscribe
	public void onNpcChanged(NpcChanged event)
	{
		NPC npc = event.getNpc();
		if (recording == null)
		{
			autoStartFor(npc);
			return;
		}
		if (watchedIds.contains(npc.getId()))
		{
			watchedIndices.add(npc.getIndex());
		}
		defineNpc(npc);
		JsonObject line = emit("npc_changed");
		line.add("who", EncounterSnap.ref(client, npc));
		line.addProperty("from", event.getOld() == null ? -1 : event.getOld().getId());
		EncounterSnap.overrides(line, npc);
		delve |= DOOM_IDS.contains(npc.getId());
		if (npc.getId() != destroyId)
		{
			corpseGone(npc);
		}
	}

	@Subscribe
	public void onPlayerSpawned(PlayerSpawned event)
	{
		if (recording != null && players && event.getPlayer() != client.getLocalPlayer())
		{
			JsonObject spawn = emit("player_spawn");
			spawn.add("who", EncounterSnap.ref(client, event.getPlayer()));
			nameOf(spawn, event.getPlayer());
			look(event.getPlayer());
		}
	}

	@Subscribe
	public void onPlayerChanged(PlayerChanged event)
	{
		Player player = event.getPlayer();
		if (recording != null && (player == client.getLocalPlayer() || players))
		{
			look(player);
		}
	}

	private void look(Player player)
	{
		PlayerComposition comp = player.getPlayerComposition();
		if (comp == null)
		{
			return;
		}
		for (int raw : comp.getEquipmentIds())
		{
			if (raw >= PlayerComposition.ITEM_OFFSET)
			{
				defineItem(raw - PlayerComposition.ITEM_OFFSET);
			}
		}
		JsonObject line = emit("look");
		EncounterSnap.look(line, client, player, comp);
		nameOf(line, player);
	}

	/** A player's name, as his recorder writes it with "Hide player names" off: on this computer only (putting it on a
	 *  page strips every other player's) */
	private void nameOf(JsonObject line, Player player)
	{
		if (player.getName() != null)
		{
			line.addProperty("name", Text.removeTags(player.getName()).replace(' ', ' '));
		}
	}

	private void defineItem(int id)
	{
		if (id >= 0 && definedItems.add(id))
		{
			ItemComposition def = client.getItemDefinition(id);
			JsonObject line = emit("itemdef");
			line.addProperty("id", id);
			line.addProperty("name", Text.removeTags(def.getName()));
			line.addProperty("stackable", def.isStackable());
			line.addProperty("noted", def.getNote() != -1);
			// (its GE price and high alchemy value each, RuneLite's own, as the Ground Items plugin reads them: the viewer
			// names a pile on the ground with its worth, 11/22/2026, Jace: "how will people see the name of their drop and
			// its value on the ground")
			long[] p = host == null ? null : host.prices(id);
			if (p != null && p.length >= 2)
			{
				line.addProperty("ge", p[0]);
				line.addProperty("ha", p[1]);
			}
		}
	}

	@Subscribe
	public void onPlayerDespawned(PlayerDespawned event)
	{
		if (recording != null && players && event.getPlayer() != client.getLocalPlayer())
		{
			emit("player_gone").add("who", EncounterSnap.ref(client, event.getPlayer()));
		}
	}

	private boolean wanted(Actor actor)
	{
		if (recording == null || actor == null)
		{
			return false;
		}
		return actor instanceof NPC || actor == client.getLocalPlayer() || (actor instanceof Player && players);
	}

	@Subscribe
	public void onAnimationChanged(AnimationChanged event)
	{
		Actor actor = event.getActor();
		if (!wanted(actor))
		{
			return;
		}
		JsonObject line = emit("anim");
		line.add("who", EncounterSnap.ref(client, actor));
		line.addProperty("a", actor.getAnimation());
		line.addProperty("o", actor.getCurrentOrientation());
		EncounterSnap.actorTile(line, actor);
		// (a new animation: its frames counted afresh for restarts)
		lastFrames.put(actor, ((long) actor.getAnimation() << 32) | (actor.getAnimationFrame() & 0xffffffffL));
	}

	@Subscribe
	public void onGraphicChanged(GraphicChanged event)
	{
		Actor actor = event.getActor();
		if (!wanted(actor))
		{
			return;
		}
		JsonObject line = emit("spot");
		line.add("who", EncounterSnap.ref(client, actor));
		line.add("spot", EncounterSnap.spotAnims(actor));
	}

	@Subscribe
	public void onGraphicsObjectCreated(GraphicsObjectCreated event)
	{
		if (recording != null)
		{
			gfxLine(event.getGraphicsObject());
		}
	}

	private JsonObject gfxLine(GraphicsObject gfx)
	{
		JsonObject line = emit("gfx");
		line.addProperty("id", gfx.getId());
		line.addProperty("start", gfx.getStartCycle());
		line.addProperty("z", gfx.getZ());
		EncounterSnap.tile(line, gfx.getWorldView(), gfx.getLocation(), gfx.getLevel());
		return line;
	}

	@Subscribe
	public void onProjectileMoved(ProjectileMoved event)
	{
		Projectile proj = event.getProjectile();
		// The event repeats while a projectile tracks its target: the first one is its launch
		if (recording == null || !seenProjectiles.add(proj))
		{
			return;
		}
		EncounterSnap.projectile(emit("proj"), client, client.getTopLevelWorldView(), proj);
	}

	@Subscribe
	public void onHitsplatApplied(HitsplatApplied event)
	{
		Actor actor = event.getActor();
		boolean me = actor != null && actor == client.getLocalPlayer();
		boolean mine = actor instanceof NPC && event.getHitsplat().isMine();
		if (recording == null && (me || mine))
		{
			// (an open boss area: its boss hit by them, or hitting them, starts one; 11/22/2026)
			fightOpen(mine ? (NPC) actor : bossOnMe(bossArea()));
			if (recording == null)
			{
				fightAgain();
			}
		}
		else if (recording != null && (me || mine))
		{
			// (the fight's boss and the last hitsplat, for the ending with no count line; 11/22/2026)
			lastFight = whole();
			fought(mine ? (NPC) actor : automatic && area != null ? bossOnMe(area) : null);
		}
		if (!wanted(actor))
		{
			return;
		}
		if (scene != null && (actor == client.getLocalPlayer() || actor instanceof NPC && event.getHitsplat().isMine()))
		{
			scene.hit(whole(), actor instanceof NPC && event.getHitsplat().isMine() ? Text.removeTags(((NPC) actor).getName()) : null,
				event.getHitsplat().getAmount());
		}
		JsonObject line = emit("hit");
		line.add("who", EncounterSnap.ref(client, actor));
		line.addProperty("type", event.getHitsplat().getHitsplatType());
		line.addProperty("amount", event.getHitsplat().getAmount());
		line.addProperty("mine", event.getHitsplat().isMine());
		line.addProperty("others", event.getHitsplat().isOthers());
		line.addProperty("until", event.getHitsplat().getDisappearsOnGameCycle());
	}

	@Subscribe
	public void onSoundEffectPlayed(SoundEffectPlayed event)
	{
		if (recording == null)
		{
			return;
		}
		JsonObject line = emit("sound");
		line.addProperty("id", event.getSoundId());
		line.addProperty("delay", event.getDelay());
		line.add("from", EncounterSnap.ref(client, event.getSource()));
	}

	@Subscribe
	public void onAreaSoundEffectPlayed(AreaSoundEffectPlayed event)
	{
		if (recording == null)
		{
			return;
		}
		WorldView wv = client.getTopLevelWorldView();
		JsonObject line = emit("area_sound");
		line.addProperty("id", event.getSoundId());
		line.addProperty("delay", event.getDelay());
		line.addProperty("range", event.getRange());
		line.add("from", EncounterSnap.ref(client, event.getSource()));
		EncounterSnap.tile(line, wv, LocalPoint.fromScene(event.getSceneX(), event.getSceneY(), wv));
	}

	/**
	 * True while the bank PIN keypad is up. Nothing that could give the PIN away is recorded then: no var changes, no
	 * tab switches, no walking flag. (No click is ever recorded here.)
	 */
	private boolean bankPinShowing()
	{
		if (bankPinOpen)
		{
			return true;
		}
		// Covers a keypad that was already open when the plugin started
		Widget keypad = client.getWidget(InterfaceID.BANKPIN_KEYPAD, 0);
		return keypad != null && !keypad.isHidden();
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (recording == null || bankPinShowing())
		{
			return;
		}
		JsonObject line = emit("var");
		line.addProperty("varp", event.getVarpId());
		line.addProperty("varbit", event.getVarbitId());
		line.addProperty("value", event.getValue());
	}

	enum ChatKind
	{
		/** Public chat said out loud, shown over the speaker's head */
		LOCAL,
		/** Messages from the game itself */
		GAME,
		/** The raids' friends-chat notifications: only a completion or a time, names taken out (Outside's) */
		COMPLETION,
		/** Private, friends, clan and group chat, and notifications that name other players */
		NEVER
	}

	static ChatKind chatKind(ChatMessageType type)
	{
		switch (type)
		{
			case PUBLICCHAT:
			case MODCHAT:
			case AUTOTYPER:
			case MODAUTOTYPER:
				return ChatKind.LOCAL;
			case GAMEMESSAGE:
			case ENGINE:
			case SPAM:
			case CONSOLE:
			case ITEM_EXAMINE:
			case NPC_EXAMINE:
			case OBJECT_EXAMINE:
			case DIALOG:
			case MESBOX:
			case NPC_SAY:
			case LEVELUPMESSAGE:
			case WELCOME:
			case DIDYOUKNOW:
			case TENSECTIMEOUT:
				return ChatKind.GAME;
			case FRIENDSCHATNOTIFICATION:
				return ChatKind.COMPLETION;
			default:
				return ChatKind.NEVER;
		}
	}

	/** Whether a friends-chat notification is one kept: a completion or a time. */
	static boolean completionLine(String text)
	{
		return text != null && COMPLETION.matcher(text).find();
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		String text = Text.removeTags(event.getMessage());
		// (the kill: the game's count line ends an automatic recording a few ticks on)
		String counted = recording != null && event.getType() == ChatMessageType.GAMEMESSAGE ? killName(text) : null;
		if (counted != null)
		{
			Presence.Area raid = raidArea();
			if (delve)
			{
				// (a delve: each level's kill passes by, and nothing's its moment but the claim, a pet or the fall; round
				// four)
			}
			else if (run != null)
			{
				// (a run: the Gauntlet's completion line ("Your Gauntlet completion count is: N.", as RuneLite's chat
				// commands read it) and Sol Heredit's kill line end nothing: the chest or the claim does; round six)
				runKilled(counted);
			}
			else if (raid != null)
			{
				// (in a raid, nothing ends it here and nothing's its moment: the raid's own line is noted, a boss's inside
				// it passed by; the treasure room's leaving ends it, the chest is its moment; round three)
				if (raidCompletion(text, counted, raid.name) && raidDone < 0)
				{
					raidDone = whole();
				}
			}
			else
			{
				// (where it started decides, the table (11/22/2026): a wave's, a sub-boss's or a moon's line before the
				// chest passes by; one of several bosses with another fought still up (a Dagannoth King's brothers) is
				// noted and goes on, the last one's ends it; by hand, or for a listed NPC, any count line is the kill)
				Presence.Area at = automatic ? area : null;
				EncounterBosses.Boss row = EncounterBosses.forArea(at);
				boolean several = row != null && row.end == EncounterBosses.End.LAST;
				String why = killEnds(at, text, several && otherBossUp(counted));
				if (why != null)
				{
					if (automatic && endAt < 0)
					{
						// (a chest's line: the most it waits for the chest's window, which pulls it to LOOT_AFTER)
						endAt = whole() + ("looted".equals(why) ? DROP_WAIT : AFTER_KILL);
						endWhy = why;
					}
					// (the count line came: the kill's with credit, whatever ended it; 11/22/2026)
					noCredit = false;
					// (the scene moment's kill, by hand or not: its still scene taken now; of several, the last one's)
					if (scene != null)
					{
						if (several && scene.killed())
						{
							scene.lastKill(whole(), counted);
						}
						else
						{
							scene.kill(whole(), counted);
						}
					}
				}
				else if (several && scene != null)
				{
					// (one of several down, another fought still up: the moment's kill for now, the last one's when it comes)
					scene.kill(whole(), counted);
				}
			}
		}
		if (event.getType() == ChatMessageType.GAMEMESSAGE)
		{
			glimpseLine(text);
		}
		else if (event.getType() == ChatMessageType.MESBOX && DIARY_LINE.matcher(text).matches())
		{
			// (a diary's tier comes in a message box)
			glimpseLine(text);
		}
		if (recording == null)
		{
			return;
		}
		// (a raid over for the player while the party may go on: round eight)
		if (event.getType() == ChatMessageType.GAMEMESSAGE && RAID_OVER_LINE.matcher(text).matches() && raidArea() != null)
		{
			raidOver = true;
		}
		// (a pet: the game's own line, as Dink reads it; round four)
		if (event.getType() == ChatMessageType.GAMEMESSAGE && PET_LINE.matcher(text).matches())
		{
			petLine(text);
		}
		else if (petAt >= 0 && event.getType() == ChatMessageType.GAMEMESSAGE && scene != null)
		{
			Matcher named = PET_NAMED.matcher(text);
			if (named.matches())
			{
				scene.petName(named.group(1));
			}
		}
		ChatKind kind = chatKind(event.getType());
		if (kind == ChatKind.NEVER || kind == ChatKind.COMPLETION && !completionLine(text))
		{
			return;
		}
		JsonObject line = emit("chat");
		line.addProperty("type", event.getType().name());
		if (kind == ChatKind.LOCAL)
		{
			// The speaker by index only: the name is used to find them and never written
			line.add("who", EncounterSnap.ref(client, speaker(event.getName())));
		}
		line.addProperty("text", kind == ChatKind.COMPLETION ? scrub(text, othersKnown()) : text);
	}

	/**
	 * A new collection log slot the game told by its pop-up, in the chat line's own words (OutsidePlugin's SlotPopup;
	 * 12/16/2026): what the chat line would have done. Outside a fight, a glimpse (the slot's switch ticked); in one, a
	 * line in the recording as the chat line's, marked "popup", so its slots name it (EncounterStrip) and a pet's name
	 * is read from it.
	 */
	public void popupSlot(String line)
	{
		glimpseLine(line);
		if (recording == null)
		{
			return;
		}
		if (petAt >= 0 && scene != null)
		{
			Matcher named = PET_NAMED.matcher(line);
			if (named.matches())
			{
				scene.petName(named.group(1));
			}
		}
		JsonObject l = emit("chat");
		l.addProperty("type", ChatMessageType.GAMEMESSAGE.name());
		l.addProperty("text", line);
		l.addProperty("popup", true);
	}

	/** A game message that may be a glimpse: one starts (outside an encounter, where one may start), or the one running
	 *  waits its few ticks again for another (two levels at once). */
	private void glimpseLine(String text)
	{
		Object[] g = glimpseOf(text);
		if (g == null || !host.glimpse((String) g[0], (Integer) g[2], (String) g[1]))
		{
			return;
		}
		glimpseStart(g);
	}

	/** A glimpse begins (outside an encounter, where one may start), or the one running waits its few ticks again. */
	private void glimpseStart(Object[] g)
	{
		if (recording != null)
		{
			mark((String) g[0], (String) g[1]);
			if (glimpse != null)
			{
				glimpseEnd = Math.max(glimpseEnd, whole() + GLIMPSE_TICKS);
			}
			return;
		}
		if ((GLIMPSE_DROP.equals(g[0]) || GLIMPSE_PURPLE.equals(g[0])) && encounterEnded >= 0 && client.getTickCount() - encounterEnded <= DROP_AFTER)
		{
			return;
		}
		if (!mayStart())
		{
			return;
		}
		glimpseNext = (String) g[0];
		start((String) g[1], true, null, Collections.emptySet(), 1, null, null, 0);
		glimpseEnd = whole() + GLIMPSE_TICKS;
		// (a clue's line can come after its casket's window opened: the window read now, as it would have been)
		if (GLIMPSE_CLUE.equals(g[0]) && recording != null && client.getWidget(InterfaceID.TRAIL_REWARDSCREEN, 0) != null)
		{
			rewardWindow(InterfaceID.TRAIL_REWARDSCREEN);
		}
	}

	/**
	 * A moment of one of update 11's kinds, read by the plugin (a drop worth the setting, a kill count's milestone, a
	 * purple, a clue, a quest, a diary, a level past 99, an experience milestone, a death), its setting already ticked:
	 * a glimpse, or a mark on the recording running.
	 */
	public void moment(String kind, String label)
	{
		glimpseStart(new Object[]{kind, label, 0});
	}

	/** A mark on the recording running: what else happened in it (its kind and words), each once; none for the
	 *  glimpse's own, nor for a log slot in an encounter (the encounter names its slots already). */
	private void mark(String kind, String what)
	{
		if (recording == null || what == null || glimpse == null && (GLIMPSE_SLOT.equals(kind) || GLIMPSE_DEATH.equals(kind))
			|| kind.equals(glimpse) && what.equals(glimpseWhat) || GLIMPSE_DROP.equals(kind) && purpleAlready(marks, glimpse, glimpseWhat, what)
			|| marks.size() >= MARKS_MOST || !marks.add(kind + "\n" + what))
		{
			return;
		}
		JsonObject line = emit("mark");
		line.addProperty("kind", kind);
		line.addProperty("what", what);
	}

	/** Whether a big drop is the purple already marked (or the purple glimpse's own): said once, as the purple
	 *  (12/06/2026: the local world's raid read "a purple +1", the +1 the same scroll as a big drop). */
	static boolean purpleAlready(java.util.Collection<String> marks, String glimpse, String glimpseWhat, String drop)
	{
		if (GLIMPSE_PURPLE.equals(glimpse) && glimpseWhat != null && drop.startsWith(glimpseWhat + " worth "))
		{
			return true;
		}
		for (String m : marks)
		{
			if (m.startsWith(GLIMPSE_PURPLE + "\n") && drop.startsWith(m.substring(GLIMPSE_PURPLE.length() + 1) + " worth "))
			{
				return true;
			}
		}
		return false;
	}

	// ---- a pet (11/21/2026, round four; Jace: "Pet rolls from bosses/raid loot chests are counted as moments,
	// correct?"): the game's line, then the pet beside the player (the follower that wasn't out before) or in the
	// backpack; a `pet` line at the message and a `pet_seen` line when it appears; the moment has both, the line's
	// picture as the chatbox showed it.

	/** The game's pet line: written, the moment told, and the pet looked for over the next PET_WAIT ticks. */
	private void petLine(String text)
	{
		if (petAt >= 0)
		{
			return;
		}
		String kind = text.contains("would have been") ? "duplicate" : text.contains("backpack") ? "backpack" : "follower";
		petAt = whole();
		petWaiting = !"duplicate".equals(kind);
		NPC f = client.getFollower();
		followerBefore = f == null ? -1 : f.getIndex();
		invAtPet = counts(client.getItemContainer(InventoryID.INV));
		JsonObject line = emit("pet");
		line.addProperty("text", text);
		line.addProperty("kind", kind);
		if (scene != null)
		{
			petChat = new EncounterScene.Window("chat", null, -1, text, new ArrayList<>());
			scene.pet(whole(), kind, petChat);
		}
		// (its row in the chatbox as drawn: the `window` line and the moment's second picture; round five)
		shoot("chat", -1, text, new ArrayList<>(), -1, false, petChat);
		// (an ending already due waits for it: petHolds)
	}

	/** Each tick while it's awaited: the follower out now that wasn't before is the pet; past PET_WAIT, given up. */
	private void petLook()
	{
		NPC f = client.getFollower();
		if (f != null && f.getIndex() != followerBefore)
		{
			petIs(f, -1);
			return;
		}
		if (whole() > petAt + PET_WAIT)
		{
			petWaiting = false;
		}
	}

	/** The pet seen: an NPC beside them ({@code npc}), or an item come into the backpack ({@code item}). */
	private void petIs(NPC npc, int item)
	{
		petWaiting = false;
		JsonObject line = emit("pet_seen");
		String name = null;
		if (npc != null)
		{
			defineNpc(npc);
			line.add("who", EncounterSnap.ref(client, npc));
			line.addProperty("npc", npc.getId());
			name = npc.getName() == null ? null : Text.removeTags(npc.getName());
		}
		else
		{
			defineItem(item);
			line.addProperty("item", item);
			ItemComposition def = client.getItemDefinition(item);
			name = def == null ? null : Text.removeTags(def.getName());
		}
		if (name != null)
		{
			line.addProperty("name", name);
		}
		if (scene != null)
		{
			scene.petSeen(whole(), npc == null ? -1 : npc.getId(), item, name);
		}
	}

	/** Whether an ending due waits for a pet: its line came, and it's still awaited, or seen (or its line came) less than
	 *  PET_AFTER ticks ago. */
	private boolean petHolds()
	{
		if (petAt < 0 || scene == null)
		{
			return false;
		}
		return petWaiting || whole() <= petAt + EncounterScene.PET_AFTER || petSeenAt() >= 0 && whole() <= petSeenAt() + EncounterScene.PET_AFTER;
	}

	private int petSeenAt()
	{
		return scene == null ? -1 : scene.petSeenTick();
	}

	/** An NPC come beside them while a pet's awaited, one that can be picked up: the pet (when the client's follower
	 *  isn't told). */
	private void petSpawned(NPC npc)
	{
		Player me = client.getLocalPlayer();
		if (!petWaiting || me == null || npc.getWorldLocation().distanceTo(me.getWorldLocation()) > 3)
		{
			return;
		}
		net.runelite.api.NPCComposition def = npc.getTransformedComposition();
		if (def == null)
		{
			return;
		}
		for (String act : def.getActions())
		{
			if (act != null && "Pick-up".equals(Text.removeTags(act)))
			{
				petIs(npc, -1);
				return;
			}
		}
	}

	/** The inventory changed while a pet's awaited: an untradeable single item come in is the pet in the backpack. */
	private void petInBackpack(ItemContainer inv)
	{
		if (!petWaiting)
		{
			return;
		}
		for (int[] it : gained(invAtPet, itemsOf(inv)))
		{
			ItemComposition def = client.getItemDefinition(it[0]);
			if (it[1] == 1 && def != null && !def.isTradeable() && !def.isStackable())
			{
				petIs(null, it[0]);
				return;
			}
		}
	}

	/** The pet's line in the chatbox, where it's drawn on the canvas: the line's row across the chatbox (a pixel over and
	 *  under), the newest that has its text; null while it isn't drawn (the chatbox closed, or not yet). */
	private java.awt.Rectangle chatLineBounds(String text)
	{
		Widget area = client.getWidget(InterfaceID.Chatbox.SCROLLAREA);
		if (area == null || area.isHidden() || text == null)
		{
			return null;
		}
		java.awt.Rectangle box = area.getBounds();
		if (box == null || box.width <= 0 || box.height <= 0)
		{
			return null;
		}
		java.awt.Rectangle best = null;
		Widget[] kids = area.getDynamicChildren();
		for (int k = 0; kids != null && k < kids.length; k++)
		{
			Widget w = kids[k];
			String t = w == null || w.getText() == null ? "" : Text.removeTags(w.getText());
			if (w == null || w.isHidden() || !t.contains(text))
			{
				continue;
			}
			java.awt.Rectangle b = w.getBounds();
			if (b == null || b.height <= 0 || !box.intersects(b))
			{
				continue;
			}
			if (best == null || b.y > best.y)
			{
				best = b;
			}
		}
		if (best == null)
		{
			return null;
		}
		java.awt.Rectangle row = new java.awt.Rectangle(box.x, best.y - 1, box.width, best.height + 2).intersection(box);
		return row.isEmpty() ? null : row;
	}

	/** Every other player's name the client knows now: the scene's and the friends chat's (not the player's own). */
	private Set<String> othersKnown()
	{
		Set<String> names = new HashSet<>();
		for (Player player : client.getTopLevelWorldView().players())
		{
			if (player.getName() != null && player != client.getLocalPlayer())
			{
				names.add(Text.removeTags(player.getName()));
			}
		}
		FriendsChatManager fc = client.getFriendsChatManager();
		if (fc != null)
		{
			for (FriendsChatMember m : fc.getMembers())
			{
				if (m != null && m.getName() != null)
				{
					names.add(Text.removeTags(m.getName()));
				}
			}
		}
		Player me = client.getLocalPlayer();
		if (me != null && me.getName() != null)
		{
			names.remove(Text.removeTags(me.getName()));
		}
		return names;
	}

	/** Names taken out of a text, however the game writes them: any case, and with spaces, non-breaking spaces,
	 *  underscores or hyphens between their words (his Names.scrub) */
	static String scrub(String text, Set<String> names)
	{
		if (text == null || text.isEmpty() || names.isEmpty())
		{
			return text;
		}
		List<String> sorted = new ArrayList<>(names);
		sorted.sort((a, b) -> b.length() - a.length());
		String out = text;
		for (String name : sorted)
		{
			String[] words = name.replace(' ', ' ').trim().split("[ _-]+");
			StringBuilder re = new StringBuilder("(?<![A-Za-z0-9])");
			int kept = 0;
			for (String word : words)
			{
				if (word.isEmpty())
				{
					continue;
				}
				if (kept++ > 0)
				{
					re.append("[ _\\u00A0-]");
				}
				re.append(Pattern.quote(word));
			}
			if (kept > 0)
			{
				out = Pattern.compile(re.append("(?![A-Za-z0-9])").toString(), Pattern.CASE_INSENSITIVE).matcher(out)
					.replaceAll(Matcher.quoteReplacement("<player>"));
			}
		}
		return out;
	}

	private Player speaker(String name)
	{
		if (name == null)
		{
			return null;
		}
		String wanted = Text.toJagexName(Text.removeTags(name));
		for (Player player : client.getTopLevelWorldView().players())
		{
			if (player.getName() != null && Text.toJagexName(player.getName()).equalsIgnoreCase(wanted))
			{
				return player;
			}
		}
		return null;
	}

	@Subscribe
	public void onOverheadTextChanged(OverheadTextChanged event)
	{
		Actor actor = event.getActor();
		if (recording == null || actor == null)
		{
			return;
		}
		JsonObject line = emit("say");
		line.add("who", EncounterSnap.ref(client, actor));
		line.addProperty("text", Text.removeTags(event.getOverheadText()));
	}

	@Subscribe
	public void onItemSpawned(ItemSpawned event)
	{
		// Unlike objects, ground items aren't in the map dump: the ones already lying there when a map loads arrive as
		// spawns during the load, so they're recorded then too
		if (recording != null)
		{
			defineItem(event.getItem().getId());
			JsonObject line = emit("item");
			line.addProperty("id", event.getItem().getId());
			line.addProperty("qty", event.getItem().getQuantity());
			EncounterSnap.tile(line, client.getTopLevelWorldView(), event.getTile().getLocalLocation(), event.getTile().getPlane());
			// (the drop, for the scene moment: the recording holds on till it's landed and a few ticks more; not what a
			// map's load brings)
			if (scene != null && client.getGameState() == GameState.LOGGED_IN
				&& scene.itemLanded(whole(), event.getItem(), event.getTile().getLocalLocation(), event.getTile().getPlane())
				&& "killed".equals(endWhy) && endAt >= 0)
			{
				endAt = Math.max(endAt, whole() + AFTER_KILL + 1);
			}
		}
	}

	@Subscribe
	public void onItemDespawned(ItemDespawned event)
	{
		if (recordingObjects())
		{
			JsonObject line = emit("item_gone");
			line.addProperty("id", event.getItem().getId());
			EncounterSnap.tile(line, client.getTopLevelWorldView(), event.getTile().getLocalLocation(), event.getTile().getPlane());
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (recording == null)
		{
			return;
		}
		if (event.getContainerId() == InventoryID.INV)
		{
			containers(event.getItemContainer(), "inv");
			petInBackpack(event.getItemContainer());
			corpseLoot(event.getItemContainer());
			gauntletChest(event.getItemContainer());
		}
		else if (event.getContainerId() == InventoryID.WORN)
		{
			containers(event.getItemContainer(), "worn");
		}
		// (a reward window's inventory filled after its window opened)
		Chest w = waitingFor;
		if (w != null && event.getContainerId() == w.inv)
		{
			List<int[]> got = itemsOf(event.getItemContainer());
			if (!got.isEmpty())
			{
				loot(w.source, got, w.window, false);
			}
		}
	}

	// ---- the loot (11/21/2026, round three; ghillie's claude/outstation.md, "Encounters, round three"): from a reward
	// window (a raid's chest, Barrows', the Lunar Chest, the Colosseum's), Doom of Mokhaiotl's pile, or a corpse looted;
	// one loot line each, and the scene moment's anchor. Items that land on the ground are the item lines, as before.

	/** A reward window loaded: its reward read now, or once its inventory fills (a few ticks at most). */
	private void rewardWindow(int group)
	{
		for (Chest c : CHESTS)
		{
			if (c.window == group && c.inv == InventoryID.DOM_LOOTPILE)
			{
				// (Doom's level-end window shows the pile before it's claimed: the claim is its loot, below; but the window
				// is the level's offer, taken each time it opens; round five, Jace: "I'd like if the replay showed loot too
				// for each level". Between levels the pile is in DOM_LOOTPILE_DURING (935), DOM_LOOTPILE (923) sent empty
				// till the claim: the game's own Investigate sends both, then opens 919 (rsprox captures of delves 1-4,
				// the local world's TSPS session, 11/23/2026); reading 923 here had left every level's picture waiting
				// on nothing, and SaluteCFlagg's delve showed none)
				shoot(BURROW, c.window, null, null, InventoryID.DOM_LOOTPILE_DURING, false, null);
				continue;
			}
			if (c.window != group)
			{
				continue;
			}
			if (CLUE_CASKET.equals(c.source) && !GLIMPSE_CLUE.equals(glimpse))
			{
				continue;
			}
			if (c.inv == InventoryID.TOB_CHESTS && !inTobChestRegion())
			{
				continue;
			}
			List<int[]> got = itemsOf(client.getItemContainer(c.inv));
			if (looted.contains(c.source))
			{
				// (opened again: its loot line was written, but the window's shown again; round five)
				shoot("chest", c.window, null, null, c.inv, false, null);
			}
			else if (!got.isEmpty())
			{
				loot(c.source, got, c.window, false);
			}
			else
			{
				waitingFor = c;
				waitingUntil = whole() + 5;
			}
		}
	}

	/** Doom of Mokhaiotl's pile claimed (the game's script as it's taken, as the Loot Tracker reads it). */
	@Subscribe
	public void onScriptPreFired(net.runelite.api.events.ScriptPreFired event)
	{
		if (recording != null && event.getScriptId() == DOM_LOOT_CLAIM)
		{
			List<int[]> got = itemsOf(client.getItemContainer(InventoryID.DOM_LOOTPILE));
			if (!got.isEmpty())
			{
				loot("Doom of Mokhaiotl", got, InterfaceID.DOM_END_LEVEL_UI, false);
			}
		}
	}

	/** Theatre of Blood's chests' window counts only in its treasure room or lobby (the Loot Tracker's own check). */
	private boolean inTobChestRegion()
	{
		Player me = client.getLocalPlayer();
		WorldPoint at = OutsidePlugin.here(client, me);
		int r = at == null ? -1 : at.getRegionID();
		return r == TOB_CHEST_REGION || r == TOB_LOBBY;
	}

	/** What the player chose to open or loot (an object's or an NPC's menu option): kept, never written, so the loot line
	 *  can say where its loot came from; and the inventory as it was, for a corpse's loot. */
	@Subscribe
	public void onMenuOptionClicked(net.runelite.api.events.MenuOptionClicked event)
	{
		if (recording == null)
		{
			// (the way into a run clicked: armed for the map of its instance; round six)
			net.runelite.api.MenuAction act = event.getMenuAction();
			Run r = act != null && act.name().startsWith("GAME_OBJECT_")
				? runEntered(event.getId(), Text.removeTags(event.getMenuOption() == null ? "" : event.getMenuOption())) : null;
			if (r != null)
			{
				armed = r;
				armedAt = tickNow;
			}
			return;
		}
		String option = Text.removeTags(event.getMenuOption() == null ? "" : event.getMenuOption());
		// (the player's next action lets a chat line's picture go; round five)
		shotsActed();
		// (which kind of click and where in the scene, for the replay's click crosses; round five)
		mark(event);
		// (a delve: the burrow's Leave, after the claim, ends it a few ticks on (Jace, 11/21/2026: "it should only end when
		// the player dies or after they claim their loot and press the leave button on the burrow"); the Mokha Loot
		// Tracker reads the same option; round four)
		if (delve && "Leave".equals(option)
			&& ((event.getParam1() >>> 16) == InterfaceID.DOM_END_LEVEL_UI || delveClaimed))
		{
			delveLeave = whole();
			if (automatic)
			{
				endAt = whole() + LOOT_AFTER;
				endWhy = delveClaimed ? "claimed" : "left";
			}
			return;
		}
		// (Araxxor's corpse: Destroy, for a better chance at the pet and no loot (the wiki: "Harvest, Destroy", a prompt
		// after); kept till the corpse goes; round four)
		NPC on = event.getMenuEntry() == null ? null : event.getMenuEntry().getNpc();
		if (FORFEIT_OPTIONS.contains(option) && on != null && scene != null && scene.killed() && raidArea() == null)
		{
			destroyIndex = on.getIndex();
			destroyTick = whole();
			destroyId = on.getId();
			destroyName = on.getName() == null ? null : Text.removeTags(on.getName());
			invAtDestroy = counts(client.getItemContainer(InventoryID.INV));
			clickedAt = on.getLocalLocation();
			clickedPlane = client.getTopLevelWorldView().getPlane();
			clickedId = on.getId();
			clickedIndex = on.getIndex();
			clickedKind = "npc";
			clickedName = destroyName;
			clickedOption = option;
			clickedTick = whole();
			return;
		}
		if (!LOOT_OPTIONS.contains(option))
		{
			return;
		}
		clickedOption = option;
		if (on != null && on.getIndex() == destroyIndex)
		{
			// (Destroy's prompt answered no, and harvested after all)
			destroyIndex = -1;
		}
		WorldView wv = client.getTopLevelWorldView();
		net.runelite.api.MenuAction a = event.getMenuAction();
		NPC npc = event.getMenuEntry() == null ? null : event.getMenuEntry().getNpc();
		if (npc != null)
		{
			clickedAt = npc.getLocalLocation();
			clickedPlane = wv.getPlane();
			clickedId = npc.getId();
			clickedIndex = npc.getIndex();
			clickedKind = "npc";
			clickedName = npc.getName() == null ? null : Text.removeTags(npc.getName());
		}
		else if (a != null && a.name().startsWith("GAME_OBJECT_"))
		{
			clickedAt = LocalPoint.fromScene(event.getParam0(), event.getParam1(), wv);
			clickedPlane = wv.getPlane();
			clickedId = event.getId();
			clickedIndex = -1;
			clickedKind = "obj";
			net.runelite.api.ObjectComposition def = client.getObjectDefinition(event.getId());
			if (def != null && def.getImpostorIds() != null)
			{
				net.runelite.api.ObjectComposition imp = def.getImpostor();
				def = imp != null ? imp : def;
			}
			clickedName = def == null ? null : Text.removeTags(def.getName());
		}
		else
		{
			return;
		}
		clickedTick = whole();
		invBefore = counts(client.getItemContainer(InventoryID.INV));
		invSeen = invBefore;
		wornSeen = counts(client.getItemContainer(InventoryID.WORN));
	}

	/** Whether the last click was within {@code ticks} ticks, and not from the future (a click from before the clock
	 *  began again; 11/25/2026). */
	private boolean clickedWithin(int ticks)
	{
		int since = whole() - clickedTick;
		return since >= 0 && since <= ticks;
	}

	/** A container's items, [id, quantity] each, the empty slots left out. */
	static List<int[]> itemsOf(ItemContainer c)
	{
		List<int[]> out = new ArrayList<>();
		if (c == null)
		{
			return out;
		}
		for (Item item : c.getItems())
		{
			if (item != null && item.getId() >= 0 && item.getQuantity() > 0)
			{
				out.add(new int[]{item.getId(), item.getQuantity()});
			}
		}
		return out;
	}

	/** A container's count of each item (stacks and slots added up). */
	static Map<Integer, Long> counts(ItemContainer c)
	{
		Map<Integer, Long> m = new HashMap<>();
		for (int[] it : itemsOf(c))
		{
			m.merge(it[0], (long) it[1], Long::sum);
		}
		return m;
	}

	/** What an inventory gained over what it had (each item's count up), in the order of {@code now}'s slots. */
	static List<int[]> gained(Map<Integer, Long> before, List<int[]> now)
	{
		Map<Integer, Long> after = new java.util.LinkedHashMap<>();
		for (int[] it : now)
		{
			after.merge(it[0], (long) it[1], Long::sum);
		}
		List<int[]> out = new ArrayList<>();
		for (Map.Entry<Integer, Long> e : after.entrySet())
		{
			long up = e.getValue() - before.getOrDefault(e.getKey(), 0L);
			if (up > 0)
			{
				out.add(new int[]{e.getKey(), (int) Math.min(Integer.MAX_VALUE, up)});
			}
		}
		return out;
	}

	/** The inventory changed: after a click on a corpse (an NPC's loot option, a kill this recording, outside a raid),
	 *  what it gained is the corpse's loot (Jace, 11/21/2026: Araxxor's, the Maggot King's: "the loot goes into the
	 *  inventory"; the ground only when it's full, and that's the item lines). */
	private void corpseLoot(ItemContainer inv)
	{
		if (!"npc".equals(clickedKind) || FORFEIT_OPTIONS.contains(clickedOption) || !clickedWithin(CORPSE_TAKE)
			|| looted.contains("corpse") || scene == null
			|| !scene.killed() || raidArea() != null)
		{
			return;
		}
		// (each change against the last: the first that gained something other than what was eaten, drunk or taken off
		// is the loot; a dose drunk as the corpse was clicked had been taken for it, 11/25/2026)
		List<int[]> now = itemsOf(inv);
		Map<Integer, Long> worn = counts(client.getItemContainer(InventoryID.WORN));
		List<int[]> got = lootGained(invSeen, now, wornSeen, worn, this::itemName);
		invSeen = counts(inv);
		wornSeen = worn;
		if (!got.isEmpty())
		{
			loot("corpse", got, -1, true);
		}
	}

	private String itemName(int id)
	{
		net.runelite.api.ItemComposition def = client.getItemDefinition(id);
		return def == null ? null : def.getName();
	}

	/** An item's name less its dose or a "Half a": a potion's (4) and (3), a pie and its half, one thing. */
	static String baseName(String name)
	{
		if (name == null)
		{
			return "";
		}
		return name.toLowerCase(java.util.Locale.ROOT).replaceAll("\\(\\d+\\)$", "").replaceFirst("^half an? ", "")
			.replaceFirst("^(?:\\d/\\d|part) ", "").trim();
	}

	/** What a change to the inventory gained as loot: its gain over {@code before}, less what the worn equipment lost
	 *  over the same change (gear taken off) and any item that's one the change used up in another form (a dose drunk,
	 *  a pie half eaten: the same name less its dose or "Half a"). In the order of {@code now}'s slots. */
	static List<int[]> lootGained(Map<Integer, Long> before, List<int[]> now, Map<Integer, Long> wornBefore,
		Map<Integer, Long> wornNow, java.util.function.IntFunction<String> names)
	{
		Map<Integer, Long> after = new java.util.LinkedHashMap<>();
		for (int[] it : now)
		{
			after.merge(it[0], (long) it[1], Long::sum);
		}
		java.util.Set<String> used = new java.util.HashSet<>();
		for (Map.Entry<Integer, Long> e : before.entrySet())
		{
			if (after.getOrDefault(e.getKey(), 0L) < e.getValue())
			{
				used.add(baseName(names.apply(e.getKey())));
			}
		}
		List<int[]> out = new ArrayList<>();
		for (Map.Entry<Integer, Long> e : after.entrySet())
		{
			long off = Math.max(0, wornBefore.getOrDefault(e.getKey(), 0L) - wornNow.getOrDefault(e.getKey(), 0L));
			long up = e.getValue() - before.getOrDefault(e.getKey(), 0L) - off;
			if (up <= 0)
			{
				continue;
			}
			String base = baseName(names.apply(e.getKey()));
			if (!base.isEmpty() && used.contains(base))
			{
				continue;
			}
			out.add(new int[]{e.getKey(), (int) Math.min(Integer.MAX_VALUE, up)});
		}
		return out;
	}

	/** The inventory changed in a Gauntlet run: after a click on its reward chest, what it gained is the run's loot, as a
	 *  corpse's is (no window: the inventory's own lines, and the moment's plain panel titled with the run's name). The
	 *  extra items the game drops when the inventory's short of room are the item lines, as ever. Round six. */
	private void gauntletChest(ItemContainer inv)
	{
		if (run == null || !run.gauntlet || !"obj".equals(clickedKind) || !GAUNTLET_CHESTS.contains(clickedId)
			|| !clickedWithin(CORPSE_TAKE) || looted.contains(run.name))
		{
			return;
		}
		List<int[]> got = gained(invBefore, itemsOf(inv));
		if (!got.isEmpty())
		{
			loot(run.name, got, -1, "inventory");
		}
	}

	/** Whether a kill's corpse is still there to loot (an NPC of the killed one's name near them, with a loot option and
	 *  no Attack), so the recording waits for it, CORPSE_WAIT ticks at most. */
	private boolean corpseWaiting()
	{
		if (scene == null || !scene.killed() || whole() >= scene.killTick() + CORPSE_WAIT)
		{
			return false;
		}
		Player me = client.getLocalPlayer();
		String killed = scene.killNpc();
		if (me == null || killed == null)
		{
			return false;
		}
		for (NPC npc : client.getTopLevelWorldView().npcs())
		{
			net.runelite.api.NPCComposition def = npc.getTransformedComposition();
			String name = npc.getName() == null ? "" : Text.removeTags(npc.getName());
			// (the killed one's name, or one fought: the Royal Titans' count line names neither titan, and each falls
			// where it stood with its own name, Branda the Fire Queen's and Eldric the Ice King's; round four)
			// (or its corpse by name: "Maggot King Corpse", 11/22/2026)
			if (def == null || !(name.equalsIgnoreCase(killed) || name.equalsIgnoreCase(killed + " Corpse") || scene.fought(name))
				|| npc.getWorldLocation().distanceTo(me.getWorldLocation()) > 15)
			{
				continue;
			}
			boolean loot = false, attack = false;
			for (String act : def.getActions())
			{
				if (act != null)
				{
					loot |= LOOT_OPTIONS.contains(Text.removeTags(act));
					attack |= "Attack".equals(Text.removeTags(act));
				}
			}
			if (loot && !attack)
			{
				corpseOf = name;
				return true;
			}
		}
		return false;
	}

	/**
	 * A loot line (Outside's own kind, round three): where it came from (the chest or corpse the player last chose to
	 * open or loot, within 30 ticks; else the nearest thing named a chest within 10 tiles; else the player), the source
	 * ("Chambers of Xeric", "Lunar Chest", "corpse"), the window it came in, and each item with its GE price and high
	 * alchemy value, each. Once a source a recording; the scene moment's anchor; a boss outside a raid ends a few ticks
	 * on.
	 */
	private void loot(String source, List<int[]> items, int window, boolean corpse)
	{
		loot(source, items, window, corpse ? "inventory" : "reward");
	}

	/** {@code kind}: "reward", "inventory" (a corpse looted), "destroyed" (a corpse destroyed: no window, no picture). */
	private void loot(String source, List<int[]> items, int window, String kind)
	{
		boolean corpse = !"reward".equals(kind);
		if (!looted.add(source))
		{
			return;
		}
		if (waitingFor != null && source.equals(waitingFor.source))
		{
			waitingFor = null;
		}
		WorldView wv = client.getTopLevelWorldView();
		Player me = client.getLocalPlayer();
		for (int[] it : items)
		{
			defineItem(it[0]);
		}
		JsonObject line = emit("loot");
		line.addProperty("source", source);
		LocalPoint at = null;
		int plane = wv.getPlane();
		JsonObject from = null;
		if (clickedAt != null && clickedWithin(30))
		{
			at = clickedAt;
			plane = clickedPlane;
			from = new JsonObject();
			from.addProperty("kind", clickedKind);
			from.addProperty("id", clickedId);
			if (clickedName != null)
			{
				from.addProperty("name", clickedName);
			}
		}
		else
		{
			Object[] near = nearestChest(wv, me);
			if (near != null)
			{
				at = (LocalPoint) near[0];
				from = (JsonObject) near[1];
			}
		}
		if (at == null && me != null)
		{
			at = me.getLocalLocation();
		}
		EncounterSnap.tile(line, wv, at, plane);
		// (the Gauntlet's chest: a chest whose loot goes into the inventory, "into": "inventory", titled by the run, as a
		// chest's window titles it; round six)
		boolean runChest = corpse && run != null && run.name.equals(source);
		line.addProperty("at", from != null ? (corpse && !runChest ? "corpse" : "chest") : "player");
		if (runChest)
		{
			line.addProperty("into", "inventory");
			line.addProperty("title", source);
		}
		// (a corpse's: what the player chose, "harvest" or "destroy" (Araxxor's), "loot"...; round four)
		else if (corpse && clickedOption != null)
		{
			line.addProperty("choice", clickedOption.toLowerCase(java.util.Locale.ROOT));
		}
		if (from != null)
		{
			line.add("from", from);
		}
		if (window >= 0)
		{
			line.addProperty("window", window);
			String title = windowTitle(window);
			if (title != null)
			{
				line.addProperty("title", title);
			}
		}
		JsonArray list = new JsonArray();
		List<EncounterScene.Loot> scened = new ArrayList<>();
		for (int[] it : items)
		{
			long[] p = host.prices(it[0]);
			JsonObject o = new JsonObject();
			o.addProperty("id", it[0]);
			o.addProperty("qty", it[1]);
			o.addProperty("ge", p == null ? 0 : p[0]);
			o.addProperty("ha", p == null ? 0 : p[1]);
			list.add(o);
			ItemComposition def = client.getItemDefinition(it[0]);
			scened.add(new EncounterScene.Loot(it[0], it[1], p == null ? 0 : p[0], p == null ? 0 : p[1],
				def == null ? null : Text.removeTags(def.getName())));
		}
		line.add("items", list);
		// (the scene moment: the chest's opening, the window as the player saw it laid over)
		EncounterScene.Window w = null;
		if (scene != null)
		{
			w = new EncounterScene.Window(kind, source, window,
				window >= 0 ? windowTitle(window) : "destroyed".equals(kind) ? clickedOption : runChest ? source : null, scened);
			scene.loot(whole(), w, at, plane);
		}
		// (its picture a few client cycles on, once the window's laid out and drawn with its items, for its `window` line
		// and the moment both. Doom's claim is a picture of the burrow's window again. None for a corpse: Jace, 11/21/2026,
		// round five, of the inventory's crop popping in and out, "I just want to make sure the loot and inventory windows
		// look clean and true to the game": the replay shows the inventory itself from its `items` lines, and the moment
		// the items gained as a plain panel in the game's colours)
		if (!corpse)
		{
			boolean burrow = window == InterfaceID.DOM_END_LEVEL_UI;
			shoot(burrow ? "burrow" : "chest", window, window >= 0 ? windowTitle(window) : null, items, -1, burrow, w);
		}
		// (a boss outside a raid: ends a few ticks after its loot; a raid goes on to its treasure room's door)
		boolean raid = raidArea() != null;
		for (Chest c : CHESTS)
		{
			raid |= c.raid && c.source.equals(source);
		}
		// (a delve's claim: it goes on to the burrow's Leave; round four)
		if (DOOM.equals(source))
		{
			delveClaimed = true;
		}
		if (automatic && run == COLOSSEUM && COLOSSEUM.name.equals(source))
		{
			// (the Colosseum's claim: noted, nothing ended; the run ends when the player leaves the arena, "claimed"
			// (runEnding). 11/21/2026, Jace: "it should end when you leave the arena")
		}
		else if (automatic && !raid && !delve)
		{
			endAt = Math.max(endAt, whole() + LOOT_AFTER);
			if (endWhy == null)
			{
				endWhy = "looted";
			}
		}
	}

	// ---- the windows as they appear (11/21/2026, round five; ghillie's claude/outstation.md, "Encounters, round five";
	// Jace: "I'd like if the replay showed loot too for each level, just as the replay shows the loot for the chest at the
	// end of the raid"). Each reward-type window, as the player's client drew it, is a `window` line the replay lays over
	// its view at that tick: a raid's or a boss's reward chest (every time it opens), Doom's burrow at every level and its
	// claim, the pet's chat line (a corpse's loot is the inventory's own `items` lines: no crop of it, Jace's ask). The picture is a PNG of the window's box
	// on the canvas only (RuneLite's DrawManager, the next frame once it's laid out, as round three's), base64 in the line;
	// the same capture is the moment's picture. A `window_close` line, naming it by its number, when it goes: its interface
	// closed, a newer picture of the same window, or (a chat line) the player's next action, CLOSE_LEAST to
	// CLOSE_MOST ticks on. Nothing but what the player's own screen showed: no clicks, no layout of anything else.

	/** a chat line's or the inventory's picture: kept at least this many ticks, gone at the next action after, and by the
	 *  most whatever comes */
	static final int CLOSE_LEAST = 2, CLOSE_MOST = 10;
	/** client cycles after it's asked for before a picture that hasn't come is given up (its line goes without one) */
	static final int SHOT_WAIT = 50;
	/** the burrow's kind, and the client cycles after its window opens before its picture (a delver presses Descend a
	 *  tick or two in: 30 to 60 cycles) */
	static final String BURROW = "burrow";
	static final int BURROW_IN = 8;
	/** client cycles after the early picture's before the burrow's fuller one, if its window's still open (about a second
	 *  from its opening, as the other windows wait) */
	static final int BURROW_AGAIN = 42;

	/** A window being taken, and once written, open till its `window_close`. */
	static final class Shot
	{
		final String kind;
		final int group, n, inv;
		final boolean claim;
		final EncounterScene.Window moment;
		volatile String title;
		List<int[]> items;
		int in = 3, tries, waited, closeBy = -1, openedAt;
		boolean asked, closed;
		/** (the burrow) a second, fuller picture of a window still open about a second in, in the early one's place */
		boolean again;
		volatile byte[] png;
		java.awt.Rectangle box;
		int cw, ch;

		Shot(String kind, int group, int n, String title, List<int[]> items, int inv, boolean claim, EncounterScene.Window moment)
		{
			this.kind = kind;
			this.group = group;
			this.n = n;
			this.title = title;
			this.items = items;
			this.inv = inv;
			this.claim = claim;
			this.moment = moment;
			// (a chat row waits for the chatbox to draw it; a chest's inventory can fill a tick or two after its window)
			this.tries = "chat".equals(kind) ? 12 : 60;
			// (a window waits about a second before its picture: the Fractured Archive's chest came up as the scene
			// behind it, or its bare background, taken three cycles in; 11/21/2026, round nine, Jace's three raids. Doom's
			// burrow far sooner: a delver presses Descend a tick or two after it opens, and its picture had come after it
			// closed, never; 11/23/2026, SaluteCFlagg's delve, Jace: "the loot window is not popping up every time")
			this.in = BURROW.equals(kind) ? BURROW_IN : group >= 0 ? 50 : 3;
		}

		/** the one window it stands for: another picture of it replaces this one */
		String place()
		{
			return group >= 0 ? "g" + group : kind;
		}
	}

	/**
	 * A picture as a PNG, as small as it goes without changing a pixel (round five: every window's picture is in the
	 * recording now): the game's interfaces are drawn from few colours, so one of 256 colours or fewer is written with a
	 * palette (8 bits a pixel or fewer) when that's the smaller, and one with more as it is (24 bits). Lossless either way.
	 */
	static byte[] png(java.awt.image.BufferedImage img) throws java.io.IOException
	{
		int w = img.getWidth(), h = img.getHeight();
		int[] px = img.getRGB(0, 0, w, h, null, 0, w);
		Map<Integer, Integer> colours = new java.util.LinkedHashMap<>();
		for (int p : px)
		{
			int rgb = p & 0xffffff;
			if (!colours.containsKey(rgb))
			{
				if (colours.size() == 256)
				{
					colours = null;
					break;
				}
				colours.put(rgb, colours.size());
			}
		}
		java.awt.image.BufferedImage out = img;
		if (colours != null)
		{
			int n = Math.max(2, colours.size());
			byte[] r = new byte[n], g = new byte[n], b = new byte[n];
			for (Map.Entry<Integer, Integer> e : colours.entrySet())
			{
				int c = e.getKey(), i = e.getValue();
				r[i] = (byte) (c >> 16);
				g[i] = (byte) (c >> 8);
				b[i] = (byte) c;
			}
			int bits = n <= 2 ? 1 : n <= 4 ? 2 : n <= 16 ? 4 : 8;
			java.awt.image.IndexColorModel cm = new java.awt.image.IndexColorModel(bits, n, r, g, b);
			out = new java.awt.image.BufferedImage(w, h, bits == 8 ? java.awt.image.BufferedImage.TYPE_BYTE_INDEXED
				: java.awt.image.BufferedImage.TYPE_BYTE_BINARY, cm);
			java.awt.image.WritableRaster ras = out.getRaster();
			for (int y = 0; y < h; y++)
			{
				for (int x = 0; x < w; x++)
				{
					ras.setSample(x, y, 0, colours.get(px[y * w + x] & 0xffffff));
				}
			}
		}
		java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
		javax.imageio.ImageIO.write(out, "png", bytes);
		if (out != img)
		{
			// (the smaller of the two: a picture that repeats can pack smaller in 24 bits)
			java.io.ByteArrayOutputStream plain = new java.io.ByteArrayOutputStream();
			javax.imageio.ImageIO.write(img, "png", plain);
			if (plain.size() < bytes.size())
			{
				return plain.toByteArray();
			}
		}
		return bytes.toByteArray();
	}

	/** A window to take: {@code group} its interface (-1: the inventory's crop, the chat line), {@code items} what's in it
	 *  (null: read from {@code inv} once it's drawn), {@code moment} the moment's window the same picture is for. */
	private void shoot(String kind, int group, String title, List<int[]> items, int inv, boolean claim, EncounterScene.Window moment)
	{
		if (recording == null)
		{
			return;
		}
		Shot s = new Shot(kind, group, ++shotNo, title, items, inv, claim, moment);
		for (Shot o : new ArrayList<>(shots))
		{
			if (o.place().equals(s.place()))
			{
				shotClose(o);
			}
		}
		for (Shot o : new ArrayList<>(shown))
		{
			if (o.place().equals(s.place()))
			{
				shotClose(o);
			}
		}
		shots.add(s);
	}

	/** Each client cycle: each window due taken from the next frame (its box, its title and items as they stand now), and
	 *  each whose picture has come written. */
	private void shotsCycle()
	{
		for (java.util.Iterator<Shot> it = shots.iterator(); it.hasNext(); )
		{
			Shot s = it.next();
			if (s.asked)
			{
				if (++s.waited > SHOT_WAIT)
				{
					it.remove();
					shotWritten(s);
				}
				continue;
			}
			if (--s.in > 0)
			{
				continue;
			}
			if (s.group >= 0)
			{
				String t = windowTitle(s.group);
				if (t != null)
				{
					s.title = t;
				}
			}
			java.awt.Rectangle b = "chat".equals(s.kind) ? chatLineBounds(s.title) : s.group >= 0 ? windowBounds(s.group) : inventoryBounds();
			List<int[]> got = s.items != null ? s.items : itemsOf(client.getItemContainer(s.inv));
			// (the burrow's picture isn't held back for its items: they're read from DOM_LOOTPILE_DURING, which comes before
			// the window, but a picture without them beats none; 11/23/2026)
			boolean ready = b != null && b.width > 0 && b.height > 0 && (s.items != null || !got.isEmpty() || BURROW.equals(s.kind));
			if (!ready && --s.tries > 0)
			{
				s.in = 2;
				continue;
			}
			s.items = got;
			if (b == null || b.width <= 0 || b.height <= 0)
			{
				// (never drawn where it could be found: written without its picture; a second picture of a window that's
				// gone since: none, the first stands)
				it.remove();
				if (!s.again)
				{
					shotWritten(s);
				}
				continue;
			}
			s.asked = true;
			s.box = new java.awt.Rectangle(b);
			s.cw = client.getCanvasWidth();
			s.ch = client.getCanvasHeight();
			host.picture(b, png ->
			{
				s.png = png;
				if (s.moment != null)
				{
					s.moment.pw = b.width;
					s.moment.ph = b.height;
					s.moment.picture = png;
				}
				shotsTaken.add(s);
			});
		}
		for (Shot s; (s = shotsTaken.poll()) != null; )
		{
			if (shots.remove(s))
			{
				if (s.again)
				{
					// (the fuller picture: the early one closed where it stood, this one in its place)
					for (Shot o : new ArrayList<>(shown))
					{
						if (o.place().equals(s.place()))
						{
							shotClose(o);
						}
					}
				}
				shotWritten(s);
				// (the burrow, taken early as a delver presses Descend a tick or two in: again, fuller, if it's still
				// open about a second in, as the other windows are taken; 11/23/2026)
				if (BURROW.equals(s.kind) && !s.claim && !s.again && s.group >= 0)
				{
					Shot f = new Shot(BURROW, s.group, ++shotNo, null, null, s.inv, false, null);
					f.again = true;
					f.in = BURROW_AGAIN;
					f.tries = 1;
					shots.add(f);
				}
			}
		}
	}

	/** A window's `window` line: what it is, its items with their prices, where it was on the canvas, its picture. */
	private void shotWritten(Shot s)
	{
		if (recording == null)
		{
			return;
		}
		JsonObject line = emit("window");
		line.addProperty("n", s.n);
		line.addProperty("kind", s.kind);
		if (s.group >= 0)
		{
			line.addProperty("group", s.group);
		}
		if (s.title != null)
		{
			line.addProperty("title", s.title);
		}
		JsonArray list = new JsonArray();
		for (int[] it : s.items == null ? Collections.<int[]>emptyList() : s.items)
		{
			defineItem(it[0]);
			long[] p = host.prices(it[0]);
			JsonObject o = new JsonObject();
			o.addProperty("id", it[0]);
			o.addProperty("qty", it[1]);
			o.addProperty("ge", p == null ? 0 : p[0]);
			o.addProperty("ha", p == null ? 0 : p[1]);
			list.add(o);
		}
		line.add("items", list);
		if (s.claim)
		{
			line.addProperty("claim", true);
		}
		if (s.box != null)
		{
			JsonArray box = new JsonArray();
			box.add(s.box.x);
			box.add(s.box.y);
			box.add(s.box.width);
			box.add(s.box.height);
			line.add("box", box);
			JsonArray canvas = new JsonArray();
			canvas.add(s.cw);
			canvas.add(s.ch);
			line.add("canvas", canvas);
		}
		byte[] png = s.png;
		if (png != null && png.length > 0 && png.length <= EncounterScene.PICTURE_MOST)
		{
			line.addProperty("picture", java.util.Base64.getEncoder().encodeToString(png));
		}
		s.openedAt = whole();
		if (s.group < 0)
		{
			s.closeBy = whole() + CLOSE_MOST;
		}
		if (s.closed)
		{
			emit("window_close").addProperty("n", s.n);
			return;
		}
		shown.add(s);
	}

	/** A window gone: its `window_close` (one not written yet goes as soon as it is, then closes). */
	private void shotClose(Shot s)
	{
		if (shown.remove(s))
		{
			JsonObject line = emit("window_close");
			line.addProperty("n", s.n);
			return;
		}
		s.closed = true;
	}

	/** An interface closed: its windows' pictures with it. */
	private void shotsClosed(int group)
	{
		for (Shot s : new ArrayList<>(shown))
		{
			if (s.group == group)
			{
				shotClose(s);
			}
		}
		for (Shot s : shots)
		{
			if (s.group == group)
			{
				s.closed = true;
			}
		}
	}

	/** The player's next action: a chat line's or the inventory's picture goes (once it's been up CLOSE_LEAST ticks). */
	private void shotsActed()
	{
		for (Shot s : shown)
		{
			if (s.group < 0)
			{
				s.closeBy = Math.min(s.closeBy, Math.max(whole(), s.openedAt + CLOSE_LEAST));
			}
		}
	}

	/** Each tick: a chat line's or the inventory's picture past its time closed. */
	private void shotsExpire()
	{
		for (Shot s : new ArrayList<>(shown))
		{
			if (s.group < 0 && s.closeBy >= 0 && whole() >= s.closeBy)
			{
				shotClose(s);
			}
		}
	}

	// ---- the click crosses (11/21/2026, round five; Jace: click markers in the replay, "pink or lime, just as we use for
	// our left click animations on the website"). A `mark` line for each click the game answers with its cross: "walk"
	// (the game's yellow cross) with the scene tile walked to, or "act" (its red cross: an NPC, a player, an object or an
	// item on the ground, attacked, talked to, taken, used on) with who (by index, never a name) or the object's tile.
	// Never where the cursor was on the screen, never the option's text: only the kind of click and its place in the
	// scene. Not in the Wilderness or on PvP worlds, as nothing is.

	/** The menu actions that answer with the red cross: an option on an NPC, a player, an object or a ground item, or
	 *  something used or cast on one (RuneLite's MenuAction names). */
	static String markKind(String action)
	{
		if (action == null)
		{
			return null;
		}
		if ("WALK".equals(action))
		{
			return "walk";
		}
		if (action.startsWith("NPC_") && action.contains("_OPTION") || action.startsWith("PLAYER_") && action.contains("_OPTION")
			|| action.startsWith("GAME_OBJECT_") && action.contains("_OPTION") || action.startsWith("GROUND_ITEM_") && action.contains("_OPTION")
			|| action.startsWith("WIDGET_TARGET_ON_") && !"WIDGET_TARGET_ON_WIDGET".equals(action))
		{
			return "act";
		}
		return null;
	}

	private void mark(net.runelite.api.events.MenuOptionClicked event)
	{
		net.runelite.api.MenuAction a = event.getMenuAction();
		String kind = markKind(a == null ? null : a.name());
		if (kind == null || bankPinShowing())
		{
			return;
		}
		WorldView wv = client.getTopLevelWorldView();
		net.runelite.api.MenuEntry entry = event.getMenuEntry();
		NPC npc = entry == null ? null : entry.getNpc();
		Player player = entry == null ? null : entry.getPlayer();
		JsonObject line;
		if ("walk".equals(kind))
		{
			Tile t = wv.getSelectedSceneTile();
			if (t == null)
			{
				return;
			}
			line = emit("mark");
			line.addProperty("kind", kind);
			EncounterSnap.tile(line, wv, t.getLocalLocation(), wv.getPlane());
			return;
		}
		line = emit("mark");
		line.addProperty("kind", kind);
		if (npc != null || player != null)
		{
			line.add("target", EncounterSnap.ref(client, npc != null ? npc : player));
		}
		else
		{
			EncounterSnap.tile(line, wv, LocalPoint.fromScene(event.getParam0(), event.getParam1(), wv), wv.getPlane());
		}
	}

	/** The nearest object or NPC named a chest (or its corpse, or Doom's burrow) within 10 tiles: {its tile, {kind, id, name}}, or null. */
	private Object[] nearestChest(WorldView wv, Player me)
	{
		if (me == null || me.getLocalLocation() == null)
		{
			return null;
		}
		LocalPoint mine = me.getLocalLocation();
		Object[] best = null;
		int bestD = 10 * 128 + 1;
		for (NPC npc : wv.npcs())
		{
			String name = npc.getName() == null ? "" : Text.removeTags(npc.getName());
			LocalPoint lp = npc.getLocalLocation();
			int d = lp == null ? Integer.MAX_VALUE : Math.max(Math.abs(lp.getX() - mine.getX()), Math.abs(lp.getY() - mine.getY()));
			if (name.toLowerCase().contains("chest") && d < bestD)
			{
				JsonObject f = new JsonObject();
				f.addProperty("kind", "npc");
				f.addProperty("id", npc.getId());
				f.addProperty("name", name);
				best = new Object[]{lp, f};
				bestD = d;
			}
		}
		Tile[][][] tiles = wv.getScene().getTiles();
		int plane = wv.getPlane(), cx = mine.getSceneX(), cy = mine.getSceneY();
		for (int x = Math.max(0, cx - 10); x <= Math.min(tiles[plane].length - 1, cx + 10); x++)
		{
			for (int y = Math.max(0, cy - 10); y <= Math.min(tiles[plane][x].length - 1, cy + 10); y++)
			{
				Tile tile = tiles[plane][x][y];
				if (tile == null)
				{
					continue;
				}
				for (GameObject o : tile.getGameObjects())
				{
					if (o == null || !tile.getSceneLocation().equals(o.getSceneMinLocation()))
					{
						continue;
					}
					net.runelite.api.ObjectComposition def = client.getObjectDefinition(o.getId());
					if (def != null && def.getImpostorIds() != null && def.getImpostor() != null)
					{
						def = def.getImpostor();
					}
					String name = def == null || def.getName() == null ? "" : Text.removeTags(def.getName());
					LocalPoint lp = o.getLocalLocation();
					int d = Math.max(Math.abs(lp.getX() - mine.getX()), Math.abs(lp.getY() - mine.getY()));
					// (round four: Doom of Mokhaiotl's "Burrow hole", its pile's place)
					String lower = name.toLowerCase();
					if ((lower.contains("chest") || lower.contains("coffer") || lower.contains("burrow")) && d < bestD)
					{
						JsonObject f = new JsonObject();
						f.addProperty("kind", "obj");
						f.addProperty("id", o.getId());
						f.addProperty("name", name);
						best = new Object[]{lp, f};
						bestD = d;
					}
				}
			}
		}
		return best;
	}

	/** A window's title as the game draws it: the first text in it that has a letter (its static parts in order, then
	 *  their children), or null. */
	private String windowTitle(int group)
	{
		for (int i = 0; i < 128; i++)
		{
			Widget w = client.getWidget(group, i);
			if (w == null)
			{
				continue;
			}
			String t = w.getText() == null ? "" : Text.removeTags(w.getText()).trim();
			if (!t.isEmpty() && t.matches("(?s).*[A-Za-z].*"))
			{
				return t;
			}
			Widget[] kids = w.getDynamicChildren();
			for (int k = 0; kids != null && k < kids.length; k++)
			{
				String kt = kids[k] == null || kids[k].getText() == null ? "" : Text.removeTags(kids[k].getText()).trim();
				if (!kt.isEmpty() && kt.matches("(?s).*[A-Za-z].*"))
				{
					return kt;
				}
			}
		}
		return null;
	}

	/** Where a window is drawn on the canvas: its first part's box (the window's frame), else all its shown parts'.
	 *  (Round five, 11/21/2026: a window whose first part is a layer over the whole game view, as Doom's burrow (919) is,
	 *  its frame 512 by 334 with the scene showing through, is the union of what it draws instead: its texts, sprites,
	 *  items and filled boxes, each part and its children, leaving out layers and anything near the layer's own size, so
	 *  the picture is the window and not the scene behind it.) */
	private java.awt.Rectangle windowBounds(int group)
	{
		if (group < 0)
		{
			return null;
		}
		java.awt.Rectangle all = null;
		int cw = client.getCanvasWidth(), ch = client.getCanvasHeight();
		java.awt.Rectangle canvas = new java.awt.Rectangle(0, 0, cw, ch);
		Widget root = client.getWidget(group, 0);
		java.awt.Rectangle rb = root == null || root.isHidden() ? null : root.getBounds();
		boolean overView = rb != null && root.getType() == net.runelite.api.widgets.WidgetType.LAYER
			&& rb.width * rb.height >= cw * ch / 3;
		if (rb != null && !overView && rb.width >= 120 && rb.height >= 80 && rb.width < cw && rb.height < ch)
		{
			return rb.intersection(canvas);
		}
		for (int i = 0; i < 128; i++)
		{
			Widget w = client.getWidget(group, i);
			if (w == null || w.isHidden())
			{
				continue;
			}
			if (!overView)
			{
				java.awt.Rectangle b = w.getBounds();
				if (b != null && b.width > 0 && b.height > 0)
				{
					all = all == null ? new java.awt.Rectangle(b) : all.union(b);
				}
				continue;
			}
			all = drawnIn(w, rb, all, 0);
		}
		return all == null ? null : all.intersection(canvas);
	}

	/** The union of what a part and its children draw (texts, sprites, items, models, filled boxes), leaving out layers
	 *  and anything near {@code over}'s size (a layer over the whole view, round five). */
	private static java.awt.Rectangle drawnIn(Widget w, java.awt.Rectangle over, java.awt.Rectangle all, int depth)
	{
		if (w == null || w.isHidden() || depth > 6)
		{
			return all;
		}
		java.awt.Rectangle b = w.getBounds();
		int type = w.getType();
		boolean big = b != null && b.width * b.height >= over.width * over.height * 0.8;
		boolean draws = type == net.runelite.api.widgets.WidgetType.TEXT && w.getText() != null && !Text.removeTags(w.getText()).trim().isEmpty()
			|| type == net.runelite.api.widgets.WidgetType.GRAPHIC && (w.getSpriteId() >= 0 || w.getItemId() >= 0)
			|| type == net.runelite.api.widgets.WidgetType.MODEL
			|| type == net.runelite.api.widgets.WidgetType.RECTANGLE && w.isFilled() && w.getOpacity() < 255;
		if (draws && !big && b != null && b.width > 0 && b.height > 0)
		{
			all = all == null ? new java.awt.Rectangle(b) : all.union(b);
		}
		for (Widget[] kids : new Widget[][]{w.getDynamicChildren(), w.getStaticChildren(), w.getNestedChildren()})
		{
			for (int k = 0; kids != null && k < kids.length; k++)
			{
				all = drawnIn(kids[k], over, all, depth + 1);
			}
		}
		return all;
	}

	/** The inventory's box on the canvas, when it's showing (a corpse's loot arriving there). */
	private java.awt.Rectangle inventoryBounds()
	{
		Widget w = client.getWidget(InterfaceID.Inventory.ITEMS);
		if (w == null || w.isHidden())
		{
			return null;
		}
		java.awt.Rectangle b = w.getBounds();
		return b == null || b.width <= 0 ? null : b;
	}

	private void containers(ItemContainer container, String which)
	{
		if (container == null)
		{
			return;
		}
		JsonObject line = emit("items");
		line.addProperty("which", which);
		JsonArray items = new JsonArray();
		for (Item item : container.getItems())
		{
			defineItem(item.getId());
			JsonArray pair = new JsonArray();
			pair.add(item.getId());
			pair.add(item.getQuantity());
			items.add(pair);
		}
		line.add("items", items);
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		// (a level past 99, or an experience milestone: from the experience, the first seen of each skill only kept)
		Integer was = xpSeen.put(event.getSkill(), event.getXp());
		if (was != null && client.getGameState() == GameState.LOGGED_IN)
		{
			String skill = event.getSkill().getName();
			int[] past = pastMax(was, event.getXp(), host.xpEvery());
			if (past[0] > 0 && host.glimpse(GLIMPSE_LEVEL, past[0], skill + " level " + past[0]))
			{
				glimpseStart(new Object[]{GLIMPSE_LEVEL, skill + " level " + past[0], past[0]});
			}
			if (past[1] > 0 && host.glimpse(GLIMPSE_XP, past[1], skill + " " + past[1] + "M xp"))
			{
				glimpseStart(new Object[]{GLIMPSE_XP, skill + " " + past[1] + "M xp", past[1]});
			}
		}
		if (recording == null)
		{
			return;
		}
		JsonObject line = emit("stat");
		line.addProperty("skill", event.getSkill().name());
		line.addProperty("xp", event.getXp());
		line.addProperty("level", event.getLevel());
		line.addProperty("boosted", event.getBoostedLevel());
	}

	@Subscribe
	public void onInteractingChanged(InteractingChanged event)
	{
		// (the player attacking an open boss area's boss starts one; a recording's boss fought noted: 11/22/2026)
		if (event.getSource() != null && event.getSource() == client.getLocalPlayer() && event.getTarget() instanceof NPC)
		{
			if (recording == null)
			{
				fightOpen((NPC) event.getTarget());
			}
			else
			{
				fought((NPC) event.getTarget());
			}
		}
		if (!wanted(event.getSource()))
		{
			return;
		}
		JsonObject line = emit("target");
		line.add("who", EncounterSnap.ref(client, event.getSource()));
		line.add("at", EncounterSnap.ref(client, event.getTarget()));
	}

	@Subscribe
	public void onActorDeath(ActorDeath event)
	{
		Actor actor = event.getActor();
		if (actor != null && actor == client.getLocalPlayer() && recording == null && host.glimpse(GLIMPSE_DEATH, 0, "a death"))
		{
			glimpseStart(new Object[]{GLIMPSE_DEATH, "a death", 0});
		}
		if (!wanted(actor))
		{
			return;
		}
		emit("death").add("who", EncounterSnap.ref(client, actor));
		// (the boss they fought dead, count line or not: 11/22/2026)
		if (actor instanceof NPC)
		{
			bossDied((NPC) actor);
		}
		// (the Hunllef falling is a Gauntlet's kill, its count line or not; round six)
		if (run != null && run.gauntlet && actor instanceof NPC && actor.getName() != null
			&& Text.removeTags(actor.getName()).endsWith("Hunllef"))
		{
			runKilled(Text.removeTags(actor.getName()));
		}
		if (scene != null && actor == client.getLocalPlayer())
		{
			scene.died(whole());
		}
		// (a death ends an automatic recording a few ticks on: not in a raid, which goes on)
		if (actor == client.getLocalPlayer() && automatic && endAt < 0 && (area == null || !Presence.RAID.equals(area.kind)))
		{
			endAt = whole() + AFTER_DEATH;
			endWhy = "died";
		}
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		if (event.getGroupId() == InterfaceID.BANKPIN_KEYPAD)
		{
			bankPinOpen = true;
		}
		if (event.getGroupId() == InterfaceID.QUESTSCROLL)
		{
			// (the title's set a tick on, as Dink waits for it)
			clientThread.invokeLater(() ->
			{
				net.runelite.api.widgets.Widget t = client.getWidget(InterfaceID.Questscroll.QUEST_TITLE);
				String quest = t == null ? null : questOf(t.getText());
				if (quest != null && host.glimpse(GLIMPSE_QUEST, 0, quest))
				{
					glimpseStart(new Object[]{GLIMPSE_QUEST, quest, 0});
				}
			});
		}
		if (recording != null)
		{
			emit("widget_open").addProperty("group", event.getGroupId());
			rewardWindow(event.getGroupId());
			// (the burrow's window: a delve; round four)
			delve |= event.getGroupId() == InterfaceID.DOM_END_LEVEL_UI;
		}
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed event)
	{
		if (event.getGroupId() == InterfaceID.BANKPIN_KEYPAD)
		{
			bankPinOpen = false;
		}
		if (recording != null)
		{
			emit("widget_close").addProperty("group", event.getGroupId());
			shotsClosed(event.getGroupId());
		}
	}
}
