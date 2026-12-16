package com.quickskin.mod.client.gui.panel;

import com.mojang.blaze3d.platform.InputConstants;
import com.quickskin.mod.client.gui.GuiCompat;
import com.quickskin.mod.client.gui.widget.IconButton;
import com.quickskin.mod.client.rendering.CosmeticWardrobe;
import com.quickskin.mod.client.rendering.WardrobeCurios;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
//? if <26.1 {
import net.minecraft.client.gui.GuiGraphics;
//?} else {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?}
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** A single slot picker, with a second column only after a slot is chosen. */
public final class WardrobePanel {
    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final int GOLD = 0xffffda80;
    private static final int WHITE = 0xfffcfcfc;
    private final IconButton anchor;
    private final List<Integer> candidates = new ArrayList<>();
    private List<WardrobeCurios.Slot> extra = List.of();
    private WardrobeLayout layout;
    private int selected = -1;
    private int page;
    private int offset;
    private boolean open;
    private int lastTick = -1;

    public WardrobePanel(IconButton anchor) {
        this.anchor = anchor;
    }

    public void close() {
        if (open) toggle();
    }

    void toggle() {
        open = !open;
        anchor.setSelected(open);
        anchor.setTooltip(open ? null : net.minecraft.client.gui.components.Tooltip.create(anchor.getMessage()));
        selected = -1;
        page = offset = 0;
        layout = null;
        lastTick = -1;
    }

    private String key(int slot) {
        return slot < 4 ? ARMOR[slot].getName() : extra.get(slot - 4).key();
    }

    private Component name(int slot) {
        if (slot < 4) return Component.translatable("quickskin.wardrobe." + key(slot));
        var accessory = extra.get(slot - 4);
        var label = Component.translatableWithFallback("curios.identifier." + accessory.type(), accessory.type());
        if (accessory.index() > 0) label.append(" " + (accessory.index() + 1));
        return label;
    }

    private boolean accepts(Player player, ItemStack item) {
        return selected < 4 ? CosmeticWardrobe.fits(player, ARMOR[selected], item)
                : extra.get(selected - 4).accepts(item);
    }

    private ItemStack visible(Player player, int slot) {
        if (CosmeticWardrobe.physical()) {
            return slot >= 4 ? extra.get(slot - 4).stored() : CosmeticWardrobe.stored(ARMOR[slot]);
        }
        if (slot >= 4) return extra.get(slot - 4).visible();
        EquipmentSlot part = ARMOR[slot];
        return CosmeticWardrobe.display(player, part, player.getItemBySlot(part));
    }

    private void refresh(Player player) {
        var current = WardrobeCurios.slots();
        if (selected >= 4 && (selected - 4 >= current.size()
                || !current.get(selected - 4).key().equals(key(selected)))) selected = -1;
        extra = current;
        page = Math.min(page, (3 + extra.size()) / 20);
        candidates.clear();
        if (selected >= 0) {
            for (int i = 0; i < 36; i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (!stack.isEmpty() && accepts(player, stack)) candidates.add(i);
            }
        }
        scrollBy(0);
    }

    private void scrollBy(int amount) {
        offset = Math.max(0, Math.min(candidates.size() - 5, offset + amount));
    }

    private void turn(int delta) {
        int target = page + delta;
        if (target < 0 || target >= layout.pages()) return;
        page = target;
        lastTick = -1;
        selected = -1;
        offset = 0;
    }

    public boolean scroll(double x, double y, double delta) {
        if (!open || layout == null || delta == 0) return false;
        int direction = delta > 0 ? -1 : 1;
        if (layout.list(x, y)) scrollBy(direction);
        else if (layout.slots(x, y)) turn(direction);
        else return false;
        return true;
    }

