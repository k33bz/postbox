package com.k33bz.postbox;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a book page shows: at most 200 characters, and 14 lines of 19 characters when words wrap. */
final class PageLimits {
    private PageLimits() {
    }

    static void check(String page) {
        assertFalse(page.isBlank());
        assertTrue(page.length() <= 200, page.length() + " characters:\n" + page);
        assertTrue(lines(page) <= 14, lines(page) + " lines:\n" + page);
    }

    /** Counted separately from LetterText, so that a mistake there does not hide itself. */
    static int lines(String page) {
        int lines = 0;
        for (String raw : page.split("\n", -1)) {
            int column = 0;
            lines++;
            for (String word : raw.split(" ")) {
                int needs = column == 0 ? word.length() : column + 1 + word.length();
                if (needs <= 19) {
                    column = needs;
                    continue;
                }
                if (column > 0) {
                    lines++;
                }
                lines += Math.max(0, (word.length() - 1) / 19);
                column = word.isEmpty() ? 0 : (word.length() - 1) % 19 + 1;
            }
        }
        return lines;
    }
}
