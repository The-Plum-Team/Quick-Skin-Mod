package com.quickskin.mod.client.rendering;

import com.quickskin.mod.config.AccountSkinPreferences;
import com.quickskin.mod.config.AccountWardrobe.Choice;
import com.quickskin.mod.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

/** A server-backed wardrobe, with a visual-only draft on servers without wardrobe support. */
public final class CosmeticWardrobe {
    private static net.minecraft.client.User lastUser;
    private static String accountKey;
    private static String editing;
    private static Map<String, Choice> draft;

    private CosmeticWardrobe() {}

    public interface Transfer {
        boolean request(String key, int index, String expected);
    }

    private static Transfer transfer;
    private static Player owner;
    private static ItemStack[] pieces;
    private static int retry;

    public static void install(Transfer sender) {
        transfer = sender;
    }

    public static void tick() {
        var player = Minecraft.getInstance().player;
        if (owner != player) {
            owner = player;
            pieces = null;
            retry = 0;
            finish(false);
        }
        if (player != null && pieces == null && transfer != null && retry-- <= 0) {
            retry = 60;
            transfer.request("", -1, "");
        }
    }

    public static void receive(ItemStack[] items) {
        if (owner != null && owner == Minecraft.getInstance().player) pieces = items;
    }

    public static boolean physical() {
        return pieces != null && owner != null && owner == Minecraft.getInstance().player;
    }

    public static ItemStack stored(EquipmentSlot slot) {
        if (!physical()) return ItemStack.EMPTY;
        ItemStack own = pieces[slot.getIndex()];
        return own.isEmpty() ? CosmeticArmorPreview.cosmeticStack(owner, 1 << slot.getIndex()) : own;
    }

    private static String account() {
        var user = Minecraft.getInstance().getUser();
        if (user != lastUser) {
            lastUser = user;
            accountKey = user == null ? null : AccountSkinPreferences.key(user.getProfileId(), user.getName());
        }
        return accountKey;
    }

    private static Map<String, Choice> choices() {
        if (physical()) return Map.of();
        String key = account();
        return key != null && key.equals(editing) ? draft : ClientConfig.getInstance().accountWardrobe.get(key);
    }

    static boolean hasAccessories() {
        for (String key : choices().keySet()) if (key.startsWith("curios/")) return true;
        return false;
    }

    public static boolean selected(String key) {
        return choices().containsKey(key);
    }

    /** A physical transfer is immediate. Only a client-only substitution needs Confirm. */
    public static void choose(String key, int index) {
        var player = Minecraft.getInstance().player;
        String id = account();
        if (id == null || player == null || index >= 36) return;
        if (physical()) {
            ItemStack item = index < 0 ? ItemStack.EMPTY : player.getInventory().getItem(index);
            if (index < 0 || !item.isEmpty()) transfer.request(key, index, index < 0 ? "" : itemId(item));
            return;
        }
        if (!id.equals(editing)) {
            draft = new LinkedHashMap<>(choices());
            editing = id;
        }
        if (index < 0) {
            draft.remove(key);
        } else {
            ItemStack stack = player.getInventory().getItem(index);
            if (!stack.isEmpty()) draft.put(key, new Choice(index, itemId(stack)));
        }
    }

    public static void finish(boolean save) {
        if (save && editing != null && editing.equals(account())) {
            ClientConfig config = ClientConfig.getInstance();
            config.accountWardrobe.put(editing, draft);
            config.save();
        }
        draft = null;
        editing = null;
    }

    private static String itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static boolean fits(Player player, EquipmentSlot slot, ItemStack stack) {
        if (stack.isEmpty()) return false;
        //? if <1.21 {
        return net.minecraft.world.entity.LivingEntity.getEquipmentSlotForItem(stack) == slot;
        //?} else if <1.21.2 {
        return player.getEquipmentSlotForItem(stack) == slot;
        //?} else {
        // Newer head layers keep skulls and other non-armour models outside the armour state.
        return player.getEquipmentSlotForItem(stack) == slot
                && net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer.shouldRender(stack, slot);
        //?}
    }

    /** Prefer the selected copy, then follow that item type if the inventory was rearranged. */
    public static int find(Player player, String key) {
        Choice choice = choices().get(key);
        if (choice == null) return -1;
        for (int n = 0; n < 36; n++) {
            int index = (choice.index() + n) % 36;
            ItemStack stack = player.getInventory().getItem(index);
            if (!stack.isEmpty() && choice.item().equals(itemId(stack))) return index;
        }
        return -1;
    }

    public static ItemStack display(Object entity, EquipmentSlot slot, ItemStack worn) {
        if (slot != EquipmentSlot.HEAD && slot != EquipmentSlot.CHEST
                && slot != EquipmentSlot.LEGS && slot != EquipmentSlot.FEET) return worn;
        var player = Minecraft.getInstance().player;
        if (player == null || entity != player || PlayerModelRenderer.suppressesPreviewEquipment(entity, slot)) {
            return worn;
        }
        if (physical()) {
            ItemStack item = pieces[slot.getIndex()];
            return !item.isEmpty() && fits(player, slot, item) ? item.copy() : worn;
        }
        int index = find(player, slot.getName());
        if (index < 0) return worn;
        ItemStack item = player.getInventory().getItem(index);
        return fits(player, slot, item) ? item.copy() : worn;
    }
}
