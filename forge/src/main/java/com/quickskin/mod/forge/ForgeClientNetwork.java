package com.quickskin.mod.forge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

/** The client half of {@link ForgeLoaderNetwork}: classes a dedicated server does not have. */
final class ForgeClientNetwork {
    private ForgeClientNetwork() {
    }

    static void init(ForgeLoaderNetwork network) {
        network.listen(event -> network.receive(
                event, NetworkEvent.ServerCustomPayloadEvent.class, network.clientbound));
        // The server's list arrives after the join; the answer goes back from the client thread
        network.clientbound.put(ForgeLoaderNetwork.SYNC_IDS, (buffer, context) -> {
            int size = buffer.readInt();
            network.serverReceivables.clear();
            for (int i = 0; i < size; i++) {
                network.serverReceivables.add(buffer.readResourceLocation());
            }
            context.queue(() -> sendToServer(
                    ForgeLoaderNetwork.SYNC_IDS, ForgeLoaderNetwork.syncList(network.serverbound)));
        });
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) ->
                network.serverReceivables.clear());
    }

    static Player player() {
        return Minecraft.getInstance().player;
    }

    static void sendToServer(ResourceLocation channelId, FriendlyByteBuf buffer) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) {
            throw new IllegalStateException("Unable to send packet to the server while not in game!");
        }
        connection.send(ForgeLoaderNetwork.packet(NetworkDirection.PLAY_TO_SERVER, channelId, buffer));
    }
}
