//? if <1.20.5 {
package com.quickskin.mod.fabric;

import com.quickskin.mod.networking.LoaderNetwork;
import com.quickskin.mod.networking.PacketContext;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.concurrent.Executor;

/**
 * Quick Skin's packets on Fabric before Minecraft 1.20.5, through Fabric API's own networking:
 * one channel per id carrying the buffer as it is, which is what released versions put on the
 * wire (ADR 0020).
 */
public final class FabricLegacyLoaderNetwork implements LoaderNetwork {
    @Override
    public boolean isDedicatedServer() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER;
    }

    @Override
    public void registerServerbound(ResourceLocation channel, Handler<FriendlyByteBuf> handler) {
        ServerPlayNetworking.registerGlobalReceiver(channel,
                (server, player, listener, buffer, responseSender) ->
                        handler.handle(buffer, context(player, server)));
    }

    @Override
    public void registerClientbound(ResourceLocation channel, Handler<FriendlyByteBuf> handler) {
        FabricLegacyClientNetwork.receive(channel, handler);
    }

    @Override
    public boolean canServerReceive(ResourceLocation channel) {
        return FabricLegacyClientNetwork.canServerReceive(channel);
    }

    @Override
    public boolean canPlayerReceive(ServerPlayer player, ResourceLocation channel) {
        return ServerPlayNetworking.canSend(player, channel);
    }

    @Override
    public void sendToServer(ResourceLocation channel, FriendlyByteBuf buffer) {
        FabricLegacyClientNetwork.sendToServer(channel, buffer);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, ResourceLocation channel, FriendlyByteBuf buffer) {
        player.connection.send(ServerPlayNetworking.createS2CPacket(channel, buffer));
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
