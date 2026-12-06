package wiki.outside;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.runelite.api.Client;
import net.runelite.api.DecorativeObject;
import net.runelite.api.DynamicObject;
import net.runelite.api.GameObject;
import net.runelite.api.GraphicsObject;
import net.runelite.api.GroundObject;
import net.runelite.api.ItemLayer;
import net.runelite.api.Model;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Projectile;
import net.runelite.api.Renderable;
import net.runelite.api.Scene;
import net.runelite.api.SceneTileModel;
import net.runelite.api.SceneTilePaint;
import net.runelite.api.Texture;
import net.runelite.api.TextureProvider;
import net.runelite.api.Tile;
import net.runelite.api.TileItem;
import net.runelite.api.WallObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.gameval.VarClientID;

/**
 * An encounter's scene moment taken from the player's own game (11/21/2026; ghillie's claude/outstation.md, "Encounters,
 * round two"): what the client drew round the kill, as EncounterMoment's dots, so every encounter that goes on the page
 * goes with its looping moment (ghillie's replay/3d/MOMENT-FORMAT.md, version 2) and a visitor needs no game files to see
 * it.
 *
 * <p>The stretch is moment.js's stretchFor in the recorder's terms: from 6 ticks before the kill (the kill or completion
 * count line the recorder ends on) to 5 after it, or 5 after the drop landed (the first item to land within 12 tiles of
 * the player from a tick before the kill to 20 after), held on the drop (the anchor: the frame the still scene, the
 * camera and the tick are taken at), 34 ticks at most. A recording that ends without a kill keeps the last seconds round
 * the player's death, else round the last hit, else its end ("round this tick").
 *
 * <p>Since the stretch begins before the kill is known, a rolling buffer keeps the moving things of the last
 * {@link #KEEP_TICKS} ticks, a frame every 2 client cycles (25 a second, moment.js's default): each NPC's, player's,
 * projectile's, graphic's, ground item's and animated object's model as the client poses it for drawing that cycle
 * (Actor.getModel and the rest: what the game draws, rotated and placed as Model's own drawing does it), its corners
 * copied as whole units in the moment's axes (6 bytes a corner) and its faces' see-through-ness when it has any; its
 * faces, colours and textures copied once while it stays the same model. At the kill, the loot, each death of the
 * player and a pet (else as the recording ends, if it's still the same map) the still scene is taken: the tile paints and tile models within {@link EncounterMoment#REACH} tiles of the player on
 * their plane and below (no roofs, as most play), and every still object there (walls, wall decorations, floor
 * decorations, game objects) by its own model, as Scene's drawing places each; their arrays are the scene's own (they
 * don't change), read off the client's thread. Everything heavy (sampling the dots, the tracks, the file) runs on the
 * encounters' moment thread after the recording ends. Measured in the local world (claude/outstation.md): the client
 * thread's share per frame and at the still scene, and the buffer's size, are logged with each moment.
 *
 * <p>Round eight (11/21/2026, Jace's raids): a moment never crosses a map load. Each frame knows its map (one more at
 * each load); the stretch is cut where the map changed, keeping the side its anchor is on, and its still scene is the
 * one taken on that map, at its anchor's event (a fall's at the death, in the arena, not after the respawn). Shapes no
 * kept frame has are let go each tick, so a long raid's buffer never fills. When no moment can be made the Taken says
 * why ({@code none}), and the upload carries it.
 *
 * <p>The ground items' names and prices are RuneLite's Ground Items plugin's (its defaults, as moment.js's itemText):
 * the item's name (a noted one's, the item it notes), "(qty)" past 1, "(GE: … gp)" from RuneLite's own prices
 * (ItemManager) and "(HA: … gp)", for all but coins, written by RuneLite's QuantityFormatter; coloured by the higher of
 * the two times the quantity; a loot beam over a tile whose best is worth more than 1,000,000.
 */
final class EncounterScene
{
	/** ticks of moving things kept before a kill is known (the stretch reaches 6 before it) */
	static final int KEEP_TICKS = 9;
	/** ticks before the kill and after the kill or the drop (moment.js's SET.before, SET.after); a stretch at most */
	static final int BEFORE = 6, AFTER = 5, STRETCH_MOST = 34, DROP_WAIT = 20;
	/** ticks kept after the loot came (round three: the window read) */
	static final int CHEST_AFTER = 8;
	/** (round four, 11/21/2026) ticks kept after a pet came (its message, or it appearing beside the player when it did),
	 *  and the most a stretch reaches back for the kill before a corpse destroyed */
	static final int PET_AFTER = 5;
	/** the loot window's picture, at most (a reward window is about 500 by 330 pixels: 100-200 KB as a PNG) */
	static final int PICTURE_MOST = 600 * 1024;
	/** client cycles between frames (2: 25 a second) */
	static final int CYCLES = 2;
	/** (11/28/2026) the frames' share of the client's time at most: 1 in SHARE (a client cycle is 20 ms) */
	static final long SHARE = 8, CYCLE_NANOS = 20_000_000L;
	/** (11/28/2026) the furthest apart frames are taken for it: 25 cycles, two a second */
	static final int GAP_MOST = 25;
	/** (11/28/2026) graphics' poses kept at most before they're let go and taken again */
	static final int GFX_POSES_MOST = 4096;

	/** A graphic's model at one frame of its animation (11/28/2026): the same for every graphic of that id at that frame,
	 *  so taken from the client once, not once a tile (Yama's fire is up to 1,028 graphics at once) */
	static final class GfxPose
	{
		final int fc, vc, hash;
		final float[] x, y, z;
		final byte[] alpha;
		/** the look it's drawn with (the shape key's faces, colours and textures), shared by every graphic with it */
		final String look;

		GfxPose(int fc, int vc, int hash, float[] x, float[] y, float[] z, byte[] alpha, String look)
		{
			this.fc = fc;
			this.vc = vc;
			this.hash = hash;
			this.x = x;
			this.y = y;
			this.z = z;
			this.alpha = alpha;
			this.look = look;
		}
	}
	/** the buffer's size at most: past it the oldest frames go, or after the kill, no more are kept (64 MB since
	 *  11/23/2026, from 96: fixed, as the client's memory can't be read on the Hub; rsbfox on runelite/plugin-hub#21195,
	 *  "all of java.lang.management is a Forbidden language feature") */
	static final long BUFFER_MOST = 64L * 1024 * 1024;

	/** the buffer's size at most in this client: BUFFER_MOST */
	static long bufferMost()
	{
		return BUFFER_MOST;
	}

	private final long bufferMost = bufferMost();
	/** tiles round the player a moving thing is kept within (the moment's reach, and a tile for its size) */
	static final int NEAR = EncounterMoment.REACH + 2;

	/** What the scene needs from the plugin: a ground item's name and prices as the Ground Items plugin shows them. */
	interface Items
	{
		/** {text, colour "#rrggbb", value} for an item and quantity, or null (on the client's thread) */
		Object[] label(int id, int qty);
	}

	/** A model as it stays (its faces, colours and textures), shared by its frames. */
	static final class Shape
	{
		final String key;
		final int kind;
		final EncounterMoment.Mesh mesh;
		byte[] texFaces;
		int[] tp, tm, tn;
		/** what it counts toward the buffer's size (let go with it once no frame kept has it: 11/21/2026) */
		long bytes;

		Shape(String key, int kind, EncounterMoment.Mesh mesh)
		{
			this.key = key;
			this.kind = kind;
			this.mesh = mesh;
		}
	}

	/** A model in one frame: its shape, its corners (whole units, the moment's axes), its faces' see-through-ness. */
	static final class Sample
	{
		final Shape shape;
		private final short[] xyz;
		final byte[] alpha;
		/** (11/28/2026) a graphic's: its pose and where it stands, its corners worked out only as the moment's built */
		private final GfxPose gfx;
		private final float gx, gy, gh;

		Sample(Shape shape, short[] xyz, byte[] alpha)
		{
			this.shape = shape;
			this.xyz = xyz;
			this.alpha = alpha;
			gfx = null;
			gx = gy = gh = 0;
		}

		Sample(Shape shape, GfxPose gfx, float x, float y, float h)
		{
			this.shape = shape;
			this.xyz = null;
			this.alpha = gfx.alpha;
			this.gfx = gfx;
			gx = x;
			gy = y;
			gh = h;
		}

		/** its corners (whole units, the moment's axes) */
		short[] xyz()
		{
			if (gfx == null)
			{
				return xyz;
			}
			int vc = gfx.vc;
			short[] out = new short[vc * 3];
			for (int v = 0; v < vc; v++)
			{
				out[v * 3] = EncounterMoment.Builder.unit(gx + gfx.x[v]);
				out[v * 3 + 1] = EncounterMoment.Builder.unit(-(gh + gfx.y[v]));
				out[v * 3 + 2] = EncounterMoment.Builder.unit(-(gy + gfx.z[v]));
			}
			return out;
		}
	}

	/** A ground item seen: its label, its tile's middle and ground (the moment's axes, whole units, not yet from the
	 *  origin), its pile's height. */
	static final class Item
	{
		String text, color;
		long value;
		int id, qty;
		int x, y, z, lift;
		/** the player's own (or their group's): TileItem's ownership, 12/05/2026 (Jace: at a mass Nex, everyone's drops
		 *  lie on the ground; the moment's picture names only the player's) */
		boolean own;
		/** the recording's tick it was first seen on the ground (12/06/2026, Jace, a UIM: the items he'd set down to
		 *  juggle his inventory were named beside Nex's drop): only what came at or after the moment's event is named */
		int since;
	}

	/** One frame: the cycle, the recording's tick, the camera, the models and the items. */
	static final class Frame
	{
		int cycle, tick;
		/** the map it was taken on: one more at each map load (11/21/2026: a moment never crosses one) */
		int epoch;
		float fx, fy;
		int yaw, pitch, zoom, h, ground;
		final List<Sample> samples = new ArrayList<>();
		final List<Item> items = new ArrayList<>();
		long bytes;
	}

	/** An item of loot (round three): its id, quantity, GE price and high alchemy value each, its name. */
	static final class Loot
	{
		final int id, qty;
		final long ge, ha;
		final String name;

		Loot(int id, int qty, long ge, long ha, String name)
		{
			this.id = id;
			this.qty = qty;
			this.ge = ge;
			this.ha = ha;
			this.name = name;
		}
	}

	/**
	 * The loot as the game showed it (11/21/2026, round three; Jace: no reward chest puts its loot on the ground, so the
	 * moment shows the window, not names over the chest): "reward" (a chest's or a boss's reward window, its interface
	 * and title) or "inventory" (a corpse looted: what came into the inventory); the items; and the window as the
	 * player's client drew it (a PNG of its box on the canvas, taken a few cycles after it opened), when it could be.
	 */
	static final class Window
	{
		final String kind, source;
		final int group;
		volatile String title;
		final List<Loot> items;
		volatile byte[] picture;
		volatile int pw, ph;

		Window(String kind, String source, int group, String title, List<Loot> items)
		{
			this.kind = kind;
			this.source = source;
			this.group = group;
			this.title = title;
			this.items = items;
		}
	}

	/**
	 * A still scene as it was taken (11/21/2026): its meshes, the map it was taken on, the tick and the plane, and how
	 * long the client's thread spent on it. Each anchor keeps its own (the kill's, the loot's, the last fall's, the
	 * pet's), each read on the map it happened on, so a moment's still scene is always the map its frames are from (Jace,
	 * 11/21/2026: "half of my poh and half of the moia arena": the fall's still scene used to be read as the recording
	 * ended, after he'd left the raid for his house).
	 */
	static final class Still
	{
		final List<EncounterMoment.Mesh> meshes;
		final int epoch, tick, plane;
		final long nanos;

