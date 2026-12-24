package com.k33bz.postbox;

import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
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

import java.util.ArrayList;
import java.util.List;

/**
 * Letters the post office itself sends (outbox requests, a pen pal's answer, the first letter) and
 * the parcel: a bundle holding a letter and the items that travel with it.
 */
public final class SystemMail {
    private SystemMail() {
    }

    /** The stacks a gift list stands for. An unknown item id or a count below 1 is left out with a
     *  warning; so is whatever does not fit in one parcel. */
    public static List<ItemStackTemplate> stacks(List<Gift> gifts) {
        List<ItemStackTemplate> out = new ArrayList<>();
        if (gifts == null) {
            return out;
        }
        for (Gift g : gifts) {
            if (g == null || g.id == null) {
                continue;
            }
            Identifier id = Identifier.tryParse(g.id.trim());
            Item item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
            if (item == null || item == Items.AIR) {
                Postbox.LOGGER.warn("[postbox] gift '{}' is not an item; left out", g.id);
                continue;
            }
            int max = new ItemStack(item).getMaxStackSize();
            int sent = 0;
            for (int n : Parcels.split(g.count, max, Parcels.MAX_STACKS - out.size())) {
                out.add(new ItemStackTemplate(item, n));
                sent += n;
            }
            if (sent < g.count || g.count < 1) {
                Postbox.LOGGER.warn("[postbox] gift '{}': {} of {} sent (a parcel holds {} stacks)",
                        g.id, sent, g.count, Parcels.MAX_STACKS);
            }
        }
        return out;
    }

    /** The letter alone, or, with anything to go along, a bundle holding the letter and the items. */
    public static ItemStack parcel(String from, ItemStack book, List<ItemStackTemplate> items) {
        if (items.isEmpty()) {
            return book;
        }
        List<ItemStackTemplate> contents = new ArrayList<>();
        contents.add(new ItemStackTemplate(book.getItem(), book.getComponentsPatch()));
        contents.addAll(items);
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(contents));
        bundle.set(DataComponents.CUSTOM_NAME, Component.literal("Parcel from " + from)
                .withStyle(s -> s.withColor(ChatFormatting.GOLD).withItalic(false)));
        bundle.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("A letter and a gift. Right-click to unpack.")
                        .withStyle(ChatFormatting.GRAY))));
        return bundle;
    }

    /**
     * A system letter, ready for {@link #post}: no sender id, no postage, short fixed travel time.
     * Null (and an error in the log) when the item cannot be stored.
     */
    public static Mail.Letter letter(HolderLookup.Provider registries, String toUuid, String toName,
                                     String from, ItemStack stack, PostboxConfig cfg) {
        Mail.Letter letter = new Mail.Letter();
        letter.from = from;
        letter.fromUuid = "";                 // system sender, no player uuid
        letter.toUuid = toUuid;
        letter.toName = toName;
        letter.sentAtMs = System.currentTimeMillis();
        letter.postagePaid = 0;
        letter.express = false;
        Mail.Box toBox = Mail.firstBoxOf(toUuid);
        letter.boxId = toBox == null ? null : toBox.id;
        letter.arriveAtMs = letter.sentAtMs + Math.max(0L, cfg.systemMailDelayMs);
        if (!Mail.pack(registries, letter, stack)) {
            Postbox.LOGGER.error("[postbox] a letter from {} to {} could not be written and was not sent: {}",
                    from, toName, stack);
            return null;
        }
        return letter;
    }

    /** Put a system letter in transit and save. Never subject to the recipient's queue cap. */
    public static void post(Mail.Letter letter) {
        Mail.store().inTransit.add(letter);
        Mail.save();
    }
}