    public boolean click(double x, double y, int button) {
        var player = Minecraft.getInstance().player;
        if (!open || layout == null || player == null) return false;
        if (layout.list(x, y)) {
            if (button != InputConstants.MOUSE_BUTTON_LEFT || selected < 0) return true;
            if (y < layout.top() + 13) scrollBy(-1);
            else if (y >= layout.top() + 123) scrollBy(1);
            else {
                int row = offset + (int) (y - layout.top() - 13) / 22;
                if (row < candidates.size()) {
                    int item = candidates.get(row);
                    if (accepts(player, player.getInventory().getItem(item))) {
                        String key = key(selected);
                        CosmeticWardrobe.choose(key, CosmeticWardrobe.find(player, key) == item ? -1 : item);
                    }
                }
            }
            return true;
        }
        if (!layout.slots(x, y)) {
            if (!anchor.isMouseOver(x, y)) close();
            return false;
        }
        int hit = layout.hit(x, y);
        if (hit >= 0) {
            if (button == InputConstants.MOUSE_BUTTON_RIGHT) CosmeticWardrobe.choose(key(hit), -1);
            if (button == InputConstants.MOUSE_BUTTON_LEFT) {
                selected = hit == selected ? -1 : hit;
                offset = 0;
                refresh(player);
                if (selected >= 0) scrollBy(candidates.indexOf(CosmeticWardrobe.find(player, key(selected))) - 2);
            }
        } else if (button == InputConstants.MOUSE_BUTTON_LEFT && layout.pages() > 1 && y >= layout.footerTop()) {
            if (Math.abs(x - layout.nextX()) <= 7) turn(1);
            else if (Math.abs(x - layout.previousX()) <= 7) turn(-1);
        }
        return true;
    }

    //? if <26.1 {
    public void draw(GuiGraphics g, Font font, int width, int height, int mx, int my) {
    //?} else {
    public void draw(GuiGraphicsExtractor g, Font font, int width, int height, int mx, int my) {
    //?}
        var player = Minecraft.getInstance().player;
        if (!open || player == null) return;
        // Modded validators can inspect the whole inventory. Run once per tick, never per frame.
        if (lastTick != player.tickCount) {
            refresh(player);
            lastTick = player.tickCount;
        }
        layout = WardrobeLayout.at(anchor.getX() + anchor.getWidth(), anchor.getY() + 12,
                width, height, 4 + extra.size(), page, selected >= 0);
        var l = layout;
        int hover = l.hit(mx, my);
        List<Component> tooltip = new ArrayList<>();
        frame(g, l.grid(), l.y(), l.width(), l.height());
        for (int i = 0; i < l.columns() * l.rows(); i++) {
            int id = l.first() + i;
            int x = l.x(i);
            int y = l.center(i);
            if (id >= l.count()) continue;
            boolean chosen = CosmeticWardrobe.physical() ? !visible(player, id).isEmpty()
                    : CosmeticWardrobe.selected(key(id));
            g.fill(x - 11, y - 11, x + 11, y + 11, selected == id ? GOLD : hover == id ? WHITE : 0xff16161a);
            g.fill(x - 10, y - 10, x + 10, y + 10, selected == id ? 0xff645639 : 0xff393a40);
            ItemStack worn = visible(player, id);
            if (worn.isEmpty()) symbol(g, id, x, y);
            else GuiCompat.item(g, worn, x, y, 1, 1);
            if (chosen) g.fill(x + 6, y + 6, x + 9, y + 9, GOLD);
            if (hover == id) {
                tooltip.add(name(id));
                if (!worn.isEmpty()) tooltip.add(worn.getHoverName());
                if (chosen) tooltip.add(Component.translatable("quickskin.wardrobe.reset"));
            }
        }
        if (!extra.isEmpty()) {
            int y = l.footerTextY(font.lineHeight);
            String title = selected < 0 ? "" : name(selected).getString();
            label(g, font, font.plainSubstrByWidth(title, l.titleWidth()), l.titleX(), y, GOLD);
            if (l.pages() > 1) {
                label(g, font, "<", l.previousX(), y, page > 0 ? WHITE : 0xff888888);
                label(g, font, (page + 1) + "/" + l.pages(), (l.previousX() + l.nextX()) / 2, y, WHITE);
                label(g, font, ">", l.nextX(), y, page + 1 < l.pages() ? WHITE : 0xff888888);
            }
        }
        if (selected >= 0) {
            frame(g, l.left(), l.top(), 26, 136);
            int x = l.left() + 13;
            for (int i = 0; i < 4; i++) {
                int up = l.top() + 5 + i;
                int down = l.top() + 130 - i;
                g.fill(x - i, up, x + i + 1, up + 1, offset > 0 ? WHITE : 0xff85858a);
                g.fill(x - i, down, x + i + 1, down + 1, offset + 5 < candidates.size() ? WHITE : 0xff85858a);
            }
            int current = CosmeticWardrobe.find(player, key(selected));
            for (int i = 0; i < 5 && i + offset < candidates.size(); i++) {
                int index = candidates.get(offset + i);
                int y = l.itemY(i);
                ItemStack stack = player.getInventory().getItem(index);
                boolean over = l.list(mx, my) && my >= y - 11 && my < y + 11;
                if (current == index || over) {
                    g.fill(x - 11, y - 11, x + 11, y + 11, current == index ? GOLD : WHITE);
                    g.fill(x - 10, y - 10, x + 10, y + 10, 0xff505055);
                }
                GuiCompat.item(g, stack, x, y, 1, 1);
                if (over) tooltip.add(stack.getHoverName());
            }
            if (candidates.isEmpty()) {
                symbol(g, selected, x, l.top() + 68);
                if (l.list(mx, my)) tooltip.add(Component.translatable("quickskin.wardrobe.empty"));
            }
        }
        if (!tooltip.isEmpty()) GuiCompat.tooltip(g, font, tooltip, mx, my);
    }

    //? if <26.1 {
    private static void frame(GuiGraphics g, int x, int y, int w, int h) {
    //?} else {
    private static void frame(GuiGraphicsExtractor g, int x, int y, int w, int h) {
    //?}
        g.fill(x, y, x + w, y + h, 0xff121215);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xff707176);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xff292a30);
    }

