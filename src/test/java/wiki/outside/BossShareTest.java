package wiki.outside;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import com.google.gson.JsonObject;
import org.junit.Test;

/** Each group boss kill's share of the drop chance: Nex's MVP, the Hueycoatl's body, the Nightmare's team (BossShare). */
public class BossShareTest
{
	private static final String KC = "Your Nex kill count is: 237.";
	private static final String MVP = "You were the MVP for this fight.";
	private static final String HUEY = "Your Hueycoatl kill count is: 12.";
	private static final String NM = "Your Nightmare kill count is: 40.";
	private static final BossShare.Boss NEX = BossShare.NEX;

	private static double share(BossShare n, String line, long now)
	{
		BossShare.Kill k = n.line(line, now);
		return k == null ? -1 : k.share;
	}

	@Test
	public void aNexKillsShareIsTheirDamageOverEveryones()
	{
		BossShare n = new BossShare();
		n.hit(NEX, 30, true, "Nex", 1, 0);
		n.hit(NEX, 270, false, "Nex", 1, 600);
		n.hit(NEX, 0, true, "Nex", 1, 1200);                 // (a miss counts for nothing)
		BossShare.Kill k = n.line(KC, 2000);
		assertSame(NEX, k.boss);
		assertEquals(0.1, k.share, 1e-9);
		assertEquals(0.1, k.pet, 1e-9);                      // (the Nexling: the same share)
		// (the next kill starts from nothing)
		n.hit(NEX, 50, true, "Nex", 1, 3000);
		n.hit(NEX, 50, false, "Nex", 1, 3600);
		assertEquals(0.5, share(n, KC, 4000), 1e-9);
	}

	@Test
	public void nexsMvpLineAddsTenEitherSideOfTheKill()
	{
		BossShare n = new BossShare();
		n.hit(NEX, 40, true, null, 1, 0);
		n.hit(NEX, 60, false, null, 1, 0);
		assertNull(n.line(MVP, 900));                         // (before the count line: kept for it)
		assertEquals(0.5, share(n, KC, 1000), 1e-9);
		n.hit(NEX, 40, true, null, 1, 2000);
		n.hit(NEX, 60, false, null, 1, 2000);
		assertEquals(0.4, share(n, KC, 3000), 1e-9);
		BossShare.Kill more = n.line(MVP, 3500);              // (after it: the bonus, once)
		assertEquals(0.1, more.share, 1e-9);
		assertEquals(-1, more.pet, 1e-9);
		assertNull(n.line(MVP, 3600));
		n.hit(NEX, 95, true, null, 1, 4000);
		n.hit(NEX, 5, false, null, 1, 4000);
		assertEquals(0.95, share(n, KC, 5000), 1e-9);
		assertEquals(0.05, n.line(MVP, 5100).share, 1e-9);    // (never past the whole)
		assertNull(n.line(MVP, 60_000));                      // (long after: no kill's)
	}

	@Test
	public void nothingCountedOrAQuietGapIsNoKill()
	{
		BossShare n = new BossShare();
		assertNull(n.line(KC, 0));
		n.hit(NEX, 100, true, null, 1, 0);
		n.hit(NEX, 100, false, null, 1, BossShare.GAP_MS + 1); // (a long quiet: the first hit wasn't this kill's)
		assertEquals(0.0, share(n, KC, BossShare.GAP_MS + 2), 1e-9);
		assertNull(n.line("Your Vorkath kill count is: 3.", 0));
		assertNull(n.line(HUEY, 0));                          // (nothing hit at the Hueycoatl)
	}

	@Test
	public void whichBossAHitIsFor()
	{
		assertSame(NEX, BossShare.forHit("Spiritual mage", 11601, false));
		assertSame(BossShare.HUEYCOATL, BossShare.forHit("Hueycoatl tail", 5939, false));
		assertSame(BossShare.NIGHTMARE, BossShare.forHit("The Nightmare", 15515, true));
		assertSame(BossShare.NIGHTMARE, BossShare.forHit("Totem", 15515, true));
		assertNull(BossShare.forHit("Totem", 15515, false));  // (a totem without her about isn't hers)
		assertNull(BossShare.forHit("Phosani's Nightmare", 15515, true));
		assertNull(BossShare.forHit("Vorkath", 9023, false));
	}

