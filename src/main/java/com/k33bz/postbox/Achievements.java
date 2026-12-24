package com.k33bz.postbox;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The advancements postbox ships ({@code data/postbox/advancement/}) and the ones letters complete.
 * A letter can arrive while its recipient is offline, and advancements can only be given to somebody
 * online, so a delivered letter leaves a note in the store ({@code grants}) and the sweep here acts
 * on it as soon as the player is there.
 */
public final class Achievements {
    private Achievements() {
    }

    static final List<String> SHIPPED = List.of("root", "pen_pal");
    private static final Set<String> UNKNOWN = new HashSet<>();

    /** Say how many shipped advancements the game loaded, loudly when one is missing. */
    static void reportLoaded(MinecraftServer server) {
        List<String> missing = new ArrayList<>();
        for (String name : SHIPPED) {
            if (find(server, Postbox.MOD_ID + ":" + name) == null) {
                missing.add(name);
            }
        }
        int total = SHIPPED.size();
        if (missing.isEmpty()) {
            Postbox.LOGGER.info("[postbox] achievements: {}/{} loaded", total, total);
        } else {
            Postbox.LOGGER.error("[postbox] achievements: {}/{} loaded; NOT loaded: {} (see the "
                    + "'Couldn't parse data file' lines above)", total - missing.size(), total, missing);
        }
    }

    /** Remember to complete {@code letter}'s advancement for its recipient. Callers save. */
    static void note(Mail.Letter letter) {
        if (letter.advancement == null || letter.advancement.isBlank() || !Mail.isUuid(letter.toUuid)) {
            return;
        }
        List<String> ids = Mail.store().grants.computeIfAbsent(letter.toUuid, k -> new ArrayList<>());
        if (!ids.contains(letter.advancement)) {
            ids.add(letter.advancement);
        }
    }

    /** Complete what is noted for the players who are online. */
    static void sweep(MinecraftServer server) {
        Map<String, List<String>> grants = Mail.store().grants;
        if (grants.isEmpty()) {
            return;
        }
        boolean dirty = false;
        for (String uuid : new ArrayList<>(grants.keySet())) {
            ServerPlayer player = Mail.isUuid(uuid) ? server.getPlayerList().getPlayer(UUID.fromString(uuid)) : null;
            if (player == null && Mail.isUuid(uuid)) {
                continue; // offline: later
            }
            List<String> ids = grants.remove(uuid);
            dirty = true;
            if (player != null && ids != null) {
                ids.forEach(id -> grant(server, player, id));
            }
        }
        if (dirty) {
            Mail.save();
        }
    }

    /** Award every criterion that is still open. An id the game does not know is logged once. */
    private static void grant(MinecraftServer server, ServerPlayer player, String id) {
        try {
            AdvancementHolder holder = find(server, id);
            if (holder == null) {
                if (UNKNOWN.add(String.valueOf(id))) {
                    Postbox.LOGGER.warn("[postbox] a letter completes the advancement '{}', which does not exist", id);
                }
                return;
            }
            AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
            List<String> open = new ArrayList<>();
            progress.getRemainingCriteria().forEach(open::add);
            open.forEach(criterion -> player.getAdvancements().award(holder, criterion));
            // The note is gone from the store in a moment, and the game itself writes this only at the
            // next autosave: after a crash in between the player would have neither.
            player.getAdvancements().save();
        } catch (RuntimeException e) {
            Postbox.LOGGER.warn("[postbox] could not complete the advancement '{}' for {}", id,
                    player.getName().getString(), e);
        }
    }

    private static AdvancementHolder find(MinecraftServer server, String id) {
        Identifier parsed = id == null ? null : Identifier.tryParse(id);
        return parsed == null ? null : server.getAdvancements().get(parsed);
    }
}
