package com.quickskin.mod.forge;

import com.quickskin.mod.networking.LoaderNetwork;
import com.quickskin.mod.networking.PacketContext;
import dev.architectury.networking.NetworkManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.loading.FMLEnvironment;

/**
 * Quick Skin's packets on Forge 1.20.1 when Architectury API is installed for another mod: it owns
 * the channel Quick Skin's packets travel in ({@link ForgeLoaderNetwork} says why), so they go
 * through it, as they always have. This is the only class of Quick Skin that touches
 * Architectury, and it is loaded only then.
 */
final class ArchitecturyForgeNetwork implements LoaderNetwork {
    private static PacketContext adapt(NetworkManager.PacketContext context) {
        return new PacketContext() {
            @Override
            public Player getPlayer() {
                return context.getPlayer();
            }

            @Override
            public void queue(Runnable task) {
                context.queue(task);
            }
        };
    }

    @Override
    public boolean isDedicatedServer() {
        return FMLEnvironment.dist.isDedicatedServer();
    }

    @Override
    public void registerServerbound(ResourceLocation channel, Handler<FriendlyByteBuf> handler) {
        NetworkManager.registerReceiver(NetworkManager.c2s(), channel,
                (buffer, context) -> handler.handle(buffer, adapt(context)));
    }

    @Override
    public void registerClientbound(ResourceLocation channel, Handler<FriendlyByteBuf> handler) {
        NetworkManager.registerReceiver(NetworkManager.s2c(), channel,
                (buffer, context) -> handler.handle(buffer, adapt(context)));
    }

    @Override
    public boolean canServerReceive(ResourceLocation channel) {
        return NetworkManager.canServerReceive(channel);
    }

    @Override
    public boolean canPlayerReceive(ServerPlayer player, ResourceLocation channel) {
        return NetworkManager.canPlayerReceive(player, channel);
    }

    @Override
    public void sendToServer(ResourceLocation channel, FriendlyByteBuf buffer) {
        NetworkManager.sendToServer(channel, buffer);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, ResourceLocation channel, FriendlyByteBuf buffer) {
        NetworkManager.sendToPlayer(player, channel, buffer);
    }
}
