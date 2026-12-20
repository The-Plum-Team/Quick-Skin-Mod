package com.quickskin.mod.mixin.compat;

import com.quickskin.mod.client.rendering.WardrobeCurios;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
//? if <1.21.2 {
import org.spongepowered.asm.mixin.injection.ModifyArg;
import java.util.function.BiFunction;
//?} else {
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;
//?}

/** Elytra Slot uses its own client layer. Never change its equipped or flight checks. */
@Pseudo
//? if <1.21.2 {
@Mixin(targets = "com.illusivesoulworks.elytraslot.ElytraSlotCommonMod", remap = false)
//?} else {
@Mixin(targets = "com.illusivesoulworks.elytraslot.ElytraSlotNeoForgeClientMod", remap = false)
//?}
public abstract class WardrobeWingsMixin {
    //? if <1.21.2 {
    @ModifyArg(method = "getElytraRender", index = 1, remap = false, require = 0, expect = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lcom/illusivesoulworks/elytraslot/platform/services/IElytraPlatform;processSlots(Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/BiFunction;)V"))
    private static BiFunction<ItemStack, Boolean, Boolean> quickskin$previewWings(
            LivingEntity entity, BiFunction<ItemStack, Boolean, Boolean> render) {
        ItemStack wings = WardrobeCurios.wings(entity);
        if (!wings.isEmpty() && Boolean.TRUE.equals(render.apply(wings, true))) {
            return (stack, visible) -> true;
        }
        return render;
    }
    //?} else {
    @Redirect(method = "lambda$elytraRenderState$0",
            at = @At(value = "INVOKE", target = "Ltop/theillusivec4/curios/api/type/inventory/IDynamicStackHandler;getStackInSlot(I)Lnet/minecraft/world/item/ItemStack;"),
            remap = false, require = 0, expect = 1, allow = 1)
    private static ItemStack quickskin$previewWings(@Coerce Object handler, int index,
                                                   LivingEntity entity, @Coerce Object renderState) {
        return WardrobeCurios.displayWings(entity, handler, index);
    }
    //?}
}
