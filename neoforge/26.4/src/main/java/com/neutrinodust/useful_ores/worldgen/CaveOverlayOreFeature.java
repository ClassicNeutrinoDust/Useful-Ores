package com.neutrinodust.useful_ores.worldgen;

import com.mojang.serialization.MapCodec;
import com.neutrinodust.useful_ores.UsefulOresMod;
import com.neutrinodust.useful_ores.block.CaveOreBlock;
import com.neutrinodust.useful_ores.block.CaveOreOverlay;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.BulkSectionAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.AbstractOreFeature;
import net.minecraft.world.level.levelgen.feature.BlockReplacement;

import java.util.BitSet;
import java.util.List;

public class CaveOverlayOreFeature extends AbstractOreFeature {

    public static final MapCodec<CaveOverlayOreFeature> CODEC =
            AbstractOreFeature.makeCodec(CaveOverlayOreFeature::new);

    public static final TagKey<Biome> SULFUR_BIOMES = TagKey.create(
            Registries.BIOME, Identifier.fromNamespaceAndPath("useful_ores", "cave_overlay/sulfur"));
    public static final TagKey<Biome> ICE_BIOMES = TagKey.create(
            Registries.BIOME, Identifier.fromNamespaceAndPath("useful_ores", "cave_overlay/ice"));
    public static final TagKey<Block> SULFUR_CAVE_INDICATORS = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath("useful_ores", "sulfur_cave_indicators"));

    private static final int[][] BIOME_OFFSETS_CARDINAL = {
            {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}
    };
    private static final int[][] BIOME_OFFSETS_DIAGONAL = {
            {1, 0, 1}, {1, 0, -1}, {-1, 0, 1}, {-1, 0, -1},
            {1, 1, 0}, {1, -1, 0}, {-1, 1, 0}, {-1, -1, 0}
    };
    private static final int[][] XZ_SAMPLE_OFFSETS = {
            {0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1},
            {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };

    public CaveOverlayOreFeature(List<BlockReplacement> targetStates, int size, float discardChanceOnAirExposure) {
        super(targetStates, size, discardChanceOnAirExposure);
    }

    @Override
    public MapCodec<CaveOverlayOreFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator chunkGenerator, RandomSource random, BlockPos origin) {
        if (UsefulOresMod.isVanillaMode()) return false;
        float angle = random.nextFloat() * (float) Math.PI;
        float span = (float) this.size / 8.0F;
        int padding = Mth.ceil(((float) this.size / 16.0F * 2.0F + 1.0F) / 2.0F);
        double x0 = origin.getX() + Math.sin(angle) * span;
        double x1 = origin.getX() - Math.sin(angle) * span;
        double z0 = origin.getZ() + Math.cos(angle) * span;
        double z1 = origin.getZ() - Math.cos(angle) * span;
        double y0 = origin.getY() + random.nextInt(3) - 2;
        double y1 = origin.getY() + random.nextInt(3) - 2;
        int minX = origin.getX() - Mth.ceil(span) - padding;
        int minY = origin.getY() - 2 - padding;
        int minZ = origin.getZ() - Mth.ceil(span) - padding;
        int width = 2 * (Mth.ceil(span) + padding);
        int height = 2 * (2 + padding);

        if (level.anyHeightMatches(Heightmap.Types.OCEAN_FLOOR_WG,
                minX, minZ, minX + width - 1, minZ + width - 1, minY, Integer.MAX_VALUE)) {
            return this.doPlace(level, random, x0, x1, z0, z1, y0, y1, minX, minY, minZ, width, height);
        }
        return false;
    }

    protected boolean doPlace(
            WorldGenLevel level,
            RandomSource random,
            double x0, double x1,
            double z0, double z1,
            double y0, double y1,
            int minX, int minY, int minZ,
            int width, int height
    ) {
        int placed = 0;
        BitSet placedMask = new BitSet(width * height * width);
        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos biomeScratch = new BlockPos.MutableBlockPos();
        int count = this.size;
        double[] spheres = new double[count * 4];

        for (int i = 0; i < count; i++) {
            float t = (float) i / (float) count;
            double sx = Mth.lerp(t, x0, x1);
            double sy = Mth.lerp(t, y0, y1);
            double sz = Mth.lerp(t, z0, z1);
            double rScale = random.nextDouble() * count / 16.0;
            double r = ((Mth.sin((float) Math.PI * t) + 1.0F) * rScale + 1.0) / 2.0;
            spheres[i * 4] = sx;
            spheres[i * 4 + 1] = sy;
            spheres[i * 4 + 2] = sz;
            spheres[i * 4 + 3] = r;
        }

        for (int i = 0; i < count - 1; i++) {
            if (spheres[i * 4 + 3] <= 0.0) continue;
            for (int j = i + 1; j < count; j++) {
                if (spheres[j * 4 + 3] <= 0.0) continue;
                double dx = spheres[i * 4] - spheres[j * 4];
                double dy = spheres[i * 4 + 1] - spheres[j * 4 + 1];
                double dz = spheres[i * 4 + 2] - spheres[j * 4 + 2];
                double dr = spheres[i * 4 + 3] - spheres[j * 4 + 3];
                if (dr * dr > dx * dx + dy * dy + dz * dz) {
                    if (dr > 0.0) {
                        spheres[j * 4 + 3] = -1.0;
                    } else {
                        spheres[i * 4 + 3] = -1.0;
                    }
                }
            }
        }

        int centerX = Mth.floor((x0 + x1) * 0.5);
        int centerY = Mth.floor((y0 + y1) * 0.5);
        int centerZ = Mth.floor((z0 + z1) * 0.5);
        int worldMinY = level.getMinY();
        int worldMaxY = level.getMaxY() - 1;

        boolean veinChecked = false;
        boolean veinNearSulfur = false;
        boolean veinNearIce = false;
        boolean veinAllIce = false;

        try (BulkSectionAccess access = new BulkSectionAccess(level)) {
            for (int i = 0; i < count; i++) {
                double r = spheres[i * 4 + 3];
                if (r < 0.0) continue;

                double sx = spheres[i * 4];
                double sy = spheres[i * 4 + 1];
                double sz = spheres[i * 4 + 2];

                int startX = Math.max(Mth.floor(sx - r), minX);
                int startY = Math.max(Mth.floor(sy - r), minY);
                int startZ = Math.max(Mth.floor(sz - r), minZ);
                int endX = Math.max(Mth.floor(sx + r), startX);
                int endY = Math.max(Mth.floor(sy + r), startY);
                int endZ = Math.max(Mth.floor(sz + r), startZ);

                for (int x = startX; x <= endX; x++) {
                    double nx = (x + 0.5 - sx) / r;
                    if (nx * nx >= 1.0) continue;

                    for (int y = startY; y <= endY; y++) {
                        double ny = (y + 0.5 - sy) / r;
                        if (nx * nx + ny * ny >= 1.0) continue;

                        for (int z = startZ; z <= endZ; z++) {
                            double nz = (z + 0.5 - sz) / r;
                            if (nx * nx + ny * ny + nz * nz >= 1.0) continue;
                            if (level.isOutsideBuildHeight(y)) continue;

                            int bitIdx = (x - minX) + (y - minY) * width + (z - minZ) * width * height;
                            if (placedMask.get(bitIdx)) continue;
                            placedMask.set(bitIdx);

                            mutablePos.set(x, y, z);
                            if (!level.ensureCanWrite(mutablePos)) continue;

                            LevelChunkSection section = access.getSection(mutablePos);
                            if (section == null) continue;

                            int lx = SectionPos.sectionRelative(x);
                            int ly = SectionPos.sectionRelative(y);
                            int lz = SectionPos.sectionRelative(z);
                            BlockState existing = section.getBlockState(lx, ly, lz);

                            for (BlockReplacement target : this.targetStates) {
                                if (!target.target().test(existing, mutablePos, random)) continue;
                                if (this.checkAirExposure(access::getBlockState, random, mutablePos)) {
                                    BlockState toPlace = target.state();
                                    if (toPlace.getBlock() instanceof CaveOreBlock) {
                                        if (!veinChecked) {
                                            veinChecked = true;
                                            int sampledCols = 0;
                                            int iceCols = 0;

                                            for (int[] xz : XZ_SAMPLE_OFFSETS) {
                                                int colX = centerX + xz[0] * 8;
                                                int colZ = centerZ + xz[1] * 8;
                                                Holder<Biome> b3d = getCachedBiome(level, biomeScratch, colX, centerY, colZ);
                                                boolean colIce = false;
                                                if (b3d != null) {
                                                    if (b3d.is(SULFUR_BIOMES)) veinNearSulfur = true;
                                                    if (b3d.is(ICE_BIOMES)) colIce = true;
                                                }

                                                biomeScratch.set(colX, worldMinY, colZ);
                                                boolean canWriteSurf = level.ensureCanWrite(biomeScratch);
                                                if (canWriteSurf) {
                                                    int surfaceY = Math.clamp(
                                                            level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, colX, colZ),
                                                            worldMinY, worldMaxY);
                                                    Holder<Biome> bSurf = level.getBiome(colX, surfaceY, colZ);
                                                    Holder<Biome> bSubSurf = level.getBiome(colX, Math.max(worldMinY, surfaceY - 4), colZ);
                                                    if (bSurf.is(ICE_BIOMES) || bSubSurf.is(ICE_BIOMES)) {
                                                        colIce = true;
                                                    }
                                                }

                                                if (colIce) {
                                                    veinNearIce = true;
                                                    iceCols++;
                                                }
                                                if (b3d != null || canWriteSurf) {
                                                    sampledCols++;
                                                }
                                            }

                                            for (int[] xz : new int[][]{{12, 0}, {-12, 0}, {0, 12}, {0, -12}}) {
                                                Holder<Biome> b12 = getCachedBiome(level, biomeScratch, centerX + xz[0], centerY, centerZ + xz[1]);
                                                if (b12 != null) {
                                                    if (b12.is(SULFUR_BIOMES)) veinNearSulfur = true;
                                                    if (b12.is(ICE_BIOMES)) veinNearIce = true;
                                                }
                                            }

                                            for (int dy : new int[]{-12, -8, -4, 4, 8, 12}) {
                                                Holder<Biome> bY = getCachedBiome(level, biomeScratch, centerX, centerY + dy, centerZ);
                                                if (bY != null) {
                                                    if (bY.is(SULFUR_BIOMES)) veinNearSulfur = true;
                                                    if (bY.is(ICE_BIOMES)) veinNearIce = true;
                                                }
                                            }

                                            veinAllIce = !veinNearSulfur && sampledCols > 0 && iceCols == sampledCols;
                                        }

                                        CaveOreOverlay overlay;
                                        if (!veinNearSulfur && !veinNearIce) {
                                            overlay = CaveOreOverlay.NONE;
                                        } else if (veinAllIce) {
                                            overlay = CaveOreOverlay.ICE;
                                        } else {
                                            overlay = resolveOverlay(level, access, mutablePos, biomeScratch, veinNearSulfur, veinNearIce);
                                        }
                                        if (overlay != CaveOreOverlay.NONE) {
                                            toPlace = toPlace.setValue(CaveOreBlock.OVERLAY, overlay);
                                        }
                                    }
                                    section.setBlockState(lx, ly, lz, toPlace, false);
                                    placed++;
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        }

        return placed > 0;
    }

    private static Holder<Biome> getCachedBiome(WorldGenLevel level, BlockPos.MutableBlockPos scratch, int x, int y, int z) {
        int clampedY = Math.clamp(y, level.getMinY(), level.getMaxY() - 1);
        scratch.set(x, clampedY, z);
        if (!level.ensureCanWrite(scratch)) {
            return null;
        }
        return level.getBiome(x, clampedY, z);
    }

    private static CaveOreOverlay resolveOverlay(
            WorldGenLevel level,
            BulkSectionAccess access,
            BlockPos pos,
            BlockPos.MutableBlockPos biomeScratch,
            boolean checkSulfur,
            boolean checkIce
    ) {
        Holder<Biome> centerBiome = getCachedBiome(level, biomeScratch, pos.getX(), pos.getY(), pos.getZ());

        if (checkSulfur) {
            if ((centerBiome != null && centerBiome.is(SULFUR_BIOMES))
                    || hasBiomeNearby3D(level, biomeScratch, pos, SULFUR_BIOMES, 4, true)
                    || hasBiomeNearby3D(level, biomeScratch, pos, SULFUR_BIOMES, 8, true)
                    || hasIndicatorBlockNearby(level, access, pos, SULFUR_CAVE_INDICATORS, 2)) {
                return CaveOreOverlay.SULFUR;
            }
        }

        if (checkIce) {
            if ((centerBiome != null && centerBiome.is(ICE_BIOMES))
                    || hasBiomeNearby3D(level, biomeScratch, pos, ICE_BIOMES, 4, true)
                    || hasBiomeNearby3D(level, biomeScratch, pos, ICE_BIOMES, 8, true)
                    || hasBiomeNearby3D(level, biomeScratch, pos, ICE_BIOMES, 12, false)
                    || hasSurfaceBiomeNearby(level, biomeScratch, pos.getX(), pos.getZ(), ICE_BIOMES, 8)) {
                return CaveOreOverlay.ICE;
            }
        }

        return CaveOreOverlay.NONE;
    }

    private static boolean hasBiomeNearby3D(
            WorldGenLevel level,
            BlockPos.MutableBlockPos biomeScratch,
            BlockPos pos,
            TagKey<Biome> tag,
            int radius,
            boolean includeDiagonals
    ) {
        for (int[] off : BIOME_OFFSETS_CARDINAL) {
            Holder<Biome> b = getCachedBiome(
                    level, biomeScratch,
                    pos.getX() + off[0] * radius,
                    pos.getY() + off[1] * radius,
                    pos.getZ() + off[2] * radius);
            if (b != null && b.is(tag)) return true;
        }
        if (includeDiagonals) {
            for (int[] off : BIOME_OFFSETS_DIAGONAL) {
                Holder<Biome> b = getCachedBiome(
                        level, biomeScratch,
                        pos.getX() + off[0] * radius,
                        pos.getY() + off[1] * radius,
                        pos.getZ() + off[2] * radius);
                if (b != null && b.is(tag)) return true;
            }
        }
        return false;
    }

    private static boolean hasSurfaceBiomeNearby(
            WorldGenLevel level,
            BlockPos.MutableBlockPos biomeScratch,
            int x,
            int z,
            TagKey<Biome> tag,
            int radius
    ) {
        int minY = level.getMinY();
        int maxY = level.getMaxY() - 1;

        for (int[] xz : XZ_SAMPLE_OFFSETS) {
            int sx = x + xz[0] * radius;
            int sz = z + xz[1] * radius;
            biomeScratch.set(sx, minY, sz);
            if (!level.ensureCanWrite(biomeScratch)) continue;
            int surfaceY = Math.clamp(level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, sx, sz), minY, maxY);
            if (level.getBiome(sx, surfaceY, sz).is(tag)) return true;
            if (level.getBiome(sx, Math.max(minY, surfaceY - 4), sz).is(tag)) return true;
        }
        return false;
    }

    private static boolean hasIndicatorBlockNearby(
            WorldGenLevel level,
            BulkSectionAccess access,
            BlockPos pos,
            TagKey<Block> tag,
            int radius
    ) {
        int minY = level.getMinY();
        int maxY = level.getMaxY() - 1;
        BlockPos.MutableBlockPos check = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                int cy = pos.getY() + dy;
                if (cy < minY || cy > maxY) continue;
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    check.set(pos.getX() + dx, cy, pos.getZ() + dz);
                    if (level.ensureCanWrite(check) && access.getBlockState(check).is(tag)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
