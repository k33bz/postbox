package com.k33bz.postbox;

import java.util.ArrayList;
import java.util.List;

/**
 * Game-independent half of parcel mail: how an outbox request's gift list is cut into stacks.
 * No Minecraft classes, so it is unit-testable.
 */
public final class Parcels {
    private Parcels() {
    }

    /** Most stacks one parcel carries besides its letter; further gifts are left out. */
    public static final int MAX_STACKS = 26;
    /** Largest count accepted for one gift line; anything above is cut to this. */
    public static final int MAX_COUNT = 64 * MAX_STACKS;

    /**
     * Cut {@code count} of an item whose stacks hold {@code maxStack} into stack sizes, never
     * returning more than {@code room} stacks. A count below 1, a stack size below 1 or no room
     * gives an empty list.
     */
    public static List<Integer> split(int count, int maxStack, int room) {
        List<Integer> out = new ArrayList<>();
        if (count < 1 || maxStack < 1 || room < 1) {
            return out;
        }
        int left = Math.min(count, MAX_COUNT);
        while (left > 0 && out.size() < room) {
            int n = Math.min(left, maxStack);
            out.add(n);
            left -= n;
        }
        return out;
    }
}
