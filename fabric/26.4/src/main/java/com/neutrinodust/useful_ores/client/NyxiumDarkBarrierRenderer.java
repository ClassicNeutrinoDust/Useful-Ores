package com.neutrinodust.useful_ores.client;

import com.neutrinodust.useful_ores.barrier.NyxiumDarkBarrierBlockEntity;
import com.neutrinodust.useful_ores.client.geo.SimpleGeoBlockRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.Identifier;

public class NyxiumDarkBarrierRenderer extends SimpleGeoBlockRenderer<NyxiumDarkBarrierBlockEntity> {

    public NyxiumDarkBarrierRenderer(BlockEntityRendererProvider.Context context) {
        super(
                Identifier.fromNamespaceAndPath("useful_ores", "geckolib/models/block/nyxium_dark_barrier.geo.json"),
                Identifier.fromNamespaceAndPath("useful_ores", "textures/geo/nyxium_dark_barrier.png"),
                12, 2, true, true
        );
    }
}
