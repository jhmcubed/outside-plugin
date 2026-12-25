package wiki.outside;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.ImageIcon;
import javax.swing.SwingUtilities;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.materialtabs.MaterialTab;
import net.runelite.client.ui.components.materialtabs.MaterialTabGroup;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.SwingUtil;

/**
 * The plugin's side tab (11/15/2026). It shows:
 * <ul>
 * <li>whose page it is and a way to open it; making a page for the character logged in, and proving it theirs;</li>
 * <li>"Update my page" and when it was last updated (11/16/2026, the snapshot);</li>
 * <li>capturing the character (the next emote done within 8 seconds, else them and their pet standing), the motions
 * on their page, which one it shows first, taking one away, and taking their model off their page;</li>
 * <li>their encounters (11/21/2026): recording on or off, one by hand, and the recent ones, each put on their page or
 * not, shown to anyone or kept to themselves, or deleted;</li>
 * </ul>
 * Everything it does goes through the plugin (OutsidePlugin's panel hooks); this only draws.
 */
public class OutsidePanel extends PluginPanel
{
	/** what the panel asks the plugin to do */
	public interface Hooks
	{
		void capture(String name);

		/** "Capture a still": the model as it is now, as the page's still (update 4). */
		void captureStill();

		void refresh();

		void first(String name);

		void forget(String name);

		void removeModel();

		/** "Ground under my model": whether it's on, and switching it */
		boolean ground();

		void setGround(boolean on);

		void openPage();

		/** The header's buttons (12/07/2026): the Outside Discord, the plugin's code. */
		void openLink(String url);

		/** "Edit my page" (11/21/2026, update 6; round nine): the page opened as its owner, as the register's button
		 *  opens it, for 12 hours. */
		void editPage();

		void claim();

		/** "Copy my station key": the page's key, for the outstation or Outside on another computer. */
		void copyKey();

		void update();

		/** "Add a goal item": the game's item search, the item picked added to the goals on the page (update 3; a list
		 *  since 11/19/2026). */
		void addGoal();

		/** The goal picked beside the others: the one shown as its 3D model on the page (11/19/2026). */
		void showGoal(int id);

		/** The ✕ beside a goal: taken off the page (update 4). */
		void forgetGoal(int id);

		/** A goal's row dragged by its handle to this place in the list, counted without it (11/22/2026). */
		void moveGoal(int id, int to);

		/** "No 3D model": every goal listed on the page with its picture, none turning (11/19/2026). */
		void noGoalModel();

		/** "Show what's sent": what "Update my page" would send now, in a window. */
		void showSent();

		/** "Talk in the aether as me": the page opened with its key, for the aether under the page's own name. */
		void aetherAsMe();

		/** "Copy my address for Dink": the page's address for the Dink plugin's webhooks, to the clipboard. */
		void copyDink();

		void friendsOnly(boolean on);

		void copyFriendsLink();

		/** (update 11, 12/05/2026; relay/src/link.ts) "Your characters" opened: the page's links read (GET /link). */
		void linksOpened();

		/** "Add a character": a one-time code for an alt (POST /link/<main>), copied. */
		void linkCode();

		/** "Link to my main": the code typed, claimed with this character's own key (POST /link/<alt>&code=). */
		void linkClaim(String code);

		/** An alt's link shown on both pages, or kept to the two (POST /link/<main>&alt=&shown=). */
		void linkShown(String alt, boolean shown);

		/** Unlink: an alt from the main's list, or the main from the alt's (DELETE /link/<channel>/<other>). */
		void unlink(String other);

		void takeDown();

		void tendChat();

		/** "Record my encounters" (the setting): whether it's on, and switching it. */
		boolean recordingOn();

		void setRecordingOn(boolean on);

		/** "Record now", or "Stop" while one's running. */
		void recordToggle();

		/** The Encounters tab opened, or its Refresh: the list read again, and the page's own (what's on it, and whether
		 *  the page takes encounters at all): the one request this tab makes by itself, on the press that opens it. */
		void encountersShown();

		/** "Put on my page": the recording stripped, what was taken out said, and sent once that's agreed to. */
		void putFight(String file, boolean shown);

		/** "Shown to anyone" ticked or not: on the page at once if it's there, else the choice for when it goes. */
		void fightShown(String file, boolean shown);

		/** "Open": its page on Outside.wiki, outside.wiki/<name>/fight/<id>. */
		void openFight(String file);

		/** A trip's "Open" (update 8): its page with the whole trip, outside.wiki/<name>/fight/<id>?trip=1. */
		void openTrip(String file);

		/** "Put each encounter on my page" (the setting, 11/21/2026): whether it's on, and switching it. */
		boolean sendingOn();

		void setSendingOn(boolean on);

		/** "keep for good" ticked or not: kept on the page past its days (at most the relay's twelve), or let go. */
		void keepFight(String file, boolean keep);

		/** "✼ feature it": the page's featured encounter, its stage (and kept for good). */
		void featureFight(String file);

		/** "take down": off the page (the file stays on this computer). */
		void takeDownFight(String file);

		/** The ✕: the recording's file deleted from this computer (one on the page stays there). */
		void deleteEncounter(String file);

		/** "Copy the folder's place": where the recordings are, for a file manager. */
		void copyEncountersFolder();

		/** "Post to Discord" opened (update 10, 12/04/2026): the page's own Discord setting read (GET
		 *  /fights/<channel>?discord=1), the same one Edit my page shows. Only on that press. */
		void discordOpened();

		/** "Save": the webhook pasted (null: left as it is; "": taken away) and the four ticks, to the relay (POST
		 *  ?discord=1). The webhook goes to the relay only, never into RuneLite's settings. */
		void discordSave(String webhook, boolean all, boolean best, boolean slots, boolean kept, boolean glimpses);

		/** "Send a test": a test message to the webhook now (POST ?discord=1&test=1). */
		void discordTest();

		/** (update 11, 12/05/2026; ghillie: several webhooks, each with its own ticks, as Dink has) the whole list, in
		 *  order (POST ?discord=1 {hooks}): each a webhook kept as it is ({@link Hook#keep}) or one pasted
		 *  ({@link Hook#url}), with its ticks; {@code reveal}, the webhook to show whole in the answer, or -1. */
		void discordHooks(List<Hook> list, int reveal);

		/** "Send a test" to webhook {@code i} (POST ?discord=1&test=1&hook=i). */
		void discordTest(int i);

		/** The eye: the setting read again with webhook {@code i}'s whole address (GET ?discord=1&reveal=i). */
		void discordReveal(int i);
	}

	/** a motion on their page, as the relay lists it */
	public static final class Motion
	{
		final String name;
		final int frames;

		public Motion(String name, int frames)
		{
			this.name = name;
			this.frames = frames;
		}
	}

	private static final Color LIME = new Color(0xb9, 0xff, 0x00);
	/** The header's links (12/07/2026): the Outside Discord's invite (never expires), the plugin's code as the Hub builds it. */
	static final String DISCORD = "https://discord.gg/GCYzWYwawz", CODE = "https://github.com/jhmcubed/outside-plugin";
	/** outside.wiki's teal (its pages' --p-teal, #0494aa): a trip's bar in Recent */
	private static final Color TEAL = new Color(0x04, 0x94, 0xaa);
	/** (12/03/2026) a best time's mark, and a collection log slot's (the game's own log's orange) */
	private static final Color GOLD = new Color(0xff, 0xd7, 0x00), LOG_ORANGE = new Color(0xff, 0x98, 0x1f);
	private final Hooks hooks;
	private final JLabel who = new JLabel(" ");
	private final JLabel status = new JLabel(" ");
	private final JTextField name = new JTextField();
	private final JButton capture = new JButton("Capture my character");
	private final javax.swing.JCheckBox ground = new javax.swing.JCheckBox("Ground under my model");
	private final JPanel motions = new JPanel();
	private final JPanel start = new JPanel();
	private final JPanel page = new JPanel();
	private final JButton claim = new JButton("Make my Outside page");
	private final JLabel claimStatus = new JLabel(" ");
	private final JLabel proofLine = small(" ");
	// (the box at the top, 11/17/2026: what's true now, a line each)
	private final JLabel infoProof = small("…");
	private final JLabel infoAccess = small("…");
	private final JLabel infoUpdated = small("not this session");
	private final JLabel otherLine = small(" ");
	// (in the Hub's version too since 11/19/2026: a player's key for their other computers)
	private final JLabel keyStatus = small(" ");
	// (11/16/2026, the snapshot: "Update my page", when it was last updated from here, and what the last press did)
	private final JLabel snapStatus = small(" ");
	private long snapAt;
	private final javax.swing.Timer snapClock = new javax.swing.Timer(30_000, e -> showSnap());
	// (11/16/2026, Jace, after a press inside the minute went unnoticed and his page kept a necklace he'd taken off: a press
	// too soon waits, and the button counts the seconds down till it goes by itself)
	private JButton updateButton;
	private final JLabel dinkStatus = small(" ");
	private final JLabel notesLine = small(" ");
	/** under Update my page: the collection log's line (update 7), and when the page last took it (0: no time said) */
	private final JLabel clogLine = small(" ");
	private String clogWords;
	private long clogAt;
	private volatile long updateWaits;
	private final javax.swing.Timer updateClock = new javax.swing.Timer(250, e -> updateCount());
	// (11/16/2026, the permissions review: who sees the page, and taking it down, with the plugin alone)
	private final JLabel access = small(" ");
	private final JButton accessButton = new JButton("Make it friends only");
	private final JPanel friendsLink = new JPanel();
	private final JLabel accessStatus = small(" ");
	// (update 11, 12/05/2026: alts under one page)
	private final JButton linksOpen = new JButton("Your characters");
	private final JPanel linksBox = new JPanel();
	private final JPanel linksList = new JPanel();
	private final JButton linkAdd = new JButton("Add a character");
	private final JLabel linkCodeLine = small(" ");
	private final javax.swing.JTextField linkCodeBox = new javax.swing.JTextField();
	private final JPanel linkClaimRow = new JPanel(new BorderLayout(4, 0));
	private final JLabel linksLine = small(" ");

	/** One link as the relay tells it: the other character's channel and name, and whether it's shown. */
	public static final class LinkRow
	{
		String channel;
		String name;
		boolean shown;
	}
	private boolean friends;
	// (11/16/2026: the page's chat tended on the page, with the plugin alone)
	private final JLabel tendStatus = small(" ");
	// (11/21/2026, update 6: the page arranged, and its theme song set, on the page)
	private final JLabel editStatus = small(" ");
	private final javax.swing.JCheckBox recordOn = new javax.swing.JCheckBox("Record my encounters");
	private final javax.swing.JCheckBox sendOn = new javax.swing.JCheckBox("Put each on my page");
	private final JLabel keptLine = small(" ");
	/** how many are kept for good on the page, and how many may be (the relay's FIGHTS_KEPT) */
	private int fightsKept, fightsKeptMost = 12;
	private boolean wasRecording;
	private final JButton recordNow = new JButton("Record now");
	private final JLabel recordLine = small(" ");
	private final JLabel fightsOff = small(" ");
	private final JLabel fightStatus = small(" ");
	private final JPanel fightList = new JPanel();
	/** whether the page takes encounters (null: not read yet), and whether a new one starts shown to anyone */
	private Boolean fightsOn;
	private boolean fightsShownFirst;
	/** the rows as last listed, the character logged in, and the rows whose put is under way */
	private List<EncounterShelf.Row> fightRows;
	private int fightMore;
	private String fightMe;
	// (update 8, 11/28/2026, Jace: "would we be able to organize this section of the plugin a bit better? especially now
	// with kills being grouped together as trips"): which trips are opened to their kills
	private final java.util.Set<String> tripsOpen = new java.util.HashSet<>();
	// (12/03/2026, Jace: "do you think we should organize a player's recorded encounters ... ?", then "yes, please
	// proceed"): the list's views, one at a time, each with how many it holds: the newest, what's kept for good, each
	// boss's best and the fights that filled a collection log slot (the last two kept by the page by itself)
	static final String VIEW_RECENT = "Recent", VIEW_KEPT = "Kept for good", VIEW_BEST = "Best times", VIEW_LOG = "Collection log";
	/** (update 10, 12/04/2026) the glimpses alone: a pet, a level, a log slot, a combat task outside a fight */
	static final String VIEW_GLIMPSES = "Glimpses";
	/** a glimpse's mark in a list (its card's colour beside an encounter's) */
	private static final Color GLIMPSE = new Color(0x9a, 0xd0, 0xff);
	private final javax.swing.JComboBox<String> fightView = new javax.swing.JComboBox<>();
	private String fightViewOn = VIEW_RECENT;
	private boolean fightViewQuiet;
	private final java.util.Set<String> putting = new java.util.HashSet<>();
	// (update 10, 12/04/2026: the page's Discord posts, set here as on Edit my page, one setting on the relay)
	private final JButton discordOpen = new JButton("Post to Discord");
	private final JPanel discordBox = new JPanel();
	private final javax.swing.JPasswordField discordHook = new javax.swing.JPasswordField();
	private final javax.swing.JCheckBox discordBest = new javax.swing.JCheckBox("Personal bests");
	private final javax.swing.JCheckBox discordSlots = new javax.swing.JCheckBox("Collection log slots");
	private final javax.swing.JCheckBox discordKept = new javax.swing.JCheckBox("Kept for good");
	private final javax.swing.JCheckBox discordAll = new javax.swing.JCheckBox("Every fight");
	private final javax.swing.JCheckBox discordGlimpses = new javax.swing.JCheckBox("Glimpses");
	private final JButton discordTest = new JButton("Send a test");
	private final JButton discordForget = new JButton("Remove");
	private final JLabel discordLine = small(" ");
	private boolean discordSet;
	/** (update 11, 12/05/2026) one of the page's webhooks as the relay tells it: shortened, whole only when the eye asked
	 *  for it; or, sent back, kept by its place ({@code keep}) or pasted ({@code url}); and its ticks */
	public static final class Hook
	{
		String shortUrl;
		String url;
		int keep = -1;
		boolean all, best = true, slots = true, kept = true, glimpses = true;
		String broken;
	}

