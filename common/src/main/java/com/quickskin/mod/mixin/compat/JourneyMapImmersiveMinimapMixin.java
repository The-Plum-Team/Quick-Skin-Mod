package com.quickskin.mod.mixin.compat;

import com.quickskin.mod.client.immersive.ImmersiveMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps JourneyMap's minimap out of the immersive view, which draws as with F1. With its "minimap
 * behind screens" option on (the default), JourneyMap draws the minimap under every open screen
 * from {@code ScreenEventHandler.onScreenPreRender}, whatever the hidden GUI says, so it showed
 * in a corner of the floating skin menu. Only that draw is skipped, and only while the view runs.
 *
 * <p>Every JourneyMap build from 1.20.1 on draws it there. JourneyMap's classes are not
 * obfuscated, so the target is named by string and nothing here is remapped; the handler takes
 * none of the method's arguments, whose Minecraft types are named differently per loader.</p>
 */
@Pseudo
@Mixin(targets = "journeymap.client.event.handlers.ScreenEventHandler", remap = false)
public abstract class JourneyMapImmersiveMinimapMixin {

    @Inject(
            method = "onScreenPreRender",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            expect = 1,
            allow = 1,
            remap = false
    )
    private void quickskin$noMinimapInImmersiveView(CallbackInfo callback) {
        if (ImmersiveMode.running()) {
            callback.cancel();
        }
    }
}
