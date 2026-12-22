package com.quickskin.mod.neoforge;

import com.quickskin.mod.client.hooks.ClientHooks;
import com.quickskin.mod.client.hooks.ClientLoader;
import com.quickskin.mod.client.hooks.ScreenWidgets;
import com.quickskin.mod.platform.HookResult;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.packs.resources.PreparableReloadListener;
//? if <1.21.4 {
import net.minecraft.server.packs.resources.ReloadableResourceManager;
//?} else {
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
//?}
//? if >=1.21.4 && <1.21.9 {
import net.minecraft.server.packs.resources.ResourceManager;
//?}
//? if >=1.21.4 && <1.21.11 {
import net.minecraft.resources.ResourceLocation;
//?} else if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?}
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
//? if <26.4 {
import net.neoforged.neoforge.client.event.RenderGuiEvent;
//?} else {
import net.neoforged.neoforge.client.event.RenderHudEvent;
//?}
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.List;
//? if >=1.21.4 {
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
//?}

/**
 * Quick Skin's client on NeoForge: keys through {@link RegisterKeyMappingsEvent}, and
 * {@link ClientHooks} from NeoForge's own events, each at the event and priority that reached
 * Quick Skin before. A hook that can stop the game's handling stops it only for an
 * {@code interruptFalse}, as it always has on this loader (ADR 0020).
 */
final class NeoForgeClientLoader implements ClientLoader {
    private final List<KeyMapping> keys = new ArrayList<>();
    private boolean keysRegistered;
    private boolean bound;
    //? if >=1.21.4 {
    private final LateReloadListeners reloadListeners = new LateReloadListeners();
    //?}

