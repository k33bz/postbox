package com.k33bz.postbox;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import com.k33bz.postbox.mixin.PlayerListInvoker;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The mail store — {@code config/postbox_mail.json} (gson, pretty). Everything lives in JSON,
 * not in-world: mailboxes, per-player FIFO queues, and letters in transit. Letter item stacks
 * are serialized via {@code ItemStack.CODEC} + registry ops, the same despawn-proof pattern
 * as sanctuary's graves.
 *
 * <p>Schema (also consumed by the future web inbox / Discord bridge):
 * {@code boxes[]}, {@code queues{uuid:[letters]}}, {@code inTransit[]},
 * letter = {from, fromUuid, sentAtMs, arriveAtMs, postagePaid, express, stack}, plus what postbox
 * has to remember across restarts: {@code tutorialSent[]}, {@code penPalGifts{}},
 * {@code penPalPending[]} and {@code grants{}}.</p>
 */
public final class Mail {
    private Mail() {
    }

    /** Cluster tag on every display/interaction entity of every mailbox. */
    public static final String BOX_TAG = "postbox_box";
    /** Per-box tag: {@code postbox_box_<id>}. */
    public static final String FLAG_TAG = "postbox_flag";
    /** Tag on express-courier entities (trader + llamas): interaction-blocked, invulnerable. */
    public static final String COURIER_TAG = "postbox_courier";

    public static final int INBOX_SIZE = 9;

    public static final class Letter {
        public String from;       // sender display name
        public String fromUuid;
        public String toUuid;
        public String toName;
        public long sentAtMs;
        public long arriveAtMs;
        public int postagePaid;   // emeralds actually consumed
        public boolean express;   // any overpay (intentional or block split)
        public String boxId;      // destination box at send time; null = poste restante
        public JsonElement stack; // the letter item, ItemStack.CODEC JSON
        public String nbt;        // the same item as SNBT, only when JSON would change it (see pack)
        public String advancement; // completed for the recipient on delivery; null = none
    }

    public static final class Box {
        public String id;
        public String owner;      // uuid
        public String ownerName;
        public String dim;
        public int x, y, z;       // the END ROD position (the head was consumed into displays)
        public List<Letter> inbox = new ArrayList<>();
        /** A public (server-owned) box: anyone collects their own waiting letters here. */
        public boolean pub;
    }

    public static final class Store {
        public List<Box> boxes = new ArrayList<>();
        public Map<String, List<Letter>> queues = new HashMap<>();
        public List<Letter> inTransit = new ArrayList<>();
        /** Players (uuid) who have been sent the "How to Send Mail" letter. */
        public List<String> tutorialSent = new ArrayList<>();
        /** Pen pal id -> players (uuid) who have had the first answer, and the gift with it. */
        public Map<String, List<String>> penPalGifts = new HashMap<>();
        /** Letters an outside program has been asked to answer. */
        public List<PenPalLedger.Pending> penPalPending = new ArrayList<>();
        /** Player uuid -> advancements to complete the next time they are online. */
        public Map<String, List<String>> grants = new HashMap<>();
    }

    private static Store store;
    private static Path folder;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** The server's {@code config/} folder: the store, the outbox and the pen pals' letters. */
    static Path folder() {
        return folder != null ? folder : FabricLoader.getInstance().getConfigDir();
    }

    /** Use another folder and read the store from there. For tests; the game never calls this. */
    static void useFolder(Path other) {
        folder = other;
        store = null;
    }

    private static Path path() {
        return folder().resolve("postbox_mail.json");
    }

    public static Store store() {
        if (store == null) {
            Path file = path();
            if (Files.exists(file)) {
                try {
                    store = GSON.fromJson(Files.readString(file), new TypeToken<Store>() { }.getType());
                } catch (Exception e) {
                    // Never start over on top of the only copy: back it up first (MailFiles).
                    Path backup = MailFiles.backUpCorrupt(file, System.currentTimeMillis());
                    Postbox.LOGGER.error("[postbox] could not read the mail store {}. It was copied to {} and "
                            + "postbox is starting with an EMPTY store; repair the copy and put it back "
                            + "(with the server stopped) to restore mailboxes and letters.", file, backup, e);
                }
            }
            if (store == null) {
                store = new Store();
            }
            if (store.boxes == null) {
                store.boxes = new ArrayList<>();
            }
            store.boxes.removeIf(b -> b == null); // a stray `null` in the array would NPE every lookup
            for (Box b : store.boxes) {
                if (b.inbox == null) {
                    b.inbox = new ArrayList<>();
                }
            }
            if (store.queues == null) {
                store.queues = new HashMap<>();
            }
            store.queues.replaceAll((uuid, letters) -> letters == null ? new ArrayList<>() : letters);
            if (store.inTransit == null) {
                store.inTransit = new ArrayList<>();
            }
            store.inTransit.removeIf(l -> l == null);
            // Stores written before 0.2.0 have none of these
            if (store.tutorialSent == null) {
                store.tutorialSent = new ArrayList<>();
            }
            if (store.penPalGifts == null) {
                store.penPalGifts = new HashMap<>();
            }
            if (store.penPalPending == null) {
                store.penPalPending = new ArrayList<>();
            }
            store.penPalPending.removeIf(p -> !PenPalLedger.valid(p) || !isUuid(p.playerUuid));
            if (store.grants == null) {
                store.grants = new HashMap<>();
            }
        }
        return store;
    }

    /**
     * Persist the store atomically (temp file + move), so a crash mid-save can't corrupt it.
     * Returns false when nothing was written: whoever is about to give something away once per
     * player has to know that it could not be recorded.
     */
    public static boolean save() {
        try {
            MailFiles.writeAtomically(path(), GSON.toJson(store()));
            return true;
        } catch (IOException | RuntimeException e) {
            Postbox.LOGGER.warn("[postbox] could not save mail store", e);
            return false;
        }
    }

