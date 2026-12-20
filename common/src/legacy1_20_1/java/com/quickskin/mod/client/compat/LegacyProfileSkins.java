package com.quickskin.mod.client.compat;

import com.mojang.authlib.GameProfile;
import com.quickskin.mod.client.services.PlayerAppearanceService;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** A synchronous renderer may reuse a resolved texture, never an identity inferred from a name. */
public final class LegacyProfileSkins {
    private LegacyProfileSkins() {}

    /** One reference per placed head, replaced or cleared each time its owner changes. */
    public interface SuppliedOwner {
        @Nullable GameProfile quickskin$suppliedOwner();
    }

    @Nullable
    public static ResourceLocation texture(@Nullable GameProfile profile) {
        if (profile == null || profile.getId() == null) return null;
        var id = profile.getId();
        if (id.getMostSignificantBits() == 0L && id.getLeastSignificantBits() == 0L) return null;
        var service = PlayerAppearanceService.getInstance();
        if (service == null || !service.hasActiveSkin(id)) return null;
        return service.getSkinLocation(id);
    }
}
