package com.quickskin.mod.mixin;

import com.mojang.authlib.GameProfile;
import com.quickskin.mod.client.compat.LegacyProfileSkins;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep the supplied profile for rendering only. Vanilla may resolve its name to a different UUID. */
@Mixin(SkullBlockEntity.class)
public abstract class PlayerHeadOwnerMixin implements LegacyProfileSkins.SuppliedOwner {
    @Unique
    private GameProfile quickskin$suppliedOwner;

    @Inject(method = "setOwner", at = @At("HEAD"), require = 0, expect = 1, allow = 1)
    private void quickskin$rememberOwner(@Nullable GameProfile profile, CallbackInfo ci) {
        quickskin$suppliedOwner = profile != null && profile.getId() != null
                && !profile.getProperties().containsKey("textures") ? profile : null;
    }

    @Override
    public @Nullable GameProfile quickskin$suppliedOwner() {
        return quickskin$suppliedOwner;
    }
}
