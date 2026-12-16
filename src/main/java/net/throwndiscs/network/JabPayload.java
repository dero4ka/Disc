package net.throwndiscs.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.throwndiscs.ThrownDiscs;

/** Клиент -> сервер: игрок ткнул копьём в воздух (ЛКМ без цели). */
public record JabPayload() implements CustomPacketPayload {
    public static final Type<JabPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ThrownDiscs.MODID, "jab"));
    public static final StreamCodec<ByteBuf, JabPayload> STREAM_CODEC = StreamCodec.unit(new JabPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
