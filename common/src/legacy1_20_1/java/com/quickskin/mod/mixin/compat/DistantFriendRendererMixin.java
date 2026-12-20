package com.quickskin.mod.mixin.compat;

import com.mojang.authlib.GameProfile;
import com.quickskin.mod.client.compat.LegacyProfileSkins;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 1.20.1 uses the old profile map and HTTP downloader. Later builds ask for a PlayerSkin. */
@Pseudo
@Mixin(targets = "com.mrbysco.distantfriends.client.renderer.FriendRenderer", remap = false)
public abstract class DistantFriendRendererMixin {
    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true,
            require = 0, expect = 1, allow = 1, remap = false)
    private void quickskin$friendSkin(GameProfile profile, CallbackInfoReturnable<ResourceLocation> cir) {
        ResourceLocation skin = LegacyProfileSkins.texture(profile);
        if (skin != null) cir.setReturnValue(skin);
    }
}
