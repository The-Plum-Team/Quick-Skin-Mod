package com.quickskin.mod.fabric.mixin;

import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import com.quickskin.mod.fabric.FabricScreenHooks;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fabric: a screen built its widgets. Fabric API's own event also runs after a resize that keeps
 * the widgets and not after a screen rebuilds itself, so widgets added from it would double or go
 * missing; this runs exactly once after each {@code init()}.
 */
@Mixin(Screen.class)
public abstract class ScreenHooksMixin {
    //? if <1.21.11 {
    @Inject(method = "init(Lnet/minecraft/client/Minecraft;II)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;init()V", shift = At.Shift.AFTER))
    private void quickskin$built(CallbackInfo ci) {
        FabricScreenHooks.built((Screen) (Object) this);
    }
    //?} else if >=1.21.11 {
    @Inject(method = "init(II)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;init()V", shift = At.Shift.AFTER))
    private void quickskin$built(CallbackInfo ci) {
        FabricScreenHooks.built((Screen) (Object) this);
    }
    //?}

    @Inject(method = "rebuildWidgets", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;init()V", shift = At.Shift.AFTER))
    private void quickskin$rebuilt(CallbackInfo ci) {
        FabricScreenHooks.built((Screen) (Object) this);
    }
}
