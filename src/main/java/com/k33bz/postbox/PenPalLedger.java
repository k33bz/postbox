package com.k33bz.postbox;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Who is waiting for an answer from a pen pal, and who has already had the first one. Works on the
 * lists kept in the mail store, without Minecraft types, so "exactly one answer per letter" and
 * "one gift per player" are unit-tested.
 */
public final class PenPalLedger {
    private PenPalLedger() {
    }

    /** One letter that was handed to an outside program and is not answered yet. */
    public static final class Pending {
        public String id;
        /** The pen pal's name as it was when the letter arrived (also the name of its folder). */
        public String penPal;
        public String playerUuid;
        public String playerName;
        /** When postbox stops waiting and sends the answer from the config. */
        public long dueAtMs;
    }

    /**
     * The id of one letter to a pen pal. Worked out from the letter instead of drawn at random: when
     * a crash makes the same letter arrive twice, it is the same letter with the same file again.
     */
    public static String letterId(String penPalId, String playerUuid, long sentAtMs) {
        return UUID.nameUUIDFromBytes(("PostboxPenPalLetter:" + penPalId + ":" + playerUuid + ":" + sentAtMs)
                .getBytes(StandardCharsets.UTF_8)).toString();
    }

    /** Ids and pen pal names end up in a file path, also when they come out of a hand-edited store. */
    public static boolean valid(Pending p) {
        return p != null && p.id != null && p.id.matches("[A-Za-z0-9-]{1,64}") && PenPal.validName(p.penPal);
    }

    /** Whether {@code playerUuid} is still owed an answer by that pen pal. */
    public static boolean waiting(List<Pending> pending, String penPalId, String playerUuid) {
        for (Pending p : pending) {
            if (playerUuid.equals(p.playerUuid) && penPalId.equals(PenPal.id(p.penPal))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Claim the letter {@code id} for answering: it leaves the list. Null when there is no such
     * letter (any more). Everyone who answers goes through here, so a letter is answered once
     * whether the outside program, a second answer or the deadline comes first.
     */
    public static Pending claim(List<Pending> pending, String id) {
        for (int i = 0; i < pending.size(); i++) {
            if (pending.get(i).id.equals(id)) {
                return pending.remove(i);
            }
        }
        return null;
    }

    /** The letters nobody answered in time. They stay in the list until {@link #claim}ed. */
    public static List<Pending> due(List<Pending> pending, long nowMs) {
        List<Pending> out = new ArrayList<>();
        for (Pending p : pending) {
            if (p.dueAtMs <= nowMs) {
                out.add(p);
            }
        }
        return out;
    }

    /** Whether this player has never been answered by that pen pal ({@code penPalGifts} in the store). */
    public static boolean firstAnswer(Map<String, List<String>> given, String penPalId, String playerUuid) {
        List<String> players = given.get(penPalId);
        return players == null || !players.contains(playerUuid);
    }

    /** Remember that this player has had the first answer, and with it the gift. */
    public static void markAnswered(Map<String, List<String>> given, String penPalId, String playerUuid) {
        List<String> players = given.computeIfAbsent(penPalId, k -> new ArrayList<>());
        if (!players.contains(playerUuid)) {
            players.add(playerUuid);
        }
    }
}