    //? if <26.1 {
    private static void label(GuiGraphics g, Font font, String text, int x, int y, int color) {
        g.drawString(font, text, x - font.width(text) / 2, y, color);
    //?} else {
    private static void label(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color) {
        g.text(font, text, x - font.width(text) / 2, y, color);
    //?}
    }

    //? if <26.1 {
    private void symbol(GuiGraphics g, int slot, int x, int y) {
    //?} else {
    private void symbol(GuiGraphicsExtractor g, int slot, int x, int y) {
    //?}
        Object sprite = switch (slot) {
            case 0 -> InventoryMenu.EMPTY_ARMOR_SLOT_HELMET;
            case 1 -> InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE;
            case 2 -> InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS;
            case 3 -> InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS;
            default -> extra.get(slot - 4).icon();
        };
        //? if <1.21.11 {
        if (!(sprite instanceof net.minecraft.resources.ResourceLocation id)) return;
        //?} else {
        if (!(sprite instanceof net.minecraft.resources.Identifier id)) return;
        //?}
        //? if <1.21.4 {
        var texture = Minecraft.getInstance().getTextureAtlas(
                net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS).apply(id);
        //? if <1.21.2 {
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1.75f, 1.75f, 1.75f, 1f);
        try {
            g.blit(x - 8, y - 8, 0, 16, 16, texture);
        } finally {
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        }
        //?} else {
        g.blitSprite(net.minecraft.client.renderer.RenderType::guiTextured, texture, x - 8, y - 8, 16, 16);
        //?}
        //?} else if <1.21.6 {
        g.blitSprite(net.minecraft.client.renderer.RenderType::guiTextured, id, x - 8, y - 8, 16, 16);
        //?} else if <26.4 {
        g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, id, x - 8, y - 8, 16, 16);
        //?} else {
        g.blitSprite(net.minecraft.client.gui.GuiPipeline.TEXTURED, id, x - 8, y - 8, 16, 16);
        //?}
    }
}
