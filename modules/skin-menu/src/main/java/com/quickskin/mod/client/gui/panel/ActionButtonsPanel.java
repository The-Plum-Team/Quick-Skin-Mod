package com.quickskin.mod.client.gui.panel;

import com.quickskin.mod.client.rendering.CosmeticWardrobe;
import com.quickskin.mod.client.gui.GuiCompat;
import com.quickskin.mod.client.gui.widget.ChoiceBubble;
import com.quickskin.mod.client.gui.widget.ConfirmButton;
import com.quickskin.mod.client.gui.widget.IconButton;
//? if <26.1 {
import net.minecraft.client.gui.GuiGraphics;
//?} else {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?}
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * The buttons that float around the player model, and Confirm below it.
 *
 * <p>Four paired rows flank the model. The two middle rows curve outwards.
 * The left column opens its tooltips and website choices away from the player.
 */
public class ActionButtonsPanel extends AbstractWidget {

    /** Side of the square icon buttons, every floating button but the website choices. */
    public static final int ICON_BUTTON_SIZE = 24;
    private static final int SPACING = 2;
    /**
     * The website choices draw their labels at this many GUI pixels per font pixel and take their
     * height from it. One is crisp at every GUI scale, so the bubble, and the room it leaves the
     * model beside it, keep the same proportions in every window; a fraction would round to a
     * different size at each scale (1.15 gives one at scale 3 but 1.25 at scale 4).
     */
    private static final float CHOICE_LABEL_SCALE = 1.0f;
    /** Room between the bubble's edge and its choices. */
    private static final int BUBBLE_PADDING = 4;
    /** Gap between the bubble's pointer and the button it points at. */
    private static final int POINTER_GAP = 1;
    /** The middle row of an icon button's face, above its lip, where the bubble points. */
    private static final int ICON_FACE_MIDDLE = 11;
    /**
     * How far the two middle buttons on each side stand out from the model, so the columns curve
     * around it in a shallow arc instead of standing as straight rows; less where the column has
     * no room for it.
     */
    public static final int ARC_BULGE = 14;
    /** The website bubble stays at least this far from the screen's left edge. */
    private static final int BUBBLE_SCREEN_MARGIN = 2;

    private IconButton bodyWidthButton;
    private IconButton websitesButton;
    private ChoiceBubble websitesBubble;
    private Button normalWebsiteButton;
    private Button hdWebsiteButton;
    private IconButton capeButton;
    private IconButton uploadButton;
    private IconButton comingSoonButton;
    private IconButton wardrobeButton;
    private WardrobePanel wardrobe;
    private SkinLayersPanel skinLayers;

    public SkinLayersPanel skinLayers() { return skinLayers; }

    public WardrobePanel wardrobe() { return wardrobe; }
    private Button confirmButton;
    private boolean websitesOpen;

    /**
     * Callbacks for button actions
     */
    public record ActionCallbacks(
        Runnable onBodyWidth,
        Runnable onSkinWebsite,
        Runnable onHdSkinWebsite,
        Runnable onCape,
        Runnable onConfirm,
        Runnable onUpload
    ) {}

    /**
     * Where the buttons go: the left and right column x, their four rows and the floating
     * buttons' width, then Confirm's top-left corner and size. Confirm is larger than the other
     * buttons: it is the menu's main action.
     */
    public record Layout(int leftX, int rightX, int topY, int rowStep, int buttonWidth,
                         int confirmX, int confirmY, int confirmWidth, int confirmHeight) {
        int secondY() { return topY + rowStep; }
        public int thirdY() { return topY + 2 * rowStep; }
        int bottomY() { return topY + 3 * rowStep; }

        int middleRightX() {
            return rightX + Math.max(0, Math.min(ARC_BULGE, buttonWidth - ICON_BUTTON_SIZE));
        }

        /** Keep both lists clear of the entire column, including the two buttons that bow out. */
        int popupX(int width, int screenWidth, int gap) {
            int start = middleRightX() + ICON_BUTTON_SIZE + gap;
            return start + width <= screenWidth - 4 ? start : Math.max(4, rightX - width - gap);
        }
    }

    public ActionButtonsPanel(Layout layout) {
        super(layout.leftX(), layout.topY(), layout.rightX() + layout.buttonWidth() - layout.leftX(),
                layout.confirmY() + layout.confirmHeight() - layout.topY(), Component.empty());
    }

