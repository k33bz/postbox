package com.k33bz.postbox;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * The send pipeline: recipient resolution (online players, then offline names known from
 * mailboxes and the server's usercache), postage collection from the INVENTORY only (emeralds;
 * emerald blocks count as 9, no change, overpay = express), and dispatch into the in-transit
 * list — or straight into the inbox for hand delivery.
 */
public final class Sender {
    private Sender() {
    }

    public record Recipient(String uuid, String name, boolean online, boolean penPal) {
        Recipient(String uuid, String name, boolean online) {
            this(uuid, name, online, false);
        }
    }

    /** Most extra postage one letter takes; the form's slider ends well below. */
    public static final int MAX_EXTRA = 64;
    /** Longest typed message. The form enforces it too, but only in an unmodified client. */
    public static final int MAX_MESSAGE = 1200;
    /**
     * Largest book, in characters of its stored form: more than 100 full pages. A mailbox shows nine
     * letters in one packet, and nine books written to the brim were too large for it: their
     * recipient was disconnected on every click.
     */
    static final int MAX_BOOK = 65_536;

    /**
     * Resolve a recipient name: pen pals first, then online players, usercache and mailbox owners.
     * On an offline-mode server anybody can join under a pen pal's name, and must not get its mail.
     * There "Bob" and "bob" are also two players, so another spelling only counts when nobody has
     * exactly this one.
     */
    public static Recipient resolve(MinecraftServer server, String name) {
        PenPal pal = Postbox.CONFIG.penPalByName(name);
        if (pal != null) {
            ServerPlayer online = server.getPlayerList().getPlayerByName(name);
            if (online != null) {
                PenPals.warnHidden(online.getName().getString());
            }
            return new Recipient(PenPal.id(pal.name), pal.name, false, true);
        }
        List<Recipient> known = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            known.add(new Recipient(p.getUUID().toString(), p.getName().getString(), true));
        }
        usercacheNames(server).forEach((n, uuid) -> known.add(new Recipient(uuid, n, false)));
        for (Mail.Box b : Mail.store().boxes) {
            if (!b.pub) {
                known.add(new Recipient(b.owner, b.ownerName, false));
            }
        }
        return byName(known, name);
    }

    /** The first with exactly this name, or else the first with another spelling of it, or null. */
    static Recipient byName(List<Recipient> known, String name) {
        Recipient close = null;
        for (Recipient r : known) {
            if (r.name().equals(name)) {
                return r;
            }
            if (close == null && r.name().equalsIgnoreCase(name)) {
                close = r;
            }
        }
        return close;
    }

    /** Alphabetical whatever the case, but "Bob" and "bob" stay two names. */
    private static final Comparator<String> BY_NAME =
            String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder());

    /**
     * All known recipients for the send dialog: ONLINE players first (alphabetical), then pen pals
     * (before the offline ones, because the dialog cuts the list), then OFFLINE known players
     * (mailbox owners + usercache), alphabetical. A player with a pen pal's name is left out.
     */
    public static List<Recipient> knownRecipients(MinecraftServer server) {
        List<Recipient> out = new ArrayList<>();
        TreeMap<String, ServerPlayer> online = new TreeMap<>(BY_NAME);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            online.put(p.getName().getString(), p);
        }
        for (Map.Entry<String, ServerPlayer> e : online.entrySet()) {
            if (!hidden(e.getKey())) {
                out.add(new Recipient(e.getValue().getUUID().toString(), e.getKey(), true));
            }
        }
        for (PenPal pal : Postbox.CONFIG.activePenPals()) {
            out.add(new Recipient(PenPal.id(pal.name), pal.name, false, true));
        }
        TreeMap<String, String> offline = new TreeMap<>(BY_NAME);
        for (Mail.Box b : Mail.store().boxes) {
            if (!b.pub) {
                offline.put(b.ownerName, b.owner);
            }
        }
        offline.putAll(usercacheNames(server));
        for (Map.Entry<String, String> e : offline.entrySet()) {
            if (!online.containsKey(e.getKey()) && !hidden(e.getKey())) {
                out.add(new Recipient(e.getValue(), e.getKey(), false));
            }
        }
        return out;
    }

    /** Whether a pen pal has this player's name; says so in the log. */
    private static boolean hidden(String playerName) {
        if (Postbox.CONFIG.penPalByName(playerName) == null) {
            return false;
        }
        PenPals.warnHidden(playerName);
        return true;
    }

    /** name → uuid from the server's usercache.json (best effort; empty on any hiccup). */
    private static Map<String, String> usercacheNames(MinecraftServer server) {
        Map<String, String> names = new LinkedHashMap<>();
        try {
            Path file = server.getServerDirectory().resolve("usercache.json");
            if (Files.exists(file)) {
                JsonArray arr = new Gson().fromJson(Files.readString(file), JsonArray.class);
                for (var el : arr) {
                    JsonObject o = el.getAsJsonObject();
                    if (o.has("name") && o.has("uuid")) {
                        names.put(o.get("name").getAsString(), o.get("uuid").getAsString());
                    }
                }
            }
        } catch (Exception e) {
            Postbox.LOGGER.debug("[postbox] could not read usercache", e);
        }
        return names;
    }

    // ------------------------------------------------------------------

    /**
     * Send mail from {@code usingBox}: a typed {@code message} (postcard), the message together
     * with the whole stack in the sender's main hand (parcel), or one WRITTEN/WRITABLE book from
     * the main hand. Returns true on success (feedback messages are sent either way).
     *
     * <p>Everything that can go wrong is checked, and the item already in its stored form, before
     * anything leaves the sender: a refusal takes nothing. What is taken is in the store a few lines
     * later, with no way out in between.</p>
     */
    public static boolean send(ServerPlayer sender, Mail.Box usingBox, String recipientName,
                               int extraPostage, SendKind kind, String message, PostboxConfig cfg) {
        MinecraftServer server = sender.level().getServer();
        String senderName = sender.getName().getString();
        String senderUuid = sender.getUUID().toString();

        Recipient to = resolve(server, recipientName);
        if (to == null) {
            fail(sender, "No player named '" + recipientName + "' is known here.");
            return false;
        }
        if (to.penPal() && kind == SendKind.ITEM) {
            fail(sender, to.name() + " only takes letters.");
            return false;
        }
        if (to.penPal() && PenPals.waiting(to.uuid(), senderUuid)) {
            fail(sender, to.name() + " is still answering your last letter.");
            return false;
        }

        // The letter itself.
        Mail.Letter letter = new Mail.Letter();
        String typed = message == null ? "" : message;
        ItemStack held = sender.getMainHandItem();
        int chars = typed.isBlank() ? 0 : typed.length();
        String problem;
        if (typed.length() > MAX_MESSAGE) {
            fail(sender, "A message can have " + MAX_MESSAGE + " characters. Write a book for more.");
            return false;
        }
        switch (kind) {
            case ITEM -> {
                chars += Letters.chars(held) * held.getCount(); // a book pays by length either way
                problem = ItemMail.pack(server.registryAccess(), letter, senderName, held, typed, cfg);
            }
            case BOOK -> {
                chars = Letters.chars(held);
                problem = !Letters.isLetter(held) ? "Hold the book you want to mail in your main hand."
                        // mail exactly one book: the hand only gives up one (shrink(1))
                        : !Mail.pack(server.registryAccess(), letter, held.copyWithCount(1))
                        ? "That book cannot be mailed."
                        : letter.stack.toString().length() > MAX_BOOK ? "That book holds too much to be mailed."
                        : null;
            }
            default -> problem = typed.isBlank() ? "Write a message first."
                    : Mail.pack(server.registryAccess(), letter, Letters.postcard(senderName, typed)) ? null
                    : "That message cannot be mailed.";
        }
        if (problem != null) {
            fail(sender, problem);
            return false;
        }

        // A pen pal has no mailbox and no queue: its letters are answered, not stored.
        Mail.Box toBox = to.penPal() ? null : Mail.firstBoxOf(to.uuid());
        boolean handDelivery = usingBox.owner.equals(to.uuid());
        boolean hasBox = toBox != null || to.penPal();

        // Queue cap: reject up front — mail is never silently dropped. Applies to hand delivery too,
        // so a free self-addressed or hijacked-session hand delivery can not flood a player's queue
        // without bound.
        if (!to.penPal() && Mail.pendingCountFor(to.uuid()) >= cfg.maxQueued) {
            fail(sender, to.name() + "'s mail queue is full (" + cfg.maxQueued + "). Try later.");
            return false;
        }

        double distance = toBox != null && !handDelivery ? boxDistance(usingBox, toBox, cfg) : 0.0;
        int cost = Postage.letterCost(handDelivery, hasBox, chars, distance, cfg.postageBase,
                cfg.postageCharsPerEmerald, cfg.postageBlocksPerEmerald, cfg.posteRestanteSurcharge);
        if (kind == SendKind.ITEM && !handDelivery) {
            cost += cfg.itemMailSurcharge;
        }
        int extra = handDelivery ? 0 : Math.clamp(extraPostage, 0, MAX_EXTRA); // nothing left to speed up

        // Payment — inventory only, no change, no refunds. A mailed stack is out of the hand from
        // here on, unless the postage cannot be paid.
        int paid = Checkout.pay(new Pockets(sender.getInventory()), cost + extra, kind == SendKind.ITEM);
        if (paid == Checkout.CANNOT_PAY) {
            fail(sender, String.format(Locale.ROOT, "Postage is %d emerald%s%s — you can't cover it%s. Nothing was taken.",
                    cost, cost == 1 ? "" : "s", extra > 0 ? " (you asked +" + extra + " extra)" : "",
                    kind == SendKind.ITEM ? " (what you are mailing does not count)" : ""));
            return false;
        }
        int overpaid = Math.max(0, paid - cost);
        boolean express = overpaid > 0;

        // The held book leaves the hand only once payment cleared.
        if (kind == SendKind.BOOK) {
            held.shrink(1);
        }

        letter.from = senderName;
        letter.fromUuid = senderUuid;
        letter.toUuid = to.uuid();
        letter.toName = to.name();
        letter.sentAtMs = System.currentTimeMillis();
        letter.postagePaid = paid;
        letter.express = express;
        letter.boxId = toBox == null ? null : toBox.id;
        long delayMs = Postage.deliveryDelayMs(handDelivery, hasBox, distance,
                cfg.secondsPer100Blocks, cfg.minDeliverySeconds,
                cfg.posteRestanteDeliverySeconds, overpaid);
        letter.arriveAtMs = letter.sentAtMs + delayMs;
        Mail.store().inTransit.add(letter);
        Mail.save();
        Mail.savePlayer(sender);

        if (handDelivery) {
            Delivery.sweep(server, cfg); // instant, straight into the box
            sender.sendSystemMessage(Component.literal("Delivered by hand. No postage owed.")
                    .withStyle(ChatFormatting.GOLD));
            return true;
        }
        sender.sendSystemMessage(Component.literal(String.format(Locale.ROOT,
                        "%s to %s sent — %d emerald%s postage%s. Arrives in %s.",
                        kind == SendKind.ITEM ? "Parcel" : "Letter",
                        to.name(), paid, paid == 1 ? "" : "s",
                        express ? " (EXPRESS: overpaid by " + overpaid + ")" : "",
                        Postage.eta(delayMs)))
                .withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** Distance between two boxes; cross-dimension mail uses a fixed configured distance. */
    public static double boxDistance(Mail.Box a, Mail.Box b, PostboxConfig cfg) {
        if (!a.dim.equals(b.dim)) {
            return cfg.crossDimensionBlocks;
        }
        double dx = a.x - b.x, dy = a.y - b.y, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static void fail(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal(message).withStyle(ChatFormatting.RED));
    }

    /** The sender's inventory at the counter. {@link Checkout} says what happens when. */
    static final class Pockets implements Checkout.Purse {
        private final Inventory inv;
        private final int hand;
        private ItemStack held = ItemStack.EMPTY;

        Pockets(Inventory inv) {
            this.inv = inv;
            this.hand = inv.getSelectedSlot();
        }

        @Override
        public void emptyHand() {
            held = inv.getItem(hand);
            inv.setItem(hand, ItemStack.EMPTY);
        }

        @Override
        public void refillHand() {
            inv.setItem(hand, held);
        }

        @Override
        public int emeralds() {
            return countItem(inv, Items.EMERALD);
        }

        @Override
        public int blocks() {
            return countItem(inv, Items.EMERALD_BLOCK);
        }

        @Override
        public void spend(int emeralds, int blocks) {
            consumeItem(inv, Items.EMERALD, emeralds);
            consumeItem(inv, Items.EMERALD_BLOCK, blocks);
        }
    }

    private static int countItem(Inventory inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) {
                n += s.getCount();
            }
        }
        return n;
    }

    private static void consumeItem(Inventory inv, Item item, int count) {
        for (int i = 0; i < inv.getContainerSize() && count > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) {
                int take = Math.min(count, s.getCount());
                s.shrink(take);
                count -= take;
            }
        }
    }
}
