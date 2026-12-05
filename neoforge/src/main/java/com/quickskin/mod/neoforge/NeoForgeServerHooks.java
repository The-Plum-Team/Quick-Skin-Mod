package com.quickskin.mod.neoforge;

import com.quickskin.mod.event.ServerHooks;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Calls {@link ServerHooks} from NeoForge's own events, each at the event and priority that
 * reached Quick Skin before (ADR 0020).
 */
final class NeoForgeServerHooks {
    private NeoForgeServerHooks() {
    }

    static void bind() {
        IEventBus bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.HIGH, false, ServerStartingEvent.class,
                event -> ServerHooks.fire(ServerHooks.SERVER_STARTING, event.getServer()));
        bus.addListener(EventPriority.HIGH, false, ServerStoppingEvent.class,
                event -> ServerHooks.fire(ServerHooks.SERVER_STOPPING, event.getServer()));
        bus.addListener(EventPriority.HIGH, false, ServerStoppedEvent.class,
                event -> ServerHooks.fire(ServerHooks.SERVER_STOPPED, event.getServer()));
        bus.addListener(EventPriority.HIGH, false, ServerTickEvent.Post.class,
                event -> ServerHooks.fire(ServerHooks.SERVER_TICK_END, ServerLifecycleHooks.getCurrentServer()));
        bus.addListener(EventPriority.HIGH, false, RegisterCommandsEvent.class,
                event -> ServerHooks.registerCommands(
                        event.getDispatcher(), event.getBuildContext(), event.getCommandSelection()));
        bus.addListener(EventPriority.HIGH, false, PlayerEvent.PlayerLoggedInEvent.class,
                event -> ServerHooks.fire(ServerHooks.PLAYER_JOIN, (ServerPlayer) event.getEntity()));
        bus.addListener(EventPriority.HIGH, false, PlayerEvent.PlayerLoggedOutEvent.class,
                event -> ServerHooks.fire(ServerHooks.PLAYER_QUIT, (ServerPlayer) event.getEntity()));
        bus.addListener(EventPriority.HIGH, false, PlayerEvent.PlayerChangedDimensionEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                ServerHooks.fire(ServerHooks.PLAYER_CHANGED_DIMENSION, player);
            }
        });
    }
}
