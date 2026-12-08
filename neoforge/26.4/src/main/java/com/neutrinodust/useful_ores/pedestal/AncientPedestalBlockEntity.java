package com.neutrinodust.useful_ores.pedestal;

import com.neutrinodust.useful_ores.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class AncientPedestalBlockEntity extends BlockEntity {

    public AncientPedestalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ANCIENT_PEDESTAL.get(), pos, state);
    }
}

