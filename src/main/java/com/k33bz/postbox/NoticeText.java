package com.k33bz.postbox;

import java.util.ArrayList;
import java.util.List;

/**
 * Game-independent helpers for the "You've got mail" notice and for system letters that arrive
 * with their own pages. No Minecraft classes, so it is unit-testable.
 */
public final class NoticeText {
    private NoticeText() {
    }

    /** Vanilla caps a written book's title at 32 characters. */
    static final int MAX_TITLE = 32;
    static final int MAX_PAGES = 50;
    static final int MAX_PAGE_CHARS = 1024;

    public static String notice(int count) {
        return count > 1 ? "You've got mail (" + count + ")" : "You've got mail";
    }

    /**
     * One RGB colour per character of {@code text}, walking once round the hue wheel (red through
     * violet). Spaces keep the wheel moving so the colours stay evenly spread across the words.
     */
    public static int[] rainbow(String text) {
        int n = text.length();
        int[] out = new int[n];
        for (int i = 0; i < n; i++) {
            out[i] = hue(n <= 1 ? 0.0 : (i * 0.83) / (n - 1)); // stop short of wrapping back to red
        }
        return out;
    }

    /** Fully saturated, full-value colour for a hue in [0, 1). */
    static int hue(double h) {
        double x = (h - Math.floor(h)) * 6.0;
        int sector = (int) x;
        int rise = (int) Math.round((x - sector) * 255);
        int fall = 255 - rise;
        return switch (sector) {
            case 0 -> rgb(255, rise, 0);
            case 1 -> rgb(fall, 255, 0);
            case 2 -> rgb(0, 255, rise);
            case 3 -> rgb(0, fall, 255);
            case 4 -> rgb(rise, 0, 255);
            default -> rgb(255, 0, fall);
        };
    }

    private static int rgb(int r, int g, int b) {
        return (r << 16) | (g << 8) | b;
    }

    /** Book title for a system letter: trimmed, capped, never blank. */
    public static String title(String raw) {
        String t = raw == null ? "" : raw.trim();
        if (t.isEmpty()) {
            return "Postcard";
        }
        return t.length() > MAX_TITLE ? t.substring(0, MAX_TITLE) : t;
    }

    /** Sender-supplied pages, cleaned: blanks dropped, count and length capped. Empty when none usable. */
    public static List<String> pages(List<String> raw) {
        List<String> out = new ArrayList<>();
        if (raw == null) {
            return out;
        }
        for (String p : raw) {
            if (p == null || p.isBlank()) {
                continue;
            }
            out.add(p.length() > MAX_PAGE_CHARS ? p.substring(0, MAX_PAGE_CHARS) : p);
            if (out.size() >= MAX_PAGES) {
                break;
            }
        }
        return out;
    }
}
