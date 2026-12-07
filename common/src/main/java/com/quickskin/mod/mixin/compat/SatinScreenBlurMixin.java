package com.quickskin.mod.mixin.compat;

//? if <1.21 {
import com.quickskin.mod.client.immersive.ImmersiveMode;
import net.minecraft.client.renderer.PostChain;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/**
 * Keeps the Blur mod's screen blur off the immersive view. Blur (Forge, and its Fabric original
 * before it used the game's own blur) blurs the whole world through a Satin post effect of its
 * {@code blur} namespace whenever a screen opens; in the immersive view the world, the player in
 * it included, is what the screen floats over, so the player came out blurred. Only that effect
 * is skipped, and only while the view runs: Blur keeps its own state, so the pause menu behind
 * the skin menu is blurred again once the view has ended, and other mods' Satin effects run.
 *
 * <p>Satin draws a managed effect in {@code ResettableManagedShaderEffect.render}, named by
 * string and gated on its class file in {@link EarsMixinPlugin}; Satin's own names are not
 * remapped. The game's blur (1.20.5 and later), which Blur+ drives, is drawn by a screen's
 * background, which a screen in the immersive view never draws. The class exists, empty, from
 * 1.21.</p>
 */
@Pseudo
@Mixin(targets = "ladysnake.satin.impl.ResettableManagedShaderEffect", remap = false)
public abstract class SatinScreenBlurMixin {
//? if <1.21 {
    @Shadow(remap = false)
    public abstract PostChain getShaderEffect();

    @Inject(method = "render(F)V", at = @At("HEAD"), cancellable = true, require = 0, expect = 1,
            allow = 1, remap = false)
    private void quickskin$noScreenBlurInImmersiveView(float tickDelta, CallbackInfo callback) {
        if (!ImmersiveMode.running()) {
            return;
        }
        PostChain effect = getShaderEffect();
        if (effect != null && effect.getName().startsWith("blur:")) {
            callback.cancel();
        }
    }
//?}
}
