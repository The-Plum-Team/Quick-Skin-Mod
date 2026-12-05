package com.quickskin.mod.client.hooks;

import com.quickskin.mod.platform.Hook;
import com.quickskin.mod.platform.HookResult;
//? if >=1.21 {
import net.minecraft.client.DeltaTracker;
//?}
import net.minecraft.client.Minecraft;
//? if <26.1 {
import net.minecraft.client.gui.GuiGraphics;
//?} else {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?}
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21.9 {
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
//?}
import net.minecraft.client.player.LocalPlayer;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The client-side points of the game Quick Skin listens to. Each listener interface has the
 * parameters the game hands out in that Minecraft version.
 */
public final class ClientHooks {
    public static final Hook<Consumer<Minecraft>> CLIENT_TICK_END = new Hook<>();
    /** The local player of a world that has just been joined. */
    public static final Hook<Consumer<LocalPlayer>> PLAYER_JOIN = new Hook<>();
    /** The local player of the world being left; null when there was none. */
    public static final Hook<Consumer<LocalPlayer>> PLAYER_QUIT = new Hook<>();
    /** The player before a respawn and the one after it. */
    public static final Hook<BiConsumer<LocalPlayer, LocalPlayer>> PLAYER_RESPAWN = new Hook<>();
    public static final Hook<HudRender> HUD_RENDER = new Hook<>();
    /**
     * A screen about to be shown; {@link HookResult#interruptFalse()} keeps it from showing. Null
     * where the loader also reports the current screen closing with none to follow (Fabric).
     */
    public static final Hook<Function<Screen, HookResult>> SET_SCREEN = new Hook<>();
    /** A screen built its widgets, at its first build and at every rebuild. */
    public static final Hook<Consumer<ScreenWidgets>> SCREEN_INIT_POST = new Hook<>();
    public static final Hook<ScreenRenderPre> SCREEN_RENDER_PRE = new Hook<>();
    public static final Hook<ScreenRenderPost> SCREEN_RENDER_POST = new Hook<>();
    public static final Hook<ScreenMouseScrolled> SCREEN_MOUSE_SCROLLED_PRE = new Hook<>();
    //? if <1.21.9 {
    public static final Hook<ScreenMouseReleased> SCREEN_MOUSE_RELEASED_PRE = new Hook<>();
    //?}
    /**
     * A key pressed over a screen, before the screen handles it. Over a screen the game hands no
     * key to its key mappings, so a key that must work there is read here.
     */
    public static final Hook<ScreenKeyPressed> SCREEN_KEY_PRESSED_PRE = new Hook<>();
    /** A key event the window received, whatever is on screen. */
    public static final Hook<RawKey> RAW_KEY_PRESSED = new Hook<>();
    public static final Hook<RawMouseClicked> RAW_MOUSE_CLICKED_PRE = new Hook<>();
    /** A scroll with no screen open. */
    public static final Hook<RawMouseScrolled> RAW_MOUSE_SCROLLED = new Hook<>();

    @FunctionalInterface
    public interface HudRender {
        //? if <1.21 {
        void renderHud(GuiGraphics graphics, float tickDelta);
        //?} else if <26.1 {
        void renderHud(GuiGraphics graphics, DeltaTracker tickDelta);
        //?} else {
        void renderHud(GuiGraphicsExtractor graphics, DeltaTracker tickDelta);
        //?}
    }

    /** Without the partial tick, whose type the loaders change between versions and no listener reads. */
    @FunctionalInterface
    public interface ScreenRenderPre {
        //? if <26.1 {
        HookResult render(Screen screen, GuiGraphics graphics, int mouseX, int mouseY);
        //?} else {
        HookResult render(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY);
        //?}
    }

    @FunctionalInterface
    public interface ScreenRenderPost {
        //? if <26.1 {
        void render(Screen screen, GuiGraphics graphics, int mouseX, int mouseY);
        //?} else {
        void render(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY);
        //?}
    }

    @FunctionalInterface
    public interface ScreenMouseScrolled {
        //? if <1.20.2 {
        HookResult mouseScrolled(Minecraft client, Screen screen, double mouseX, double mouseY, double amount);
        //?} else {
        HookResult mouseScrolled(Minecraft client, Screen screen, double mouseX, double mouseY,
                                 double amountX, double amountY);
        //?}
    }

    //? if <1.21.9 {
    @FunctionalInterface
    public interface ScreenMouseReleased {
        HookResult mouseReleased(Minecraft client, Screen screen, double mouseX, double mouseY, int button);
    }
    //?}

    @FunctionalInterface
    public interface ScreenKeyPressed {
        //? if <1.21.9 {
        HookResult keyPressed(Minecraft client, Screen screen, int keyCode, int scanCode, int modifiers);
        //?} else {
        HookResult keyPressed(Minecraft client, Screen screen, KeyEvent keyEvent);
        //?}
    }

    @FunctionalInterface
    public interface RawKey {
        //? if <1.21.9 {
        HookResult keyPressed(Minecraft client, int keyCode, int scanCode, int action, int modifiers);
        //?} else {
        HookResult keyPressed(Minecraft client, int action, KeyEvent keyEvent);
        //?}
    }

    @FunctionalInterface
    public interface RawMouseClicked {
        //? if <1.21.9 {
        HookResult mouseClicked(Minecraft client, int button, int action, int mods);
        //?} else {
        HookResult mouseClicked(Minecraft client, MouseButtonInfo buttonInfo, int action);
        //?}
    }

    @FunctionalInterface
    public interface RawMouseScrolled {
        //? if <1.20.2 {
        HookResult mouseScrolled(Minecraft client, double amount);
        //?} else {
        HookResult mouseScrolled(Minecraft client, double amountX, double amountY);
        //?}
    }

    private ClientHooks() {
    }

    public static void clientTickEnd(Minecraft client) {
        for (Consumer<Minecraft> listener : CLIENT_TICK_END.listeners()) {
            listener.accept(client);
        }
    }

    public static void playerJoin(LocalPlayer player) {
        for (Consumer<LocalPlayer> listener : PLAYER_JOIN.listeners()) {
            listener.accept(player);
        }
    }

    public static void playerQuit(LocalPlayer player) {
        for (Consumer<LocalPlayer> listener : PLAYER_QUIT.listeners()) {
            listener.accept(player);
        }
    }

    public static void playerRespawn(LocalPlayer oldPlayer, LocalPlayer newPlayer) {
        for (BiConsumer<LocalPlayer, LocalPlayer> listener : PLAYER_RESPAWN.listeners()) {
            listener.accept(oldPlayer, newPlayer);
        }
    }

    /** The first listener's answer that is not a pass, as every hook with a result is decided. */
    public static HookResult setScreen(Screen screen) {
        for (Function<Screen, HookResult> listener : SET_SCREEN.listeners()) {
            HookResult result = listener.apply(screen);
            if (result.interruptsFurtherEvaluation()) {
                return result;
            }
        }
        return HookResult.PASS;
    }

    public static void screenInitPost(ScreenWidgets widgets) {
        for (Consumer<ScreenWidgets> listener : SCREEN_INIT_POST.listeners()) {
            listener.accept(widgets);
        }
    }

    //? if <1.21 {
    public static void renderHud(GuiGraphics graphics, float tickDelta) {
    //?} else if <26.1 {
    public static void renderHud(GuiGraphics graphics, DeltaTracker tickDelta) {
    //?} else {
    public static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker tickDelta) {
    //?}
        for (HudRender listener : HUD_RENDER.listeners()) {
            listener.renderHud(graphics, tickDelta);
        }
    }

    //? if <26.1 {
    public static HookResult screenRenderPre(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
    //?} else {
    public static HookResult screenRenderPre(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    //?}
        for (ScreenRenderPre listener : SCREEN_RENDER_PRE.listeners()) {
            HookResult result = listener.render(screen, graphics, mouseX, mouseY);
            if (result.interruptsFurtherEvaluation()) {
                return result;
            }
        }
        return HookResult.PASS;
    }

    //? if <26.1 {
    public static void screenRenderPost(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
    //?} else {
    public static void screenRenderPost(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    //?}
        for (ScreenRenderPost listener : SCREEN_RENDER_POST.listeners()) {
            listener.render(screen, graphics, mouseX, mouseY);
        }
    }

    //? if <1.20.2 {
    public static HookResult screenMouseScrolledPre(Minecraft client, Screen screen, double mouseX, double mouseY, double amount) {
        for (ScreenMouseScrolled listener : SCREEN_MOUSE_SCROLLED_PRE.listeners()) {
            HookResult result = listener.mouseScrolled(client, screen, mouseX, mouseY, amount);
    //?} else {
    public static HookResult screenMouseScrolledPre(Minecraft client, Screen screen, double mouseX, double mouseY,
                                                    double amountX, double amountY) {
        for (ScreenMouseScrolled listener : SCREEN_MOUSE_SCROLLED_PRE.listeners()) {
            HookResult result = listener.mouseScrolled(client, screen, mouseX, mouseY, amountX, amountY);
    //?}
            if (result.interruptsFurtherEvaluation()) {
                return result;
            }
        }
        return HookResult.PASS;
    }

    //? if <1.21.9 {
    public static HookResult screenMouseReleasedPre(Minecraft client, Screen screen, double mouseX, double mouseY, int button) {
        for (ScreenMouseReleased listener : SCREEN_MOUSE_RELEASED_PRE.listeners()) {
            HookResult result = listener.mouseReleased(client, screen, mouseX, mouseY, button);
            if (result.interruptsFurtherEvaluation()) {
                return result;
            }
        }
        return HookResult.PASS;
    }
    //?}

    //? if <1.21.9 {
    public static HookResult screenKeyPressedPre(Minecraft client, Screen screen, int keyCode, int scanCode,
                                                 int modifiers) {
        for (ScreenKeyPressed listener : SCREEN_KEY_PRESSED_PRE.listeners()) {
            HookResult result = listener.keyPressed(client, screen, keyCode, scanCode, modifiers);
    //?} else {
    public static HookResult screenKeyPressedPre(Minecraft client, Screen screen, KeyEvent keyEvent) {
        for (ScreenKeyPressed listener : SCREEN_KEY_PRESSED_PRE.listeners()) {
            HookResult result = listener.keyPressed(client, screen, keyEvent);
    //?}
            if (result.interruptsFurtherEvaluation()) {
                return result;
            }
        }
        return HookResult.PASS;
    }

    //? if <1.21.9 {
    public static HookResult rawKeyPressed(Minecraft client, int keyCode, int scanCode, int action, int modifiers) {
        for (RawKey listener : RAW_KEY_PRESSED.listeners()) {
            HookResult result = listener.keyPressed(client, keyCode, scanCode, action, modifiers);
    //?} else {
    public static HookResult rawKeyPressed(Minecraft client, int action, KeyEvent keyEvent) {
        for (RawKey listener : RAW_KEY_PRESSED.listeners()) {
            HookResult result = listener.keyPressed(client, action, keyEvent);
    //?}
            if (result.interruptsFurtherEvaluation()) {
                return result;
            }
        }
        return HookResult.PASS;
    }

    //? if <1.21.9 {
    public static HookResult rawMouseClickedPre(Minecraft client, int button, int action, int mods) {
        for (RawMouseClicked listener : RAW_MOUSE_CLICKED_PRE.listeners()) {
            HookResult result = listener.mouseClicked(client, button, action, mods);
    //?} else {
    public static HookResult rawMouseClickedPre(Minecraft client, MouseButtonInfo buttonInfo, int action) {
        for (RawMouseClicked listener : RAW_MOUSE_CLICKED_PRE.listeners()) {
            HookResult result = listener.mouseClicked(client, buttonInfo, action);
    //?}
            if (result.interruptsFurtherEvaluation()) {
                return result;
            }
        }
        return HookResult.PASS;
    }

    //? if <1.20.2 {
    public static HookResult rawMouseScrolled(Minecraft client, double amount) {
        for (RawMouseScrolled listener : RAW_MOUSE_SCROLLED.listeners()) {
            HookResult result = listener.mouseScrolled(client, amount);
    //?} else {
    public static HookResult rawMouseScrolled(Minecraft client, double amountX, double amountY) {
        for (RawMouseScrolled listener : RAW_MOUSE_SCROLLED.listeners()) {
            HookResult result = listener.mouseScrolled(client, amountX, amountY);
    //?}
            if (result.interruptsFurtherEvaluation()) {
                return result;
            }
        }
        return HookResult.PASS;
    }
}
