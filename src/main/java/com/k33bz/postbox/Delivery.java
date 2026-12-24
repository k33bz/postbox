package com.k33bz.postbox;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Mail travels. A sweep on the server tick moves arrived letters into the recipient's inbox
 * (or their queue when the box is full or missing), chimes at the box, raises the flag, and —
 * for express letters landing in a loaded chunk — stages the wandering-trader courier scene.
 * The scene never gates delivery: unloaded chunk or failed pathing just means quiet mail.
 */
public final class Delivery {
    private Delivery() {
    }

    /** Move every due letter out of the in-transit list. */
    public static void sweep(MinecraftServer server, PostboxConfig cfg) {
        var inTransit = Mail.store().inTransit;
        if (inTransit.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        // Collected first: a letter to a pen pal puts its answer into the same list
        List<Mail.Letter> due = new ArrayList<>();
        for (Mail.Letter letter : inTransit) {
            if (letter.arriveAtMs <= now) {
                due.add(letter);
            }
        }
        if (due.isEmpty()) {
            return;
        }
        for (Mail.Letter letter : due) {
            // One at a time: the store may be saved in between, and must hold the ones still to come
            inTransit.remove(letter);
            try {
                deliver(server, letter, cfg);
            } catch (RuntimeException e) {
                // Not in any mailbox or queue: keep it, and try again in a minute
                Postbox.LOGGER.error("[postbox] a letter to {} could not be delivered; it stays in transit",
                        letter.toName, e);
                letter.arriveAtMs = now + 60_000L;
                inTransit.add(letter);
            }
        }
        Mail.save();
    }

    /**
     * Land one letter: inbox if the recipient's box exists and has room, else the FIFO queue.
     * Visuals (flag, chime, courier) only when the box's chunk is loaded. Callers save. Throws only
     * while the letter is not in the store yet. A letter to a pen pal ends at the pen pal.
     */
    public static void deliver(MinecraftServer server, Mail.Letter letter, PostboxConfig cfg) {
        if (PenPals.isPenPal(letter.toUuid, letter.toName, cfg)) {
            PenPals.receive(server.registryAccess(), letter, cfg);
            return;
        }
        Mail.Box box = letter.boxId == null ? null : Mail.boxById(letter.boxId);
        if (box == null || !box.owner.equals(letter.toUuid)) {
            box = Mail.firstBoxOf(letter.toUuid); // original box dismantled; any current one
        }
        boolean boxed = false;
        if (box != null && box.inbox.size() < Mail.INBOX_SIZE) {
            box.inbox.add(letter);
            boxed = true;
        } else {
            Mail.queueOf(letter.toUuid).add(letter);
        }
        try {
            Achievements.note(letter);
            announce(server, letter, boxed ? box : null, cfg);
        } catch (RuntimeException e) {
            Postbox.LOGGER.warn("[postbox] a letter to {} arrived without its notice", letter.toName, e);
        }
    }

    /** Everything around an arrival that is only for show. {@code box} is null for a queued letter. */
    private static void announce(MinecraftServer server, Mail.Letter letter, Mail.Box box, PostboxConfig cfg) {
        if (box != null) {
            ServerLevel level = Mail.levelOf(server, box.dim);
            if (level != null && level.isLoaded(new BlockPos(box.x, box.y, box.z))) {
                Mailboxes.updateFlag(level, box);
                Mailboxes.chime(level, box);
                if (letter.express && cfg.courierSceneEnabled) {
                    Couriers.start(level, box);
                }
            }
        }

        // Never let one bad letter (an old store, a hand-edited file) throw inside the server tick
        ServerPlayer online = null;
        try {
            online = server.getPlayerList().getPlayer(UUID.fromString(letter.toUuid));
        } catch (IllegalArgumentException | NullPointerException e) {
            Postbox.LOGGER.warn("[postbox] letter for malformed recipient '{}' was queued without a notice",
                    letter.toUuid);
        }
        if (online != null) {
            online.sendOverlayMessage(rainbow(NoticeText.notice(1)));
        }
    }

    /** Login notice: a rainbow "You've got mail (N)" when the inbox and/or queue holds anything. */
    public static void notifyOnJoin(ServerPlayer player) {
        String uuid = player.getUUID().toString();
        int n = Mail.inboxCountFor(uuid) + Mail.queueOf(uuid).size();
        if (n > 0) {
            player.sendSystemMessage(rainbow(NoticeText.notice(n)));
        }
    }

    /** Bold text with one colour per character, red through violet. */
    static Component rainbow(String text) {
        int[] colors = NoticeText.rainbow(text);
        var out = Component.empty();
        for (int i = 0; i < text.length(); i++) {
            out.append(Component.literal(String.valueOf(text.charAt(i)))
                    .withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(colors[i]).withBold(true)));
        }
        return out;
    }
}