		Still(List<EncounterMoment.Mesh> meshes, int epoch, int tick, int plane, long nanos)
		{
			this.meshes = meshes;
			this.epoch = epoch;
			this.tick = tick;
			this.plane = plane;
			this.nanos = nanos;
		}
	}

	/** Everything a moment is built from, handed to the moment thread. */
	static final class Taken
	{
		/** (11/21/2026) why there's no moment, when there can't be one: everything else is then unset */
		String none;
		/** (11/21/2026) the tick the stretch was cut at by a map load (-1: not cut), for the log */
		int cutFrom = -1, cutTo = -1;
		List<Frame> frames;
		List<EncounterMoment.Mesh> still;
		Map<Integer, int[]> textures;
		/** (tick, cycle) of each tick of the recording seen */
		List<int[]> clock;
		int from, to, anchor, killTick = -1, dropTick = -1, fallTick = -1, lootTick = -1;
		Window window;
		/** (round four) the pet: its message's tick, the tick it was seen (beside them or in the backpack; -1 not seen), how
		 *  it came ("follower", "backpack", "duplicate"), its name and its NPC or item id when known, its chat line */
		int petTick = -1, petSeenTick = -1, petNpc = -1, petItem = -1;
		String petKind, petName;
		Window petWindow;
		String why, npc;
		int plane;
		long clientNanos, stillNanos, bufferBytes;
		int framesTaken;
		/** (11/23/2026, for the log and the tests) about what the tracks would have held at 2 cycles a frame, what they
		 *  held as built, and how many times further apart the frames were taken for it (1: as ever) */
		long trackBytes, trackBytesBuilt;
		int spacing = 1, trackMost = EncounterMoment.TRACK_MOST;
		/** (11/26/2026) how many times it was made smaller for the client's memory (buildSmaller: 0, as ever) */
		int smaller;
		/** (12/06/2026) the fight's kind (its recording's name) and how many times CYCLES apart its frames were taken */
		String kind;
		int taken = 1;
	}

	/**
	 * (12/06/2026, Jace: "make everything in the ecosystem as efficient and optimal as possible") Frames taken as far apart
	 * as the last moment of the same kind of fight was built at. A Nex kill took a frame every 2 cycles for the whole
	 * fight (about 1 ms of the client's thread each: 3 s over a 2-minute kill) and held a 64 MB buffer, then built its
	 * moment from one frame in 8 of them (the tracks' budget, trackBudget): the other 7 were taken for nothing. So each
	 * kind's spacing is remembered (this client's run only), the next one's frames are taken that far apart from its
	 * start, and its build begins there. A build at that spacing with room to spare (its tracks under a quarter of the
	 * budget) halves it for the next, so a lighter scene comes back to every 2 cycles. The first of each kind is taken as
	 * ever.
	 */
	static final Map<String, Integer> SPACED = new ConcurrentHashMap<>();

	/** The spacing to take a kind's frames at (1: every CYCLES). */
	static int spacingFor(String kind)
	{
		Integer s = kind == null ? null : SPACED.get(kind);
		return s == null ? 1 : Math.max(1, Math.min(SPACING_MOST, s));
	}

	/** What a build of a kind at {@code taken} came to ({@code built} apart, its tracks {@code held} of {@code budget}). */
	static void learned(String kind, int taken, int built, long held, long budget)
	{
		if (kind == null)
		{
			return;
		}
		int next = built;
		if (built <= taken && held < budget / 4 && built > 1)
		{
			next = built / 2;
		}
		if (next <= 1)
		{
			SPACED.remove(kind);
		}
		else
		{
			SPACED.put(kind, Math.min(SPACING_MOST, next));
		}
	}

	private final Client client;
	private final Items items;
	private final boolean others;
	private final ArrayDeque<Frame> frames = new ArrayDeque<>();
	private final Map<String, Shape> shapes = new HashMap<>();
	private final Map<TileItem, Item> itemSeen = new IdentityHashMap<>();
	private final Map<Integer, int[]> textures = new HashMap<>();
	private final List<int[]> clock = new ArrayList<>();
	/** the still scenes taken at each anchor (11/21/2026), each on its own map */
	private Still stillKill, stillLoot, stillFall, stillPet;
	/** the map: one more at each load (Encounters says so as the client loads one; a frame whose scene base moved counts
	 *  too), and the base the last frame was taken on */
	private int epoch;
	private int baseX = Integer.MIN_VALUE, baseY = Integer.MIN_VALUE;
	private boolean baseInstance;
	private long bytes, clientNanos;
	private int framesTaken;
	private boolean anyFrame;
	private int lastCycle;
	/** (11/28/2026) the cycles until the next frame: CYCLES, or more after a frame that cost the client much (SHARE) */
	private int gap = CYCLES;
	/** (11/28/2026) a graphic's pose for its id and frame, taken from the client once (gfxPose), and the shape a graphic
	 *  of that look shares its faces with (one mesh for all of Yama's fire, not one a tile) */
	private final Map<Long, GfxPose> gfxPoses = new HashMap<>();
	private final Map<String, Shape> gfxLooks = new HashMap<>();
	private int tick;
	private int killTick = -1, dropTick = -1, deathTick = -1, hitTick = -1;
	private String killNpc;
	/** the loot (round three): its tick (the whole recording's), the window, where it came from */
	private int lootTick = -1;
	private Window window;
	/** the pet (round four): its message's tick, when it was seen, how it came, its name, ids, its chat line */
	private int petTick = -1, petSeenTick = -1, petNpc = -1, petItem = -1;
	private String petKind, petName;
	private Window petWindow;
	private final Map<String, Integer> dealt = new HashMap<>();
	/** (round eight) what was dealt on each map, for the fall's name: the boss of the room they fell in, not the raid's */
	private final Map<Integer, Map<String, Integer>> dealtOn = new HashMap<>();
	/** the map of the last death */
	private int deathEpoch = -1;
	private boolean full, warned;
	/** (11/26/2026) the still scene kept as the fight goes on (keepStill), and the player's tile when it was read */
	private Still stillKept;
	private int stillKeptX, stillKeptY;

	EncounterScene(Client client, Items items, boolean others)
	{
		this(client, items, others, null);
	}

	/** (12/06/2026) with the fight's kind, its frames taken as far apart as its last moment was built at (SPACED) */
	EncounterScene(Client client, Items items, boolean others, String kind)
	{
		this.client = client;
		this.items = items;
		this.others = others;
		this.kind = kind;
		this.spaced = spacingFor(kind);
		this.gap = CYCLES * spaced;
	}

	/** (12/06/2026) the fight's kind and how many times CYCLES apart its frames are taken (SPACED) */
	private final String kind;
	private final int spaced;

	// ---- told by the recorder (the client's thread)

	/** A tick of the recording: its number, and the cycle it came on. */
	void tick(int t)
	{
		tick = t;
		clock.add(new int[]{t, client.getGameCycle()});
		trim();
		sweep();
		keepStill();
	}

	/** (11/26/2026) ticks between the still scenes kept as the fight goes on; sooner (but not two ticks running) once the
	 *  player is this many tiles from where the last was read */
	static final int STILL_EVERY = 5, STILL_MOVED = 4, STILL_SOONEST = 2;

	/**
	 * The still scene kept as the fight goes on (11/26/2026; Vaerric's and SendTherapy's Nex, both teleported out with
	 * Nex alive: "the map it happened on was gone before its still scene was read"). A moment with no kill, loot, fall
	 * or pet is "round this tick", round the last hit, and its still scene was read only as the recording ended; one that
	 * ended on a teleport out, or anything that loads a map before the end, had none on the fight's map. So one is read
	 * every few ticks while recording (about a millisecond of the client's thread each, as a kill's is: the moments'
	 * stillMs), and the newest on a map is the moment's ground when nothing else read one there.
	 */
	private void keepStill()
	{
		try
		{
			Player me = client.getLocalPlayer();
			LocalPoint at = me == null ? null : me.getLocalLocation();
			if (at == null)
			{
				return;
			}
			int x = at.getSceneX(), y = at.getSceneY();
			if (!stillDue(stillKept == null ? -1 : stillKept.tick, stillKept == null ? -1 : stillKept.epoch, tick, epoch,
				Math.max(Math.abs(x - stillKeptX), Math.abs(y - stillKeptY))))
			{
				return;
			}
			Still s = takeStill();
			if (s != null)
			{
				stillKept = s;
				stillKeptX = x;
				stillKeptY = y;
			}
		}
		catch (RuntimeException e)
		{
			// (never the tick's undoing: the moment goes without it, as it did before)
			if (!warned)
			{
				warned = true;
				org.slf4j.LoggerFactory.getLogger(EncounterScene.class).warn("outside: the scene's ground couldn't be kept", e);
			}
		}
	}

	/** Whether the kept still scene is read again on tick {@code t}: none yet, or the last on another map, or
	 *  STILL_EVERY ticks old, or {@code moved} tiles from where it was read and STILL_SOONEST old. */
	static boolean stillDue(int lastTick, int lastMap, int t, int map, int moved)
	{
		return lastTick < 0 || lastMap != map || t - lastTick >= STILL_EVERY || moved >= STILL_MOVED && t - lastTick >= STILL_SOONEST;
	}

	/** A map's loading (11/21/2026; Encounters, as the client says LOADING): what's drawn after it is another map, which
	 *  a moment never mixes with this one. */
	void mapLoaded()
	{
		epoch++;
	}

	/** The kill (its count line, on the recording's tick {@code t}): the still scene is taken now. */
	void kill(int t, String npc)
	{
		if (killTick < 0)
		{
			killTick = t;
			killNpc = npc;
			stillKill = takeStill();
		}
	}

	/** The last of several bosses killed (11/22/2026: a Dagannoth King's brothers, fought together): the moment is its
	 *  kill, not the first one's; the still scene taken again, and its drop looked for anew. */
	void lastKill(int t, String npc)
	{
		killTick = t;
		killNpc = npc;
		dropTick = -1;
		stillKill = takeStill();
	}

	boolean killed()
	{
		return killTick >= 0;
	}

	boolean dropped()
	{
		return dropTick >= 0;
	}

	boolean looted()
	{
		return lootTick >= 0;
	}

	String killNpc()
	{
		return killNpc;
	}

	/** The loot (a chest's window, a corpse's): the moment is its opening; the still scene taken again here (a raid's
	 *  treasure room is another map from its last boss's). The first loot counts. ({@code at} and {@code plane}: where
	 *  it came from, kept by the loot line; the moment is centred as always on the camera's followed point.) */
	void loot(int t, Window w, LocalPoint at, int plane)
	{
		if (lootTick >= 0)
		{
			return;
		}
		lootTick = t;
		window = w;
		stillLoot = takeStill();
	}

	int killTick()
	{
		return killTick;
	}

	/** A pet's message (round four, 11/21/2026; Jace: "Pet rolls from bosses/raid loot chests are counted as moments,
	 *  correct?"): the moment then has the pet in it, with the chat line {@code w} as the game showed it. The first
	 *  counts. */
	void pet(int t, String kind, Window w)
	{
		if (petTick >= 0)
		{
			return;
		}
		petTick = t;
		petKind = kind;
		petWindow = w;
		stillPet = takeStill();
	}

	/** The pet seen: beside the player as a follower ({@code npc} its id) or come into the backpack ({@code item}). */
	void petSeen(int t, int npc, int item, String name)
	{
		if (petTick < 0 || petSeenTick >= 0)
		{
			return;
		}
		petSeenTick = t;
		petNpc = npc;
		petItem = item;
		if (name != null)
		{
			petName = name;
		}
	}

	/** The pet's name when the game said it some other way (the collection log's line, an untradeable drop's). */
	void petName(String name)
	{
		if (petTick >= 0 && petName == null && name != null)
		{
			petName = name;
		}
	}

