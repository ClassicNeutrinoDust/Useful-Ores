package com.neutrinodust.useful_ores.client.geo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class SimpleGeoBlockRenderer<T extends BlockEntity>
        implements BlockEntityRenderer<T, SimpleGeoBlockRenderer.GeoBlockRenderState> {

    private final Identifier modelId;
    private final Identifier textureId;
    private final int frameCount;
    private final int frametime;
    private final boolean translucent;
    private final boolean rotateByFacing;
    private final boolean fullBright;

    public SimpleGeoBlockRenderer(
            Identifier modelId,
            Identifier textureId,
            int frameCount,
            int frametime,
            boolean translucent,
            boolean rotateByFacing
    ) {
        this(modelId, textureId, frameCount, frametime, translucent, rotateByFacing, false);
    }

    public SimpleGeoBlockRenderer(
            Identifier modelId,
            Identifier textureId,
            int frameCount,
            int frametime,
            boolean translucent,
            boolean rotateByFacing,
            boolean fullBright
    ) {
        this.modelId = modelId;
        this.textureId = textureId;
        this.frameCount = Math.max(1, frameCount);
        this.frametime = Math.max(1, frametime);
        this.translucent = translucent;
        this.rotateByFacing = rotateByFacing;
        this.fullBright = fullBright;
    }

    @Override
    public GeoBlockRenderState createRenderState() {
        return new GeoBlockRenderState();
    }

    @Override
    public void extractRenderState(
            T blockEntity,
            GeoBlockRenderState state,
            float partialTick,
            Vec3 cameraPosition,
            ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTick, cameraPosition, crumblingOverlay);
        state.yaw = 0f;
        if (this.rotateByFacing) {
            BlockState blockState = blockEntity.getBlockState();
            if (blockState.hasProperty(HorizontalDirectionalBlock.FACING)) {
                Direction facing = blockState.getValue(HorizontalDirectionalBlock.FACING);
                state.yaw = switch (facing) {
                    case SOUTH -> 180f;
                    case WEST -> 90f;
                    case EAST -> 270f;
                    default -> 0f;
                };
            }
        }
    }

    @Override
    public void submit(
            GeoBlockRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraRenderState
    ) {
        BedrockGeoModel model = GeoModelCache.get(this.modelId);
        if (model == null) return;

        int frame = this.frameCount > 1
                ? (int) (((System.currentTimeMillis() / 50L) / this.frametime) % this.frameCount)
                : 0;

        RenderType renderType = this.translucent
                ? RenderTypes.entityTranslucent(this.textureId)
                : RenderTypes.entityCutout(this.textureId);

        int light = this.fullBright ? 0x00F000F0 : state.lightCoords;

        poseStack.pushPose();
        poseStack.translate(0.5f, 0.0f, 0.5f);
        if (state.yaw != 0f) {
            poseStack.mulPose(new Matrix4f().rotation(Axis.YP.rotationDegrees(state.yaw)));
        }

        collector.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> {
            PoseStack localPose = new PoseStack();
            localPose.last().pose().set(pose.pose());
            localPose.last().normal().set(pose.normal());
            model.render(localPose, consumer, light, OverlayTexture.NO_OVERLAY, frame, this.frameCount, null, 0f);
        });

        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    public static class GeoBlockRenderState extends BlockEntityRenderState {
        public float yaw = 0f;
    }
}
