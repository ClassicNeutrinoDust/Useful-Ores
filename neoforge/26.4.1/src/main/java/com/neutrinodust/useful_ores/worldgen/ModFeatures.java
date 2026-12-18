package com.neutrinodust.useful_ores.worldgen;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModFeatures {

    public static final DeferredRegister<MapCodec<? extends Feature>> FEATURE_TYPES =
            DeferredRegister.create(Registries.FEATURE_TYPE, "useful_ores");

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<? extends Feature>> CAVE_OVERLAY_ORE =
            FEATURE_TYPES.register("cave_overlay_ore", () -> CaveOverlayOreFeature.CODEC);

    private ModFeatures() {}

    public static void init(IEventBus bus) {
        FEATURE_TYPES.register(bus);
    }
}
