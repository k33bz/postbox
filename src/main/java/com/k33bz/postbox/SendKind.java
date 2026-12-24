package com.k33bz.postbox;

import java.util.Locale;

/** What the send form puts in the mail: the {@code book} drop-down and the command's third word. */
public enum SendKind {
    /** The typed message, as a postcard. */
    MESSAGE,
    /** The typed message and the whole stack in the sender's main hand, as a parcel. */
    ITEM,
    /** The book in the sender's main hand, and nothing else. */
    BOOK;

    /** The word the form and the command use for this kind. */
    public String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Read the command's word. {@code true} and {@code false} are what the form sent before items
     * could be mailed (a "send held book" toggle); anything unknown is a plain message.
     */
    public static SendKind parse(String word) {
        String w = word == null ? "" : word.trim().toLowerCase(Locale.ROOT);
        return switch (w) {
            case "item" -> ITEM;
            case "book", "true" -> BOOK;
            default -> MESSAGE;
        };
    }
}
