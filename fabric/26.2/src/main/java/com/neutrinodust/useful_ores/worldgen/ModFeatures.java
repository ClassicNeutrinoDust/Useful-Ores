package com.neutrinodust.useful_ores.worldgen;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;

public final class ModFeatures {

    private ModFeatures() {}

    public static void init() {
        Registry.register(
                BuiltInRegistries.FEATURE,
                Identifier.fromNamespaceAndPath("useful_ores", "cave_overlay_ore"),
                new CaveOverlayOreFeature(OreConfiguration.CODEC)
        );
    }
}
