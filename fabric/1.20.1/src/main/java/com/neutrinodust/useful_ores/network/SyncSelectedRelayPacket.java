package com.neutrinodust.useful_ores.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record SyncSelectedRelayPacket(boolean hasSelection, String dimension, long posLong) implements ModPacket {

    public static final ResourceLocation ID = new ResourceLocation("useful_ores", "sync_selected_relay");

    public static SyncSelectedRelayPacket read(FriendlyByteBuf buf) {
        boolean has = buf.readBoolean();
        if (!has) return new SyncSelectedRelayPacket(false, "", 0L);
        return new SyncSelectedRelayPacket(true, buf.readUtf(256), buf.readLong());
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(hasSelection);
        if (hasSelection) {
            buf.writeUtf(dimension, 256);
            buf.writeLong(posLong);
        }
    }
}
