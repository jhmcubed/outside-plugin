package wiki.outside;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(OutsideConfig.GROUP)
public interface OutsideConfig extends Config
{
	/** a long hover wrapped at a readable width (RuneLite puts each description in its own <html>; 12/05/2026, ghillie:
	 *  "there are quite a few that are very long like that across the screen") */
	String WRAP = "<div style='width:260px'>";

	String GROUP = "outside";

	// (11/17/2026, Jace: "organize our plugin settings menu so it's less confusing. use runeprofile as your example":
	// the switches under a few headings, each with a short name; what each does in its description, under the hand)
	@ConfigSection(name = "Your page", description = "Whether this plugin sends anything to your Outside page.", position = 0)
	String pageSection = "page";

	@ConfigSection(name = "On your page", description = "What goes on your page. Each part has its own switch.", position = 1)
	String shownSection = "shown";

	@ConfigSection(name = "What you're doing", description = "What your page and Outside.wiki's globe say you're doing.", position = 2)
	String doingSection = "doing";

	// (12/06/2026, Jace: the space they share in a section of its own above Encounters and Glimpses, "yes" to the
	// coordinator's layout; the key kept, so a value set before carries over)
	@ConfigSection(name = "Recordings", description = "Your encounters and glimpses, kept on this computer.", position = 6)
	String recordingsSection = "recordings";

	@ConfigSection(name = "Encounters", description = "Your boss and raid fights, recorded on this computer.", position = 7)
	String encountersSection = "encounters";

	// (12/05/2026, Jace in his test of update 10: "i don't like how this is organized with the new glimpses entries":
	// glimpses under their own heading, after Encounters, each switch without "Glimpse:"; the keys kept, so settings
	// carry over)
	/** the glimpses' kinds, for the words that list them (update 11's in the whole plugin; the Hub's cut lists its own) */
	String GLIMPSE_KINDS = "a pet, a level, a log slot, a combat task, a big drop, a raid purple, a kill count, a clue, a quest, a diary";
	String GLIMPSE_KINDS_LONG = "a pet, a level, a collection log slot, a combat task, a big drop, a raid purple, a kill count"
		+ " milestone, a clue, a quest, an achievement diary, a level past 99, an experience milestone, a death";

	@ConfigSection(name = "Glimpses", description = WRAP + "Moments outside a fight (" + GLIMPSE_KINDS + "), recorded and"
		+ " put on your page as an encounter is.", position = 8)
	String glimpsesSection = "glimpses";

	@ConfigSection(name = "Advanced", description = "Your station key, if you were given one.", position = 9, closedByDefault = true)
	String advancedSection = "advanced";

	@ConfigItem(
		keyName = "stationKey",
		name = "Station key",
		description = WRAP + "Your station key (it starts outstation1:). \"Make my Outside page\" in the Outside side tab"
			+ " makes one and keeps it with your account, so this stays blank. Paste one here only if you were given one."
			+ " To copy it, use Copy my station key in the side tab: this box won't let it be copied.",
		// (secret: RuneLite draws it as a password box, which Java won't copy out of; 12/04/2026, Jace, his key lost to that:
		// "keep it secret, add the description wording to update 9", so the words point at the side tab's button)
		secret = true,
		position = 0,
		section = advancedSection
	)
	default String stationKey()
	{
		return "";
	}

	@ConfigItem(
		keyName = "send",
		name = "Send to my Outside page",
		description = WRAP + "Sends what's switched on below to the Outside relay (on Cloudflare) when you press Update my page in"
			+ " the Outside side tab, a minute after you log in, and hourly while you play; what you're doing goes as it changes."
			+ " Your Outside page shows it to anyone, and while you play you show on outside.wiki's globe, unless your page is"
			+ " friends only (set in the side tab). Off: nothing more is sent, and your gear, stats and progress come off your page.",
		warning = "This submits your gear, stats, quests, diaries, slayer task, what you're doing (as Discord shows it)"
			+ " and your IP address to the Outside relay, a 3rd-party server not controlled or verified by the RuneLite"
			+ " developers, when you press Update my page, a minute after you log in, and hourly. Your Outside page shows them publicly.",
		position = 0,
		section = pageSection
	)
	default boolean send()
	{
		return true;
	}

