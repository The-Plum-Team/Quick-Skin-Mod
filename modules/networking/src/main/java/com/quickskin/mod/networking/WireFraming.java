//? if >=1.20.5 {
package com.quickskin.mod.networking;

import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The body every Quick Skin payload has had on the wire since Minecraft 1.20.5: the payload's own
 * encoding as one length-prefixed byte array. Released versions sent their payloads through
 * Architectury, which registers each type as a byte array and decodes it afterwards; a loader
 * implementation that registered the bare codec would drop that prefix and no longer be read by,
 * or read, those versions. Every {@link LoaderNetwork} of this era registers its codecs through
 * here.
 */
public final class WireFraming {
    private WireFraming() {
    }

    public static <T> StreamCodec<RegistryFriendlyByteBuf, T> framed(
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        return new StreamCodec<>() {
            @Override
            public T decode(RegistryFriendlyByteBuf buffer) {
                byte[] body = ByteBufCodecs.BYTE_ARRAY.decode(buffer);
                //? if <26.4 {
                RegistryFriendlyByteBuf inner = new RegistryFriendlyByteBuf(
                        Unpooled.wrappedBuffer(body), buffer.registryAccess());
                //?} else {
                RegistryFriendlyByteBuf inner = new RegistryFriendlyByteBuf(
                        Unpooled.wrappedBuffer(body), buffer.registries(), buffer.ids());
                //?}
                try {
                    return codec.decode(inner);
                } finally {
                    inner.release();
                }
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buffer, T value) {
                //? if <26.4 {
                RegistryFriendlyByteBuf inner = new RegistryFriendlyByteBuf(
                        Unpooled.buffer(), buffer.registryAccess());
                //?} else {
                RegistryFriendlyByteBuf inner = new RegistryFriendlyByteBuf(
                        Unpooled.buffer(), buffer.registries(), buffer.ids());
                //?}
                try {
                    codec.encode(inner, value);
                    ByteBufCodecs.BYTE_ARRAY.encode(buffer, ByteBufUtil.getBytes(inner));
                } finally {
                    inner.release();
                }
            }
        };
    }
}
//?}
