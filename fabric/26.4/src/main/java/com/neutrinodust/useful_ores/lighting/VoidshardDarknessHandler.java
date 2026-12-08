package com.neutrinodust.useful_ores.lighting;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public class VoidshardDarknessHandler {

    public static final VoidshardDarknessHandler INSTANCE = new VoidshardDarknessHandler();

    private static final int RADIUS = 6;
    private static final int RADIUS_SQ = RADIUS * RADIUS;

    private static final int SCAN_INTERVAL_TICKS = 10;
    private static final int EFFECT_DURATION_TICKS = 30;

    public void onPlayerTick(Player player) {
        if (player.level().isClientSide()) return;
        if (player.tickCount % SCAN_INTERVAL_TICKS != 0) return;

        if (isNearVoidshardDarkSource(player.level(), player.blockPosition())) {
            player.addEffect(new MobEffectInstance(
                    MobEffects.DARKNESS,
                    EFFECT_DURATION_TICKS,
                    0,
                    true,
                    false,
                    true
            ));
        }
    }

    private static boolean isVoidshardDarkSource(BlockState state) {
        if (ModVoidshardLightBlocks.VOIDSHARD_LANTERN != null
                && state.is(ModVoidshardLightBlocks.VOIDSHARD_LANTERN.get())) {
            return true;
        }
        if (ModVoidshardLightBlocks.VOIDSHARD_TORCH != null
                && state.is(ModVoidshardLightBlocks.VOIDSHARD_TORCH.get())) {
            return true;
        }
        if (ModVoidshardLightBlocks.VOIDSHARD_WALL_TORCH != null
                && state.is(ModVoidshardLightBlocks.VOIDSHARD_WALL_TORCH.get())) {
            return true;
        }
        return com.neutrinodust.useful_ores.init.ModColoredCampfireBlocks.VOIDSHARD_CAMPFIRE != null
                && state.is(com.neutrinodust.useful_ores.init.ModColoredCampfireBlocks.VOIDSHARD_CAMPFIRE.get())
                && state.hasProperty(CampfireBlock.LIT)
                && state.getValue(CampfireBlock.LIT);
    }

    public boolean isNearVoidshardDarkSource(LevelReader level, BlockPos center) {
        boolean hasLantern = ModVoidshardLightBlocks.VOIDSHARD_LANTERN != null;
        boolean hasTorch = ModVoidshardLightBlocks.VOIDSHARD_TORCH != null;
        boolean hasWallTorch = ModVoidshardLightBlocks.VOIDSHARD_WALL_TORCH != null;
        boolean hasCampfire = com.neutrinodust.useful_ores.init.ModColoredCampfireBlocks.VOIDSHARD_CAMPFIRE != null;
        if (!hasLantern && !hasTorch && !hasWallTorch && !hasCampfire) return false;

        int minX = center.getX() - RADIUS;
        int maxX = center.getX() + RADIUS;
        int minY = Math.max(level.getMinY(), center.getY() - RADIUS);
        int maxY = Math.min(level.getMaxY() - 1, center.getY() + RADIUS);
        int minZ = center.getZ() - RADIUS;
        int maxZ = center.getZ() + RADIUS;
        if (minY > maxY) return false;

        int minChunkX = SectionPos.blockToSectionCoord(minX);
        int maxChunkX = SectionPos.blockToSectionCoord(maxX);
        int minSecY = SectionPos.blockToSectionCoord(minY);
        int maxSecY = SectionPos.blockToSectionCoord(maxY);
        int minChunkZ = SectionPos.blockToSectionCoord(minZ);
        int maxChunkZ = SectionPos.blockToSectionCoord(maxZ);

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            int secMinX = Math.max(minX, cx << 4);
            int secMaxX = Math.min(maxX, (cx << 4) + 15);
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) continue;

                LevelChunkSection[] sections = chunk.getSections();
                int secMinZ = Math.max(minZ, cz << 4);
                int secMaxZ = Math.min(maxZ, (cz << 4) + 15);

                for (int sy = minSecY; sy <= maxSecY; sy++) {
                    int secIdx = level.getSectionIndexFromSectionY(sy);
                    if (secIdx < 0 || secIdx >= sections.length) continue;

                    LevelChunkSection section = sections[secIdx];
                    if (section == null || section.hasOnlyAir() || !section.maybeHas(VoidshardDarknessHandler::isVoidshardDarkSource)) {
                        continue;
                    }

                    int secMinY = Math.max(minY, sy << 4);
                    int secMaxY = Math.min(maxY, (sy << 4) + 15);
                    for (int x = secMinX; x <= secMaxX; x++) {
                        int dx = x - center.getX();
                        for (int y = secMinY; y <= secMaxY; y++) {
                            int dy = y - center.getY();
                            if (dx * dx + dy * dy > RADIUS_SQ) continue;
                            for (int z = secMinZ; z <= secMaxZ; z++) {
                                int dz = z - center.getZ();
                                if (dx * dx + dy * dy + dz * dz > RADIUS_SQ) continue;
                                if (isVoidshardDarkSource(section.getBlockState(x & 15, y & 15, z & 15))) {
                                    return true;
                                }
                            }
                        }
                    }
                }
            }
        }
        return false;
    }
}
