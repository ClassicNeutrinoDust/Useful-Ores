package com.neutrinodust.useful_ores.client;

import com.neutrinodust.useful_ores.block.FulguriteElectricTrapBlockEntity;
import com.neutrinodust.useful_ores.client.geo.SimpleGeoBlockRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.Identifier;

public class FulguriteElectricTrapRenderer extends SimpleGeoBlockRenderer<FulguriteElectricTrapBlockEntity> {

    public FulguriteElectricTrapRenderer(BlockEntityRendererProvider.Context context) {
        super(
                Identifier.fromNamespaceAndPath("useful_ores", "geckolib/models/block/fulgurite_electric_trap.geo.json"),
                Identifier.fromNamespaceAndPath("useful_ores", "textures/geo/fulgurite_electric_trap.png"),
                1, 1, false, true
        );
    }
}
