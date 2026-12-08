package com.neutrinodust.useful_ores.client;

import com.neutrinodust.useful_ores.client.geo.SimpleGeoBlockRenderer;
import com.neutrinodust.useful_ores.pedestal.DarkWormholePortalBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.Identifier;

public class DarkWormholePortalRenderer extends SimpleGeoBlockRenderer<DarkWormholePortalBlockEntity> {

    public DarkWormholePortalRenderer(BlockEntityRendererProvider.Context context) {
        super(
                Identifier.fromNamespaceAndPath("useful_ores", "geckolib/models/block/dark_wormhole_portal.geo.json"),
                Identifier.fromNamespaceAndPath("useful_ores", "textures/geo/dark_wormhole_portal.png"),
                16, 3, true, false, true
        );
    }
}