	boolean petCame()
	{
		return petTick >= 0;
	}

	int petTick()
	{
		return petTick;
	}

	boolean petSeen()
	{
		return petSeenTick >= 0;
	}

	int petSeenTick()
	{
		return petSeenTick;
	}

	/** An item landed (not one there at the start): the first near the player from a tick before the kill on is the
	 *  drop. Returns whether it was. */
	boolean itemLanded(int t, TileItem item, LocalPoint at, int plane)
	{
		Player me = client.getLocalPlayer();
		if (killTick < 0 || dropTick >= 0 || t < killTick - 1 || t > killTick + DROP_WAIT || me == null || at == null)
		{
			return false;
		}
		LocalPoint p = me.getLocalLocation();
		if (p == null || plane != me.getWorldLocation().getPlane()
			|| !ourDrop(item != null ? ownership(item) : TileItem.OWNERSHIP_NONE, at.getX() - p.getX(), at.getY() - p.getY()))
		{
			return false;
		}
		dropTick = t;
		return true;
	}

	/**
	 * Whether an item landing {@code dx}, {@code dy} (local units) from the player is their drop (12/06/2026, ghillie's
	 * mass Nex kc 452: another player's bolts, a tile off, were taken for it, and the moment was held before his own drop
	 * landed): never another's; the player's own (or their group's) within 12 tiles; one the client can't say whose only
	 * on the player's tile or the next.
	 */
	static boolean ourDrop(int ownership, int dx, int dy)
	{
		if (ownership == TileItem.OWNERSHIP_OTHER)
		{
			return false;
		}
		int reach = ownership == TileItem.OWNERSHIP_SELF || ownership == TileItem.OWNERSHIP_GROUP ? 12 : 1;
		return Math.abs(dx) <= reach * 128 && Math.abs(dy) <= reach * 128;
	}

	/** The subject died (the last death counts: 11/21/2026, the fall): the still scene taken now, in the place they fell
	 *  (a raid goes on after a death and a fall's moment is read later, after the respawn: 11/21/2026, round eight). */
	void died(int t)
	{
		deathTick = t;
		Still s = takeStill();
		deathEpoch = epoch;
		if (s != null)
		{
			stillFall = s;
		}
	}

	/** A hit in the fight; one of theirs on an NPC counts toward which is the boss (the most dealt), for the fall's name. */
	void hit(int t, String npc, int amount)
	{
		hitTick = t;
		if (npc != null && amount > 0)
		{
			dealt.merge(npc, amount, Integer::sum);
			dealtOn.computeIfAbsent(epoch, k -> new HashMap<>()).merge(npc, amount, Integer::sum);
		}
	}

	/** Whether the player dealt damage to an NPC of this name this recording (round four: a corpse's name). */
	boolean fought(String npc)
	{
		return npc != null && dealt.containsKey(npc);
	}

	private String boss()
	{
		return most(dealt);
	}

	private static String most(Map<String, Integer> dealt)
	{
		String best = null;
		for (Map.Entry<String, Integer> e : dealt.entrySet())
		{
			if (best == null || e.getValue() > dealt.get(best))
			{
				best = e.getKey();
			}
		}
		return best;
	}

	/** The boss of the room they fell in (round eight: Moia, not the raid's Ezekiel), else the whole recording's. */
	private String fallBoss()
	{
		Map<String, Integer> d = dealtOn.get(deathEpoch);
		String b = d == null ? null : most(d);
		return b != null ? b : boss();
	}

	/** Each client cycle: a frame every CYCLES. */
	void cycle()
	{
		int c = client.getGameCycle();
		if (anyFrame && c - lastCycle < gap)
		{
			return;
		}
		anyFrame = true;
		// (after the loot, frames only as far as its stretch reaches: nothing after it is the moment; round three. After
		// a kill they go on, the last few ticks rolling, since a chest or a corpse looted later is the moment then)
		if (lootTick >= 0 && tick > lootTick + STRETCH_MOST)
		{
			return;
		}
		lastCycle = c;
		long t0 = System.nanoTime();
		try
		{
			Frame f = frame(c);
			if (f != null)
			{
				frames.addLast(f);
				bytes += f.bytes;
				trim();
			}
		}
		catch (RuntimeException e)
		{
			// (a model the client hands over half made: this frame goes without it; the first said in the log)
			if (!warned)
			{
				warned = true;
				org.slf4j.LoggerFactory.getLogger(EncounterScene.class).warn("outside: a frame of the scene couldn't be taken", e);
			}
		}
		long took = System.nanoTime() - t0;
		clientNanos += took;
		framesTaken++;
		// (11/28/2026: a frame never takes more than about 1/SHARE of the client's time: one that cost more puts the next
		// further off, so a boss that fills the floor with graphics slows the moment's frames, never the game's)
		gap = Math.max(CYCLES * spaced, (int) Math.min(GAP_MOST, (took * SHARE + CYCLE_NANOS - 1) / CYCLE_NANOS));
	}

	/**
	 * The frames past what's needed go (round three: a kill, a death and the loot each keep their own stretch, from
	 * BEFORE ticks before to STRETCH_MOST after, and the last KEEP_TICKS ticks roll on, for a loot or a death still to
	 * come); past the size, the oldest unanchored first, then the newest stop coming.
	 */
	private void trim()
	{
		if (!frames.isEmpty())
		{
			java.util.Iterator<Frame> it = frames.iterator();
			while (it.hasNext())
			{
				Frame f = it.next();
				if (!kept(f.tick))
				{
					bytes -= f.bytes;
					it.remove();
				}
			}
		}
		if (bytes > bufferMost)
		{
			java.util.Iterator<Frame> it = frames.iterator();
			while (it.hasNext() && bytes > bufferMost && frames.size() > 1)
			{
				Frame f = it.next();
				if (!anchored(f.tick))
				{
					bytes -= f.bytes;
					it.remove();
				}
			}
			// (still over, every frame anchored: the lead-in before the newest anchor goes, oldest first, so what comes
			// after it, the drop, still has room. 12/05/2026, ghillie's mass Nex: the kill was known at the death a few
			// ticks late, the buffer was full of the six ticks before it, and no frame after it came, so the drop landing
			// two ticks later was never in the moment)
			int lead = Math.max(Math.max(killTick, deathTick), Math.max(lootTick, petTick));
			it = frames.iterator();
			while (it.hasNext() && bytes > bufferMost && frames.size() > 1)
			{
				Frame f = it.next();
				if (f.tick >= lead)
				{
					break;
				}
				bytes -= f.bytes;
				it.remove();
			}
			// (still over: the frames from it on thinned, every other one, so the stretch reaches on with fewer frames.
			// 12/06/2026, ghillie's mass Nex kc 451: the buffer was full nine ticks after the kill, and the drop, landing
			// then, was never in the moment)
			while (bytes > bufferMost && thin(lead))
			{
				// (each pass halves them)
			}
			if (bytes > bufferMost)
			{
				// (the anchors' own stretches fill it: the newest stop coming instead)
				full = true;
			}
		}
		else
		{
			full = false;
		}
		// (the clock keeps what the frames reach, and a little)
		while (clock.size() > 2 && !frames.isEmpty() && clock.get(1)[0] < frames.peekFirst().tick - 1)
		{
			clock.remove(0);
		}
	}

	/**
	 * The shapes no frame kept has any more, let go (11/21/2026, round eight). Every projectile and graphic is a shape of
	 * its own, and so is a player each time their gear or a graphic on them changes the model: kept for the whole
	 * recording they reached the buffer's size in a long raid (his 7,882-tick recording of three raids), after which no
	 * frame was taken at all and the chest's opening went up without a moment. Once a tick.
	 */
	private void sweep()
	{
		if (shapes.size() < 64)
		{
			return;
		}
		java.util.Set<Shape> used = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
		for (Frame f : frames)
		{
			for (Sample x : f.samples)
			{
				used.add(x.shape);
			}
		}
		java.util.Iterator<Shape> it = shapes.values().iterator();
		while (it.hasNext())
		{
			Shape sh = it.next();
			if (!used.contains(sh))
			{
				bytes -= sh.bytes;
				it.remove();
			}
		}
		if (bytes <= bufferMost)
		{
			full = false;
		}
	}

	/**
	 * Every other frame from {@code lead} on goes, the first and the newest kept; whether any went. A tick's frames go
	 * before whole ticks do.
	 */
	private boolean thin(int lead)
	{
		List<Frame> after = new ArrayList<>();
		for (Frame f : frames)
		{
			if (f.tick >= lead)
			{
				after.add(f);
			}
		}
		boolean any = false;
		for (int pass = 0; pass < 2 && !any; pass++)
		{
			for (int i = 1; i < after.size() - 1 && bytes > bufferMost; i += 2)
			{
				Frame f = after.get(i);
				// (the first pass only where the tick keeps another frame)
				if (pass == 1 || f.tick == after.get(i + 1).tick)
				{
					frames.remove(f);
					bytes -= f.bytes;
					any = true;
				}
			}
		}
		return any;
	}

		/** Whether a frame of tick {@code t} is within a kill's, a death's or the loot's stretch. */
	private boolean anchored(int t)
	{
		return near(t, killTick) || near(t, deathTick) || near(t, lootTick) || near(t, petTick);
	}

	private static boolean near(int t, int anchor)
	{
		return anchor >= 0 && t >= anchor - BEFORE && t <= anchor + STRETCH_MOST;
	}

	/** Whether a frame of tick {@code t} is kept: anchored, or among the last KEEP_TICKS ticks (until the loot's come). */
	private boolean kept(int t)
	{
		return anchored(t) || lootTick < 0 && t >= tick - KEEP_TICKS;
	}

	// ---- a frame (the client's thread)

