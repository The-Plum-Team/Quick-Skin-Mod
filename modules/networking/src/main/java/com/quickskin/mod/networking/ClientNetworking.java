package com.quickskin.mod.networking;

//? if >=1.20.5 {
import com.quickskin.mod.networking.payloads.*;
//?}
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Client-side networking initialization
 * Registers client-side packet receivers (S2C) with the loader
 */
@Environment(EnvType.CLIENT)
public class ClientNetworking {

    /**
     * Initializes client-side networking (registers S2C receivers and C2S payload types)
     * Called from QuickSkinClient.init() only on client
     */
    public static void init() {
        // Register S2C (Server to Client) payload receivers
        LoaderNetwork network = LoaderNetwork.get();
        network.registerClientbound(//? if <1.20.5 {
            ModNetworking.SYNC_APPEARANCE,
            //?} else {
            SyncAppearancePayload.TYPE,
            SyncAppearancePayload.CODEC,
            //?}
            ClientNetworkHandler::handleSyncAppearance
        );

        network.registerClientbound(//? if <1.20.5 {
            ModNetworking.SEND_TEXTURE,
            //?} else {
            SendTexturePayload.TYPE,
            SendTexturePayload.CODEC,
            //?}
            ClientNetworkHandler::handleSendTexture
        );

        network.registerClientbound(//? if <1.20.5 {
            ModNetworking.SEND_TEXTURE_CHUNK,
            //?} else {
            SendTextureChunkPayload.TYPE,
            SendTextureChunkPayload.CODEC,
            //?}
            ClientNetworkHandler::handleSendTextureChunk
        );

        network.registerClientbound(//? if <1.20.5 {
            ModNetworking.SEND_ANIMATION_METADATA,
            //?} else {
            SendAnimationMetadataPayload.TYPE,
            SendAnimationMetadataPayload.CODEC,
            //?}
            ClientNetworkHandler::handleSendAnimationMetadata
        );

        network.registerClientbound(//? if <1.20.5 {
            ModNetworking.SYNC_SERVER_CONFIG,
            //?} else {
            SyncServerConfigPayload.TYPE,
            SyncServerConfigPayload.CODEC,
            //?}
            ClientNetworkHandler::handleSyncServerConfig
        );

        network.registerClientbound(//? if <1.20.5 {
            ModNetworking.COOLDOWN_UPDATE,
            //?} else {
            CooldownUpdatePayload.TYPE,
            CooldownUpdatePayload.CODEC,
            //?}
            ClientNetworkHandler::handleCooldownUpdate
        );

        network.registerClientbound(//? if <1.20.5 {
            ModNetworking.APPEARANCE_SNAPSHOT_COMPLETE,
            //?} else {
            AppearanceSnapshotCompletePayload.TYPE,
            AppearanceSnapshotCompletePayload.CODEC,
            //?}
            ClientNetworkHandler::handleAppearanceSnapshotComplete
        );

        //? if >=1.20.5 {
        network.registerClientbound(ProtocolAckPayload.TYPE,
                ProtocolAckPayload.CODEC, ClientNetworkHandler::handleProtocolAck);
        network.registerClientbound(SyncAppearanceV2Payload.TYPE,
                SyncAppearanceV2Payload.CODEC, ClientNetworkHandler::handleSyncAppearanceV2);
        network.registerClientbound(SendTextureV2Payload.TYPE,
                SendTextureV2Payload.CODEC, ClientNetworkHandler::handleSendTextureV2);
        network.registerClientbound(SendTextureChunkV2Payload.TYPE,
                SendTextureChunkV2Payload.CODEC, ClientNetworkHandler::handleSendTextureChunkV2);
        network.registerClientbound(SendAnimationMetadataV2Payload.TYPE,
                SendAnimationMetadataV2Payload.CODEC,
                ClientNetworkHandler::handleSendAnimationMetadataV2);
        network.registerClientbound(NicknameResultPayload.TYPE,
                NicknameResultPayload.CODEC, ClientNetworkHandler::handleNicknameResult);
        network.registerClientbound(SyncNicknamesPayload.TYPE,
                SyncNicknamesPayload.CODEC, ClientNetworkHandler::handleSyncNicknames);
        network.registerClientbound(AssignedSkinPayload.TYPE,
                AssignedSkinPayload.CODEC, ClientNetworkHandler::handleAssignedSkin);
        network.registerClientbound(SkinAdminResultPayload.TYPE,
                SkinAdminResultPayload.CODEC, ClientNetworkHandler::handleSkinAdminResult);
        network.registerClientbound(SkinAdminStatePayload.TYPE,
                SkinAdminStatePayload.CODEC, ClientNetworkHandler::handleSkinAdminState);
        network.registerClientbound(SyncAppearanceElytraPayload.TYPE,
                SyncAppearanceElytraPayload.CODEC, ClientNetworkHandler::handleSyncAppearanceElytra);
        network.registerClientbound(SyncImmersivePosePayload.TYPE,
                SyncImmersivePosePayload.CODEC, ClientNetworkHandler::handleSyncImmersivePose);
        //?}

    }
}
