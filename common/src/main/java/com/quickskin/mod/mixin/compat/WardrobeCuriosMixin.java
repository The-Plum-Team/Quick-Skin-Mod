package com.quickskin.mod.mixin.compat;

import com.quickskin.mod.client.rendering.WardrobeCurios;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The first stack read is Curios' cosmetic slot. Leave its equipment fallback untouched. */
@Pseudo
//? if <1.21.2 {
@Mixin(targets = "top.theillusivec4.curios.client.render.CuriosLayer", remap = false)
//?} else {
@Mixin(targets = "top.theillusivec4.curios.client.CuriosClientMod", remap = false)
//?}
public abstract class WardrobeCuriosMixin {
    //? if <1.21.2 {
    @Redirect(method = "lambda$render$1",
    //?} else {
    @Redirect(method = "lambda$registerRenderStateModifiers$0",
    //?}
            at = @At(value = "INVOKE", ordinal = 0, target = "Ltop/theillusivec4/curios/api/type/inventory/IDynamicStackHandler;getStackInSlot(I)Lnet/minecraft/world/item/ItemStack;"),
            remap = false, require = 0, expect = 1, allow = 1)
    //? if <1.21.2 {
    private ItemStack quickskin$cosmetic(@Coerce Object handler, int index) {
    //?} else {
    private static ItemStack quickskin$cosmetic(@Coerce Object handler, int index) {
    //?}
        return WardrobeCurios.display(handler, index);
    }
}
