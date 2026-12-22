package com.k33bz.postbox;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemLore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Outbox spool — lets OTHER server-side mods post mail without a compile-time dependency on postbox.
 * A sender drops one JSON request file per letter into {@code config/postbox_outbox/} (fields:
 * {@code toUuid, toName, from, body}, plus optional {@code title}, {@code pages} and {@code items}); this ingest sweep turns each into a normal system letter (a
 * postcard placed into transit, delivered by the usual {@link Delivery} path with the courier scene),
 * then deletes the request file. One file per request means no shared-file write race with postbox's
 * own {@code postbox_mail.json} saves. Ingest runs on the same interval as the delivery sweep.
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
    }

    /** One gift line of a request: an item id and how many. */
    static final class Gift {
        String id;
        int count;
    }

    static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("postbox_outbox");
    }

    /** Ingest every pending request file into transit, then delete it. Best-effort per file. */
    public static void ingest(MinecraftServer server, PostboxConfig cfg) {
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
        ServerLevel level = server.overworld();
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
                    enqueue(level, r, cfg);
                }
            } catch (Exception e) {
                Postbox.LOGGER.warn("[postbox] bad outbox request {}", f, e);
            }
        }
    }

    private static void enqueue(ServerLevel level, Request r, PostboxConfig cfg) {
        // Respect the recipient's queue cap; system mail is dropped silently rather than piling up.
        if (Mail.pendingCountFor(r.toUuid) >= cfg.maxQueued) {
            return;
        }
        String from = (r.from == null || r.from.isBlank()) ? "Postmaster" : r.from;
        String body = r.body == null ? "" : r.body;

        Mail.Letter letter = new Mail.Letter();
        letter.from = from;
        letter.fromUuid = "";                 // system sender, no player uuid
        letter.toUuid = r.toUuid;
        letter.toName = r.toName;
        letter.sentAtMs = System.currentTimeMillis();
        letter.postagePaid = 0;
        letter.express = false;
        Mail.Box toBox = Mail.firstBoxOf(r.toUuid);
        letter.boxId = toBox == null ? null : toBox.id;
        // A sender that knows its page breaks supplies them: body is folded every 640 characters,
        // which is more than a book page shows.
        List<String> pages = NoticeText.pages(r.pages);
        ItemStack book = pages.isEmpty()
                ? Letters.postcard(from, body)
                : Letters.writtenBook(NoticeText.title(r.title), from, pages);
        letter.stack = Mail.encodeStack(level, parcel(from, book, r.items));
        letter.arriveAtMs = letter.sentAtMs + Math.max(0L, cfg.systemMailDelayMs);

        Mail.store().inTransit.add(letter);
        Mail.save();
    }

    /** The letter alone, or, when the request brings valid gifts, a bundle holding the letter and
     *  the gifts. Unknown item ids are skipped with a warning; the letter is always kept. */
    private static ItemStack parcel(String from, ItemStack book, List<Gift> gifts) {
        if (gifts == null || gifts.isEmpty()) {
            return book;
        }
        List<ItemStackTemplate> contents = new ArrayList<>();
        contents.add(new ItemStackTemplate(book.getItem(), book.getComponentsPatch()));
        for (Gift g : gifts) {
            if (g == null || g.id == null) {
                continue;
            }
            Identifier id = Identifier.tryParse(g.id.trim());
            Item item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
            if (item == null || item == Items.AIR) {
                Postbox.LOGGER.warn("[postbox] outbox gift '{}' is not an item; left out", g.id);
                continue;
            }
            int max = new ItemStack(item).getMaxStackSize();
            for (int n : Parcels.split(g.count, max, Parcels.MAX_STACKS - (contents.size() - 1))) {
                contents.add(new ItemStackTemplate(item, n));
            }
        }
        if (contents.size() == 1) {
            return book;
        }
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(contents));
        bundle.set(DataComponents.CUSTOM_NAME, Component.literal("Parcel from " + from)
                .withStyle(s -> s.withColor(ChatFormatting.GOLD).withItalic(false)));
        bundle.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("A letter and a gift. Right-click to unpack.")
                        .withStyle(ChatFormatting.GRAY))));
        return bundle;
    }
}
