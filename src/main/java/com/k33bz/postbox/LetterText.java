package com.k33bz.postbox;

import java.util.ArrayList;
import java.util.List;

/**
 * Game-independent text handling for letters: reading what the send form delivers, cutting text into
 * pages a book can show, and preparing a letter for an outside program. No Minecraft classes, so it
 * is unit-testable.
 */
public final class LetterText {
    private LetterText() {
    }

    /** A book page shows 14 lines of roughly 19 characters; anything beyond that is clipped. */
    static final int PAGE_LINES = 14;
    static final int LINE_CHARS = 19;
    static final int PAGE_CHARS = 200;
    /** Longest letter text handed to an outside program. */
    static final int OUTSIDE_CHARS = 2000;

    /**
     * The first {@code max} characters, never ending in half of a surrogate pair (an emoji cut in
     * two is not valid text, and a store holding one could not be written as UTF-8).
     */
    public static String cut(String s, int max) {
        if (s.length() <= max) {
            return s;
        }
        int end = max > 0 && Character.isHighSurrogate(s.charAt(max - 1)) ? max - 1 : max;
        return s.substring(0, end);
    }

    /**
     * A message as its author typed it. The form's command puts an extra space in front of the
     * message, which marks it as coming from the form (and keeps an empty field a valid command).
     * The vanilla client escapes text it puts into a form command: quotes, backslashes and line
     * breaks arrive as {@code \"}, {@code \\} and {@code \n}. Undo that; leave text from a command
     * typed by hand alone.
     */
    public static String typed(String raw) {
        if (raw == null || !raw.startsWith(" ")) {
            return raw == null ? "" : raw;
        }
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 1; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c != '\\' || i + 1 >= raw.length()) {
                out.append(c);
                continue;
            }
            char next = raw.charAt(++i);
            switch (next) {
                case '\\', '"', '\'' -> out.append(next);
                case 'n' -> out.append('\n');
                case 't' -> out.append(' ');
                case 'r', 'b', 'f' -> {
                    // control characters a page cannot show
                }
                case 'x' -> i = Math.min(raw.length() - 1, i + 2); // two hex digits, also a control character
                default -> out.append('\\').append(next);
            }
        }
        return out.toString();
    }

    /**
     * Cut a message into pages that a book really shows, at a space or a line break where there is
     * one. Blank text gives no pages.
     */
    public static List<String> fold(String text) {
        List<String> pages = new ArrayList<>();
        int start = 0;
        while (text != null && start < text.length()) {
            int end = pageEnd(text, start);
            String page = text.substring(start, end).stripTrailing();
            if (!page.isBlank()) {
                pages.add(page);
            }
            start = end;
        }
        return pages;
    }

    /** Whether one page of a book shows all of {@code page}. */
    public static boolean fits(String page) {
        return pageEnd(page, 0) >= page.length();
    }

    /** Where the page starting at {@code start} has to end, wrapping words the way a book does. */
    private static int pageEnd(String text, int start) {
        int line = 1;
        int column = 0;
        int word = 0;       // characters of the current word that are on this line
        int breakAt = -1;   // just after the last space or line break
        int i = start;
        for (; i < text.length() && i - start < PAGE_CHARS; i++) {
            char c = text.charAt(i);
            if (c == '\n') {
                line++;
                column = 0;
                word = 0;
                breakAt = i + 1;
            } else if (c == ' ') {
                column++;
                word = 0;
                breakAt = i + 1;
            } else {
                column++;
                word++;
                if (column > LINE_CHARS) { // the word moves to the next line; an endless one is cut
                    line++;
                    word = word > LINE_CHARS ? 1 : word;
                    column = word;
                }
            }
            if (line > PAGE_LINES) {
                break;
            }
        }
        if (i >= text.length()) {
            return text.length();
        }
        if (breakAt > start) {
            return breakAt;
        }
        return i - start > 1 && Character.isHighSurrogate(text.charAt(i - 1)) ? i - 1 : i;
    }

    /**
     * A whole letter as one text for an outside program: pages joined by line breaks, every other
     * control character removed, at most {@link #OUTSIDE_CHARS} characters.
     */
    public static String forOutside(List<String> pages) {
        String joined = String.join("\n", pages);
        StringBuilder out = new StringBuilder(joined.length());
        for (int i = 0; i < joined.length(); i++) {
            char c = joined.charAt(i);
            if (c == '\n' || !Character.isISOControl(c)) {
                out.append(c);
            }
        }
        return cut(out.toString(), OUTSIDE_CHARS);
    }
}
