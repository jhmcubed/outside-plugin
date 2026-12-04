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
		assertNull(Encounters.glimpseOf("Your Vorkath kill count is: 418."));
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
}
