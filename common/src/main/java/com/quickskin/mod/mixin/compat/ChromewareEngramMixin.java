package com.quickskin.mod.mixin.compat;

//? if <1.21.2 {
import com.mojang.authlib.GameProfile;
import com.quickskin.mod.client.compat.ChromewareSkins;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
//?}
//? if <1.20.2 {
import com.quickskin.mod.client.compat.CPMCompatIntegration;
import com.quickskin.mod.client.services.PlayerAppearanceService;
import com.quickskin.mod.common.data.PlayerAppearance;
import net.minecraft.resources.ResourceLocation;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Create: Chromeware 1.4.x sends the wearer's UUID and the worn body's profile to every observer. */
@Pseudo
@Mixin(targets = "com.chromeware.client.engram.EngramClient", remap = false)
public abstract class ChromewareEngramMixin {
//? if <1.21.2 {
    @Shadow private static Map<UUID, GameProfile> looks;
    @Shadow private static boolean resolving;

    @Inject(method = "register", at = @At("TAIL"), require = 0, expect = 1, allow = 1, remap = false)
    private static void quickskin$readBodies(CallbackInfo ci) {
        ChromewareSkins.use(() -> resolving || Minecraft.getInstance().level == null ? Map.of() : looks);
    }

    /**
     * Chromeware normally asks the body's PlayerInfo, which already gets its Quick Skin skin.
     * If that player is absent, skip the secondary lookup by name. A namesake on an offline
     * server can have a different UUID. Keep Chromeware's own fallback for the exact profile.
     */
    @Inject(
            method = "worn(Lcom/mojang/authlib/GameProfile;Ljava/util/function/Supplier;Ljava/util/function/Function;Ljava/util/function/Function;)Ljava/lang/Object;",
            at = @At("HEAD"), cancellable = true, require = 0, expect = 1, allow = 1, remap = false)
    private static void quickskin$missingBody(GameProfile wearer, Supplier<?> original,
                                              Function<PlayerInfo, ?> online, Function<GameProfile, ?> fallback,
                                              CallbackInfoReturnable<Object> cir) {
        GameProfile body = ChromewareSkins.body(wearer.getId());
        if (body == null || body.getId() == null) return;
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || connection.getPlayerInfo(body.getId()) != null) return;

        Object value = fallback.apply(body);
        //? if <1.20.2 {
        // Forge's fallback bypasses PlayerInfo and reads only vanilla profile textures. Its
        // two worn() calls return a texture and a model name. NeoForge goes through SkinManager.
        PlayerAppearanceService service = PlayerAppearanceService.getInstance();
        UUID owner = body.getId();
        if (!CPMCompatIntegration.shouldDeferToCPM() && service.hasActiveSkin(owner)) {
            ResourceLocation texture = service.getSkinLocation(owner);
            if (texture != null) {
                if (value instanceof ResourceLocation) value = texture;
                if (value instanceof String) value = PlayerAppearance.vanillaModelName(service.getModelName(owner));
            }
        }
        //?}
        cir.setReturnValue(value);
    }
//?}
}