	@ConfigItem(
		keyName = "items",
		name = "Gear and inventory",
		description = WRAP + "Your equipment and inventory, and your looting bag (once you've looked in it), seed box, chugging"
			+ " barrel, rune pouch, bolt pouch and quiver.",
		position = 0,
		section = shownSection
	)
	default boolean items()
	{
		return true;
	}

	@ConfigItem(
		keyName = "skills",
		name = "Skills",
		description = "Each skill's level, boosted level and experience.",
		position = 1,
		section = shownSection
	)
	default boolean skills()
	{
		return true;
	}

	@ConfigItem(
		keyName = "progress",
		name = "Quests, diaries and progress",
		description = WRAP + "Your quests and quest points, each Achievement Diary's tiers and tasks, your combat achievements'"
			+ " points and tasks, your collection log's count (with the slots the game's chat named since the last update), and"
			+ " your kill and clue counts as the game's chat last gave them.",
		position = 2,
		section = shownSection
	)
	default boolean progress()
	{
		return true;
	}

	@ConfigItem(
		keyName = "slayer",
		name = "Slayer task",
		description = WRAP + "Your slayer task (the monster, how many are left of how many, and where, if your master named it),"
			+ " your slayer points and your task streak.",
		position = 3,
		section = shownSection
	)
	default boolean slayer()
	{
		return true;
	}

	// (12/03/2026, update 9: the music cape's count, for the page's music badge; Progress.readMusic. Position 3 with the
	// slayer task: "Music tracks" sorts before it, so it comes after quests and diaries)
	@ConfigItem(
		keyName = "music",
		name = "Music tracks",
		description = WRAP + "How many music tracks you've unlocked, out of the ones the music cape needs (every track but the"
			+ " holiday ones), as the game's music tab counts them.",
		position = 3,
		section = shownSection
	)
	default boolean music()
	{
		return true;
	}

	// (12/04/2026, Jace: mass Nex's uniques split by the damage each player did, then the Hueycoatl and the Nightmare;
	// BossShare. Position 3 with the slayer task and the music tracks)
	@ConfigItem(
		keyName = "contribution",
		name = "Group boss contribution",
		description = WRAP + "Your share of each kill's damage at Nex, the Hueycoatl and the Nightmare (with Nex's MVP and the"
			+ " Nightmare's team size), so your page counts how dry you are for their drops by your share of each kill's chance, as"
			+ " the game splits it, not as if you'd killed them alone.",
		position = 3,
		section = shownSection
	)
	default boolean contribution()
	{
		return true;
	}

	@ConfigItem(
		keyName = "presence",
		name = "What I'm doing",
		description = WRAP + "The skill you're training and the area you're in by name (a city, dungeon, boss, raid, minigame or"
			+ " region), as RuneLite's own Discord plugin shows them. Sent as it changes (once a minute at most) and with each"
			+ " update. Your page shows it, and Outside.wiki's globe lights you in that area. Never your tile or your world, and"
			+ " nothing from the Wilderness or a PvP world.",
		position = 0,
		section = doingSection
	)
	default boolean presence()
	{
		return true;
	}

	@ConfigItem(
		keyName = "charges",
		name = "Item charges",
		description = WRAP + "Each worn or carried item's charges, as the game's chat tells you them (when you check one, or as it's"
			+ " used). Only the number goes, with the item.",
		position = 4,
		section = shownSection
	)
	default boolean charges()
	{
		return true;
	}

	@ConfigItem(
		keyName = "delve",
		name = "Doom of Mokhaiotl delves",
		description = WRAP + "When you read the board beside the Doom of Mokhaiotl, how many delves you've finished at each level"
			+ " (as the Delve Calculator plugin reads it), and from then on how many a death lost, go to your Outside page.",
		position = 5,
		section = shownSection
	)
	default boolean delve()
	{
		return true;
	}

