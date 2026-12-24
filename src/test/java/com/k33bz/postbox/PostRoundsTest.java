package com.k33bz.postbox;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The pen pal, the outbox and the first letter against a real store on disk: who gets an answer, how
 * often, and what is in it. {@link #restart} reads the store again, as a server start does.
 */
class PostRoundsTest {

    private static final String ALICE = "11111111-1111-3111-8111-111111111111";
    private static final String BOB = "22222222-2222-3222-8222-222222222222";
    private static final String CASTLE = PenPal.id("Castle");

    @TempDir
    Path config;
    private PostboxConfig cfg;

    @BeforeEach
    void freshStore() {
        Mail.useFolder(config);
        cfg = new PostboxConfig();
        cfg.sanitize();
    }

    @AfterEach
    void leaveNothingBehind() {
        Mail.useFolder(null);
    }

    private void restart() {
        assertTrue(Mail.save());
        Mail.useFolder(config);
    }

    /** A letter from a player that has just reached the pen pal. */
    private void write(String player, String name, String text, long sentAtMs) {
        Mail.Letter letter = new Mail.Letter();
        letter.from = name;
        letter.fromUuid = player;
        letter.toUuid = CASTLE;
        letter.toName = "Castle";
        letter.sentAtMs = sentAtMs;
        assertTrue(Mail.pack(TestGame.REGISTRIES, letter, Letters.postcard(name, text)));
        PenPals.receive(TestGame.REGISTRIES, letter, cfg);
    }

    private static List<Mail.Letter> mailFor(String player) {
        return Mail.store().inTransit.stream().filter(l -> player.equals(l.toUuid)).toList();
    }

    /** Items in a parcel as "count id"; empty for a plain letter. */
    private static List<String> gifts(Mail.Letter letter) {
        var bundle = Mail.unpack(TestGame.REGISTRIES, letter).get(DataComponents.BUNDLE_CONTENTS);
        return bundle == null ? List.of() : bundle.items().stream().skip(1)
                .map(t -> t.count() + " " + t.create().getItem()).toList();
    }

    private static String text(Mail.Letter letter) {
        ItemStack stack = Mail.unpack(TestGame.REGISTRIES, letter);
        var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        return String.join("\n", Letters.pages(bundle == null ? stack : bundle.items().get(0).create()));
    }

    private void outbox(String name, String json) throws IOException {
        Files.createDirectories(Outbox.dir());
        Files.writeString(Outbox.dir().resolve(name), json);
        Outbox.ingest(TestGame.REGISTRIES, cfg);
        assertFalse(Files.exists(Outbox.dir().resolve(name)), "a request is used up");
    }

    private Path letterFile(String id) {
        return config.resolve("postbox_penpals").resolve("Castle").resolve(id + ".json");
    }

    // --- Castle answers by itself ---

    @Test
    void theFirstAnswerBringsTheGiftAndTheAchievementTheNextOnesDoNot() {
        write(ALICE, "Alice", "Hello Castle", 1000);
        restart();
        write(ALICE, "Alice", "Hello again", 2000);

        List<Mail.Letter> mail = mailFor(ALICE);
        assertEquals(2, mail.size());
        assertEquals("Castle", mail.get(0).from);
        assertEquals(List.of("1 minecraft:emerald"), gifts(mail.get(0)));
        assertTrue(text(mail.get(0)).startsWith("Dear Alice,"));
        assertEquals("postbox:pen_pal", mail.get(0).advancement);
        assertEquals(List.of(), gifts(mail.get(1)));
        assertTrue(text(mail.get(1)).contains("writing again"));
        assertEquals(List.of(ALICE), Mail.store().penPalGifts.get(CASTLE));

        write(BOB, "Bob", "Hi", 3000);
        assertEquals(List.of("1 minecraft:emerald"), gifts(mailFor(BOB).get(0)), "another player has their own first");
        assertFalse(Mail.store().queues.containsKey(CASTLE), "a pen pal has no mail queue");
    }

    @Test
    void aFullQueueDoesNotStopAnAnswer() {
        cfg.maxQueued = 1;
        write(ALICE, "Alice", "one", 1);
        write(ALICE, "Alice", "two", 2);
        assertEquals(2, mailFor(ALICE).size());
    }

    @Test
    void aRemovedOrDisabledPenPalStaysSilentAndLosesNothingElse() {
        cfg.penPals.get(0).enabled = false;
        cfg.sanitize();
        write(ALICE, "Alice", "Hello?", 1000);
        assertTrue(PenPals.isPenPal(CASTLE, "Castle", cfg), "still never a player's mail");
        assertTrue(Mail.store().inTransit.isEmpty());
        assertTrue(Mail.store().queues.isEmpty());
        assertTrue(Mail.store().penPalGifts.isEmpty(), "the gift is still to come");
    }

    @Test
    void aLetterNobodyCanBeAnsweredForIsHarmless() {
        write("not-a-uuid", "Ghost", "boo", 1000);
        write(null, "Ghost", "boo", 1000);
        assertTrue(Mail.store().inTransit.isEmpty());
    }

    // --- an outside program answers ---

    private String writeOutside(String text, long sentAtMs) throws IOException {
        write(ALICE, "Alice", text, sentAtMs);
        String id = PenPalLedger.letterId(CASTLE, ALICE, sentAtMs);
        assertTrue(Files.exists(letterFile(id)));
        return id;
    }

    @Test
    void theLetterFileSaysWhatTheProgramNeeds() throws IOException {
        cfg.penPals.get(0).externalReplies = true;
        String id = writeOutside("Hello \u001b[31mCastle\u0000", 1000);
        JsonObject o = JsonParser.parseString(Files.readString(letterFile(id))).getAsJsonObject();
        assertEquals(id, o.get("id").getAsString());
        assertEquals("Castle", o.get("penPal").getAsString());
        assertEquals(ALICE, o.get("playerUuid").getAsString());
        assertEquals("Alice", o.get("playerName").getAsString());
        assertEquals(1000, o.get("sentAtMs").getAsLong());
        assertEquals("Hello [31mCastle", o.get("text").getAsString());
        assertTrue(o.get("first").getAsBoolean());
        assertTrue(PenPals.waiting(CASTLE, ALICE));
        assertFalse(PenPals.waiting(CASTLE, BOB));
        assertTrue(mailFor(ALICE).isEmpty(), "no answer yet");
    }

    @Test
    void onlyTheTextOfAnOutsideAnswerIsUsedAndOnlyOnce() throws IOException {
        cfg.penPals.get(0).externalReplies = true;
        String id = writeOutside("Hello", 1000);
        restart();
        String answer = "{\"replyTo\": \"" + id + "\", \"pages\": [\"Hi from outside\"], \"toUuid\": \"" + BOB
                + "\", \"toName\": \"Bob\", \"from\": \"Evil\", \"title\": \"Evil\","
                + " \"items\": [{\"id\": \"minecraft:diamond\", \"count\": 64}]}";
        outbox("a.json", answer);
        outbox("b.json", answer);

        assertTrue(mailFor(BOB).isEmpty());
        assertEquals(1, mailFor(ALICE).size());
        Mail.Letter reply = mailFor(ALICE).get(0);
        assertEquals("Castle", reply.from);
        assertEquals("Hi from outside", text(reply));
        assertEquals(List.of("1 minecraft:emerald"), gifts(reply));
        assertEquals("postbox:pen_pal", reply.advancement);
        assertFalse(Files.exists(letterFile(id)));
        assertFalse(PenPals.waiting(CASTLE, ALICE));

        cfg.penPals.get(0).externalWaitSeconds = 0;
        PenPals.sweep(TestGame.REGISTRIES, cfg);
        assertEquals(1, mailFor(ALICE).size(), "the deadline has nothing left to answer");
    }

    @Test
    void silenceIsAnsweredFromTheConfigAndALateAnswerIsDropped() throws IOException {
        cfg.penPals.get(0).externalReplies = true;
        String id = writeOutside("Hello", 1000);
        PenPals.sweep(TestGame.REGISTRIES, cfg);
        assertTrue(mailFor(ALICE).isEmpty(), "not due yet");
        Mail.store().penPalPending.get(0).dueAtMs = System.currentTimeMillis() - 1;
        restart();

        PenPals.sweep(TestGame.REGISTRIES, cfg);
        PenPals.sweep(TestGame.REGISTRIES, cfg);
        outbox("late.json", "{\"replyTo\": \"" + id + "\", \"body\": \"sorry, late\"}");

        assertEquals(1, mailFor(ALICE).size());
        assertTrue(text(mailFor(ALICE).get(0)).startsWith("Dear Alice,"));
        assertEquals(List.of("1 minecraft:emerald"), gifts(mailFor(ALICE).get(0)));
        assertFalse(Files.exists(letterFile(id)));
    }

    @Test
    void anEmptyOutsideAnswerFallsBackToTheConfig() throws IOException {
        cfg.penPals.get(0).externalReplies = true;
        String id = writeOutside("Hello", 1000);
        outbox("a.json", "{\"replyTo\": \"" + id + "\", \"pages\": [\" \"]}");
        assertTrue(text(mailFor(ALICE).get(0)).startsWith("Dear Alice,"));
    }

    @Test
    void theSameLetterAfterACrashIsStillOneAnswer() throws IOException {
        cfg.penPals.get(0).externalReplies = true;
        String id = writeOutside("Hello", 1000);
        writeOutside("Hello", 1000); // the store from before its arrival was read again
        assertEquals(1, Mail.store().penPalPending.size());
        outbox("a.json", "{\"replyTo\": \"" + id + "\", \"body\": \"Hi\"}");
        assertEquals(1, mailFor(ALICE).size());
    }

    @Test
    void whenTheFileCannotBeWrittenTheAnswerComesAtOnce() throws IOException {
        cfg.penPals.get(0).externalReplies = true;
        Files.writeString(config.resolve("postbox_penpals"), "a file where the folder should be");
        write(ALICE, "Alice", "Hello", 1000);
        assertEquals(1, mailFor(ALICE).size());
        assertTrue(Mail.store().penPalPending.isEmpty());
    }

    // --- outbox ---

    @Test
    void aRewardIsNotDroppedWhenTheQueueIsFullTextIs() throws IOException {
        cfg.maxQueued = 1;
        Mail.queueOf(ALICE).add(new Mail.Letter());
        String head = "{\"toUuid\": \"" + ALICE + "\", \"toName\": \"Alice\", \"from\": \"Mod\", \"body\": \"hi\"";
        outbox("text.json", head + "}");
        outbox("unusable.json", head + ", \"items\": [{\"id\": \"minecraft:nope\", \"count\": 1}]}");
        assertTrue(mailFor(ALICE).isEmpty());
        outbox("reward.json", head + ", \"items\": [{\"id\": \"minecraft:diamond\", \"count\": 3}]}");
        assertEquals(1, mailFor(ALICE).size());
        assertEquals(List.of("3 minecraft:diamond"), gifts(mailFor(ALICE).get(0)));
    }

    @Test
    void theOutboxCannotWriteToAPenPal() throws IOException {
        outbox("a.json", "{\"toUuid\": \"" + CASTLE + "\", \"toName\": \"Castle\", \"from\": \"Mod\", \"body\": \"x\"}");
        assertTrue(Mail.store().inTransit.isEmpty());
        assertTrue(Mail.store().queues.isEmpty());
    }

    // --- the first letter ---

    @Test
    void theFirstLetterComesOnceWithWhatALetterToCastleCosts() {
        Tutorial.send(TestGame.REGISTRIES, ALICE, "Alice", cfg);
        restart();
        Tutorial.send(TestGame.REGISTRIES, ALICE, "Alice", cfg);

        List<Mail.Letter> mail = mailFor(ALICE);
        assertEquals(1, mail.size());
        assertEquals("Postmaster", mail.get(0).from);
        assertEquals(List.of("3 minecraft:emerald", "1 minecraft:writable_book"), gifts(mail.get(0)));
        assertTrue(text(mail.get(0)).contains("3x Emerald\n1x Book and Quill"), text(mail.get(0)));
        ItemStack parcel = Mail.unpack(TestGame.REGISTRIES, mail.get(0));
        ItemStackTemplate book = parcel.get(DataComponents.BUNDLE_CONTENTS).items().get(0);
        assertEquals("How to Send Mail", book.create().getHoverName().getString());
    }

    @Test
    void whoIsSkippedOrSwitchedOffIsNotRecorded() {
        cfg.tutorialSkipNames.add("bot_*");
        Tutorial.send(TestGame.REGISTRIES, BOB, "Bot_1", cfg);
        cfg.tutorialEnabled = false;
        Tutorial.send(TestGame.REGISTRIES, ALICE, "Alice", cfg);
        assertTrue(Mail.store().inTransit.isEmpty());
        assertTrue(Mail.store().tutorialSent.isEmpty(), "they get it once it is switched on");
    }

    @Test
    void aLetterThatCannotBeRecordedIsNotSent() throws IOException {
        Files.createDirectory(config.resolve("postbox_mail.json.tmp")); // every save fails
        Tutorial.send(TestGame.REGISTRIES, ALICE, "Alice", cfg);
        assertTrue(Mail.store().inTransit.isEmpty());
        assertTrue(Mail.store().tutorialSent.isEmpty());
        Files.delete(config.resolve("postbox_mail.json.tmp"));
        Tutorial.send(TestGame.REGISTRIES, ALICE, "Alice", cfg);
        assertEquals(1, mailFor(ALICE).size());
    }

    // --- the store ---

    @Test
    void aStoreFromBefore020Loads() throws IOException {
        Files.writeString(config.resolve("postbox_mail.json"), "{\"boxes\": [], \"queues\": {\"" + ALICE
                + "\": [{\"from\": \"Bob\", \"toUuid\": \"" + ALICE + "\", \"stack\": {\"id\": \"minecraft:written_book\"}}]},"
                + " \"inTransit\": []}");
        Mail.useFolder(config);
        assertEquals(1, Mail.queueOf(ALICE).size());
        assertFalse(Mail.unpack(TestGame.REGISTRIES, Mail.queueOf(ALICE).get(0)).isEmpty());
        write(ALICE, "Alice", "Hello", 1);
        assertEquals(1, mailFor(ALICE).size());
    }

    @Test
    void grantsAreNotedOncePerPlayerAndSurviveARestart() {
        Mail.Letter letter = new Mail.Letter();
        letter.toUuid = ALICE;
        Achievements.note(letter);
        assertTrue(Mail.store().grants.isEmpty(), "an ordinary letter completes nothing");
        letter.advancement = "postbox:pen_pal";
        Achievements.note(letter);
        Achievements.note(letter);
        letter.toUuid = "nobody";
        Achievements.note(letter);
        restart();
        assertEquals(Map.of(ALICE, List.of("postbox:pen_pal")), Mail.store().grants);
    }

    @Test
    void brokenEntriesInAnEditedStoreAreLeftOut() throws IOException {
        Files.writeString(config.resolve("postbox_mail.json"), "{\"penPalPending\": [null, {\"id\": \"../x\","
                + " \"penPal\": \"Castle\", \"playerUuid\": \"" + ALICE + "\"}, {\"id\": \"ok\", \"penPal\": \"Castle\","
                + " \"playerUuid\": \"" + ALICE + "\"}], \"grants\": null, \"tutorialSent\": null}");
        Mail.useFolder(config);
        assertEquals(1, Mail.store().penPalPending.size());
        assertNull(Mail.store().grants.get(ALICE));
        PenPals.sweep(TestGame.REGISTRIES, cfg);
        assertEquals(1, mailFor(ALICE).size());
        assertEquals(new ArrayList<>(), Mail.store().penPalPending);
        assertTrue(new Gson().toJson(Mail.store()).contains("postbox:pen_pal"));
    }
}
