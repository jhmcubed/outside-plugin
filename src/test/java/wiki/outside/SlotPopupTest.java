package wiki.outside;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * A new collection log slot from the game's pop-up (12/16/2026, Oran Berries' Iasor seed): read as the chat line's
 * own words, once, the chat line's way when both came.
 */
public class SlotPopupTest
{
	@Test
	public void thePopUpsItem()
	{
		assertEquals("Iasor seed", SlotPopup.item("Collection log", "New item:<br><col=ffffff>Iasor seed</col>"));
		assertEquals("Iasor seed", SlotPopup.item("<col=ff981f>Collection log</col>", "New item: Iasor seed"));
		assertEquals("Pet snakeling", SlotPopup.item("COLLECTION LOG", "new item: Pet snakeling "));
		assertNull(SlotPopup.item("Combat Task Completed!", "Task Completed: Noxious Foe"));
		assertNull(SlotPopup.item("Collection log", "New item:"));
		assertNull(SlotPopup.item(null, "New item: Heron"));
		// (what the chat line's reader takes it as)
		assertEquals("Iasor seed", OutsidePlugin.clogAdded(SlotPopup.LINE + "Iasor seed"));
		assertEquals(Encounters.GLIMPSE_SLOT, Encounters.glimpseOf(SlotPopup.LINE + "Iasor seed")[0]);
	}

	@Test
	public void aPopUpAloneIsTakenAfterItsWait()
	{
		SlotPopup p = new SlotPopup();
		p.start();
		assertTrue(p.shown("Collection log", "New item: Iasor seed", 100));
		assertEquals(Collections.emptyList(), p.due(100));
		assertEquals(Collections.emptyList(), p.due(101));
		assertEquals(Collections.singletonList(SlotPopup.LINE + "Iasor seed"), p.due(102));
		assertEquals(Collections.emptyList(), p.due(103));
	}

	@Test
	public void theChatLineWinsWhenBothCame()
	{
		SlotPopup p = new SlotPopup();
		p.chat("Iasor seed", 100);
		p.start();
		p.shown("Collection log", "New item: Iasor seed", 100);
		assertEquals(Collections.emptyList(), p.due(105));
		// (and the other way round: the pop-up first, the chat line within its wait)
		p.start();
		p.shown("Collection log", "New item: Heron", 200);
		p.chat("Heron", 201);
		assertEquals(Collections.emptyList(), p.due(202));
	}

	@Test
	public void onlyAfterTheScriptStarted()
	{
		SlotPopup p = new SlotPopup();
		assertFalse(p.shown("Collection log", "New item: Heron", 1));
		p.start();
		assertFalse(p.shown("Quest complete", "Dragon Slayer I", 1));
		// (the start used once)
		assertFalse(p.shown("Collection log", "New item: Heron", 1));
		p.start();
		p.shown("Collection log", "New item: Tanzanite fang", 10);
		p.start();
		p.shown("Collection log", "New item: Pet snakeling", 10);
		p.chat("Some other slot", 10);
		assertEquals(Arrays.asList(SlotPopup.LINE + "Tanzanite fang", SlotPopup.LINE + "Pet snakeling"), p.due(12));
		p.start();
		p.shown("Collection log", "New item: Magic fang", 20);
		p.reset();
		assertEquals(Collections.emptyList(), p.due(30));
	}
}
