package com.quickskin.mod.fabric.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import com.quickskin.mod.client.hooks.ClientHooks;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fabric: the local player is leaving a world, and a screen is about to be shown (from 26.2 the
 * game sets screens in {@code Gui}: see {@code GuiHooksMixin}).
 */
@Mixin(Minecraft.class)
public abstract class MinecraftHooksMixin {
    @Shadow
    @Nullable
    public LocalPlayer player;

    //? if <1.20.2 {
    @Inject(method = "clearLevel(Lnet/minecraft/client/gui/screens/Screen;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/GameNarrator;clear()V"))
    private void quickskin$leaving(Screen screen, CallbackInfo ci) {
        ClientHooks.playerQuit(player);
    }
    //?} else if <1.20.5 {
    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/GameNarrator;clear()V"))
    private void quickskin$leaving(Screen screen, CallbackInfo ci) {
        ClientHooks.playerQuit(player);
    }
    //?} else if <1.21.11 {
    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/GameNarrator;clear()V"))
    private void quickskin$leaving(Screen screen, boolean keepResourcePacks, CallbackInfo ci) {
        ClientHooks.playerQuit(player);
    }
    //?} else if >=1.21.11 {
    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/GameNarrator;clear()V"))
    private void quickskin$leaving(Screen screen, boolean keepResourcePacks, boolean stopSound, CallbackInfo ci) {
        ClientHooks.playerQuit(player);
    }
    //?}

    //? if <26.2 {
    /**
     * Before the game does anything for the new screen, as the other loaders ask. A refused
     * screen leaves the current one, which has not been told it is going, untouched.
     */
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void quickskin$screenAboutToShow(@Nullable Screen screen, CallbackInfo ci) {
        if (ClientHooks.setScreen(screen).isFalse()) {
            ci.cancel();
        }
    }
    //?}
}
