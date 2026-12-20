package com.quickskin.mod.client.rendering;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
    private static final boolean ELYTRA_SLOT = WardrobeCurios.class.getClassLoader().getResource(
            "com/illusivesoulworks/elytraslot/client/ElytraSlotLayer.class") != null;

    // Rendering reads every slot of every nearby player. Index only our own handlers once per tick.
    private static WeakReference<LivingEntity> owner = new WeakReference<>(null);
    private static int indexedTick = -1;
    private static final Map<Object, Binding> LOCAL = new WeakHashMap<>();

    private record Binding(String type, WeakReference<Object> stacks) {}

    private WardrobeCurios() {}

    private record Methods(Method inventory, Method slots, Method types, Method icon, Method visible,
                           Method stacks, Method cosmetics, Method hasCosmetic, Method size, Method read, Method valid,
                           Method renderer, Method renders) {}

    private static Methods resolve() {
        try {
            Class<?> api = Class.forName(API + "CuriosApi");
            Class<?> inv = Class.forName(API + "type.capability.ICuriosItemHandler");
            Class<?> handler = Class.forName(API + "type.inventory.ICurioStacksHandler");
            Class<?> items = Class.forName(API + "type.inventory.IDynamicStackHandler");
            Class<?> type = Class.forName(API + "type.ISlotType");
            Class<?> registry = Class.forName(API + "client.CuriosRendererRegistry");
            return new Methods(api.getMethod("getCuriosInventory", LivingEntity.class), inv.getMethod("getCurios"),
                    api.getMethod("getPlayerSlots", Level.class), type.getMethod("getIcon"),
                    handler.getMethod("isVisible"), handler.getMethod("getStacks"),
                    handler.getMethod("getCosmeticStacks"), handler.getMethod("hasCosmetic"), items.getMethod("getSlots"),
                    items.getMethod("getStackInSlot", int.class), items.getMethod("isItemValid", int.class, ItemStack.class),
                    registry.getMethod("getRenderer", net.minecraft.world.item.Item.class), handler.getMethod("getRenders"));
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
                if (stack.isEmpty() || !(boolean) METHODS.valid.invoke(stacks, index, stack)) return false;
                if (ELYTRA_SLOT && stack.is(Items.ELYTRA)) return true;
                return ((Optional<?>) METHODS.renderer.invoke(null, stack.getItem())).isPresent();
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                return false;
            }
        }

        public ItemStack stored() {
            return read(cosmetics, index);
        }

        public ItemStack visible() {
            ItemStack item = display(cosmetics, index);
            return item.isEmpty() ? read(stacks, index) : item;
        }
    }

    private static Map<?, ?> inventory(LivingEntity player) throws ReflectiveOperationException {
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
            for (var entry : inventory(Minecraft.getInstance().player).entrySet()) {
                Object handler = entry.getValue();
                Object type = types.get(entry.getKey());
                if (type == null || !(boolean) METHODS.visible.invoke(handler)) continue;
                if (CosmeticWardrobe.physical() && !(boolean) METHODS.hasCosmetic.invoke(handler)) continue;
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

    // Elytra Slot normally scans equipment only. Curios synchronizes the cosmetic
    // stack separately, including for other players. Cache hits and misses per
    // wearer for one tick, without retaining handlers or their owning entity.
    private record WingSlot(int tick, WeakReference<Object> stacks, int index, WeakReference<ItemStack> item) {}
    private static final Map<LivingEntity, WingSlot> WINGS = new WeakHashMap<>();

    private static WingSlot findWings(LivingEntity entity) {
        try {
            for (var slot : inventory(entity).values()) {
                if (!(boolean) METHODS.hasCosmetic.invoke(slot) || !(boolean) METHODS.visible.invoke(slot)) continue;
                var renders = (List<?>) METHODS.renders.invoke(slot);
                Object cosmetics = METHODS.cosmetics.invoke(slot);
                int count = Math.min(renders.size(), (int) METHODS.size.invoke(cosmetics));
                for (int i = 0; i < count; i++) {
                    if (!Boolean.TRUE.equals(renders.get(i))) continue;
                    ItemStack stack = read(cosmetics, i);
                    if (stack.is(Items.ELYTRA)) {
                        return new WingSlot(entity.tickCount, new WeakReference<>(METHODS.stacks.invoke(slot)),
                                i, new WeakReference<>(stack));
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // Let Elytra Slot read equipment normally on incompatible Curios releases.
        }
        return new WingSlot(entity.tickCount, null, -1, null);
    }

    private static ItemStack storedWings(LivingEntity entity, Object handler, int index) {
        if (METHODS == null || !(entity instanceof Player)) return ItemStack.EMPTY;
        WingSlot slot = WINGS.get(entity);
        if (slot == null || slot.tick() != entity.tickCount) {
            slot = findWings(entity);
            WINGS.put(entity, slot);
        }
        if (slot.index() < 0 || handler != null && (slot.stacks().get() != handler || slot.index() != index)) {
            return ItemStack.EMPTY;
        }
        ItemStack item = slot.item().get();
        return item != null && item.is(Items.ELYTRA) ? item.copy() : ItemStack.EMPTY;
    }

    //? if <1.21.2 {
    /** Supplies a cosmetic pair of wings to Elytra Slot's client-only render callback. */
    public static ItemStack wings(LivingEntity entity) {
        if (CosmeticWardrobe.physical()) return storedWings(entity, null, -1);
        var player = Minecraft.getInstance().player;
        if (player == null || player != entity || !CosmeticWardrobe.hasAccessories()) return ItemStack.EMPTY;
        for (Slot slot : slots()) {
            int index = CosmeticWardrobe.find(player, slot.key());
            if (index < 0) continue;
            ItemStack stack = player.getInventory().getItem(index);
            if (stack.is(Items.ELYTRA) && slot.accepts(stack)) return stack.copy();
        }
        return ItemStack.EMPTY;
    }
    //?} else {
    /** Only replace the render read of the corresponding equipment slot. */
    public static ItemStack displayWings(LivingEntity entity, Object handler, int index) {
        if (!CosmeticWardrobe.physical()) return display(handler, index);
        ItemStack wings = storedWings(entity, handler, index);
        return wings.isEmpty() ? read(handler, index) : wings;
    }
    //?}

    /** Only substitute reads of local handlers made by a render layer. */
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
                for (var entry : inventory(player).entrySet()) {
                    Object stacks = METHODS.stacks.invoke(entry.getValue());
                    Binding binding = new Binding((String) entry.getKey(), new WeakReference<>(stacks));
                    LOCAL.put(METHODS.cosmetics.invoke(entry.getValue()), binding);
                    if (ELYTRA_SLOT) LOCAL.put(stacks, binding);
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
