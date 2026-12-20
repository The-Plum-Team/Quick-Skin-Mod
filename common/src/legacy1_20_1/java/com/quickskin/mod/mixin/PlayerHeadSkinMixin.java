package com.quickskin.mod.mixin;

import com.mojang.authlib.GameProfile;
import com.quickskin.mod.client.compat.LegacyProfileSkins;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Use vanilla's player-head render type with the registered texture, skipping a second HTTP load. */
@Mixin(SkullBlockRenderer.class)
public abstract class PlayerHeadSkinMixin {
    // A placed head with both ID and name but no texture asks the profile cache by name.
    // In offline mode the answer may be a different account. Keep the server's original
    // UUID for this draw only, without modifying the owner's data or vanilla's lookup.
    @Redirect(method = "render(Lnet/minecraft/world/level/block/entity/SkullBlockEntity;F"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/SkullBlockEntity;"
                    + "getOwnerProfile()Lcom/mojang/authlib/GameProfile;"),
            require = 0, expect = 1, allow = 1)
    private GameProfile quickskin$placedHead(SkullBlockEntity head) {
        GameProfile resolved = head.getOwnerProfile();
        if (!(head instanceof LegacyProfileSkins.SuppliedOwner source)) return resolved;
        GameProfile supplied = source.quickskin$suppliedOwner();
        if (supplied == null || resolved != null && supplied.getId().equals(resolved.getId())) return resolved;
        return LegacyProfileSkins.texture(supplied) != null ? supplied : resolved;
    }

    @Inject(method = "getRenderType", at = @At("HEAD"), cancellable = true,
            require = 0, expect = 1, allow = 1)
    private static void quickskin$playerHead(SkullBlock.Type type, GameProfile profile,
                                             CallbackInfoReturnable<RenderType> cir) {
        if (type != SkullBlock.Types.PLAYER) return;
        ResourceLocation skin = LegacyProfileSkins.texture(profile);
        if (skin != null) cir.setReturnValue(RenderType.entityTranslucent(skin));
    }
}
