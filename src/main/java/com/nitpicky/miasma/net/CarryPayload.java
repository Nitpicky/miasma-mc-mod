package com.nitpicky.miasma.net;

import com.nitpicky.miasma.MiasmaMod;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Whether a player is carrying the lantern overhead (so other clients can draw it). */
public record CarryPayload(int entityId, boolean carrying, boolean lit) implements CustomPacketPayload {
    public static final Type<CarryPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MiasmaMod.MODID, "carry"));
    public static final StreamCodec<FriendlyByteBuf, CarryPayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeVarInt(p.entityId);
        buf.writeBoolean(p.carrying);
        buf.writeBoolean(p.lit);
    }, buf -> new CarryPayload(buf.readVarInt(), buf.readBoolean(), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