	@ConfigItem(
		keyName = "bank",
		name = "Bank",
		description = WRAP + "Off to begin with. On, your whole bank (every item, how many, and its tabs) goes to your Outside"
			+ " page with your next update after you use it (Update my page, the one after you log in, or the hourly one), where anyone can see it.",
		warning = "On, your whole bank (every item and how many) goes to the Outside relay, a server not controlled"
			+ " or verified by the RuneLite developers, with your next update after you use your bank, and your Outside page shows it to"
			+ " anyone who opens it. Switching it off takes it off your page.",
		position = 6,
		section = shownSection
	)
	default boolean bank()
	{
		return false;
	}

	@ConfigItem(
		keyName = "deathbank",
		name = "Deathbank",
		description = WRAP + "Off to begin with. On, when a death makes a deathbank (the Item Retrieval Service's, as at"
			+ " Hespori, Zulrah or Vorkath), what it took and which one it is go to your Outside page, where anyone"
			+ " can see them, with your next update (and again as its window shows it after you look in it). Emptied, it comes off your page.",
		warning = "On, each time a death makes a deathbank or you look in one, what's in it (every item and how many) and which boss or place"
			+ " it's for go to the Outside relay, a server not controlled or verified by the RuneLite developers, with your next update, and"
			+ " your Outside page shows them to anyone who opens it. Switching it off takes it off your page.",
		position = 7,
		section = shownSection
	)
	default boolean deathbank()
	{
		return false;
	}

	@ConfigItem(
		keyName = "model",
		name = "Character model",
		description = WRAP + "On to begin with: your character's 3D model as you look now goes to your Outside page (as"
			+ " RuneProfile's does). Type ::outsidemodel to send it again after you change. Off takes it down.",
		warning = "On, your character's model as you look now (its shape and colours, nothing else) goes to the"
			+ " Outside relay, a server not controlled or verified by the RuneLite developers, and your Outside page"
			+ " shows it to anyone who opens it.",
		position = 8,
		section = shownSection
	)
	default boolean model()
	{
		return true;
	}

