package com.quickskin.mod.fabric.mixin;

import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
//? if >=26.2 {
import com.quickskin.mod.client.hooks.ClientHooks;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//?}

/** Fabric, from Minecraft 26.2, where {@code Gui} sets the screen: a screen is about to be shown. */
@Mixin(Gui.class)
public abstract class GuiHooksMixin {
    //? if >=26.2 {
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
