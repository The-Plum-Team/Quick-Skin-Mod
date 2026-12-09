package com.quickskin.mod.platform;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;

//? if >=26.4 {
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;

import java.lang.reflect.Field;
//?}

/**
 * The mouse as the window sees it: the cursor in window pixels and whether the left button is
 * held. Minecraft 26.4 made these private in {@code MouseHandler}; there they are read by
 * reflection (Mojang's own field names, which 26.x no longer obfuscates), with the cursor falling
 * back to the GUI-scaled position and the button to "not held" should that fail.
 */
@Environment(EnvType.CLIENT)
public final class MouseState {
    //? if >=26.4 {
    private static final Field XPOS = field("xpos");
    private static final Field YPOS = field("ypos");
    private static final Field ACTIVE_BUTTON = field("activeButton");
    //?}

    private MouseState() {
    }

    /** The cursor's x in window pixels. */
    public static double xpos() {
        //? if <26.4 {
        return Minecraft.getInstance().mouseHandler.xpos();
        //?} else {
        Minecraft minecraft = Minecraft.getInstance();
        Double value = read(XPOS, minecraft);
        if (value != null) return value;
        Window window = minecraft.getWindow();
        return minecraft.mouseHandler.getScaledXPos(window) * window.getScreenWidth() / window.getGuiScaledWidth();
        //?}
    }

    /** The cursor's y in window pixels. */
    public static double ypos() {
        //? if <26.4 {
        return Minecraft.getInstance().mouseHandler.ypos();
        //?} else {
        Minecraft minecraft = Minecraft.getInstance();
        Double value = read(YPOS, minecraft);
        if (value != null) return value;
        Window window = minecraft.getWindow();
        return minecraft.mouseHandler.getScaledYPos(window) * window.getScreenHeight() / window.getGuiScaledHeight();
        //?}
    }

    /** Whether the left mouse button is held down. */
    public static boolean isLeftPressed() {
        //? if <26.4 {
        return Minecraft.getInstance().mouseHandler.isLeftPressed();
        //?} else {
        if (ACTIVE_BUTTON == null) return false;
        try {
            Object button = ACTIVE_BUTTON.get(Minecraft.getInstance().mouseHandler);
            return button instanceof net.minecraft.client.input.MouseButtonInfo info
                    && info.button() == InputConstants.MOUSE_BUTTON_LEFT;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
        //?}
    }

    //? if >=26.4 {
    private static Double read(Field field, Minecraft minecraft) {
        if (field == null) return null;
        try {
            return field.getDouble(minecraft.mouseHandler);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static Field field(String name) {
        try {
            Field field = net.minecraft.client.MouseHandler.class.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | RuntimeException e) {
            QuickSkinInfo.LOGGER.debug("MouseHandler.{} is not readable", name, e);
            return null;
        }
    }
    //?}
}
