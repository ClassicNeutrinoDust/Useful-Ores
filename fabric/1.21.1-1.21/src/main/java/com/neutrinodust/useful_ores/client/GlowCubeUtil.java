package com.neutrinodust.useful_ores.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

final class GlowCubeUtil {

    private static final int FULL_BRIGHT = 0xF000F0;

    private static final float CORE_MIN = 6f / 16f;
    private static final float CORE_MAX = 10f / 16f;
    private static final float CORE_MIN_Y = 2f / 16f;
    private static final float CORE_MAX_Y = 8f / 16f;

    private static final float INFLATE = 0.015f;

    private static final float SIDE_U0 = 6f / 16f, SIDE_V0 = 8f / 16f, SIDE_U1 = 10f / 16f, SIDE_V1 = 14f / 16f;
    private static final float CAP_U0 = 6f / 16f, CAP_V0 = 6f / 16f, CAP_U1 = 10f / 16f, CAP_V1 = 10f / 16f;

    private static long lastShaderCheckMs = 0L;
    private static boolean cachedShaderActive = false;

    static boolean isShaderPackActive() {
        long now = System.currentTimeMillis();
        if (now - lastShaderCheckMs < 500L) {
            return cachedShaderActive;
        }
        lastShaderCheckMs = now;
        cachedShaderActive = detectShaderPack();
        return cachedShaderActive;
    }

