package com.nitpicky.miasma.net;

import com.nitpicky.miasma.MiasmaMod;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Every half second: the calendar clock, your lantern, and the miasma densities around you. */
public record SyncPayload(long clock, int timeScale, boolean carrying, float fuel, float ember,
                          int gx0, int gz0, int size, byte[] grid) implements CustomPacketPayload {
    public static final Type<SyncPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MiasmaMod.MODID, "sync"));
    public static final StreamCodec<FriendlyByteBuf, SyncPayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeLong(p.clock);
        buf.writeVarInt(p.timeScale);
        buf.writeBoolean(p.carrying);
        buf.writeFloat(p.fuel);
        buf.writeFloat(p.ember);
        buf.writeInt(p.gx0);
        buf.writeInt(p.gz0);
        buf.writeVarInt(p.size);
        buf.writeByteArray(p.grid);
    }, buf -> new SyncPayload(buf.readLong(), buf.readVarInt(), buf.readBoolean(), buf.readFloat(), buf.readFloat(),
            buf.readInt(), buf.readInt(), buf.readVarInt(), buf.readByteArray()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
