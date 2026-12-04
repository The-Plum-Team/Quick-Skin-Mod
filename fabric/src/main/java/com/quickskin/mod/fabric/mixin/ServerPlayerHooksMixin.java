package com.quickskin.mod.fabric.mixin;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import com.quickskin.mod.event.ServerHooks;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fabric: a player arrived in another dimension. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerHooksMixin {
    @Inject(method = "triggerDimensionChangeTriggers", at = @At("HEAD"))
    private void quickskin$changedDimension(ServerLevel from, CallbackInfo ci) {
        ServerHooks.fire(ServerHooks.PLAYER_CHANGED_DIMENSION, (ServerPlayer) (Object) this);
    }
}
