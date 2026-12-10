package com.neutrinodust.useful_ores.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public final class ClientSelectedRelay {

    private static volatile boolean hasSelection = false;
    private static volatile String selectedDimension = "";
    private static volatile long selectedPos = 0L;

    private ClientSelectedRelay() {}

    public static void update(boolean active, String dimension, long posLong) {
        if (!active || dimension == null || dimension.isEmpty()) {
            hasSelection = false;
            selectedDimension = "";
            selectedPos = 0L;
        } else {
            selectedDimension = dimension;
            selectedPos = posLong;
            hasSelection = true;
        }
    }

    public static void clear() {
        hasSelection = false;
        selectedDimension = "";
        selectedPos = 0L;
    }

    public static boolean isSelected(Level level, BlockPos pos) {
        if (!hasSelection || level == null || pos == null) return false;
        return pos.asLong() == selectedPos && level.dimension().toString().equals(selectedDimension);
    }
}
