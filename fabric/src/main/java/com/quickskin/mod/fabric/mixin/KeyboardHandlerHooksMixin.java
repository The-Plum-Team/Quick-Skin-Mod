package com.quickskin.mod.fabric.mixin;

import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import com.quickskin.mod.client.hooks.ClientHooks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=1.21.9 {
import net.minecraft.client.input.KeyEvent;
//?}

/** Fabric: a key event of the game's window, once the game handled it. */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerHooksMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    //? if <1.21.9 {
    @Inject(method = "keyPress", at = @At("RETURN"))
    private void quickskin$keyChanged(long window, int key, int scanCode, int action, int modifiers, CallbackInfo ci) {
        if (window == minecraft.getWindow().getWindow()) {
            ClientHooks.rawKeyPressed(minecraft, key, scanCode, action, modifiers);
        }
    }
    //?} else if >=1.21.9 {
    @Inject(method = "keyPress", at = @At("RETURN"))
    private void quickskin$keyChanged(long window, int action, KeyEvent event, CallbackInfo ci) {
        if (window == minecraft.getWindow().handle()) {
            ClientHooks.rawKeyPressed(minecraft, action, event);
        }
    }
    //?}
}