	/** the webhooks as the relay last said (null: not read yet, or a relay before update 11), and which one the ticks
	 *  below are of (its place, or the list's size for "a new webhook") */
	private List<Hook> hookList;
	private int hookOn;
	private boolean hookShowing;
	private boolean hookQuiet;
	private final javax.swing.JComboBox<String> discordPick = new javax.swing.JComboBox<>();
	private final JButton discordEye = new JButton(eye(false));
	private final javax.swing.JTextField discordAddress = new javax.swing.JTextField();
	static final int HOOKS_MOST = 5;

	public OutsidePanel(Hooks hooks)
	{
		this.hooks = hooks;
		setLayout(new BorderLayout());
		setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		JPanel col = new JPanel();
		col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));

		JLabel title = new JLabel("Outside");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(LIME);
		// (12/07/2026, Jace: "a discord button… and maybe a github button too like the runeprofile plugin has": the title
		// with the Outside Discord and the plugin's code beside it, as RuneProfile's header has its own)
		JPanel titleRow = new JPanel(new BorderLayout());
		titleRow.add(title, BorderLayout.WEST);
		JPanel links = new JPanel(new GridLayout(1, 2, 4, 0));
		links.add(linkButton("discord.png", "Help and the community: the Outside Discord", DISCORD));
		links.add(linkButton("github.png", "Report an issue, or read every line of the plugin", CODE));
		titleRow.add(links, BorderLayout.EAST);
		titleRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, titleRow.getPreferredSize().height + 4));
		col.add(titleRow);
		who.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		col.add(left(who));
		col.add(Box.createVerticalStrut(8));
		// (11/15/2026, the plugin first: a player from the Plugin Hub with no outstation and no invite makes their own page
		// here, under the name they're logged in as; docs/protocol.md "Claiming a name")
		start.setLayout(new BoxLayout(start, BoxLayout.Y_AXIS));
		start.add(left(note("No page yet. Log in, then make one: named after your character, it shows your gear, stats, quests and more."
			+ " Each character has its own page and key.",
			"No page yet. Log in, then make one: it's named after the character you're logged in as,"
			+ " and shows what you wear and carry, your stats, quests, diaries and slayer task, updated when you ask, a"
			+ " minute after you log in and hourly while you play. Each character has a page and a key of its own.")));
		otherLine.setVisible(false);
		start.add(left(otherLine));
		start.add(Box.createVerticalStrut(4));
		claim.addActionListener(e -> hooks.claim());
		start.add(wide(claim));
		claimStatus.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		start.add(left(claimStatus));
		start.add(left(note("Have one already? Copy its station key on that computer, then paste it in the plugin's settings here (Advanced, Station key).",
			"Have a page already, made on another computer? There, the Page tab's Copy my station key; then paste it"
			+ " here in the plugin's settings (Advanced, Station key).")));
		start.add(Box.createVerticalStrut(10));
		start.setVisible(false);
		col.add(start);
		// (what needs a page: only when this character has one; 11/15/2026, Jace: on his alt, sburb's motions still showed)
		// (11/17/2026, Jace: "organize our lime green ✼ sidetab menu ... use runeprofile as your example ... nice, clear,
		// and intuitive": a box of what's true now, the three buttons used most, then tabs: the page, your character, more)
		page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
		JPanel facts = new JPanel(new GridLayout(0, 1, 0, 2));
		facts.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		facts.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
		facts.add(fact("Proof", infoProof));
		facts.add(fact("Who sees it", infoAccess));
		facts.add(fact("Last updated", infoUpdated));
		facts.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
		page.add(facts);
		proofLine.setForeground(new Color(0xff, 0x69, 0xb4));
		proofLine.setVisible(false);
		page.add(left(proofLine));
		page.add(Box.createVerticalStrut(8));
		page.add(wide(updateButton = button("Update my page", hooks::update)));
		snapStatus.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		snapStatus.setVisible(false);
		page.add(left(snapStatus));
		clogLine.setForeground(LIME);
		clogLine.setVisible(false);
		page.add(left(clogLine));
		page.add(Box.createVerticalStrut(4));
		// (11/21/2026, update 6; Jace, of editing his own page and adding a song: "Build it, they should be a part of update
		// 6"): Edit my page beside Open my page, the page opened to arrange it and set its theme song
		JPanel openRow = new JPanel(new GridLayout(1, 0, 4, 0));
		openRow.add(button("Open my page", hooks::openPage));
		JButton editButton = button("Edit my page", hooks::editPage);
		editButton.setToolTipText(tip("Open your page as its owner: arrange it, set its theme song, keep your encounters' moments, tend its register (the link works for 12 hours)"));
		openRow.add(editButton);
		openRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
		page.add(openRow);
		editStatus.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		editStatus.setVisible(false);
		page.add(left(editStatus));
		page.add(Box.createVerticalStrut(4));
		page.add(wide(button("Show what's sent", () -> hooks.showSent())));
		snapClock.start();
		page.add(Box.createVerticalStrut(10));

		JPanel display = new JPanel();
		display.setLayout(new BorderLayout());
		MaterialTabGroup tabs = new MaterialTabGroup(display);
		tabs.setLayout(new GridLayout(1, 0, 4, 0));
		tabs.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));

		// the page: when it goes, and what goes with it
		JPanel pageTab = tab();
		pageTab.add(left(note("Updates a minute after you log in, then hourly, or when you press Update my page; never from the Wilderness or PvP."
			+ " Each part has its switch in the plugin's settings.",
			"Your page updates when you press Update my page, and by itself"
			+ " a minute after you log in and every hour you're logged in; never from the Wilderness or a PvP world. What goes on it is in the plugin's"
			+ " settings, each part its own switch.")));
		// (the goal item, 11/17/2026; in the Page tab since 11/18/2026, update 4, Jace: set once and left, not one of
		// the buttons pressed every session, which stay above. A list since 11/19/2026, Cranky: "maybe the button would
		// be 'add a goal item' and it would just add to the list, and you'd just have to x any you don't want anymore";
		// Jace: one of them shown as its 3D model, the rest listed under it)
		pageTab.add(Box.createVerticalStrut(12));
		pageTab.add(left(heading("Your goals")));
		pageTab.add(left(note("Items you're after: your page shows your kill count and how dry you are for each, and the one picked as a 3D model.",
			"Items you're after: your page shows your kill count where each"
			+ " drops and how dry you are for it, and the one picked here as its 3D model (or none).")));
		pageTab.add(Box.createVerticalStrut(6));
		goalAdd.addActionListener(ev -> hooks.addGoal());
		pageTab.add(wide(goalAdd));
		goalList.setLayout(new BoxLayout(goalList, BoxLayout.Y_AXIS));
		goalList.setOpaque(false);
		goalList.setVisible(false);
		pageTab.add(Box.createVerticalStrut(4));
		pageTab.add(goalList);
		pageTab.add(Box.createVerticalStrut(12));
		// (the More tab's parts, folded into the Page tab 11/18/2026, update 4, Jace: all of them are about the page;
		// in his order: who sees it, Dink, the register, then taking it down last, on its own)
		pageTab.add(left(heading("Who sees it")));
		pageTab.add(left(access));
		pageTab.add(Box.createVerticalStrut(4));
		accessButton.addActionListener(e -> hooks.friendsOnly(!friends));
		pageTab.add(wide(accessButton));
		friendsLink.setLayout(new BoxLayout(friendsLink, BoxLayout.Y_AXIS));
		friendsLink.add(Box.createVerticalStrut(4));
		friendsLink.add(wide(button("Copy the friends' link", hooks::copyFriendsLink)));
		friendsLink.setVisible(false);
		pageTab.add(friendsLink);
		accessStatus.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		pageTab.add(left(accessStatus));
		// (update 11, 12/05/2026: alts under one page; the plan's, docs/hub-submission.md "Update 11"; Jace, 11/22/2026:
		// private to begin with, a row of names under the main's on its page. One button until it's opened, read then)
		pageTab.add(Box.createVerticalStrut(12));
		pageTab.add(left(heading("Your characters")));
		pageTab.add(left(note("Link your alts to this page with a one-time code. Each keeps its own page.",
			"Link your other characters to this one: press Add a character here, then type the code in the alt's own"
			+ " Outside side tab, under Link to my main, within 10 minutes. Each character keeps its own page and key; the"
			+ " main's page lists its alts and each alt's links back, only for the links you show. Links start private."
			+ " Up to 10 alts. Unlink from either side, at once.")));
		pageTab.add(Box.createVerticalStrut(4));
		linksOpen.setToolTipText(tip("your alts, or your main, as the relay has them: read when you press it"));
		linksOpen.addActionListener(e ->
		{
			boolean open = !linksBox.isVisible();
			linksBox.setVisible(open);
			if (open)
			{
				linksLine.setText("reading your links…");
				hooks.linksOpened();
			}
			revalidate();
		});
		pageTab.add(wide(linksOpen));
		linksBox.setLayout(new BoxLayout(linksBox, BoxLayout.Y_AXIS));
		linksBox.setVisible(false);
		linksList.setLayout(new BoxLayout(linksList, BoxLayout.Y_AXIS));
		linksList.setOpaque(false);
		linksBox.add(linksList);
		linkAdd.setToolTipText(tip("a code for an alt, copied: type it in the alt's Outside side tab within 10 minutes"));
		linkAdd.addActionListener(e ->
		{
			linksLine.setText("asking for a code…");
			hooks.linkCode();
		});
		linksBox.add(Box.createVerticalStrut(4));
		linksBox.add(wide(linkAdd));
		linkCodeLine.setForeground(LIME);
		linkCodeLine.setVisible(false);
		linksBox.add(left(linkCodeLine));
		linkCodeBox.setToolTipText(tip("the code your main's side tab gave, under Add a character"));
		linkClaimRow.add(linkCodeBox, BorderLayout.CENTER);
		JButton claim = button("Link to my main", () ->
		{
			String c = linkCodeBox.getText().trim();
			if (c.isEmpty())
			{
				linksLine.setText("<html><div style='width:155px'>type the code from your main's side tab</div></html>");
				return;
			}
			linksLine.setText("linking…");
			hooks.linkClaim(c);
		});
		claim.setMargin(new java.awt.Insets(2, 4, 2, 4));
		linkClaimRow.add(claim, BorderLayout.EAST);
		linkClaimRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		linksBox.add(Box.createVerticalStrut(4));
		linksBox.add(linkClaimRow);
		linksLine.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		linksBox.add(left(linksLine));
		pageTab.add(linksBox);
		pageTab.add(Box.createVerticalStrut(12));
		pageTab.add(left(heading("Field reports with Dink")));
		pageTab.add(left(note("Using Dink? Paste this on its own line in its Primary Webhook URLs: what you switch on there shows on your page."
			+ " Keep it to yourself: it holds your station key.",
			"Use the Dink plugin? Paste this on its own line in Dink's Primary"
			+ " Webhook URLs: what you switch on in Dink then shows on your page and the globe as it happens. Nothing from the"
			+ " Wilderness or PvP is ever shown. It holds your station key: keep it to yourself.")));
		pageTab.add(Box.createVerticalStrut(6));
		pageTab.add(wide(button("Copy my address for Dink", () -> hooks.copyDink())));
		dinkStatus.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		pageTab.add(left(dinkStatus));
		pageTab.add(Box.createVerticalStrut(12));
		// (11/16/2026, Jace: "There is currently no way for someone who doesn't have the outstation to remove comments
		// from people off of their profile": the page opens with a link only this browser has, good for 12 hours)
		// (11/17/2026, Jace: the page's chat, while nothing transmits, is its register: visitors sign it, you read it later)
		pageTab.add(left(heading("Your page's register")));
		pageTab.add(left(note("Read the notes visitors leave, take one back or ban its writer. The link works for 12 hours.",
			"Visitors sign your page's register. Read it, take back a note or"
			+ " ban whoever wrote it, on your page itself, opened as its owner: the link works for 12 hours, in the browser it"
			+ " opens in.")));
		notesLine.setForeground(LIME);
		notesLine.setVisible(false);
		pageTab.add(left(notesLine));
		pageTab.add(Box.createVerticalStrut(6));
		pageTab.add(wide(button("Edit my page", hooks::tendChat)));
		tendStatus.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		pageTab.add(left(tendStatus));
		pageTab.add(Box.createVerticalStrut(12));
		// (11/18/2026, Jace: "a button to the plugin that opens up their page and embeds the key into it so they dont have
		// to manually paste it": the aether takes an outstation's own name with its key, asked for on the page otherwise)
		// (11/22/2026: the same key signs notes in any page's register, with the lime star)
		pageTab.add(left(heading("The aether and registers")));
		pageTab.add(left(note("Opens Outside.wiki as you: chat in the aether and sign any register under your own name, with your lime star.",
			"Outside.wiki's chat across every page, and every page's"
			+ " register. Your name is yours there: this opens your page in your browser with your key, kept in that"
			+ " browser, so the aether lets you in under your own name and your notes in any register carry your lime"
			+ " star.")));
		pageTab.add(Box.createVerticalStrut(6));
		pageTab.add(wide(button("Talk in the aether as me", hooks::aetherAsMe)));
		pageTab.add(Box.createVerticalStrut(12));
		// (11/19/2026, Jace: a player with only the plugin needs their key too, for Outside on another computer: his Mac had
		// none, and his PC's went missing; the Hub's version had no way to show it)
		pageTab.add(left(heading("Your page's key")));
		pageTab.add(left(note("For Outside on another computer: paste it there in the plugin's settings (Advanced, Station key). Keep it to yourself: whoever has it can change your page.",
			"For Outside on another computer: copy it here, then paste"
			+ " it there in the plugin's settings, Advanced, Station key. Keep it to yourself: whoever has it can change your"
			+ " page.")));
		pageTab.add(Box.createVerticalStrut(6));
		pageTab.add(wide(button("Copy my station key", hooks::copyKey)));
		keyStatus.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		pageTab.add(left(keyStatus));
		pageTab.add(Box.createVerticalStrut(12));
		pageTab.add(wide(button("Take my page down", () ->
		{
			int sure = javax.swing.JOptionPane.showConfirmDialog(this,
				"Take your Outside page down? Everything on it goes, and the name is free for anyone to claim."
					, "Take my page down", javax.swing.JOptionPane.OK_CANCEL_OPTION,
				javax.swing.JOptionPane.WARNING_MESSAGE);
			if (sure == javax.swing.JOptionPane.OK_OPTION)
			{
				hooks.takeDown();
			}
		})));
		MaterialTab first = new MaterialTab("Page", tabs, pageTab);
		tabs.addTab(first);

		// your character: the model on the page, its motions
		JPanel charTab = tab();
		charTab.add(left(note("Press Capture, then do an emote within 8 seconds (or stand still). Your page keeps it under its name. Capture a"
			+ " still sets your page's still.",
			"Press capture, then do an emote within 8 seconds: it's recorded from its start to its end, your pet's"
			+ " with it. Do nothing, and it records you and your pet standing. Your page shows it, and keeps it under its name."
			+ " Capture a still keeps you as you are the moment you press it, as your page's still; until you do, your still is"
			+ " your last capture's first moment.")));
		charTab.add(Box.createVerticalStrut(6));
		JPanel named = new JPanel(new BorderLayout(6, 0));
		JLabel nl = small("Name");
		named.add(nl, BorderLayout.WEST);
		name.setToolTipText(tip("a name for it on your page (blank: \"idle\" if you stand, \"motion\" if you do something)"));
		named.add(name, BorderLayout.CENTER);
		named.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
		charTab.add(named);
		charTab.add(Box.createVerticalStrut(6));
		capture.addActionListener(e -> hooks.capture(name.getText().trim()));
		charTab.add(wide(capture));
		// (11/18/2026, update 4, Cranky: "a 'capture still' capturing the frame i click it like runeprofile does": the still
		// was a capture's first moment, each capture's, so it followed whatever was recorded last)
		charTab.add(Box.createVerticalStrut(4));
		JButton stillButton = button("Capture a still", hooks::captureStill);
		stillButton.setToolTipText("<html><div style='width:220px'>You, as you are the moment you press it (mid-emote too),"
			+ " as your page's still. A capture doesn't change it after that.</div></html>");
		charTab.add(wide(stillButton));
		// (11/17/2026, Jace: the ground's switch here, by the capture it goes with, not in the plugin's settings)
		ground.setSelected(hooks.ground());
		ground.setToolTipText("<html><div style='width:220px'>When you capture your character, the ground round you then"
			+ " (about five tiles each way: its paint and its shape, no objects or people) goes with it, and your page draws"
			+ " you standing on it.</div></html>");
		ground.addActionListener(e ->
		{
			boolean on = ground.isSelected();
			if (on && javax.swing.JOptionPane.showConfirmDialog(this, "<html><div style='width:260px'>Each time you capture your"
				+ " character, the ground round you then (about five tiles each way) goes to the Outside relay, a server not"
				+ " controlled or verified by the RuneLite developers, and your Outside page shows it to anyone who opens"
				+ " it.</div></html>", "Ground under my model", javax.swing.JOptionPane.OK_CANCEL_OPTION,
				javax.swing.JOptionPane.WARNING_MESSAGE) != javax.swing.JOptionPane.OK_OPTION)
			{
				ground.setSelected(false);
				return;
			}
			hooks.setGround(on);
		});
		JPanel groundRow = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 2));
		groundRow.add(ground);
		groundRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
		charTab.add(groundRow);
		status.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		charTab.add(left(status));
		charTab.add(Box.createVerticalStrut(12));
		JPanel head = new JPanel(new BorderLayout());
		head.add(heading("On your page"), BorderLayout.WEST);
		JButton again = new JButton("Refresh");
		again.setToolTipText(tip("read the list again (nothing's sent)"));
		again.addActionListener(e -> hooks.refresh());
		head.add(again, BorderLayout.EAST);
		head.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		charTab.add(head);
		charTab.add(left(small("<html><div style='width:155px'>The one picked shows first to everyone who opens your page.</div></html>")));
		motions.setLayout(new GridLayout(0, 1, 0, 4));
		charTab.add(motions);
		charTab.add(Box.createVerticalStrut(12));
		charTab.add(wide(button("Take my model off my page", hooks::removeModel)));
		tabs.addTab(new MaterialTab("Model", tabs, charTab));

		// (11/21/2026, ghillie's claude/outstation.md, "Encounters on Outside: the night's design": a third tab, beside
		// Page and Model: recording at the top, then the recent ones, newest first)
		JPanel fightTab = tab();
		// (12/05/2026, Jace: "is this text really correct now that we are including glimpses?": it names them, and the
		// names taken out stays in sight)
		fightTab.add(left(note("Your boss and raid fights, and glimpses (a pet, a level, a log slot), recorded here. With Put"
			+ " each on my page, each goes up as it ends, other players' names taken out.",
			"Your fights at bosses and raids, recorded to this computer tick"
			+ " by tick, from the start to the kill, your death or your leaving; and glimpses, a moment outside a fight ("
			+ OutsideConfig.GLIMPSE_KINDS_LONG + ") as the plugin's Glimpses settings tick them. With Put each on my"
			+ " page, each goes to your page as it ends, with a moment of its scene; other players' names taken out first.")));
		fightTab.add(Box.createVerticalStrut(6));
		recordOn.setSelected(hooks.recordingOn());
		recordOn.setToolTipText("<html><div style='width:220px'>On, a recording starts by itself at a boss or a raid, and for a"
			+ " glimpse the Glimpses settings tick, never in the Wilderness or PvP. Also in the plugin's settings,"
			+ " Encounters.</div></html>");
		recordOn.addActionListener(e -> hooks.setRecordingOn(recordOn.isSelected()));
		JPanel onRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 2));
		onRow.add(recordOn);
		onRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
		fightTab.add(onRow);
		// (11/21/2026, round two: every encounter up by itself, Jace's ask; the Hub's warning in its tip)
		sendOn.setSelected(hooks.sendingOn());
		sendOn.setToolTipText("<html><div style='width:220px'>On, each encounter goes to your Outside page as it ends, with"
			+ " its scene moment: other players' names, their chat and your exact experience taken out first, then sent to the"
			+ " Outside relay, a server not controlled or verified by the RuneLite developers. Off, only when you press Put on"
			+ " my page. Also in the plugin's settings.</div></html>");
		sendOn.addActionListener(e -> hooks.setSendingOn(sendOn.isSelected()));
		JPanel sendRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 2));
		sendRow.add(sendOn);
		sendRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
		fightTab.add(sendRow);
		recordNow.addActionListener(e -> hooks.recordToggle());
		fightTab.add(wide(recordNow));
		recordLine.setForeground(LIME);
		recordLine.setVisible(false);
		fightTab.add(left(recordLine));
		// (12/05/2026, Jace in his in-game test of update 10: at the bottom, under every card, few would find it; it sits
		// here with the other sending settings, above the list, one button until it's opened)
		fightTab.add(Box.createVerticalStrut(4));
		discordOpen.setToolTipText("<html><div style='width:220px'>Your page's fights posted to your own Discord channel"
			+ " by the Outside relay, through a webhook you make in Discord. The same setting as Edit my page on your"
			+ " Outside page.</div></html>");
		discordOpen.addActionListener(e ->
		{
			boolean open = !discordBox.isVisible();
			discordBox.setVisible(open);
			if (open)
			{
				discordLine.setText("reading your page's setting…");
				hooks.discordOpened();
			}
			revalidate();
		});
		fightTab.add(wide(discordOpen));
		discordBox.setLayout(new BoxLayout(discordBox, BoxLayout.Y_AXIS));
		discordBox.setVisible(false);
		discordBox.add(left(note("Posts what's ticked below to your channel, if it's shown to anyone. Paste a webhook (Server Settings,"
			+ " Integrations, Webhooks): only the relay keeps it.",
			"The relay posts each fight's Outside link to your"
			+ " channel, for the ones ticked, if it's shown to anyone on your page. In Discord: Server Settings,"
			+ " Integrations, Webhooks, New Webhook, Copy Webhook URL, and paste it here. It's kept by the relay only,"
			+ " never in RuneLite's settings. Up to " + HOOKS_MOST + " webhooks, each with its own ticks: its address"
			+ " shows shortened, the eye shows it whole.")));
		// (update 11: which webhook the box is of, its address shortened, the eye showing it whole; a new one added from
		// the list's last line)
		discordPick.setToolTipText(tip("up to " + HOOKS_MOST + " webhooks, each with its own ticks below: pick one to change its"
			+ " ticks, or \"a new webhook\" to add one"));
		discordPick.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
		discordPick.setVisible(false);
		discordPick.addActionListener(e ->
		{
			if (!hookQuiet && discordPick.getSelectedIndex() >= 0)
			{
				hookOn = discordPick.getSelectedIndex();
				hookShowing = false;
				showHook();
			}
		});
		discordBox.add(discordPick);
		JPanel addressRow = new JPanel(new BorderLayout(4, 0));
		addressRow.add(discordAddress, BorderLayout.CENTER);
		// (a field no one types in: the whole address can be selected and copied once the eye shows it)
		discordAddress.setEditable(false);
		discordAddress.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 2, 0, 2));
		discordAddress.setFont(FontManager.getRunescapeSmallFont());
		discordAddress.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		discordAddress.setOpaque(false);
		discordEye.setMargin(new java.awt.Insets(0, 4, 0, 4));
		discordEye.setToolTipText(tip("show the whole address, or shorten it again"));
		discordEye.addActionListener(e ->
		{
			if (hookList == null || hookOn >= hookList.size())
			{
				return;
			}
			if (hookShowing || hookList.get(hookOn).url != null)
			{
				hookShowing = !hookShowing;
				showHook();
				return;
			}
			hookShowing = true;
			discordLine.setText("reading the address…");
			hooks.discordReveal(hookOn);
		});
		addressRow.add(discordEye, BorderLayout.EAST);
		addressRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
		addressRow.setVisible(false);
		discordAddress.putClientProperty("row", addressRow);
		discordBox.add(addressRow);
		discordHook.setToolTipText(tip("a Discord webhook: https://discord.com/api/webhooks/…"));
		discordHook.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
		discordBox.add(discordHook);
		for (javax.swing.JCheckBox c : new javax.swing.JCheckBox[]{discordBest, discordSlots, discordKept, discordAll, discordGlimpses})
		{
			c.setEnabled(false);
			// (a tick saves at once, the webhook left as it is)
			c.addActionListener(e -> saveDiscord(false));
			discordBox.add(left(c));
		}
		discordBest.setToolTipText(tip("a fight with a new personal best, as the game said it"));
		discordSlots.setToolTipText(tip("a fight that added to your collection log"));
		discordKept.setToolTipText(tip("a fight you keep for good on your page"));
		discordAll.setToolTipText(tip("every fight that goes up, shown to anyone"));
		discordGlimpses.setToolTipText(tip("each glimpse that goes up (" + OutsideConfig.GLIMPSE_KINDS + "), shown to anyone,"
			+ " and an encounter marked with one (a purple, a kill count)"));
		// (Save a row of its own, then Send a test and Remove side by side: three in a row were cut to "Send..." and
		// "Remo..." in the tab's width; 12/05/2026, the local world's test of update 10)
		JPanel saveRow = new JPanel(new GridLayout(1, 1));
		saveRow.add(button("Save", () -> saveDiscord(true)));
		saveRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
		discordBox.add(saveRow);
		discordBox.add(Box.createVerticalStrut(4));
		JPanel discordRow = new JPanel(new GridLayout(1, 2, 4, 0));
		for (JButton b : new JButton[]{discordTest, discordForget})
		{
			b.setMargin(new java.awt.Insets(2, 2, 2, 2));
		}
		discordTest.setEnabled(false);
		discordTest.addActionListener(e ->
		{
			discordLine.setText("sending a test…");
			if (hookList != null)
			{
				hooks.discordTest(hookOn);
				return;
			}
			hooks.discordTest();
		});
		discordRow.add(discordTest);
		discordForget.setEnabled(false);
		discordForget.setToolTipText(tip("stop posting: the webhook taken off your page"));
		discordForget.addActionListener(e ->
		{
			discordLine.setText("taking it off…");
			if (hookList != null)
			{
				List<Hook> list = sendBack();
				if (hookOn < list.size())
				{
					list.remove(hookOn);
				}
				hookOn = Math.max(0, Math.min(hookOn, list.size() - 1));
				hooks.discordHooks(list, -1);
				return;
			}
			hooks.discordSave("", discordAll.isSelected(), discordBest.isSelected(), discordSlots.isSelected(), discordKept.isSelected(), discordGlimpses.isSelected());
		});
		discordRow.add(discordForget);
		discordRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
		discordBox.add(discordRow);
		discordLine.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		discordBox.add(left(discordLine));
		fightTab.add(discordBox);
		fightTab.add(Box.createVerticalStrut(12));
		JPanel fightHead = new JPanel(new BorderLayout());
		// (12/06/2026, Jace: "it's kind of weird to see the section be called your encounters, and then upon switching the
		// subsection to glimpses...": one word for both kinds, whichever view is picked)
		fightHead.add(heading("Your recordings"), BorderLayout.WEST);
		JButton fightAgain = new JButton("Refresh");
		fightAgain.setToolTipText(tip("read the list again, and what's on your page"));
		fightAgain.addActionListener(e -> hooks.encountersShown());
		fightHead.add(fightAgain, BorderLayout.EAST);
		fightHead.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		fightTab.add(fightHead);
		fightView.setToolTipText("<html><div style='width:220px'>Recent: the newest " + EncounterShelf.LISTED + " here, a trip's kills one. Kept for good: those you keep."
			+ " Best times: each boss's quickest on your page, kept until you beat it."
			+ " Collection log: the fights that added to your collection log, kept for good by themselves."
			+ "</div></html>");
		fightView.addActionListener(e ->
		{
			if (!fightViewQuiet && fightView.getSelectedIndex() >= 0)
			{
				fightViewOn = fightViews().get(fightView.getSelectedIndex());
				showFights();
			}
		});
		JPanel viewRow = new JPanel(new GridLayout(1, 1));
		viewRow.add(fightView);
		viewRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		viewRow.setBorder(BorderFactory.createEmptyBorder(2, 0, 4, 0));
		fightTab.add(viewRow);
		fightsOff.setForeground(new Color(0xff, 0x69, 0xb4));
		fightsOff.setVisible(false);
		fightTab.add(left(fightsOff));
		keptLine.setVisible(false);
		fightTab.add(left(keptLine));
		fightStatus.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		fightStatus.setVisible(false);
		fightTab.add(left(fightStatus));
		fightList.setLayout(new BoxLayout(fightList, BoxLayout.Y_AXIS));
		fightList.add(left(small("(not read yet)")));
		fightTab.add(fightList);
		fightTab.add(Box.createVerticalStrut(8));
		fightTab.add(wide(button("Copy the folder's place", hooks::copyEncountersFolder)));
		MaterialTab fightsTab = new MaterialTab("Recordings", tabs, fightTab);
		fightsTab.setOnSelectEvent(() ->
		{
			hooks.encountersShown();
			return true;
		});
		tabs.addTab(fightsTab);

		// more: Dink, who sees it, the page's chat, and taking the page down (last, as it can't be undone)

		// (11/21/2026: each tab as wide as its name needs and the rest shared out by that, where they were thirds:
		// "Encounters" is wider than a third, less a tab's own sides)
		java.awt.GridBagLayout bag = new java.awt.GridBagLayout();
		tabs.setLayout(bag);
		for (java.awt.Component c : tabs.getComponents())
		{
			java.awt.GridBagConstraints g = new java.awt.GridBagConstraints();
			g.fill = java.awt.GridBagConstraints.HORIZONTAL;
			g.weightx = c.getPreferredSize().width;
			g.insets = new java.awt.Insets(0, 2, 0, 2);
			bag.setConstraints(c, g);
		}
		tabs.select(first);
		page.add(tabs);
		page.add(Box.createVerticalStrut(8));
		page.add(display);
		access(null);

		page.setVisible(false);
		col.add(page);

		add(col, BorderLayout.NORTH);
		showMotions(null, "");
	}

	/** A line of the box at the top: what, on the left; its value, on the right. */
	private static JPanel fact(String what, JLabel value)
	{
		JPanel r = new JPanel(new BorderLayout());
		r.setOpaque(false);
		JLabel k = small(what);
		k.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		r.add(k, BorderLayout.WEST);
		value.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		r.add(value, BorderLayout.EAST);
		return r;
	}

	/** A tab's own column. */
	private static JPanel tab()
	{
		JPanel t = new JPanel();
		t.setLayout(new BoxLayout(t, BoxLayout.Y_AXIS));
		return t;
	}

	/** "Last updated" in the box. */
	private void showSnap()
	{
		infoUpdated.setText(snapAt <= 0 ? "not this session" : snapWords(snapAt).replaceFirst("^updated ", ""));
		showClog();   // (its "just now" kept true as the clock runs)
	}

	/** Whose page it is (their channel), or that there's no key yet. */
	public void who(String channel)
	{
		SwingUtilities.invokeLater(() ->
		{
			boolean changed = !who.getText().equals(channel == null ? "no page yet" : "Outside.wiki/" + channel);
			who.setText(channel == null ? "no page yet" : "Outside.wiki/" + channel);
			start.setVisible(channel == null);
			page.setVisible(channel != null);
			if (changed)
			{
				// (another page, or none: what the last one said goes)
				status.setText(" ");
				claimStatus.setText(" ");
				motions.removeAll();
				motions.add(small("(not read yet)"));
			}
			revalidate();
		});
	}

	/** Who sees the page: true friends only, false anyone, null not read yet. */
	public void access(Boolean friendsOnly)
	{
		SwingUtilities.invokeLater(() ->
		{
			friends = Boolean.TRUE.equals(friendsOnly);
			access.setText("<html><div style='width:155px'>" + (friendsOnly == null ? "Anyone with the link, unless you've made it friends only."
				: friends ? "Friends only: only those you give the friends' link to. It's off the globe and its field reports."
				: "Anyone with the link, and you show on Outside.wiki's globe and its field reports while you play.") + "</div></html>");
			accessButton.setText(friends ? "Open it to anyone" : "Make it friends only");
			infoAccess.setText(friendsOnly == null ? "…" : friends ? "friends only" : "anyone");
			friendsLink.setVisible(friends);
			revalidate();
		});
	}

	/** A line under "Who sees it". */
	public void accessStatus(String words)
	{
		SwingUtilities.invokeLater(() -> accessStatus.setText(words == null ? " " : "<html><div style='width:155px'>" + esc(words) + "</div></html>"));
	}

	/** How many visitors' notes the register has that haven't been read here (0: the line hidden). */
	public void notes(int n)
	{
		SwingUtilities.invokeLater(() ->
		{
			notesLine.setText(n == 1 ? "1 new note" : n + " new notes");
			notesLine.setVisible(n > 0);
			revalidate();
		});
	}

	/** The collection log's line under Update my page (null: hidden), with how long ago `at` was (0: none). */
	public void clogLine(String words, long at)
	{
		SwingUtilities.invokeLater(() ->
		{
			clogWords = words;
			clogAt = at;
			showClog();
		});
	}

	private void showClog()
	{
		String w = clogWords == null ? null : clogAt > 0 ? clogWords + ", " + snapWords(clogAt).replaceFirst("^updated ", "") : clogWords;
		clogLine.setText(w == null ? " " : "<html><div style='width:155px'>" + esc(w) + "</div></html>");
		clogLine.setVisible(w != null);
		revalidate();
	}

	/** A line under "Edit my page" (none: hidden). */
	public void editStatus(String words)
	{
		SwingUtilities.invokeLater(() ->
		{
			editStatus.setText(words == null ? " " : "<html><div style='width:155px'>" + esc(words) + "</div></html>");
			editStatus.setVisible(words != null);
			revalidate();
		});
	}

	/** A line under the register's Edit my page. */
	public void tendStatus(String words)
	{
		SwingUtilities.invokeLater(() -> tendStatus.setText(words == null ? " " : "<html><div style='width:155px'>" + esc(words) + "</div></html>"));
	}

	/** A line under "Copy my station key". */
	public void keyStatus(String words)
	{
		SwingUtilities.invokeLater(() -> keyStatus.setText(words == null ? " " : "<html><div style='width:155px'>" + esc(words) + "</div></html>"));
	}

	/** When the key in the settings is another character's (its page), and who's logged in: said under the button. */
	public void otherKey(String theirs, String me)
	{
		SwingUtilities.invokeLater(() ->
		{
			otherLine.setText(theirs == null ? " " : "<html><div style='width:155px'>The station key in the plugin's settings is Outside.wiki/" + esc(theirs)
				+ "'s, so nothing of " + esc(me) + "'s goes there. Make " + esc(me) + " a page of its own here.</div></html>");
			otherLine.setVisible(theirs != null);
			revalidate();
		});
	}

	/** Whether the page is proven theirs (11/15/2026): "unproven" says how it's proven; anything else, nothing. */
	public void proof(String proof, String why)
	{
		SwingUtilities.invokeLater(() ->
		{
			boolean un = "unproven".equals(proof) || "challenging".equals(proof);
			// (11/17/2026: the steps as they have to go, "stop" among them, and "ready" from the relay's own answer to the update)
			String steps = " Gain some experience, stop, press Update my page, then log out once this says ready.";
			proofLine.setText("challenging".equals(proof)
				? "<html><div style='width:155px'>Someone claimed this name first and hasn't proven it." + steps
				+ " When the official hiscores show it, the page is yours, and their key stops working." + whyLine(why) + "</div></html>"
				: un ? "<html><div style='width:155px'>Your page is marked unproven." + steps
				+ " Within a few minutes the official hiscores show it, and your page is proven yours." + whyLine(why) + "</div></html>" : " ");
			proofLine.setVisible(un);
			infoProof.setText(proof == null ? "…" : un ? proof : "proven");
			infoProof.setForeground(un ? new Color(0xff, 0x69, 0xb4) : proof == null ? ColorScheme.LIGHT_GRAY_COLOR : LIME);
			revalidate();
		});
	}

	/** The plugin's off: the clock stops. */
	public void stop()
	{
		snapClock.stop();
		updateClock.stop();
	}

	/** When the page was last updated from here (ms; 0: not this session). */
	public void snapped(long at)
	{
		SwingUtilities.invokeLater(() ->
		{
			snapAt = at;
			showSnap();
			if (at > 0)
			{
				snapStatus.setText(" ");
				snapStatus.setVisible(false);
			}
		});
	}

	/** A line under "Copy my address for Dink". */
	public void dinkStatus(String words)
	{
		SwingUtilities.invokeLater(() -> dinkStatus.setText(words == null ? " " : "<html><div style='width:155px'>" + esc(words) + "</div></html>"));
	}

	/** "Show what's sent": the snapshot as it would go now, its every field, in a window of its own (nothing's sent). */
	public void showSent(String to, String text, boolean sending)
	{
		SwingUtilities.invokeLater(() ->
		{
			javax.swing.JTextArea area = new javax.swing.JTextArea(text);
			area.setEditable(false);
			area.setCaretPosition(0);
			area.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, 12));
			javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(area);
			scroll.setPreferredSize(new Dimension(460, 420));
			JPanel box = new JPanel(new BorderLayout(0, 8));
			box.add(new JLabel("<html><div style='width:420px'>What \"Update my page\" sends now, to " + esc(to) + ", and nothing else"
				+ " (your connection shows your IP address, as any does). " + (sending ? "" : "Sending is off in the plugin's settings: nothing goes till it's on. ")
				+ "Nothing's sent by opening this.</div></html>"), BorderLayout.NORTH);
			box.add(scroll, BorderLayout.CENTER);
			javax.swing.JOptionPane.showMessageDialog(this, box, "What's sent", javax.swing.JOptionPane.PLAIN_MESSAGE);
		});
	}

	/** A press too soon: the update goes by itself at `until` (ms), the button counting down till then; 0, none waiting. */
	public void updateWait(long until)
	{
		updateWaits = until;
		SwingUtilities.invokeLater(() ->
		{
			updateCount();
			if (until > 0)
			{
				updateClock.start();
			}
		});
	}

	/** The button's words: "Update my page", or while a press waits, how long till it goes. */
	private void updateCount()
	{
		long left = updateWaits - System.currentTimeMillis();
		if (updateButton == null)
		{
			return;
		}
		if (updateWaits <= 0 || left <= 0)
		{
			updateClock.stop();
			updateButton.setText("Update my page");
			return;
		}
		updateButton.setText("Updating in " + (left + 999) / 1000 + " s");
	}

	/** A line under "Update my page" (what the last press did). */
	public void snapStatus(String words)
	{
		SwingUtilities.invokeLater(() ->
		{
			snapStatus.setText(words == null ? " " : "<html><div style='width:155px'>" + esc(words) + "</div></html>");
			snapStatus.setVisible(words != null && !words.trim().isEmpty());   // (no gap under the button when there's nothing to say)
			revalidate();
		});
	}

	/** "updated 14 minutes ago", or nothing before the first this session. */
	static String snapWords(long at)
	{
		if (at <= 0)
		{
			return " ";
		}
		long m = Math.max(0, (System.currentTimeMillis() - at) / 60_000);
		return m < 1 ? "updated just now" : m == 1 ? "updated a minute ago" : m < 60 ? "updated " + m + " minutes ago"
			: m < 120 ? "updated an hour ago" : "updated " + (m / 60) + " hours ago";
	}

	/** While a claim's asked, the button waits; then a line under it (null: none). */
	public void claiming(boolean on, String words)
	{
		SwingUtilities.invokeLater(() ->
		{
			claim.setEnabled(!on);
			claim.setText(on ? "Making your page…" : "Make my Outside page");
			claimStatus.setText(words == null ? " " : "<html><div style='width:155px'>" + esc(words) + "</div></html>");
		});
	}

	private final JButton goalAdd = new JButton("Add a goal item");
	private final JPanel goalList = new JPanel();
	/** the goals' rows as listed, with their items, for a row dragged by its handle (11/22/2026) */
	private final List<JPanel> goalRowsNow = new java.util.ArrayList<>();
	private final List<Integer> goalIdsNow = new java.util.ArrayList<>();

	/** A goal as the side tab lists it: the item, its name, whether it's got, and whether it's the one shown. */
	public static final class GoalRow
	{
		final int id;
		final String name;
		final boolean got, shown;

		public GoalRow(int id, String name, boolean got, boolean shown)
		{
			this.id = id;
			this.name = name;
			this.got = got;
			this.shown = shown;
		}
	}

	/** The goals under their button, in the order they were added: each picked to be shown, or taken off with its ✕
	 *  (none: the list hidden); over them, "No 3D model", picked when none's shown as one. Full, the button waits. */
	public void goals(List<GoalRow> rows, int most, boolean model)
	{
		SwingUtilities.invokeLater(() ->
		{
			goalList.removeAll();
			goalRowsNow.clear();
			goalIdsNow.clear();
			ButtonGroup group = new ButtonGroup();
			if (!rows.isEmpty())
			{
				// (11/19/2026, Jace: "add the option to NOT show a 3D model on your page for your goal/goals list")
				JPanel r = new JPanel(new BorderLayout(4, 0));
				r.setBackground(ColorScheme.DARKER_GRAY_COLOR);
				r.setBorder(BorderFactory.createEmptyBorder(3, 4, 3, 4));
				JRadioButton none = new JRadioButton("No 3D model", !model);
				none.setToolTipText(tip("Your page lists every goal with its picture, none turning as a 3D model"));
				none.setOpaque(false);
				none.setFont(FontManager.getRunescapeSmallFont());
				group.add(none);
				none.addActionListener(e -> hooks.noGoalModel());
				r.add(none, BorderLayout.CENTER);
				r.setMaximumSize(new Dimension(Integer.MAX_VALUE, r.getPreferredSize().height));
				goalList.add(r);
				goalList.add(Box.createVerticalStrut(2));
			}
			for (GoalRow g : rows)
			{
				JPanel row = goalRow(g, group, rows.size() > 1);
				goalRowsNow.add(row);
				goalIdsNow.add(g.id);
				goalList.add(row);
				goalList.add(Box.createVerticalStrut(2));
			}
			goalList.setVisible(!rows.isEmpty());
			boolean full = rows.size() >= most;
			goalAdd.setEnabled(!full);
			goalAdd.setToolTipText(tip(full ? most + " goals is the most: take one off first" : "The game's item search: the item you pick is added to your goals"));
			goalList.revalidate();
			goalList.repaint();
		});
	}

	private JPanel goalRow(GoalRow g, ButtonGroup group, boolean choice)
	{
		JPanel r = new JPanel(new BorderLayout(4, 0));
		r.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		r.setBorder(BorderFactory.createEmptyBorder(3, 4, 3, 4));
		JRadioButton pick = new JRadioButton("<html><div style='width:110px'>" + esc(g.name + (g.got ? " (got)" : "")) + "</div></html>", g.shown);
		pick.setToolTipText(tip(choice ? (g.shown ? "Shown as its 3D model on your page" : "Show this one as its 3D model on your page, the others listed under it")
			: "Shown as its 3D model on your page"));
		pick.setOpaque(false);
		pick.setFont(FontManager.getRunescapeSmallFont());
		group.add(pick);
		pick.addActionListener(e -> hooks.showGoal(g.id));
		r.add(pick, BorderLayout.CENTER);
		// (its handle: dragged up or down the list, the others making room, a lime line where it'll go; 11/22/2026, Jace:
		// "making each of the goal lines draggable in the plugin sidetab")
		if (choice)
		{
			JLabel grip = new JLabel();
			grip.setFont(new java.awt.Font(java.awt.Font.DIALOG, java.awt.Font.PLAIN, 12));
			grip.setText(grip.getFont().canDisplay('\u2807') ? "\u2807" : "=");
			grip.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			grip.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.MOVE_CURSOR));
			grip.setToolTipText(tip("Drag to move " + g.name + " up or down your goals: your page lists them in this order"));
			java.awt.event.MouseAdapter drag = new java.awt.event.MouseAdapter()
			{
				private int to = -1;

				@Override
				public void mouseDragged(java.awt.event.MouseEvent e)
				{
					int y = SwingUtilities.convertPoint(grip, e.getPoint(), goalList).y;
					to = goalDropAt(r, y);
					goalDropShow(r, to);
				}

				@Override
				public void mouseReleased(java.awt.event.MouseEvent e)
				{
					goalDropShow(null, -1);
					if (to >= 0)
					{
						hooks.moveGoal(g.id, to);
					}
					to = -1;
				}
			};
			grip.addMouseListener(drag);
			grip.addMouseMotionListener(drag);
			r.add(grip, BorderLayout.WEST);
		}
		JButton x = new JButton();
		// (the game's own font has no ✕: a system font's, or × or x where that has none either)
		x.setFont(new java.awt.Font(java.awt.Font.DIALOG, java.awt.Font.PLAIN, 12));
		x.setText(x.getFont().canDisplay('\u2715') ? "\u2715" : x.getFont().canDisplay('\u00d7') ? "\u00d7" : "x");
		x.setMargin(new java.awt.Insets(0, 6, 0, 6));
		x.setToolTipText(tip("Take " + g.name + " off your goals"));
		x.addActionListener(ev -> hooks.forgetGoal(g.id));
		r.add(x, BorderLayout.EAST);
		r.setMaximumSize(new Dimension(Integer.MAX_VALUE, r.getPreferredSize().height));
		return r;
	}

	/** Where a dragged row would go, counted without it: the rows whose middles are above the pointer. */
	private int goalDropAt(JPanel dragged, int y)
	{
		int n = 0;
		for (JPanel row : goalRowsNow)
		{
			if (row != dragged && row.getY() + row.getHeight() / 2 < y)
			{
				n++;
			}
		}
		return n;
	}

	/** The dragged row lit, and a lime line where it'll go (none: put back as it was). */
	private void goalDropShow(JPanel dragged, int to)
	{
		int seen = 0;
		boolean lineDrawn = false;
		for (JPanel row : goalRowsNow)
		{
			boolean line = false;
			if (dragged != null && row != dragged)
			{
				line = seen == to;
				seen++;
			}
			if (line)
			{
				lineDrawn = true;
			}
			row.setBackground(row == dragged ? ColorScheme.DARK_GRAY_HOVER_COLOR : ColorScheme.DARKER_GRAY_COLOR);
			row.setBorder(line ? BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(2, 0, 0, 0, LIME), BorderFactory.createEmptyBorder(1, 4, 3, 4))
				: BorderFactory.createEmptyBorder(3, 4, 3, 4));
		}
		// (to the end: the line under the last)
		if (dragged != null && !lineDrawn && !goalRowsNow.isEmpty())
		{
			JPanel last = goalRowsNow.get(goalRowsNow.size() - 1);
			if (last == dragged && goalRowsNow.size() > 1)
			{
				last = goalRowsNow.get(goalRowsNow.size() - 2);
			}
			if (last != dragged)
			{
				last.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, LIME), BorderFactory.createEmptyBorder(3, 4, 1, 4)));
			}
		}
		goalList.repaint();
	}

	/** The recording running (its words: what, how long, how big), or none: the button says Stop or Record now. */
	public void encounterRecording(String words, boolean running)
	{
		SwingUtilities.invokeLater(() ->
		{
			recordNow.setText(running ? "Stop" : "Record now");
			if (running && !wasRecording)
			{
				// (a recording begun: what the last press said is past; not with each of its updates, 11/21/2026, or a
				// keep's refusal went before it could be read)
				fightStatus.setText(" ");
				fightStatus.setVisible(false);
			}
			wasRecording = running;
			recordLine.setText(words == null ? " " : "<html><div style='width:155px'>recording: " + esc(words) + "</div></html>");
			recordLine.setVisible(running && words != null);
			revalidate();
		});
	}

	/** "Record my encounters" switched in the settings: the box follows. */
	public void recordingOn(boolean on)
	{
		SwingUtilities.invokeLater(() -> recordOn.setSelected(on));
	}

	/** "Put each encounter on my page" switched in the settings: the box follows. */
	public void sendingOn(boolean on)
	{
		SwingUtilities.invokeLater(() -> sendOn.setSelected(on));
	}

	/** Whether the page takes encounters (the relay's answer: false its fights are off, null not read yet), and whether
	 *  a new one starts shown to anyone there. */
	public void fightsState(Boolean on, boolean shownFirst, int kept, int keptMost)
	{
		SwingUtilities.invokeLater(() ->
		{
			fightsOn = on;
			fightsShownFirst = shownFirst;
			fightsKept = kept;
			fightsKeptMost = keptMost;
			keptLine.setText("kept for good: " + kept + " of " + keptMost);
			keptLine.setToolTipText(tip("Encounters you keep for good stay on your page past their days, " + keptMost + " at most."
				+ " Best times (until beaten) and collection log fights are kept by themselves and don't count."));
			keptLine.setForeground(kept >= keptMost ? new Color(0xff, 0x69, 0xb4) : ColorScheme.LIGHT_GRAY_COLOR);
			keptLine.setVisible(Boolean.TRUE.equals(on));
			fightsOff.setText(Boolean.FALSE.equals(on) ? "<html><div style='width:155px'>Outside.wiki isn't taking encounters on"
				+ " pages yet. Yours are kept on this computer meanwhile.</div></html>" : " ");
			fightsOff.setVisible(Boolean.FALSE.equals(on));
			showFights();
		});
	}

	/** A line over the list: what the last press did (null: none). */
	public void encounterStatus(String words)
	{
		SwingUtilities.invokeLater(() ->
		{
			fightStatus.setText(words == null ? " " : "<html><div style='width:155px'>" + esc(words) + "</div></html>");
			fightStatus.setVisible(words != null);
			revalidate();
		});
	}

	/** (update 11) the page's links as the relay has them: its main ({@code main}, an alt's) or its alts; or, with both
	 *  null, only {@code words}. {@code code}: a code just given, and its minutes. */
	public void links(LinkRow main, List<LinkRow> alts, int most, String code, String words)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (main != null || alts != null)
			{
				linksList.removeAll();
				if (main != null)
				{
					JPanel row = new JPanel(new BorderLayout(4, 0));
					row.setOpaque(false);
					JLabel l = small("<html><div style='width:120px'>an alt of " + esc(main.name) + (main.shown ? "" : " (private)") + "</div></html>");
					l.setToolTipText(tip(main.shown ? "both pages show the link: your main chooses" : "only you see the link: your main chooses whether the pages show it"));
					row.add(l, BorderLayout.CENTER);
					row.add(unlinkButton(main.channel, "unlink from " + main.name + ": both pages forget it at once"), BorderLayout.EAST);
					row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
					linksList.add(row);
				}
				for (LinkRow a : alts != null ? alts : java.util.Collections.<LinkRow>emptyList())
				{
					JPanel row = new JPanel(new BorderLayout(4, 0));
					row.setOpaque(false);
					javax.swing.JCheckBox shown = new javax.swing.JCheckBox(a.name, a.shown);
					shown.setToolTipText(tip("ticked: your page lists " + a.name + ", and theirs links back; unticked: only you see it"));
					shown.addActionListener(e ->
					{
						linksLine.setText("saving…");
						hooks.linkShown(a.channel, shown.isSelected());
					});
					row.add(shown, BorderLayout.CENTER);
					row.add(unlinkButton(a.channel, "unlink " + a.name + ": both pages forget it at once"), BorderLayout.EAST);
					row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
					linksList.add(row);
				}
				boolean alt = main != null, full = alts != null && alts.size() >= most;
				// (its row with it: an alt has no Add a character, and no gap where it was)
				linkAdd.getParent().setVisible(!alt);
				linkAdd.setEnabled(!full);
				// (a main can't be an alt: the box to claim a code only while there's nothing linked)
				linkClaimRow.setVisible(!alt && (alts == null || alts.isEmpty()));
			}
			if (code != null)
			{
				linkCodeLine.setText("<html><div style='width:155px'>" + esc(code) + "</div></html>");
				linkCodeLine.setVisible(true);
			}
			else if (main != null || alts != null)
			{
				linkCodeLine.setVisible(false);
			}
			String line = words != null ? words : main != null ? "linked to your main"
				: alts != null && !alts.isEmpty() ? alts.size() + " of " + most + " alts: ticked ones show on the pages" : "no characters linked";
			linksLine.setText("<html><div style='width:155px'>" + esc(line) + "</div></html>");
			revalidate();
			repaint();
		});
	}

	private JButton unlinkButton(String other, String why)
	{
		JButton x = button("x", () ->
		{
			linksLine.setText("unlinking…");
			hooks.unlink(other);
		});
		// (the game's own font has no ✕: a system font's, as the goals' list does)
		x.setFont(new java.awt.Font(java.awt.Font.DIALOG, java.awt.Font.PLAIN, 12));
		x.setText(x.getFont().canDisplay('\u2715') ? "\u2715" : x.getFont().canDisplay('\u00d7') ? "\u00d7" : "x");
		x.setMargin(new java.awt.Insets(0, 6, 0, 6));
		x.setToolTipText(tip(why));
		return x;
	}

	/** "Save", or a tick: the webhook only when one's pasted and Save pressed, cleared from the box at once. */
	private void saveDiscord(boolean withHook)
	{
		String hook = withHook ? new String(discordHook.getPassword()).trim() : null;
		discordHook.setText("");
		if (hookList != null)
		{
			saveHooks(hook);
			return;
		}
		if (withHook && hook.isEmpty())
		{
			hook = null;
			if (!discordSet)
			{
				discordLine.setText("<html><div style='width:155px'>paste a Discord webhook first</div></html>");
				return;
			}
		}
		discordLine.setText("saving…");
		hooks.discordSave(hook, discordAll.isSelected(), discordBest.isSelected(), discordSlots.isSelected(), discordKept.isSelected(), discordGlimpses.isSelected());
	}

	/** The page's Discord setting as the relay has it: whether a webhook's set, the four ticks, why it stopped (Discord
	 *  deleted the webhook) and how many fights went; or, with {@code set} null, only {@code words} (it couldn't be read). */
	public void discordState(Boolean set, boolean all, boolean best, boolean slots, boolean kept, boolean glimpses, String broken, int posted, String words)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (set != null)
			{
				discordSet = set;
				discordAll.setSelected(all);
				discordBest.setSelected(best);
				discordSlots.setSelected(slots);
				discordKept.setSelected(kept);
				discordGlimpses.setSelected(glimpses);
				for (javax.swing.JCheckBox c : new javax.swing.JCheckBox[]{discordBest, discordSlots, discordKept, discordAll, discordGlimpses})
				{
					c.setEnabled(true);
				}
				discordTest.setEnabled(set);
				discordForget.setEnabled(set);
			}
			String line = words != null ? words
				: broken != null ? "stopped: " + broken + ". Paste a new webhook to start again."
				// (12/05/2026, Jace: "is 'posting to your webhook' meant to stay there permanently?": it read as still at work)
				: Boolean.TRUE.equals(set) ? "webhook set \u2713" + (posted > 0 ? " \u00b7 " + posted + " posted so far" : "")
				: "no webhook set: nothing's posted";
			discordLine.setText("<html><div style='width:155px'>" + esc(line) + "</div></html>");
			revalidate();
		});
	}

	/** (update 11) the webhooks as the relay has them (each shortened; the one asked for whole), and how many fights went;
	 *  {@code words} the line under them, or null for what the webhook picked says. */
	public void discordHooks(List<Hook> list, int posted, String words)
	{
		SwingUtilities.invokeLater(() ->
		{
			hookList = list;
			hookOn = Math.max(0, Math.min(hookOn, list.size()));
			hookShowing &= hookOn < list.size() && list.get(hookOn).url != null;
			discordSet = !list.isEmpty();
			hookQuiet = true;
			discordPick.removeAllItems();
			for (int i = 0; i < list.size(); i++)
			{
				discordPick.addItem("Webhook " + (i + 1) + (list.get(i).broken != null ? " (stopped)" : ""));
			}
			if (list.size() < HOOKS_MOST)
			{
				discordPick.addItem(list.isEmpty() ? "A webhook" : "A new webhook");
			}
			discordPick.setSelectedIndex(Math.min(hookOn, discordPick.getItemCount() - 1));
			hookQuiet = false;
			// (no webhook yet: the list stays out of the way, as update 10's box looked)
			discordPick.setVisible(!list.isEmpty());
			for (javax.swing.JCheckBox c : new javax.swing.JCheckBox[]{discordBest, discordSlots, discordKept, discordAll, discordGlimpses})
			{
				c.setEnabled(true);
			}
			showHook();
			if (words != null)
			{
				discordLine.setText("<html><div style='width:155px'>" + esc(words) + "</div></html>");
			}
			else if (hookOn < list.size())
			{
				Hook h = list.get(hookOn);
				discordLine.setText("<html><div style='width:155px'>" + esc(h.broken != null ? "stopped: " + h.broken + ". Paste a new webhook to start again."
					: "webhook set \u2713" + (posted > 0 ? " \u00b7 " + posted + " posted so far" : "")) + "</div></html>");
			}
			else
			{
				discordLine.setText("<html><div style='width:155px'>" + esc(list.isEmpty() ? "no webhook set: nothing's posted"
					: "paste another webhook, tick what goes to it and Save") + "</div></html>");
			}
			revalidate();
		});
	}

	/** The webhook picked: its address (shortened, or whole with the eye), its ticks, and what its buttons do. */
	private void showHook()
	{
		boolean set = hookOn < hookList.size();
		Hook h = set ? hookList.get(hookOn) : new Hook();
		((java.awt.Component) discordAddress.getClientProperty("row")).setVisible(set);
		discordAddress.setText(set ? hookShowing && h.url != null ? h.url : h.shortUrl : "");
		discordAddress.setCaretPosition(0);
		discordAddress.setToolTipText(set ? tip("the webhook's address: the eye shows it whole") : null);
		discordEye.setIcon(eye(hookShowing));
		discordAll.setSelected(h.all);
		discordBest.setSelected(h.best);
		discordSlots.setSelected(h.slots);
		discordKept.setSelected(h.kept);
		discordGlimpses.setSelected(h.glimpses);
		discordTest.setEnabled(set);
		discordForget.setEnabled(set);
		// (the paste box only for a new webhook: beside a saved one's address it read as a second address, eye and all,
		// in the local world's test, 12/05/2026. A saved one's address is changed by removing it and adding the new one)
		discordHook.setVisible(!set);
		discordHook.setText("");
		revalidate();
	}

	/** The eye button's picture, drawn (no font in RuneLite has one): open, or struck through once the address shows. */
	private static javax.swing.Icon eye(boolean struck)
	{
		java.awt.image.BufferedImage im = new java.awt.image.BufferedImage(16, 12, java.awt.image.BufferedImage.TYPE_INT_ARGB);
		java.awt.Graphics2D g = im.createGraphics();
		g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(ColorScheme.LIGHT_GRAY_COLOR);
		g.setStroke(new java.awt.BasicStroke(1.3f));
		java.awt.geom.Path2D lid = new java.awt.geom.Path2D.Double();
		lid.moveTo(1, 6);
		lid.quadTo(8, -2, 15, 6);
		lid.quadTo(8, 14, 1, 6);
		g.draw(lid);
		g.fillOval(5, 3, 6, 6);
		if (struck)
		{
			g.drawLine(2, 11, 14, 1);
		}
		g.dispose();
		return new javax.swing.ImageIcon(im);
	}

	/** The list as it stands, each webhook kept by its place, for sending back changed. */
	private List<Hook> sendBack()
	{
		List<Hook> list = new java.util.ArrayList<>();
		for (int i = 0; i < hookList.size(); i++)
		{
			Hook was = hookList.get(i), h = new Hook();
			h.keep = i;
			h.all = was.all;
			h.best = was.best;
			h.slots = was.slots;
			h.kept = was.kept;
			h.glimpses = was.glimpses;
			list.add(h);
		}
		return list;
	}

	/** "Save", or a tick: the webhook picked changed (a new address when one's pasted), or the new one added. */
	private void saveHooks(String pasted)
	{
		boolean adding = hookOn >= hookList.size();
		if (adding && (pasted == null || pasted.isEmpty()))
		{
			// (a tick on "a new webhook" waits for its address and Save)
			if (pasted != null)
			{
				discordLine.setText("<html><div style='width:155px'>paste a Discord webhook first</div></html>");
			}
			return;
		}
		List<Hook> list = sendBack();
		Hook h;
		if (adding)
		{
			h = new Hook();
			list.add(h);
		}
		else
		{
			h = list.get(hookOn);
		}
		if (pasted != null && !pasted.isEmpty())
		{
			h.keep = -1;
			h.url = pasted;
		}
		h.all = discordAll.isSelected();
		h.best = discordBest.isSelected();
		h.slots = discordSlots.isSelected();
		h.kept = discordKept.isSelected();
		h.glimpses = discordGlimpses.isSelected();
		discordLine.setText("saving…");
		hooks.discordHooks(list, -1);
	}

	/** A put under way (its button waits), or done. */
	public void putting(String file, boolean on)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (on)
			{
				putting.add(file);
			}
			else
			{
				putting.remove(file);
			}
			showFights();
		});
	}

	/** The recent encounters, newest first (more: how many more the folder holds), and the character logged in (a
	 *  recording of another goes only on that one's page). */
	public void encounters(List<EncounterShelf.Row> rows, int more, String me)
	{
		SwingUtilities.invokeLater(() ->
		{
			fightRows = rows;
			fightMore = more;
			fightMe = me;
			showFights();
		});
	}

	private void showFights()
	{
		fightList.removeAll();
		if (fightRows == null)
		{
			fightList.add(left(small("(not read yet)")));
		}
		else if (fightRows.isEmpty())
		{
			fightList.add(left(small("<html><div style='width:155px'>None yet: your next boss, raid or glimpse shows here,"
				+ " or press Record now.</div></html>")));
		}
		else
		{
			int year = java.time.LocalDate.now().getYear();
			// (12/03/2026: one view at a time, chosen above; each says how many it holds)
			java.util.Map<String, List<EncounterShelf.Row>> views = new java.util.LinkedHashMap<>();
			for (String v : fightViews())
			{
				views.put(v, new java.util.ArrayList<>());
			}
			for (EncounterShelf.Row r : fightRows)
			{
				if (r.recent)
				{
					views.get(VIEW_RECENT).add(r);
				}
				if (r.kept || r.featured)
				{
					views.get(VIEW_KEPT).add(r);
				}
				if (r.best)
				{
					views.get(VIEW_BEST).add(r);
				}
				if (!r.slots.isEmpty())
				{
					views.get(VIEW_LOG).add(r);
				}
				if (r.glimpse != null)
				{
					views.get(VIEW_GLIMPSES).add(r);
				}
			}
			if (!views.containsKey(fightViewOn))
			{
				fightViewOn = VIEW_RECENT;
			}
			fightViewQuiet = true;
			fightView.removeAllItems();
			for (java.util.Map.Entry<String, List<EncounterShelf.Row>> v : views.entrySet())
			{
				fightView.addItem(v.getKey() + " (" + viewCount(v.getKey(), v.getValue()) + ")");
			}
			fightView.setSelectedIndex(fightViews().indexOf(fightViewOn));
			fightViewQuiet = false;
			List<EncounterShelf.Row> shown = views.get(fightViewOn);
			if (fightViewOn.equals(VIEW_RECENT))
			{
				// (newest first, a trip's recordings one card, opened to its kills)
				java.util.Map<String, List<EncounterShelf.Row>> trips = new java.util.LinkedHashMap<>();
				for (EncounterShelf.Row r : shown)
				{
					if (r.trip != null)
					{
						trips.computeIfAbsent(r.trip, k -> new java.util.ArrayList<>()).add(r);
					}
				}
				java.util.Set<String> drawn = new java.util.HashSet<>();
				for (EncounterShelf.Row r : shown)
				{
					List<EncounterShelf.Row> trip = r.trip == null ? null : trips.get(r.trip);
					if (trip != null && trip.size() > 1)
					{
						if (drawn.add(r.trip))
						{
							fightList.add(tripCard(r.trip, trip, year));
							fightList.add(Box.createVerticalStrut(4));
						}
					}
					else
					{
						fightList.add(fightRow(r, year));
						fightList.add(Box.createVerticalStrut(4));
					}
				}
				if (fightMore > 0)
				{
					fightList.add(left(small(fightMore == 1 ? "and 1 older in the folder" : "and " + fightMore + " older in the folder")));
				}
			}
			else
			{
				List<EncounterShelf.Row> sorted = new java.util.ArrayList<>(shown);
				if (fightViewOn.equals(VIEW_KEPT))
				{
					// (the featured one first, then newest first)
					sorted.sort((a, b) -> Boolean.compare(b.featured, a.featured));
				}
				else if (fightViewOn.equals(VIEW_BEST))
				{
					// (by boss, as the page's entities slain has them; a raid's team sizes newest first)
					sorted.sort(java.util.Comparator.comparing((EncounterShelf.Row r) -> r.who == null ? "" : r.who.toLowerCase(java.util.Locale.ROOT)));
				}
				if (sorted.isEmpty())
				{
					fightList.add(left(small("<html><div style='width:155px'>" + esc(emptyView(fightViewOn)) + "</div></html>")));
				}
				for (EncounterShelf.Row r : sorted)
				{
					fightList.add(fightRow(r, year));
					fightList.add(Box.createVerticalStrut(4));
				}
			}
		}
		fightList.revalidate();
		fightList.repaint();
	}

	/** The list's views, in the dropdown's order (Collection log only where the chat's !outside is: its fights name
	 *  their slots). */
	static List<String> fightViews()
	{
		List<String> v = new java.util.ArrayList<>(java.util.Arrays.asList(VIEW_RECENT, VIEW_KEPT, VIEW_BEST));
		v.add(VIEW_LOG);
		v.add(VIEW_GLIMPSES);
		return v;
	}

	/** How many a view holds as its dropdown says it: a trip's recordings one, in Recent, as the list draws them. */
	static int viewCount(String view, List<EncounterShelf.Row> rows)
	{
		if (!VIEW_RECENT.equals(view))
		{
			return rows.size();
		}
		java.util.Map<String, Integer> trips = new java.util.HashMap<>();
		for (EncounterShelf.Row r : rows)
		{
			if (r.trip != null)
			{
				trips.merge(r.trip, 1, Integer::sum);
			}
		}
		int n = 0;
		java.util.Set<String> counted = new java.util.HashSet<>();
		for (EncounterShelf.Row r : rows)
		{
			n += r.trip == null || trips.get(r.trip) < 2 || counted.add(r.trip) ? 1 : 0;
		}
		return n;
	}

	/** A glimpse's kind in words. */
	/** A card's marks on its tag: a glimpse's other kinds as "+n" after its own words; an encounter's first (a purple
	 *  first) and "+n" for the rest; each kind once, and every mark whole on the hover. */
	static void marked(JLabel tag, EncounterShelf.Row r, boolean glimpse)
	{
		java.util.List<String> kinds = new java.util.ArrayList<>();
		StringBuilder said = new StringBuilder();
		for (String[] m : r.marks)
		{
			if (glimpse && m[0].equals(r.glimpse))
			{
				continue;
			}
			String word = glimpseWord(m[0]);
			if (!kinds.contains(word))
			{
				kinds.add("purple".equals(m[0]) ? 0 : kinds.size(), word);
			}
			said.append(said.length() > 0 ? ", " : "").append(word).append(m[1] == null ? "" : ": " + m[1]);
		}
		if (kinds.isEmpty())
		{
			return;
		}
		int more = glimpse ? kinds.size() : kinds.size() - 1;
		tag.setText((glimpse ? tag.getText() : kinds.get(0)) + (more > 0 ? " +" + more : ""));
		tag.setToolTipText(tip("Also in it: " + said + "."));
	}

	static String glimpseWord(String kind)
	{
		switch (kind)
		{
			case "pet":
				return "a pet";
			case "level":
				return "a level";
			case "slot":
				return "a log slot";
			case "task":
				return "a combat task";
			case "drop":
				return "a big drop";
			case "purple":
				return "a purple";
			case "kc":
				return "a kill count";
			case "clue":
				return "a clue";
			case "quest":
				return "a quest";
			case "diary":
				return "a diary";
			case "xp":
				return "experience";
			case "death":
				return "a death";
			default:
				return kind;
		}
	}

	/** What an empty view says. */
	static String emptyView(String view)
	{
		switch (view)
		{
			case VIEW_KEPT:
				return "None yet: tick keep for good on one and it stays past its days.";
			case VIEW_BEST:
				return "None yet: your quickest kill of each boss shows here, kept until you beat it.";
			case VIEW_LOG:
				return "None yet: a fight that fills a log slot shows here, kept for good. Needs the game's collection log"
					+ " New addition notification on.";
			case VIEW_GLIMPSES:
				return "None yet: a pet, a level or a log slot outside a fight shows here, as the Glimpses settings say.";
			default:
				return "None yet.";
		}
	}

	/**
	 * A trip's card (update 8, 11/28/2026): the boss, its kills (or a run's visits: the Corporeal Beast's teleport in and
	 * out), the whole time and how it ended; the trip's page on Outside.wiki (its kills played end to end), shown to
	 * anyone and taken down all at once; opened, each recording's own card under it. {@code rows} newest first, as
	 * listed.
	 */
	private JPanel tripCard(String trip, List<EncounterShelf.Row> rows, int year)
	{
		List<EncounterShelf.Row> all = new java.util.ArrayList<>(rows);
		all.sort(java.util.Comparator.comparingInt(r -> r.tripNo));
		EncounterShelf.Row first = all.get(0), last = all.get(all.size() - 1);
		boolean visits = trip.startsWith("visit");
		int kills = 0, ticks = 0, up = 0;
		boolean allShown = true, theirs = true;
		EncounterShelf.Row onPage = null;
		for (EncounterShelf.Row r : all)
		{
			kills += r.killed ? 1 : 0;
			ticks += r.ticks;
			if (r.fight != null)
			{
				up++;
				onPage = onPage == null ? r : onPage;
			}
			allShown &= r.shown != null ? r.shown : fightsShownFirst;
			theirs &= ofMe(r, fightMe);
		}
		JPanel box = new JPanel();
		box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
		box.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		// (a trip's bar in outside.wiki's teal, 12/05/2026, ghillie: lime here means good, as "on your page ✓" and "left")
		box.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 2, 0, 0, TEAL),
			BorderFactory.createEmptyBorder(4, 6, 6, 6)));
		JLabel who = new JLabel("<html><div style='width:150px'>" + esc(first.who == null ? "a trip" : first.who) + "</div></html>");
		who.setFont(FontManager.getRunescapeBoldFont());
		who.setForeground(Color.WHITE);
		box.add(clear(left(who)));
		// (when it began, its kills or visits, the whole time, how it ended: as the page's tile says it)
		int s = ticks * 6 / 10;
		String time = s >= 3600 ? s / 3600 + ":" + String.format("%02d:%02d", s / 60 % 60, s % 60) : s / 60 + ":" + String.format("%02d", s % 60);
		String how = last.died || "died".equals(last.tripEnd) ? "fell" : last.tripEnd == null ? "going on"
			: "killed".equals(last.tripEnd) || "looted".equals(last.tripEnd) ? null : last.tripEnd;
		int visitCount = 0;
		for (EncounterShelf.Row r : all)
		{
			visitCount += r.killed ? 0 : 1;
		}
		String count = visits ? visitCount + (visitCount == 1 ? " visit" : " visits") + (kills > 0 ? ", the kill" : "")
			: kills + (kills == 1 ? " kill" : " kills");
		JLabel facts = small("<html><div style='width:150px'>a trip · " + esc((first.when.getYear() == year ? FIGHT_DAY : FIGHT_YEAR).format(first.when))
			+ "<br>" + esc(count) + " · " + time + (how == null ? "" : " · <font color='" + ("fell".equals(how) ? "#ff69b4" : "#b9ff00") + "'>"
			+ esc(how) + "</font>") + "</div></html>");
		box.add(clear(left(facts)));
		box.add(Box.createVerticalStrut(4));
		if (onPage != null)
		{
			JPanel on = new JPanel(new BorderLayout(4, 0));
			on.setOpaque(false);
			JLabel there = small(fit((up == all.size() ? "" : up + " of " + all.size() + " ") + onWhose(theirs ? null : pageOf(onPage))
				+ (up == all.size() ? " \u2713" : "")));
			there.setForeground(up == all.size() ? LIME : ColorScheme.LIGHT_GRAY_COLOR);
			on.add(there, BorderLayout.CENTER);
			JButton open = new JButton("Open");
			String openFile = onPage.file;
			open.setEnabled(theirs || Boolean.TRUE.equals(onPage.shown));
			open.setToolTipText(tip(!open.isEnabled() ? keptBy(onPage)
				: "The trip's page on Outside.wiki, its " + (visits ? "visits" : "kills") + " played end to end"));
			open.addActionListener(e -> hooks.openTrip(openFile));
			on.add(open, BorderLayout.EAST);
			on.setMaximumSize(new Dimension(Integer.MAX_VALUE, on.getPreferredSize().height));
			box.add(on);
		}
		else
		{
			box.add(clear(left(small("<html><div style='width:150px'>" + (theirs ? "not on your page yet: open each one to put it up"
				: esc("recorded on " + first.player + ", not on a page yet")) + "</div></html>"))));
		}
		javax.swing.JCheckBox show = new javax.swing.JCheckBox("shown to anyone", allShown);
		show.setOpaque(false);
		show.setFont(FontManager.getRunescapeSmallFont());
		show.setEnabled(theirs);
		show.setToolTipText(tip("Ticked, anyone who opens your page sees the whole trip; not, only you do"));
		show.addActionListener(e ->
		{
			for (EncounterShelf.Row r : all)
			{
				hooks.fightShown(r.file, show.isSelected());
			}
		});
		JPanel showRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		showRow.setOpaque(false);
		showRow.add(show);
		showRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, showRow.getPreferredSize().height));
		box.add(showRow);
		JPanel acts = new JPanel(new GridLayout(1, 2, 4, 0));
		acts.setOpaque(false);
		boolean open = tripsOpen.contains(trip);
		JButton each = new JButton((open ? "\u25be " : "\u25b8 ") + (visits ? "each visit" : "each kill"));
		each.setToolTipText(tip(open ? "Fold its recordings away" : "Each of its " + all.size() + " recordings, to keep, feature or take down alone"));
		each.addActionListener(e ->
		{
			if (!tripsOpen.remove(trip))
			{
				tripsOpen.add(trip);
			}
			showFights();
		});
		acts.add(each);
		JButton down = new JButton("take down");
		down.setEnabled(up > 0 && theirs);
		down.setToolTipText(tip("The whole trip off your page; its recordings stay on this computer"));
		down.addActionListener(e ->
		{
			if (javax.swing.JOptionPane.showConfirmDialog(this, "<html><div style='width:240px'>Take this trip's " + all.size()
				+ " recordings down from your page? They stay on this computer.</div></html>", "Take down a trip",
				javax.swing.JOptionPane.OK_CANCEL_OPTION, javax.swing.JOptionPane.WARNING_MESSAGE) == javax.swing.JOptionPane.OK_OPTION)
			{
				for (EncounterShelf.Row r : all)
				{
					if (r.fight != null)
					{
						hooks.takeDownFight(r.file);
					}
				}
			}
		});
		acts.add(down);
		acts.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
		box.add(acts);
		if (open)
		{
			// (each named for its place in the trip: kill 1, kill 2, and the way out, which isn't a fight of its own and
			// is kept, shown and taken down with the trip; 12/05/2026, ghillie: the walk out "reads like a third fight")
			int n = 0;
			String killFoe = null;
			for (EncounterShelf.Row r : all)
			{
				killFoe = killFoe == null && r.killed && r.who != null ? r.who.split(", | and ")[0] : killFoe;
			}
			for (EncounterShelf.Row r : all)
			{
				box.add(Box.createVerticalStrut(4));
				boolean out = !visits && wayOut(r);
				String leg = visits ? null : out ? "the way out" : r.killed ? "kill " + ++n : r.died ? "fell"
					: r.tripEnd != null ? "left mid-fight" : null;
				JPanel one = fightRow(r, year, leg == null || killFoe == null ? null : killFoe, leg, out);
				one.setBackground(ColorScheme.DARK_GRAY_COLOR);
				box.add(one);
			}
		}
		box.setMaximumSize(new Dimension(Integer.MAX_VALUE, box.getPreferredSize().height));
		return box;
	}

	private static final java.time.format.DateTimeFormatter FIGHT_DAY = java.time.format.DateTimeFormatter.ofPattern("d MMM, HH:mm");
	private static final java.time.format.DateTimeFormatter FIGHT_YEAR = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy");

	/**
	 * A trip's recording that ended it without a kill and without the player's own hit on its boss: the walk or teleport
	 * out, no fight. One that struck it and left is the trip's "left mid-fight" (12/05/2026, ghillie: "what if i attack
	 * and then leave"; others' hits on a respawned Nex as he left aren't his).
	 */
	static boolean wayOut(EncounterShelf.Row r)
	{
		return r.tripEnd != null && !r.killed && !r.struck && !r.died && !"died".equals(r.tripEnd) && !"killed".equals(r.tripEnd)
			&& !"looted".equals(r.tripEnd);
	}

	private JPanel fightRow(EncounterShelf.Row r, int year)
	{
		return fightRow(r, year, null, null, false);
	}

	/**
	 * One recording's card; in an opened trip, {@code name} is the trip's (its first kill's foe: the way out may have
	 * struck something else, or been struck), {@code leg} its place there, and the way out has no controls of its own.
	 */
	private JPanel fightRow(EncounterShelf.Row r, int year, String name, String leg, boolean out)
	{
		JPanel box = new JPanel();
		box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
		box.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		box.setBorder(BorderFactory.createEmptyBorder(4, 6, 6, 6));
		// who, and its ✕
		JPanel top = new JPanel(new BorderLayout(4, 0));
		top.setOpaque(false);
		JLabel who = new JLabel("<html><div style='width:140px'>" + esc(name != null ? name : r.who == null ? "a fight" : r.who)
			+ (leg == null ? "" : " <font color='#9a9a9a'>\u00b7 " + esc(leg) + "</font>") + "</div></html>");
		if (out)
		{
			who.setToolTipText(tip("The trip's last recording, from your last kill until you left: not a fight of its own."
				+ " It plays at the end of the trip's page, and goes up and comes down with the trip."));
		}
		who.setFont(FontManager.getRunescapeBoldFont());
		who.setForeground(Color.WHITE);
		top.add(who, BorderLayout.CENTER);
		JButton x = new JButton();
		x.setFont(new java.awt.Font(java.awt.Font.DIALOG, java.awt.Font.PLAIN, 12));
		x.setText(x.getFont().canDisplay('\u2715') ? "\u2715" : x.getFont().canDisplay('\u00d7') ? "\u00d7" : "x");
		x.setMargin(new java.awt.Insets(0, 6, 0, 6));
		x.setToolTipText(tip("Delete this recording from this computer"));
		x.addActionListener(e ->
		{
			if (javax.swing.JOptionPane.showConfirmDialog(this, "<html><div style='width:240px'>Delete " + esc(r.who)
				+ " from this computer?" + (r.fight == null ? "" : ofMe(r, fightMe) ? " It stays on your page; take it down there."
					: " It stays on " + esc(pageOf(r)) + "'s page; take it down there.")
				+ "</div></html>", "Delete a recording", javax.swing.JOptionPane.OK_CANCEL_OPTION,
				javax.swing.JOptionPane.WARNING_MESSAGE) == javax.swing.JOptionPane.OK_OPTION)
			{
				hooks.deleteEncounter(r.file);
			}
		});
		if (!r.pageOnly)
		{
			top.add(x, BorderLayout.EAST);
		}
		top.setMaximumSize(new Dimension(Integer.MAX_VALUE, top.getPreferredSize().height));
		box.add(top);
		// when, how long, and how it went
		int s = r.ticks * 6 / 10;
		String when = (r.when.getYear() == year ? FIGHT_DAY : FIGHT_YEAR).format(r.when);
		JLabel facts = small(when + " · " + s / 60 + ":" + String.format("%02d", s % 60));
		JPanel factRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		factRow.setOpaque(false);
		factRow.add(facts);
		JLabel glimpseMark = null;
		if (r.glimpse != null)
		{
			// (a glimpse, marked apart from the encounters it's listed among: what it caught; on a line of its own, as
			// beside the date "glimpse: a combat task" didn't fit the tab's width and wasn't shown; 12/05/2026, the local
			// world's test of update 10)
			glimpseMark = small("glimpse: " + glimpseWord(r.glimpse));
			glimpseMark.setForeground(GLIMPSE);
			marked(glimpseMark, r, true);
			box.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 2, 0, 0, GLIMPSE),
				BorderFactory.createEmptyBorder(4, 4, 6, 6)));
		}
		else if (!r.marks.isEmpty())
		{
			// (an encounter's marks, as its tile on the page: a purple first, else the first, "+n" for the rest, every one
			// whole on the hover; 12/06/2026, Jace: "sure")
			glimpseMark = small("");
			glimpseMark.setForeground(GLIMPSE);
			marked(glimpseMark, r, false);
		}
		if (r.glimpse == null)
		if (r.died || r.killed)
		{
			JLabel how = small(r.died ? " · died" : " · killed");
			how.setForeground(r.died ? new Color(0xff, 0x69, 0xb4) : LIME);
			factRow.add(how);
		}
		factRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, factRow.getPreferredSize().height));
		box.add(factRow);
		if (glimpseMark != null)
		{
			box.add(clear(left(glimpseMark)));
		}
		// (12/03/2026: why the page keeps it by itself, as its tile there says)
		if (r.best)
		{
			// (12/05/2026, Jace: "it doesnt seem very clear that each pb is kept until its replaced": the mark says so)
			JLabel best = small("best time · kept on page until beaten");
			best.setForeground(GOLD);
			best.setToolTipText(tip("Your quickest kill of this boss on your page (a raid's, of its team size). Your page keeps"
				+ " it until you beat it, then the new one takes its place. Tick keep once beaten to keep this one after that."));
			box.add(clear(left(best)));
		}
		if (!r.slots.isEmpty())
		{
			JLabel log = small("<html><div style='width:150px'>new in your log: " + esc(String.join(", ", r.slots)) + "</div></html>");
			log.setForeground(LOG_ORANGE);
			log.setToolTipText(tip("The game added these to your collection log in this fight: your page keeps it for good by"
				+ " itself, and !outside in the chat names the kill count each came at."));
			box.add(clear(left(log)));
		}
		if (r.pageOnly)
		{
			// (11/30/2026: kept on the page, its recording gone from this computer, as the folder's size cap took the oldest)
			JLabel gone = small("not on this computer");
			gone.setToolTipText(tip("On your page only: its recording's no longer in this computer's folder, which let the"
				+ " oldest go for space before the ones your page keeps (kept for good, featured, best times, collection log"
				+ " slots') were held back. Open still plays it from your page."));
			JPanel goneRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
			goneRow.setOpaque(false);
			goneRow.add(gone);
			goneRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, goneRow.getPreferredSize().height));
			box.add(goneRow);
		}
		box.add(Box.createVerticalStrut(4));
		boolean theirs = ofMe(r, fightMe);
		boolean shown = r.shown != null ? r.shown : fightsShownFirst;
		if (r.fight != null)
		{
			// (on the page, 11/21/2026: on your page ✓ · open; keep for good; shown to anyone; feature it; take down)
			JPanel on = new JPanel(new BorderLayout(4, 0));
			on.setOpaque(false);
			JLabel there = small(fit(onWhose(theirs ? null : pageOf(r)) + " \u2713"));
			there.setForeground(LIME);
			on.add(there, BorderLayout.CENTER);
			JButton open = new JButton("Open");
			// (one of another account's kept to itself opens only with that account's key)
			open.setEnabled(theirs || Boolean.TRUE.equals(r.shown));
			open.setToolTipText(tip(open.isEnabled() ? "Its page on Outside.wiki, in your browser" : keptBy(r)));
			open.addActionListener(e -> hooks.openFight(r.file));
			on.add(open, BorderLayout.EAST);
			on.setMaximumSize(new Dimension(Integer.MAX_VALUE, on.getPreferredSize().height));
			box.add(on);
			// (12/05/2026, Jace: "the keep for good is kind of confusing with that logic": a collection log fight's kept for
			// good by itself, so it has no box unless it was ticked before; a best time's is kept until beaten, so its box
			// says what ticking it adds)
			if (out)
			{
				// (the way out: nothing to keep, show or feature alone; the trip's own card does it for the whole trip)
			}
			else if (r.kept || r.featured || r.slots.isEmpty())
			{
				boolean beaten = r.best && !r.featured;
				javax.swing.JCheckBox keep = new javax.swing.JCheckBox(beaten ? "keep once beaten" : "keep for good", r.kept || r.featured);
				keep.setOpaque(false);
				keep.setFont(FontManager.getRunescapeSmallFont());
				keep.setEnabled(theirs && !r.featured);
				String count = " (" + fightsKept + " of " + fightsKeptMost + " kept for good)";
				keep.setToolTipText(tip(r.featured ? "The featured one is always kept; feature another to let this one go."
					: beaten ? "Your page keeps a best time until you beat it. Ticked, it keeps this one for good after that too"
					+ count + "."
					: !r.slots.isEmpty() ? "Your page keeps a collection log fight for good by itself, so this tick isn't needed:"
					+ " untick it to free its place" + count + "."
					: "Ticked, it stays on your page past its days" + count + "; not, it goes with its days or when newer ones"
					+ " push it off."));
				keep.addActionListener(e -> hooks.keepFight(r.file, keep.isSelected()));
				JPanel keepRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
				keepRow.setOpaque(false);
				keepRow.add(keep);
				keepRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, keepRow.getPreferredSize().height));
				box.add(keepRow);
			}
			else
			{
				// (12/05/2026, Jace: with no box, "won't people think there is no way to keep a collection log recording
				// permanently?": it says it's kept already)
				JLabel kept = small("\u2713 kept on page for good");
				kept.setToolTipText(tip("A fight that fills a collection log slot stays on your page for good by itself, linked"
					+ " from that slot in your page's collection log. It doesn't count toward the " + fightsKeptMost + " you keep"
					+ " for good."));
				JPanel keptRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
				keptRow.setOpaque(false);
				keptRow.add(kept);
				keptRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, keptRow.getPreferredSize().height));
				box.add(keptRow);
			}
		}
		else if (!theirs)
		{
			// (another account's, not up yet: that account's own client sends it, so there's nothing to press here)
			box.add(clear(left(small("<html><div style='width:150px'>" + esc(EncounterQueue.SENDING.equals(r.send)
				? "going up to " + r.player + "'s page\u2026" : "recorded on " + r.player + ": log in there to put it up") + "</div></html>"))));
		}
		else
		{
			boolean busy = putting.contains(r.file) || EncounterQueue.SENDING.equals(r.send);
			String state = sendWords(r);
			if (state != null)
			{
				JLabel st = small("<html><div style='width:150px'>" + esc(state) + "</div></html>");
				st.setForeground(EncounterQueue.REFUSED.equals(r.send) || EncounterQueue.HELD.equals(r.send) ? new Color(0xff, 0x69, 0xb4)
					: ColorScheme.LIGHT_GRAY_COLOR);
				box.add(left(st));
			}
			JButton put = new JButton(busy ? "Going up…" : "Put on my page");
			put.setEnabled(!busy && !Boolean.FALSE.equals(fightsOn));
			put.setToolTipText(tip(Boolean.FALSE.equals(fightsOn) ? "Outside.wiki isn't taking encounters on pages yet"
				: "Other players' names, their chat and your exact experience taken out first; you're shown what before it goes"));
			put.addActionListener(e -> hooks.putFight(r.file, Boolean.TRUE.equals(shownBox(put))));
			box.add(wide(put));
		}
		javax.swing.JCheckBox show = new javax.swing.JCheckBox("shown to anyone", shown);
		show.setOpaque(false);
		show.setFont(FontManager.getRunescapeSmallFont());
		show.setToolTipText(tip(r.fight != null ? "Ticked, anyone who opens your page sees it; not, only you do (from Open here)"
			: "Ticked, it goes up for anyone who opens your page; not, only you see it there"));
		show.setEnabled(theirs);
		show.addActionListener(e -> hooks.fightShown(r.file, show.isSelected()));
		JPanel showRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		showRow.setOpaque(false);
		showRow.add(show);
		showRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, showRow.getPreferredSize().height));
		if (!out)
		{
			box.add(showRow);
		}
		if (r.fight != null && theirs && !out)
		{
			JPanel acts = new JPanel(new GridLayout(1, 2, 4, 0));
			acts.setOpaque(false);
			JButton feature = new JButton(r.featured ? "\u273c featured" : "feature");
			feature.setEnabled(!r.featured);
			feature.setToolTipText(tip("Your page's stage shows it first, its moment turning (featuring keeps it for good)"));
			feature.addActionListener(e -> hooks.featureFight(r.file));
			acts.add(feature);
			JButton down = new JButton("take down");
			down.setToolTipText(tip("Off your page (with its moment); it stays on this computer, and won't go up again by itself"));
			down.addActionListener(e ->
			{
				if (javax.swing.JOptionPane.showConfirmDialog(this, "<html><div style='width:240px'>Take " + esc(r.who)
					+ " down from your page? It stays on this computer.</div></html>", "Take down", javax.swing.JOptionPane.OK_CANCEL_OPTION,
					javax.swing.JOptionPane.WARNING_MESSAGE) == javax.swing.JOptionPane.OK_OPTION)
				{
					hooks.takeDownFight(r.file);
				}
			});
			acts.add(down);
			acts.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
			box.add(acts);
		}
		box.putClientProperty("show", show);
		box.setMaximumSize(new Dimension(Integer.MAX_VALUE, box.getPreferredSize().height));
		return box;
	}

	/** Whether a recording is of the account logged in ({@code me}; the list is the folder's, so every account played on
	 *  this computer is in it: 12/25/2026, ghillie: "the recordings are being shown for both accounts on both accounts").
	 *  One recorded under a name since changed is, once its page is. */
	static boolean ofMe(EncounterShelf.Row r, String me)
	{
		if (me == null || r.player != null && sameName(r.player, me))
		{
			return true;
		}
		return r.channel == null ? r.player == null : OutsidePlugin.isOwn(r.channel, OutsidePlugin.channelName(me));
	}

	/** The name of the page another account's recording is on. */
	private static String pageOf(EncounterShelf.Row r)
	{
		return r.player != null ? r.player : r.channel;
	}

	/** Whose page it's on, in words ({@code name} null: the player's own). */
	static String onWhose(String name)
	{
		return name == null ? "on your page" : "on " + name + "'s page";
	}

	/** A card's words beside its Open button: a long name goes onto a second line. */
	private static String fit(String words)
	{
		return words.length() < 20 ? words : "<html><div style='width:95px'>" + esc(words) + "</div></html>";
	}

	private static String keptBy(EncounterShelf.Row r)
	{
		return "Kept to " + pageOf(r) + " alone: log in on that character to open it";
	}

	/** What the sender's doing with one not on the page (EncounterQueue's states), as words; null for nothing to say. */
	private String sendWords(EncounterShelf.Row r)
	{
		if (r.send == null)
		{
			return null;
		}
		switch (r.send)
		{
			case EncounterQueue.DUE:
				return r.why != null ? r.why : r.moment ? "going up by itself, with its moment" : "going up by itself";
			case EncounterQueue.SENDING:
				return "going up…";
			case EncounterQueue.REFUSED:
				return "didn't go: " + (r.why == null ? "the relay said no" : r.why);
			case EncounterQueue.HELD:
				return r.why == null ? "waiting" : r.why;
			default:
				return r.why;
		}
	}

	/** The "shown to anyone" box in the same row as a button. */
	private static Boolean shownBox(java.awt.Component c)
	{
		for (java.awt.Component p = c; p != null; p = p.getParent())
		{
			if (p instanceof JPanel && ((JPanel) p).getClientProperty("show") instanceof javax.swing.JCheckBox)
			{
				return ((javax.swing.JCheckBox) ((JPanel) p).getClientProperty("show")).isSelected();
			}
		}
		return null;
	}

	/** Two names the same as the game compares them: any case, spaces, non-breaking spaces, _ and - alike. */
	static boolean sameName(String a, String b)
	{
		return a.replaceAll("[\\s\u00a0_-]+", " ").trim().equalsIgnoreCase(b.replaceAll("[\\s\u00a0_-]+", " ").trim());
	}

	/** "Put on my page" asked: what goes, and what was taken out first, said before it's sent (the Hub's warning, at the
	 *  press that sends). */
	public void confirmPut(String file, String who, int ticks, java.util.Map<String, Integer> removed, boolean shown, long bytes,
		Runnable yes)
	{
		SwingUtilities.invokeLater(() ->
		{
			int s = ticks * 6 / 10;
			StringBuilder taken = new StringBuilder();
			for (java.util.Map.Entry<String, Integer> en : removed.entrySet())
			{
				taken.append("<li>").append(esc(en.getKey())).append(" (").append(en.getValue()).append(")</li>");
			}
			String words = "<html><div style='width:280px'><b>" + esc(who) + "</b>, " + s / 60 + ":" + String.format("%02d", s % 60)
				+ " (" + ticks + " ticks), " + String.format("%,d", Math.max(1, bytes / 1024)) + " KB."
				+ "<br><br>Taken out before it leaves this computer:<ul>" + (taken.length() > 0 ? taken : "<li>nothing needed taking out</li>")
				+ "</ul>What's left (what you and the NPCs did, tick by tick: where everyone stood, your gear, inventory, levels,"
				+ " prayers and hitsplats, other players unnamed) goes to the Outside relay, a server not controlled or verified"
				+ " by the RuneLite developers, and your Outside page shows it "
				+ (shown ? "to anyone who opens it." : "only to you, until you tick shown to anyone.") + "</div></html>";
			if (javax.swing.JOptionPane.showConfirmDialog(this, words, "Put on my page", javax.swing.JOptionPane.OK_CANCEL_OPTION,
				javax.swing.JOptionPane.PLAIN_MESSAGE) == javax.swing.JOptionPane.OK_OPTION)
			{
				yes.run();
			}
			else
			{
				putting.remove(file);
				showFights();
			}
		});
	}

	/** A line under the capture button. */
	public void status(String words)
	{
		SwingUtilities.invokeLater(() -> status.setText("<html><div style='width:155px'>" + esc(words) + "</div></html>"));
	}

	/** While a capture runs, the button waits. */
	public void capturing(boolean on)
	{
		SwingUtilities.invokeLater(() ->
		{
			capture.setEnabled(!on);
			capture.setText(on ? "Recording…" : "Capture my character");
		});
	}

	/** The motions on their page (null: not read), the one shown first ("" the still model). */
	public void showMotions(List<Motion> list, String first)
	{
		SwingUtilities.invokeLater(() ->
		{
			motions.removeAll();
			if (list == null)
			{
				motions.add(small("(not read yet)"));
			}
			else
			{
				ButtonGroup group = new ButtonGroup();
				motions.add(row("still", -1, first.isEmpty(), group));
				for (Motion m : list)
				{
					motions.add(row(m.name, m.frames, m.name.equals(first), group));
				}
			}
			motions.revalidate();
			motions.repaint();
		});
	}

	private JPanel row(String n, int frames, boolean isFirst, ButtonGroup group)
	{
		JPanel r = new JPanel(new BorderLayout(4, 0));
		r.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		r.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
		JRadioButton pick = new JRadioButton(n + (frames > 0 ? "  (" + frames + " frames)" : ""), isFirst);
		pick.setToolTipText(tip("show this first on your page"));
		pick.setOpaque(false);
		group.add(pick);
		String key = "still".equals(n) && frames < 0 ? "" : n;
		pick.addActionListener(e -> hooks.first(key));
		r.add(pick, BorderLayout.CENTER);
		if (frames >= 0)
		{
			JButton x = new JButton("✕");
			x.setToolTipText(tip("take \"" + n + "\" off your page"));
			x.setMargin(new java.awt.Insets(0, 4, 0, 4));
			x.addActionListener(e -> hooks.forget(n));
			r.add(x, BorderLayout.EAST);
		}
		return r;
	}

	/** What the proof last did (the relay's words), under the line. */
	private static String whyLine(String why)
	{
		return why == null || why.isEmpty() ? "" : "<br><br>Last: " + esc(why);
	}

	private static JLabel heading(String t)
	{
		JLabel l = new JLabel(t);
		l.setFont(FontManager.getRunescapeBoldFont());
		l.setForeground(Color.WHITE);
		return l;
	}

	/** (12/05/2026, Jace: "succinct and to the point while still including all pertinent info"; he worried players
	 *  would see the tab's paragraphs as too much to read) a section's line: the short version shown, the whole of it on
	 *  hover, so nothing it used to say is lost. */
	private static JLabel note(String shown, String whole)
	{
		JLabel l = small("<html><div style='width:155px'>" + shown + "</div></html>");
		l.setToolTipText(tip(whole));
		return l;
	}

	/** A tooltip's words, wrapped as the tab's other long tips are. */
	private static String tip(String words)
	{
		// (a short one as it is; a long one wrapped at the tab's width, never one line across the screen: 12/05/2026,
		// ghillie testing update 10)
		if (words == null || words.length() <= 48 || words.startsWith("<html>"))
		{
			return words;
		}
		return "<html><div style='width:220px'>" + words + "</div></html>";
	}

	private static JLabel small(String t)
	{
		JLabel l = new JLabel(t);
		l.setFont(FontManager.getRunescapeSmallFont());
		l.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		return l;
	}

	private static JButton button(String t, Runnable r)
	{
		JButton b = new JButton(t);
		b.addActionListener(e -> r.run());
		return b;
	}

	/** A header button: its logo (white, 16 px, Simple Icons' mark), dimmed till it's pointed at, as RuneLite's own are. */
	private JButton linkButton(String picture, String tip, String url)
	{
		// (12/15/2026: run.py's build had left the pictures out, and loadImageResource's throw stopped the whole plugin
		// starting. A picture that can't be read now leaves the button as its word, and the side tab opens all the same)
		java.awt.image.BufferedImage im = null;
		try
		{
			im = ImageUtil.loadImageResource(OutsidePanel.class, picture);
		}
		catch (RuntimeException e)
		{
			im = null;
		}
		JButton b;
		if (im != null)
		{
			ImageIcon lit = new ImageIcon(im), dim = new ImageIcon(ImageUtil.alphaOffset(im, 0.55f));
			b = new JButton(dim);
			b.setRolloverIcon(lit);
		}
		else
		{
			b = new JButton(picture.replace(".png", ""));
			b.setFont(FontManager.getRunescapeSmallFont());
		}
		SwingUtil.removeButtonDecorations(b);
		b.setToolTipText(tip);
		b.setPreferredSize(new Dimension(22, 22));
		b.addActionListener(e -> hooks.openLink(url));
		return b;
	}

	private static JPanel left(java.awt.Component c)
	{
		JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 2));
		p.add(c);
		p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height + 40));
		return p;
	}

	/** A row that shows the card's own background through it. */
	private static JPanel clear(JPanel p)
	{
		p.setOpaque(false);
		return p;
	}

	private static JPanel wide(JButton b)
	{
		JPanel p = new JPanel(new GridLayout(1, 1));
		p.add(b);
		p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
		return p;
	}

	private static String esc(String s)
	{
		return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
