package com.k33bz.postbox;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoticeTextTest {

    @Test
    void notice_countsOnlyWhenMoreThanOne() {
        assertEquals("You've got mail", NoticeText.notice(1));
        assertEquals("You've got mail (3)", NoticeText.notice(3));
    }

    @Test
    void rainbow_startsRedAndSpreadsAcrossTheWheel() {
        int[] c = NoticeText.rainbow(NoticeText.notice(1));
        assertEquals(NoticeText.notice(1).length(), c.length);
        assertEquals(0xFF0000, c[0]);
        Set<Integer> distinct = new HashSet<>();
        for (int v : c) {
            assertTrue(v >= 0 && v <= 0xFFFFFF);
            distinct.add(v);
        }
        assertEquals(c.length, distinct.size(), "every character gets its own colour");
        int last = c[c.length - 1];
        assertTrue((last & 0xFF) == 0xFF && ((last >> 8) & 0xFF) == 0, "ends in the violet range, not back at red");
    }

    @Test
    void rainbow_handlesTinyStrings() {
        assertEquals(0, NoticeText.rainbow("").length);
        assertEquals(0xFF0000, NoticeText.rainbow("x")[0]);
    }

    @Test
    void hue_hitsThePrimaries() {
        assertEquals(0xFF0000, NoticeText.hue(0.0));
        assertEquals(0x00FF00, NoticeText.hue(1.0 / 3));
        assertEquals(0x0000FF, NoticeText.hue(2.0 / 3));
        assertEquals(0xFF0000, NoticeText.hue(1.0));
    }

    @Test
    void title_isTrimmedCappedAndNeverBlank() {
        assertEquals("Postcard", NoticeText.title(null));
        assertEquals("Postcard", NoticeText.title("  "));
        assertEquals("Welcome", NoticeText.title(" Welcome "));
        assertEquals(32, NoticeText.title("x".repeat(80)).length());
    }

    @Test
    void pages_dropBlanksAndCapSizeAndCount() {
        assertTrue(NoticeText.pages(null).isEmpty());
        assertEquals(List.of("a", "b"), NoticeText.pages(Arrays.asList("a", null, " ", "b")));
        assertEquals(1024, NoticeText.pages(List.of("y".repeat(5000))).get(0).length());
        List<String> many = new ArrayList<>();
        for (int i = 0; i < 80; i++) {
            many.add("p" + i);
        }
        assertEquals(50, NoticeText.pages(many).size());
    }
}
