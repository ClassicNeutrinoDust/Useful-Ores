package com.neutrinodust.useful_ores;

import com.mojang.serialization.Codec;
import com.neutrinodust.useful_ores.bioluminescence.BioluminescentBlockData;
import com.neutrinodust.useful_ores.blastproof.BlastproofBlockData;
import com.neutrinodust.useful_ores.block.WirelessRelayNetworkData;
import com.neutrinodust.useful_ores.block.rail.EnderiumPendingLaunchData;
import com.neutrinodust.useful_ores.lock.ChestLockData;
import com.neutrinodust.useful_ores.pedestal.AncientPedestalMapAssignments;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public final class LegacySavedDataMigration {
    private static final String PREFIX_UNDERSCORE = Constants.MOD_ID + "_";
    private static final String PREFIX_COLON = Constants.MOD_ID + ":";
    private static final String DAT_SUFFIX = ".dat";
    private static final String TEMP_SUFFIX = ".migrating.tmp";

    private LegacySavedDataMigration() {}

    public static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        if (server == null) {
            return;
        }
        migrateLevel(server, level);
    }

    private static void migrateLevel(MinecraftServer server, ServerLevel level) {
        try {
            Path worldRoot = server.getWorldPath(LevelResource.ROOT);
            ResourceKey<Level> dimension = level.dimension();
            Path legacyDataDir = resolveLegacyDataDir(worldRoot, dimension);
            if (!Files.isDirectory(legacyDataDir)) {
                return;
            }

            Identifier dimId = dimension.identifier();
            Path targetNamespaceDir = worldRoot
                    .resolve("dimensions")
                    .resolve(dimId.getNamespace())
                    .resolve(dimId.getPath())
                    .resolve("data")
                    .resolve(Constants.MOD_ID);

            boolean migratedAny = false;
            for (String name : ModSavedData.ALL_NAMES) {
                migratedAny |= migrateOne(legacyDataDir, targetNamespaceDir, name);
            }

            if (migratedAny && (dimension.equals(Level.NETHER) || dimension.equals(Level.END))) {
                deleteDirIfEmpty(legacyDataDir);
                Path legacyDimDir = legacyDataDir.getParent();
                if (legacyDimDir != null) {
                    deleteDirIfEmpty(legacyDimDir);
                }
            }
        } catch (RuntimeException e) {
            Constants.LOG.warn("[useful_ores] Unexpected error during legacy saved-data migration for {}",
                    level.dimension(), e);
        }
    }

    private static Path resolveLegacyDataDir(Path worldRoot, ResourceKey<Level> dimension) {
        if (dimension.equals(Level.OVERWORLD)) {
            return worldRoot.resolve("data");
        }
        if (dimension.equals(Level.NETHER)) {
            return worldRoot.resolve("DIM-1").resolve("data");
        }
        if (dimension.equals(Level.END)) {
            return worldRoot.resolve("DIM1").resolve("data");
        }
        Identifier dimId = dimension.identifier();
        return worldRoot
                .resolve("dimensions")
                .resolve(dimId.getNamespace())
                .resolve(dimId.getPath())
                .resolve("data");
    }

    private static boolean migrateOne(Path legacyDataDir, Path targetNamespaceDir, String name) {
        Path targetPath = targetNamespaceDir.resolve(name + DAT_SUFFIX);

        Path underscoreLegacy = legacyDataDir.resolve(PREFIX_UNDERSCORE + name + DAT_SUFFIX);
        if (Files.isRegularFile(underscoreLegacy)) {
            return moveLegacyFile(underscoreLegacy, targetPath, false, name);
        }

        Path colonLegacy = resolveColonPath(legacyDataDir, PREFIX_COLON + name + DAT_SUFFIX);
        if (colonLegacy != null && Files.isRegularFile(colonLegacy)) {
            return moveLegacyFile(colonLegacy, targetPath, false, name);
        }

        Path unprefixedLegacy = legacyDataDir.resolve(name + DAT_SUFFIX);
        if (Files.isRegularFile(unprefixedLegacy)) {
            return moveLegacyFile(unprefixedLegacy, targetPath, true, name);
        }

        return false;
    }

    private static boolean moveLegacyFile(Path legacyPath, Path targetPath, boolean validateSchema, String name) {
        if (Files.exists(targetPath)) {
            Constants.LOG.warn(
                    "[useful_ores] Both legacy saved data {} and target {} exist; leaving both untouched",
                    legacyPath, targetPath);
            return false;
        }

        if (validateSchema && !matchesUsefulOresSchema(legacyPath, name)) {
            Constants.LOG.warn(
                    "[useful_ores] Skipping unprefixed saved data {}: content does not match Useful Ores schema (may belong to another mod)",
                    legacyPath);
            return false;
        }

        Path targetDir = targetPath.getParent();
        Path tempPath = targetDir.resolve(targetPath.getFileName().toString() + TEMP_SUFFIX);
        try {
            Files.createDirectories(targetDir);
            Files.copy(legacyPath, tempPath, StandardCopyOption.REPLACE_EXISTING);
            if (!moveIntoPlace(tempPath, targetPath, legacyPath)) {
                return false;
            }
        } catch (IOException | RuntimeException e) {
            cleanupTemp(tempPath);
            Constants.LOG.warn("[useful_ores] Failed to migrate legacy saved data {} -> {}",
                    legacyPath, targetPath, e);
            return false;
        }

        try {
            Files.deleteIfExists(legacyPath);
        } catch (IOException | RuntimeException e) {
            Constants.LOG.warn(
                    "[useful_ores] Migrated saved data to {} but could not delete legacy file {}",
                    targetPath, legacyPath, e);
        }

        Constants.LOG.info("[useful_ores] Migrated legacy saved data {} -> {}",
                legacyPath, targetPath);
        return true;
    }

    private static boolean matchesUsefulOresSchema(Path file, String name) {
        CompoundTag root;
        try {
            root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        } catch (IOException | RuntimeException e) {
            Constants.LOG.warn("[useful_ores] Could not read candidate legacy saved data {} as compressed NBT",
                    file, e);
            return false;
        }

        Tag dataTag = root.get("data");
        if (dataTag == null) {
            return false;
        }

        return switch (name) {
            case ModSavedData.BIOLUMINESCENT_BLOCKS ->
                    BioluminescentBlockData.CODEC.parse(NbtOps.INSTANCE, dataTag).result().isPresent();
            case ModSavedData.CHEST_LOCKS ->
                    ChestLockData.CODEC.parse(NbtOps.INSTANCE, dataTag).result().isPresent();
            case ModSavedData.PHOSGENE_POWDER_BLOCKS ->
                    matchesPhosgeneSchema(dataTag);
            case ModSavedData.ENDERIUM_PENDING_LAUNCH ->
                    EnderiumPendingLaunchData.CODEC.parse(NbtOps.INSTANCE, dataTag).result().isPresent();
            case ModSavedData.WIRELESS_RELAY_NETWORK ->
                    WirelessRelayNetworkData.CODEC.parse(NbtOps.INSTANCE, dataTag).result().isPresent();
            case ModSavedData.ANCIENT_PEDESTAL_MAP_ASSIGNMENTS ->
                    AncientPedestalMapAssignments.CODEC.parse(NbtOps.INSTANCE, dataTag).result().isPresent();
            case ModSavedData.BLASTPROOF_BLOCKS ->
                    BlastproofBlockData.CODEC.parse(NbtOps.INSTANCE, dataTag).result().isPresent();
            default -> false;
        };
    }

    private static boolean matchesPhosgeneSchema(Tag dataTag) {
        Optional<List<String>> parsed = Codec.STRING.listOf().parse(NbtOps.INSTANCE, dataTag).result();
        if (parsed.isEmpty()) {
            return false;
        }
        for (String encoded : parsed.get()) {
            String[] parts = encoded.split("\\|", 4);
            if (parts.length != 4 || parts[1].isEmpty()) {
                return false;
            }
            try {
                Long.parseLong(parts[0]);
                Long.parseLong(parts[2]);
                Integer.parseInt(parts[3]);
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return true;
    }

    private static Path resolveColonPath(Path dataDir, String fileName) {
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

    private static void deleteDirIfEmpty(Path dir) {
        try (Stream<Path> entries = Files.list(dir)) {
            if (entries.findAny().isEmpty()) {
                Files.deleteIfExists(dir);
            }
        } catch (IOException | RuntimeException ignored) {
        }
    }
}