	@ConfigItem(
		keyName = "ground",
		name = "Ground under my model",
		description = WRAP + "On to begin with: when you capture your character (::outsidemodel, ::outsidemotion or the side tab),"
			+ " the ground around you (about five tiles each way: its paint and shape, no objects or people) goes with it, and your"
			+ " page draws you standing on it. Never with the live view's own captures.",
		warning = "On, each time you capture your character, the ground round you then (about five tiles each way) goes"
			+ " to the Outside relay, a server not controlled or verified by the RuneLite developers, and your"
			+ " Outside page shows it to anyone who opens it.",
		position = 9,
		section = shownSection,
		// (11/17/2026, Jace: "this setting should be in the model section": a box in the side tab's Model tab, by the
		// capture it goes with, not here)
		hidden = true
	)
	default boolean ground()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goal",
		name = "Goal items",
		description = WRAP + "On to begin with: the items you're after (\"Add a goal item\" in the side tab, or ::outsidegoal) go to"
			+ " your Outside page, each with your kill count and how dry you are for it, and the one you pick in the side tab as"
			+ " its 3D model (or none). When your collection log or loot says you got one, the page says so. ::outsidegoal clear"
			+ " takes them all off.",
		warning = "On, the items you set as your goals (their names, and the 3D model of the one you show) and, when you get"
			+ " one, your kill and clue counts then go to the Outside relay, a server not controlled or verified by the"
			+ " RuneLite developers, and your Outside page shows them to anyone who opens it.",
		position = 10,
		section = shownSection
	)
	default boolean goal()
	{
		return true;
	}

	// (update 7, 11/22/2026: the collection log read by Outside itself, for players who don't use RuneProfile)
	@ConfigItem(
		keyName = "clog",
		name = "Send my collection log",
		description = WRAP + "On to begin with: open your collection log and press Outside in its top row, and every slot you have"
			+ " (and how many of each) goes to your Outside page at once; each new slot the game's chat names goes within three"
			+ " minutes. Your page uses it where RuneProfile has nothing or is older. Never from the Wilderness, a PvP area or a"
			+ " PvP world (it goes once you've left). Off takes it off your page.",
		warning = "On, your collection log's slots (each item you have in it and how many) go to the Outside relay, a server"
			+ " not controlled or verified by the RuneLite developers, when you press Outside in your collection log and as"
			+ " the game's chat names new ones, and your Outside page shows them to anyone who opens it. Switching it off"
			+ " takes them off your page.",
		position = 11,
		section = shownSection
	)
	default boolean clog()
	{
		// (on to begin with since 11/23/2026, Jace: "so whenever someone opens their collection log they just see the
		// button there rather than needing to enable it"; nothing goes until it's pressed but the chat's new slots, as
		// the count already does)
		return true;
	}

	// (update 7, 11/22/2026: the personal bests RuneLite's Chat Commands plugin already keeps; on to begin with, as the
	// kill counts are, since they go only with an update, as the rest of the snapshot does)
	@ConfigItem(
		keyName = "pbs",
		name = "Send my personal bests",
		description = WRAP + "On to begin with: the personal best times RuneLite's Chat Commands plugin already keeps (from the"
			+ " game's kill and personal best lines and your house's Adventure Log) go to your Outside page with your updates when"
			+ " they change, each by its boss (a raid's by team size). Never a Wilderness boss's. Nothing while the Chat Commands"
			+ " plugin is off. Off takes them off your page.",
		position = 12,
		section = shownSection
	)
	default boolean pbs()
	{
		return true;
	}

	// (12/03/2026, Jace: RuneProfile's "!log nex" for Outside; its own command, since RuneLite keeps one a name: LogCommand)
	@ConfigItem(
		keyName = "logCommand",
		name = "Answer !outside in the chat",
		description = WRAP + "On to begin with: when anyone types !outside and a collection log page in the chat (!outside nex,"
			+ " !outside cox; !outside missing nex for what they haven't had; !outside alone for their log's count), your chat"
			+ " shows that page from their Outside page in place of the line: how many of its slots they have, their kill count and"
			+ " each item they've had. Only pages open to anyone and proven theirs answer.",
		warning = "On, when someone types !outside in your chat, their name and the page they asked for go to the Outside"
			+ " relay, a server not controlled or verified by the RuneLite developers, to fetch the answer (as with any"
			+ " website, it sees your IP address).",
		position = 13,
		section = shownSection
	)
	default boolean logCommand()
	{
		return true;
	}

	// (11/21/2026, ghillie's claude/outstation.md, "Encounters on Outside: the night's design": Encounter Recorder's
	// recorder folded in, its files on this computer; round two, each one up by itself unless that's switched off)
	@ConfigItem(
		keyName = "encounters",
		name = "Record my encounters",
		description = WRAP + "On to begin with: your boss and raid fights are recorded on this computer by themselves, from the"
			+ " start to the kill, your death or your leaving (a raid whole, to its treasure room). The side tab's"
			+ " Recordings tab lists them and puts them on your page. Glimpses need this on. Kept in RuneLite's"
			+ " folder, plugin-data/outside/encounters. Never in the Wilderness or PvP. Needs an Outside page.",
		position = 0,
		section = encountersSection
	)
	default boolean encounters()
	{
		return true;
	}

	// (11/21/2026, ghillie's claude/outstation.md, "Encounters, round two": every encounter up by itself, Jace's ask;
	// 11/22/2026, only those with a result: Encounters.sendsByItself)
	@ConfigItem(
		keyName = "encounterSend",
		name = "Put each encounter on my page",
		description = WRAP + "On to begin with: each fight with a result (a kill, a chest, a death, a failed run, leaving"
			+ " mid-fight), each Record now and each glimpse goes to your Outside page as it ends; the rest stay"
			+ " here for Put on my page. Each goes with its scene moment, other players' names and chat taken out,"
			+ " to the Outside relay, a server not controlled or verified by the RuneLite developers. Shown to"
			+ " anyone or not as your page starts new ones. Off: only what you put up yourself. Never from the"
			+ " Wilderness or PvP.",
		position = 1,
		section = encountersSection
	)
	default boolean encounterSend()
	{
		return true;
	}

	@ConfigItem(
		keyName = "encounterPlayers",
		name = "Players around you",
		description = WRAP + "Also records what other players near you do (where they stand, their gear, animations and hitsplats),"
			+ " such as a raid's team. It stays on this computer: putting an encounter on your page takes every other player's name"
			+ " out first. Starts with the next recording.",
		position = 2,
		section = encountersSection
	)
	default boolean encounterPlayers()
	{
		return true;
	}

	@ConfigItem(
		keyName = "encounterNpcs",
		name = "Also for these NPCs",
		description = WRAP + "NPC ids, separated by commas, for a fight Outside doesn't know as a boss. A recording starts when one"
			+ " appears (or another NPC turns into one) and stops with the kill, or once none has been seen for 50 ticks.",
		position = 3,
		section = encountersSection
	)
	default String encounterNpcs()
	{
		return "";
	}

	@ConfigItem(
		keyName = "encounterKeepMb",
		name = "Space for recordings (MB)",
		description = WRAP + "How many megabytes of recordings this computer keeps: your encounters and your glimpses, together."
			+ " Past it, the oldest go first, never one your page keeps (kept for good, featured, a best time, or a fight that"
			+ " filled a log slot). One deleted here stays on your page.",
		position = 0,
		section = recordingsSection
	)
	@net.runelite.client.config.Range(min = 20, max = 10000)
	default int encounterKeepMb()
	{
		return 200;
	}

	// (update 10, 12/04/2026: glimpses, moments outside a fight; Jace named them; each kind its own switch, which also
	// says what can reach the owner's Discord, as an encounter does)
	@ConfigItem(
		keyName = "glimpses",
		name = "Record glimpses",
		description = WRAP + "On to begin with: each moment you tick below (" + GLIMPSE_KINDS_LONG + ") is"
			+ " recorded as a glimpse, from the game's message for about 4 seconds, with its scene moment, and kept and put on your"
			+ " page as an encounter is (\"Put each encounter on my page\"). Nothing before the game's message is recorded. Never"
			+ " during an encounter (the encounter already has it), nor in the Wilderness, a PvP area or on a PvP world. Needs"
			+ " \"Record my encounters\" on.",
		position = 0,
		section = glimpsesSection
	)
	default boolean glimpses()
	{
		return true;
	}

	@ConfigItem(
		keyName = "glimpsePets",
		name = "Pets",
		description = WRAP + "Records the moment you get a pet, skilling pets included, from the game's message until it appears"
			+ " beside you.",
		position = 1,
		section = glimpsesSection
	)
	default boolean glimpsePets()
	{
		return true;
	}

	@ConfigItem(
		keyName = "glimpseLevel",
		name = "Levels from",
		description = "Records a level gained at or above this one (99: only 99s; 0: no levels).",
		position = 2,
		section = glimpsesSection
	)
	@net.runelite.client.config.Range(min = 0, max = 99)
	default int glimpseLevel()
	{
		return 99;
	}

	@ConfigItem(
		keyName = "glimpseSlots",
		name = "Collection log slots",
		description = WRAP + "Records a new collection log slot filled outside a fight. Needs the game's collection log New addition"
			+ " notification on (the chat message).",
		position = 3,
		section = glimpsesSection
	)
	default boolean glimpseSlots()
	{
		return true;
	}

	@ConfigItem(
		keyName = "glimpseTasks",
		name = "Combat tasks",
		description = "Records a combat achievement task completed outside a fight.",
		position = 4,
		section = glimpsesSection
	)
	default boolean glimpseTasks()
	{
		return true;
	}
	// (update 11, 12/05/2026; ghillie: "kind of similar to dink's options", then "kc milestones, definitely purples, clues
	// maybe [...] virtual levels, or just build all of them and we can subtract from there". One moment, one glimpse: a
	// second kind in it is marked on it, and one in a fight is marked on the encounter, so nothing goes up twice.)

	@ConfigItem(
		keyName = "glimpseDrops",
		name = "Big drops worth at least",
		description = WRAP + "Records a drop when one item in it (a stack counts as one) is worth at least this many coins at"
			+ " Grand Exchange prices, from a monster, a clue, a chest or a pocket. In a fight it's marked on the encounter"
			+ " instead. 0: no drops.",
		position = 5,
		section = glimpsesSection
	)
	default int glimpseDrops()
	{
		return 1_000_000;
	}

	@ConfigItem(
		keyName = "glimpsePurples",
		name = "Raid purples",
		description = WRAP + "Marks your raid's encounter when its chest gives you a purple (Chambers of Xeric, Theatre of"
			+ " Blood, Tombs of Amascut). Read by RuneLite's Loot Tracker, which needs to be on.",
		position = 6,
		section = glimpsesSection
	)
	default boolean glimpsePurples()
	{
		return true;
	}

	@ConfigItem(
		keyName = "glimpseKc",
		name = "Kill counts every",
		description = WRAP + "Records your first kill of each boss and every this many after (100: 1, 100, 200...), from the"
			+ " game's count line. In a fight it's marked on the encounter. 0: none.",
		position = 7,
		section = glimpsesSection
	)
	@net.runelite.client.config.Range(min = 0, max = 10000)
	default int glimpseKc()
	{
		return 100;
	}

	/** a clue tier, lowest first (Encounters.CLUE_TIERS), or none */
	enum ClueTier
	{
		BEGINNER("Beginner"), EASY("Easy"), MEDIUM("Medium"), HARD("Hard"), ELITE("Elite"), MASTER("Master"), NONE("None");

		private final String name;

		ClueTier(String name)
		{
			this.name = name;
		}

		@Override
		public String toString()
		{
			return name;
		}
	}

	@ConfigItem(
		keyName = "glimpseClues",
		name = "Clues from",
		description = WRAP + "Records a clue scroll of this tier or higher as you finish it, and every 100th of any tier. A big"
			+ " drop or a log slot from its casket goes on the same glimpse.",
		position = 8,
		section = glimpsesSection
	)
	default ClueTier glimpseClues()
	{
		return ClueTier.ELITE;
	}

	@ConfigItem(
		keyName = "glimpseQuests",
		name = "Quests",
		description = "Records a quest finished, from its scroll.",
		position = 9,
		section = glimpsesSection
	)
	default boolean glimpseQuests()
	{
		return true;
	}

	@ConfigItem(
		keyName = "glimpseDiaries",
		name = "Achievement diaries",
		description = "Records a diary's tier finished (all its tasks).",
		position = 10,
		section = glimpsesSection
	)
	default boolean glimpseDiaries()
	{
		return true;
	}

	@ConfigItem(
		keyName = "glimpseVirtual",
		name = "Levels past 99",
		description = "Records each level past 99 (100 to 126), read from your experience.",
		position = 11,
		section = glimpsesSection
	)
	default boolean glimpseVirtual()
	{
		return true;
	}

	@ConfigItem(
		keyName = "glimpseXp",
		name = "Experience every",
		description = WRAP + "Millions. Records a skill past 99 reaching every this many million experience (50: 50M, 100M,"
			+ " 150M, 200M). 0: none.",
		position = 12,
		section = glimpsesSection
	)
	@net.runelite.client.config.Range(min = 0, max = 200)
	default int glimpseXp()
	{
		return 50;
	}

	@ConfigItem(
		keyName = "glimpseDeaths",
		name = "Deaths",
		description = "Off to begin with. Records your death outside a fight (a fight's is in its encounter).",
		position = 13,
		section = glimpsesSection
	)
	default boolean glimpseDeaths()
	{
		return false;
	}
}
