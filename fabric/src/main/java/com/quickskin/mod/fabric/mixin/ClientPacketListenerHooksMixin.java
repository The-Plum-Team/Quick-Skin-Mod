package com.quickskin.mod.fabric.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import com.quickskin.mod.client.hooks.ClientHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fabric: the local player joined a world, and the local player respawned. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerHooksMixin {
    @Unique
    private LocalPlayer quickskin$playerBeforeRespawn;

    //? if >=1.20.2 {
    @Inject(method = "handleLogin", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Options;setServerRenderDistance(I)V", shift = At.Shift.AFTER))
    //?} else {
    @Inject(method = "handleLogin", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Options;broadcastOptions()V"))
    //?}
    private void quickskin$joined(ClientboundLoginPacket packet, CallbackInfo ci) {
        ClientHooks.playerJoin(Minecraft.getInstance().player);
    }

    @Inject(method = "handleRespawn", at = @At("HEAD"))
    private void quickskin$beforeRespawn(ClientboundRespawnPacket packet, CallbackInfo ci) {
        quickskin$playerBeforeRespawn = Minecraft.getInstance().player;
    }

    //? if >=1.20.2 {
    @Inject(method = "handleRespawn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;addEntity(Lnet/minecraft/world/entity/Entity;)V"))
    //?} else {
    @Inject(method = "handleRespawn", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/multiplayer/ClientLevel;addPlayer(ILnet/minecraft/client/player/AbstractClientPlayer;)V"))
    //?}
    private void quickskin$respawned(ClientboundRespawnPacket packet, CallbackInfo ci) {
        LocalPlayer before = quickskin$playerBeforeRespawn;
        quickskin$playerBeforeRespawn = null;
        ClientHooks.playerRespawn(before, Minecraft.getInstance().player);
    }
}
