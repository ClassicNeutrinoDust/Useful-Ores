package com.neutrinodust.useful_ores.client.geo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

public final class GeoItemSpecialRenderer implements SpecialModelRenderer<Void> {

    private final Identifier modelId;
    private final Identifier textureId;
    private final boolean animateMeteorCore;

    public GeoItemSpecialRenderer(Identifier modelId, Identifier textureId, boolean animateMeteorCore) {
        this.modelId = modelId;
        this.textureId = textureId;
        this.animateMeteorCore = animateMeteorCore;
    }

    @Override
    public void submit(
            @Nullable Void argument,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            int packedOverlay,
            boolean hasFoil,
            int outlineColor
    ) {
        BedrockGeoModel model = GeoModelCache.get(this.modelId);
        if (model == null) return;

        float timeSeconds = System.nanoTime() / 1_000_000_000.0f;
        BedrockGeoModel.BoneAnimator animator = this.animateMeteorCore
                ? (boneName, ps, t) -> {
                    if ("meteorite_core_bone".equals(boneName)) {
                        float bob = Mth.sin(t * (float) Math.PI) * (1.0f / 16.0f);
                        ps.translate(0f, bob, 0f);
                        ps.mulPose(new Matrix4f().rotation(Axis.YP.rotationDegrees((t * 180f) % 360f)));
                    }
                }
                : null;

        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(this.textureId), (pose, buffer) -> {
            PoseStack ps = new PoseStack();
            ps.last().pose().set(pose.pose());
            ps.last().normal().set(pose.normal());
            ps.translate(0.5f, 0.5f, 0.5f);
            model.render(ps, buffer, packedLight, packedOverlay, 0, 1, animator, timeSeconds);
        });
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        BedrockGeoModel model = GeoModelCache.get(this.modelId);
        if (model != null) {
            model.collectExtents(output);
        } else {
            output.accept(new Vector3f(0f, 0f, 0f));
            output.accept(new Vector3f(1f, 1f, 1f));
        }
    }

    @Override
    public @Nullable Void extractArgument(ItemStack stack) {
        return null;
    }

    public record Unbaked(Identifier model, Identifier texture, boolean animateMeteorCore)
            implements SpecialModelRenderer.Unbaked<Void> {

        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
                Identifier.CODEC.fieldOf("model").forGetter(Unbaked::model),
                Identifier.CODEC.fieldOf("texture").forGetter(Unbaked::texture),
                Codec.BOOL.optionalFieldOf("animate_meteor_core", false).forGetter(Unbaked::animateMeteorCore)
        ).apply(inst, Unbaked::new));

        @Override
        public SpecialModelRenderer<Void> bake(BakingContext context) {
            return new GeoItemSpecialRenderer(this.model, this.texture, this.animateMeteorCore);
        }

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }
    }
}
