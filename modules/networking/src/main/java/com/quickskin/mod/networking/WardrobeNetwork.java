package com.quickskin.mod.networking;

import net.minecraft.network.FriendlyByteBuf;
//? if <1.20.5 {
import io.netty.buffer.Unpooled;
//?} else {
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?}
//? if <1.21.11 {
import net.minecraft.resources.ResourceLocation;
//?} else {
import net.minecraft.resources.Identifier;
//?}
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.util.function.Consumer;

/** Optional channels. Only the server can send stacks. The empty key asks for initial state. */
public final class WardrobeNetwork {
    private WardrobeNetwork() {}

    //? if <1.20.5 {
    private static final ResourceLocation MOVE = new ResourceLocation("quickskin", "wardrobe_move");
    private static final ResourceLocation STATE = new ResourceLocation("quickskin", "wardrobe_state");
    //?} else {
    private record Move(String key, int index, String expected) implements CustomPacketPayload {
        static final Type<Move> TYPE = new Type<>(
                //? if <1.21 {
                new ResourceLocation("quickskin", "wardrobe_move")
                //?} else if <1.21.11 {
                ResourceLocation.fromNamespaceAndPath("quickskin", "wardrobe_move")
                //?} else {
                Identifier.fromNamespaceAndPath("quickskin", "wardrobe_move")
                //?}
        );
        static final StreamCodec<RegistryFriendlyByteBuf, Move> CODEC = StreamCodec.of(
                (buf, move) -> writeMove(buf, move.key, move.index, move.expected),
                buf -> new Move(buf.readUtf(96), buf.readByte(), buf.readUtf(256)));
        public Type<Move> type() { return TYPE; }
    }

    private record State(ItemStack[] items) implements CustomPacketPayload {
        static final Type<State> TYPE = new Type<>(
                //? if <1.21 {
                new ResourceLocation("quickskin", "wardrobe_state")
                //?} else if <1.21.11 {
                ResourceLocation.fromNamespaceAndPath("quickskin", "wardrobe_state")
                //?} else {
                Identifier.fromNamespaceAndPath("quickskin", "wardrobe_state")
                //?}
        );
        static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of(
                (buf, state) -> {
                    for (ItemStack item : state.items) ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, item);
                }, buf -> {
                    ItemStack[] items = new ItemStack[4];
                    for (int i = 0; i < items.length; i++) items[i] = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
                    return new State(items);
                });
        public Type<State> type() { return TYPE; }
    }
    //?}

    public static void register() {
        var network = LoaderNetwork.get();
        //? if <1.20.5 {
        network.registerServerbound(MOVE, (buf, ctx) ->
                receive(ctx, buf.readUtf(96), buf.readByte(), buf.readUtf(256)));
        //?} else {
        network.registerServerbound(Move.TYPE, Move.CODEC,
                (move, ctx) -> receive(ctx, move.key, move.index, move.expected));
        if (network.isDedicatedServer()) network.registerClientboundType(State.TYPE, State.CODEC);
        //?}
    }

    public static void registerClient(Consumer<ItemStack[]> listener) {
        //? if <1.20.5 {
        LoaderNetwork.get().registerClientbound(STATE, (buf, ctx) -> {
            ItemStack[] items = new ItemStack[4];
            for (int i = 0; i < items.length; i++) items[i] = buf.readItem();
            ctx.queue(() -> listener.accept(items));
        });
        //?} else {
        LoaderNetwork.get().registerClientbound(State.TYPE, State.CODEC,
                (state, ctx) -> ctx.queue(() -> listener.accept(state.items)));
        //?}
    }

    private static void writeMove(FriendlyByteBuf buf, String key, int index, String expected) {
        buf.writeUtf(key, 96);
        buf.writeByte(index);
        buf.writeUtf(expected, 256);
    }

    public static boolean request(String key, int index, String expected) {
        var network = LoaderNetwork.get();
        //? if <1.20.5 {
        if (!network.canServerReceive(MOVE)) return false;
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        writeMove(buf, key, index, expected);
        network.sendToServer(MOVE, buf);
        //?} else {
        if (!network.canServerReceive(Move.TYPE)) return false;
        network.sendToServer(new Move(key, index, expected));
        //?}
        return true;
    }

    private static void receive(PacketContext ctx, String key, int index, String expected) {
        if (!(ctx.getPlayer() instanceof ServerPlayer player)) return;
        var server = player.level().getServer();
        var id = player.getUUID();
        if (server == null || !TextureTransferRateLimiter.getInstance().allowStorageMutation(id, player.connection)) return;
        ctx.queue(() -> {
            if (server.getPlayerList().getPlayer(id) != player || player.isRemoved()) return;
            var network = LoaderNetwork.get();
            // The request itself advertises the reply channel. Forge local connections
            // do not list client receivers even when both ends have registered them.
            if (!key.isEmpty() && !WardrobeSlots.move(player, key, index, expected)) return;
            var items = ((WardrobeStorage) player).quickskin$wardrobe();
            //? if <1.20.5 {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            for (ItemStack item : items) buf.writeItem(item);
            network.sendToPlayer(player, STATE, buf);
            //?} else {
            network.sendToPlayer(player, new State(items.stream().map(ItemStack::copy).toArray(ItemStack[]::new)));
            //?}
        });
    }
}
