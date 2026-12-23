package com.k33bz.postbox;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PublicBoxesTest {
    @Test
    void ownerIdIsStableAndPerName() {
        assertEquals(PublicBoxes.ownerId("Admin"), PublicBoxes.ownerId("Admin"));
        assertNotEquals(PublicBoxes.ownerId("Admin"), PublicBoxes.ownerId("admin"));
        assertEquals(36, PublicBoxes.ownerId("Admin").length());
    }

    @Test
    void ownerIdNeverCollidesWithAnOfflinePlayerOfTheSameName() {
        String offline = UUID.nameUUIDFromBytes("OfflinePlayer:Admin".getBytes(StandardCharsets.UTF_8)).toString();
        assertNotEquals(offline, PublicBoxes.ownerId("Admin"));
    }

    @Test
    void namesAreLimitedToSafeLabelText() {
        assertTrue(PublicBoxes.validName("Admin"));
        assertTrue(PublicBoxes.validName("Town Hall-2_b"));
        assertTrue(PublicBoxes.validName("x".repeat(PublicBoxes.MAX_NAME)));
        assertFalse(PublicBoxes.validName("x".repeat(PublicBoxes.MAX_NAME + 1)));
        assertFalse(PublicBoxes.validName(""));
        assertFalse(PublicBoxes.validName(null));
        assertFalse(PublicBoxes.validName(" Admin"));
        assertFalse(PublicBoxes.validName("Ad\"min"));
        assertFalse(PublicBoxes.validName("Ad\\min"));
        assertFalse(PublicBoxes.validName("A\u00a7cB"));
    }

    @Test
    void aPublicBoxIsNotSomebodys() {
        assertEquals("Public Mailbox", PublicBoxes.label("Public", true));
        assertEquals("Town Hall Mailbox", PublicBoxes.label("Town Hall", true));
        assertEquals("Steve's Mailbox", PublicBoxes.label("Steve", false));
    }
}