    private static boolean detectShaderPack() {
        for (String clsName : new String[] {
                "net.irisshaders.iris.api.v0.IrisApi",
                "net.coderbot.iris.api.v0.IrisApi"
        }) {
            try {
                Class<?> apiClass = Class.forName(clsName);
                Object instance = apiClass.getMethod("getInstance").invoke(null);
                Object active = apiClass.getMethod("isShaderPackInUse").invoke(instance);
                if (Boolean.TRUE.equals(active)) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        try {
            Class<?> optifine = Class.forName("net.optifine.shaders.Shaders");
            Object loaded = optifine.getField("shaderPackLoaded").get(null);
            if (Boolean.TRUE.equals(loaded)) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private GlowCubeUtil() {
    }

    static void renderCoreGlow(MultiBufferSource bufferSource, PoseStack.Pose pose, ResourceLocation gemOnTexture,
                                int r, int g, int b, int a) {
        if (!isShaderPackActive()) {
            return;
        }
        RenderType renderType = RenderType.entityTranslucentEmissive(gemOnTexture);
        VertexConsumer buffer = bufferSource.getBuffer(renderType);

        float x0 = CORE_MIN - INFLATE, x1 = CORE_MAX + INFLATE;
        float y0 = CORE_MIN_Y - INFLATE, y1 = CORE_MAX_Y + INFLATE;
        float z0 = CORE_MIN - INFLATE, z1 = CORE_MAX + INFLATE;

        quad(buffer, pose, r, g, b, a,
                x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0,
                0, -1, 0, CAP_U0, CAP_V0, CAP_U1, CAP_V1);

        quad(buffer, pose, r, g, b, a,
                x0, y1, z1, x0, y1, z0, x1, y1, z0, x1, y1, z1,
                0, 1, 0, CAP_U0, CAP_V0, CAP_U1, CAP_V1);

        quad(buffer, pose, r, g, b, a,
                x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0,
                0, 0, -1, SIDE_U0, SIDE_V0, SIDE_U1, SIDE_V1);

        quad(buffer, pose, r, g, b, a,
                x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1,
                0, 0, 1, SIDE_U0, SIDE_V0, SIDE_U1, SIDE_V1);

        quad(buffer, pose, r, g, b, a,
                x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0,
                1, 0, 0, SIDE_U0, SIDE_V0, SIDE_U1, SIDE_V1);

        quad(buffer, pose, r, g, b, a,
                x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1,
                -1, 0, 0, SIDE_U0, SIDE_V0, SIDE_U1, SIDE_V1);
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, int r, int g, int b, int a,
                              float x1, float y1, float z1, float x2, float y2, float z2,
                              float x3, float y3, float z3, float x4, float y4, float z4,
                              float nx, float ny, float nz,
                              float u0, float v0, float u1, float v1) {
        buffer.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u0, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        buffer.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(u0, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        buffer.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(u1, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        buffer.addVertex(pose, x4, y4, z4).setColor(r, g, b, a).setUv(u1, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
    }

    static void renderSelectionOutline(MultiBufferSource bufferSource, PoseStack.Pose pose, ResourceLocation whiteTexture) {
        RenderType renderType = RenderType.entityTranslucentEmissive(whiteTexture);
        VertexConsumer buffer = bufferSource.getBuffer(renderType);

        float pulse = 0.5f + 0.5f * (float) Math.sin(System.nanoTime() / 220_000_000.0);
        int edgeAlpha = Math.round(205 + 50 * pulse);
        int shellAlpha = Math.round(36 + 24 * pulse);

        drawBoxShell(buffer, pose, 255, 215, 40, shellAlpha, -0.010f, -0.005f, -0.010f, 1.010f, 2f / 16f + 0.010f, 1.010f);
        drawBoxShell(buffer, pose, 255, 225, 60, shellAlpha, CORE_MIN - 0.010f, CORE_MIN_Y - 0.005f, CORE_MIN - 0.010f, CORE_MAX + 0.010f, CORE_MAX_Y + 0.010f, CORE_MAX + 0.010f);

        drawWireBox(buffer, pose, 255, 215, 35, edgeAlpha, -0.006f, 0.000f, -0.006f, 1.006f, 2f / 16f + 0.006f, 1.006f, 0.016f);
        drawWireBox(buffer, pose, 255, 230, 55, edgeAlpha, CORE_MIN - 0.006f, CORE_MIN_Y, CORE_MIN - 0.006f, CORE_MAX + 0.006f, CORE_MAX_Y + 0.006f, CORE_MAX + 0.006f, 0.014f);
    }

    private static void drawWireBox(VertexConsumer buffer, PoseStack.Pose pose, int r, int g, int b, int a,
                                    float x0, float y0, float z0, float x1, float y1, float z1, float t) {
        float h = t * 0.5f;
        drawBoxShell(buffer, pose, r, g, b, a, x0 - h, y0 - h, z0 - h, x1 + h, y0 + h, z0 + h);
        drawBoxShell(buffer, pose, r, g, b, a, x0 - h, y0 - h, z1 - h, x1 + h, y0 + h, z1 + h);
        drawBoxShell(buffer, pose, r, g, b, a, x0 - h, y1 - h, z0 - h, x1 + h, y1 + h, z0 + h);
        drawBoxShell(buffer, pose, r, g, b, a, x0 - h, y1 - h, z1 - h, x1 + h, y1 + h, z1 + h);

        drawBoxShell(buffer, pose, r, g, b, a, x0 - h, y0 - h, z0 - h, x0 + h, y0 + h, z1 + h);
        drawBoxShell(buffer, pose, r, g, b, a, x1 - h, y0 - h, z0 - h, x1 + h, y0 + h, z1 + h);
        drawBoxShell(buffer, pose, r, g, b, a, x0 - h, y1 - h, z0 - h, x0 + h, y1 + h, z1 + h);
        drawBoxShell(buffer, pose, r, g, b, a, x1 - h, y1 - h, z0 - h, x1 + h, y1 + h, z1 + h);

        drawBoxShell(buffer, pose, r, g, b, a, x0 - h, y0 - h, z0 - h, x0 + h, y1 + h, z0 + h);
        drawBoxShell(buffer, pose, r, g, b, a, x1 - h, y0 - h, z0 - h, x1 + h, y1 + h, z0 + h);
        drawBoxShell(buffer, pose, r, g, b, a, x0 - h, y0 - h, z1 - h, x0 + h, y1 + h, z1 + h);
        drawBoxShell(buffer, pose, r, g, b, a, x1 - h, y0 - h, z1 - h, x1 + h, y1 + h, z1 + h);
    }

    private static void drawBoxShell(VertexConsumer buffer, PoseStack.Pose pose, int r, int g, int b, int a,
                                     float x0, float y0, float z0, float x1, float y1, float z1) {
        quad(buffer, pose, r, g, b, a, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, 0, -1, 0, 0f, 0f, 1f, 1f);
        quad(buffer, pose, r, g, b, a, x0, y1, z1, x0, y1, z0, x1, y1, z0, x1, y1, z1, 0, 1, 0, 0f, 0f, 1f, 1f);
        quad(buffer, pose, r, g, b, a, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0, 0, -1, 0f, 0f, 1f, 1f);
        quad(buffer, pose, r, g, b, a, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0, 0, 1, 0f, 0f, 1f, 1f);
        quad(buffer, pose, r, g, b, a, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 1, 0, 0, 0f, 0f, 1f, 1f);
        quad(buffer, pose, r, g, b, a, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, -1, 0, 0, 0f, 0f, 1f, 1f);
    }
}
