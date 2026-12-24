package com.k33bz.postbox;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TutorialTextTest {

    private static final List<String> KIT = List.of("3x Emerald", "1x Book and Quill");

    private static PostboxConfig config(String json) {
        PostboxConfig cfg = new Gson().fromJson(json, PostboxConfig.class);
        cfg.sanitize();
        return cfg;
    }

    private static String text(PostboxConfig cfg) {
        return String.join("\n", TutorialText.pages(cfg, KIT));
    }

    @Test
    void theDefaultLetterFitsAndExplainsEverything() {
        PostboxConfig cfg = config("{}");
        List<String> pages = TutorialText.pages(cfg, KIT);
        pages.forEach(PageLimits::check);
        String text = text(cfg);
        for (String needed : List.of("3x Emerald", "1x Book and Quill", "Sneak and right-click", "press Send",
                "My message and the item in my main hand", "The book in my main hand", "bundle",
                "Letters and items reach", "Search for Castle, press Filter", "Ask an admin", "/mail", "end rod", "Rainbow Mailbox",
                "+1 per 150 characters or part", "+1 per 512 blocks or part", "+1 with an item", "+3 if they have no mailbox",
                "Each extra emerald halves it")) {
            assertTrue(text.contains(needed) || text.replace('\n', ' ').contains(needed), needed + " is missing");
        }
        assertTrue(TutorialText.TITLE.length() <= NoticeText.MAX_TITLE);
    }

    @Test
    void pagesFitWithTheLargestNumbersAndNames() {
        PostboxConfig cfg = config("{\"penPals\": [{\"name\": \"" + "W".repeat(16) + "\"}],"
                + " \"postageBase\": 2000000000, \"postageCharsPerEmerald\": 2000000000,"
                + " \"postageBlocksPerEmerald\": 2000000000, \"posteRestanteSurcharge\": 2000000000,"
                + " \"itemMailSurcharge\": 2000000000, \"tutorialPostageChars\": 2000000000,"
                + " \"secondsPer100Blocks\": 1e300, \"minDeliverySeconds\": 2000000000,"
                + " \"posteRestanteDeliverySeconds\": 2000000000}");
        List<String> many = new ArrayList<>();
        for (int i = 0; i < 26; i++) {
            many.add("64x An Item With a Very Long Name Indeed");
        }
        TutorialText.pages(cfg, many).forEach(PageLimits::check);
        TutorialText.pages(cfg, List.of()).forEach(PageLimits::check);
    }

    @Test
    void theEmeraldsCoverTheLetterToThePenPal() {
        PostboxConfig cfg = config("{}");
        // 1 base + 300 characters at 150 each: exactly what Sender charges a letter to a pen pal
        assertEquals(3, TutorialText.emeralds(cfg));
        assertEquals(Postage.letterCost(false, true, 300, 0, 1, 150, 512, 3), TutorialText.emeralds(cfg));
        assertTrue(text(cfg).contains("pay for up to 300 characters"));
        assertEquals(8, TutorialText.emeralds(config("{\"postageBase\": 6}")));
    }

    @Test
    void noMoreThanAStackAndNoPromiseItDoesNotKeep() {
        PostboxConfig cfg = config("{\"postageBase\": 100}");
        assertEquals(64, TutorialText.emeralds(cfg));
        assertFalse(text(cfg).contains("pay for up to"));
    }

    @Test
    void withoutAPenPalThereIsNoExercise() {
        for (String json : List.of("{\"penPals\": []}", "{\"penPals\": [{\"name\": \"Castle\", \"enabled\": false}]}")) {
            PostboxConfig cfg = config(json);
            assertEquals(0, TutorialText.emeralds(cfg));
            assertFalse(text(cfg).contains("TRY IT"));
            assertFalse(text(cfg).contains("Castle"));
        }
    }

    @Test
    void zeroCharactersMeansNoEmeraldsButStillTheExercise() {
        PostboxConfig cfg = config("{\"tutorialPostageChars\": 0}");
        assertEquals(0, TutorialText.emeralds(cfg));
        assertTrue(text(cfg).contains("TRY IT"));
        assertFalse(text(cfg).contains("The emeralds in this parcel"));
    }

    @Test
    void whatIsSwitchedOffIsNotExplained() {
        String text = text(config("{\"itemMailEnabled\": false, \"penPals\": [{\"name\": \"Castle\", \"gifts\": []}]}"));
        assertFalse(text.contains("SENDING AN ITEM"));
        assertFalse(text.contains("with an item"));
        assertFalse(text.contains("and a gift"));
        assertFalse(text.contains("Letters and items"));
    }

    @Test
    void botsAreSkippedByNameOrPrefix() {
        List<String> patterns = new ArrayList<>(List.of("bot_*", "Miner", " ", ""));
        patterns.add(null);
        assertTrue(TutorialText.skipped(patterns, "Bot_7"));
        assertTrue(TutorialText.skipped(patterns, "miner"));
        assertFalse(TutorialText.skipped(patterns, "miner2"));
        assertFalse(TutorialText.skipped(patterns, "robot_7"));
        assertFalse(TutorialText.skipped(List.of(), "Alice"));
        assertTrue(TutorialText.skipped(List.of("*"), "Alice"));
    }
}
