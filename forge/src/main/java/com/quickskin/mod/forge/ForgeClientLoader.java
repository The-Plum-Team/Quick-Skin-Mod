package com.quickskin.mod.forge;

import com.quickskin.mod.client.hooks.ClientHooks;
import com.quickskin.mod.client.hooks.ClientLoader;
import com.quickskin.mod.client.hooks.ScreenWidgets;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

import java.util.ArrayList;
import java.util.List;

/**
 * Quick Skin's client on Forge: keys through {@link RegisterKeyMappingsEvent}, and
 * {@link ClientHooks} from Forge's own events, each at the event and priority that reached Quick
 * Skin before. A hook that can stop the game's handling stops it only for an
 * {@code interruptFalse}, as it always has on this loader (ADR 0020).
 */
final class ForgeClientLoader implements ClientLoader {
    private final List<KeyMapping> keys = new ArrayList<>();
    private boolean keysRegistered;
    private boolean bound;

    ForgeClientLoader(IEventBus modEventBus) {
        modEventBus.addListener(this::registerKeys);
    }

    private synchronized void registerKeys(RegisterKeyMappingsEvent event) {
        keysRegistered = true;
        for (KeyMapping key : keys) {
            event.register(key);
        }
    }

    @Override
    public synchronized void registerKeyMapping(KeyMapping key) {
        if (keysRegistered) {
            throw new IllegalStateException("A Quick Skin key was created after Forge registered the controls");
        }
        keys.add(key);
    }

    /** During client setup, when the game's resource manager still takes one, as it always has here. */
    @Override
    public void registerReloadListener(String namespace, String path, PreparableReloadListener listener) {
        ((ReloadableResourceManager) Minecraft.getInstance().getResourceManager()).registerReloadListener(listener);
    }

    @Override
    public synchronized void bindHooks() {
        if (bound) {
            return;
        }
        bound = true;
        IEventBus bus = MinecraftForge.EVENT_BUS;
        bus.addListener(EventPriority.HIGH, false, TickEvent.ClientTickEvent.class, event -> {
            if (event.phase == TickEvent.Phase.END) {
                ClientHooks.clientTickEnd(Minecraft.getInstance());
            }
        });
        bus.addListener(EventPriority.HIGH, false, RenderGuiEvent.Post.class,
                event -> ClientHooks.renderHud(event.getGuiGraphics(), event.getPartialTick()));
        bus.addListener(EventPriority.HIGH, false, ClientPlayerNetworkEvent.LoggingIn.class,
                event -> ClientHooks.playerJoin(event.getPlayer()));
        bus.addListener(EventPriority.HIGH, false, ClientPlayerNetworkEvent.LoggingOut.class,
                event -> ClientHooks.playerQuit(event.getPlayer()));
        bus.addListener(EventPriority.HIGH, false, ClientPlayerNetworkEvent.Clone.class,
                event -> ClientHooks.playerRespawn(event.getOldPlayer(), event.getNewPlayer()));
        bus.addListener(EventPriority.HIGH, false, ScreenEvent.Opening.class, event -> {
            if (ClientHooks.setScreen(event.getScreen()).isFalse()) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGH, false, ScreenEvent.Init.Post.class,
                event -> ClientHooks.screenInitPost(widgets(event)));
        bus.addListener(EventPriority.HIGH, false, ScreenEvent.Render.Pre.class, event -> {
            if (ClientHooks.screenRenderPre(event.getScreen(), event.getGuiGraphics(), event.getMouseX(),
                    event.getMouseY()).isFalse()) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGH, false, ScreenEvent.Render.Post.class,
                event -> ClientHooks.screenRenderPost(event.getScreen(), event.getGuiGraphics(), event.getMouseX(),
                        event.getMouseY()));
        bus.addListener(EventPriority.HIGH, false, ScreenEvent.MouseScrolled.Pre.class, event -> {
            if (ClientHooks.screenMouseScrolledPre(Minecraft.getInstance(), event.getScreen(), event.getMouseX(),
                    event.getMouseY(), event.getScrollDelta()).isFalse()) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGH, false, ScreenEvent.MouseButtonReleased.Pre.class, event -> {
            if (ClientHooks.screenMouseReleasedPre(Minecraft.getInstance(), event.getScreen(), event.getMouseX(),
                    event.getMouseY(), event.getButton()).isFalse()) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGH, false, ScreenEvent.KeyPressed.Pre.class, event -> {
            if (ClientHooks.screenKeyPressedPre(Minecraft.getInstance(), event.getScreen(), event.getKeyCode(),
                    event.getScanCode(), event.getModifiers()).isFalse()) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGH, false, InputEvent.MouseScrollingEvent.class, event -> {
            if (ClientHooks.rawMouseScrolled(Minecraft.getInstance(), event.getScrollDelta()).isFalse()) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGH, false, InputEvent.MouseButton.Pre.class, event -> {
            if (ClientHooks.rawMouseClickedPre(Minecraft.getInstance(), event.getButton(), event.getAction(),
                    event.getModifiers()).isFalse()) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGH, false, InputEvent.Key.class,
                event -> ClientHooks.rawKeyPressed(Minecraft.getInstance(), event.getKey(), event.getScanCode(),
                        event.getAction(), event.getModifiers()));
    }

    private static ScreenWidgets widgets(ScreenEvent.Init.Post event) {
        return new ScreenWidgets() {
            @Override
            public Screen getScreen() {
                return event.getScreen();
            }

            @Override
            public <T extends AbstractWidget & Renderable & NarratableEntry> T addRenderableWidget(T widget) {
                event.addListener(widget);
                return widget;
            }
        };
    }
}
