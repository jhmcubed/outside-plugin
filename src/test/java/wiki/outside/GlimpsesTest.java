package wiki.outside;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Glimpses (update 10, 12/04/2026): the game's lines that start one, and a glimpse's summary and meta (what it caught,
 * marked a glimpse, never a kill's time).
 */
public class GlimpsesTest
{
	@Test
	public void theLinesThatStartOne()
	{
		Object[] pet = Encounters.glimpseOf("You have a funny feeling like you're being followed.");
		assertEquals(Encounters.GLIMPSE_PET, pet[0]);
		assertEquals(Encounters.GLIMPSE_PET, Encounters.glimpseOf("You feel something weird sneaking into your backpack.")[0]);
		Object[] level = Encounters.glimpseOf("Congratulations, you've just advanced your Fishing level. You are now level 99.");
		assertEquals(Encounters.GLIMPSE_LEVEL, level[0]);
		assertEquals("Fishing level 99", level[1]);
		assertEquals(99, level[2]);
		Object[] slot = Encounters.glimpseOf("New item added to your collection log: Heron");
		assertEquals(Encounters.GLIMPSE_SLOT, slot[0]);
		assertEquals("Heron", slot[1]);
		Object[] task = Encounters.glimpseOf("Congratulations, you've completed an elite combat task: Perfect Zulrah (2 points).");
		assertEquals(Encounters.GLIMPSE_TASK, task[0]);
		assertEquals("Perfect Zulrah", task[1]);
		assertEquals("Noxious Foe", Encounters.glimpseOf("Congratulations, you've completed an easy combat task: Noxious Foe.")[1]);
		assertEquals(Encounters.GLIMPSE_KC, Encounters.glimpseOf("Your Vorkath kill count is: 418.")[0]);
		assertNull(Encounters.glimpseOf(null));
	}

	@Test
	public void aGlimpseSaysWhatItCaught()
	{
		String pet = "{\"t\":0,\"c\":1,\"e\":\"header\",\"format\":6,\"label\":\"a pet\",\"glimpse\":\"pet\",\"startedMs\":1795196500541}\n"
			+ "{\"t\":0,\"c\":1,\"e\":\"npcdef\",\"def\":{\"id\":2794,\"name\":\"Cow\"}}\n"
			+ "{\"t\":0,\"c\":2,\"e\":\"hit\",\"who\":{\"k\":\"npc\",\"id\":2794},\"amount\":3}\n"
			+ "{\"t\":1,\"c\":3,\"e\":\"npc_gone\",\"who\":{\"k\":\"npc\",\"id\":2794},\"dead\":true}\n"
			+ "{\"t\":0,\"c\":2,\"e\":\"chat\",\"type\":\"GAMEMESSAGE\",\"text\":\"You have a funny feeling like you're being followed.\"}\n"
			+ "{\"t\":2,\"c\":4,\"e\":\"pet_seen\",\"npc\":6715,\"name\":\"Heron\"}\n";
		EncounterStrip.Summary s = EncounterStrip.summary(pet);
		assertEquals("pet", s.glimpse);
		assertEquals("Heron", s.who());
		String meta = EncounterStrip.meta(s, null);
		assertTrue(meta, meta.startsWith("{\"foe\":\"Heron\",\"label\":\"a pet\","));
		assertTrue(meta, meta.contains(",\"glimpse\":\"pet\""));
		// (never a kill's time, though a cow died in it)
		assertTrue(meta, !meta.contains("times"));
		// (an encounter: no glimpse in its meta)
		assertTrue(!EncounterStrip.meta(EncounterStrip.summary(EncounterTimesTest.MOLE), null).contains("glimpse"));
		assertEquals("a log slot", OutsidePanel.glimpseWord("slot"));
	}

	@Test
	public void aGlimpseGoesUpByItself()
	{
		assertTrue(Encounters.sendsByItself("glimpsed", true, false));
	}

	@Test
	public void updateElevensKinds()
	{
		Object[] kc = Encounters.glimpseOf("Your Vorkath kill count is: 1,200.");
		assertEquals(Encounters.GLIMPSE_KC, kc[0]);
		assertEquals("Vorkath kc 1200", kc[1]);
		assertEquals(1200, kc[2]);
		assertEquals("Tombs of Amascut: Expert Mode kc 104", Encounters.glimpseOf("Your completed Tombs of Amascut: Expert Mode count is: 104.")[1]);
		assertNull(Encounters.glimpseOf("Your Gnome Stronghold Agility lap count is: 50."));
		Object[] clue = Encounters.glimpseOf("You have completed 412 elite Treasure Trails.");
		assertEquals(Encounters.GLIMPSE_CLUE, clue[0]);
		assertEquals("elite clue 412", clue[1]);
		assertEquals(412, clue[2]);
		Object[] diary = Encounters.glimpseOf("Congratulations! You have completed all of the elite tasks in the Ardougne area. Speak to Two-pints.");
		assertEquals(Encounters.GLIMPSE_DIARY, diary[0]);
		assertEquals("elite Ardougne diary", diary[1]);
		assertEquals("Dragon Slayer II", Encounters.questOf("You have completed Dragon Slayer II!"));
		assertEquals("Dig Site Quest", Encounters.questOf("<col=ffffff>You have completed the Dig Site Quest!</col>"));
		assertNull(Encounters.questOf("Treasure Trail"));
	}

	@Test
	public void aDropSaysWhatItsWorth()
	{
		assertEquals("Abyssal whip worth 1.4M", Encounters.dropLabel("Abyssal whip", 1, 1_412_345));
		assertEquals("Rune arrow x 2,000 worth 380K", Encounters.dropLabel("Rune arrow", 2000, 380_000));
		assertEquals("950", Encounters.coins(950));
		assertEquals("12M", Encounters.coins(12_040_000));
		assertEquals("1.6B", Encounters.coins(1_650_000_000L));
	}

	@Test
	public void purples()
	{
		assertEquals("Twisted bow", Encounters.purpleOf("Chambers of Xeric", java.util.Arrays.asList("Dark relic", "Twisted bow")));
		assertEquals("Lightbearer", Encounters.purpleOf("Tombs of Amascut: Expert Mode", java.util.Collections.singletonList("Lightbearer")));
		assertNull(Encounters.purpleOf("Theatre of Blood", java.util.Collections.singletonList("Vial of blood")));
		assertNull(Encounters.purpleOf("Clue Scroll (Elite)", java.util.Collections.singletonList("Twisted bow")));
	}

	@Test
	public void pastNinetyNine()
	{
		int l99 = net.runelite.api.Experience.getXpForLevel(99), l100 = net.runelite.api.Experience.getXpForLevel(100);
		int[] r = Encounters.pastMax(l100 - 1, l100, 50);
		assertEquals(100, r[0]);
		assertEquals(0, r[1]);
		r = Encounters.pastMax(49_999_000, 50_000_100, 50);
		assertEquals(50, r[1]);
		r = Encounters.pastMax(199_999_000, 200_000_000, 50);
		assertEquals(200, r[1]);
		// (below 99, nothing; nor the same level again; nor milestones with Experience every at 0)
		assertEquals(0, Encounters.pastMax(l99 - 2, l99 - 1, 50)[0]);
		assertEquals(0, Encounters.pastMax(l100, l100 + 5, 50)[0]);
		assertEquals(0, Encounters.pastMax(49_000_000, 50_500_000, 0)[1]);
	}

	@Test
	public void oneMomentCarriesEveryReason()
	{
		String clue = "{\"t\":0,\"c\":1,\"e\":\"header\",\"format\":6,\"label\":\"elite clue 412\",\"glimpse\":\"clue\",\"startedMs\":1795196500541}\n"
			+ "{\"t\":1,\"c\":2,\"e\":\"mark\",\"kind\":\"drop\",\"what\":\"3rd age amulet worth 9.1M\"}\n"
			+ "{\"t\":1,\"c\":2,\"e\":\"mark\",\"kind\":\"slot\",\"what\":\"3rd age amulet\"}\n";
		EncounterStrip.Summary s = EncounterStrip.summary(clue);
		assertEquals("clue", s.glimpse);
		assertEquals(2, s.marks.size());
		String meta = EncounterStrip.meta(s, null);
		assertTrue(meta, meta.contains(",\"glimpse\":\"clue\""));
		assertTrue(meta, meta.contains("\"marks\":[{\"kind\":\"drop\",\"what\":\"3rd age amulet worth 9.1M\"},{\"kind\":\"slot\",\"what\":\"3rd age amulet\"}]"));
		assertEquals("elite clue", MomentCard.words("sburb", s)[0]);
		assertTrue(MomentCard.words("sburb", s)[1], MomentCard.words("sburb", s)[1].contains("3rd age amulet worth 9.1M"));
		assertEquals("a big drop", OutsidePanel.glimpseWord("drop"));
	}

	/** The side tab's card: an encounter's marks as its tile on the page shows them (a purple first, "+n"), a glimpse's
	 *  other kinds after its own words, every one whole on the hover. */
	@Test
	public void theCardsSayTheirMarks()
	{
		EncounterShelf.Row raid = new EncounterShelf.Row("a", "Chambers of Xeric", java.time.LocalDateTime.now(), 900, false, true, null, null, null, null);
		raid.marks = java.util.Arrays.asList(new String[]{"kc", "Chambers of Xeric kc 100"}, new String[]{"purple", "Twisted bow"});
		javax.swing.JLabel tag = new javax.swing.JLabel("");
		OutsidePanel.marked(tag, raid, false);
		assertEquals("a purple +1", tag.getText());
		assertTrue(tag.getToolTipText(), tag.getToolTipText().contains("a purple: Twisted bow") && tag.getToolTipText().contains("a kill count: Chambers of Xeric kc 100"));
		EncounterShelf.Row clue = new EncounterShelf.Row("b", "elite clue 412", java.time.LocalDateTime.now(), 7, false, false, null, null, null, null);
		clue.glimpse = "clue";
		clue.marks = java.util.Arrays.asList(new String[]{"drop", "3rd age amulet worth 9.1M"}, new String[]{"slot", "3rd age amulet"});
		tag = new javax.swing.JLabel("glimpse: a clue");
		OutsidePanel.marked(tag, clue, true);
		assertEquals("glimpse: a clue +2", tag.getText());
	}

	/** A raid's card says the raid as players do; anything else keeps its foe. */
	@Test
	public void aRaidByItsShortName()
	{
		assertEquals("CoX", MomentCard.raidShort("Chambers of Xeric"));
		assertEquals("ToB", MomentCard.raidShort("Theatre of Blood"));
		assertEquals("ToA", MomentCard.raidShort("Tombs of Amascut"));
		assertEquals("TFA", MomentCard.raidShort("The Fractured Archive"));
		assertNull(MomentCard.raidShort("Vorkath"));
	}

	/** The ground's names start at the moment's event: what lay there before it (a UIM's juggled items) is no one's drop. */
	@Test
	public void theDropIsWhatCameAtTheKill()
	{
		EncounterScene.Taken t = new EncounterScene.Taken();
		t.killTick = 40;
		assertEquals(39, EncounterScene.cameFrom(t));
		t.killTick = -1;
		t.fallTick = 12;
		assertEquals(11, EncounterScene.cameFrom(t));
	}

	/** A raid's purple is also its big drop: said once, as the purple. */
	@Test
	public void aPurpleIsntAlsoABigDrop()
	{
		java.util.Set<String> marks = new java.util.LinkedHashSet<>(java.util.Collections.singleton("purple\nDexterous prayer scroll"));
		assertTrue(Encounters.purpleAlready(marks, null, null, "Dexterous prayer scroll worth 14.2M"));
		assertTrue(Encounters.purpleAlready(java.util.Collections.emptySet(), "purple", "Twisted bow", "Twisted bow worth 1.4B"));
		assertTrue(!Encounters.purpleAlready(marks, null, null, "Dragon claws worth 40.1M"));
	}
}
