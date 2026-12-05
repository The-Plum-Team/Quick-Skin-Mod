//? if >=1.20.5 {
package com.quickskin.mod.fabric;

import com.quickskin.mod.networking.LoaderNetwork;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The client half of {@link FabricLoaderNetwork}: classes a dedicated server does not have. */
@Environment(EnvType.CLIENT)
final class FabricClientNetwork {
    private FabricClientNetwork() {
    }

    static <T extends CustomPacketPayload> void receive(
            CustomPacketPayload.Type<T> type, LoaderNetwork.Handler<T> handler) {
        ClientPlayNetworking.registerGlobalReceiver(type, (payload, fabricContext) ->
                handler.handle(payload,
                        FabricLoaderNetwork.context(fabricContext.player(), fabricContext.client())));
    }

    static boolean canServerReceive(CustomPacketPayload.Type<?> type) {
        return ClientPlayNetworking.canSend(type.id());
    }

    static void sendToServer(CustomPacketPayload payload) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection != null) {
            //? if <26.1 {
            connection.send(ClientPlayNetworking.createC2SPacket(payload));
            //?} else {
            connection.send(ClientPlayNetworking.createServerboundPacket(payload));
            //?}
        }
    }
}
//?}
