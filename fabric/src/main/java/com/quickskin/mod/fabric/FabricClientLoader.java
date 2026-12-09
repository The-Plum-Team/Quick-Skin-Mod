package com.quickskin.mod.fabric;

import com.quickskin.mod.client.hooks.ClientHooks;
import com.quickskin.mod.client.hooks.ClientLoader;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
//? if <26.1 {
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
//?} else {
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
//?}
//? if <26.1 {
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
//?} else {
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
//?}
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.KeyMapping;
//? if <1.21.11 {
import net.minecraft.resources.ResourceLocation;
//?} else {
import net.minecraft.resources.Identifier;
//?}
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
//? if <1.21.9 {
import net.minecraft.server.packs.resources.ResourceManager;
//?}
//? if <1.21.2 {
import net.minecraft.util.profiling.ProfilerFiller;
//?}

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Quick Skin's client on Fabric: keys and reload listeners through Fabric API, and
 * {@link ClientHooks} from Fabric API's events where it has one at the same moment, else from
 * the mixins of {@code com.quickskin.mod.fabric.mixin}. A hook that can stop the game's handling
 * stops it for either interruption, as it always has on this loader (ADR 0020).
 */
@Environment(EnvType.CLIENT)
final class FabricClientLoader implements ClientLoader {
    private boolean bound;

    @Override
    public void registerKeyMapping(KeyMapping key) {
        //? if <26.1 {
        KeyBindingHelper.registerKeyBinding(key);
        //?} else {
        KeyMappingHelper.registerKeyMapping(key);
        //?}
    }

    @Override
    public void registerReloadListener(String namespace, String path, PreparableReloadListener listener) {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                new IdentifiableResourceReloadListener() {
                    @Override
                    //? if <1.21.11 {
                    public ResourceLocation getFabricId() {
                    //?} else {
                    public Identifier getFabricId() {
                    //?}
                        return id(namespace, path);
                    }

                    //? if <1.21.2 {
                    @Override
                    public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager manager,
                                                          ProfilerFiller preparationsProfiler,
                                                          ProfilerFiller reloadProfiler,
                                                          Executor backgroundExecutor, Executor gameExecutor) {
                        return listener.reload(barrier, manager, preparationsProfiler, reloadProfiler,
                                backgroundExecutor, gameExecutor);
                    }
                    //?} else if <1.21.9 {
                    @Override
                    public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager manager,
                                                          Executor backgroundExecutor, Executor gameExecutor) {
                        return listener.reload(barrier, manager, backgroundExecutor, gameExecutor);
                    }
                    //?} else {
                    @Override
                    public CompletableFuture<Void> reload(SharedState sharedState, Executor backgroundExecutor,
                                                          PreparationBarrier barrier, Executor gameExecutor) {
                        return listener.reload(sharedState, backgroundExecutor, barrier, gameExecutor);
                    }
                    //?}

                    @Override
                    public String getName() {
                        return listener.getName();
                    }
                });
    }

    //? if <1.21.11 {
    private static ResourceLocation id(String namespace, String path) {
        //? if <1.21 {
        return new ResourceLocation(namespace, path);
        //?} else {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
        //?}
    }
    //?} else {
    private static Identifier id(String namespace, String path) {
        return Identifier.fromNamespaceAndPath(namespace, path);
    }
    //?}

    @Override
    public synchronized void bindHooks() {
        if (bound) {
            return;
        }
        bound = true;
        ClientTickEvents.END_CLIENT_TICK.register(ClientHooks::clientTickEnd);
        //? if <26.1 {
        HudRenderCallback.EVENT.register(ClientHooks::renderHud);
        //?} else if <26.4 {
        // After the game's own HUD, where the callback of earlier versions ran
        HudElementRegistry.addLast(id("quickskin", "hud_hooks"), ClientHooks::renderHud);
        //?} else {
        // From 26.4 a HUD element reads the frame's time from the extractor
        HudElementRegistry.addLast(id("quickskin", "hud_hooks"),
                graphics -> ClientHooks.renderHud(graphics, graphics.deltaTracker()));
        //?}
        // Fabric API keeps a screen's own events only until it is initialised again, so they are
        // set each time. The widgets are not added here: see ScreenHooksMixin
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            //? if <26.1 {
            ScreenEvents.beforeRender(screen).register((shown, graphics, mouseX, mouseY, tickDelta) ->
                    ClientHooks.screenRenderPre(shown, graphics, mouseX, mouseY));
            ScreenEvents.afterRender(screen).register((shown, graphics, mouseX, mouseY, tickDelta) ->
                    ClientHooks.screenRenderPost(shown, graphics, mouseX, mouseY));
            //?} else if <26.4 {
            ScreenEvents.beforeExtract(screen).register((shown, graphics, mouseX, mouseY, tickDelta) ->
                    ClientHooks.screenRenderPre(shown, graphics, mouseX, mouseY));
            ScreenEvents.afterExtract(screen).register((shown, graphics, mouseX, mouseY, tickDelta) ->
                    ClientHooks.screenRenderPost(shown, graphics, mouseX, mouseY));
            //?} else {
            ScreenEvents.beforeExtract(screen).register((shown, graphics) ->
                    ClientHooks.screenRenderPre(shown, graphics, graphics.mouseX(), graphics.mouseY()));
            ScreenEvents.afterExtract(screen).register((shown, graphics) ->
                    ClientHooks.screenRenderPost(shown, graphics, graphics.mouseX(), graphics.mouseY()));
            //?}
            // Before the screen handles the key, as Architectury's hook was; either interruption keeps
            // the key from the screen, as it always has on this loader
            //? if <1.21.9 {
            ScreenKeyboardEvents.allowKeyPress(screen).register((shown, key, scancode, modifiers) ->
                    !ClientHooks.screenKeyPressedPre(client, shown, key, scancode, modifiers).isPresent());
            //?} else {
            ScreenKeyboardEvents.allowKeyPress(screen).register((shown, keyEvent) ->
                    !ClientHooks.screenKeyPressedPre(client, shown, keyEvent).isPresent());
            //?}
            //? if <1.20.2 {
            ScreenMouseEvents.allowMouseScroll(screen).register((shown, mouseX, mouseY, amountX, amountY) ->
                    !ClientHooks.screenMouseScrolledPre(client, shown, mouseX, mouseY, amountY).isPresent());
            ScreenMouseEvents.allowMouseRelease(screen).register((shown, mouseX, mouseY, button) ->
                    !ClientHooks.screenMouseReleasedPre(client, shown, mouseX, mouseY, button).isPresent());
            //?} else {
            ScreenMouseEvents.allowMouseScroll(screen).register((shown, mouseX, mouseY, amountX, amountY) ->
                    !ClientHooks.screenMouseScrolledPre(client, shown, mouseX, mouseY, amountX, amountY).isPresent());
            //?}
        });
    }
}
