package com.neutrinodust.useful_ores.pedestal;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

public final class AncientPedestalMapLootFunction implements LootItemFunction {
    private final boolean excludeNearest;

    public AncientPedestalMapLootFunction(boolean excludeNearest) {
        this.excludeNearest = excludeNearest;
    }

    private static final MapCodec<AncientPedestalMapLootFunction> CODEC = MapCodec.unit(
            new AncientPedestalMapLootFunction(false));

    @Override
    public MapCodec<? extends LootItemFunction> codec() {
        return CODEC;
    }

    @Override
    public void validate(ValidationContext context) {
    }

    @Override
    public ItemStack apply(ItemStack stack, LootContext context) {
        var origin = context.getOptional(LootContextParams.ORIGIN);
        if (origin == null) return ItemStack.EMPTY;
        return AncientPedestalMapLogic.createMap(
                context.getLevel(),
                (int) Math.floor(origin.x()),
                (int) Math.floor(origin.z()),
                excludeNearest
        );
    }

    public static final class Builder implements LootItemFunction.Builder {
        private final boolean excludeNearest;

        public Builder(boolean excludeNearest) {
            this.excludeNearest = excludeNearest;
        }

        @Override
        public LootItemFunction build() {
            return new AncientPedestalMapLootFunction(excludeNearest);
        }
    }
}
