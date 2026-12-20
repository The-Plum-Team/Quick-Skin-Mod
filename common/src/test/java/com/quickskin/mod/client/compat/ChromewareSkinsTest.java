package com.quickskin.mod.client.compat;

import com.mojang.authlib.GameProfile;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ChromewareSkinsTest {
    private static final UUID CONTROLLER = offline("Alice");
    private static final UUID HOST = offline("Bob");
    private static final UUID OBSERVER = offline("Charlie");
    private static final UUID OTHER = UUID.fromString("43d657ae-315a-4928-a027-99baa302e088");

    @AfterEach
    void disconnect() {
        ChromewareSkins.use(Map::of);
    }

    @Test
    void withoutChromewareOrALookTheWearerKeepsTheirOwnSkin() {
        assertSame(CONTROLLER, ChromewareSkins.owner(CONTROLLER));
        assertNull(ChromewareSkins.body(CONTROLLER));
    }

    @Test
    void resolvesTheBodyOnceForEachWearerIncludingReciprocalSwaps() {
        var host = new GameProfile(HOST, "Bob");
        ChromewareSkins.use(() -> Map.of(CONTROLLER, host, HOST, new GameProfile(CONTROLLER, "Alice")));

        assertSame(host, ChromewareSkins.body(CONTROLLER));
        assertEquals(HOST, ChromewareSkins.owner(CONTROLLER));
        assertEquals(CONTROLLER, ChromewareSkins.owner(HOST));
        assertSame(OBSERVER, ChromewareSkins.owner(OBSERVER));
    }

    @Test
    void followsNewPacketsAndLogoutWithoutKeepingANameOrProfile() {
        var current = new AtomicReference<Map<UUID, GameProfile>>(Map.of());
        ChromewareSkins.use(current::get);

        current.set(Map.of(CONTROLLER, new GameProfile(HOST, "Bob")));
        assertEquals(HOST, ChromewareSkins.owner(CONTROLLER));

        // A different UUID can have the same name on another server. Never infer an offline UUID.
        current.set(Map.of(CONTROLLER, new GameProfile(OTHER, "Bob")));
        assertEquals(OTHER, ChromewareSkins.owner(CONTROLLER));

        current.set(Map.of());
        assertNull(ChromewareSkins.body(CONTROLLER));
        assertEquals(CONTROLLER, ChromewareSkins.owner(CONTROLLER));
    }

    private static UUID offline(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }
}
