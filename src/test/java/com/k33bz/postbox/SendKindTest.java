package com.k33bz.postbox;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SendKindTest {

    @Test
    void readsTheWordsTheFormSends() {
        for (SendKind kind : SendKind.values()) {
            assertEquals(kind, SendKind.parse(kind.word()));
        }
        assertEquals(SendKind.ITEM, SendKind.parse(" Item "));
    }

    @Test
    void theOldToggleStillWorks() {
        assertEquals(SendKind.BOOK, SendKind.parse("true"));
        assertEquals(SendKind.MESSAGE, SendKind.parse("false"));
    }

    @Test
    void anythingElseIsAMessageSoNothingLeavesTheHandByAccident() {
        assertEquals(SendKind.MESSAGE, SendKind.parse("items"));
        assertEquals(SendKind.MESSAGE, SendKind.parse(""));
        assertEquals(SendKind.MESSAGE, SendKind.parse(null));
    }
}
