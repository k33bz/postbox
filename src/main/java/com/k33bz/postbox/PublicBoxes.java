package com.k33bz.postbox;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Public (server-owned) mailboxes: raised from the console with {@code /postbox raise}, owned by
 * no player. Anyone may collect their OWN waiting letters at one, which is how a player without
 * a mailbox of their own reads mail. Pure helpers, no Minecraft types, so they are unit tested.
 */
public final class PublicBoxes {
    private PublicBoxes() {
    }

    /** Longest name a public box may carry (the label reads {@code <name> Mailbox}). */
    public static final int MAX_NAME = 24;

    /**
     * What a mailbox is called on its floating label and in its screens. A player's box is
     * {@code <owner>'s Mailbox}; a public box belongs to nobody, so it is {@code <name> Mailbox}
     * ("Public Mailbox", "Town Hall Mailbox").
     */
    public static String label(String name, boolean pub) {
        return pub ? name + " Mailbox" : name + "'s Mailbox";
    }

    /**
     * The owner id of the public box called {@code name}: a name-based UUID in its own namespace,
     * so it is stable across restarts and can never equal a real or an offline-mode player's id
     * (those hash {@code OfflinePlayer:<name>}).
     */
    public static String ownerId(String name) {
        return UUID.nameUUIDFromBytes(("PostboxPublic:" + name).getBytes(StandardCharsets.UTF_8)).toString();
    }

    /** Letters, digits, space, underscore and hyphen; 1 to {@link #MAX_NAME} characters. */
    public static boolean validName(String name) {
        if (name == null || name.isEmpty() || name.length() > MAX_NAME || !name.equals(name.trim())) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!(Character.isLetterOrDigit(c) || c == ' ' || c == '_' || c == '-')) {
                return false;
            }
        }
        return true;
    }
}
