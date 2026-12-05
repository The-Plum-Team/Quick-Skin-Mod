//? if >=1.20.5 && <26.1 {
package com.quickskin.mod.networking;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Payload-era transport implementation. */
public final class PayloadNetworkTransport implements NetworkTransport {
    @Override
    public void init() {
        ModNetworking.init();
    }

    @Override
    public void initClient() {
        ClientNetworking.init();
    }

    @Override
    public boolean canServerReceive(CustomPacketPayload.Type<?> type) {
        return LoaderNetwork.get().canServerReceive(type);
    }

    @Override
    public boolean canPlayerReceive(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return LoaderNetwork.get().canPlayerReceive(player, type);
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        LoaderNetwork.get().sendToServer(payload);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        LoaderNetwork.get().sendToPlayer(player, payload);
    }
}
//?}
