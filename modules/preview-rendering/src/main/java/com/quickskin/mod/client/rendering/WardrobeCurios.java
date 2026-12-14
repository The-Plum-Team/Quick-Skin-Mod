package com.quickskin.mod.client.rendering;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/** Optional Curios bridge. A slot is identified by its type and index, never by its UI position. */
public final class WardrobeCurios {
    private static final String API = "top.theillusivec4.curios.api.";
    private static final Methods METHODS = resolve();

    // Rendering reads every slot of every nearby player. Index only our own handlers once per tick.
    private static WeakReference<LivingEntity> owner = new WeakReference<>(null);
    private static int indexedTick = -1;
    private static final Map<Object, Binding> LOCAL = new WeakHashMap<>();

    private record Binding(String type, WeakReference<Object> stacks) {}

    private WardrobeCurios() {}

    private record Methods(Method inventory, Method slots, Method types, Method icon, Method visible,
                           Method stacks, Method cosmetics, Method size, Method read, Method valid) {}

    private static Methods resolve() {
        try {
            Class<?> api = Class.forName(API + "CuriosApi");
            Class<?> inv = Class.forName(API + "type.capability.ICuriosItemHandler");
            Class<?> handler = Class.forName(API + "type.inventory.ICurioStacksHandler");
            Class<?> items = Class.forName(API + "type.inventory.IDynamicStackHandler");
            Class<?> type = Class.forName(API + "type.ISlotType");
            return new Methods(api.getMethod("getCuriosInventory", LivingEntity.class), inv.getMethod("getCurios"),
                    api.getMethod("getPlayerSlots", Level.class), type.getMethod("getIcon"),
                    handler.getMethod("isVisible"), handler.getMethod("getStacks"),
                    handler.getMethod("getCosmeticStacks"), items.getMethod("getSlots"),
                    items.getMethod("getStackInSlot", int.class), items.getMethod("isItemValid", int.class, ItemStack.class));
        } catch (ReflectiveOperationException | LinkageError missing) {
            return null;
        }
    }

    public record Slot(String type, int index, Object icon, Object stacks, Object cosmetics) {
        public String key() {
            return "curios/" + type + "/" + index;
        }

        public boolean accepts(ItemStack stack) {
            try {
                return !stack.isEmpty() && (boolean) METHODS.valid.invoke(stacks, index, stack);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                return false;
            }
        }

        public ItemStack visible() {
            ItemStack item = display(cosmetics, index);
            return item.isEmpty() ? read(stacks, index) : item;
        }
    }

    private static Map<?, ?> inventory() throws ReflectiveOperationException {
        var player = Minecraft.getInstance().player;
        if (METHODS == null || player == null) return Map.of();
        Object holder = METHODS.inventory.invoke(null, player);
        Optional<?> resolved = holder instanceof Optional<?> optional ? optional
                : (Optional<?>) holder.getClass().getMethod("resolve").invoke(holder);
        return resolved.isEmpty() ? Map.of() : (Map<?, ?>) METHODS.slots.invoke(resolved.get());
    }

    public static List<Slot> slots() {
        List<Slot> result = new ArrayList<>();
        if (METHODS == null) return result;
        try {
            Map<?, ?> types = (Map<?, ?>) METHODS.types.invoke(null, Minecraft.getInstance().level);
            for (var entry : inventory().entrySet()) {
                Object handler = entry.getValue();
                Object type = types.get(entry.getKey());
                if (type == null || !(boolean) METHODS.visible.invoke(handler)) continue;
                Object stacks = METHODS.stacks.invoke(handler);
                Object cosmetics = METHODS.cosmetics.invoke(handler);
                Object icon = METHODS.icon.invoke(type);
                int count = (int) METHODS.size.invoke(stacks);
                for (int i = 0; i < count; i++) {
                    result.add(new Slot((String) entry.getKey(), i, icon, stacks, cosmetics));
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return List.of();
        }
        return result;
    }

    private static ItemStack read(Object handler, int index) {
        try {
            Method reader = METHODS == null ? handler.getClass().getMethod("getStackInSlot", int.class) : METHODS.read;
            return (ItemStack) reader.invoke(handler, index);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return ItemStack.EMPTY;
        }
    }

    /** Only substitute a read from this client's own cosmetic handler during rendering. */
    public static ItemStack display(Object handler, int index) {
        ItemStack original = read(handler, index);
        if (METHODS == null || !CosmeticWardrobe.hasAccessories()) return original;
        var player = Minecraft.getInstance().player;
        if (player == null) return original;
        try {
            if (owner.get() != player || indexedTick != player.tickCount) {
                owner = new WeakReference<>(player);
                indexedTick = player.tickCount;
                LOCAL.clear();
                for (var entry : inventory().entrySet()) {
                    Object stacks = METHODS.stacks.invoke(entry.getValue());
                    LOCAL.put(METHODS.cosmetics.invoke(entry.getValue()),
                            new Binding((String) entry.getKey(), new WeakReference<>(stacks)));
                }
            }
            Binding local = LOCAL.get(handler);
            if (local == null) return original;
            Object stacks = local.stacks().get();
            if (stacks == null) return original;
            Slot slot = new Slot(local.type(), index, null, stacks, handler);
            int item = CosmeticWardrobe.find(player, slot.key());
            if (item < 0) return original;
            ItemStack stack = player.getInventory().getItem(item);
            return slot.accepts(stack) ? stack.copy() : original;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return original;
        }
    }
}