	private Frame frame(int cycle)
	{
		WorldView wv = client.getTopLevelWorldView();
		Player me = client.getLocalPlayer();
		if (wv == null || me == null || me.getLocalLocation() == null || full)
		{
			return null;
		}
		noteBase(wv);
		Frame f = new Frame();
		f.cycle = cycle;
		f.tick = tick;
		f.epoch = epoch;
		f.fx = client.getCameraFocalPointX();
		f.fy = client.getCameraFocalPointZ();
		f.yaw = client.getCameraYaw();
		f.pitch = client.getCameraPitch();
		f.zoom = client.getVarcIntValue(client.isResized() ? VarClientID.CAMERA_ZOOM_BIG : VarClientID.CAMERA_ZOOM_SMALL);
		f.h = client.getViewportHeight();
		int plane = wv.getPlane();
		f.ground = Perspective.getTileHeight(client, new LocalPoint((int) f.fx, (int) f.fy, wv), plane);
		LocalPoint mine = me.getLocalLocation();
		int near = NEAR * 128;
		for (NPC npc : wv.npcs())
		{
			LocalPoint lp = npc.getLocalLocation();
			if (lp != null && close(lp, mine, near))
			{
				actor(f, "n" + npc.getIndex(), npc.getModel(), lp, plane, npc.getCurrentOrientation(), wv);
			}
		}
		for (Player p : wv.players())
		{
			if (p != me && !others)
			{
				continue;
			}
			LocalPoint lp = p.getLocalLocation();
			if (lp != null && close(lp, mine, near))
			{
				actor(f, "p" + p.getId(), p.getModel(), lp, plane, p.getCurrentOrientation(), wv);
			}
		}
		for (Projectile proj : client.getProjectiles())
		{
			if (proj.getSourceLevel() != plane || Math.abs(proj.getX() - mine.getX()) > near || Math.abs(proj.getY() - mine.getY()) > near)
			{
				continue;
			}
			place(f, "j" + System.identityHashCode(proj), EncounterMoment.KIND_PROJ, proj.getModel(), (float) proj.getX(),
				(float) proj.getY(), (float) proj.getZ(), proj.getOrientation());
		}
		for (GraphicsObject g : wv.getGraphicsObjects())
		{
			LocalPoint lp = g.getLocation();
			// (not before its start: the client draws a graphic only from its start cycle; Yama's fire wave is 514
			// tiles sent in one tick, each starting up to 735 cycles later, and every one was kept at once, 11/26/2026)
			if (g.finished() || lp == null || g.getLevel() != plane || !close(lp, mine, near) || client.getGameCycle() < g.getStartCycle())
			{
				continue;
			}
			placeGfx(f, "g" + System.identityHashCode(g), g, lp.getX(), lp.getY(), g.getZ());
		}
		// (the scene round the player: items on the ground, and objects that animate)
		Scene scene = wv.getScene();
		Tile[][][] tiles = scene.getTiles();
		int cx = mine.getSceneX(), cy = mine.getSceneY();
		for (int x = Math.max(0, cx - NEAR); x <= Math.min(tiles[plane].length - 1, cx + NEAR); x++)
		{
			for (int y = Math.max(0, cy - NEAR); y <= Math.min(tiles[plane][x].length - 1, cy + NEAR); y++)
			{
				Tile tile = tiles[plane][x][y];
				if (tile == null)
				{
					continue;
				}
				ItemLayer layer = tile.getItemLayer();
				List<TileItem> got = tile.getGroundItems();
				if (layer != null && got != null && !got.isEmpty())
				{
					// (the pile: the top three drawn as the client draws them, all at the layer's place raised by its height)
					Renderable[] drawn = {layer.getBottom(), layer.getMiddle(), layer.getTop()};
					for (Renderable r : drawn)
					{
						if (r instanceof TileItem)
						{
							place(f, "i" + System.identityHashCode(r), EncounterMoment.KIND_ITEM, r.getModel(), layer.getX(),
								layer.getY(), layer.getZ() - layer.getHeight(), 0);
						}
					}
					for (TileItem it : got)
					{
						Item seen = itemSeen.get(it);
						if (seen == null)
						{
							Object[] l = items.label(it.getId(), it.getQuantity());
							if (l == null)
							{
								continue;
							}
							seen = new Item();
							seen.text = (String) l[0];
							seen.color = (String) l[1];
							seen.value = (Long) l[2];
							seen.id = it.getId();
							seen.qty = it.getQuantity();
							seen.x = layer.getX();
							seen.y = -layer.getZ();
							seen.z = -layer.getY();
							seen.lift = layer.getHeight();
							seen.own = ownership(it) == TileItem.OWNERSHIP_SELF || ownership(it) == TileItem.OWNERSHIP_GROUP;
							seen.since = f.tick;
							itemSeen.put(it, seen);
						}
						f.items.add(seen);
					}
				}
				for (GameObject o : tile.getGameObjects())
				{
					if (o != null && o.getRenderable() instanceof DynamicObject && tile.getSceneLocation().equals(o.getSceneMinLocation()))
					{
						place(f, "o" + o.getHash(), EncounterMoment.KIND_OBJECT, o.getRenderable().getModel(), o.getX(), o.getY(), o.getZ(),
							o.getModelOrientation());
					}
				}
				WallObject w = tile.getWallObject();
				if (w != null && w.getRenderable1() instanceof DynamicObject)
				{
					place(f, "w" + w.getHash(), EncounterMoment.KIND_OBJECT, w.getRenderable1().getModel(), w.getX(), w.getY(), w.getZ(), 0);
				}
			}
		}
		return f;
	}

	/** An item's ownership as the client has it, NONE where it can't say. */
	private static int ownership(TileItem it)
	{
		try
		{
			return it.getOwnership();
		}
		catch (RuntimeException ex)
		{
			return TileItem.OWNERSHIP_NONE;
		}
	}

	/** A map load the recorder didn't see, as the scene's base moving (another instance, another place): another map all
	 *  the same (11/21/2026). */
	private void noteBase(WorldView wv)
	{
		boolean inst = wv.isInstance();
		if (wv.getBaseX() != baseX || wv.getBaseY() != baseY || inst != baseInstance)
		{
			if (baseX != Integer.MIN_VALUE)
			{
				epoch++;
			}
			baseX = wv.getBaseX();
			baseY = wv.getBaseY();
			baseInstance = inst;
		}
	}

	private static boolean close(LocalPoint a, LocalPoint b, int near)
	{
		return Math.abs(a.getX() - b.getX()) <= near && Math.abs(a.getY() - b.getY()) <= near;
	}

	private void actor(Frame f, String key, Model m, LocalPoint lp, int plane, int orientation, WorldView wv)
	{
		if (m == null)
		{
			return;
		}
		int h = Perspective.getTileHeight(client, lp, plane);
		place(f, key, EncounterMoment.KIND_ACTOR, m, lp.getX(), lp.getY(), h, orientation);
	}

	/**
	 * A model as Model's own drawing places it: each corner turned by the orientation (x' = z sin + x cos, z' = z cos -
	 * x sin, the client's 2048 a turn), then at (x, height, y) in the scene; written in the moment's axes (x east, y up,
	 * z south) as whole units.
	 */
	private void place(Frame f, String key, int kind, Model m, float x, float y, float h, int orientation)
	{
		if (m == null || m.getFaceCount() == 0 || m.getVerticesCount() == 0)
		{
			return;
		}
		int fc = m.getFaceCount(), vc = m.getVerticesCount();
		int[] c1 = m.getFaceColors1();
		int hash = fc * 31 + vc;
		for (int i = 0; i < fc; i += Math.max(1, fc / 16))
		{
			hash = hash * 31 + c1[i];
		}
		String sk = key + "#" + fc + ":" + vc + ":" + hash;
		Shape s = shapes.get(sk);
		if (s == null)
		{
			s = shape(sk, kind, m, fc);
			shapes.put(sk, s);
		}
		float[] vx = m.getVerticesX(), vy = m.getVerticesY(), vz = m.getVerticesZ();
		short[] xyz = new short[vc * 3];
		double sin = 0, cos = 1;
		if (orientation != 0)
		{
			sin = Perspective.SINE[orientation & 2047] / 65536.0;
			cos = Perspective.COSINE[orientation & 2047] / 65536.0;
		}
		for (int v = 0; v < vc; v++)
		{
			double px = vx[v], pz = vz[v];
			if (orientation != 0)
			{
				double t = pz * sin + px * cos;
				pz = pz * cos - px * sin;
				px = t;
			}
			xyz[v * 3] = EncounterMoment.Builder.unit(x + px);
			xyz[v * 3 + 1] = EncounterMoment.Builder.unit(-(h + vy[v]));
			xyz[v * 3 + 2] = EncounterMoment.Builder.unit(-(y + pz));
		}
		byte[] tr = m.getFaceTransparencies();
		byte[] alpha = tr == null ? null : java.util.Arrays.copyOf(tr, fc);
		f.samples.add(new Sample(s, xyz, alpha));
		f.bytes += 48 + xyz.length * 2L + (alpha == null ? 0 : fc);
	}

	/**
	 * A graphic placed (11/28/2026): as place, from its pose for its id and frame (taken from the client the first time
	 * it's seen), its shape sharing the faces of every graphic of the same look. Yama's fire wave is two graphics on each
	 * of 514 tiles: each one's model asked for every frame, 25 a second, and a mesh kept for each, took the client to 4
	 * frames a second and filled the buffer.
	 */
	private void placeGfx(Frame f, String key, GraphicsObject g, float x, float y, float h)
	{
		GfxPose p = gfxPose(g);
		if (p == null)
		{
			return;
		}
		String sk = key + "#" + p.fc + ":" + p.vc + ":" + p.hash;
		Shape s = shapes.get(sk);
		if (s == null)
		{
			Shape look = gfxLooks.get(p.look);
			if (look == null)
			{
				Model m = g.getModel();
				if (m == null || m.getFaceCount() != p.fc || m.getVerticesCount() != p.vc)
				{
					return;
				}
				look = shape(p.look, EncounterMoment.KIND_GFX, m, p.fc);
				gfxLooks.put(p.look, look);
			}
			s = new Shape(sk, EncounterMoment.KIND_GFX, look.mesh);
			s.texFaces = look.texFaces;
			s.tp = look.tp;
			s.tm = look.tm;
			s.tn = look.tn;
			s.bytes = 64;
			bytes += s.bytes;
			shapes.put(sk, s);
		}
		// (its corners only as the moment's built, off the client's thread: a frame holds where it stands, not 1,028 copies)
		f.samples.add(new Sample(s, p, x, y, h));
		f.bytes += 64;
	}

	/** A graphic's pose for its id and frame: kept from the first time it's seen (null: the client has no model for it) */
	private GfxPose gfxPose(GraphicsObject g)
	{
		long k = ((long) g.getId() << 32) | (g.getAnimationFrame() & 0xffffffffL);
		GfxPose p = gfxPoses.get(k);
		if (p != null)
		{
			return p;
		}
		Model m = g.getModel();
		if (m == null || m.getFaceCount() == 0 || m.getVerticesCount() == 0)
		{
			return null;
		}
		int fc = m.getFaceCount(), vc = m.getVerticesCount();
		int[] c1 = m.getFaceColors1();
		int hash = fc * 31 + vc;
		for (int i = 0; i < fc; i += Math.max(1, fc / 16))
		{
			hash = hash * 31 + c1[i];
		}
		byte[] tr = m.getFaceTransparencies();
		p = new GfxPose(fc, vc, hash, java.util.Arrays.copyOf(m.getVerticesX(), vc), java.util.Arrays.copyOf(m.getVerticesY(), vc),
			java.util.Arrays.copyOf(m.getVerticesZ(), vc), tr == null ? null : java.util.Arrays.copyOf(tr, fc),
			"G" + g.getId() + "#" + fc + ":" + vc + ":" + hash);
		if (gfxPoses.size() >= GFX_POSES_MOST)
		{
			gfxPoses.clear();
		}
		gfxPoses.put(k, p);
		return p;
	}

	private Shape shape(String key, int kind, Model m, int fc)
	{
		EncounterMoment.Mesh mesh = new EncounterMoment.Mesh();
		mesh.fa = java.util.Arrays.copyOf(m.getFaceIndices1(), fc);
		mesh.fb = java.util.Arrays.copyOf(m.getFaceIndices2(), fc);
		mesh.fc = java.util.Arrays.copyOf(m.getFaceIndices3(), fc);
		mesh.c1 = java.util.Arrays.copyOf(m.getFaceColors1(), fc);
		mesh.c2 = java.util.Arrays.copyOf(m.getFaceColors2(), fc);
		mesh.c3 = java.util.Arrays.copyOf(m.getFaceColors3(), fc);
		short[] t = m.getFaceTextures();
		mesh.tex = t == null ? null : java.util.Arrays.copyOf(t, fc);
		mesh.cls = EncounterMoment.KIND_CLASS[kind];
		Shape s = new Shape(key, kind, mesh);
		if (mesh.tex != null)
		{
			byte[] tf = m.getTextureFaces();
			s.texFaces = tf == null ? null : java.util.Arrays.copyOf(tf, fc);
			s.tp = m.getTexIndices1() == null ? null : m.getTexIndices1().clone();
			s.tm = m.getTexIndices2() == null ? null : m.getTexIndices2().clone();
			s.tn = m.getTexIndices3() == null ? null : m.getTexIndices3().clone();
			for (short id : mesh.tex)
			{
				texture(id);
			}
		}
		s.bytes = fc * 26L;
		bytes += s.bytes;
		return s;
	}

