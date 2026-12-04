//? if <1.20.5 {
package com.quickskin.mod.fabric;

import com.quickskin.mod.networking.LoaderNetwork;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** The client half of {@link FabricLegacyLoaderNetwork}: classes a dedicated server does not have. */
@Environment(EnvType.CLIENT)
final class FabricLegacyClientNetwork {
    private FabricLegacyClientNetwork() {
    }

    static void receive(ResourceLocation channel, LoaderNetwork.Handler<FriendlyByteBuf> handler) {
        ClientPlayNetworking.registerGlobalReceiver(channel,
                (client, listener, buffer, responseSender) ->
                        handler.handle(buffer, FabricLegacyLoaderNetwork.context(client.player, client)));
    }

    static boolean canServerReceive(ResourceLocation channel) {
        return ClientPlayNetworking.canSend(channel);
    }

    static void sendToServer(ResourceLocation channel, FriendlyByteBuf buffer) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) {
            throw new IllegalStateException("Unable to send packet to the server while not in game!");
        }
        connection.send(ClientPlayNetworking.createC2SPacket(channel, buffer));
    }
}
//?}
