package com.quickskin.mod.forge;

import com.quickskin.mod.event.ServerHooks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.server.ServerLifecycleHooks;

/**
 * Calls {@link ServerHooks} from Forge's own events, each at the event and priority that reached
 * Quick Skin before (ADR 0020).
 */
final class ForgeServerHooks {
    private ForgeServerHooks() {
    }

    static void bind() {
        IEventBus bus = MinecraftForge.EVENT_BUS;
        bus.addListener(EventPriority.HIGH, false, ServerStartingEvent.class,
                event -> ServerHooks.fire(ServerHooks.SERVER_STARTING, event.getServer()));
        bus.addListener(EventPriority.HIGH, false, ServerStoppingEvent.class,
                event -> ServerHooks.fire(ServerHooks.SERVER_STOPPING, event.getServer()));
        bus.addListener(EventPriority.HIGH, false, ServerStoppedEvent.class,
                event -> ServerHooks.fire(ServerHooks.SERVER_STOPPED, event.getServer()));
        bus.addListener(EventPriority.HIGH, false, TickEvent.ServerTickEvent.class, event -> {
            if (event.phase == TickEvent.Phase.END) {
                ServerHooks.fire(ServerHooks.SERVER_TICK_END, ServerLifecycleHooks.getCurrentServer());
            }
        });
        bus.addListener(EventPriority.HIGH, false, RegisterCommandsEvent.class,
                event -> ServerHooks.registerCommands(
                        event.getDispatcher(), event.getBuildContext(), event.getCommandSelection()));
        bus.addListener(EventPriority.HIGH, false, PlayerEvent.PlayerLoggedInEvent.class,
                event -> ServerHooks.fire(ServerHooks.PLAYER_JOIN, (ServerPlayer) event.getEntity()));
        bus.addListener(EventPriority.HIGH, false, PlayerEvent.PlayerLoggedOutEvent.class,
                event -> ServerHooks.fire(ServerHooks.PLAYER_QUIT, (ServerPlayer) event.getEntity()));
        bus.addListener(EventPriority.HIGH, false, PlayerEvent.PlayerRespawnEvent.class,
                event -> ServerHooks.fire(ServerHooks.PLAYER_RESPAWN, (ServerPlayer) event.getEntity()));
        bus.addListener(EventPriority.HIGH, false, PlayerEvent.PlayerChangedDimensionEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                ServerHooks.fire(ServerHooks.PLAYER_CHANGED_DIMENSION, player);
            }
        });
    }
}
