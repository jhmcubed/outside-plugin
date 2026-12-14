# Outside

[![Active installs](https://img.shields.io/endpoint?url=https://api.runelite.net/pluginhub/shields/installs/plugin/outside)](https://runelite.net/plugin-hub/show/outside)
[![Plugin rank](https://img.shields.io/endpoint?url=https://api.runelite.net/pluginhub/shields/rank/plugin/outside)](https://runelite.net/plugin-hub/show/outside)

**A page of your own at [Outside.wiki](https://outside.wiki/sburb), made from your game:** your character in 3D on its own ground, the item you're after and how dry you are for it, your boss fights recorded and replayed, your gear, your collection log and your bests. The hiscores show numbers; Outside shows you.

**Your page** (outside.wiki/sburb)

![A player's page on Outside.wiki: their card, their featured fight, their character in 3D with their pet, what they carry and their goal](https://raw.githubusercontent.com/jhmcubed/outside-plugin/3efa4a8671f2d5164576970d1505398cf5247fca/assets/page.png)

**Your character, in motion:** press Capture my character and do an emote; your page plays it back, from any side

![A captured emote played back on Outside.wiki: the subject in a red cape waving a staff, turning slowly, their pet mole beside them](https://raw.githubusercontent.com/jhmcubed/outside-plugin/ca057446b5d5dc012389a84baddd3402683153f9/assets/character.webp)

**Your boss fights, recorded and replayed** in 2D or 3D, tick by tick

![Ocellus's last phase in the Fractured Archive replayed in 3D: the team on the boss as the floor breaks into the void](https://raw.githubusercontent.com/jhmcubed/outside-plugin/ca057446b5d5dc012389a84baddd3402683153f9/assets/replay.webp)

Every boss of a raid on one line, down to the reward chest

![A Fractured Archive raid replayed on Outside.wiki: the team at the treasure room's chest in 3D, its unique called out in the tick log, the bosses along the timeline](https://raw.githubusercontent.com/jhmcubed/outside-plugin/3efa4a8671f2d5164576970d1505398cf5247fca/assets/replay.png)

**Every kill, every best**

![Entities slain: each boss's kill count, best time and rank](https://raw.githubusercontent.com/jhmcubed/outside-plugin/3efa4a8671f2d5164576970d1505398cf5247fca/assets/entities-slain.png)

**The side tab in RuneLite**

![The Outside side tab's three tabs: Page (goals, who sees it, Dink, the register, the aether, the key), Model (capture your character, a still or a motion) and Encounters (recorded fights, kept for good, featured)](https://raw.githubusercontent.com/jhmcubed/outside-plugin/3efa4a8671f2d5164576970d1505398cf5247fca/assets/side-tab.png)

## What it does

Your gear, stats, quests, diaries and slayer task on a page of your own at **Outside.wiki/&lt;your name&gt;**: your equipment, inventory, looting bag, seed box, chugging barrel, rune pouch, bolt pouch and Dizana's quiver, each skill's level and experience, your quests, Achievement Diaries, combat achievements, slayer task and music tracks unlocked. Your page updates when you press **Update my page**, and by itself a minute after you log in and then once an hour while you're logged in. It can also show what you're doing, the way RuneLite's own Discord plugin shows it in your Discord status (the skill you're training, the area you're in by name).

It also records your fights at bosses and raids, tick by tick, and puts each on your page as it ends (or only when you choose), so anyone can watch it back there in 2D or 3D, scrubbing to any moment; its moment on your page is the kill and its drop, or the chest you opened with its reward window as you saw it. **Recording your encounters**, below, says what's recorded, and how to watch, save and share a recording.

## Getting started

1. Install **Outside** from the Plugin Hub (RuneLite's wrench icon, then Plugin Hub).
2. Log in, open the **Outside** side tab (a lime ✼) and press **Make my Outside page**. Your page is made under the name you're logged in as, at Outside.wiki/&lt;your name&gt;, and its key is saved in the plugin's settings for you. Its first update goes as it's made.
3. Prove the name is yours. Until then, the page marks it **unproven**. Gain some experience, stop, press **Update my page**, then log out once the side tab says **ready** (a second or two): within a few minutes the official hiscores confirm it. If you gain more experience after it says ready, the side tab tells you to press Update my page again first. The side tab says whether it's proven, and if it didn't work, why.
4. From then on, press **Update my page** whenever you want your page to show what you have now (once a minute at most: pressed sooner, the button counts down and it goes by itself when the minute's up). It also updates by itself a minute after you log in, and every hour you're logged in after that. Your page says when it was last updated.

**More than one computer:** your page's key is kept with your account on the computer that made it. On another, if the side tab offers to make a page, don't: copy the key on the first (the Page tab's **Copy my station key**) and paste it on the other in the plugin's settings (Advanced, Station key).

**More than one character:** each has its own page and key. Logging into another character shows that one's page in the side tab, or the button to make one. An alt never shows on a main's page.

**A name someone else took:** if someone made a page under your name but never proved it, the side tab says so, and proving it the same way (gain experience, stop, Update my page, log out once the side tab says ready) makes the page yours. A proven name can't be taken.

**A new name:** change your name in the game and your page follows it. The first time you log in under the new name, Outside moves your page to Outside.wiki/&lt;your new name&gt; with everything on it (only for the same account; it's proven again the same way), and the old address leads there until someone takes that name.

## Recording your encounters

Outside records your fights at bosses and raids on your computer, tick by tick, as the game sends them to your client: where everyone stands, every hitsplat, animation, projectile and graphic, the health bars, the chat and the sounds, your gear, inventory, levels and prayers, the arena, and each reward window you open as you saw it. Of a click it keeps only whether you walked or clicked something, and where in the game world: never your mouse. It's the game's own record of the fight, not a video of it, so your page rebuilds it from any side, and a saved recording can be read line by line or shared.

**What it records.** With **Record my encounters** on (as it is to begin with) and an Outside page made, a recording starts by itself when you arrive at a boss or a raid, and ends with the kill, your death or your leaving. A raid is one recording, from entering to leaving its treasure room (a death doesn't end it); so is a Gauntlet or a Fortis Colosseum run (to its chest or claim), the Inferno or the Fight Cave (every wave), a Doom of Mokhaiotl delve (every level, to your claim or your death), and Barrows or the Moons of Peril (to the chest). A boss out in the open (the Giant Mole's lair, Scurrius, the King Black Dragon…) starts with your fight with it, each kill its own. Anything else: **Record now** (then **Stop**) in the side tab's **Recordings** tab, or its NPC ids in the settings' **Also for these NPCs**. Never in the Wilderness, a PvP area or on a PvP world.

**Watching it.**

1. Fight. The Recordings tab says what's being recorded, then lists it under **Your recordings** (its **Recent** view): who you fought, when, how long, and whether it was a kill or you died.
2. With **Put each on my page** on (as it is to begin with), each fight with a result goes to your page by itself as it ends, other players' names, their chat and your exact experience taken out first. Off, press **Put on my page** on one: a window says what's taken out, then asks.
3. **Open** beside it opens its own page, Outside.wiki/&lt;your name&gt;/fight/&lt;id&gt; (it's on your page too, with your other encounters). Play it in **2d** or **3d** (rebuilt from the game's own files), a tick at a time or at ¼× to 4×, from anywhere on its trace; **share** copies a link at the tick it's on; **keep as a video** makes a video file of a stretch of it, there in your browser.

![An encounter's own page on Outside.wiki: Ocellus in the Fractured Archive replayed in 3D, with share, save the file, save the tick log and keep as a video over it, the raid's trace under it and this tick's lines beside it](https://raw.githubusercontent.com/jhmcubed/outstation/4d3b3d74ff30cc956557ab70e19286abd177a1a6/plugin/assets/encounter-page.png)

**Glimpses.** Some moments aren't fights: a pet turning up while you rake a patch, a 99, a new collection log slot, a combat task. With **Record glimpses** on (as it is to begin with), each kind you tick under the settings' **Glimpses** heading (**Pets**, **Levels from** a level you choose, 99 to begin with, **Collection log slots**, **Combat tasks**) is recorded as a short glimpse from the game's own line for about 4 seconds (a pet's until it's beside you), with its scene moment, and listed in the Recordings tab with your encounters, marked as a glimpse, and on its own under the **Glimpses** view. Nothing is recorded before the game's line, and nothing is kept in memory waiting for one. A glimpse goes to your page as an encounter does (with **Put each on my page**). Never during an encounter (the encounter has it already), never in the Wilderness, a PvP area or on a PvP world.

**More glimpses.** Under the same heading: **Big drops worth at least** (1,000,000 coins to begin with: one item in a drop, a stack counting as one, at Grand Exchange prices, from a monster, a clue, a chest or a pocket), **Raid purples** (read by RuneLite's Loot Tracker, which needs to be on), **Kill counts every** (your first kill of a boss and every 100th), **Clues from** (elite and master to begin with, and every 100th of any tier), **Quests**, **Achievement diaries**, **Levels past 99**, **Experience every** (each 50 million past 99) and **Deaths** (off to begin with). One moment is one glimpse: a clue whose casket holds a big drop and a new log slot goes up once, saying all three, and a purple or a kill count milestone in a fight is marked on that encounter instead of being a glimpse of its own.

**Posting them to your Discord.** Near the top of the Recordings tab, under Record now, **Post to Discord** opens the setting your page's **Edit my page** has too (they're one setting): paste a webhook from your Discord server (Server Settings, Integrations, Webhooks, New Webhook, Copy Webhook URL), press **Save**, and tick what the Outside relay posts there: **Personal bests**, **Collection log slots**, **Kept for good**, **Every fight**, or **Glimpses**. Each post is the fight's Outside.wiki link, and only fights shown to anyone go. **Send a test** posts a test line; **Remove** stops it. The webhook goes to the Outside relay only, when you press Save: it's never kept in RuneLite's settings. Up to five webhooks, each with its own ticks: pick one from the list at the box's top to change its ticks, or **A new webhook** to add one. Each shows shortened; the eye button shows its whole address. To change a webhook's address, remove it and add the new one. A personal best posts as the fight goes up, since its time goes with it (the game's own "Fight duration" line, already in the recording).

**Saving and sharing it.** On its own page, **save the file** downloads the recording itself (a `.jsonl.gz`: gzipped JSON lines, one event a line, in Encounter Recorder's format, so it opens in Encounter Replay too), and **save the tick log** every tick's lines as text, as "this tick" words them. That file is the copy on your page, with other players' names, their chat and your exact experience taken out: the one to share with anyone who wants the real fight, tick by tick (anyone who can open its page can save it too). The recordings on your computer (RuneLite's folder, plugin-data/outside/encounters: the Recordings tab's **Copy the folder's place**) are whole, other players' names and all.

## The side tab

Beside its title, two buttons: the Outside Discord (help, and everyone else who uses it) and this plugin's code on
GitHub.

At the top: your page's address, a box with whether it's proven yours, who sees it and when it was last updated, and
three buttons: **Update my page** (it counts down if you press it within a minute of the last), **Open my page**
(with **Edit my page** beside it, below)
and **Show what's sent** (exactly what Update my page would send now, every field of it, in a window; nothing is sent by
opening it). Under them, three tabs:

**Edit my page** opens your page in your browser as its owner, for the next 12 hours in that browser: there you can keep your encounters' moments, read and tend your register, and arrange the page and give it a theme song:
**arrange this file** (under your name) lets you drag your page's sections into the order you want, hide the ones you'd
rather visitors didn't see, and move and widen the panels at the top; **done** keeps it for everyone who opens your page,
**never mind** leaves it as it was, **as it was** puts everything back. In the theme box in the page's right margin (a
tab at the bottom right on a phone), paste up to ten SoundCloud songs' (or sets') own links, say where each starts if
you like, and press **set**: visitors see each song's name and who made it, and hear them in your page's own player when
they press play (nothing is asked of SoundCloud until then, and each song is credited to its maker and links to its
SoundCloud page). Visitors can move through a song, change the volume, skip and shuffle or repeat for their own visit;
only you choose the songs and how a visit starts, from this button. The link works for 12 hours, only in that browser,
and can do nothing else. The
plugin sends nothing from the game for it.

- **Page:** when your page updates, and what goes with it; then, in this order:
  - **Your goals:** **Add a goal item**, and under it your goals, each with a ✕ that takes it off and a choice of the one your page shows as its 3D model, or No 3D model (the Goal items feature, below).
  - **Who sees it:** whether your page is open to anyone (and on Outside.wiki's globe while you play) or friends only. **Make it friends only** / **Open it to anyone**, and **Copy the friends' link**.
  - **Your characters:** link your other characters to this page. Press **Add a character** on your main for a one-time code (copied for you; it lasts 10 minutes and works once), then type it in your alt's own side tab under **Link to my main**. Each character keeps its own page. Links start private: tick an alt on your main to show it, and your main's page lists it with a link back from the alt's. The ✕ beside a character unlinks it, from either side, at once. Up to 10 alts; an alt can't have alts of its own.
  - **Copy my address for Dink:** if you use the [Dink](https://github.com/pajlads/DinkPlugin) plugin, this copies your page's address for it. Paste it on its own line in Dink's **Primary Webhook URLs**, and the notifications you switch on in Dink (levels, kills, drops, pets, clues, collection log slots…) show on your page and on Outside.wiki's globe as field reports as they happen. Outside itself sends nothing for this: Dink does, as it does to Discord. Nothing from the Wilderness or PvP is ever shown (a kill, death, drop or level there, a Wilderness boss, a player kill), nothing that names another player, and Dink's world, location and screenshot aren't kept. The address holds your page's key, so keep it to yourself; to stop, delete the line in Dink.
  - **Your page's register:** visitors sign your page's register (its guestbook). The side tab says how many notes are new, and once a login so does a line in your chat box. **Edit my page** (here too) opens your page in your browser as its owner, with **take back** and **ban** beside each visitor's note, and who you've banned (with **unban**); the notes there count as read. The link works for 12 hours, only in that browser. The plugin only reads the count (with the proof, when you log in or press Refresh); it sends nothing for it.
  - **Talk in the aether as me:** the aether is Outside.wiki's chat across every page, and a name that's a page's needs that page's key there. This opens your page in your browser with your key in the address's fragment (the part after `#`, which no server sees); the page takes it out of the address at once, keeps it in that browser, and opens the aether under your name. The same key, kept in that browser, signs your notes in any page's register as you: they carry the lime ✼ and link to your page. As in the aether, your name signs there only with your key: without it, a note under your name is turned away.
  - **Your page's key:** **Copy my station key** puts your page's key on the clipboard, for Outside on another computer: paste it there in the plugin's settings (Advanced, Station key). Keep it to yourself: whoever has it can change your page. A key pasted there is also kept with your account once your page takes an update from it, so it isn't lost if the setting is emptied (by RuneLite's Reset, say).
  - **Take my page down** (it asks first: everything on the page goes and the name is free again).
- **Model** (with "Character model" on): **Capture my character** records the next emote you do within 8 seconds, from its start to its end (your pet's too), or you and your pet standing if you do nothing, and puts it on your page under the name you give it. **Ground under my model**, just under it (on to begin with), sends the ground round you (about five tiles each way: its paint and shape, nothing on it) with each capture, so your page draws you standing on it; ticking it again once it's off asks first. **Capture a still** (11/18/2026) keeps you as you are the moment you press it, mid-emote too, as your page's still (`::outsidemodel` does the same); until you set one, the still is your last capture's first moment, and once you have, captures leave it alone. The motions on your page are listed: pick the one shown first, take one off with ✕, or **Take my model off my page**. **Refresh** reads the list again, and whether your page is proven yours; it sends nothing. `::outsidemotion <name>` and `::outsideforget <name>` do the same from the chat.
- **Recordings:** **Record my encounters** and **Put each on my page** (both on to begin with), and **Record now** (or **Stop**), with a line saying what's being recorded; then "kept for good: N of 12" (12 at most; best times and collection log fights are kept by themselves and don't count), and your encounters, one view at a time from the list above them, each with how many it holds: **Recent** (your newest, a trip's kills together), **Kept for good**, **Best times** (each boss's quickest kill on your page, which your page keeps by itself until you beat it): who you fought, when, how long, whether it was a kill or you died, and "best time · kept on page until beaten" where it's one. What else one caught is on a tag under it (a glimpse's other kinds, or an encounter's purple or kill count: "a purple +1"), each whole on its hover. One on your page says **on your page ✓** with **Open**, **keep for good** (it stays past its days; past twelve, the tab says to let one go first; on a best time it reads **keep once beaten**, as your page keeps a best time anyway until it's beaten; a collection log fight says "✓ kept on page for good" instead, as your page keeps it for good by itself), **shown to anyone**, **feature** (your page's stage shows it first, its moment turning; featuring keeps it) and **take down** (off your page, after asking; it stays on your computer and won't go up again by itself). One not on your page says whether it's going up by itself, waiting (and why), or didn't go, with **Put on my page** (it shows you what's taken out first, then asks) and **shown to anyone**. ✕ deletes one from your computer. **Copy the folder's place** copies where they're kept, to paste into your file manager.
- **Recordings, Collection log:** a fourth view in the tab's list, the fights that added to your collection log (the game's "New item added to your collection log" line in them), each saying "new in your log: …"; your page keeps them by itself, and your recordings of them stay on your computer past **Space for recordings (MB)**.

## Settings

Under five headings, each switch on to begin with:

- **Your page:** **Send to my Outside page**, the main switch. Off, nothing is sent, and what it sent comes off your page.
- **Goal items:** **Add a goal item** (in the Outside side tab's Page tab, under Your goals, or `::outsidegoal`) opens the game's own item search in the chatbox: type part of a name, click the item you're after, and it's added to your goals (10 at most). Your page shows each one under your character with your kill count where it drops and how dry you are for it, from the wiki's drop rates: the one you pick in the Page tab with its 3D model, the rest listed under it (or, with No 3D model picked, all of them listed with their pictures). The Page tab lists your goals under that button, each with a ✕ to take it off (`::outsidegoal clear` takes them all off). When one drops for you (the loot of a kill, a raid's chest or a casket) or the game's collection log says you got it, your page says when, and at how many kills, with your next update.
- **On your page:** **Gear and inventory**, **Skills**, **Quests, diaries and progress** (and the collection log's count, kill counts and clue counts), **Slayer task**, **Item charges**, **Doom of Mokhaiotl delves**, **Bank**, **Deathbank** and **Character model**: each its own switch, and switching one off takes it off your page. Bank and Deathbank start off; switch them on to put them on your page. Bank, Deathbank and Character model show a warning when they're switched on. (**Ground under my model** isn't here: it's a box in the side tab's Model tab, under Capture my character, and asks before it's switched back on.)
- **Send my collection log** (under On your page, **on** to begin with): open your collection log in the game and press **Outside** in its top row (beside the other plugins' buttons, such as WikiSync's or TempleOSRS's), and the slots you have in it go to your page straight away; the chat says how many ("your collection log is on your page: 648 slots"). The button opens the log's own search for a moment, as WikiSync's does, because the game only hands a plugin the page you're looking at until the search is opened. After that, each slot the game's chat says you've added ("New item added to your collection log", the game's "Collection log - New addition notification" setting) goes up within three minutes, several together as one. Your page shows your collection log, its drop rates and which pets you have from it where RuneProfile has nothing for you, or where it's newer than RuneProfile's. The side tab says what your page has ("your collection log is on your page: 648 slots, 5 minutes ago"), or, while the game says you have more slots than your page does, "press Outside at the top of your collection log". In the Wilderness, a PvP area or on a PvP or Deadman world it waits, and goes once you've left. Opening the log from a house's adventure log (someone else's) sends nothing, and neither does a seasonal world. Off takes it off your page.
- **Answer !outside in the chat** (under On your page, **on** to begin with): type `!outside` and a collection log page in the game's chat (`!outside nex`, `!outside cox`, `!outside dks`), and everyone who sees it with Outside sees your line become that page of the collection log on your Outside page: the page, how many of its slots you have, your kill count there and each item you've had, as RuneProfile's `!log` does for its own. `!outside missing nex` shows what you haven't had yet from it, and `!outside` alone your whole log's count and your page's address. An item that came in an encounter recorded on your page (shown to anyone) has the kill count it came at beside it ("at 1,198 kc"), so anyone can watch that kill on your page; `!outside replay` names your newest encounter shown to anyone (`!outside replay nex`, your newest at Nex): how long it took, the kill count, when, and the slots it filled. It's yours to answer once you've pressed **Outside** at the top of your collection log, and only while your page is open to anyone and proven yours. With this on, your chat does the same for anyone else's `!outside`. It's `!outside` rather than `!log` so that RuneProfile's `!log` keeps working beside it: RuneLite allows each chat command to only one plugin.
- **What you're doing:** **What I'm doing**, as RuneLite's Discord plugin shows it.
- **Recordings:** **Space for recordings (MB)** (200): how much your encounters and glimpses take on this computer, together; past it, the oldest go, except those your page keeps: kept for good, featured, a best time, or one that added to your collection log.
- **Encounters:** **Record my encounters** (on): your fights at bosses and raids are recorded by themselves, from when you arrive (where a boss isn't in an instance, such as the Giant Mole's lair, or has no area of its own on RuneLite's list, such as Scurrius, the Hueycoatl or the King Black Dragon, from when your fight with it begins, each kill its own) to the kill (yours, or the boss's death when another player has the credit; at the Dagannoth Kings, the last king you fought), your death or your leaving (a raid goes on after a death, to its end; the Inferno and the TzHaar Fight Cave are one recording each, every wave to TzKal-Zuk or TzTok-Jad; Barrows and the Moons of Peril run from your first fight to the chest; a Doom of Mokhaiotl delve is one recording, every level, to your death or your claim and leaving the burrow; the Gauntlet, the Corrupted Gauntlet and the Fortis Colosseum are one recording each from when you enter, the Gauntlet's to its reward chest opened, the Colosseum's every wave to your claim). **Put each encounter on my page** (on): **each encounter is sent to your page by itself as it ends**, with a moment of its scene; off, only when you press Put on my page. **Players around you** (on): the players near you are recorded too, a raid's team (where they stand, their gear, animations and hitsplats); an encounter you put on your page carries them with every name taken out. **Also for these NPCs**: NPC ids that start a recording too, for a fight Outside doesn't know as a boss. Recordings need an Outside page, and are never made in the Wilderness, a PvP area or on a PvP world.
- **Advanced** (closed): **Station key**, your page's key, only if you were given one (it starts `outstation1:`): it puts your updates on that page, in place of a page you made here.

## What it sends, and only that

Everything goes to the Outside relay, a server on Cloudflare run by the plugin's author. As with any website, the relay sees your IP address.

**When you make your page** (only when you press Make my Outside page): your character's name and your account hash (the number RuneLite gives plugins for your account), once. The relay keeps only a hash of it, to prove the page is yours, and shows it to nobody.

**When your name changes in the game:** your new name and your account hash again, once, so the relay can check it's the same account before it moves your page.

**With each update** (when you press Update my page, a minute after you log in, once an hour while you're logged in, and once as your page is made), whatever is switched on:

- your character's name and account type (normal, ironman…)
- **worn and carried:** your equipment and inventory; the looting bag's contents once you've looked in it; the seed box's and chugging barrel's once you've opened them; your rune pouch's runes; your bolt pouch's bolts; Dizana's quiver's ammunition; and each item's name and Grand Exchange price
- **skills:** each skill's level, boosted level and experience
- **quests, diaries and combat achievements:** your quest points and which quests you've done or started, each Achievement Diary area's tiers and tasks done, and your combat achievement points and tasks done in each tier, and your collection log's count (slots filled and in all) with the names of the slots the game's chat said you added since the last update (the game's "Collection log - New addition notification" setting), and your kill counts and clue counts as the game's chat last said each one ("Your Vorkath kill count is: 418", "You have completed 152 hard Treasure Trails"; never a Wilderness boss's), kept on this RuneLite for the account
- **my personal bests** (on to begin with): the personal best times RuneLite already keeps for you (its Chat Commands plugin's, from the game's kill and personal best lines and your house's Adventure Log), each by its boss, a raid's by team size; only when they've changed since the last update, and none while the Chat Commands plugin is off; never a Wilderness boss's. Your page shows them as your best times
- **my slayer task:** the monster, how many are left of how many, the area if your master named one, your slayer points and your task streak
- **music tracks:** how many music tracks you've unlocked and how many the music cape needs (every track but the holiday ones), as the game's music tab counts them
- **item charges:** each worn or carried item's charges, as the game tells you them in its chat when you check one or as it's used
- **Doom of Mokhaiotl delves:** when you read the board beside the Doom of Mokhaiotl, how many delves you've finished at each level (as the Delve Calculator plugin reads it), and how many of them a death lost, counted from the game's chat since you've had this version: a death in a delve loses every drop of its run, so your page leaves those levels out of your odds
- that you've logged out

**With the next update after you look** (only with its switch on):

- **my bank:** your whole bank, every item, how many and its tabs, read when you use your bank
- **my deathbank:** the Item Retrieval Service's deathbank (as at Hespori, Zulrah or Vorkath), which one it is and what's in it: what a death put there, read once you're back on your feet, and again as its window shows it when you look in it; emptied, it comes off your page

**When you press Outside in your collection log** (only with "Send my collection log" on, as it is to begin with): each item you have in your collection log and how many, with the log's tabs and pages and their items' names as the game lays them out, straight away (in the Wilderness, a PvP area or on a PvP or Deadman world, once you've left); and each slot the game's chat says you've added after that, within three minutes.

**When someone types !outside in your chat** (only with "Answer !outside in the chat" on, as it is to begin with): their name and the page they asked for, to fetch the answer for your chat. Nothing about you goes with it, but, as with any website, the relay sees your IP address.

With each encounter that goes on your page, the collection log slots the game's chat said you added in it and the kill count it gave (both already in the recording, as the game's own lines), so `!outside` can say which kill a slot came from. An encounter that filled a slot stays on your page until you take it down. With it too, each kill's time and personal best as the game's chat gave them ("Fight duration: 1:48. Personal best: 1:12", a raid's completion time), also already in the recording, so your page and your Discord show them as it goes up.

**When you add a goal item** (only with "Goal items" on): your goals' names, the 3D model as the game draws it of the one your page shows; and, when one drops for you or the collection log says you got it, your kill and clue counts then (sent with your next update).

**When you capture your character** (only with "Character model" on, and only when you press Capture my character or Capture a still, or use `::outsidemodel` or `::outsidemotion`): your character's model as you look then (its shape, colours and effects, nothing else), the motion's frames if you did an emote, your pet's the same; and, with "Ground under my model" on, the ground round you then, about five tiles each way (the tiles' paint and shape: no objects, people or items).

**Each encounter, as it ends** (with **Put each encounter on my page** on, as it is to begin with, a fight with a result: a kill, a completion, a chest, your death, a failed run or leaving mid-fight, and anything you recorded with Record now; the rest, and everything with it off, only when you press Put on my page, after a window that says what's taken out and what goes): the recording of that fight, with every other player's name taken out first (wherever it appears), other people's chat, and your exact experience (your levels stay). What's left is what you and the NPCs did, tick by tick: where everyone stood (other players unnamed), your gear, inventory, levels, prayers and hitsplats, and the arena. With it goes its **scene moment**: the scene your game drew round the kill (the ground, the scenery, everyone in it, the projectiles and graphics, the items on the ground with their names and prices as RuneLite's Ground Items plugin shows them) for the few seconds round it, as coloured dots, so your page can show it turning; when the moment is a chest opened or a corpse looted, a picture of just the reward window (or your inventory) as your game drew it then, and when a pet came, a picture of just the chatbox's line that said so. Your page shows them to anyone who opens it, or only to you (as your page starts new ones, unless you tick or untick shown to anyone); the newest ones shown to anyone are also listed on Outside.wiki's front page (who fought, the boss, how long, how it ended and its moment), never a friends-only page's or one kept to yourself. Nothing goes from the Wilderness, a PvP area or a PvP world. One that can't go (no connection, or more than 60 in an hour) goes later, once; your recordings are kept in RuneLite's folder on your computer (plugin-data/outside/encounters).

**Each glimpse, as it ends** (each kind you tick under Glimpses, with Put each encounter on my page on): the same as an encounter's, stripped the same way, for its few seconds from the game's own line, marked as a glimpse of its kind.

**Your Discord webhook** (only when you press Save under **Post to Discord** in the Recordings tab): the webhook you pasted and the ticks, to the Outside relay, which keeps them for your page and posts the fights you ticked to it. Reading the setting (when you open that box) sends nothing but your page's key. The webhook is never kept in RuneLite's settings.
The eye button reads the setting again with that webhook's whole address in the relay's answer, shown in the box and kept nowhere.

**Your characters** (only when you press **Your characters**, **Add a character**, **Link to my main**, a tick or a ✕ in the Page tab): your page's key and, to link, the code you typed or the character you ticked or unlinked, to the Outside relay. A link shown says on both pages that the two characters are one player's; one kept private, only you see.
**What I'm doing** (sent as it changes, once a minute at most, and with each update): only what RuneLite's own Discord plugin puts in your Discord status: the skill you're training, and the area you're in by its name (a boss, a city, a dungeon, a minigame, a raid or a region), with one fixed point of that area so the globe can light you there. Never your exact tile or your world.

**In the Wilderness, a PvP area, or on a PvP or Deadman world**, no update is taken (pressed there, it waits and goes once you leave) and what you're doing says nothing. Ferox Enclave, the Wilderness's safe town, counts as safe.

**Never sent:** your screen, your private messages, friends chat or clan chat, or other players' names (an encounter takes them out). Your chat is otherwise read only for the game's own messages (such as an item's charges), except in an encounter you put on your page, which keeps your own public chat and the game's messages as part of the fight. Your exact tile and world go only in an encounter, never with an update or what you're doing. Your bank and deathbank go only if you switch them on under On your page (they start off); off, they stay on your computer.

Your page shows what was sent to anyone who opens it, unless you make it friends only.

## Questions and problems

Ask in the Outside Discord, https://discord.gg/GCYzWYwawz (the side tab's Discord button), or open an issue at
https://github.com/jhmcubed/outside-plugin/issues.

## Credits

The Achievement Diaries' completion rule and the game's diary summary scripts are read as Dink reads them (github.com/pajlads/DinkPlugin, its AchievementDiary and DiaryNotifier), BSD 2-Clause, Copyright (c) 2022, Jake Barter. The slayer task is read as RuneLite's own slayer plugin reads it (github.com/runelite/runelite, its SlayerPlugin), BSD 2-Clause, Copyright (c) 2017, Tyler, and (c) 2018, Shaun Dreclin.

What you're doing matches RuneLite's own Discord plugin on purpose: its areas' names, groups and region ids (`DiscordGameEventType`) and the way it reads them (`DiscordPlugin`, `DiscordState`), Copyright (c) 2018, Tomas Slusny and PandahRS, BSD 2-Clause. On a boat, the player's place is read as RuneLite's `Perspective.localToMinimap` reads it, and as the Sailing plugin (LlemonDuck/sailing, BSD 2-Clause) does.

Ferox Enclave's bounds are the Shortest Path plugin's (github.com/Skretzo/shortest-path, its `WildernessChecker.java`; BSD 2-Clause).

The encounters' recorder is Encounter Recorder's, by Mr Gnome (github.com/mrgnomnom/encounter-recorder, on the Plugin Hub as Encounter Recorder), BSD 2-Clause, Copyright (c) 2026, Mr Gnome (its notice in `NOTICE`). Outside writes the same files, so a recording from either plays in Encounter Replay (encounter-replay.pages.dev) and on Outside.wiki.

Outside is BSD 2-Clause licensed (`LICENSE`).