	@Test
	public void theHueycoatlsShareIsATwentiethUnder25OnTheBody()
	{
		BossShare n = new BossShare();
		BossShare.Boss h = BossShare.HUEYCOATL;
		n.hit(h, 30, true, "Hueycoatl body", 1, 0);
		n.hit(h, 70, true, "The Hueycoatl", 1, 0);
		n.hit(h, 300, false, "The Hueycoatl", 1, 0);
		BossShare.Kill k = n.line(HUEY, 1000);
		assertSame(h, k.boss);
		assertEquals(0.25, k.share, 1e-9);
		assertEquals(0.25, k.pet, 1e-9);                     // (Huberte: scaled by contribution too)
		n.hit(h, 24, true, "Hueycoatl body", 1, 2000);
		n.hit(h, 76, true, "Hueycoatl tail", 1, 2000);
		n.hit(h, 300, false, "Hueycoatl body", 1, 2000);     // (others' body damage isn't theirs)
		k = n.line(HUEY, 3000);
		assertEquals(0.25 / 20, k.share, 1e-9);
		assertEquals(0.25 / 20, k.pet, 1e-9);
		assertNull(n.line(MVP, 3100));                       // (the MVP's line is Nex's alone)
	}

	@Test
	public void theNightmaresTeamGivesItsSecondRollAndItsPet()
	{
		BossShare n = new BossShare();
		BossShare.Boss m = BossShare.NIGHTMARE;
		// (a team of 30 at the first hit: a 25% second roll; the pet 1/5 of 1/800)
		n.hit(m, 10, true, "Totem", 30, 0);
		n.hit(m, 90, false, "The Nightmare", 12, 600);       // (the team's taken at the first hit, not after)
		assertEquals(30, n.team(m));
		BossShare.Kill k = n.line(NM, 1000);
		assertSame(m, k.boss);
		assertEquals(0.1 * 1.25, k.share, 1e-9);
		assertEquals(0.2, k.pet, 1e-9);
		// (a duo: no second roll; the pet half)
		n.hit(m, 60, true, "The Nightmare", 2, 2000);
		n.hit(m, 40, false, "The Nightmare", 2, 2000);
		k = n.line(NM, 3000);
		assertEquals(0.6, k.share, 1e-9);
		assertEquals(0.5, k.pet, 1e-9);
		// (80 or more: the second roll's 75% at most)
		n.hit(m, 1, true, "The Nightmare", 120, 4000);
		n.hit(m, 99, false, "The Nightmare", 120, 4000);
		assertEquals(0.01 * 1.75, share(n, NM, 5000), 1e-9);
		assertNull(n.line("Your Phosani's Nightmare kill count is: 9.", 6000));
	}

	@Test
	public void theSharesKeptWithTheCountsAndReadBack()
	{
		Counts c = new Counts();
		c.shareKill("Nex", 0.1, 0.1);
		c.shareKill("Nex", 0.4, 0.4);
		c.shareMore("Nex", 0.1);
		c.shareKill("Nex", 3, 1);                            // (not a share)
		c.shareKill("Nightmare", 1.2, 0.2);                  // (a big team's second roll: past 1)
		JsonObject o = c.json();
		com.google.gson.JsonArray nex = o.getAsJsonObject("shares").getAsJsonArray("Nex");
		assertEquals(2, nex.get(0).getAsInt());
		assertEquals(0.6, nex.get(1).getAsDouble(), 1e-9);
		assertEquals(0.6, nex.get(2).getAsDouble(), 1e-9);
		assertEquals(0.2, o.getAsJsonObject("shares").getAsJsonArray("Nightmare").get(2).getAsDouble(), 1e-9);
		Counts back = new Counts();
		back.load(o);
		assertEquals(o, back.json());
		// (the two-number form kept before the pet's: the pet's the share's)
		JsonObject two = new JsonObject();
		two.add("shares", new com.google.gson.JsonParser().parse("{\"Nex\": [2, 0.5]}"));
		back.load(two);
		assertEquals(0.5, back.json().getAsJsonObject("shares").getAsJsonArray("Nex").get(2).getAsDouble(), 1e-9);
		JsonObject bad = new JsonObject();
		bad.add("shares", new com.google.gson.JsonParser().parse("{\"Nex\": [2, 5]}"));
		back.load(bad);
		assertEquals(null, back.json());
	}
}
