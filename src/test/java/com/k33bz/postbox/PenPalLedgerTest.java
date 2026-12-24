package com.k33bz.postbox;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PenPalLedgerTest {

    private static final String CASTLE = PenPal.id("Castle");

    private static PenPalLedger.Pending pending(String id, String player, long due) {
        PenPalLedger.Pending p = new PenPalLedger.Pending();
        p.id = id;
        p.penPal = "Castle";
        p.playerUuid = player;
        p.playerName = player;
        p.dueAtMs = due;
        return p;
    }

    @Test
    void aLetterIsClaimedOnceWhoeverComesFirst() {
        List<PenPalLedger.Pending> list = new ArrayList<>(List.of(pending("a", "p1", 10), pending("b", "p2", 10)));
        assertEquals("p1", PenPalLedger.claim(list, "a").playerUuid);
        assertNull(PenPalLedger.claim(list, "a"), "the second answer");
        assertEquals(List.of("b"), PenPalLedger.due(list, 99).stream().map(p -> p.id).toList(), "the deadline");
        assertNotNull(PenPalLedger.claim(list, "b"));
        assertNull(PenPalLedger.claim(list, "b"), "an answer after the deadline");
        assertNull(PenPalLedger.claim(list, "never seen"));
        assertTrue(list.isEmpty());
    }

    @Test
    void dueIsAtTheDeadlineNotBefore() {
        List<PenPalLedger.Pending> list = List.of(pending("a", "p1", 100));
        assertTrue(PenPalLedger.due(list, 99).isEmpty());
        assertEquals(1, PenPalLedger.due(list, 100).size());
    }

    @Test
    void onePlayerWaitsWithoutBlockingAnother() {
        List<PenPalLedger.Pending> list = List.of(pending("a", "p1", 100));
        assertTrue(PenPalLedger.waiting(list, CASTLE, "p1"));
        assertFalse(PenPalLedger.waiting(list, CASTLE, "p2"));
        assertFalse(PenPalLedger.waiting(list, PenPal.id("Other"), "p1"));
    }

    @Test
    void theGiftIsPerPlayerAndPenPalAndOnce() {
        Map<String, List<String>> given = new HashMap<>();
        assertTrue(PenPalLedger.firstAnswer(given, CASTLE, "p1"));
        PenPalLedger.markAnswered(given, CASTLE, "p1");
        PenPalLedger.markAnswered(given, CASTLE, "p1");
        assertFalse(PenPalLedger.firstAnswer(given, CASTLE, "p1"));
        assertTrue(PenPalLedger.firstAnswer(given, CASTLE, "p2"));
        assertTrue(PenPalLedger.firstAnswer(given, PenPal.id("Other"), "p1"));
        assertEquals(List.of("p1"), given.get(CASTLE));
    }

    @Test
    void theSameLetterHasTheSameIdAndAnotherOneDoesNot() {
        String id = PenPalLedger.letterId(CASTLE, "p1", 1000);
        assertEquals(id, PenPalLedger.letterId(CASTLE, "p1", 1000));
        assertNotEquals(id, PenPalLedger.letterId(CASTLE, "p1", 1001));
        assertNotEquals(id, PenPalLedger.letterId(CASTLE, "p2", 1000));
        assertTrue(PenPalLedger.valid(pending(id, "p1", 0)));
    }

    @Test
    void anEditedStoreCannotPointOutsideTheFolder() {
        assertFalse(PenPalLedger.valid(pending("../../server", "p1", 0)));
        assertFalse(PenPalLedger.valid(pending("", "p1", 0)));
        assertFalse(PenPalLedger.valid(null));
        PenPalLedger.Pending p = pending("a", "p1", 0);
        p.penPal = "..";
        assertFalse(PenPalLedger.valid(p));
    }
}
