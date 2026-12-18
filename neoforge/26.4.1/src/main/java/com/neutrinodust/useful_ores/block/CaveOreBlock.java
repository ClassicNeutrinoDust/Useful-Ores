package com.neutrinodust.useful_ores.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public class CaveOreBlock extends Block {
    public static final EnumProperty<CaveOreOverlay> OVERLAY =
            EnumProperty.create("overlay", CaveOreOverlay.class);

    public CaveOreBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(OVERLAY, CaveOreOverlay.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OVERLAY);
    }
}
