package com.k33bz.postbox;

import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * The first letter: "How to Send Mail", once per player, with what it takes to try it out. Players
 * who were here before the letter existed get it on their next join.
 */
public final class Tutorial {
    private Tutorial() {
    }

    private static final HourlyLimit LIMIT = new HourlyLimit();

    /** Join hook. Never throws: that would refuse the join. */
    static void onJoin(ServerPlayer player, PostboxConfig cfg) {
        String name = player.getName().getString();
        try {
            send(player.registryAccess(), player.getUUID().toString(), name, cfg);
        } catch (RuntimeException e) {
            Postbox.LOGGER.error("[postbox] the first letter could not be sent to {}", name, e);
        }
    }

    /**
     * Send the letter unless this player has had it. It goes in transit right here, before any
     * other mod's outbox request can be read, so it is the first letter a new player finds.
     */
    static void send(HolderLookup.Provider registries, String uuid, String name, PostboxConfig cfg) {
        List<String> sent = Mail.store().tutorialSent;
        if (!cfg.tutorialEnabled || sent.contains(uuid) || TutorialText.skipped(cfg.tutorialSkipNames, name)) {
            return;
        }
        // On an offline-mode server every new name is a new player: without a limit, joining under
        // one name after another is an emerald farm. Whoever is left out gets it on a later join.
        long now = System.currentTimeMillis();
        if (!LIMIT.open(cfg.tutorialMaxPerHour, now)) {
            Postbox.LOGGER.info("[postbox] no first letter for {} yet: {} were sent in the last hour", name,
                    cfg.tutorialMaxPerHour);
            return;
        }
        List<Gift> gifts = new ArrayList<>();
        int emeralds = TutorialText.emeralds(cfg);
        if (emeralds > 0) {
            gifts.add(new Gift("minecraft:emerald", emeralds)); // first: a full parcel leaves out the last
        }
        gifts.addAll(cfg.tutorialItems);
        List<ItemStackTemplate> items = SystemMail.stacks(gifts);
        List<String> enclosed = items.stream().map(Tutorial::describe).toList();
        ItemStack book = Letters.writtenBook(TutorialText.TITLE, TutorialText.FROM, TutorialText.pages(cfg, enclosed));
        Mail.Letter letter = SystemMail.letter(registries, uuid, name, TutorialText.FROM,
                SystemMail.parcel(TutorialText.FROM, book, items), cfg);
        if (letter == null) {
            return;
        }
        // In one save: a letter that is not recorded would come again with every join
        sent.add(uuid);
        Mail.store().inTransit.add(letter);
        if (!Mail.save()) {
            sent.remove(uuid);
            Mail.store().inTransit.remove(letter);
            return;
        }
        LIMIT.count(now);
    }

    private static String describe(ItemStackTemplate item) {
        return item.count() + "x " + item.create().getHoverName().getString();
    }
}
