package com.neutrinodust.useful_ores;

import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.regex.Pattern;

public final class ModSavedData {
    public static final String BIOLUMINESCENT_BLOCKS = "bioluminescent_blocks";
    public static final String CHEST_LOCKS = "chest_locks";
    public static final String PHOSGENE_POWDER_BLOCKS = "phosgene_powder_blocks";
    public static final String ENDERIUM_PENDING_LAUNCH = "enderium_pending_launch";
    public static final String WIRELESS_RELAY_NETWORK = "wireless_relay_network";
    public static final String ANCIENT_PEDESTAL_MAP_ASSIGNMENTS = "ancient_pedestal_map_assignments";
    public static final String BLASTPROOF_BLOCKS = "blastproof_blocks";

    public static final List<String> ALL_NAMES = List.of(
            BIOLUMINESCENT_BLOCKS,
            CHEST_LOCKS,
            PHOSGENE_POWDER_BLOCKS,
            ENDERIUM_PENDING_LAUNCH,
            WIRELESS_RELAY_NETWORK,
            ANCIENT_PEDESTAL_MAP_ASSIGNMENTS,
            BLASTPROOF_BLOCKS
    );

    private static final Pattern VALID_NAME = Pattern.compile("^[a-z0-9_]+$");

    private ModSavedData() {}

    public static Identifier id(String name) {
        if (name == null || !VALID_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException(
                    "Invalid saved-data name '" + name + "': must be non-empty and match [a-z0-9_]+");
        }
        return Identifier.fromNamespaceAndPath(Constants.MOD_ID, name);
    }
}
