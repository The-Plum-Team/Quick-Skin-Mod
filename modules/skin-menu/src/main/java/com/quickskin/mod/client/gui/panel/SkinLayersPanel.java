package com.quickskin.mod.client.gui.panel;

import com.mojang.blaze3d.platform.InputConstants;
import com.quickskin.mod.client.gui.GuiCompat;
import com.quickskin.mod.client.gui.util.UiText;
import com.quickskin.mod.client.gui.widget.IconButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
//? if <26.1 {
import net.minecraft.client.gui.GuiGraphics;
//?} else {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?}
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerModelPart;

import java.util.List;

/** Six independent switches backed by Minecraft's own skin customization settings. */
public final class SkinLayersPanel {
    private static final List<PlayerModelPart> PARTS = List.of(
            PlayerModelPart.HAT, PlayerModelPart.JACKET,
            PlayerModelPart.LEFT_SLEEVE, PlayerModelPart.RIGHT_SLEEVE,
            PlayerModelPart.LEFT_PANTS_LEG, PlayerModelPart.RIGHT_PANTS_LEG);
    private static List<PlayerModelPart> previous = PARTS;

    /** Hide the visible layers, then restore that combination without changing the cape. */
    public static void toggleAll() {
        if (GuiCompat.currentScreen() != null) return;
        var options = Minecraft.getInstance().options;
        var visible = PARTS.stream().filter(options::isModelPartEnabled).toList();
        if (!visible.isEmpty()) previous = visible;
        for (var part : previous) setPart(part, visible.isEmpty());
        options.save();
    }

    private static void setPart(PlayerModelPart part, boolean enabled) {
        var options = Minecraft.getInstance().options;
        //? if <1.21.2 {
        options.toggleModelPart(part, enabled);
        //?} else {
        options.setModelPart(part, enabled);
        //?}
    }

    private static final int ROW = 18;
    private static final int HEIGHT = ROW * PARTS.size();
    private static final int LABEL_PADDING = 35;
    private static final int GAP = 5;
    private final ActionButtonsPanel.Layout layout;
    private final IconButton anchor;
    private int left, top, width;
    private boolean open;

    SkinLayersPanel(ActionButtonsPanel.Layout layout, Runnable beforeOpen) {
        this.layout = layout;
        anchor = new IconButton(layout.middleRightX(), layout.thirdY(), ActionButtonsPanel.ICON_BUTTON_SIZE,
                "skin_layers", Component.translatable("quickskin.button.outer_layers"), button -> {
                    if (!open) beforeOpen.run();
                    setOpen(!open);
                });
        setOpen(false);
    }

    IconButton button() { return anchor; }

    private void setOpen(boolean value) {
        open = value;
        anchor.setSelected(value);
        anchor.setTooltip(value ? null : Tooltip.create(anchor.getMessage()));
    }

    public boolean close() {
        if (!open) return false;
        setOpen(false);
        return true;
    }

    private int rowAt(double x, double y) {
        if (x < left || x >= left + width || y < top || y >= top + HEIGHT) return -1;
        return (int) (y - top) / ROW;
    }

    public boolean click(double x, double y, int button) {
        if (!open || anchor.isMouseOver(x, y)) return false;
        int row = rowAt(x, y);
        if (row < 0) {
            close();
            return false;
        }
        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
            var options = Minecraft.getInstance().options;
            PlayerModelPart part = PARTS.get(row);
            boolean enabled = !options.isModelPartEnabled(part);
            setPart(part, enabled);
            options.save();
        }
        return true;
    }

    //? if <26.1 {
    public void draw(GuiGraphics g, Font font, int screenWidth, int screenHeight, int mx, int my) {
    //?} else {
    public void draw(GuiGraphicsExtractor g, Font font, int screenWidth, int screenHeight, int mx, int my) {
    //?}
        if (!open) return;
        int start = anchor.getX() + anchor.getWidth() + GAP;
        int desired = 122;
        for (PlayerModelPart part : PARTS) desired = Math.max(desired, font.width(part.getName()) + LABEL_PADDING);
        width = Math.min(desired, Math.max(75, screenWidth - start - 4));
        left = layout.popupX(width, screenWidth, GAP);
        top = Math.max(4, Math.min(screenHeight - HEIGHT - 4, anchor.getY() + anchor.getHeight() / 2 - HEIGHT / 2));
        int hover = rowAt(mx, my);
        var options = Minecraft.getInstance().options;
        for (int i = 0; i < PARTS.size(); i++) {
            PlayerModelPart part = PARTS.get(i);
            boolean enabled = options.isModelPartEnabled(part);
            int y = top + i * ROW;
            g.fill(left, y, left + width, y + ROW, i == hover ? 0xffffffff : 0xff121215);
            g.fill(left + 1, y + 1, left + width - 1, y + ROW - 1, i == hover ? 0xff54545a : 0xff353539);
            int x = left + width - 23;
            g.fill(x, y + 4, x + 18, y + 14, 0xff16161a);
            g.fill(x + 1, y + 5, x + 17, y + 13, enabled ? 0xff568942 : 0xff59595d);
            int knob = x + (enabled ? 10 : 1);
            g.fill(knob, y + 5, knob + 7, y + 13, 0xffc7c7c7);
            g.fill(knob, y + 5, knob + 7, y + 11, 0xfffcfcfc);
            String name = part.getName().getString();
            String label = font.plainSubstrByWidth(name, width - LABEL_PADDING);
            UiText.draw(g, font, label, left + 6, y + 5, enabled ? 0xffffffff : 0xffaaaaaa);
        }
        if (hover >= 0 && font.width(PARTS.get(hover).getName()) > width - LABEL_PADDING) {
            GuiCompat.tooltip(g, font, PARTS.get(hover).getName(), mx, my);
        }
    }
}