    /**
     * Initialize the panel and create all child widgets
     */
    public void init(com.quickskin.mod.client.gui.screen.PlayerSkinMenuScreen screen, Layout layout,
                     ActionCallbacks callbacks) {
        int iconX = layout.leftX() + layout.buttonWidth() - ICON_BUTTON_SIZE;
        // The middle rows stand out as far on both sides. The website bubble opens beside the
        // left one and may then cover the skin column's edge; it only has to stay on screen
        int leftBulge = Math.max(0, Math.min(ARC_BULGE,
                iconX - bubbleReach(screen.getFont())));
        int websitesX = iconX - leftBulge;
        bodyWidthButton = new IconButton(
            iconX, layout.topY(), ICON_BUTTON_SIZE, "body_wide", Component.empty(),
            button -> callbacks.onBodyWidth().run()
        );
        screen.registerForegroundControl(bodyWidthButton);

        uploadButton = new IconButton(
            websitesX, layout.thirdY(), ICON_BUTTON_SIZE, "upload_skin",
            Component.translatable("quickskin.button.upload_skin"),
            button -> callbacks.onUpload().run()
        );
        uploadButton.setTooltipOnLeft(Component.translatable("quickskin.screen.upload.title"));
        screen.registerForegroundControl(uploadButton);

        websitesButton = new IconButton(
            websitesX, layout.secondY(), ICON_BUTTON_SIZE, "skin_websites",
            Component.translatable("quickskin.button.skin_websites"),
            button -> setWebsitesOpen(!websitesOpen)
        );
        websitesButton.setTooltipOnLeft(Component.translatable("quickskin.button.skin_websites"));
        screen.registerForegroundControl(websitesButton);

        // The bubble is registered first, so that its choices are drawn over it
        int choiceHeight = ConfirmButton.heightForLabel(CHOICE_LABEL_SCALE);
        int choiceWidth = choiceWidth(screen.getFont());
        int bubbleWidth = bubbleWidth(choiceWidth);
        int bubbleHeight = 2 * choiceHeight + SPACING + 2 * BUBBLE_PADDING;
        int pointerY = layout.secondY() + ICON_FACE_MIDDLE;
        int bubbleX = websitesX - POINTER_GAP - bubbleWidth;
        int bubbleY = pointerY - bubbleHeight / 2 + 1;
        websitesBubble = new ChoiceBubble(bubbleX, bubbleY, bubbleWidth, bubbleHeight, pointerY);
        screen.registerForegroundControl(websitesBubble);

        int choiceX = bubbleX + BUBBLE_PADDING;
        int choiceY = bubbleY + BUBBLE_PADDING;
        normalWebsiteButton = new ConfirmButton(
            choiceX, choiceY, choiceWidth, choiceHeight,
            Component.translatable("quickskin.button.website_normal"),
            button -> {
                setWebsitesOpen(false);
                callbacks.onSkinWebsite().run();
            }
        );
        normalWebsiteButton.setTooltip(Tooltip.create(Component.translatable("quickskin.button.skin_website")));
        screen.registerForegroundControl(normalWebsiteButton);

        hdWebsiteButton = new ConfirmButton(
            choiceX, choiceY + choiceHeight + SPACING, choiceWidth, choiceHeight,
            Component.translatable("quickskin.button.website_hd"),
            button -> {
                setWebsitesOpen(false);
                callbacks.onHdSkinWebsite().run();
            }
        );
        hdWebsiteButton.setTooltip(Tooltip.create(Component.translatable("quickskin.button.hd_skin_website")));
        screen.registerForegroundControl(hdWebsiteButton);

        capeButton = new IconButton(
            layout.rightX(), layout.topY(), ICON_BUTTON_SIZE, "cape",
            Component.translatable("quickskin.button.cape"),
            button -> callbacks.onCape().run()
        );
        capeButton.setTooltip(Tooltip.create(Component.translatable("quickskin.button.cape")));
        screen.registerForegroundControl(capeButton);

        Component soon = Component.translatable("quickskin.button.coming_soon");
        comingSoonButton = new IconButton(iconX, layout.bottomY(), ICON_BUTTON_SIZE, "coming_soon",
                soon, button -> { });
        comingSoonButton.active = false;
        comingSoonButton.setTooltipOnLeft(soon);
        screen.registerForegroundControl(comingSoonButton);

        wardrobeButton = new IconButton(
            layout.middleRightX(), layout.secondY(), ICON_BUTTON_SIZE, "vestuario",
            Component.translatable(CosmeticWardrobe.physical() ? "quickskin.button.wardrobe_slots" : "quickskin.button.wardrobe"),
            button -> {
                skinLayers.close();
                wardrobe.toggle();
            }
        );
        wardrobe = new WardrobePanel(wardrobeButton);
        wardrobeButton.active = net.minecraft.client.Minecraft.getInstance().player != null;
        wardrobeButton.setTooltip(Tooltip.create(wardrobeButton.getMessage()));
        screen.registerForegroundControl(wardrobeButton);

        skinLayers = new SkinLayersPanel(layout, wardrobe::close);
        screen.registerForegroundControl(skinLayers.button());

        confirmButton = new ConfirmButton(
            layout.confirmX(), layout.confirmY(), layout.confirmWidth(), layout.confirmHeight(),
            Component.translatable("quickskin.button.confirm"),
            button -> callbacks.onConfirm().run()
        );
        screen.registerWidget(confirmButton);

        setWebsitesOpen(false);
    }

