package com.quickskin.mod.neoforge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;

/** The client half of {@link NeoForgeLoaderNetwork}: classes a dedicated server does not have. */
final class NeoForgeClientNetwork {
    private NeoForgeClientNetwork() {
    }

    static Player localPlayer() {
        return Minecraft.getInstance().player;
    }

    static boolean canServerReceive(CustomPacketPayload.Type<?> type) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        return connection != null && connection.hasChannel(type.id());
    }

    static void sendToServer(CustomPacketPayload payload) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection != null) {
            connection.send(new ServerboundCustomPayloadPacket(payload));
        }
    }
}
