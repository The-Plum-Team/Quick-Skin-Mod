package com.quickskin.mod.client.compat;

import com.mojang.authlib.GameProfile;

import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** A read-only view of the bodies Chromeware currently shows on this client. */
public final class ChromewareSkins {
    private static volatile Supplier<Map<UUID, GameProfile>> looks = Map::of;

    private ChromewareSkins() {}

    /** Keep the lookup, never a packet or a profile. Chromeware replaces the map on logout too. */
    public static void use(Supplier<Map<UUID, GameProfile>> currentLooks) {
        looks = currentLooks;
    }

    /** The server has already resolved swaps. Following a second edge would undo a two-way swap. */
    public static GameProfile body(UUID wearer) {
        return looks.get().get(wearer);
    }

    /** Only the rendered skin and arm width use this UUID. */
    public static UUID owner(UUID wearer) {
        GameProfile body = body(wearer);
        if (body == null) return wearer;
        //? if <1.21.9 {
        UUID id = body.getId();
        //?} else {
        UUID id = body.id();
        //?}
        return id != null ? id : wearer;
    }
}
