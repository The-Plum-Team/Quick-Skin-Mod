package com.quickskin.mod.client.gui.screen;

import com.quickskin.mod.common.data.AssetMetadata;
import com.quickskin.mod.common.data.KnownCapes;
import net.minecraft.network.chat.Component;
//? if <1.21.11 {
import net.minecraft.resources.ResourceLocation;
//?} else {
import net.minecraft.resources.Identifier;
//?}
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;

/**
 * Wrapper class that can represent either a local cape or a known cape
 */
public class CapeEntry {
    private final AssetMetadata localCape;
    private final KnownCapes knownCape;
    private final boolean isLocal;
    private final Path editorSource;
    private final boolean vanillaElytra;

    private CapeEntry(AssetMetadata localCape, KnownCapes knownCape, boolean isLocal, Path editorSource) {
        this(localCape, knownCape, isLocal, editorSource, false);
    }

    private CapeEntry(AssetMetadata localCape, KnownCapes knownCape, boolean isLocal, Path editorSource,
                      boolean vanillaElytra) {
        this.localCape = localCape;
        this.knownCape = knownCape;
        this.isLocal = isLocal;
        this.editorSource = editorSource;
        this.vanillaElytra = vanillaElytra;
    }

    /** The Elytra tab's choice of vanilla's own elytra, under whatever cape is worn. */
    public static CapeEntry vanillaElytra() {
        return new CapeEntry(null, null, false, null, true);
    }

    /** Whether this is the Elytra tab's choice of vanilla's elytra. */
    public boolean isVanillaElytra() {
        return vanillaElytra;
    }

    public static CapeEntry fromLocal(AssetMetadata metadata) {
        return fromLocal(metadata, null);
    }

    public static CapeEntry fromLocal(AssetMetadata metadata, @Nullable Path editorSource) {
        return new CapeEntry(metadata, null, true, editorSource);
    }

    public static CapeEntry fromKnown(KnownCapes cape) {
        return new CapeEntry(null, cape, false, null);
    }

    public boolean isLocal() {
        return isLocal;
    }

    /** The "None" entry, which wears no cape. */
    public boolean isNone() {
        return isKnown() && getKnownCape() != null && getKnownCape().isNoCape();
    }

    public boolean isKnown() {
        return !isLocal;
    }

    @Nullable
    public AssetMetadata getLocalCape() {
        return localCape;
    }

    @Nullable
    public KnownCapes getKnownCape() {
        return knownCape;
    }

    private static String unknown() {
        return Component.translatableWithFallback("quickskin.cape.unknown", "Unknown cape").getString();
    }

    public String getFriendlyName() {
        if (isLocal) {
            return localCape != null ? localCape.friendlyName() : unknown();
        } else {
            return knownCape != null ? knownCape.getDisplayName() : unknown();
        }
    }

    public String getDescription() {
        if (isLocal) {
            return Component.translatableWithFallback("quickskin.cape.custom", "Custom cape").getString();
        } else {
            return knownCape != null ? knownCape.getDescription() : unknown();
        }
    }

    public boolean isAnimated() {
        if (isLocal) {
            return localCape != null && localCape.isAnimated();
        } else {
            return knownCape != null && knownCape.isAnimated();
        }
    }

    @Nullable
    //? if <1.21.11 {
    public ResourceLocation getTextureLocation() {
    //?} else {
    public Identifier getTextureLocation() {
    //?}
        if (isLocal) {
            return localCape != null ?
                    com.quickskin.mod.client.services.LocalAssetManager.getInstance()
                            .getTextureLocation(localCape.hash(), com.quickskin.mod.common.data.TextureQuality.FULL)
                    : null;
        } else {
            return knownCape != null ? knownCape.getTextureLocation() : null;
        }
    }

    public String getCapeId() {
        if (vanillaElytra) {
            return com.quickskin.mod.common.data.PlayerAppearance.VANILLA_ELYTRA;
        }
        if (isLocal) {
            return localCape != null ? "local_cape:" + localCape.hash() : "";
        } else {
            return knownCape != null ? "known:" + knownCape.getId() : "";
        }
    }

    @Nullable
    public Path getPath() {
        return isLocal && localCape != null ? localCape.path() : null;
    }

    /**
     * The original image this cape was made from in the cape editor, if one was retained
     */
    @Nullable
    public Path getEditorSource() {
        return editorSource;
    }

    public boolean isEditable() {
        return isLocal && localCape != null && editorSource != null;
    }

    public boolean isCustom() {
        if (isLocal) {
            return true; // All local capes are custom
        } else {
            return knownCape != null && knownCape.isCustom();
        }
    }
}
