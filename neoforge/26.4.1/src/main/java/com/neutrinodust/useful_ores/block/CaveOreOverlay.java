package com.neutrinodust.useful_ores.block;

import net.minecraft.util.StringRepresentable;

public enum CaveOreOverlay implements StringRepresentable {
    NONE("none"),
    SULFUR("sulfur"),
    ICE("ice");

    private final String serializedName;

    CaveOreOverlay(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }
}
