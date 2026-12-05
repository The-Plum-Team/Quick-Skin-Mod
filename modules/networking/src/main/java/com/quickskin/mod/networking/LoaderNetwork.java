package com.quickskin.mod.networking;

//? if >=1.20.5 {
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?} else {
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
//?}
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;

/**
 * The loader's custom-payload plumbing, as Quick Skin needs it: registering its payloads and
 * sending them. Each loader project installs its own implementation before the common
 * initialisation runs.
 *
 * <p>Whatever implements this must put on the wire exactly what released Quick Skin versions
 * put there, so that a client and a server of different versions keep talking
 * (docs/architecture/decisions/0020-own-the-loader-layer.md).
 */
public interface LoaderNetwork {

    /** Receives one decoded payload; may run off the game's thread (see {@link PacketContext}). */
    @FunctionalInterface
    interface Handler<T> {
        void handle(T payload, PacketContext context);
    }

    /** Whether this process is a dedicated server, which registers clientbound types itself. */
    boolean isDedicatedServer();

    //? if >=1.20.5 {
    <T extends CustomPacketPayload> void registerServerbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            Handler<T> handler);

    /** Client only: the type and what handles it. */
    <T extends CustomPacketPayload> void registerClientbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            Handler<T> handler);

    /** Dedicated server only: a clientbound type it sends and never receives. */
    <T extends CustomPacketPayload> void registerClientboundType(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec);

    boolean canServerReceive(CustomPacketPayload.Type<?> type);

    boolean canPlayerReceive(ServerPlayer player, CustomPacketPayload.Type<?> type);

    void sendToServer(CustomPacketPayload payload);

    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);
    //?} else {
    /** A legacy channel the server receives, and what handles its raw bytes. */
    void registerServerbound(ResourceLocation channel, Handler<FriendlyByteBuf> handler);

    /** Client only: a legacy channel and what handles its raw bytes. */
    void registerClientbound(ResourceLocation channel, Handler<FriendlyByteBuf> handler);

    /** Client only: whether the connected server registered a receiver for the channel. */
    boolean canServerReceive(ResourceLocation channel);

    boolean canPlayerReceive(ServerPlayer player, ResourceLocation channel);

    /** Client only. The buffer's readable bytes are the whole packet body. */
    void sendToServer(ResourceLocation channel, FriendlyByteBuf buffer);

    void sendToPlayer(ServerPlayer player, ResourceLocation channel, FriendlyByteBuf buffer);
    //?}

    /** The implementation the loader project installed. */
    static LoaderNetwork get() {
        LoaderNetwork installed = Holder.installed;
        if (installed == null) {
            throw new IllegalStateException("No loader network is installed: the loader project installs it first");
        }
        return installed;
    }

    /** Called once by the loader project, before {@code QuickSkin.init()}. */
    static void install(LoaderNetwork network) {
        Objects.requireNonNull(network, "network");
        if (Holder.installed != null) {
            throw new IllegalStateException("A loader network is already installed");
        }
        Holder.installed = network;
    }

    final class Holder {
        private static volatile LoaderNetwork installed;

        private Holder() {
        }
    }
}
