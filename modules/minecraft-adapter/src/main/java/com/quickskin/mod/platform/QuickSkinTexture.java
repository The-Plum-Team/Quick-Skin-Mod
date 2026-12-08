package com.quickskin.mod.platform;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

//? if <1.21.11 {
import net.minecraft.resources.ResourceLocation;
//?} else {
import net.minecraft.resources.Identifier;
//?}
//? if <26.4 {
import net.minecraft.client.renderer.texture.DynamicTexture;
//?} else {
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;

import java.util.HashMap;
import java.util.Map;
//?}

import java.util.function.Supplier;

/**
 * A texture Quick Skin draws from pixels it holds: a skin, a cape, an animation frame, a preview.
 * It keeps its pixels so they can be read back and changed and uploaded again.
 *
 * <p>To 26.3 it is the game's {@code DynamicTexture}, which the texture manager owns once it is
 * registered and closes on release. 26.4 replaced that texture with GPU resources a provider hands
 * to the texture manager, which never frees what an external provider gives it (a resource reload
 * releases and recreates every entry through the same call). As the game does with downloaded
 * skins, Quick Skin then keeps its registered textures itself and frees them in {@link #release},
 * so every release of a location goes through this class. All of it runs on the render thread.
 */
@Environment(EnvType.CLIENT)
public final class QuickSkinTexture {
    //? if <26.4 {
    private final DynamicTexture texture;

    private QuickSkinTexture(DynamicTexture texture) {
        this.texture = texture;
    }
    //?} else {
    private static final Map<Identifier, QuickSkinTexture> REGISTERED = new HashMap<>();

    private final NativeImage pixels;
    private final TextureResources resources;
    private boolean closed;

    private QuickSkinTexture(NativeImage pixels, TextureResources resources) {
        this.pixels = pixels;
        this.resources = resources;
    }
    //?}

    /** A texture of these pixels, uploaded now; it owns the image from here on. */
    public static QuickSkinTexture create(Supplier<String> label, NativeImage image) {
        //? if <1.21.5 {
        return new QuickSkinTexture(new DynamicTexture(image));
        //?} else if <26.4 {
        return new QuickSkinTexture(new DynamicTexture(label, image));
        //?} else {
        return new QuickSkinTexture(image, TextureResources.from2dImage(label, image));
        //?}
    }

    /** The pixels this texture was made from; after changing them, {@link #upload} them. */
    public NativeImage getPixels() {
        //? if <26.4 {
        return texture.getPixels();
        //?} else {
        return pixels;
        //?}
    }

    /** Uploads the current pixels to the GPU texture. */
    public void upload() {
        //? if <26.4 {
        texture.upload();
        //?} else {
        if (closed) return;
        pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), resources.texture());
        //?}
    }

    //? if <26.4 {
    /** The game's texture, for an API that asks for one (JourneyMap's player faces). */
    public DynamicTexture dynamicTexture() {
        return texture;
    }
    //?}

    //? if <1.21.11 {
    /** Sets the texture's filtering, where the game's texture still carries it. */
    public void setFilter(boolean blur, boolean mipmap) {
        texture.setFilter(blur, mipmap);
    }
    //?}

    //? if <1.21.4 {
    /** Registers this texture under a fresh location the game derives from a name, and returns it. */
    public ResourceLocation registerDynamic(String name) {
        return Minecraft.getInstance().getTextureManager().register(name, texture);
    }
    //?}

    /**
     * Registers this texture under a location, replacing (and freeing) whatever Quick Skin had
     * registered there.
     */
    //? if <1.21.11 {
    public void register(ResourceLocation location) {
    //?} else {
    public void register(Identifier location) {
    //?}
        //? if <26.4 {
        Minecraft.getInstance().getTextureManager().register(location, texture);
        //?} else {
        Minecraft.getInstance().getTextureManager().registerProvider(location, new ExternalTextureProvider(resources));
        QuickSkinTexture previous = REGISTERED.put(location, this);
        if (previous != null && previous != this) {
            previous.close();
        }
        //?}
    }

    /** Frees a texture that was never registered, on a path that gives it up. */
    public void close() {
        //? if <26.4 {
        texture.close();
        //?} else {
        if (closed) return;
        closed = true;
        resources.close();
        pixels.close();
        //?}
    }

    /**
     * Releases a location from the texture manager and frees the Quick Skin texture registered
     * there, if any. Use this instead of the texture manager's own release for every location
     * Quick Skin registers.
     */
    //? if <1.21.11 {
    public static void release(ResourceLocation location) {
    //?} else {
    public static void release(Identifier location) {
    //?}
        Minecraft.getInstance().getTextureManager().release(location);
        //? if >=26.4 {
        QuickSkinTexture texture = REGISTERED.remove(location);
        if (texture != null) {
            texture.close();
        }
        //?}
    }

    /** The pixels of the Quick Skin texture registered at a location, or null when there is none. */
    //? if <1.21.11 {
    public static @Nullable NativeImage pixelsOf(ResourceLocation location) {
    //?} else {
    public static @Nullable NativeImage pixelsOf(Identifier location) {
    //?}
        //? if <26.4 {
        return Minecraft.getInstance().getTextureManager().getTexture(location) instanceof DynamicTexture dynamic
                ? dynamic.getPixels() : null;
        //?} else {
        QuickSkinTexture texture = REGISTERED.get(location);
        return texture == null || texture.closed ? null : texture.pixels;
        //?}
    }

    /** Whether a Quick Skin texture (as opposed to a resource or a downloaded skin) is registered there. */
    //? if <1.21.11 {
    public static boolean isRegistered(ResourceLocation location) {
    //?} else {
    public static boolean isRegistered(Identifier location) {
    //?}
        return pixelsOf(location) != null;
    }
}
