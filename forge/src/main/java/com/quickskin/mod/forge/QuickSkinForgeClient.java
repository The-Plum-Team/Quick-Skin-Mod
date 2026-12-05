package com.quickskin.mod.forge;

import com.quickskin.mod.platform.QuickSkinInfo;
import com.quickskin.mod.QuickSkinClient;
import com.quickskin.mod.client.compat.AccessoryCapeVisibility;
import com.quickskin.mod.client.immersive.LegacyOpeningRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.GameShuttingDownEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Forge client entry point for QuickSkin
 * This class is only loaded on Forge clients (not dedicated servers)
 */
@Mod.EventBusSubscriber(modid = QuickSkinInfo.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class QuickSkinForgeClient {

    /** Installs the client half of Quick Skin's loader layer, before its keys are created. */
    static void installLoader(net.minecraftforge.eventbus.api.IEventBus modEventBus) {
        com.quickskin.mod.client.hooks.ClientLoader.install(new ForgeClientLoader(modEventBus));
    }

    /** Registers Quick Skin's keys while the mod is built, before the controls are read. */
    static void registerKeys() {
        com.quickskin.mod.client.input.KeybindRegistry.registerKeys();
    }

    /**
     * Gives the Mods list's Config button the skin menu, where the skin is changed and from which
     * the settings open, so that list reaches the menu even with the Change Skin button hidden.
     */
    static void registerConfigScreen() {
        net.minecraftforge.fml.ModLoadingContext.get().registerExtensionPoint(
                net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory(
                        (minecraft, parent) -> QuickSkinClient.skinMenu(parent)));
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        // Initialize client code on the main thread
        event.enqueueWork(() -> {
            AccessoryCapeVisibility.useCaelus();
            LegacyOpeningRenderer.useForgeShadows(ImmersiveUnclippedPlayer::shadowBuffers);
            QuickSkinClient.init();
        });
    }

    /** Game-bus lifecycle hook; the outer subscriber listens on the mod bus. */
    @Mod.EventBusSubscriber(modid = QuickSkinInfo.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE,
            value = Dist.CLIENT)
    public static final class Shutdown {
        private Shutdown() {}

        @SubscribeEvent
        public static void onGameShuttingDown(GameShuttingDownEvent event) {
            QuickSkinClient.close();
        }
    }
}
