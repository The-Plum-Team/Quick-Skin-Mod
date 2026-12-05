package com.quickskin.mod.neoforge;

import com.quickskin.mod.networking.LoaderNetwork;
import com.quickskin.mod.networking.PacketContext;
import com.quickskin.mod.networking.WireFraming;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Quick Skin's payloads on NeoForge, through NeoForge's own payload registry: one optional
 * channel per payload id, each body framed as released versions framed it ({@link WireFraming}).
 *
 * <p>NeoForge takes registrations only while it posts {@link RegisterPayloadHandlersEvent}, at the
 * end of mod loading, so what the common and client initialisation register is kept until then.
 */
public final class NeoForgeLoaderNetwork implements LoaderNetwork {
    private final List<Consumer<RegisterPayloadHandlersEvent>> registrations = new ArrayList<>();
    private boolean registryClosed;

    private final boolean dedicatedServer;

    public NeoForgeLoaderNetwork(IEventBus modEventBus, Dist dist) {
        dedicatedServer = dist.isDedicatedServer();
        modEventBus.addListener(RegisterPayloadHandlersEvent.class, this::registerAll);
    }

    private synchronized void registerAll(RegisterPayloadHandlersEvent event) {
        registryClosed = true;
        for (Consumer<RegisterPayloadHandlersEvent> registration : registrations) {
            registration.accept(event);
        }
    }

    private synchronized void keep(Consumer<RegisterPayloadHandlersEvent> registration) {
        if (registryClosed) {
            throw new IllegalStateException(
                    "A Quick Skin payload was registered after NeoForge closed its payload registry");
        }
        registrations.add(registration);
    }

    /**
     * The registrar released versions registered through. Its argument is NeoForge's channel
     * version, and those versions passed the payload id's namespace there: a NeoForge peer agrees
     * on an optional channel only at the same version, so it stays.
     */
    private static PayloadRegistrar registrar(RegisterPayloadHandlersEvent event, CustomPacketPayload.Type<?> type) {
        return event.registrar(type.id().getNamespace()).optional();
    }

    @Override
    public boolean isDedicatedServer() {
        return dedicatedServer;
    }

    @Override
    public <T extends CustomPacketPayload> void registerServerbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            Handler<T> handler) {
        keep(event -> registrar(event, type).playToServer(type, WireFraming.framed(codec),
                (payload, context) -> handler.handle(payload, serverContext(context))));
    }

    @Override
    public <T extends CustomPacketPayload> void registerClientbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            Handler<T> handler) {
        keep(event -> registrar(event, type).playToClient(type, WireFraming.framed(codec),
                (payload, context) -> handler.handle(payload, clientContext(context))));
    }

    @Override
    public <T extends CustomPacketPayload> void registerClientboundType(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        keep(event -> registrar(event, type).playToClient(type, WireFraming.framed(codec),
                (payload, context) -> {
                }));
    }

    @Override
    public boolean canServerReceive(CustomPacketPayload.Type<?> type) {
        return NeoForgeClientNetwork.canServerReceive(type);
    }

    @Override
    public boolean canPlayerReceive(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return player.connection.hasChannel(type.id());
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        NeoForgeClientNetwork.sendToServer(payload);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        player.connection.send(new ClientboundCustomPayloadPacket(payload));
    }

    private static PacketContext serverContext(IPayloadContext context) {
        return new PacketContext() {
            @Override
            public Player getPlayer() {
                return context.player();
            }

            @Override
            public void queue(Runnable task) {
                context.enqueueWork(task);
            }
        };
    }

    private static PacketContext clientContext(IPayloadContext context) {
        return new PacketContext() {
            @Override
            public Player getPlayer() {
                return NeoForgeClientNetwork.localPlayer();
            }

            @Override
            public void queue(Runnable task) {
                context.enqueueWork(task);
            }
        };
    }
}
