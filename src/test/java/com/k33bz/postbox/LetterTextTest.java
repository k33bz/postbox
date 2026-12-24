package com.k33bz.postbox;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LetterTextTest {

    private static final String SMILE = "\uD83D\uDE00"; // one emoji, two chars

    /** The words of a text, whatever they are separated by. */
    private static String words(String s) {
        return String.join(" ", s.trim().split("\\s+"));
    }

    @Test
    void cut_neverSplitsAnEmoji() {
        assertEquals("ab", LetterText.cut("abcd", 2));
        assertEquals("a", LetterText.cut("a" + SMILE, 2));
        assertEquals("a" + SMILE, LetterText.cut("a" + SMILE + "b", 3));
        assertEquals("", LetterText.cut("abc", 0));
    }

    @Test
    void typed_undoesTheFormsEscaping() {
        // what the client sends for: don't say "hi"<newline>C:\new
        assertEquals("don't say \"hi\"\nC:\\new", LetterText.typed(" don\\'t say \\\"hi\\\"\\nC:\\\\new"));
        assertEquals("", LetterText.typed(" "));
        assertEquals(" indented", LetterText.typed("  indented"));
        assertEquals("ends in \\", LetterText.typed(" ends in \\"));
    }

    @Test
    void typed_leavesACommandTypedByHandAlone() {
        assertEquals("C:\\new", LetterText.typed("C:\\new"));
        assertEquals("", LetterText.typed(""));
        assertEquals("", LetterText.typed(null));
    }

    @Test
    void fold_keepsEveryWordAndEveryPageFits() {
        String text = "The quick brown fox jumps over the lazy dog, and then it does so again. ".repeat(60);
        List<String> pages = LetterText.fold(text);
        assertTrue(pages.size() > 10);
        for (String p : pages) {
            assertTrue(p.length() <= 200, p);
            assertTrue(PageLimits.lines(p) <= 14, p);
            assertTrue(LetterText.fits(p), p);
        }
        assertEquals(words(text), words(String.join(" ", pages)));
    }

    @Test
    void fold_breaksWhereTheAuthorBroke() {
        List<String> pages = LetterText.fold("line\n".repeat(20));
        assertEquals(2, pages.size());
        assertEquals(14, pages.get(0).split("\n").length);
        assertEquals(6, pages.get(1).split("\n").length);
    }

    @Test
    void fold_cutsAnEndlessWordWithoutLosingAnything() {
        String text = SMILE.repeat(700);
        List<String> pages = LetterText.fold(text);
        assertEquals(text, String.join("", pages));
        for (String p : pages) {
            assertTrue(p.length() <= 200);
            assertFalse(Character.isHighSurrogate(p.charAt(p.length() - 1)), "an emoji was cut in two");
        }
    }

    @Test
    void fold_ofNothingIsNoPages() {
        assertTrue(LetterText.fold("").isEmpty());
        assertTrue(LetterText.fold(null).isEmpty());
        assertTrue(LetterText.fold(" \n ".repeat(200)).isEmpty());
    }

    @Test
    void forOutside_joinsPagesAndDropsControlCharacters() {
        assertEquals("one\ntwo", LetterText.forOutside(List.of("o\u0000n\u001be\r", "t\u007fw\u0085o")));
        assertEquals("", LetterText.forOutside(List.of()));
        String longText = LetterText.forOutside(List.of("a".repeat(1500), "b".repeat(1500)));
        assertEquals(2000, longText.length());
        assertTrue(longText.startsWith("a".repeat(1500) + "\nb"));
    }
}
