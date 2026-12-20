package com.quickskin.mod.client.gui.fan;

import com.mojang.blaze3d.platform.InputConstants;
import com.quickskin.mod.client.gui.GuiCompat;
import com.quickskin.mod.client.input.KeybindRegistry;
import com.quickskin.mod.client.input.KeyPress;
import com.quickskin.mod.client.hooks.ClientHooks;
import com.quickskin.mod.client.input.ScreenKeys;
import com.quickskin.mod.platform.HookResult;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;

/**
 * Registers the favourites fan: its key, the mouse buttons, wheel and Esc it takes while open, and
 * its HUD layer. Clicks and the wheel go to the fan instead of the game only while it is open in
 * the world, so the click that picks a skin never attacks and the wheel never changes the slot.
 */
@Environment(EnvType.CLIENT)
public final class FavouritesFanIntegration {
    private static boolean initialized;
    private static KeyMapping key;
    private static final KeyPress PRESS = new KeyPress();
    private static long pressedAt;
    private static final long HOLD_NANOS = 350_000_000L;

    private FavouritesFanIntegration() {
    }

    public static synchronized void init() {
        if (initialized) return;
        initialized = true;
        KeybindRegistry.registerKeys();
        key = KeybindRegistry.FAVOURITES_FAN;

        ClientHooks.CLIENT_TICK_END.register(client -> {
            if (PRESS.poll(key)) {
                FavouritesFan.toggle(client);
                pressedAt = FavouritesFan.capturesMouse() && key.isDown() ? System.nanoTime() : 0L;
            }
            FavouritesFan.tick(client);
            if (!FavouritesFan.capturesMouse() || !client.isWindowActive()) {
                pressedAt = 0L;
            } else if (pressedAt != 0L && !key.isDown()) {
                // A tap leaves the fan open. A deliberate hold picks on release, using exactly
                // the same hover, empty space and server cooldown handling as a primary click.
                if (System.nanoTime() - pressedAt >= HOLD_NANOS) FavouritesFan.click(client);
                pressedAt = 0L;
            }
        });

        //? if <1.21.9 {
        ClientHooks.RAW_MOUSE_CLICKED_PRE.register((client, button, action, mods) -> onButton(client, button, action));
        //?} else {
        ClientHooks.RAW_MOUSE_CLICKED_PRE.register((client, info, action) -> onButton(client, info.button(), action));
        //?}

        //? if <1.20.2 {
        ClientHooks.RAW_MOUSE_SCROLLED.register((client, amount) -> onScroll(amount));
        //?} else {
        ClientHooks.RAW_MOUSE_SCROLLED.register((client, amountX, amountY) -> onScroll(amountY));
        //?}

        //? if <1.21.9 {
        ClientHooks.RAW_KEY_PRESSED.register((client, keyCode, scanCode, action, modifiers) -> onKey(keyCode, action));
        //?} else {
        ClientHooks.RAW_KEY_PRESSED.register((client, action, keyEvent) -> onKey(GuiCompat.keyCode(keyEvent), action));
        //?}

        // The fan is a layer over the world, never over a screen: from the pause menu its key goes
        // back to the game and opens it there. The game hands no key to its key mappings while a
        // screen is open, so the pause menu's key is read here, before the menu sees it
        //? if <1.21.9 {
        ClientHooks.SCREEN_KEY_PRESSED_PRE.register((client, screen, keyCode, scanCode, modifiers) ->
                onScreenKey(client, screen, key.matches(keyCode, scanCode)));
        //?} else {
        ClientHooks.SCREEN_KEY_PRESSED_PRE.register((client, screen, keyEvent) ->
                onScreenKey(client, screen, key.matches(keyEvent)));
        //?}

        // Esc reaches the fan here only on some loaders (Forge reports keys after the game handled
        // them); elsewhere PauseGameMixin keeps the game from pausing. Should that hook not apply,
        // the pause menu Esc opens is what closes the fan
        ClientHooks.SET_SCREEN.register(screen -> {
            if (screen instanceof PauseScreen && FavouritesFan.capturesMouse() && GuiCompat.currentScreen() == null) {
                FavouritesFan.close();
                return HookResult.interruptFalse();
            }
            return HookResult.pass();
        });

        ClientHooks.HUD_RENDER.register((graphics, tickDelta) -> FanRenderer.render(graphics));
    }

    private static HookResult onButton(Minecraft client, int button, int action) {
        if (!FavouritesFan.capturesMouse() || GuiCompat.currentScreen() != null) {
            return HookResult.pass();
        }
        if (action == InputConstants.PRESS) {
            if (button == InputConstants.MOUSE_BUTTON_LEFT) {
                FavouritesFan.click(client);
            } else if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
                FavouritesFan.close();
            }
        }
        return HookResult.interruptTrue();
    }

    private static HookResult onScroll(double amount) {
        if (!FavouritesFan.capturesMouse() || GuiCompat.currentScreen() != null) {
            return HookResult.pass();
        }
        FavouritesFan.scroll(amount);
        return HookResult.interruptTrue();
    }

    private static HookResult onKey(int keyCode, int action) {
        if (FavouritesFan.capturesMouse() && GuiCompat.currentScreen() == null
                && keyCode == InputConstants.KEY_ESCAPE && action == InputConstants.PRESS) {
            FavouritesFan.close();
            return HookResult.interruptTrue();
        }
        return HookResult.pass();
    }

    private static HookResult onScreenKey(Minecraft client, Screen screen, boolean fanKey) {
        if (!fanKey || key.isUnbound() || client.player == null || !ScreenKeys.opensFavouritesOver(screen)) {
            return HookResult.pass();
        }
        GuiCompat.openScreen(null);
        FavouritesFan.toggle(client);
        return HookResult.interruptTrue();
    }

    /** Puts the fan away with the session, as leaving a world does. */
    public static void resetSessionState() {
        PRESS.reset();
        pressedAt = 0L;
        FavouritesFan.reset();
        FanRenderer.reset();
    }
}
