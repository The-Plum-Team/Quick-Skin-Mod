package com.quickskin.mod.mixin.immersive;

import com.quickskin.mod.client.immersive.ImmersiveMode;
//? if <26.2 {
import net.minecraft.client.gui.Gui;
//?} else {
import net.minecraft.client.gui.Hud;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * No HUD while the immersive view runs, as with F1 and no screen open, when the game skips the
 * HUD altogether. Hiding the GUI is not enough with a screen open: the game then still draws the
 * HUD, whose vignette, helmet, frost and portal overlays, scoreboard, chat and player list ignore
 * the option, and so do many other mods' HUD elements. The view also hides the GUI (the option to
 * 26.1, the HUD's own state from 26.2), which the first-person hand follows.
 *
 * <p>The HUD is {@code Gui.render} to 1.21.11, {@code Gui.extractRenderState} on 26.1 to 26.1.2
 * and {@code Hud.extractRenderState} from 26.2. Forge 1.20.1 draws it in its own
 * {@code ForgeGui.render}, which Quick Skin's Forge client stops at {@code RenderGuiEvent.Pre}
 * instead.</p>
 */
//? if <26.2 {
@Mixin(Gui.class)
//?} else {
@Mixin(Hud.class)
//?}
public abstract class ImmersiveHudMixin {
//? if <1.21 {
    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;F)V", at = @At("HEAD"), cancellable = true,
            require = 0, expect = 1, allow = 1)
//?} else if <26.1 {
    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
            at = @At("HEAD"), cancellable = true, require = 0, expect = 1, allow = 1)
//?} else if <26.4 {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
            at = @At("HEAD"), cancellable = true, require = 0, expect = 1, allow = 1)
//?} else {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
            at = @At("HEAD"), cancellable = true, require = 0, expect = 1, allow = 1)
//?}
    private void quickskin$noHudInImmersiveView(CallbackInfo callback) {
        if (ImmersiveMode.running()) {
            callback.cancel();
        }
    }
}
