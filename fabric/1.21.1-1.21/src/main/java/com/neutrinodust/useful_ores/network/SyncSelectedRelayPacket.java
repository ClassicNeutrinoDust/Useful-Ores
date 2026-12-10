package com.neutrinodust.useful_ores.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SyncSelectedRelayPacket(boolean hasSelection, String dimension, long posLong) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SyncSelectedRelayPacket> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath("useful_ores", "sync_selected_relay"));

    public static final StreamCodec<FriendlyByteBuf, SyncSelectedRelayPacket> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public SyncSelectedRelayPacket decode(FriendlyByteBuf buf) {
                    boolean has = buf.readBoolean();
                    if (!has) return new SyncSelectedRelayPacket(false, "", 0L);
                    return new SyncSelectedRelayPacket(true, buf.readUtf(256), buf.readLong());
                }

                @Override
                public void encode(FriendlyByteBuf buf, SyncSelectedRelayPacket pkt) {
                    buf.writeBoolean(pkt.hasSelection());
                    if (pkt.hasSelection()) {
                        buf.writeUtf(pkt.dimension(), 256);
                        buf.writeLong(pkt.posLong());
                    }
                }
            };

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
