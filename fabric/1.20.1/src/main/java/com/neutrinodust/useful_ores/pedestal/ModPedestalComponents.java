package com.neutrinodust.useful_ores.pedestal;

import com.mojang.serialization.Codec;
import com.neutrinodust.useful_ores.util.ModComponent;
import net.minecraft.core.GlobalPos;

public class ModPedestalComponents {
    public static final ModComponent<GlobalPos> LINKED_PEDESTAL = ModComponent.of("linked_pedestal", GlobalPos.CODEC);
    public static final ModComponent<Boolean> UNRESOLVED_PEDESTAL_MAP = ModComponent.of("unresolved_pedestal_map", Codec.BOOL);

    public static void init() {
    }
}
