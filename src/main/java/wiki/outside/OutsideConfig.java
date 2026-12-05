package wiki.outside;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(OutsideConfig.GROUP)
public interface OutsideConfig extends Config
{
	String GROUP = "outside";

	// (11/17/2026, Jace: "organize our plugin settings menu so it's less confusing. use runeprofile as your example":
	// the switches under a few headings, each with a short name; what each does in its description, under the hand)
	@ConfigSection(name = "Your page", description = "Whether this plugin sends anything to your Outside page.", position = 0)
	String pageSection = "page";

	@ConfigSection(name = "On your page", description = "What goes on your page. Each part has its own switch.", position = 1)
	String shownSection = "shown";

	@ConfigSection(name = "What you're doing", description = "What your page and Outside.wiki's globe say you're doing.", position = 2)
	String doingSection = "doing";

	@ConfigSection(name = "Encounters", description = "Your boss and raid fights, recorded on this computer.", position = 6)
	String encountersSection = "encounters";

	// (12/05/2026, Jace in his test of update 10: "i don't like how this is organized with the new glimpses entries":
	// glimpses under their own heading, after Encounters, each switch without "Glimpse:"; the keys kept, so settings
	// carry over)
	@ConfigSection(name = "Glimpses", description = "Moments outside a fight (a pet, a level, a log slot, a combat task), recorded and"
		+ " put on your page as an encounter is.", position = 7)
	String glimpsesSection = "glimpses";

	@ConfigSection(name = "Advanced", description = "Your station key, if you were given one.", position = 9, closedByDefault = true)
	String advancedSection = "advanced";

	@ConfigItem(
		keyName = "stationKey",
		name = "Station key",
		description = "Your station key (it starts outstation1:). \"Make my Outside page\" in the Outside side tab"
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
		description = "Sends what's switched on below to the Outside relay (on Cloudflare) when you press Update my page in"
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
		description = "Your equipment and inventory, and your looting bag (once you've looked in it), seed box, chugging"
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
		description = "Your quests and quest points, each Achievement Diary's tiers and tasks, your combat achievements'"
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
		description = "Your slayer task (the monster, how many are left of how many, and where, if your master named it),"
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
		description = "How many music tracks you've unlocked, out of the ones the music cape needs (every track but the"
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
		description = "Your share of each kill's damage at Nex, the Hueycoatl and the Nightmare (with Nex's MVP and the"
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
		description = "The skill you're training and the area you're in by name (a city, dungeon, boss, raid, minigame or"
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
		description = "Each worn or carried item's charges, as the game's chat tells you them (when you check one, or as it's"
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
		description = "When you read the board beside the Doom of Mokhaiotl, how many delves you've finished at each level"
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
		description = "Off to begin with. On, your whole bank (every item, how many, and its tabs) goes to your Outside"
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
		description = "Off to begin with. On, when a death makes a deathbank (the Item Retrieval Service's, as at"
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
		description = "On to begin with: your character's 3D model as you look now goes to your Outside page (as"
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
		description = "On to begin with: when you capture your character (::outsidemodel, ::outsidemotion or the side tab),"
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
		description = "On to begin with: the items you're after (\"Add a goal item\" in the side tab, or ::outsidegoal) go to"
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
		description = "On to begin with: open your collection log and press Outside in its top row, and every slot you have"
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
		description = "On to begin with: the personal best times RuneLite's Chat Commands plugin already keeps (from the"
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
		description = "On to begin with: when anyone types !outside and a collection log page in the chat (!outside nex,"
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
		description = "On to begin with: your boss and raid fights are recorded on this computer by themselves, tick by tick"
			+ " (RuneLite's folder, plugin-data/outside/encounters). Each ends with the kill (or the loot from a chest or a"
			+ " corpse), your death or your leaving; a raid is recorded whole, from entering to leaving its treasure room. The side"
			+ " tab's Encounters tab lists them, records one by hand, and puts one on your Outside page (by itself with \"Put each"
			+ " encounter on my page\" on). Glimpses need this on too. Never in the Wilderness, a PvP area or on a PvP world. Needs"
			+ " an Outside page.",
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
		description = "On to begin with: each fight with a result (a kill, a completion, a chest, your death, a failed run,"
			+ " or leaving mid-fight), each recording you started with Record now, and each glimpse goes to your Outside page by"
			+ " itself as it ends. The rest (a fight given up in the open, an instance left before any fight, logging out or"
			+ " hopping) stay on this computer for Put on my page. Each goes with its scene moment (the scene around the kill as"
			+ " coloured dots; for a chest, its reward window), with other players' names, their chat and your exact experience"
			+ " taken out first, to the Outside relay, a server not controlled or verified by the RuneLite developers. Each is"
			+ " shown to anyone or kept to yourself as your page starts new ones, unless you change it in the Encounters tab. Off,"
			+ " nothing goes till you press Put on my page. Never from the Wilderness, a PvP area or a PvP world.",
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
		description = "Also records what other players near you do (where they stand, their gear, animations and hitsplats),"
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
		description = "NPC ids, separated by commas, for a fight Outside doesn't know as a boss. A recording starts when one"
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
		name = "Keep up to (MB)",
		description = "How many megabytes of encounters this computer keeps. Past it, the oldest go first, never one your"
			+ " page keeps (kept for good, featured, a best time, or a fight that filled a log slot). One deleted here stays on"
			+ " your page.",
		position = 4,
		section = encountersSection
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
		description = "On to begin with: each moment you tick below (a pet, a level, a collection log slot, a combat task) is"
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
		description = "Records the moment you get a pet, skilling pets included, from the game's message until it appears"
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
		description = "Records a new collection log slot filled outside a fight. Needs the game's collection log New addition"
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
}
