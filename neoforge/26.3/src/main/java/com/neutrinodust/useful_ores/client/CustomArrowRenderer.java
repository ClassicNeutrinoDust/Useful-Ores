package com.neutrinodust.useful_ores.client;

import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

public class CustomArrowRenderer<T extends AbstractArrow> extends ArrowRenderer<T, ArrowRenderState> {

    private final Identifier texture;

    public CustomArrowRenderer(EntityRendererProvider.Context context, Identifier texture) {
        super(context);
        this.texture = texture;
    }

    @Override
    protected Identifier getTextureLocation(ArrowRenderState state) {
        return this.texture;
    }

    @Override
    public ArrowRenderState createRenderState() {
        return new ArrowRenderState();
    }
}
