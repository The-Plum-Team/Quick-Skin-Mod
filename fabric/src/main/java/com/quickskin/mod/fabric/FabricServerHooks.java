package com.quickskin.mod.fabric;

import com.quickskin.mod.event.ServerHooks;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/**
 * Calls {@link ServerHooks} on Fabric: from Fabric API's events where it has one at the same
 * point, and from the mixins of {@code com.quickskin.mod.fabric.mixin} for the server start and
 * the players, which Fabric API reports at other moments (ADR 0020).
 */
final class FabricServerHooks {
    private FabricServerHooks() {
    }

    static void bind() {
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> ServerHooks.fire(ServerHooks.SERVER_STOPPING, server));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ServerHooks.fire(ServerHooks.SERVER_STOPPED, server));
        ServerTickEvents.END_SERVER_TICK.register(server -> ServerHooks.fire(ServerHooks.SERVER_TICK_END, server));
        CommandRegistrationCallback.EVENT.register(ServerHooks::registerCommands);
    }
}
