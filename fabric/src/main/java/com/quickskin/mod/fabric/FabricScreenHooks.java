package com.quickskin.mod.fabric;

import com.quickskin.mod.client.hooks.ClientHooks;
import com.quickskin.mod.client.hooks.ScreenWidgets;
import com.quickskin.mod.fabric.mixin.ScreenWidgetInvoker;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;

/** What {@code ScreenHooksMixin} calls; public because a mixin's code runs inside the game's class. */
@Environment(EnvType.CLIENT)
public final class FabricScreenHooks {
    private FabricScreenHooks() {
    }

    public static void built(Screen screen) {
        ClientHooks.screenInitPost(new ScreenWidgets() {
            @Override
            public Screen getScreen() {
                return screen;
            }

            @Override
            public <T extends AbstractWidget & Renderable & NarratableEntry> T addRenderableWidget(T widget) {
                return ((ScreenWidgetInvoker) screen).quickskin$addRenderableWidget(widget);
            }
        });
    }
}
