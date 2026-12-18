package com.neutrinodust.useful_ores.client;

import com.neutrinodust.useful_ores.client.geo.SimpleGeoBlockRenderer;
import com.neutrinodust.useful_ores.pedestal.AncientPedestalBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.Identifier;

public class AncientPedestalRenderer extends SimpleGeoBlockRenderer<AncientPedestalBlockEntity> {

    public AncientPedestalRenderer(BlockEntityRendererProvider.Context context) {
        super(
                Identifier.fromNamespaceAndPath("useful_ores", "geckolib/models/block/ancient_pedestal.geo.json"),
                Identifier.fromNamespaceAndPath("useful_ores", "textures/geo/ancient_pedestal.png"),
                16, 2, true, false, false
        );
    }
}
