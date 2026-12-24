package com.k33bz.postbox;

import java.util.ArrayDeque;

/** At most so many in any 60 minutes. Kept in memory, so a restart starts over. */
public final class HourlyLimit {
    private static final long HOUR_MS = 3_600_000;
    private final ArrayDeque<Long> taken = new ArrayDeque<>();

    /** Whether one more is allowed now; {@code max} 0 = no limit. */
    public boolean open(int max, long nowMs) {
        while (!taken.isEmpty() && nowMs - taken.peekFirst() >= HOUR_MS) {
            taken.removeFirst();
        }
        return max <= 0 || taken.size() < max;
    }

    public void count(long nowMs) {
        taken.addLast(nowMs);
    }
}
