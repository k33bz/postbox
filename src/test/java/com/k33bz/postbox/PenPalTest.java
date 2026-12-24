package com.k33bz.postbox;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PenPalTest {

    private static final String LONGEST_NAME = "W".repeat(16);

    @Test
    void theIdIsStableAndNobodyElseHasIt() {
        assertEquals(PenPal.id("Castle"), PenPal.id("cASTLE"));
        assertNotEquals(PenPal.id("Castle"), PenPal.id("Castle2"));
        // an offline-mode player who joins as "Castle"
        assertNotEquals(PenPal.id("Castle"), UUID.nameUUIDFromBytes("OfflinePlayer:Castle"
                .getBytes(StandardCharsets.UTF_8)).toString());
    }

    @Test
    void aNameIsAPlayerNameAndNeverAPath() {
        assertTrue(PenPal.validName("Castle"));
        assertTrue(PenPal.validName("a_1"));
        assertTrue(PenPal.validName(LONGEST_NAME));
        for (String bad : Arrays.asList(null, "", " ", "../etc", "a/b", "a b", "Castle\n", LONGEST_NAME + "W", "é")) {
            assertFalse(PenPal.validName(bad), String.valueOf(bad));
        }
    }

    @Test
    void invalidAndDuplicateEntriesAreIgnoredWithOneLineEach() {
        List<String> problems = new ArrayList<>();
        List<PenPal> usable = PenPal.usable(Arrays.asList(new PenPal("Castle"), new PenPal("a b"), null,
                new PenPal("CASTLE"), new PenPal("Other")), problems);
        assertEquals(List.of("Castle", "Other"), usable.stream().map(p -> p.name).toList());
        assertEquals(3, problems.size());
    }

    @Test
    void anEntryWithOnlyANameHasEverythingElse() {
        PenPal p = new Gson().fromJson("{\"name\": \"Rook\"}", PenPal.class);
        p.sanitize();
        assertTrue(p.enabled);
        assertEquals("postbox:pen_pal", p.advancement);
        assertEquals("minecraft:emerald", p.gifts.get(0).id);
        assertEquals(1, p.gifts.get(0).count);
        assertFalse(p.externalReplies);
        assertEquals(240, p.externalWaitSeconds);
    }

    @Test
    void nullsAndExtremesBecomeUsable() {
        PenPal p = new Gson().fromJson("{\"name\": \"Rook\", \"advancement\": null, \"gifts\": null,"
                + " \"replyTitle\": null, \"replyPages\": null, \"laterPages\": [null, \"\"],"
                + " \"externalWaitSeconds\": 0}", PenPal.class);
        p.sanitize();
        assertEquals("", p.advancement);
        assertTrue(p.gifts.isEmpty());
        assertEquals(5, p.externalWaitSeconds);
        assertFalse(p.answer(true, "Alice").isEmpty());
        assertFalse(p.answer(false, "Alice").isEmpty());
        p.externalWaitSeconds = 99_999;
        p.sanitize();
        assertEquals(3600, p.externalWaitSeconds);
    }

    @Test
    void theAnswerNamesThePlayer() {
        PenPal p = new PenPal("Castle");
        assertTrue(p.answer(true, "Alice").get(0).startsWith("Dear Alice,"));
        assertTrue(p.answer(false, "Alice").get(0).startsWith("Dear Alice,"));
        assertNotEquals(p.answer(true, "Alice"), p.answer(false, "Alice"));
        assertTrue(p.answer(true, null).get(0).startsWith("Dear friend,"));
    }

    @Test
    void defaultAnswersFitTheirPages() {
        PenPal p = new PenPal("Castle");
        p.answer(true, LONGEST_NAME).forEach(PageLimits::check);
        p.answer(false, LONGEST_NAME).forEach(PageLimits::check);
        assertTrue(p.replyTitle.length() <= NoticeText.MAX_TITLE);
    }
}
