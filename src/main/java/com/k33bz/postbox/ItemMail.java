package com.k33bz.postbox;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;

import java.util.List;

/**
 * Mailing the stack in the sender's hand: it travels in a parcel next to a postcard. This class only
 * decides whether a stack can go and packs it; it never touches an inventory. {@link Sender} takes
 * the stack out of the hand once packing has succeeded and the postage is paid.
 */
public final class ItemMail {
    private ItemMail() {
    }

    /** What the card says when the sender wrote nothing. */
    static final String NO_MESSAGE = "(no message)";

    /**
     * Pack a copy of {@code held} and a card with {@code message} into {@code letter}. Returns null
     * when that worked, else the reason to show the sender (and the letter must not be sent).
     */
    public static String pack(HolderLookup.Provider registries, Mail.Letter letter, String from,
                              ItemStack held, String message, PostboxConfig cfg) {
        if (!cfg.itemMailEnabled) {
            return "Items cannot be mailed on this server, only letters.";
        }
        if (held.isEmpty()) {
            return "Hold the item you want to mail in your main hand.";
        }
        if (!BundleContents.canItemBeInBundle(held)) { // shulker boxes: items with a hold of their own
            return "A parcel cannot hold that item.";
        }
        if (holdsFilledBundle(held)) {
            return "There is a filled bundle inside that one. Unpack it first.";
        }
        Mail.Letter alone = new Mail.Letter();
        if (!Mail.pack(registries, alone, held)) {
            return "That item cannot be mailed.";
        }
        if (alone.stack.toString().length() > cfg.itemMailMaxChars) {
            return "That item holds too much to be mailed.";
        }
        ItemStack card = Letters.postcard(from, message.isBlank() ? NO_MESSAGE : message);
        ItemStack parcel = SystemMail.parcel(from, card, List.of(ItemStackTemplate.fromNonEmptyStack(held)));
        return Mail.pack(registries, letter, parcel) ? null : "That item cannot be mailed.";
    }

    /** A bundle in a bundle is where it stops, or parcels could be nested without limit. */
    private static boolean holdsFilledBundle(ItemStack stack) {
        BundleContents contents = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (contents == null) {
            return false;
        }
        for (ItemStackTemplate inner : contents.items()) {
            BundleContents nested = inner.get(DataComponents.BUNDLE_CONTENTS);
            if (nested != null && !nested.isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
