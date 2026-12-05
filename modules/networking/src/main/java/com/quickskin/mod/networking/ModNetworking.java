package com.quickskin.mod.networking;

import com.quickskin.mod.networking.payloads.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Central networking registry for QuickSkin
 * Registers all packet payloads used by the mod with the loader
 */
//? if <26.1 {
public class ModNetworking {
//?} else {
public class ModNetworking implements NetworkTransport {
//?}

    /**
     * Initializes networking (registers payload types and server-side receivers)
     * Called from QuickSkin.init() on both client and server
     */
    //? if >=26.1 {
    @Override
    //?}
    //? if <26.1 {
    public static void init() {
    //?} else {
    public void init() {
    //?}
        // Register C2S (Client to Server) payload receivers
        LoaderNetwork network = LoaderNetwork.get();
        network.registerServerbound(UploadTexturePayload.TYPE,
                UploadTexturePayload.CODEC,
                ServerNetworkHandler::handleUploadTexture
        );

        network.registerServerbound(UpdateAppearancePayload.TYPE,
                UpdateAppearancePayload.CODEC,
                ServerNetworkHandler::handleUpdateAppearance
        );

        network.registerServerbound(RequestTexturePayload.TYPE,
                RequestTexturePayload.CODEC,
                ServerNetworkHandler::handleRequestTexture
        );

        network.registerServerbound(RequestAppearanceSnapshotPayload.TYPE,
                RequestAppearanceSnapshotPayload.CODEC,
                ServerNetworkHandler::handleRequestAppearanceSnapshot
        );

        network.registerServerbound(TextureChunkPayload.TYPE,
                TextureChunkPayload.CODEC,
                ServerNetworkHandler::handleTextureChunk
        );

        network.registerServerbound(UploadAnimationMetadataPayload.TYPE,
                UploadAnimationMetadataPayload.CODEC,
                ServerNetworkHandler::handleUploadAnimationMetadata
        );

        network.registerServerbound(UpdateServerConfigPayload.TYPE,
                UpdateServerConfigPayload.CODEC,
                ServerNetworkHandler::handleUpdateServerConfig
        );

        network.registerServerbound(ProtocolHelloPayload.TYPE,
                ProtocolHelloPayload.CODEC, ServerNetworkHandler::handleProtocolHello);
        network.registerServerbound(UpdateAppearanceV2Payload.TYPE,
                UpdateAppearanceV2Payload.CODEC, ServerNetworkHandler::handleUpdateAppearanceV2);
        network.registerServerbound(RequestTextureV2Payload.TYPE,
                RequestTextureV2Payload.CODEC, ServerNetworkHandler::handleRequestTextureV2);
        network.registerServerbound(TextureChunkV2Payload.TYPE,
                TextureChunkV2Payload.CODEC, ServerNetworkHandler::handleTextureChunkV2);
        network.registerServerbound(UploadAnimationMetadataV2Payload.TYPE,
                UploadAnimationMetadataV2Payload.CODEC,
                ServerNetworkHandler::handleUploadAnimationMetadataV2);
        network.registerServerbound(AccountSkinChangedPayload.TYPE,
                AccountSkinChangedPayload.CODEC, ServerNetworkHandler::handleAccountSkinChanged);
        network.registerServerbound(SetNicknamePayload.TYPE,
                SetNicknamePayload.CODEC, ServerNetworkHandler::handleSetNickname);
        network.registerServerbound(ArmorVisibilityPayload.TYPE,
                ArmorVisibilityPayload.CODEC, ServerNetworkHandler::handleArmorVisibility);
        network.registerServerbound(SkinAdminPayload.TYPE,
                SkinAdminPayload.CODEC, ServerNetworkHandler::handleSkinAdmin);
        network.registerServerbound(UpdateAppearanceElytraPayload.TYPE,
                UpdateAppearanceElytraPayload.CODEC, ServerNetworkHandler::handleUpdateAppearanceElytra);
        network.registerServerbound(ImmersivePosePayload.TYPE,
                ImmersivePosePayload.CODEC, ServerNetworkHandler::handleImmersivePose);

        // Register S2C (Server to Client) payload types ONLY on servers (not clients)
        // On clients, ClientNetworking.registerReceiver() handles both type and handler registration
        // This prevents duplicate registration errors on clients
        if (network.isDedicatedServer()) {
            // We're on a dedicated server
            network.registerClientboundType(SyncAppearancePayload.TYPE, SyncAppearancePayload.CODEC);
            network.registerClientboundType(SendTexturePayload.TYPE, SendTexturePayload.CODEC);
            network.registerClientboundType(SendTextureChunkPayload.TYPE, SendTextureChunkPayload.CODEC);
            network.registerClientboundType(SendAnimationMetadataPayload.TYPE, SendAnimationMetadataPayload.CODEC);
            network.registerClientboundType(SyncServerConfigPayload.TYPE, SyncServerConfigPayload.CODEC);
            network.registerClientboundType(CooldownUpdatePayload.TYPE, CooldownUpdatePayload.CODEC);
            network.registerClientboundType(
                    AppearanceSnapshotCompletePayload.TYPE,
                    AppearanceSnapshotCompletePayload.CODEC);
            network.registerClientboundType(ProtocolAckPayload.TYPE, ProtocolAckPayload.CODEC);
            network.registerClientboundType(SyncAppearanceV2Payload.TYPE, SyncAppearanceV2Payload.CODEC);
            network.registerClientboundType(SendTextureV2Payload.TYPE, SendTextureV2Payload.CODEC);
            network.registerClientboundType(
                    SendTextureChunkV2Payload.TYPE, SendTextureChunkV2Payload.CODEC);
            network.registerClientboundType(
                    SendAnimationMetadataV2Payload.TYPE, SendAnimationMetadataV2Payload.CODEC);
            network.registerClientboundType(
                    NicknameResultPayload.TYPE, NicknameResultPayload.CODEC);
            network.registerClientboundType(
                    SyncNicknamesPayload.TYPE, SyncNicknamesPayload.CODEC);
            network.registerClientboundType(
                    AssignedSkinPayload.TYPE, AssignedSkinPayload.CODEC);
            network.registerClientboundType(
                    SkinAdminResultPayload.TYPE, SkinAdminResultPayload.CODEC);
            network.registerClientboundType(
                    SkinAdminStatePayload.TYPE, SkinAdminStatePayload.CODEC);
            network.registerClientboundType(
                    SyncAppearanceElytraPayload.TYPE, SyncAppearanceElytraPayload.CODEC);
            network.registerClientboundType(
                    SyncImmersivePosePayload.TYPE, SyncImmersivePosePayload.CODEC);
        }
    }

    //? if >=26.1 {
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
    //?}
}
