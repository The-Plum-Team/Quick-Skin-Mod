package com.quickskin.mod.client.hooks;

import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;

/** A screen that has just been built, and the way to add a widget of Quick Skin's to it. */
public interface ScreenWidgets {
    Screen getScreen();

    <T extends AbstractWidget & Renderable & NarratableEntry> T addRenderableWidget(T widget);
}