	/** A texture's pixels, kept once (the client's thread: the provider loads it if it hasn't). */
	private void texture(int id)
	{
		if (id < 0 || textures.containsKey(id))
		{
			return;
		}
		TextureProvider tp = client.getTextureProvider();
		int[] px = null;
		if (tp != null)
		{
			Texture[] all = tp.getTextures();
			if (all != null && id < all.length && all[id] != null && all[id].isLoaded())
			{
				px = all[id].getPixels();
			}
			if (px == null)
			{
				px = tp.load(id);
			}
		}
		textures.put(id, px == null ? new int[0] : px.clone());
	}

	// ---- the still scene (the client's thread, once)

	/** The ground and the still objects within reach of the player, on their plane and those under it, on the map they're
	 *  on now; null when there's no scene to read. */
	Still takeStill()
	{
		long t0 = System.nanoTime();
		WorldView wv = client.getTopLevelWorldView();
		Player me = client.getLocalPlayer();
		if (wv == null || me == null || me.getLocalLocation() == null)
		{
			return null;
		}
		noteBase(wv);
		Scene scene = wv.getScene();
		Tile[][][] tiles = scene.getTiles();
		// (the world view's heights, the plain scene's size as the tiles are: the Scene's own are the extended scene's, 40
		// tiles further each way, so every painted tile took the height of the one 40 west and south of it, a ground
		// floating under the real one in any moment off flat ground; 11/22/2026, ur_neat's Chambers of Xeric)
		int[][][] heights = wv.getTileHeights();
		int plane = wv.getPlane();
		LocalPoint mine = me.getLocalLocation();
		int cx = mine.getSceneX(), cy = mine.getSceneY(), r = EncounterMoment.REACH + 2;
		List<EncounterMoment.Mesh> out = new ArrayList<>();
		for (int z = 0; z <= plane; z++)
		{
			for (int x = Math.max(0, cx - r); x <= Math.min(tiles[z].length - 1, cx + r); x++)
			{
				for (int y = Math.max(0, cy - r); y <= Math.min(tiles[z][x].length - 1, cy + r); y++)
				{
					Tile tile = tiles[z][x][y];
					if (tile == null)
					{
						continue;
					}
					// (its floor at its render level's heights, and under a bridge the tile below it too, as RuneLite's GPU
					// plugin draws them (SceneUploader's uploadZoneTile): a bridged tile is the level above moved down, its
					// heights that level's, and the floor seen there is often the one below, which wasn't drawn at all; 11/25/2026,
					// fastlars's Leviathan: the raised rock round the player a hole, the player's tile one of those)
					floor(out, tile, x, y, heights);
					objects(out, tile);
					// (and the bridge's lower tile's objects: the client draws the tile it hangs under the bridge whole, its
					// objects not in the scene's tiles at all; the Nylocas room's web, the Leviathan's plateau; as the
					// recording writes them since 11/26/2026, Encounters' "below")
					if (tile.getBridge() != null)
					{
						floor(out, tile.getBridge(), x, y, heights);
						objects(out, tile.getBridge());
					}
				}
			}
		}
		return out.isEmpty() ? null : new Still(out, epoch, tick, plane, System.nanoTime() - t0);
	}

	/** A tile's still objects: its walls, wall decorations, ground object and the game objects whose corner it is. */
	private void objects(List<EncounterMoment.Mesh> out, Tile tile)
	{
		WallObject w = tile.getWallObject();
		if (w != null)
		{
			scenery(out, w.getRenderable1(), w.getX(), w.getY(), w.getZ(), 0);
			scenery(out, w.getRenderable2(), w.getX(), w.getY(), w.getZ(), 0);
		}
		DecorativeObject d = tile.getDecorativeObject();
		if (d != null)
		{
			scenery(out, d.getRenderable(), d.getX() + d.getXOffset(), d.getY() + d.getYOffset(), d.getZ(), 0);
			scenery(out, d.getRenderable2(), d.getX() + d.getXOffset2(), d.getY() + d.getYOffset2(), d.getZ(), 0);
		}
		GroundObject g = tile.getGroundObject();
		if (g != null)
		{
			scenery(out, g.getRenderable(), g.getX(), g.getY(), g.getZ(), 0);
		}
		for (GameObject o : tile.getGameObjects())
		{
			if (o != null && tile.getSceneLocation().equals(o.getSceneMinLocation()))
			{
				scenery(out, o.getRenderable(), o.getX(), o.getY(), o.getZ(), o.getModelOrientation());
			}
		}
	}

	/** A still object's model (an animated one is a frame's, not the still scene's), placed as the scene draws it. */
	private void scenery(List<EncounterMoment.Mesh> out, Renderable r, int x, int y, int h, int orientation)
	{
		if (!(r instanceof Model))
		{
			return;
		}
		Model m = (Model) r;
		int fc = m.getFaceCount(), vc = m.getVerticesCount();
		if (fc == 0 || vc == 0)
		{
			return;
		}
		EncounterMoment.Mesh mesh = new EncounterMoment.Mesh();
		float[] vx = m.getVerticesX(), vy = m.getVerticesY(), vz = m.getVerticesZ();
		mesh.x = new float[vc];
		mesh.y = new float[vc];
		mesh.z = new float[vc];
		double sin = 0, cos = 1;
		if (orientation != 0)
		{
			sin = Perspective.SINE[orientation & 2047] / 65536.0;
			cos = Perspective.COSINE[orientation & 2047] / 65536.0;
		}
		for (int v = 0; v < vc; v++)
		{
			double px = vx[v], pz = vz[v];
			if (orientation != 0)
			{
				double t = pz * sin + px * cos;
				pz = pz * cos - px * sin;
				px = t;
			}
			mesh.x[v] = (float) (x + px);
			mesh.y[v] = -(h + vy[v]);
			mesh.z[v] = (float) -(y + pz);
		}
		// (the scene's own still models don't change: their faces and colours are read as they are, off this thread)
		mesh.fa = m.getFaceIndices1();
		mesh.fb = m.getFaceIndices2();
		mesh.fc = m.getFaceIndices3();
		if (mesh.fa.length != fc)
		{
			mesh.fa = java.util.Arrays.copyOf(mesh.fa, fc);
			mesh.fb = java.util.Arrays.copyOf(mesh.fb, fc);
			mesh.fc = java.util.Arrays.copyOf(mesh.fc, fc);
		}
		mesh.c1 = m.getFaceColors1();
		mesh.c2 = m.getFaceColors2();
		mesh.c3 = m.getFaceColors3();
		mesh.alpha = m.getFaceTransparencies();
		short[] t = m.getFaceTextures();
		mesh.tex = t;
		if (t != null)
		{
			for (int f = 0; f < fc; f++)
			{
				texture(t[f]);
			}
			mesh.uv = EncounterMoment.uvs(mesh.x, mesh.y, mesh.z, mesh.fa, mesh.fb, mesh.fc, t, m.getTextureFaces(),
				m.getTexIndices1(), m.getTexIndices2(), m.getTexIndices3());
		}
		mesh.cls = 1;
		mesh.world = true;
		out.add(mesh);
	}

	/** A tile's paint: two faces over its four corners (north-east, north-west, south-east; south-west, south-east,
	 *  north-west), each corner its own lit colour; none where the client draws none (12345678). */
	/** A tile's floor, its paint or its model, at its render level's heights (the client's and the GPU plugin's way). */
	private void floor(List<EncounterMoment.Mesh> out, Tile tile, int x, int y, int[][][] heights)
	{
		SceneTilePaint paint = tile.getSceneTilePaint();
		if (paint != null)
		{
			int level = Math.max(0, Math.min(heights.length - 1, tile.getRenderLevel()));
			EncounterMoment.Mesh m = paint(paint, x, y, heights[level]);
			if (m != null)
			{
				out.add(m);
			}
		}
		SceneTileModel tm = tile.getSceneTileModel();
		if (tm != null)
		{
			EncounterMoment.Mesh m = tileModel(tm, x, y);
			if (m != null)
			{
				out.add(m);
			}
		}
	}

	private EncounterMoment.Mesh paint(SceneTilePaint p, int x, int y, int[][] heights)
	{
		if (p.getNeColor() == 12345678 || x + 1 >= heights.length || y + 1 >= heights[x].length)
		{
			return null;
		}
		EncounterMoment.Mesh m = new EncounterMoment.Mesh();
		int lx = x * 128, ly = y * 128;
		// (corners: south-west, south-east, north-east, north-west)
		m.x = new float[]{lx, lx + 128, lx + 128, lx};
		m.z = new float[]{-ly, -ly, -(ly + 128), -(ly + 128)};
		m.y = new float[]{-heights[x][y], -heights[x + 1][y], -heights[x + 1][y + 1], -heights[x][y + 1]};
		m.fa = new int[]{2, 0};
		m.fb = new int[]{3, 1};
		m.fc = new int[]{1, 3};
		m.c1 = new int[]{p.getNeColor(), p.getSwColor()};
		m.c2 = new int[]{p.getNwColor(), p.getSeColor()};
		m.c3 = new int[]{p.getSeColor(), p.getNwColor()};
		if (p.getTexture() >= 0)
		{
			m.tex = new short[]{(short) p.getTexture(), (short) p.getTexture()};
			m.uv = new float[]{1, 1, 0, 1, 1, 0, 0, 0, 1, 0, 0, 1};
			texture(p.getTexture());
		}
		m.cls = 0;
		m.terrain = true;
		m.world = true;
		return m;
	}

	/** A tile's model (a shaped tile: its overlay's corner cut, a slope's faces), its faces as the client keeps them. */
	private EncounterMoment.Mesh tileModel(SceneTileModel t, int x, int y)
	{
		int[] vx = t.getVertexX(), vy = t.getVertexY(), vz = t.getVertexZ();
		int[] fx = t.getFaceX(), fy = t.getFaceY(), fz = t.getFaceZ();
		int[] ca = t.getTriangleColorA(), cb = t.getTriangleColorB(), cc = t.getTriangleColorC();
		int[] tex = t.getTriangleTextureId();
		if (vx == null || fx == null || ca == null)
		{
			return null;
		}
		int faces = 0;
		for (int f = 0; f < fx.length; f++)
		{
			faces += ca[f] == 12345678 ? 0 : 1;
		}
		if (faces == 0)
		{
			return null;
		}
		EncounterMoment.Mesh m = new EncounterMoment.Mesh();
		m.x = new float[vx.length];
		m.y = new float[vx.length];
		m.z = new float[vx.length];
		for (int v = 0; v < vx.length; v++)
		{
			m.x[v] = vx[v];
			m.y[v] = -vy[v];
			m.z[v] = -vz[v];
		}
		m.fa = new int[faces];
		m.fb = new int[faces];
		m.fc = new int[faces];
		m.c1 = new int[faces];
		m.c2 = new int[faces];
		m.c3 = new int[faces];
		boolean textured = false;
		if (tex != null)
		{
			for (int f = 0; f < fx.length; f++)
			{
				textured |= ca[f] != 12345678 && tex[f] >= 0;
			}
		}
		m.tex = textured ? new short[faces] : null;
		m.uv = textured ? new float[faces * 6] : null;
		for (int f = 0, k = 0; f < fx.length; f++)
		{
			if (ca[f] == 12345678)
			{
				continue;
			}
			m.fa[k] = fx[f];
			m.fb[k] = fy[f];
			m.fc[k] = fz[f];
			m.c1[k] = ca[f];
			m.c2[k] = cb[f];
			m.c3[k] = cc[f];
			if (textured)
			{
				m.tex[k] = (short) tex[f];
				if (tex[f] >= 0)
				{
					texture(tex[f]);
					int[] cs = {fx[f], fy[f], fz[f]};
					for (int q = 0; q < 3; q++)
					{
						m.uv[k * 6 + q * 2] = (vx[cs[q]] - x * 128) / 128f;
						m.uv[k * 6 + q * 2 + 1] = (vz[cs[q]] - y * 128) / 128f;
					}
				}
			}
			k++;
		}
		m.cls = 0;
		m.terrain = true;
		m.world = true;
		return m;
	}