    private void setWebsitesOpen(boolean open) {
        websitesOpen = open;
        websitesButton.setSelected(open);
        GuiCompat.setVisible(websitesBubble, open);
        GuiCompat.setVisible(normalWebsiteButton, open);
        normalWebsiteButton.active = open;
        GuiCompat.setVisible(hdWebsiteButton, open);
        hdWebsiteButton.active = open;
    }

    /**
     * The open website bubble, pointer included, as {left, top, right, bottom}; null while it is
     * closed.
     */
    @org.jetbrains.annotations.Nullable
    public float[] openWebsitesBubble() {
        if (!websitesOpen || websitesBubble == null) {
            return null;
        }
        return new float[]{websitesBubble.getX(), websitesBubble.getY(),
                websitesBubble.getX() + websitesBubble.getWidth(), websitesBubble.getY() + websitesBubble.getHeight()};
    }

    /**
     * The left column's tooltips, which open to the left so they never cover the model; Skin
     * websites shows none while its bubble is open beside it.
     */
    //? if <26.1 {
    public void renderLeftTooltips(GuiGraphics graphics, net.minecraft.client.gui.Font font, int mouseX, int mouseY) {
    //?} else {
    public void renderLeftTooltips(GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, int mouseX, int mouseY) {
    //?}
        if (bodyWidthButton == null) {
            return;
        }
        bodyWidthButton.renderTooltipOnLeft(graphics, font, mouseX, mouseY);
        if (!websitesOpen) {
            websitesButton.renderTooltipOnLeft(graphics, font, mouseX, mouseY);
        }
        uploadButton.renderTooltipOnLeft(graphics, font, mouseX, mouseY);
        comingSoonButton.renderTooltipOnLeft(graphics, font, mouseX, mouseY);
    }

    /** Whether the previewed skin can be uploaded to the player's Mojang account. */
    public void setUploadAvailable(boolean available) {
        if (uploadButton != null) {
            uploadButton.active = available;
        }
    }

    /**
     * Shows the previewed arm width on the Body width button, as its icon and in its tooltip; CPM
     * models have none to choose.
     */
    public void updateBodyWidth(boolean slim, Component modelName, boolean selectable) {
        if (bodyWidthButton == null) {
            return;
        }
        Component name = Component.translatable("quickskin.menu.body_width", modelName);
        bodyWidthButton.setIcon(slim ? "body_slim" : "body_wide");
        bodyWidthButton.setMessage(name);
        bodyWidthButton.setTooltipOnLeft(name.copy().append("\n")
                .append(Component.translatable("quickskin.tooltip.body_width")));
        bodyWidthButton.active = selectable;
    }

    /** Every button this panel places, for keeping the model from taking their clicks. */
    public java.util.List<Button> buttons() {
        return java.util.List.of(bodyWidthButton, uploadButton, websitesButton, comingSoonButton,
                normalWebsiteButton, hdWebsiteButton, capeButton, skinLayers.button(), wardrobeButton, confirmButton);
    }

    /** The narrowest column of floating buttons: an icon button and its middle row's bulge. */
    public static int minimumColumnWidth() {
        return ICON_BUTTON_SIZE + ARC_BULGE;
    }

    /**
     * How far left of the left column's icon buttons the screen must reach for the website bubble,
     * which opens there, to stay on screen.
     */
    public static int bubbleReach(net.minecraft.client.gui.Font font) {
        return bubbleWidth(choiceWidth(font)) + POINTER_GAP + BUBBLE_SCREEN_MARGIN;
    }

    /** The width of the website choices: the wider of the two labels at full size. */
    private static int choiceWidth(net.minecraft.client.gui.Font font) {
        int choiceHeight = ConfirmButton.heightForLabel(CHOICE_LABEL_SCALE);
        return Math.max(
                ConfirmButton.fittingWidth(font, Component.translatable("quickskin.button.website_normal"), choiceHeight),
                ConfirmButton.fittingWidth(font, Component.translatable("quickskin.button.website_hd"), choiceHeight));
    }

    private static int bubbleWidth(int choiceWidth) {
        return choiceWidth + 2 * BUBBLE_PADDING + ChoiceBubble.POINTER_LENGTH;
    }

    public Button getConfirmButton() {
        return this.confirmButton;
    }

    @Override
    //? if <26.1 {
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    //?} else {
    //? if <26.4 {
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    //?} else {
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTick = graphics.partialTicks();
    //?}
    //?}
        // This panel doesn't render anything itself - child widgets handle rendering
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        // No narration needed for container panel
    }
}
