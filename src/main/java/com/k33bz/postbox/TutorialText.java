package com.k33bz.postbox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The "How to Send Mail" letter as text: takes the prices and names of this server and returns the
 * pages. No Minecraft classes, so the page limits are unit-tested with any config.
 */
public final class TutorialText {
    private TutorialText() {
    }

    public static final String FROM = "Postmaster";
    public static final String TITLE = "How to Send Mail";
    /** Most emeralds the letter carries, whatever postage costs here. */
    static final int MAX_EMERALDS = 64;
    private static final int LISTED_ITEMS = 4;

    /** What a letter to the pen pal costs, and what of that is enclosed. */
    public static int postage(PostboxConfig cfg) {
        return Postage.letterCost(false, true, cfg.tutorialPostageChars, 0, cfg.postageBase,
                cfg.postageCharsPerEmerald, cfg.postageBlocksPerEmerald, cfg.posteRestanteSurcharge);
    }

    /** The emeralds to enclose: the postage for the exercise, none without a pen pal to write to. */
    public static int emeralds(PostboxConfig cfg) {
        return cfg.activePenPals().isEmpty() || cfg.tutorialPostageChars == 0 ? 0
                : Math.min(MAX_EMERALDS, postage(cfg));
    }

    /** True when the player name matches a skip pattern: the whole name, or a prefix ending in *. */
    public static boolean skipped(List<String> patterns, String name) {
        String n = name.toLowerCase(Locale.ROOT);
        for (String raw : patterns) {
            String p = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
            if (p.endsWith("*") ? n.startsWith(p.substring(0, p.length() - 1)) : !p.isEmpty() && n.equals(p)) {
                return true;
            }
        }
        return false;
    }

    /** All pages. {@code enclosed} are the items in the parcel as text, such as "3x Emerald". */
    public static List<String> pages(PostboxConfig cfg, List<String> enclosed) {
        List<String> out = new ArrayList<>();
        StringBuilder first = new StringBuilder("HOW TO SEND MAIL\n\n"
                + (cfg.itemMailEnabled ? "Letters and items" : "Letters") + " reach any player, online or not.\n");
        if (!enclosed.isEmpty()) {
            first.append("\nIn this parcel:");
            for (int i = 0; i < enclosed.size(); i++) {
                if (i == LISTED_ITEMS) {
                    first.append("\nand more");
                    break;
                }
                first.append('\n').append(LetterText.cut(enclosed.get(i), LetterText.LINE_CHARS));
            }
        }
        out.add(first.toString().stripTrailing());

        out.add("WRITING A LETTER\nSneak and right-click any mailbox. Choose who it is for, type your message "
                + "and press Send.\n\nLonger? Write in a book, hold it and choose \"The book in my main hand\".");

        if (cfg.itemMailEnabled) {
            out.add("SENDING AN ITEM\nHold it and choose \"My message and the item in my main hand\". "
                    + "The whole stack goes.\n\nMore than one thing? Put them in a bundle and send that.");
        }

        StringBuilder price = new StringBuilder("POSTAGE\nIn emeralds, from your inventory:");
        price.append('\n').append(cfg.postageBase).append(" to send");
        price.append("\n+1 per ").append(cfg.postageCharsPerEmerald).append(" characters or part");
        price.append("\n+1 per ").append(cfg.postageBlocksPerEmerald).append(" blocks or part");
        if (cfg.itemMailEnabled && cfg.itemMailSurcharge > 0) {
            price.append("\n+").append(cfg.itemMailSurcharge).append(" with an item");
        }
        if (cfg.posteRestanteSurcharge > 0) {
            price.append("\n+").append(cfg.posteRestanteSurcharge).append(" if they have no mailbox");
        }
        out.add(price.toString());

        // Per 1000 blocks: per 100 the default would read "1s", and half of that "0s"
        long per1000 = Math.round(cfg.secondsPer100Blocks * 10 * 1000);
        out.add("TRAVEL TIME\n"
                + (per1000 >= 1000 ? Postage.eta(per1000) + " per 1000 blocks, at least " : "About ")
                + Postage.eta(cfg.minDeliverySeconds * 1000L) + ".\nWithout a mailbox: "
                + Postage.eta(cfg.posteRestanteDeliverySeconds * 1000L)
                + ".\n\nEach extra emerald halves it.\n\nMail left at their own mailbox is free.");

        if (!cfg.activePenPals().isEmpty()) {
            PenPal pal = cfg.activePenPals().get(0);
            int emeralds = emeralds(cfg);
            // The form shows one name at a time, players first: without Filter it is many clicks away
            StringBuilder exercise = new StringBuilder("TRY IT NOW\nSearch for ").append(pal.name)
                    .append(", press Filter, say hello and press Send.\n");
            if (emeralds > 0) {
                exercise.append(emeralds >= postage(cfg)
                        ? "\nThe emeralds in this parcel pay for up to " + cfg.tutorialPostageChars
                                + " characters.\n"
                        : "\nThe emeralds in this parcel help to pay for it.\n");
            }
            exercise.append(pal.gifts.isEmpty() ? "\nYou will get an answer."
                    : "\nYou will get an answer and a gift.");
            out.add(exercise.toString());
        }

        out.add("READING MAIL\nRight-click your own mailbox or a public one and click a letter to take it. "
                + "Right-click a parcel to unpack it.\n\n/mail shows what is on its way.");
        out.add("YOUR OWN MAILBOX\nAsk an admin for a Rainbow Mailbox head. Place an end rod and put the head on top of it. "
                + "Your mail is delivered there from then on.");
        return out;
    }
}