	// ---- the end: what's been taken, chosen for the stretch (the client's thread), then built (the moment thread)

	/** A Taken that says why there's no moment (11/21/2026: the upload says so, and the page makes one when it can). */
	static Taken none(String why)
	{
		Taken t = new Taken();
		t.none = why;
		return t;
	}

	/** The recording's ended at tick {@code last}: the stretch chosen, cut to the map its anchor's on, its still scene
	 *  the one taken on that map, everything handed over. When there's nothing to make a moment of, a Taken with only
	 *  {@code none}, why. */
	Taken finish(int last)
	{
		if (frames.isEmpty())
		{
			return none(full ? "the scene's buffer was full" : "no frame of the scene was kept");
		}
		Taken t = new Taken();
		t.kind = kind;
		t.taken = spaced;
		if (lootTick >= 0 && "destroyed".equals(window.kind))
		{
			// a corpse destroyed for a better chance at the pet (round four, 11/21/2026: Araxxor's "Destroy"): no loot, so
			// the kill and the destroying, 6 ticks before the kill to 5 after the corpse went, when that's within a
			// stretch; else the destroying alone, held on the corpse going
			t.to = lootTick + AFTER;
			t.from = killTick >= 0 && t.to - (killTick - BEFORE) <= STRETCH_MOST ? killTick - BEFORE : lootTick - BEFORE;
			t.anchor = lootTick;
			t.killTick = killTick >= 0 && killTick >= t.from ? killTick : -1;
			String done = "Sacrifice".equals(window.title) ? "the corpse sacrificed" : "the corpse destroyed";
			t.why = t.killTick >= 0 ? "the kill and " + done : done;
			t.lootTick = lootTick;
			t.window = window;
			t.npc = killNpc != null ? killNpc : boss();
		}
		else if (lootTick >= 0)
		{
			// the chest's opening (round three): the player at the chest, its animation and the loot's window, 6 ticks
			// before the loot came to 8 after, held a tick in, the window laid over from its frame
			t.from = lootTick - BEFORE;
			t.to = lootTick + CHEST_AFTER;
			t.anchor = lootTick + 1;
			t.why = "inventory".equals(window.kind) ? "the loot" : "the chest";
			t.lootTick = lootTick;
			t.window = window;
			t.killTick = killTick >= 0 && killTick >= t.from ? killTick : -1;
			t.npc = killNpc != null ? killNpc : boss();
		}
		else if (deathTick >= 0 && (killTick < 0 || killTick < deathTick))
		{
			// the subject's fall (11/21/2026, Jace: "What is the moment on an encounter when the subject dies rather than
			// boss?"; moment.js's stretchFor): their last death, unless the boss died after it (a raid's team finishing it):
			// 6 ticks before it to 5 after, held a tick in
			t.from = deathTick - BEFORE;
			t.to = deathTick + AFTER;
			t.anchor = deathTick + 1;
			t.why = "the fall";
			t.fallTick = deathTick;
			t.npc = fallBoss();
		}
		else if (killTick >= 0)
		{
			t.from = killTick - BEFORE;
			t.to = dropTick >= 0 ? Math.max(killTick + AFTER, dropTick + AFTER) : killTick + AFTER;
			t.anchor = dropTick >= 0 ? dropTick + 1 : killTick;
			t.why = dropTick >= 0 ? "the kill and its drop" : "the kill";
			t.killTick = killTick;
			t.dropTick = dropTick;
			t.npc = killNpc != null ? killNpc : boss();
		}
		else
		{
			int at = hitTick >= 0 && hitTick >= last - KEEP_TICKS ? hitTick : last;
			t.from = at - 4;
			t.to = at + 4;
			t.anchor = at;
			t.why = "round this tick";
		}
		if (petTick >= 0)
		{
			withPet(t);
		}
		int first = frames.peekFirst().tick, end = Math.min(last, frames.peekLast().tick);
		t.from = Math.max(first, t.from);
		t.to = Math.min(end, t.to);
		if (t.to - t.from > STRETCH_MOST)
		{
			t.from = t.to - STRETCH_MOST;
		}
		t.anchor = Math.max(t.from, Math.min(t.to, t.anchor));
		if (t.to < t.from)
		{
			return none("the stretch's frames weren't kept");
		}
		// (11/21/2026, round eight: never across a map load. The stretch is cut where the map changed, the side with the
		// anchor kept; Jace's raid falls had the arena's last seconds and his house's ground in one moment)
		int[] ticks = new int[frames.size()], epochs = new int[frames.size()];
		int i = 0;
		for (Frame f : frames)
		{
			ticks[i] = f.tick;
			epochs[i++] = f.epoch;
		}
		int[] cut = cutToMap(ticks, epochs, t.from, t.to, t.anchor);
		if (cut == null)
		{
			return none("the stretch's frames weren't kept");
		}
		if (cut[0] != t.from || cut[1] != t.to)
		{
			t.cutFrom = cut[0];
			t.cutTo = cut[1];
		}
		t.from = cut[0];
		t.to = cut[1];
		t.anchor = cut[2];
		int map = cut[3];
		List<Frame> kept = new ArrayList<>();
		for (Frame f : frames)
		{
			if (f.tick >= t.from && f.tick <= t.to && f.epoch == map)
			{
				kept.add(f);
			}
		}
		// (the still scene: the anchor's own, else any taken on the same map, else the map now if it's still that one, else
		// the one kept as the fight went on, if it's that map's: a teleport out after the last hit, 11/26/2026)
		Still own = t.lootTick >= 0 ? stillLoot : t.fallTick >= 0 && "the fall".equals(t.why) ? stillFall
			: t.killTick >= 0 ? stillKill : "the pet".equals(t.why) ? stillPet : null;
		Still st = pickStill(map, own, stillLoot, stillFall, stillKill, stillPet);
		if (st == null && map == epoch)
		{
			st = takeStill();
		}
		if (st == null)
		{
			st = pickStill(map, null, stillKept);
		}
		if (st == null || st.epoch != map)
		{
			return none("the map it happened on was gone before its still scene was read");
		}
		t.frames = kept;
		t.still = st.meshes;
		t.textures = new HashMap<>(textures);
		t.clock = new ArrayList<>(clock);
		t.plane = st.plane;
		t.clientNanos = clientNanos;
		t.stillNanos = st.nanos;
		t.bufferBytes = bytes;
		t.framesTaken = framesTaken;
		frames.clear();
		return t;
	}

	/** The still scene for map {@code map}: {@code own} (the anchor's) when it's on that map, else the first of the others
	 *  that is, else null. */
	static Still pickStill(int map, Still own, Still... others)
	{
		if (own != null && own.epoch == map)
		{
			return own;
		}
		for (Still s : others)
		{
			if (s != null && s.epoch == map)
			{
				return s;
			}
		}
		return null;
	}

	/**
	 * A stretch cut to one map (11/21/2026, round eight; moment.js's cutToMap the same): the frames' ticks and maps in the
	 * order taken, the stretch {@code from}..{@code to} and its {@code anchor}. The anchor's map is the map of the last
	 * frame at or before it (the first frame's when none is); the stretch keeps the ticks that map's frames span within
	 * it, the anchor held inside. Returns {from, to, anchor, map}, or null when no frame of it is in the stretch.
	 */
	static int[] cutToMap(int[] ticks, int[] maps, int from, int to, int anchor)
	{
		if (ticks.length == 0)
		{
			return null;
		}
		int a = -1;
		for (int i = 0; i < ticks.length; i++)
		{
			if (ticks[i] <= anchor && ticks[i] >= from)
			{
				a = i;
			}
		}
		if (a < 0)
		{
			for (int i = 0; i < ticks.length && a < 0; i++)
			{
				if (ticks[i] >= from && ticks[i] <= to)
				{
					a = i;
				}
			}
		}
		if (a < 0)
		{
			return null;
		}
		int map = maps[a], lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
		for (int i = 0; i < ticks.length; i++)
		{
			if (maps[i] == map && ticks[i] >= from && ticks[i] <= to)
			{
				lo = Math.min(lo, ticks[i]);
				hi = Math.max(hi, ticks[i]);
			}
		}
		return new int[]{lo, hi, Math.max(lo, Math.min(hi, anchor)), map};
	}

	/**
	 * The pet in the stretch (round four, 11/21/2026; Jace: a raid's pet is rolled as its chest opens, "you get a pet and
	 * loot, or just loot"; a boss's appears beside you as its loot lands, or goes into the backpack): the pet joins the
	 * stretch it came with (the chest, the kill and its drop, the loot, the fall), which runs on to 5 ticks after the pet
	 * was seen, held a tick after it was; a pet far from any of those (or with none) is the moment by itself, its message
	 * 6 ticks in. Above everything else: a stretch too long for both keeps the pet.
	 */
	private void withPet(Taken t)
	{
		int seen = petSeenTick >= 0 ? petSeenTick : petTick;
		int pf = petTick - BEFORE, pt = seen + PET_AFTER;
		int from = Math.min(t.from, pf), to = Math.max(t.to, pt);
		boolean based = !"round this tick".equals(t.why);
		if (based && pt >= t.from - BEFORE && pf <= t.to + BEFORE && to - from <= STRETCH_MOST)
		{
			t.from = from;
			t.to = to;
			t.why = andAPet(t.why);
		}
		else
		{
			t.from = pf;
			t.to = pt;
			t.why = "the pet";
			// (what else falls inside it stays named)
			t.killTick = t.killTick >= pf && t.killTick <= pt ? t.killTick : -1;
			t.dropTick = t.dropTick >= pf && t.dropTick <= pt ? t.dropTick : -1;
			t.fallTick = t.fallTick >= pf && t.fallTick <= pt ? t.fallTick : -1;
			if (t.lootTick < pf || t.lootTick > pt)
			{
				t.lootTick = -1;
				t.window = null;
			}
			if (t.npc == null)
			{
				t.npc = killNpc != null ? killNpc : boss();
			}
		}
		t.anchor = seen + 1;
		t.petTick = petTick;
		t.petSeenTick = petSeenTick;
		t.petKind = petKind;
		t.petName = petName;
		t.petNpc = petNpc;
		t.petItem = petItem;
		t.petWindow = petWindow;
	}

	/** "the kill and its drop" with a pet: "the kill, its drop and a pet"; "the chest": "the chest and a pet". */
	static String andAPet(String why)
	{
		if (why == null)
		{
			return "the pet";
		}
		int and = why.lastIndexOf(" and ");
		return (and < 0 ? why : why.substring(0, and) + "," + why.substring(and + 4)) + " and a pet";
	}

	/** The moment's file, made from what was taken (the moment thread). meta's fight, foes, label and at are the
	 *  recorder's; the rest is worked out here. Returns the gzipped file, at most EncounterMoment.MOST. */
	/**
	 * (11/23/2026, SaluteCFlagg's Doom of Mokhaiotl delves: eight of ten went up with "it couldn't be made: Java heap
	 * space") The most the moving models' tracks may hold while a moment's built, in bytes: TRACK_BUDGET, fixed. It was a
	 * third of what the client's Java had free, read through java.lang.management, which the Hub forbids (rsbfox on
	 * runelite/plugin-hub#21195), as it does Runtime's; so a budget that fits in a client's default memory beside the
	 * game's own share and the frames kept: 32 MB, as the file's raw copy is about as big again while it's written
	 * (checked at 768 MB with 300 MB held elsewhere and 20 to 60 large models: each made; 64 MB ran out at 30). An
	 * ordinary fight's tracks are far under it (the Giant Mole's 12.8 MB, a local world crowd of 120 NPCs 10.5 MB).
	 * A moment's tracks had been made whole, every model at 25 frames a second, and only then made smaller (fit): a
	 * delve's models over a stretch came to hundreds of MB beside the frames kept, and with the game's own share of the
	 * client's memory there wasn't that. Past the budget, the frames are taken further apart before the tracks are made,
	 * then each model's dots made fewer (fit's own two steps, "thin" and "sparse", taken first), so it never holds more;
	 * a moment that fits in what's free is made exactly as before (the tracks compress some fifty times over, so most
	 * that were too big to hold were never too big for the file).
	 */
	static long trackBudget()
	{
		return TRACK_BUDGET;
	}

