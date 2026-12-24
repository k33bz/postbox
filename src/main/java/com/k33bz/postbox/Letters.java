package com.k33bz.postbox;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.item.component.WrittenBookContent;

import java.util.ArrayList;
import java.util.List;

/**
 * Letters are WRITTEN_BOOK / WRITABLE_BOOK item stacks. Anything else travels in a parcel next to
 * one ({@link ItemMail}). Message length (for postage) is the total characters across pages.
 */
public final class Letters {
    private Letters() {
    }

    public static boolean isLetter(ItemStack stack) {
        return stack.is(Items.WRITTEN_BOOK) || stack.is(Items.WRITABLE_BOOK);
    }

    /** Total characters across all pages (0 for non-books). */
    public static int chars(ItemStack stack) {
        return pages(stack).stream().mapToInt(String::length).sum();
    }

    /** The text of every page (empty for non-books). */
    public static List<String> pages(ItemStack stack) {
        WrittenBookContent written = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (written != null) {
            return written.getPages(false).stream().map(Component::getString).toList();
        }
        WritableBookContent writable = stack.get(DataComponents.WRITABLE_BOOK_CONTENT);
        if (writable != null) {
            return writable.getPages(false).toList();
        }
        return List.of();
    }

    /** A typed postcard: message folded into a signed book authored by the sender. */
    public static ItemStack postcard(String senderName, String message) {
        List<String> pages = LetterText.fold(message);
        return writtenBook("Postcard", senderName, pages.isEmpty() ? List.of("") : pages);
    }

    /** Build a signed written book. */
    public static ItemStack writtenBook(String title, String author, List<String> pages) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> pgs = new ArrayList<>();
        for (String p : pages) {
            pgs.add(Filterable.passThrough(Component.literal(p)));
        }
        book.set(DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(Filterable.passThrough(title), author, 0, pgs, true));
        return book;
    }
}
