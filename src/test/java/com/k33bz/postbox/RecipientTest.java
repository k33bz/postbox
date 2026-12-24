package com.k33bz.postbox;

import com.k33bz.postbox.Sender.Recipient;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RecipientTest {

    /** In the order Sender looks: online, then recently seen, then mailbox owners. */
    private static final List<Recipient> KNOWN = List.of(
            new Recipient("u-alice", "alice", true),
            new Recipient("u-bob-lower", "bob", false),
            new Recipient("u-bob", "Bob", false));

    @Test
    void theExactNameWinsOverAnotherSpellingSeenEarlier() {
        assertEquals("u-bob", Sender.byName(KNOWN, "Bob").uuid());
        assertEquals("u-bob-lower", Sender.byName(KNOWN, "bob").uuid());
    }

    @Test
    void anotherSpellingIsFoundWhenNobodyHasExactlyThisName() {
        assertEquals("u-alice", Sender.byName(KNOWN, "ALICE").uuid());
        assertEquals("u-bob-lower", Sender.byName(KNOWN, "BOB").uuid());
        assertNull(Sender.byName(KNOWN, "carol"));
    }
}