    /**
     * Write this player's file now. The game does that only every few minutes, but the store is saved
     * at once: after a crash in between, a mailed stack would be both in the mail and back in the
     * inventory, and a letter taken out would be in neither. Callers save the side that receives
     * first, so the moment that is left can double something but never lose it.
     */
    static void savePlayer(ServerPlayer player) {
        try {
            ((PlayerListInvoker) player.level().getServer().getPlayerList()).postbox$save(player);
        } catch (RuntimeException e) {
            Postbox.LOGGER.warn("[postbox] could not save the player file of {}", player.getName().getString(), e);
        }
    }

    public static boolean isUuid(String s) {
        try {
            return s != null && UUID.fromString(s) != null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    // --- lookups ---

    public static Box boxById(String id) {
        for (Box b : store().boxes) {
            if (b.id.equals(id)) {
                return b;
            }
        }
        return null;
    }

    /** The recipient's mailbox (players are capped at 1 by default; first wins otherwise). */
    public static Box firstBoxOf(String uuid) {
        for (Box b : store().boxes) {
            if (b.owner.equals(uuid)) {
                return b;
            }
        }
        return null;
    }

    public static Box boxAt(String dim, int x, int y, int z) {
        for (Box b : store().boxes) {
            if (b.x == x && b.y == y && b.z == z && b.dim.equals(dim)) {
                return b;
            }
        }
        return null;
    }

    public static int countOwnedBy(String uuid) {
        int n = 0;
        for (Box b : store().boxes) {
            if (b.owner.equals(uuid)) {
                n++;
            }
        }
        return n;
    }

    public static List<Letter> queueOf(String uuid) {
        return store().queues.computeIfAbsent(uuid, k -> new ArrayList<>());
    }

    /** Letters already queued + still traveling toward this player (the maxQueued gate). */
    public static int pendingCountFor(String uuid) {
        int n = queueOf(uuid).size();
        for (Letter l : store().inTransit) {
            if (uuid.equals(l.toUuid)) {
                n++;
            }
        }
        return n;
    }

    public static int inboxCountFor(String uuid) {
        int n = 0;
        for (Box b : store().boxes) {
            if (b.owner.equals(uuid)) {
                n += b.inbox.size();
            }
        }
        return n;
    }

    // --- item stack (de)serialization ---

    /**
     * Put {@code stack} into {@code letter}. False when it cannot be stored so that it comes back,
     * in which case the letter must not be sent and nothing may be taken for it.
     *
     * <p>JSON has a single number type, so an item carrying free-form data (a bucket of axolotl, a
     * nest with bees, another mod's tool) comes back with its numbers retyped: {@code 1} as a byte
     * where it was an int. Such an item no longer equals the original, so it is kept a second time
     * as SNBT, which is exact, and read from there. {@code stack} stays for tools that read the store.</p>
     */
    public static boolean pack(HolderLookup.Provider registries, Letter letter, ItemStack stack) {
        letter.stack = null;
        letter.nbt = null;
        if (stack.isEmpty()) {
            return false;
        }
        try {
            JsonElement json = encode(registries, JsonOps.INSTANCE, stack);
            if (json == null) {
                return false;
            }
            // Read it the way a restart would: from text
            ItemStack back = decode(registries, JsonOps.INSTANCE, JsonParser.parseString(GSON.toJson(json)));
            if (!ItemStack.matches(stack, back)) {
                String nbt = String.valueOf(encode(registries, NbtOps.INSTANCE, stack));
                if (!ItemStack.matches(stack, decodeNbt(registries, nbt))) {
                    return false;
                }
                letter.nbt = nbt;
            }
            letter.stack = json;
            return true;
        } catch (RuntimeException e) {
            Postbox.LOGGER.warn("[postbox] an item could not be put in the mail: {}", stack, e);
            return false;
        }
    }

    /** The item in a letter, or EMPTY when it cannot be read (then the letter stays where it is). */
    public static ItemStack unpack(HolderLookup.Provider registries, Letter letter) {
        try {
            ItemStack exact = letter.nbt == null ? ItemStack.EMPTY : decodeNbt(registries, letter.nbt);
            return !exact.isEmpty() || letter.stack == null ? exact
                    : decode(registries, JsonOps.INSTANCE, letter.stack);
        } catch (RuntimeException e) {
            Postbox.LOGGER.warn("[postbox] a letter from {} to {} holds an unreadable item", letter.from,
                    letter.toName, e);
            return ItemStack.EMPTY;
        }
    }

    private static <T> T encode(HolderLookup.Provider registries, DynamicOps<T> ops, ItemStack stack) {
        return ItemStack.CODEC.encodeStart(RegistryOps.create(ops, registries), stack).result().orElse(null);
    }

    private static <T> ItemStack decode(HolderLookup.Provider registries, DynamicOps<T> ops, T data) {
        return ItemStack.CODEC.parse(RegistryOps.create(ops, registries), data).result().orElse(ItemStack.EMPTY);
    }

    private static ItemStack decodeNbt(HolderLookup.Provider registries, String snbt) {
        try {
            return decode(registries, NbtOps.INSTANCE, TagParser.parseCompoundFully(snbt));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            return ItemStack.EMPTY;
        }
    }

    public static ServerLevel levelOf(MinecraftServer server, String dim) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(dim)));
    }

    /** Run a command as the server with suppressed output (summon/kill/playsound/particle). */
    public static void run(ServerLevel level, String command) {
        var server = level.getServer();
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), command);
    }
}
