package com.quickskin.mod.fabric.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import com.quickskin.mod.client.hooks.ClientHooks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=1.21.9 {
import net.minecraft.client.input.MouseButtonInfo;
//?}

/** Fabric: a mouse button and a scroll as the window reports them, before the game acts on them. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerHooksMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    //? if <1.21.9 {
    @Inject(method = "onPress", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;getOverlay()Lnet/minecraft/client/gui/screens/Overlay;",
            ordinal = 0), cancellable = true)
    private void quickskin$buttonChanged(long window, int button, int action, int mods, CallbackInfo ci) {
        if (ClientHooks.rawMouseClickedPre(minecraft, button, action, mods).isPresent()) {
            ci.cancel();
        }
    }
    //?} else if >=1.21.9 && <26.2 {
    @Inject(method = "onButton", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;getOverlay()Lnet/minecraft/client/gui/screens/Overlay;",
            ordinal = 0), cancellable = true)
    private void quickskin$buttonChanged(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (ClientHooks.rawMouseClickedPre(minecraft, button, action).isPresent()) {
            ci.cancel();
        }
    }
    //?} else if >=26.2 {
    @Inject(method = "onButton", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Gui;overlay()Lnet/minecraft/client/gui/screens/Overlay;",
            ordinal = 0), cancellable = true)
    private void quickskin$buttonChanged(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (ClientHooks.rawMouseClickedPre(minecraft, button, action).isPresent()) {
            ci.cancel();
        }
    }
    //?}

    /** With no screen open; the amounts are the game's own, after its sensitivity and discrete options. */
    @Inject(method = "onScroll", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;isSpectator()Z", ordinal = 0), cancellable = true)
    private void quickskin$scrolled(long window, double xOffset, double yOffset, CallbackInfo ci) {
        boolean discrete = minecraft.options.discreteMouseScroll().get();
        double sensitivity = minecraft.options.mouseWheelSensitivity().get();
        double amountY = (discrete ? Math.signum(yOffset) : yOffset) * sensitivity;
        //? if <1.20.2 {
        if (ClientHooks.rawMouseScrolled(minecraft, amountY).isPresent()) {
            ci.cancel();
        }
        //?} else {
        double amountX = (discrete ? Math.signum(xOffset) : xOffset) * sensitivity;
        if (ClientHooks.rawMouseScrolled(minecraft, amountX, amountY).isPresent()) {
            ci.cancel();
        }
        //?}
    }
}
