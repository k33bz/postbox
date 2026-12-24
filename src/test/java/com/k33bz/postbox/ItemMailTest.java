package com.k33bz.postbox;

import com.google.gson.Gson;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantments;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A mailed item has to come out of the parcel exactly as it went in, after the store was on disk. */
class ItemMailTest {

    /** Named here so that the game is ready before any test makes an item. */
    private static final HolderLookup.Provider GAME = TestGame.REGISTRIES;
    private static final PostboxConfig CFG = config();

    private static PostboxConfig config() {
        PostboxConfig cfg = new PostboxConfig();
        cfg.sanitize();
        return cfg;
    }

    private static ItemStack bundleOf(ItemStack... stacks) {
        List<ItemStackTemplate> contents = new ArrayList<>();
        for (ItemStack s : stacks) {
            contents.add(ItemStackTemplate.fromNonEmptyStack(s));
        }
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(contents));
        return bundle;
    }

    private static ItemStack sword() {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(GAME.lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SHARPNESS), 5);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Excalibur"));
        sword.setDamageValue(12);
        return sword;
    }

    /** A stick with the kind of data another mod keeps on an item. */
    private static ItemStack modded() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("charge", 1);
        tag.putLong("owner", 5L);
        tag.putFloat("speed", 0.1f);
        tag.putString("note", "it's \"mine\"\n\\ é");
        ItemStack stack = new ItemStack(Items.STICK, 7);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    /** Pack, write to JSON text, read back, unpack: what the recipient takes out of the parcel. */
    private static List<ItemStackTemplate> mail(ItemStack held, String message) {
        Mail.Letter letter = new Mail.Letter();
        assertNull(ItemMail.pack(GAME, letter, "Alice", held, message, CFG));
        Mail.Letter read = new Gson().fromJson(new Gson().toJson(letter), Mail.Letter.class);
        ItemStack parcel = Mail.unpack(GAME, read);
        assertEquals("Parcel from Alice", parcel.getHoverName().getString());
        return parcel.get(DataComponents.BUNDLE_CONTENTS).items();
    }

    private static void refused(String reason, ItemStack held, PostboxConfig cfg) {
        ItemStack before = held.copy();
        Mail.Letter letter = new Mail.Letter();
        String problem = ItemMail.pack(GAME, letter, "Alice", held, "hi", cfg);
        assertNotNull(problem, reason + " was accepted");
        assertTrue(problem.contains(reason), problem);
        assertTrue(ItemStack.matches(before, held), "a refusal must not touch the stack");
        assertNull(letter.stack);
    }

    @Test
    void theStackArrivesUnchangedNextToTheCard() {
        for (ItemStack held : List.of(sword(), new ItemStack(Items.EMERALD, 64), modded(),
                bundleOf(sword(), modded()), bundleOf(new ItemStack(Items.BUNDLE)), MailboxHead.create())) {
            ItemStack before = held.copy();
            List<ItemStackTemplate> parcel = mail(held, "hi there");
            assertEquals(2, parcel.size());
            assertEquals(List.of("hi there"), Letters.pages(parcel.get(0).create()));
            assertTrue(ItemStack.matches(before, parcel.get(1).create()), held + " came back changed");
            assertTrue(ItemStack.matches(before, held), "packing must not touch the hand");
        }
    }

    @Test
    void everyItemInTheGameArrivesOrIsRefused() {
        List<String> refused = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR) {
                continue;
            }
            ItemStack stack = new ItemStack(item, new ItemStack(item).getMaxStackSize());
            Mail.Letter letter = new Mail.Letter();
            if (ItemMail.pack(GAME, letter, "Alice", stack, "", CFG) != null) {
                refused.add(BuiltInRegistries.ITEM.getKey(item).getPath());
                continue;
            }
            var parcel = Mail.unpack(GAME, letter).get(DataComponents.BUNDLE_CONTENTS).items();
            assertTrue(ItemStack.matches(stack, parcel.get(1).create()), stack + " came back changed");
        }
        assertFalse(refused.isEmpty());
        refused.forEach(name -> assertTrue(name.endsWith("shulker_box"), name + " was refused"));
    }

    @Test
    void aBlankMessageSaysSo() {
        assertEquals(List.of("(no message)"), Letters.pages(mail(new ItemStack(Items.DIRT), "  ").get(0).create()));
    }

    @Test
    void whatCannotTravelIsRefused() {
        refused("Hold the item", ItemStack.EMPTY, CFG);
        refused("cannot hold", new ItemStack(Items.SHULKER_BOX), CFG);
        refused("Unpack it first", bundleOf(new ItemStack(Items.DIRT), bundleOf(new ItemStack(Items.DIRT))), CFG);
        ItemStack parcel = SystemMail.parcel("Bob", Letters.postcard("Bob", "hi"),
                List.of(ItemStackTemplate.fromNonEmptyStack(bundleOf(new ItemStack(Items.DIRT)))));
        refused("Unpack it first", parcel, CFG);

        PostboxConfig small = config();
        small.itemMailMaxChars = 256;
        refused("holds too much", Letters.writtenBook("Long", "Alice", List.of("x".repeat(300))), small);
        PostboxConfig off = config();
        off.itemMailEnabled = false;
        refused("cannot be mailed on this server", new ItemStack(Items.DIRT), off);
    }

    @Test
    void anUnchangedItemNeedsNoSecondCopyInTheStore() {
        Mail.Letter plain = new Mail.Letter();
        assertTrue(Mail.pack(GAME, plain, sword()));
        assertNull(plain.nbt);
        Mail.Letter exact = new Mail.Letter();
        assertTrue(Mail.pack(GAME, exact, modded()));
        assertNotNull(exact.nbt);
        assertFalse(Mail.pack(GAME, new Mail.Letter(), ItemStack.EMPTY));
    }

    // --- the counter, with a real inventory ---

    private static int count(Inventory inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            n += inv.getItem(i).is(item) ? inv.getItem(i).getCount() : 0;
        }
        return n;
    }

    @Test
    void mailingEmeraldsDoesNotMakeEmeralds() {
        Inventory inv = new Inventory(null, new EntityEquipment());
        ItemStack held = new ItemStack(Items.EMERALD, 40);
        inv.setItem(inv.getSelectedSlot(), held);
        inv.setItem(20, new ItemStack(Items.EMERALD, 5));

        Mail.Letter letter = new Mail.Letter();
        assertNull(ItemMail.pack(GAME, letter, "Alice", held, "", CFG));
        assertEquals(3, Checkout.pay(new Sender.Pockets(inv), 3, true));

        int mailed = Mail.unpack(GAME, letter).get(DataComponents.BUNDLE_CONTENTS)
                .items().get(1).count();
        assertEquals(40, mailed);
        assertEquals(2, count(inv, Items.EMERALD));
        assertEquals(45, mailed + count(inv, Items.EMERALD) + 3);
        assertTrue(inv.getItem(inv.getSelectedSlot()).isEmpty());
    }

    @Test
    void anUnaffordableParcelLeavesTheInventoryAsItWas() {
        Inventory inv = new Inventory(null, new EntityEquipment());
        ItemStack held = new ItemStack(Items.EMERALD_BLOCK, 10);
        inv.setItem(inv.getSelectedSlot(), held);
        inv.setItem(20, new ItemStack(Items.EMERALD, 1));
        assertEquals(Checkout.CANNOT_PAY, Checkout.pay(new Sender.Pockets(inv), 2, true));
        assertSame(held, inv.getItem(inv.getSelectedSlot()));
        assertEquals(10, held.getCount());
        assertEquals(1, count(inv, Items.EMERALD));
    }
}
