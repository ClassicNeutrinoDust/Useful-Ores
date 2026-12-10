package com.neutrinodust.useful_ores.network;

import net.minecraft.network.FriendlyByteBuf;

public record SyncSelectedRelayPacket(boolean hasSelection, String dimension, long posLong) {

    public static void encode(SyncSelectedRelayPacket pkt, FriendlyByteBuf buf) {
        buf.writeBoolean(pkt.hasSelection());
        if (pkt.hasSelection()) {
            buf.writeUtf(pkt.dimension(), 256);
            buf.writeLong(pkt.posLong());
        }
    }

    public static SyncSelectedRelayPacket decode(FriendlyByteBuf buf) {
        boolean has = buf.readBoolean();
        if (!has) return new SyncSelectedRelayPacket(false, "", 0L);
        return new SyncSelectedRelayPacket(true, buf.readUtf(256), buf.readLong());
    }
}
