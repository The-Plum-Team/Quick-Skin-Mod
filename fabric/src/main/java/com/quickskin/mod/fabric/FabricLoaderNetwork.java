//? if >=1.20.5 {
package com.quickskin.mod.fabric;

import com.quickskin.mod.networking.LoaderNetwork;
import com.quickskin.mod.networking.PacketContext;
import com.quickskin.mod.networking.WireFraming;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.concurrent.Executor;

/**
 * Quick Skin's payloads on Fabric, through Fabric API's own networking: one channel per payload
 * id, each body framed as released versions framed it ({@link WireFraming}).
 */
public final class FabricLoaderNetwork implements LoaderNetwork {

    @Override
    public boolean isDedicatedServer() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER;
    }

    @Override
    public <T extends CustomPacketPayload> void registerServerbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            Handler<T> handler) {
        //? if <26.1 {
        PayloadTypeRegistry.playC2S().register(type, WireFraming.framed(codec));
        //?} else {
        PayloadTypeRegistry.serverboundPlay().register(type, WireFraming.framed(codec));
        //?}
        ServerPlayNetworking.registerGlobalReceiver(type, (payload, fabricContext) -> {
            ServerPlayer player = fabricContext.player();
            handler.handle(payload, context(player, player.level().getServer()));
        });
    }

    @Override
    public <T extends CustomPacketPayload> void registerClientbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            Handler<T> handler) {
        //? if <26.1 {
        PayloadTypeRegistry.playS2C().register(type, WireFraming.framed(codec));
        //?} else {
        PayloadTypeRegistry.clientboundPlay().register(type, WireFraming.framed(codec));
        //?}
        FabricClientNetwork.receive(type, handler);
    }

    @Override
    public <T extends CustomPacketPayload> void registerClientboundType(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        //? if <26.1 {
        PayloadTypeRegistry.playS2C().register(type, WireFraming.framed(codec));
        //?} else {
        PayloadTypeRegistry.clientboundPlay().register(type, WireFraming.framed(codec));
        //?}
    }

    @Override
    public boolean canServerReceive(CustomPacketPayload.Type<?> type) {
        return FabricClientNetwork.canServerReceive(type);
    }

    @Override
    public boolean canPlayerReceive(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return ServerPlayNetworking.canSend(player, type.id());
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        FabricClientNetwork.sendToServer(payload);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        //? if <26.1 {
        player.connection.send(ServerPlayNetworking.createS2CPacket(payload));
        //?} else {
        player.connection.send(ServerPlayNetworking.createClientboundPacket(payload));
        //?}
    }

    static PacketContext context(Player player, Executor gameThread) {
        return new PacketContext() {
            @Override
            public Player getPlayer() {
                return player;
            }

            @Override
            public void queue(Runnable task) {
                gameThread.execute(task);
            }
        };
    }
}
//?}