	/** the most a moment's tracks hold while it's built */
	static final long TRACK_BUDGET = 32L << 20;
	/** the furthest apart a moment's frames are taken for its tracks' sake: 8 times (a frame every 16 cycles, 3 a second) */
	static final int SPACING_MOST = 8;

	/** The frames a moment's stretch is made of, at {@code cyc} cycles apart: each the newest taken at or before its
	 *  cycle; and each shape's runs of frames it's in, unbroken (one gone and back is a new run): {shape, first frame,
	 *  poses}, in order. */
	static final class Spaced
	{
		final int cyc, count;
		final Frame[] at;
		final List<Object[]> runs = new ArrayList<>();

		Spaced(List<Frame> fr, int c0, int c1, int cyc)
		{
			this.cyc = cyc;
			count = Math.max(1, Math.min(600 / (cyc / CYCLES), (c1 - c0) / cyc + 1));
			at = new Frame[count];
			for (int k = 0, q = 0; k < count; k++)
			{
				int want = c0 + k * cyc;
				while (q + 1 < fr.size() && fr.get(q + 1).cycle <= want)
				{
					q++;
				}
				at[k] = fr.get(q);
			}
			Map<Shape, int[]> open = new IdentityHashMap<>();
			Map<Shape, List<EncounterMoment.Pose>> poses = new IdentityHashMap<>();
			for (int k = 0; k < count; k++)
			{
				Map<Shape, Sample> here = new IdentityHashMap<>();
				for (Sample s : at[k].samples)
				{
					here.putIfAbsent(s.shape, s);
				}
				for (Map.Entry<Shape, Sample> en : here.entrySet())
				{
					Shape s = en.getKey();
					if (!open.containsKey(s))
					{
						open.put(s, new int[]{k});
						poses.put(s, new ArrayList<>());
					}
					poses.get(s).add(pose(en.getValue()));
				}
				for (Shape s : new ArrayList<>(open.keySet()))
				{
					if (!here.containsKey(s))
					{
						runs.add(new Object[]{s, open.remove(s)[0], poses.remove(s)});
					}
				}
			}
			for (Shape s : open.keySet())
			{
				runs.add(new Object[]{s, open.get(s)[0], poses.get(s)});
			}
			runs.sort((p, q) -> Integer.compare((Integer) p[1], (Integer) q[1]));
		}

		/** about what its tracks would hold (bytes): each run's dots (Builder.dotsAbout) times its frames, 6 bytes a dot
		 *  a frame and a bit of each for whether it shows */
		@SuppressWarnings("unchecked")
		long trackBytes(EncounterMoment.Builder b)
		{
			long sum = 0;
			for (Object[] r : runs)
			{
				Shape s = (Shape) r[0];
				List<EncounterMoment.Pose> ps = (List<EncounterMoment.Pose>) r[2];
				long n = b.dotsAbout(s.mesh, s.kind, ps);
				sum += n * ps.size() * 6 + ((n + 7) >> 3) * ps.size();
			}
			return sum;
		}
	}

	static byte[] build(Taken t, Map<String, Object> base, int seed) throws java.io.IOException
	{
		return buildSmaller(t, base, seed, null);
	}

	/**
	 * (11/26/2026; Vaerric's two Fractured Archive raids went up with "it couldn't be made: Java heap space", the same
	 * raids his teammate's client made moments of: a raid's chest at the end, its buffer full at 64 MB and its file some
	 * 30 MB before it's packed) The tries a moment is made in, each smaller than the last, so a client short of memory
	 * gets a smaller moment rather than none: as ever; the tracks an eighth of the budget and the still scene half its
	 * dots; the anchor's frame alone (its models standing still) with a quarter of the dots. A try that runs out of memory
	 * lets go of all it made, and the next begins.
	 */
	static final long[] TRY_BUDGET = {TRACK_BUDGET, TRACK_BUDGET / 8, TRACK_BUDGET / 8};
	static final int[] TRY_POINTS = {EncounterMoment.POINTS, EncounterMoment.POINTS / 2, EncounterMoment.POINTS / 4};

	/** The moment, made smaller each time the client's memory runs out (TRY_BUDGET); {@code outOfMemory}, for the
	 *  tests, the tries that run out as if it had (null: none). Throws the last try's OutOfMemoryError. */
	/** The tick from which an item on the ground is the moment's own (its drop, the chest's, the fall's): the kill's, else
	 *  the loot's, else the fall's; else any. What lay there before (the player's own items set down) is no one's drop. */
	static int cameFrom(Taken t)
	{
		// (a tick early: a frame drawn after the tick's packets, its items landed, but before its GameTick carries the tick
		// before; Jace's Nex kc 440, 12/06/2026: the drop and the count line on tick 183, the drop first seen on 182's
		// frame, and named for no one)
		int at = t.killTick >= 0 ? t.killTick : t.lootTick >= 0 ? t.lootTick : t.fallTick >= 0 ? t.fallTick : Integer.MIN_VALUE + 1;
		return at - 1;
	}

	static byte[] buildSmaller(Taken t, Map<String, Object> base, int seed, java.util.function.IntPredicate outOfMemory)
		throws java.io.IOException
	{
		OutOfMemoryError last = null;
		for (int k = 0; k < TRY_BUDGET.length; k++)
		{
			try
			{
				if (outOfMemory != null && outOfMemory.test(k))
				{
					throw new OutOfMemoryError("Java heap space");
				}
				t.smaller = k;
				return build(t, base, seed, TRY_BUDGET[k], TRY_POINTS[k], k == TRY_BUDGET.length - 1);
			}
			catch (OutOfMemoryError e)
			{
				last = e;
				org.slf4j.LoggerFactory.getLogger(EncounterScene.class).info("outside: a moment ran out of memory ({}); made smaller", k);
			}
		}
		throw last;
	}

	/** The moment, its tracks holding about {@code budget} bytes at most while it's built (trackBudget). */
	static byte[] build(Taken t, Map<String, Object> base, int seed, long budget) throws java.io.IOException
	{
		return build(t, base, seed, budget, EncounterMoment.POINTS, false);
	}