    NeoForgeClientLoader(IEventBus modEventBus) {
        modEventBus.addListener(RegisterKeyMappingsEvent.class, this::registerKeys);
        //? if >=1.21.4 {
        modEventBus.addListener(AddClientReloadListenersEvent.class,
                event -> event.addListener(id("quickskin", "reload_listeners"), reloadListeners));
        //?}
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
            throw new IllegalStateException("A Quick Skin key was created after NeoForge registered the controls");
        }
        keys.add(key);
    }

    /**
     * Quick Skin registers its listener during client setup. Until 1.21.3 the game's resource
     * manager takes one then, as it always has here. From 1.21.4 NeoForge takes listeners only
     * in {@code AddClientReloadListenersEvent}, before client setup, and later versions refuse a
     * late one outright, so one listener of this class is added there and runs those that come
     * afterwards.
     */
    @Override
    public void registerReloadListener(String namespace, String path, PreparableReloadListener listener) {
        //? if <1.21.4 {
        ((ReloadableResourceManager) Minecraft.getInstance().getResourceManager()).registerReloadListener(listener);
        //?} else {
        reloadListeners.add(listener);
        //?}
    }

    //? if >=1.21.4 {
    //? if <1.21.11 {
    private static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }
    //?} else {
    private static Identifier id(String namespace, String path) {
        return Identifier.fromNamespaceAndPath(namespace, path);
    }
    //?}

    /** Runs every listener registered so far with the game's own arguments, each on its own. */
    private static final class LateReloadListeners implements PreparableReloadListener {
        private final List<PreparableReloadListener> listeners = new CopyOnWriteArrayList<>();

        void add(PreparableReloadListener listener) {
            listeners.add(listener);
        }

        //? if <1.21.9 {
        @Override
        public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager manager,
                                              Executor backgroundExecutor, Executor gameExecutor) {
            if (listeners.isEmpty()) {
                return barrier.wait(null);
            }
            return CompletableFuture.allOf(listeners.stream()
                    .map(listener -> listener.reload(barrier, manager, backgroundExecutor, gameExecutor))
                    .toArray(CompletableFuture[]::new));
        }
        //?} else {
        @Override
        public CompletableFuture<Void> reload(SharedState sharedState, Executor backgroundExecutor,
                                              PreparationBarrier barrier, Executor gameExecutor) {
            if (listeners.isEmpty()) {
                return barrier.wait(null);
            }
            return CompletableFuture.allOf(listeners.stream()
                    .map(listener -> listener.reload(sharedState, backgroundExecutor, barrier, gameExecutor))
                    .toArray(CompletableFuture[]::new));
        }
        //?}

        @Override
        public String getName() {
            return "Quick Skin";
        }
    }
    //?}

    @Override
    public synchronized void bindHooks() {
        if (bound) {
            return;
        }
        bound = true;
        IEventBus bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.HIGH, false, ClientTickEvent.Post.class,
                event -> ClientHooks.clientTickEnd(Minecraft.getInstance()));
        //? if <26.4 {
        bus.addListener(EventPriority.HIGH, false, RenderGuiEvent.Post.class,
                event -> ClientHooks.renderHud(event.getGuiGraphics(), event.getPartialTick()));
        //?} else {
        // NeoForge 26.4.0.6-beta renamed RenderGuiEvent to RenderHudEvent.
        bus.addListener(EventPriority.HIGH, false, RenderHudEvent.Post.class,
                event -> ClientHooks.renderHud(event.getGuiGraphics(), event.getGuiGraphics().deltaTracker()));
        //?}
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
        //? if <26.4 {
        bus.addListener(EventPriority.HIGH, false, ScreenEvent.Render.Pre.class, event -> {
            if (ClientHooks.screenRenderPre(event.getScreen(), event.getGuiGraphics(), event.getMouseX(),
                    event.getMouseY()).isFalse()) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGH, false, ScreenEvent.Render.Post.class,
                event -> ClientHooks.screenRenderPost(event.getScreen(), event.getGuiGraphics(), event.getMouseX(),
                        event.getMouseY()));
        //?} else {
        // From 26.4 the screen events carry the extractor, which holds the mouse
        bus.addListener(EventPriority.HIGH, false, ScreenEvent.Render.Pre.class, event -> {
            var graphics = event.getGuiGraphics();
            if (ClientHooks.screenRenderPre(event.getScreen(), graphics, graphics.mouseX(), graphics.mouseY())
                    .isFalse()) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGH, false, ScreenEvent.Render.Post.class, event -> {
            var graphics = event.getGuiGraphics();
            ClientHooks.screenRenderPost(event.getScreen(), graphics, graphics.mouseX(), graphics.mouseY());
        });
        //?}
        bus.addListener(EventPriority.HIGH, false, ScreenEvent.MouseScrolled.Pre.class, event -> {
            if (ClientHooks.screenMouseScrolledPre(Minecraft.getInstance(), event.getScreen(), event.getMouseX(),
                    event.getMouseY(), event.getScrollDeltaX(), event.getScrollDeltaY()).isFalse()) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGH, false, ScreenEvent.KeyPressed.Pre.class, event -> {
            //? if <1.21.9 {
            HookResult result = ClientHooks.screenKeyPressedPre(Minecraft.getInstance(), event.getScreen(),
                    event.getKeyCode(), event.getScanCode(), event.getModifiers());
            //?} else {
            HookResult result = ClientHooks.screenKeyPressedPre(Minecraft.getInstance(), event.getScreen(),
                    event.getKeyEvent());
            //?}
            if (result.isFalse()) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGH, false, InputEvent.MouseScrollingEvent.class, event -> {
            if (ClientHooks.rawMouseScrolled(Minecraft.getInstance(), event.getScrollDeltaX(),
                    event.getScrollDeltaY()).isFalse()) {
                event.setCanceled(true);
            }
        });
        //? if <1.21.9 {
        bus.addListener(EventPriority.HIGH, false, InputEvent.MouseButton.Pre.class, event -> {
            if (ClientHooks.rawMouseClickedPre(Minecraft.getInstance(), event.getButton(), event.getAction(),
                    event.getModifiers()).isFalse()) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGH, false, InputEvent.Key.class,
                event -> ClientHooks.rawKeyPressed(Minecraft.getInstance(), event.getKey(), event.getScanCode(),
                        event.getAction(), event.getModifiers()));
        //?} else {
        bus.addListener(EventPriority.HIGH, false, InputEvent.MouseButton.Pre.class, event -> {
            if (ClientHooks.rawMouseClickedPre(Minecraft.getInstance(), event.getMouseButtonInfo(),
                    event.getAction()).isFalse()) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGH, false, InputEvent.Key.class,
                event -> ClientHooks.rawKeyPressed(Minecraft.getInstance(), event.getAction(), event.getKeyEvent()));
        //?}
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
