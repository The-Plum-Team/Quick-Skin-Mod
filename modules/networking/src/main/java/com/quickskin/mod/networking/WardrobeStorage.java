package com.quickskin.mod.networking;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;

/** Native cosmetic slots, feet to head. Only accessed on the game server thread. */
public interface WardrobeStorage {
    NonNullList<ItemStack> quickskin$wardrobe();
}
