package com.k33bz.postbox;

import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SimpleGui;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/**
 * What a player sees at a PUBLIC mailbox: the first nine letters of their own waiting queue.
 * Clicking one takes it. Nothing is copied out of the store to show it, so closing the screen
 * can never lose a letter. A player who also owns a mailbox keeps using that for letters that
 * were delivered into it; this screen only shows what is still waiting.
 */
public class QueueGui extends SimpleGui {
    private final String uuid;

    public static void open(ServerPlayer player) {
        new QueueGui(player).open();
    }

    private QueueGui(ServerPlayer player) {
        super(MenuType.GENERIC_3x3, player, false);
        this.uuid = player.getUUID().toString();
        this.setTitle(Component.literal("Your mail"));
        refresh();
    }

    private void refresh() {
        ServerLevel level = (ServerLevel) player.level();
        List<Mail.Letter> queue = Mail.queueOf(uuid);
        int more = Math.max(0, queue.size() - Mail.INBOX_SIZE);
        boolean ownBoxHasMail = Mail.inboxCountFor(uuid) > 0;
        for (int slot = 0; slot < Mail.INBOX_SIZE; slot++) {
            if (slot < queue.size()) {
                Mail.Letter letter = queue.get(slot);
                ItemStack stack = Mail.unpack(level.registryAccess(), letter);
                GuiElementBuilder el = stack.isEmpty()
                        ? new GuiElementBuilder(Items.PAPER)
                                .setName(Component.literal("Unreadable letter").withStyle(ChatFormatting.GRAY))
                        : GuiElementBuilder.from(stack);
                String when = new SimpleDateFormat("MMM d, HH:mm").format(new Date(letter.sentAtMs));
                el.setLore(List.of(
                        Component.literal("From " + letter.from + " — " + when).withStyle(ChatFormatting.GRAY),
                        Component.literal("Click to take").withStyle(ChatFormatting.DARK_GRAY)));
                final Mail.Letter which = letter;
                el.setCallback((index, type, action, gui) -> {
                    if (take(player, which)) {
                        refresh();
                    }
                });
                this.setSlot(slot, el);
            } else {
                String text = more > 0 ? more + " more waiting"
                        : ownBoxHasMail ? "More in your own mailbox" : "Empty";
                this.setSlot(slot, new GuiElementBuilder(Items.GLASS_PANE)
                        .setName(Component.literal(text).withStyle(ChatFormatting.DARK_GRAY)));
            }
        }
    }

    /**
     * Move {@code letter} from the player's queue into their inventory (overflow drops at their
     * feet). The letter is matched by identity, so a queue that changed since the screen was drawn
     * cannot hand out the wrong one. A letter that cannot be turned back into an item stays queued.
     */
    static boolean take(ServerPlayer player, Mail.Letter letter) {
        List<Mail.Letter> queue = Mail.queueOf(player.getUUID().toString());
        int at = -1;
        for (int i = 0; i < queue.size(); i++) {
            if (queue.get(i) == letter) {
                at = i;
                break;
            }
        }
        if (at < 0) {
            return true; // already gone: redraw
        }
        ServerLevel level = (ServerLevel) player.level();
        ItemStack stack = Mail.unpack(level.registryAccess(), letter);
        if (stack.isEmpty()) {
            return false;
        }
        queue.remove(at);
        if (!player.getInventory().add(stack)) {
            level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY() + 0.4, player.getZ(), stack));
        }
        Mail.savePlayer(player);
        Mail.save();
        return true;
    }
}
