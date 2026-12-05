package com.quickskin.mod.forge;

import com.quickskin.mod.QuickSkin;
import com.quickskin.mod.platform.QuickSkinInfo;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

/**
 * Forge entry point for QuickSkin
 * This class is only loaded on Forge
 */
@Mod(QuickSkinInfo.MOD_ID)
public class QuickSkinForge {

    public QuickSkinForge() {
        // Quick Skin's own loader layer (ADR 0020). Architectury carries every mod's packets in one
        // Forge channel that only one mod may own: where another mod brought it, Quick Skin's
        // packets go on travelling through it, and where it is absent Quick Skin owns that channel
        com.quickskin.mod.networking.LoaderNetwork.install(
                net.minecraftforge.fml.ModList.get().isLoaded("architectury")
                        ? new ArchitecturyForgeNetwork()
                        : new ForgeLoaderNetwork());
        ForgeServerHooks.bind();
        if (FMLEnvironment.dist == Dist.CLIENT) {
            QuickSkinForgeClient.installLoader(FMLJavaModLoadingContext.get().getModEventBus());
        }
        // Quick Skin's keys must exist before Forge registers the controls and reads their bindings
        if (FMLEnvironment.dist == Dist.CLIENT) {
            QuickSkinForgeClient.registerKeys();
            QuickSkinForgeClient.registerConfigScreen();
        }
    }

    /**
     * Common setup event handler (runs on both client and server)
     * Uses @Mod.EventBusSubscriber to ensure it's called properly
     */
    @Mod.EventBusSubscriber(modid = QuickSkinInfo.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class CommonSetup {
        @SubscribeEvent
        public static void onCommonSetup(FMLCommonSetupEvent event) {
            // Initialize common code during the common setup phase
            // This ensures networking is registered at the correct time
            event.enqueueWork(() -> {
                QuickSkin.init();
            });
        }
    }
}
