package com.quickskin.mod.fabric;

import com.quickskin.mod.QuickSkin;
import net.fabricmc.api.ModInitializer;

/**
 * Fabric entry point for QuickSkin
 * This class is only loaded on Fabric
 */
public class QuickSkinFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        // Quick Skin's own loader layer: nothing on Fabric goes through Architectury
        //? if >=1.20.5 {
        com.quickskin.mod.networking.LoaderNetwork.install(new FabricLoaderNetwork());
        //?} else {
        com.quickskin.mod.networking.LoaderNetwork.install(new FabricLegacyLoaderNetwork());
        //?}
        FabricServerHooks.bind();
        // Initialize common code
        QuickSkin.init();
    }
}