	/** The same, its still scene {@code points} dots, and with {@code one} only the anchor's frame (no motion). */
	static byte[] build(Taken t, Map<String, Object> base, int seed, long budget, int points, boolean one) throws java.io.IOException
	{
		List<Frame> fr = t.frames;
		// the frames on the moment's clock: frame k at cycle c0 + 2k, each the newest taken at or before it
		int c0 = cycleAt(t.clock, t.from, fr), c1 = cycleAt(t.clock, t.to + 1, fr) - 1;
		c0 = Math.max(c0, fr.get(0).cycle);
		c1 = Math.min(Math.max(c1, c0), fr.get(fr.size() - 1).cycle);
		if (one)
		{
			// (the anchor's frame alone: one frame, at the anchor's cycle)
			c0 = c1 = Math.max(c0, Math.min(c1, cycleAt(t.clock, t.anchor, fr)));
		}
		Spaced sp = new Spaced(fr, c0, c1, CYCLES * Math.max(1, t.taken));
		int ka = frameOf(cycleAt(t.clock, t.anchor, fr), c0, sp.count, sp.cyc);
		Frame anchor = sp.at[ka];
		// the origin: the camera's followed point at the anchor, on the ground under it
		double ox = anchor.fx, oz = -anchor.fy, oy = -anchor.ground;
		EncounterMoment.Builder b = new EncounterMoment.Builder(ox, oy, oz, id -> t.textures.get(id), seed);
		b.still(t.still, points);
		// (11/23/2026) the tracks no bigger than the budget: the frames taken further apart till they fit (trackBudget)
		long held = sp.trackBytes(b);
		t.trackBytes = held;
		while (held > budget && sp.cyc < CYCLES * SPACING_MOST && sp.count > 1)
		{
			sp = new Spaced(fr, c0, c1, sp.cyc * 2);
			held = sp.trackBytes(b);
		}
		// (and past the farthest apart, each model's dots fewer, in proportion, as fit's "sparse": 200 a model at the least)
		if (held > budget)
		{
			for (int k = 0; k < 6 && held > budget && b.trackMost > 200; k++)
			{
				b.trackMost = (int) Math.max(200, Math.floor(b.trackMost * (double) budget / held * 0.95));
				held = sp.trackBytes(b);
			}
		}
		t.trackBytesBuilt = held;
		t.trackMost = b.trackMost;
		t.spacing = sp.cyc / CYCLES;
		if (!one)
		{
			learned(t.kind, Math.max(1, t.taken), t.spacing, held, budget);
		}
		if (sp.cyc != CYCLES)
		{
			ka = frameOf(cycleAt(t.clock, t.anchor, fr), c0, sp.count, sp.cyc);
		}
		final int count = sp.count, cyc = sp.cyc;
		final Frame[] at = sp.at;
		List<Object[]> runs = sp.runs;
		for (Object[] r : runs)
		{
			Shape s = (Shape) r[0];
			@SuppressWarnings("unchecked")
			List<EncounterMoment.Pose> ps = (List<EncounterMoment.Pose>) r[2];
			EncounterMoment.Mesh m = s.mesh;
			if (m.tex != null && m.uv == null && !ps.isEmpty())
			{
				float[][] p0 = ps.get(0).floats();
				m.uv = EncounterMoment.uvs(p0[0], p0[1], p0[2], m.fa, m.fb, m.fc, m.tex, s.texFaces, s.tp, s.tm, s.tn);
			}
			b.track(m, s.kind, (Integer) r[1], ps);
		}
		// the items on the ground: a name each from when it came to when it went, and the beams over valuable piles
		List<Object> labels = new ArrayList<>(), beams = new ArrayList<>();
		Map<Item, Map<String, Object>> labelOf = new IdentityHashMap<>();
		Map<String, Map<String, Object>> beamOf = new HashMap<>();
		double reach = EncounterMoment.REACH * 128.0;
		int came = cameFrom(t);
		for (int k = 0; k < count; k++)
		{
			Map<String, Item> piles = new LinkedHashMap<>();
			for (Item it : at[k].items)
			{
				if (Math.hypot(it.x - ox, it.z - oz) > reach)
				{
					continue;
				}
				Map<String, Object> l = labelOf.get(it);
				if (l == null)
				{
					l = new LinkedHashMap<>();
					l.put("text", it.text);
					l.put("color", it.color);
					l.put("at", list(EncounterMoment.Builder.unit(it.x - ox), EncounterMoment.Builder.unit(it.y + it.lift + 20 - oy),
						EncounterMoment.Builder.unit(it.z - oz)));
					l.put("from", (double) k);
					l.put("to", (double) k + 1);
					l.put("id", (double) it.id);
					l.put("qty", (double) it.qty);
					l.put("value", (double) it.value);
					if (it.own && it.since >= came)
					{
						l.put("own", true);
					}
					labelOf.put(it, l);
					labels.add(l);
				}
				l.put("to", (double) k + 1);
				String pk = it.x + "," + it.z;
				Item best = piles.get(pk);
				if (best == null || best.value < it.value)
				{
					piles.put(pk, it);
				}
			}
			for (Map.Entry<String, Item> en : piles.entrySet())
			{
				Item it = en.getValue();
				if (it.value <= 1_000_000)
				{
					continue;
				}
				String color = tier(it.value);
				String bk = en.getKey() + "," + color;
				Map<String, Object> beam = beamOf.get(bk);
				if (beam == null || EncounterMoment.num(beam.get("to")) != k)
				{
					beam = new LinkedHashMap<>();
					beam.put("at", list(EncounterMoment.Builder.unit(it.x - ox), EncounterMoment.Builder.unit(it.y - oy),
						EncounterMoment.Builder.unit(it.z - oz)));
					beam.put("color", color);
					beam.put("from", (double) k);
					beam.put("to", (double) k + 1);
					beamOf.put(bk, beam);
					beams.add(beam);
				}
				else
				{
					beam.put("to", (double) k + 1);
				}
			}
		}
		// the meta (MOMENT-FORMAT.md): the recorder's, then the scene's
		Map<String, Object> meta = new LinkedHashMap<>();
		meta.put("kind", "outside-moment");
		meta.put("v", 2.0);
		meta.put("fight", base.get("fight"));
		meta.put("tick", (double) t.anchor);
		meta.put("cycle", (double) anchor.cycle);
		meta.put("foes", base.get("foes"));
		meta.put("label", base.get("label"));
		meta.put("at", base.get("at"));
		meta.put("made", (double) System.currentTimeMillis());
		meta.put("plane", (double) t.plane);
		meta.put("tile", list((double) Math.round(anchor.fx / 128.0), (double) Math.round(anchor.fy / 128.0)));
		Map<String, Object> cam = new LinkedHashMap<>();
		// (the client's camera angles as whole numbers are 16384 a turn since it moved to floats: camera.js; the replay's
		// are radians)
		cam.put("yaw", anchor.yaw * Math.PI * 2 / 16384);
		cam.put("pitch", anchor.pitch * Math.PI * 2 / 16384);
		cam.put("zoom", (double) (anchor.zoom > 0 ? anchor.zoom : 512));
		cam.put("H", (double) Math.max(1, anchor.h));
		meta.put("camera", cam);
		meta.put("grid", list((double) Math.floorMod((long) Math.round(ox) - 64, 128), (double) Math.floorMod((long) Math.round(oz) - 64, 128)));
		meta.put("spacing", b.spacing());
		meta.put("core", (double) EncounterMoment.CORE);
		meta.put("reach", (double) EncounterMoment.REACH);
		meta.put("count", (double) b.count);
		meta.put("frame", (double) ka);
		Map<String, Object> frames = new LinkedHashMap<>();
		frames.put("count", (double) count);
		frames.put("cycles", (double) cyc);
		frames.put("tick0", Math.round(tickAt(t.clock, c0) * 1000) / 1000.0);
		frames.put("cycle0", (double) c0);
		meta.put("frames", frames);
		Map<String, Object> stretch = new LinkedHashMap<>();
		stretch.put("from", (double) t.from);
		stretch.put("to", (double) t.to);
		meta.put("stretch", stretch);
		meta.put("why", t.why);
		if (t.killTick >= 0)
		{
			Map<String, Object> kill = new LinkedHashMap<>();
			kill.put("tick", (double) t.killTick);
			kill.put("frame", (double) frameOf(cycleAt(t.clock, t.killTick, fr), c0, count, cyc));
			kill.put("npc", t.npc);
			meta.put("kill", kill);
		}
		else
		{
			meta.put("kill", null);
		}
		if (t.fallTick >= 0)
		{
			Map<String, Object> fall = new LinkedHashMap<>();
			fall.put("tick", (double) t.fallTick);
			fall.put("frame", (double) frameOf(cycleAt(t.clock, t.fallTick, fr), c0, count, cyc));
			fall.put("npc", t.npc);
			meta.put("fall", fall);
		}
		else
		{
			meta.put("fall", null);
		}
		if (t.dropTick >= 0)
		{
			Map<String, Object> drop = new LinkedHashMap<>();
			drop.put("tick", (double) t.dropTick);
			drop.put("frame", (double) frameOf(cycleAt(t.clock, t.dropTick, fr), c0, count, cyc));
			meta.put("drop", drop);
		}
		else
		{
			meta.put("drop", null);
		}
		// (round three: the chest's opening, and its window as the game showed it, laid over from the loot's frame)
		Window w = t.window;
		byte[] picture = null;
		if (t.lootTick >= 0 && w != null)
		{
			int lf = frameOf(cycleAt(t.clock, t.lootTick, fr), c0, count, cyc);
			Map<String, Object> chest = new LinkedHashMap<>();
			chest.put("tick", (double) t.lootTick);
			chest.put("frame", (double) lf);
			chest.put("source", w.source);
			chest.put("kind", w.kind);
			meta.put("chest", chest);
		}
		else
		{
			meta.put("chest", null);
		}
		// (a corpse destroyed has no window: nothing came; round four)
		if (t.lootTick >= 0 && w != null && !"destroyed".equals(w.kind))
		{
			int lf = frameOf(cycleAt(t.clock, t.lootTick, fr), c0, count, cyc);
			Map<String, Object> win = new LinkedHashMap<>();
			win.put("kind", w.kind);
			win.put("source", w.source);
			win.put("group", w.group >= 0 ? (Object) (double) w.group : null);
			win.put("title", w.title);
			win.put("from", (double) lf);
			List<Object> its = new ArrayList<>();
			for (Loot l : w.items)
			{
				Map<String, Object> o = new LinkedHashMap<>();
				o.put("id", (double) l.id);
				o.put("qty", (double) l.qty);
				o.put("ge", (double) l.ge);
				o.put("ha", (double) l.ha);
				o.put("name", l.name);
				its.add(o);
			}
			win.put("items", its);
			byte[] png = w.picture;
			if (png != null && png.length > 0 && png.length <= PICTURE_MOST)
			{
				Map<String, Object> pic = new LinkedHashMap<>();
				pic.put("w", (double) w.pw);
				pic.put("h", (double) w.ph);
				pic.put("type", "image/png");
				win.put("picture", pic);
				picture = png;
			}
			meta.put("window", win);
		}
		else
		{
			meta.put("window", null);
		}
		// (round four, 11/21/2026: the pet, its message's frame, when it was seen, and its chat line as the game showed
		// it, the second picture block)
		byte[] chat = null;
		if (t.petTick >= 0)
		{
			Map<String, Object> pet = new LinkedHashMap<>();
			pet.put("tick", (double) t.petTick);
			pet.put("frame", (double) frameOf(cycleAt(t.clock, t.petTick, fr), c0, count, cyc));
			pet.put("seen", t.petSeenTick >= 0 ? (Object) (double) t.petSeenTick : null);
			pet.put("seenFrame", t.petSeenTick >= 0 ? (Object) (double) frameOf(cycleAt(t.clock, t.petSeenTick, fr), c0, count, cyc) : null);
			pet.put("kind", t.petKind);
			pet.put("name", t.petName);
			pet.put("npc", t.petNpc >= 0 ? (Object) (double) t.petNpc : null);
			pet.put("item", t.petItem >= 0 ? (Object) (double) t.petItem : null);
			Window pw = t.petWindow;
			pet.put("message", pw == null ? null : pw.title);
			if (pw != null)
			{
				Map<String, Object> win = new LinkedHashMap<>();
				win.put("kind", "chat");
				win.put("source", t.petName);
				win.put("group", null);
				win.put("title", pw.title);
				win.put("from", pet.get("frame"));
				win.put("items", new ArrayList<>());
				byte[] png = pw.picture;
				if (png != null && png.length > 0 && png.length <= PICTURE_MOST)
				{
					Map<String, Object> pic = new LinkedHashMap<>();
					pic.put("w", (double) pw.pw);
					pic.put("h", (double) pw.ph);
					pic.put("type", "image/png");
					win.put("picture", pic);
					chat = png;
				}
				pet.put("window", win);
			}
			meta.put("pet", pet);
		}
		else
		{
			meta.put("pet", null);
		}
		meta.put("labels", labels);
		// (each label's "own" read from the client: one without it is another player's or no one's, 12/05/2026)
		meta.put("owners", true);
		meta.put("beams", beams);
		// (what it cost, for whoever reads the file: the client thread's share, the buffer)
		Map<String, Object> cost = new LinkedHashMap<>();
		cost.put("clientMs", Math.round(t.clientNanos / 1e5) / 10.0);
		cost.put("stillMs", Math.round(t.stillNanos / 1e5) / 10.0);
		cost.put("bufferKB", (double) (t.bufferBytes / 1024));
		cost.put("frames", (double) fr.size());
		cost.put("framesTaken", (double) t.framesTaken);
		cost.put("frameMs", t.framesTaken == 0 ? 0.0 : Math.round(t.clientNanos / 1e4 / t.framesTaken) / 100.0);
		if (t.smaller > 0)
		{
			// (made smaller for the client's memory: buildSmaller's try, 11/26/2026)
			cost.put("smaller", (double) t.smaller);
		}
		meta.put("taken", cost);
		EncounterMoment.Moment m = b.moment(meta, count);
		m.picture = picture;
		m.chat = chat;
		return EncounterMoment.fit(m, EncounterMoment.MOST, null);
	}

	// (11/23/2026: the frame's own corners, not a float copy of them: Pose reads them where they are)
	private static EncounterMoment.Pose pose(Sample s)
	{
		return new EncounterMoment.Pose(s.xyz(), s.alpha);
	}

	/** The cycle a tick of the recording began on (from the ticks seen; else the first frame of that tick). */
	static int cycleAt(List<int[]> clock, int tick, List<Frame> frames)
	{
		for (int[] c : clock)
		{
			if (c[0] == tick)
			{
				return c[1];
			}
		}
		for (Frame f : frames)
		{
			if (f.tick >= tick)
			{
				return f.cycle;
			}
		}
		return frames.get(frames.size() - 1).cycle;
	}

	/** The recording's tick at a cycle, fractional (straight between the ticks seen, 30 cycles a tick past them). */
	static double tickAt(List<int[]> clock, int cycle)
	{
		if (clock.isEmpty())
		{
			return 0;
		}
		int[] lo = null, hi = null;
		for (int[] c : clock)
		{
			if (c[1] <= cycle)
			{
				lo = c;
			}
			else if (hi == null)
			{
				hi = c;
			}
		}
		if (lo == null)
		{
			return clock.get(0)[0] + (cycle - clock.get(0)[1]) / 30.0;
		}
		if (hi == null)
		{
			return lo[0] + (cycle - lo[1]) / 30.0;
		}
		return lo[0] + (double) (cycle - lo[1]) / Math.max(1, hi[1] - lo[1]) * (hi[0] - lo[0]);
	}

	static int frameOf(int cycle, int c0, int count)
	{
		return frameOf(cycle, c0, count, CYCLES);
	}

	/** (11/23/2026) the same, its frames {@code cyc} cycles apart */
	static int frameOf(int cycle, int c0, int count, int cyc)
	{
		return Math.max(0, Math.min(count - 1, Math.round((cycle - c0) / (float) cyc)));
	}

	/** The Ground Items plugin's colour for a value (its defaults' tiers). */
	static String tier(long value)
	{
		return value > 10_000_000 ? "#ff66b2" : value > 1_000_000 ? "#ff9600" : value > 100_000 ? "#99ff99" : value > 20_000 ? "#66b2ff" : "#ffffff";
	}

	private static List<Object> list(Object... o)
	{
		List<Object> l = new ArrayList<>();
		for (Object v : o)
		{
			l.add(v instanceof Number ? (Object) ((Number) v).doubleValue() : v);
		}
		return l;
	}
}
