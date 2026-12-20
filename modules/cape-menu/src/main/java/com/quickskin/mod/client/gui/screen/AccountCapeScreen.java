package com.quickskin.mod.client.gui.screen;

import com.quickskin.mod.client.gui.GuiCompat;
import com.quickskin.mod.client.gui.effect.BlurHandler;
import com.quickskin.mod.client.gui.util.DialogFrame;
import com.quickskin.mod.client.services.AccountCapes;
//? if <26.1 {
import net.minecraft.client.gui.GuiGraphics;
//?} else {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?}
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.UUID;

/** The account selection is deliberately separate from the per-skin local cape. */
final class AccountCapeScreen extends Screen {
    private final Screen parent;
    private List<AccountCapes.Cape> capes = List.of();
    private UUID account;
    private AccountCapes.Cape pending;
    private boolean started, busy, confirming, loaded;
    private int page, left, top, panelWidth, panelHeight;
    private Component status = label("loading");

    AccountCapeScreen(Screen parent) {
        super(label("title"));
        this.parent = parent;
    }

    private static Component label(String key) {
        return Component.translatable("quickskin.account." + key);
    }

    @Override
    protected void init() {
        if (!started) {
            started = true;
            account = minecraft.getUser().getProfileId();
            request(false);
        }
        layoutButtons();
    }

    private void request(boolean change) {
        busy = true;
        confirming = false;
        status = label("loading");
        var operation = change ? AccountCapes.change(account, pending) : AccountCapes.load();
        operation.whenCompleteAsync((result, failure) -> {
            busy = false;
            if (!java.util.Objects.equals(account, minecraft.getUser().getProfileId())) {
                capes = List.of();
                loaded = false;
                status = label("auth");
            } else if (failure != null || result.error() != null) {
                status = failure == null ? Component.translatable(result.error()) : label("network");
            } else {
                loaded = true;
                capes = result.capes();
                status = label(change ? "saved" : capes.isEmpty() ? "empty" : "hint");
            }
            if (GuiCompat.currentScreen() == this) layoutButtons();
        }, minecraft::execute);
    }

    private Button button(int x, int y, int width, Component text, Runnable action) {
        return addRenderableWidget(DialogFrame.button(x, y, width, 20, text, b -> action.run()));
    }

    private void choose(AccountCapes.Cape choice) {
        pending = choice;
        confirming = true;
        layoutButtons();
    }

    private void layoutButtons() {
        clearWidgets();
        panelWidth = Math.min(320, width - 10);
        int rows = Math.max(1, Math.min(6, (height - 118) / 22));
        if (loaded) rows = Math.min(rows, Math.max(1, capes.size()));
        panelHeight = confirming ? 112 : !loaded || busy || capes.isEmpty() ? 88 : 108 + rows * 22;
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        int x = left + 9, y = top + 32, w = panelWidth - 18;
        int bottom = top + panelHeight - 29;
        if (confirming) {
            Component name = pending == null ? label("hide") : Component.literal(pending.alias());
            button(x, y, w, label("confirm"), () -> {}).active = false;
            button(x, y + 24, w, name, () -> {}).active = false;
            button(x, bottom, w / 2 - 2, label("apply"), () -> {
                request(true);
                layoutButtons();
            });
            button(x + w / 2 + 2, bottom, w / 2 - 2, Component.translatable("gui.cancel"), this::onClose);
            return;
        }

        button(x, y, w, status, () -> {}).active = false;
        if (loaded && !busy && !capes.isEmpty()) {
            int pages = Math.max(1, (capes.size() + rows - 1) / rows);
            page = Math.min(page, pages - 1);
            for (int i = 0; i < rows && page * rows + i < capes.size(); i++) {
                var cape = capes.get(page * rows + i);
                Component name = cape.active() ? Component.translatable("quickskin.account.active", cape.alias())
                        : Component.literal(cape.alias());
                button(x, y + 24 + i * 22, w, name, () -> choose(cape)).active = !cape.active();
            }
            if (pages > 1) {
                button(x, bottom - 23, 24, Component.literal("<"), () -> {
                    page--;
                    layoutButtons();
                }).active = page > 0;
                button(x + w - 24, bottom - 23, 24, Component.literal(">"), () -> {
                    page++;
                    layoutButtons();
                }).active = page + 1 < pages;
            }
            button(x + 26, bottom - 23, w - 52, label("hide"), () -> choose(null))
                    .active = capes.stream().anyMatch(AccountCapes.Cape::active);
        }
        // Listing capes is read-only. Let the player leave while the initial request runs.
        button(x, bottom, w, Component.translatable("gui.done"), this::onClose).active = !loaded || !busy;
    }

    @Override
    public void onClose() {
        if (confirming) {
            confirming = false;
            layoutButtons();
        } else if (!loaded || !busy) {
            GuiCompat.openScreen(parent);
        }
    }

    @Override
    //? if <26.1 {
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
    //?} else {
    //? if <26.4 {
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
    //?} else {
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTicks = graphics.partialTicks();
    //?}
    //?}
        // Render parent screen in background
        if (this.parent != null) {
            BlurHandler.renderParent(this.parent, graphics, partialTicks);
        }

        //? if <1.21.6 {
        graphics.flush();
        //?}
        BlurHandler.renderBlur(graphics);

        // Draw lighter overlay over entire screen (so blur is more visible)
        graphics.fill(0, 0, this.width, this.height, 0x60000000);

        // A DialogFrame with a green header and the upload arrow
        DialogFrame.draw(graphics, this.font, left, top, panelWidth, panelHeight,
                DialogFrame.Accent.UPLOAD, DialogFrame.ICON_UPLOAD, this.title);

        // Render buttons
        //? if <26.1 {
        super.render(graphics, mouseX, mouseY, partialTicks);
        //?} else {
        //? if <26.4 {
        super.extractRenderState(graphics, mouseX, mouseY, partialTicks);
        //?} else {
        super.extractRenderState(graphics);
        //?}
        //?}
    }

    //? if >=1.20.2 && <1.20.5 {
    @Override
    public void renderBackground(net.minecraft.client.gui.GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // From 1.20.2 the screen draws its dark background itself, after this modal has been drawn
    }
    //?}
    //? if >=1.20.5 && <26.1 {
        //? if <1.21.2 {
    @Override
    public void renderBlurredBackground(float partialTick) {
        //?} else if <1.21.6 {
    @Override
    protected void renderBlurredBackground() {
        //?} else if <26.1 {
    @Override
    protected void renderBlurredBackground(net.minecraft.client.gui.GuiGraphics guiGraphics) {
        //?}
        // Disable the default Minecraft blur effect - we handle blur with BlurHandler
    }
        //? if <1.21.2 {
    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Minecraft 1.21.1 invokes this from super.render() after our modal has been drawn.
    }
        //?}
    //?}
    //? if >=26.1 {

    @Override
    protected void extractBlurredBackground(net.minecraft.client.gui.GuiGraphicsExtractor guiGraphics) {
        // Disable the default Minecraft blur effect - we handle blur with BlurHandler
    }
    //?}
}
