package com.k33bz.postbox;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParcelsTest {

    @Test
    void split_keepsSmallCountsWhole() {
        assertEquals(List.of(16), Parcels.split(16, 64, 26));
        assertEquals(List.of(64), Parcels.split(64, 64, 26));
    }

    @Test
    void split_cutsAtTheStackSize() {
        assertEquals(List.of(64, 64, 2), Parcels.split(130, 64, 26));
        assertEquals(List.of(16, 4), Parcels.split(20, 16, 26));
        assertEquals(List.of(1, 1, 1), Parcels.split(3, 1, 26));
    }

    @Test
    void split_neverExceedsTheRoomLeft() {
        assertEquals(List.of(1, 1), Parcels.split(5, 1, 2));
        assertTrue(Parcels.split(5, 64, 0).isEmpty());
    }

    @Test
    void split_rejectsNonsense() {
        assertTrue(Parcels.split(0, 64, 26).isEmpty());
        assertTrue(Parcels.split(-4, 64, 26).isEmpty());
        assertTrue(Parcels.split(4, 0, 26).isEmpty());
    }

    @Test
    void split_capsAHugeCount() {
        List<Integer> stacks = Parcels.split(Integer.MAX_VALUE, 64, 1000);
        assertEquals(Parcels.MAX_STACKS, stacks.size());
        assertEquals(Parcels.MAX_COUNT, stacks.stream().mapToInt(Integer::intValue).sum());
    }
}
