package com.quickskin.mod.networking;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Server-owned inventory transfers. Requests never contain item stacks or a target player. */
final class WardrobeSlots {
    private static final String CURIOS = "top.theillusivec4.curios.api.";

    private WardrobeSlots() {}

    private record Destination(ItemStack current, Object handler, Method setter, int index) {
        void replace(ServerPlayer player, ItemStack stack) throws ReflectiveOperationException {
            if (handler == null) ((WardrobeStorage) player).quickskin$wardrobe().set(index, stack);
            else setter.invoke(handler, index, stack);
        }
    }

    private static Destination external(Object handler, Class<?> type, int slot)
            throws ReflectiveOperationException {
        if (handler == null || slot < 0 || slot >= (int) type.getMethod("getSlots").invoke(handler)) return null;
        ItemStack current = (ItemStack) type.getMethod("getStackInSlot", int.class).invoke(handler, slot);
        return new Destination(current, handler, type.getMethod("setStackInSlot", int.class, ItemStack.class), slot);
    }

    private static Destination armor(ServerPlayer player, EquipmentSlot slot, ItemStack incoming)
            throws ReflectiveOperationException {
        if (!incoming.isEmpty()) {
            //? if <1.21 {
            if (LivingEntity.getEquipmentSlotForItem(incoming) != slot) return null;
            //?} else {
            if (player.getEquipmentSlotForItem(incoming) != slot) return null;
            //?}
        }
        int index = slot.getIndex();
        ItemStack owned = ((WardrobeStorage) player).quickskin$wardrobe().get(index);
        Class<?> api;
        try {
            api = Class.forName("lain.mods.cos.api.CosArmorAPI");
        } catch (ClassNotFoundException absent) {
            return new Destination(owned, null, null, index);
        }
        // A world may gain Cosmetic Armor later. Allow the old piece to be recovered first.
        if (!owned.isEmpty()) return incoming.isEmpty() ? new Destination(owned, null, null, index) : null;
        Object handler = api.getMethod("getCAStacks", UUID.class).invoke(null, player.getUUID());
        return external(handler, Class.forName("lain.mods.cos.api.inventory.CAStacksBase"), index);
    }

    private static Destination accessory(ServerPlayer player, String key, ItemStack incoming)
            throws ReflectiveOperationException {
        String[] parts = key.split("/", -1);
        if (parts.length != 3 || !parts[0].equals("curios")) return null;
        int index = Integer.parseInt(parts[2]);
        if (index < 0) return null;
        Class<?> api = Class.forName(CURIOS + "CuriosApi");
        Object holder = api.getMethod("getCuriosInventory", LivingEntity.class).invoke(null, player);
        Optional<?> resolved = holder instanceof Optional<?> optional ? optional
                : (Optional<?>) holder.getClass().getMethod("resolve").invoke(holder);
        if (resolved.isEmpty()) return null;
        Class<?> inv = Class.forName(CURIOS + "type.capability.ICuriosItemHandler");
        Object group = ((Map<?, ?>) inv.getMethod("getCurios").invoke(resolved.get())).get(parts[1]);
        if (group == null) return null;
        Class<?> type = Class.forName(CURIOS + "type.inventory.ICurioStacksHandler");
        if (!(boolean) type.getMethod("hasCosmetic").invoke(group)
                || !(boolean) type.getMethod("isVisible").invoke(group)) return null;
        Class<?> items = Class.forName(CURIOS + "type.inventory.IDynamicStackHandler");
        Object real = type.getMethod("getStacks").invoke(group);
        if (index >= (int) items.getMethod("getSlots").invoke(real)) return null;
        if (!incoming.isEmpty() && !(boolean) items.getMethod("isItemValid", int.class, ItemStack.class)
                .invoke(real, index, incoming)) return null;
        return external(type.getMethod("getCosmeticStacks").invoke(group), items, index);
    }

    static boolean move(ServerPlayer player, String key, int index, String expected) {
        if (!player.isAlive() || player.isSpectator() || player.containerMenu != player.inventoryMenu
                || !player.inventoryMenu.getCarried().isEmpty() || index < -1 || index >= 36) return false;
        var bag = player.getInventory();
        ItemStack source = index < 0 ? ItemStack.EMPTY : bag.getItem(index);
        if (index >= 0 && (source.isEmpty()
                || !BuiltInRegistries.ITEM.getKey(source.getItem()).toString().equals(expected))) return false;
        EquipmentSlot slot = switch (key) {
            case "head" -> EquipmentSlot.HEAD;
            case "chest" -> EquipmentSlot.CHEST;
            case "legs" -> EquipmentSlot.LEGS;
            case "feet" -> EquipmentSlot.FEET;
            default -> null;
        };
        try {
            Destination target = slot == null ? accessory(player, key, source) : armor(player, slot, source);
            if (target == null) return false;
            ItemStack previous = target.current();
            if (source.isEmpty() && previous.isEmpty()) return false;
            int back = source.getCount() == 1 ? index : bag.getFreeSlot();
            if (!previous.isEmpty() && back < 0) {
                player.sendSystemMessage(Component.translatableWithFallback("quickskin.wardrobe.full",
                        "Make space in your inventory first."), true);
                return false;
            }
            ItemStack one = source.copy();
            if (!one.isEmpty()) one.setCount(1);
            target.replace(player, one);
            if (index >= 0) bag.removeItem(index, 1);
            if (!previous.isEmpty()) bag.setItem(back, previous);
            bag.setChanged();
            player.inventoryMenu.broadcastChanges();
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
            com.quickskin.mod.platform.QuickSkinInfo.LOGGER.debug("Unable to move cosmetic item", unavailable);
            return false;
        }
    }
}
