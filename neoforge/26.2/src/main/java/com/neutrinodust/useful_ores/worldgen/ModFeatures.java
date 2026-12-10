package com.neutrinodust.useful_ores.worldgen;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModFeatures {

    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, "useful_ores");

    public static final DeferredHolder<Feature<?>, CaveOverlayOreFeature> CAVE_OVERLAY_ORE =
            FEATURES.register("cave_overlay_ore", () -> new CaveOverlayOreFeature(OreConfiguration.CODEC));

    private ModFeatures() {}

    public static void init(IEventBus bus) {
        FEATURES.register(bus);
    }
}
