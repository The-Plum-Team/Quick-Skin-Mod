package com.quickskin.mod.client.hooks;

import net.minecraft.client.KeyMapping;
import net.minecraft.server.packs.resources.PreparableReloadListener;

import java.util.Objects;

/**
 * What the loader does for Quick Skin's client besides networking: it registers key mappings and
 * reload listeners, and makes its own events call {@link ClientHooks}. Each loader project
 * installs its implementation before anything of the client is built
 * (docs/architecture/decisions/0020-own-the-loader-layer.md).
 */
public interface ClientLoader {
    /** Before the game reads its saved controls, so the key keeps its binding. */
    void registerKeyMapping(KeyMapping key);

    /** A listener of client resource reloads, named {@code namespace:path}. */
    void registerReloadListener(String namespace, String path, PreparableReloadListener listener);

    /** Makes the loader's events call {@link ClientHooks}. Called once, from the client's initialisation. */
    void bindHooks();

    /** The implementation the loader project installed. */
    static ClientLoader get() {
        ClientLoader installed = Holder.installed;
        if (installed == null) {
            throw new IllegalStateException("No client loader is installed: the loader project installs it first");
        }
        return installed;
    }

    /** Called once by the loader project, before Quick Skin's keys are created. */
    static void install(ClientLoader loader) {
        Objects.requireNonNull(loader, "loader");
        if (Holder.installed != null) {
            throw new IllegalStateException("A client loader is already installed");
        }
        Holder.installed = loader;
    }

    final class Holder {
        private static volatile ClientLoader installed;

        private Holder() {
        }
    }
}
