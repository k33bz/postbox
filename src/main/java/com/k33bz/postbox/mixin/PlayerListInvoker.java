package com.k33bz.postbox.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets {@link com.k33bz.postbox.Mail#savePlayer} write one player's file now. */
@Mixin(PlayerList.class)
public interface PlayerListInvoker {
    @Invoker("save")
    void postbox$save(ServerPlayer player);
}
