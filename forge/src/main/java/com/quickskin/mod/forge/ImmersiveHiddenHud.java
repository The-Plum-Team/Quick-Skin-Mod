package com.quickskin.mod.forge;

import com.quickskin.mod.client.immersive.ImmersiveMode;
import com.quickskin.mod.platform.QuickSkinInfo;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * No HUD while the immersive view runs, as with F1 and no screen open. Forge draws the HUD in
 * {@code ForgeGui.render}, which replaces {@code Gui.render} where {@code ImmersiveHudMixin} stops
 * it on the other loaders; cancelling its first event skips every layer, other mods' included.
 */
@Mod.EventBusSubscriber(modid = QuickSkinInfo.MOD_ID, value = Dist.CLIENT)
public final class ImmersiveHiddenHud {
    private ImmersiveHiddenHud() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hideHud(RenderGuiEvent.Pre event) {
        if (ImmersiveMode.running()) {
            event.setCanceled(true);
        }
    }
}
