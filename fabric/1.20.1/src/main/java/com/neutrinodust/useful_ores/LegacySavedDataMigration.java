package com.neutrinodust.useful_ores;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class LegacySavedDataMigration {
    private static final String LEGACY_COLON_PREFIX = Constants.MOD_ID + ":";
    private static final String DAT_SUFFIX = ".dat";
    private static final String TEMP_SUFFIX = ".migrating.tmp";

    private LegacySavedDataMigration() {}

    public static void onLevelLoad(MinecraftServer server, ServerLevel level) {
        if (server == null || level == null) {
            return;
        }
        try {
            Path worldRoot = server.getWorldPath(LevelResource.ROOT);
            Path dataDir = DimensionType.getStorageFolder(level.dimension(), worldRoot).resolve("data");
            migrateDataDir(dataDir);
        } catch (RuntimeException e) {
            Constants.LOG.warn("[useful_ores] Unexpected error during legacy saved-data migration for {}",
                    level.dimension(), e);
        }
    }

    public static void migrateServer(MinecraftServer server) {
        if (server == null) {
            return;
        }
        try {
            Path worldRoot = server.getWorldPath(LevelResource.ROOT);
            migrateDataDir(worldRoot.resolve("data"));
            for (ServerLevel level : server.getAllLevels()) {
                Path dataDir = DimensionType.getStorageFolder(level.dimension(), worldRoot).resolve("data");
                migrateDataDir(dataDir);
            }
        } catch (RuntimeException e) {
            Constants.LOG.warn("[useful_ores] Unexpected error during legacy saved-data migration", e);
        }
    }

    private static void migrateDataDir(Path dataDir) {
        if (!Files.isDirectory(dataDir)) {
            return;
        }
        for (String name : ModSavedData.ALL_NAMES) {
            migrateOne(dataDir, name);
        }
    }

    private static void migrateOne(Path dataDir, String name) {
        String targetFileName = ModSavedData.id(name) + DAT_SUFFIX;
        Path targetPath = dataDir.resolve(targetFileName);

        Path colonLegacy = resolveLegacyPath(dataDir, LEGACY_COLON_PREFIX + name + DAT_SUFFIX);
        if (colonLegacy != null && Files.isRegularFile(colonLegacy)) {
            performMigration(dataDir, colonLegacy, targetPath, targetFileName);
            return;
        }

        Path unprefixedLegacy = resolveLegacyPath(dataDir, name + DAT_SUFFIX);
        if (unprefixedLegacy != null && Files.isRegularFile(unprefixedLegacy)) {
            if (!looksLikeModSavedData(unprefixedLegacy, name)) {
                return;
            }
            performMigration(dataDir, unprefixedLegacy, targetPath, targetFileName);
        }
    }

    private static void performMigration(Path dataDir, Path legacyPath, Path targetPath, String targetFileName) {
        if (Files.exists(targetPath)) {
            Constants.LOG.warn(
                    "[useful_ores] Both legacy saved data {} and target {} exist; leaving both untouched",
                    legacyPath, targetPath);
            return;
        }

        Path tempPath = dataDir.resolve(targetFileName + TEMP_SUFFIX);
        try {
            Files.copy(legacyPath, tempPath, StandardCopyOption.REPLACE_EXISTING);
            if (!moveIntoPlace(tempPath, targetPath, legacyPath)) {
                return;
            }
        } catch (IOException | RuntimeException e) {
            cleanupTemp(tempPath);
            Constants.LOG.warn("[useful_ores] Failed to migrate legacy saved data {} -> {}",
                    legacyPath, targetPath, e);
            return;
        }

        try {
            Files.deleteIfExists(legacyPath);
        } catch (IOException | RuntimeException e) {
            Constants.LOG.warn(
                    "[useful_ores] Migrated saved data to {} but could not delete legacy file {}",
                    targetPath, legacyPath, e);
        }

        Constants.LOG.info("[useful_ores] Migrated legacy saved data {} -> {}",
                legacyPath.getFileName(), targetPath.getFileName());
    }

    private static CompoundTag readCompressedTag(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            return NbtIo.readCompressed(in);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static boolean looksLikeModSavedData(Path file, String name) {
        CompoundTag root = readCompressedTag(file);
        if (root == null || !root.contains("data", Tag.TAG_COMPOUND)) {
            return false;
        }
        CompoundTag outer = root.getCompound("data");
        Tag payload = outer.contains("data") ? outer.get("data") : outer;
        if (payload == null) {
            return false;
        }
        if (ModSavedData.BIOLUMINESCENT_BLOCKS.equals(name)
                || ModSavedData.BLASTPROOF_BLOCKS.equals(name)
                || ModSavedData.PHOSGENE_POWDER_BLOCKS.equals(name)
                || ModSavedData.CHEST_LOCKS.equals(name)
                || ModSavedData.ENDERIUM_PENDING_LAUNCH.equals(name)) {
            return payload.getId() == Tag.TAG_LIST || payload.getId() == Tag.TAG_LONG_ARRAY
                    || (payload instanceof CompoundTag c && !c.isEmpty());
        }
        return payload instanceof CompoundTag;
    }

    private static Path resolveLegacyPath(Path dataDir, String fileName) {
        try {
            return dataDir.resolve(fileName);
        } catch (InvalidPathException e) {
            return null;
        }
    }

    private static boolean moveIntoPlace(Path tempPath, Path targetPath, Path legacyPath) throws IOException {
        if (Files.exists(targetPath)) {
            cleanupTemp(tempPath);
            Constants.LOG.warn(
                    "[useful_ores] Target saved data {} already exists during migration of {}; leaving both untouched",
                    targetPath, legacyPath);
            return false;
        }
        try {
            Files.move(tempPath, targetPath, StandardCopyOption.ATOMIC_MOVE);
            return true;
        } catch (AtomicMoveNotSupportedException e) {
            if (Files.exists(targetPath)) {
                cleanupTemp(tempPath);
                Constants.LOG.warn(
                        "[useful_ores] Target saved data {} already exists during migration of {}; leaving both untouched",
                        targetPath, legacyPath);
                return false;
            }
            Files.move(tempPath, targetPath);
            return true;
        }
    }

    private static void cleanupTemp(Path tempPath) {
        try {
            Files.deleteIfExists(tempPath);
        } catch (IOException | RuntimeException ignored) {
        }
    }
}
