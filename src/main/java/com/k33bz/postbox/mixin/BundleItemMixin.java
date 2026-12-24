package com.k33bz.postbox.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A parcel holds more than a player can put into a bundle: the letter comes on top of a full stack.
 * Right-clicking it onto a slot that takes nothing (armour, a crafting result) makes the game take a
 * stack out, fail to place it, and put it back without checking that it still fits. In an overfull
 * bundle it does not, and the stack was gone. Now the player gets it instead.
 */
@Mixin(BundleItem.class)
public class BundleItemMixin {

    @WrapOperation(
            method = "overrideStackedOnOther",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/component/BundleContents$Mutable;tryInsert(Lnet/minecraft/world/item/ItemStack;)I")
    )
    private int postbox$keepWhatNoLongerFits(BundleContents.Mutable contents, ItemStack rest, Operation<Integer> insert,
                                             ItemStack bundle, Slot slot, ClickAction action, Player player) {
        int inserted = insert.call(contents, rest);
        if (!rest.isEmpty() && !player.getInventory().add(rest)) {
            player.level().addFreshEntity(new ItemEntity(player.level(),
                    player.getX(), player.getY() + 0.4, player.getZ(), rest));
        }
        return inserted;
    }
}
