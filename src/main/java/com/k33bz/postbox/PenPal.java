package com.k33bz.postbox;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * A pen pal: a correspondent who is not a player and answers letters ("Castle"). One entry of
 * {@code penPals} in {@code config/postbox.json}, with the rules that need no game. Public fields
 * for Gson; a key missing from an entry keeps the value given here. {@code {player}} in a page
 * becomes the player's name.
 */
public final class PenPal {
    /** Who the letters go to: 1 to 16 letters, digits or underscores, like a player name. */
    public String name;
    public boolean enabled = true;
    /** Advancement completed when the answer arrives; blank = none. */
    public String advancement = "postbox:pen_pal";
    /** Sent along with the first answer to each player, as a parcel. */
    public List<Gift> gifts = new ArrayList<>(List.of(new Gift("minecraft:emerald", 1)));
    public String replyTitle = "An Answer for You";
    /** The first answer to a player. */
    public List<String> replyPages = new ArrayList<>(List.of(
            "Dear {player},\n\nYour letter arrived, so now you know how the mail works.\n\n"
                    + "The gift in this parcel is yours to keep.",
            "You can write to any player the same way, online or not.\n\nWrite again any time. I always answer."));
    /** Every later answer. */
    public List<String> laterPages = new ArrayList<>(List.of(
            "Dear {player},\n\nThank you for writing again. It is good to get mail.\n\n"
                    + "I hope your travels go well."));
    /**
     * Hand each letter to an outside program ({@code config/postbox_penpals/<name>/<id>.json}) and
     * wait for its answer in the outbox instead of answering at once.
     */
    public boolean externalReplies = false;
    /** How long to wait for the outside program before the answer above is sent, seconds. */
    public int externalWaitSeconds = 240;

    public PenPal() {
    }

    public PenPal(String name) {
        this.name = name;
    }

    /**
     * The mail id of the pen pal called {@code name}: a name-based UUID in its own namespace, so it
     * is stable across restarts and can never equal a player's id, a real one or an offline-mode one.
     */
    public static String id(String name) {
        return UUID.nameUUIDFromBytes(("PostboxPenPal:" + name.toLowerCase(Locale.ROOT))
                .getBytes(StandardCharsets.UTF_8)).toString();
    }

    /** The name is a command word and a folder name, so nothing else is accepted. */
    public static boolean validName(String name) {
        return name != null && name.matches("[A-Za-z0-9_]{1,16}");
    }

    /**
     * The entries that can be used: a valid name, and the first of each name (upper and lower case
     * are the same name). Every other entry adds one line to {@code problems}.
     */
    public static List<PenPal> usable(List<PenPal> entries, List<String> problems) {
        List<PenPal> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (PenPal p : entries) {
            if (p == null || !validName(p.name)) {
                problems.add("penPals entry '" + (p == null ? null : p.name) + "' is ignored: a name is 1 to 16 "
                        + "letters, digits or underscores");
            } else if (!seen.add(p.name.toLowerCase(Locale.ROOT))) {
                problems.add("penPals entry '" + p.name + "' is ignored: that name is already taken");
            } else {
                out.add(p);
            }
        }
        return out;
    }

    /** Pull one entry into a shape the mail engine can run on. */
    public void sanitize() {
        advancement = advancement == null ? "" : advancement.trim();
        gifts = gifts == null ? new ArrayList<>() : gifts;
        replyTitle = replyTitle == null ? "" : replyTitle;
        replyPages = replyPages == null ? new ArrayList<>() : replyPages;
        laterPages = laterPages == null ? new ArrayList<>() : laterPages;
        externalWaitSeconds = Math.clamp(externalWaitSeconds, 5, 3600);
    }

    /** The configured answer for a player: never empty, whatever the config says. */
    public List<String> answer(boolean first, String player) {
        List<String> pages = NoticeText.pages(first ? replyPages : laterPages);
        if (pages.isEmpty()) {
            pages = List.of("Dear {player},\n\nThank you for your letter.");
        }
        String name = player == null || player.isBlank() ? "friend" : player;
        return pages.stream().map(p -> p.replace("{player}", name)).toList();
    }
}
