package com.k33bz.postbox;

import com.google.gson.Gson;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Outbox spool — lets OTHER server-side mods post mail without a compile-time dependency on postbox.
 * A sender drops one JSON request file per letter into {@code config/postbox_outbox/} (fields:
 * {@code toUuid, toName, from, body}, plus optional {@code title}, {@code pages} and {@code items});
 * this ingest sweep turns each into a normal system letter (a postcard placed into transit, delivered
 * by the usual {@link Delivery} path with the courier scene), then deletes the request file. One file
 * per request means no shared-file write race with postbox's own {@code postbox_mail.json} saves.
 * Ingest runs on the same interval as the delivery sweep.
 *
 * <p>A request with {@code replyTo} is something else: an outside program's answer to a letter a
 * player wrote to a pen pal. Only its text is used, see {@link PenPals#externalAnswer}.</p>
 */
public final class Outbox {
    private Outbox() {
    }

    private static final Gson GSON = new Gson();

    /** A drop-file mail request from another mod. */
    static final class Request {
        String toUuid;   // recipient UUID (required)
        String toName;   // recipient display name (for the letter header / poste restante)
        String from;     // sender label shown on the letter (e.g. "The Gravekeeper")
        String body;     // the message text
        String title;    // optional book title (default "Postcard")
        List<String> pages; // optional ready-made pages; when present they are used instead of body
        List<Gift> items;   // optional gifts; with any valid one the letter arrives as a parcel
        String replyTo;  // id of a letter to a pen pal; then only pages/body are read
    }

    static Path dir() {
        return Mail.folder().resolve("postbox_outbox");
    }

    /** Ingest every pending request file into transit, then delete it. Best-effort per file. */
    public static void ingest(HolderLookup.Provider registries, PostboxConfig cfg) {
        Path dir = dir();
        if (!Files.isDirectory(dir)) {
            return;
        }
        List<Path> files;
        try (var stream = Files.list(dir)) {
            files = stream.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList();
        } catch (Exception e) {
            return;
        }
        if (files.isEmpty()) {
            return;
        }
        for (Path f : files) {
            String content;
            try {
                content = Files.readString(f);
            } catch (Exception e) {
                continue; // unreadable right now; retry next sweep
            }
            // CLAIM the file by removing it FIRST, and only enqueue if the claim succeeds. A file we
            // can't delete (e.g. a wrong-owner drop) is thus skipped, not re-ingested every sweep —
            // otherwise a single stuck request would mail the recipient on repeat forever.
            try {
                Files.delete(f);
            } catch (Exception e) {
                Postbox.LOGGER.warn("[postbox] can't claim outbox request {} — skipping to avoid duplicate mail", f, e);
                continue;
            }
            try {
                Request r = GSON.fromJson(content, Request.class);
                if (r != null && r.replyTo != null && !r.replyTo.isBlank()) {
                    PenPals.externalAnswer(registries, r.replyTo.trim(), r.pages, r.body, cfg);
                    continue;
                }
                if (r != null && r.toUuid != null && !r.toUuid.isBlank()) {
                    try {
                        r.toUuid = java.util.UUID.fromString(r.toUuid.trim()).toString();
                    } catch (IllegalArgumentException bad) {
                        // Delivery parses this as a UUID inside the server tick: a malformed one used
                        // to crash the server, and again on every restart (the letter was saved).
                        Postbox.LOGGER.warn("[postbox] outbox request {} has a malformed toUuid '{}'; dropped",
                                f.getFileName(), r.toUuid);
                        continue;
                    }
                    enqueue(registries, r, cfg);
                }
            } catch (Exception e) {
                Postbox.LOGGER.warn("[postbox] bad outbox request {}", f, e);
            }
        }
    }

    private static void enqueue(HolderLookup.Provider registries, Request r, PostboxConfig cfg) {
        String from = (r.from == null || r.from.isBlank()) ? "Postmaster" : r.from;
        if (PenPals.isPenPal(r.toUuid, r.toName, cfg)) {
            Postbox.LOGGER.warn("[postbox] outbox request from {} is addressed to a pen pal, who only answers "
                    + "players; dropped", from);
            return;
        }
        List<ItemStackTemplate> items = SystemMail.stacks(r.items);
        // Respect the recipient's queue cap: text-only system mail is dropped rather than piling up.
        // A request with items is never dropped, because the mod that sent it has already recorded
        // the reward as paid.
        if (items.isEmpty() && Mail.pendingCountFor(r.toUuid) >= cfg.maxQueued) {
            Postbox.LOGGER.info("[postbox] a letter from {} to {} was dropped: their mail queue is full ({})",
                    from, r.toName, cfg.maxQueued);
            return;
        }
        // A sender that knows its page breaks supplies them; body is folded into pages that fit.
        List<String> pages = NoticeText.pages(r.pages);
        ItemStack book = pages.isEmpty()
                ? Letters.postcard(from, r.body == null ? "" : r.body)
                : Letters.writtenBook(NoticeText.title(r.title), from, pages);
        Mail.Letter letter = SystemMail.letter(registries, r.toUuid, r.toName, from,
                SystemMail.parcel(from, book, items), cfg);
        if (letter != null) {
            SystemMail.post(letter);
        }
    }
}
