package com.neutrinodust.useful_ores.client.geo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class BedrockGeoModel {

    @FunctionalInterface
    public interface BoneAnimator {
        void apply(String boneName, PoseStack poseStack, float timeSeconds);
    }

    public record FaceQuad(
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float nx, float ny, float nz,
            float[] uvs
    ) {}

    public record GeoCube(
            float px, float py, float pz,
            float rx, float ry, float rz,
            boolean hasRotation,
            List<FaceQuad> faces
    ) {}

    public static final class GeoBone {
        public final String name;
        public final @Nullable String parent;
        public final float px, py, pz;
        public final float rx, ry, rz;
        public final boolean hasRotation;
        public final List<GeoCube> cubes;
        public final List<GeoBone> children = new ArrayList<>();

        GeoBone(String name, @Nullable String parent,
                float px, float py, float pz,
                float rx, float ry, float rz,
                boolean hasRotation, List<GeoCube> cubes) {
            this.name = name;
            this.parent = parent;
            this.px = px;
            this.py = py;
            this.pz = pz;
            this.rx = rx;
            this.ry = ry;
            this.rz = rz;
            this.hasRotation = hasRotation;
            this.cubes = cubes;
        }
    }

    private final List<GeoBone> rootBones;
    private final Vector3f tmpPos = new Vector3f();
    private final Vector3f tmpNrm = new Vector3f();

    private BedrockGeoModel(List<GeoBone> rootBones) {
        this.rootBones = rootBones;
    }

    public static BedrockGeoModel parse(JsonObject root) {
        JsonArray geoArray = root.getAsJsonArray("minecraft:geometry");
        JsonObject geo = geoArray.get(0).getAsJsonObject();
        JsonObject desc = geo.getAsJsonObject("description");
        float texW = desc.has("texture_width") ? desc.get("texture_width").getAsFloat() : 16f;
        float texH = desc.has("texture_height") ? desc.get("texture_height").getAsFloat() : 16f;

        Map<String, GeoBone> byName = new LinkedHashMap<>();
        List<GeoBone> allBones = new ArrayList<>();
        JsonArray bonesArr = geo.getAsJsonArray("bones");
        if (bonesArr != null) {
            for (JsonElement el : bonesArr) {
                JsonObject bObj = el.getAsJsonObject();
                String name = bObj.get("name").getAsString();
                String parent = bObj.has("parent") ? bObj.get("parent").getAsString() : null;
                float[] pivot = vec3(bObj, "pivot");
                float[] rot = vec3(bObj, "rotation");
                boolean hasRot = bObj.has("rotation");

                List<GeoCube> cubes = new ArrayList<>();
                if (bObj.has("cubes")) {
                    for (JsonElement ce : bObj.getAsJsonArray("cubes")) {
                        cubes.add(parseCube(ce.getAsJsonObject(), texW, texH));
                    }
                }
                GeoBone bone = new GeoBone(
                        name, parent,
                        -pivot[0] / 16f, pivot[1] / 16f, pivot[2] / 16f,
                        rot[0], rot[1], rot[2], hasRot, cubes
                );
                byName.put(name, bone);
                allBones.add(bone);
            }
        }

        List<GeoBone> roots = new ArrayList<>();
        for (GeoBone bone : allBones) {
            if (bone.parent != null && byName.containsKey(bone.parent)) {
                byName.get(bone.parent).children.add(bone);
            } else {
                roots.add(bone);
            }
        }
        return new BedrockGeoModel(roots);
    }

    private static GeoCube parseCube(JsonObject cObj, float texW, float texH) {
        float[] origin = vec3(cObj, "origin");
        float[] size = vec3(cObj, "size");
        float[] pivot = vec3(cObj, "pivot");
        float[] rot = vec3(cObj, "rotation");
        boolean hasRot = cObj.has("rotation");

        float minX = -(origin[0] + size[0]) / 16f;
        float maxX = -origin[0] / 16f;
        float minY = origin[1] / 16f;
        float maxY = (origin[1] + size[1]) / 16f;
        float minZ = origin[2] / 16f;
        float maxZ = (origin[2] + size[2]) / 16f;

        List<FaceQuad> faces = new ArrayList<>(6);
        if (cObj.has("uv") && cObj.get("uv").isJsonObject()) {
            JsonObject uvObj = cObj.getAsJsonObject("uv");
            addFace(faces, uvObj, "north", texW, texH,
                    maxX, maxY, minZ, maxX, minY, minZ, minX, minY, minZ, minX, maxY, minZ,
                    0f, 0f, -1f);
            addFace(faces, uvObj, "south", texW, texH,
                    minX, maxY, maxZ, minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ,
                    0f, 0f, 1f);
            addFace(faces, uvObj, "west", texW, texH,
                    minX, maxY, minZ, minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ,
                    -1f, 0f, 0f);
            addFace(faces, uvObj, "east", texW, texH,
                    maxX, maxY, maxZ, maxX, minY, maxZ, maxX, minY, minZ, maxX, maxY, minZ,
                    1f, 0f, 0f);
            addFace(faces, uvObj, "up", texW, texH,
                    minX, maxY, minZ, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ,
                    0f, 1f, 0f);
            addFace(faces, uvObj, "down", texW, texH,
                    minX, minY, maxZ, minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ,
                    0f, -1f, 0f);
        }

        return new GeoCube(
                -pivot[0] / 16f, pivot[1] / 16f, pivot[2] / 16f,
                rot[0], rot[1], rot[2], hasRot, faces
        );
    }

    private static void addFace(
            List<FaceQuad> out, JsonObject uvObj, String key, float texW, float texH,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float nx, float ny, float nz
    ) {
        if (!uvObj.has(key)) return;
        JsonObject f = uvObj.getAsJsonObject(key);
        JsonArray uv = f.getAsJsonArray("uv");
        JsonArray uvSize = f.getAsJsonArray("uv_size");
        float u0 = uv.get(0).getAsFloat() / texW;
        float v0 = uv.get(1).getAsFloat() / texH;
        float u1 = (uv.get(0).getAsFloat() + uvSize.get(0).getAsFloat()) / texW;
        float v1 = (uv.get(1).getAsFloat() + uvSize.get(1).getAsFloat()) / texH;
        int rot = f.has("uv_rotation") ? f.get("uv_rotation").getAsInt() : 0;

        float[] base = {
                u0, v0,
                u0, v1,
                u1, v1,
                u1, v0
        };
        int shift = ((rot / 90) % 4 + 4) % 4;
        float[] rotated = new float[8];
        for (int i = 0; i < 4; i++) {
            int src = (i + shift) % 4;
            rotated[i * 2] = base[src * 2];
            rotated[i * 2 + 1] = base[src * 2 + 1];
        }
        out.add(new FaceQuad(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, nx, ny, nz, rotated));
    }

    private static float[] vec3(JsonObject obj, String key) {
        if (!obj.has(key)) return new float[]{0f, 0f, 0f};
        JsonArray arr = obj.getAsJsonArray(key);
        return new float[]{
                arr.get(0).getAsFloat(),
                arr.get(1).getAsFloat(),
                arr.get(2).getAsFloat()
        };
    }

    public void render(
            PoseStack poseStack,
            VertexConsumer consumer,
            int packedLight,
            int packedOverlay,
            int frameIndex,
            int frameCount,
            @Nullable BoneAnimator animator,
            float timeSeconds
    ) {
        for (GeoBone bone : rootBones) {
            renderBone(bone, poseStack, consumer, packedLight, packedOverlay, frameIndex, frameCount, animator, timeSeconds);
        }
    }

    private void renderBone(
            GeoBone bone,
            PoseStack poseStack,
            VertexConsumer consumer,
            int packedLight,
            int packedOverlay,
            int frameIndex,
            int frameCount,
            @Nullable BoneAnimator animator,
            float timeSeconds
    ) {
        poseStack.pushPose();
        if (bone.hasRotation) {
            applyRotationAroundPivot(poseStack, bone.px, bone.py, bone.pz, bone.rx, bone.ry, bone.rz);
        }
        if (animator != null) {
            animator.apply(bone.name, poseStack, timeSeconds);
        }

        for (GeoCube cube : bone.cubes) {
            poseStack.pushPose();
            if (cube.hasRotation) {
                applyRotationAroundPivot(poseStack, cube.px, cube.py, cube.pz, cube.rx, cube.ry, cube.rz);
            }
            PoseStack.Pose pose = poseStack.last();
            for (FaceQuad q : cube.faces) {
                emitQuad(q, pose, consumer, packedLight, packedOverlay, frameIndex, frameCount);
            }
            poseStack.popPose();
        }

        for (GeoBone child : bone.children) {
            renderBone(child, poseStack, consumer, packedLight, packedOverlay, frameIndex, frameCount, animator, timeSeconds);
        }
        poseStack.popPose();
    }

    private static void applyRotationAroundPivot(PoseStack ps, float px, float py, float pz, float rx, float ry, float rz) {
        ps.translate(px, py, pz);
        if (rz != 0f) ps.mulPose(new Matrix4f().rotation(Axis.ZP.rotationDegrees(rz)));
        if (ry != 0f) ps.mulPose(new Matrix4f().rotation(Axis.YP.rotationDegrees(-ry)));
        if (rx != 0f) ps.mulPose(new Matrix4f().rotation(Axis.XP.rotationDegrees(-rx)));
        ps.translate(-px, -py, -pz);
    }

    private void emitQuad(
            FaceQuad q,
            PoseStack.Pose pose,
            VertexConsumer consumer,
            int packedLight,
            int packedOverlay,
            int frameIndex,
            int frameCount
    ) {
        tmpNrm.set(q.nx, q.ny, q.nz);
        pose.normal().transform(tmpNrm);
        float[] uv = q.uvs;
        float v0 = remapV(uv[1], frameIndex, frameCount);
        float v1 = remapV(uv[3], frameIndex, frameCount);
        float v2 = remapV(uv[5], frameIndex, frameCount);
        float v3 = remapV(uv[7], frameIndex, frameCount);

        emitVertex(pose, consumer, q.x0, q.y0, q.z0, uv[0], v0, packedOverlay, packedLight);
        emitVertex(pose, consumer, q.x1, q.y1, q.z1, uv[2], v1, packedOverlay, packedLight);
        emitVertex(pose, consumer, q.x2, q.y2, q.z2, uv[4], v2, packedOverlay, packedLight);
        emitVertex(pose, consumer, q.x3, q.y3, q.z3, uv[6], v3, packedOverlay, packedLight);
    }

    private static float remapV(float v, int frameIndex, int frameCount) {
        return frameCount > 1 ? (frameIndex + v) / frameCount : v;
    }

    private void emitVertex(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            float x, float y, float z,
            float u, float v,
            int packedOverlay, int packedLight
    ) {
        pose.pose().transformPosition(x, y, z, tmpPos);
        consumer.addVertex(tmpPos.x, tmpPos.y, tmpPos.z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(tmpNrm.x, tmpNrm.y, tmpNrm.z);
    }

    public void collectExtents(Consumer<Vector3fc> out) {
        PoseStack ps = new PoseStack();
        ps.translate(0.5f, 0.5f, 0.5f);
        for (GeoBone bone : rootBones) {
            collectBoneExtents(bone, ps, out);
        }
    }

    private void collectBoneExtents(GeoBone bone, PoseStack ps, Consumer<Vector3fc> out) {
        ps.pushPose();
        if (bone.hasRotation) {
            applyRotationAroundPivot(ps, bone.px, bone.py, bone.pz, bone.rx, bone.ry, bone.rz);
        }
        for (GeoCube cube : bone.cubes) {
            ps.pushPose();
            if (cube.hasRotation) {
                applyRotationAroundPivot(ps, cube.px, cube.py, cube.pz, cube.rx, cube.ry, cube.rz);
            }
            for (FaceQuad q : cube.faces) {
                out.accept(ps.last().pose().transformPosition(q.x0, q.y0, q.z0, new Vector3f()));
                out.accept(ps.last().pose().transformPosition(q.x1, q.y1, q.z1, new Vector3f()));
                out.accept(ps.last().pose().transformPosition(q.x2, q.y2, q.z2, new Vector3f()));
                out.accept(ps.last().pose().transformPosition(q.x3, q.y3, q.z3, new Vector3f()));
            }
            ps.popPose();
        }
        for (GeoBone child : bone.children) {
            collectBoneExtents(child, ps, out);
        }
        ps.popPose();
    }
}
