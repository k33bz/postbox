package com.k33bz.postbox;

import com.google.gson.Gson;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pen pals: letters to somebody who is not a player ({@link PenPal}, "Castle" by default) and the
 * answers to them. A letter to a pen pal travels like any other and ends here instead of in a
 * mailbox. The answer is a system letter; the first one to each player is a parcel with a gift, and
 * it completes an advancement when it arrives.
 *
 * <p>With {@code externalReplies} an outside program may write the answer. Each letter becomes one
 * file, {@code config/postbox_penpals/<Name>/<id>.json}; the program answers through the outbox with
 * {@code {"replyTo": "<id>", "pages": [...]}}. It supplies text and nothing else: who gets the
 * answer, from whom, and what comes with it are decided here. If it stays silent, the answer from
 * the config is sent after {@code externalWaitSeconds}.</p>
 */
public final class PenPals {
    private PenPals() {
    }

    private static final Gson GSON = new Gson();

    /** One letter as the outside program reads it. */
    private static final class Outgoing {
        String id;
        String penPal;
        String playerUuid;
        String playerName;
        long sentAtMs;
        String text;
        boolean first; // the player has not been answered by this pen pal before
    }

    private static final Set<String> HIDDEN = new HashSet<>();

    /**
     * Whether a letter goes to a pen pal, also to one that is no longer in the config: its id is
     * worked out from its name, so nothing else can have it.
     */
    static boolean isPenPal(String toUuid, String toName, PostboxConfig cfg) {
        return cfg.penPalById(toUuid) != null || (toName != null && PenPal.id(toName).equals(toUuid));
    }

    /** Whether the player still has a letter on its way to that pen pal, or an answer coming up. */
    static boolean waiting(String penPalId, String playerUuid) {
        for (Mail.Letter l : Mail.store().inTransit) {
            if (penPalId.equals(l.toUuid) && playerUuid.equals(l.fromUuid)) {
                return true;
            }
        }
        return PenPalLedger.waiting(Mail.store().penPalPending, penPalId, playerUuid);
    }

    /** Say once per name that a player cannot be written to because a pen pal has their name. */
    static void warnHidden(String name) {
        if (HIDDEN.add(name.toLowerCase(Locale.ROOT))) {
            Postbox.LOGGER.warn("[postbox] a player is called '{}' like a pen pal: letters to that name go to the "
                    + "pen pal, not to the player", name);
        }
    }

    /** A letter reached a pen pal. Runs inside the server tick, so it never throws. Callers save. */
    static void receive(HolderLookup.Provider registries, Mail.Letter letter, PostboxConfig cfg) {
        try {
            PenPal pal = cfg.penPalById(letter.toUuid);
            if (pal == null) {
                Postbox.LOGGER.info("[postbox] a letter from {} to {} is not answered: that pen pal is not in the "
                        + "config or is disabled", letter.from, letter.toName);
                return;
            }
            if (!Mail.isUuid(letter.fromUuid)) {
                Postbox.LOGGER.warn("[postbox] a letter to {} names no player to answer ('{}')", pal.name,
                        letter.fromUuid);
                return;
            }
            PenPalLedger.Pending p = new PenPalLedger.Pending();
            p.id = PenPalLedger.letterId(letter.toUuid, letter.fromUuid, letter.sentAtMs);
            p.penPal = pal.name;
            p.playerUuid = letter.fromUuid;
            p.playerName = letter.from;
            p.dueAtMs = System.currentTimeMillis() + pal.externalWaitSeconds * 1000L;
            if (pal.externalReplies && handOver(registries, letter, p)) {
                PenPalLedger.claim(Mail.store().penPalPending, p.id); // the same letter again after a crash
                Mail.store().penPalPending.add(p);
                return;
            }
            answer(registries, p, List.of(), cfg);
        } catch (RuntimeException e) {
            Postbox.LOGGER.error("[postbox] a letter from {} to {} could not be answered", letter.from,
                    letter.toName, e);
        }
    }

