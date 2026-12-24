package com.k33bz.postbox;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HourlyLimitTest {

    @Test
    void anHourLaterThereIsRoomAgain() {
        HourlyLimit limit = new HourlyLimit();
        for (int i = 0; i < 3; i++) {
            assertTrue(limit.open(3, 1000 + i));
            limit.count(1000 + i);
        }
        assertFalse(limit.open(3, 2000));
        assertFalse(limit.open(3, 1000 + 3_599_999));
        assertTrue(limit.open(3, 1000 + 3_600_000), "the first one is an hour old");
        limit.count(1000 + 3_600_000);
        assertFalse(limit.open(3, 1000 + 3_600_000), "only that one");
    }

    @Test
    void zeroMeansNoLimit() {
        HourlyLimit limit = new HourlyLimit();
        for (int i = 0; i < 1000; i++) {
            assertTrue(limit.open(0, i));
            limit.count(i);
        }
        assertFalse(limit.open(1000, 1000), "they still count when a limit is set");
    }
}
