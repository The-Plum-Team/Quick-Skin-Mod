package com.quickskin.mod.mixin;

import com.quickskin.mod.networking.WardrobeStorage;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
//? if <1.21.6 {
import net.minecraft.nbt.CompoundTag;
//?} else {
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stored in the same player save as the inventory. No second file or account-wide item cache. */
@Mixin(ServerPlayer.class)
public abstract class WardrobeStorageMixin implements WardrobeStorage {
    @Unique private final NonNullList<ItemStack> quickskin$pieces = NonNullList.withSize(4, ItemStack.EMPTY);

    @Override
    public NonNullList<ItemStack> quickskin$wardrobe() {
        return quickskin$pieces;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"), require = 1, expect = 1, allow = 1)
    //? if <1.21.6 {
    private void quickskin$saveWardrobe(CompoundTag data, CallbackInfo ci) {
        CompoundTag stored = new CompoundTag();
        //? if <1.20.5 {
        ContainerHelper.saveAllItems(stored, quickskin$pieces);
        //?} else {
        ContainerHelper.saveAllItems(stored, quickskin$pieces, ((ServerPlayer)(Object)this).registryAccess());
        //?}
        data.put("quickskin:wardrobe", stored);
    //?} else {
    private void quickskin$saveWardrobe(ValueOutput data, CallbackInfo ci) {
        ContainerHelper.saveAllItems(data.child("quickskin:wardrobe"), quickskin$pieces);
    //?}
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"), require = 1, expect = 1, allow = 1)
    //? if <1.21.6 {
    private void quickskin$loadWardrobe(CompoundTag data, CallbackInfo ci) {
        quickskin$pieces.clear();
        //? if <1.21.5 {
        CompoundTag stored = data.getCompound("quickskin:wardrobe");
        //?} else {
        CompoundTag stored = data.getCompoundOrEmpty("quickskin:wardrobe");
        //?}
        //? if <1.20.5 {
        ContainerHelper.loadAllItems(stored, quickskin$pieces);
        //?} else {
        ContainerHelper.loadAllItems(stored, quickskin$pieces, ((ServerPlayer)(Object)this).registryAccess());
        //?}
    //?} else {
    private void quickskin$loadWardrobe(ValueInput data, CallbackInfo ci) {
        quickskin$pieces.clear();
        ContainerHelper.loadAllItems(data.childOrEmpty("quickskin:wardrobe"), quickskin$pieces);
    //?}
    }

    @Inject(method = "restoreFrom", at = @At("TAIL"), require = 1, expect = 1, allow = 1)
    private void quickskin$restoreWardrobe(ServerPlayer previous, boolean alive, CallbackInfo ci) {
        var old = ((WardrobeStorage) previous).quickskin$wardrobe();
        for (int i = 0; i < old.size(); i++) quickskin$pieces.set(i, old.get(i).copy());
    }
}