    /** An outbox request with {@code replyTo}: use its text for the letter it names, once. */
    static void externalAnswer(HolderLookup.Provider registries, String id, List<String> pages, String body,
                               PostboxConfig cfg) {
        PenPalLedger.Pending p = PenPalLedger.claim(Mail.store().penPalPending, id);
        if (p == null) {
            Postbox.LOGGER.warn("[postbox] outbox answer to letter '{}' dropped: no such letter is waiting "
                    + "(unknown or already answered)", LetterText.cut(id, 64));
            return;
        }
        List<String> text = NoticeText.pages(pages);
        answer(registries, p, text.isEmpty() ? NoticeText.pages(LetterText.fold(body)) : text, cfg);
    }

    /** Send the answer from the config for every letter the outside program left unanswered. */
    static void sweep(HolderLookup.Provider registries, PostboxConfig cfg) {
        List<PenPalLedger.Pending> pending = Mail.store().penPalPending;
        if (pending.isEmpty()) {
            return;
        }
        for (PenPalLedger.Pending late : PenPalLedger.due(pending, System.currentTimeMillis())) {
            PenPalLedger.Pending p = PenPalLedger.claim(pending, late.id);
            try {
                if (p != null) {
                    answer(registries, p, List.of(), cfg);
                }
            } catch (RuntimeException e) {
                Postbox.LOGGER.error("[postbox] the answer from {} to {} could not be sent", late.penPal,
                        late.playerName, e);
            }
        }
    }

    /**
     * Send the one answer to a letter that has been claimed. {@code text} is what the outside program
     * wrote; empty means the answer from the config.
     */
    private static void answer(HolderLookup.Provider registries, PenPalLedger.Pending p, List<String> text,
                               PostboxConfig cfg) {
        try {
            Files.deleteIfExists(file(p));
        } catch (IOException e) {
            Postbox.LOGGER.warn("[postbox] could not delete the answered letter {}", file(p), e);
        }
        PenPal pal = cfg.penPalByName(p.penPal);
        if (pal == null) {
            Postbox.LOGGER.info("[postbox] a letter from {} to {} is not answered: that pen pal is not in the "
                    + "config or is disabled", p.playerName, p.penPal);
            Mail.save();
            return;
        }
        String palId = PenPal.id(pal.name);
        var given = Mail.store().penPalGifts;
        boolean first = PenPalLedger.firstAnswer(given, palId, p.playerUuid);
        ItemStack book = Letters.writtenBook(NoticeText.title(pal.replyTitle), pal.name,
                text.isEmpty() ? pal.answer(first, p.playerName) : text);
        Mail.Letter reply = SystemMail.letter(registries, p.playerUuid, p.playerName, pal.name,
                first ? SystemMail.parcel(pal.name, book, SystemMail.stacks(pal.gifts)) : book, cfg);
        if (reply == null) {
            Mail.save(); // logged; the player may write again
            return;
        }
        reply.advancement = pal.advancement.isEmpty() ? null : pal.advancement;
        if (first) {
            PenPalLedger.markAnswered(given, palId, p.playerUuid); // in the same save as the parcel itself
        }
        SystemMail.post(reply);
        Postbox.LOGGER.info("[postbox] {} answered a letter from {} ({}{})", pal.name, p.playerName,
                text.isEmpty() ? "from the config" : "from outside", first ? ", first answer" : "");
    }

    private static Path file(PenPalLedger.Pending p) {
        return Mail.folder().resolve("postbox_penpals").resolve(p.penPal)
                .resolve(p.id + ".json");
    }

    /** Write a letter for the outside program. False when that failed: then it is answered at once. */
    private static boolean handOver(HolderLookup.Provider registries, Mail.Letter letter, PenPalLedger.Pending p) {
        Outgoing out = new Outgoing();
        out.id = p.id;
        out.penPal = p.penPal;
        out.playerUuid = p.playerUuid;
        out.playerName = p.playerName;
        out.sentAtMs = letter.sentAtMs;
        out.text = LetterText.forOutside(Letters.pages(Mail.unpack(registries, letter)));
        out.first = PenPalLedger.firstAnswer(Mail.store().penPalGifts, letter.toUuid, p.playerUuid);
        try {
            Path file = file(p);
            Files.createDirectories(file.getParent());
            MailFiles.writeAtomically(file, GSON.toJson(out));
            return true;
        } catch (IOException e) {
            Postbox.LOGGER.warn("[postbox] could not write a letter to {} for the outside program; answering it "
                    + "from the config", p.penPal, e);
            return false;
        }
    }
}
