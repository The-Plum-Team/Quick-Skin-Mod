package com.quickskin.mod.fabric.mixin;

import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import com.quickskin.mod.event.ServerHooks;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
//? if >=1.20.2 {
import net.minecraft.server.network.CommonListenerCookie;
//?} else {
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//?}
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fabric: a player joined (once the game placed them) and a player is about to leave. */
@Mixin(PlayerList.class)
public abstract class PlayerListHooksMixin {
    //? if >=1.20.2 {
    @Inject(method = "placeNewPlayer", at = @At("RETURN"))
    private void quickskin$playerJoined(Connection connection, ServerPlayer player, CommonListenerCookie cookie,
                                        CallbackInfo ci) {
        ServerHooks.fire(ServerHooks.PLAYER_JOIN, player);
    }
    //?} else {
    @Inject(method = "placeNewPlayer", at = @At("RETURN"))
    private void quickskin$playerJoined(Connection connection, ServerPlayer player, CallbackInfo ci) {
        ServerHooks.fire(ServerHooks.PLAYER_JOIN, player);
    }

    /** Only 1.20.1 listens to this one: later versions send the appearances again another way. */
    @Inject(method = "respawn", at = @At("RETURN"))
    private void quickskin$playerRespawned(ServerPlayer player, boolean keepEverything,
                                           CallbackInfoReturnable<ServerPlayer> cir) {
        ServerHooks.fire(ServerHooks.PLAYER_RESPAWN, cir.getReturnValue());
    }
    //?}

    @Inject(method = "remove", at = @At("HEAD"))
    private void quickskin$playerLeaving(ServerPlayer player, CallbackInfo ci) {
        ServerHooks.fire(ServerHooks.PLAYER_QUIT, player);
    }
}
