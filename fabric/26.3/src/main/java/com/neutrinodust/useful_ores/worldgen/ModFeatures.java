package com.neutrinodust.useful_ores.worldgen;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

public final class ModFeatures {

    private ModFeatures() {}

    public static void init() {
        Registry.register(
                BuiltInRegistries.FEATURE_TYPE,
                Identifier.fromNamespaceAndPath("useful_ores", "cave_overlay_ore"),
                CaveOverlayOreFeature.CODEC
        );
    }
}
