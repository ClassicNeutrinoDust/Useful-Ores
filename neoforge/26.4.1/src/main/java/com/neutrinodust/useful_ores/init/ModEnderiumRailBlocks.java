package com.neutrinodust.useful_ores.init;

import com.neutrinodust.useful_ores.block.rail.EnderiumRailBlock;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;

public class ModEnderiumRailBlocks {

    public static final DeferredBlock<Block> ENDERIUM_RAIL = ModRegisters.registerBlock(
        "enderium_rail",
        props -> new EnderiumRailBlock(props),
        railProperties(),
        new Item.Properties()
    );

    private static BlockBehaviour.Properties railProperties() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_CYAN)
            .noCollision()
            .strength(0.9F)
            .sound(BlockSoundSets.METAL)
            .pushReaction(PushReaction.POPPED);
    }

    public static void init(IEventBus bus) {
    }
}

