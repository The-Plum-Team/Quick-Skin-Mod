package com.quickskin.mod.forge;

import com.quickskin.mod.networking.LoaderNetwork;
import com.quickskin.mod.networking.PacketContext;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.event.EventNetworkChannel;
import org.apache.commons.lang3.tuple.Pair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Quick Skin's packets on Forge 1.20.1 when Architectury API is not installed.
 *
 * <p>Released versions send through Architectury, which carries every mod's packets in one Forge
 * event channel, {@code architectury:network}: each packet is the payload id followed by the
 * bytes, and the two sides tell each other which ids they receive under the id
 * {@code architectury:sync_ids}. This class owns that channel and speaks exactly that, so a
 * client or server with Architectury and an older Quick Skin still talks to this one (ADR 0020).
 * Forge allows one owner per channel name, so with Architectury installed Quick Skin goes on
 * sending through it instead ({@link ArchitecturyForgeNetwork}); only one of the two ever exists.
 *
 * <p>The sync exchange is Architectury's to the letter, its oddity included: the server sends the
 * ids it receives when a player logs in, and the client answers with the serverbound ids it
 * knows, not with the ones it receives. Quick Skin's channel evidence (the join-time probe and
 * the hello) was built on those lists and must go on seeing the same ones.
 */
public final class ForgeLoaderNetwork implements LoaderNetwork {
    private static final Logger LOGGER = LoggerFactory.getLogger("QuickSkin");
    private static final ResourceLocation CHANNEL_ID = new ResourceLocation("architectury", "network");
    static final ResourceLocation SYNC_IDS = new ResourceLocation("architectury", "sync_ids");

    private final EventNetworkChannel channel = NetworkRegistry.newEventChannel(
            CHANNEL_ID, () -> "1", version -> true, version -> true);
    /** What each side handles, by payload id. The packaged harness wraps entries of the client map. */
    final Map<ResourceLocation, Handler<FriendlyByteBuf>> serverbound = new ConcurrentHashMap<>();
    final Map<ResourceLocation, Handler<FriendlyByteBuf>> clientbound = new ConcurrentHashMap<>();
    /** The ids the connected server said it receives; client only. */
    final Set<ResourceLocation> serverReceivables = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Set<ResourceLocation>> clientReceivables = new ConcurrentHashMap<>();

    /** Must be built while the mod is constructed: Forge closes its channel registry afterwards. */
    public ForgeLoaderNetwork() {
        channel.addListener(event -> receive(event, NetworkEvent.ClientCustomPayloadEvent.class, serverbound));
        serverbound.put(SYNC_IDS, (buffer, context) -> {
            Set<ResourceLocation> receivables = clientReceivables.computeIfAbsent(
                    context.getPlayer().getUUID(), id -> ConcurrentHashMap.newKeySet());
            int size = buffer.readInt();
            receivables.clear();
            for (int i = 0; i < size; i++) {
                receivables.add(buffer.readResourceLocation());
            }
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                sendToPlayer(player, SYNC_IDS, syncList(serverbound));
            }
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) ->
                clientReceivables.remove(event.getEntity().getUUID()));
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ForgeClientNetwork.init(this);
        }
    }

    void listen(java.util.function.Consumer<NetworkEvent> listener) {
        channel.addListener(listener);
    }

    /** One packet of the shared channel: the id, then what its handler reads. */
    <T extends NetworkEvent> void receive(NetworkEvent event, Class<T> direction,
                                          Map<ResourceLocation, Handler<FriendlyByteBuf>> handlers) {
        if (event.getClass() != direction) {
            return;
        }
        NetworkEvent.Context source = event.getSource().get();
        if (source.getPacketHandled()) {
            return;
        }
        FriendlyByteBuf buffer = event.getPayload();
        if (buffer == null) {
            return;
        }
        ResourceLocation id = buffer.readResourceLocation();
        Handler<FriendlyByteBuf> handler = handlers.get(id);
        if (handler != null) {
            boolean toClient = direction == NetworkEvent.ServerCustomPayloadEvent.class;
            handler.handle(buffer, new PacketContext() {
                @Override
                public Player getPlayer() {
                    return toClient ? ForgeClientNetwork.player() : source.getSender();
                }

                @Override
                public void queue(Runnable task) {
                    source.enqueueWork(task);
                }
            });
        } else {
            // Another mod's packet for a peer that has Architectury; nothing here handles it
            LOGGER.debug("No handler for packet {} on the shared channel", id);
        }
        source.setPacketHandled(true);
    }

    static FriendlyByteBuf syncList(Map<ResourceLocation, ?> handlers) {
        List<ResourceLocation> ids = new ArrayList<>(handlers.keySet());
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeInt(ids.size());
        for (ResourceLocation id : ids) {
            buffer.writeResourceLocation(id);
        }
        return buffer;
    }

    static Packet<?> packet(NetworkDirection direction, ResourceLocation id, FriendlyByteBuf body) {
        FriendlyByteBuf framed = new FriendlyByteBuf(Unpooled.buffer());
        framed.writeResourceLocation(id);
        framed.writeBytes(body);
        return direction.buildPacket(Pair.of(framed, 0), CHANNEL_ID).getThis();
    }

    @Override
    public boolean isDedicatedServer() {
        return FMLEnvironment.dist.isDedicatedServer();
    }

    @Override
    public void registerServerbound(ResourceLocation channelId, Handler<FriendlyByteBuf> handler) {
        serverbound.put(channelId, handler);
    }

    @Override
    public void registerClientbound(ResourceLocation channelId, Handler<FriendlyByteBuf> handler) {
        clientbound.put(channelId, handler);
    }

    @Override
    public boolean canServerReceive(ResourceLocation channelId) {
        return serverReceivables.contains(channelId);
    }

    @Override
    public boolean canPlayerReceive(ServerPlayer player, ResourceLocation channelId) {
        Set<ResourceLocation> receivables = clientReceivables.get(player.getUUID());
        return receivables != null && receivables.contains(channelId);
    }

    @Override
    public void sendToServer(ResourceLocation channelId, FriendlyByteBuf buffer) {
        ForgeClientNetwork.sendToServer(channelId, buffer);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, ResourceLocation channelId, FriendlyByteBuf buffer) {
        player.connection.send(packet(NetworkDirection.PLAY_TO_CLIENT, channelId, buffer));
    }
}
