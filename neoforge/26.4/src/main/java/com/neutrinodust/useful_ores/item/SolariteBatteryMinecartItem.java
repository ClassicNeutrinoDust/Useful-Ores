package com.neutrinodust.useful_ores.item;

import com.neutrinodust.useful_ores.entity.SolariteBatteryMinecartEntity;
import com.neutrinodust.useful_ores.init.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.gameevent.GameEvent;

public class SolariteBatteryMinecartItem extends MinecartItem {

    public SolariteBatteryMinecartItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(BlockTags.RAILS)) {
            return InteractionResult.FAIL;
        }
        ItemStack stack = context.getItemInHand();
        if (level instanceof ServerLevel serverLevel) {
            RailShape shape = state.getBlock() instanceof BaseRailBlock rail
                    ? state.getValue(rail.getShapeProperty())
                    : RailShape.NORTH_SOUTH;
            double yOffset = shape.isSlope() ? 0.5 : 0.0;
            SolariteBatteryMinecartEntity cart = new SolariteBatteryMinecartEntity(
                    ModEntities.SOLARITE_BATTERY_MINECART.get(), serverLevel);
            cart.setPos(pos.getX() + 0.5, pos.getY() + 0.0625 + yOffset, pos.getZ() + 0.5);
            if (stack.has(DataComponents.CUSTOM_NAME)) {
                cart.setCustomName(stack.getHoverName());
            }
            serverLevel.addFreshEntity(cart);
            serverLevel.gameEvent(GameEvent.ENTITY_PLACE, pos, GameEvent.Context.of(context.getPlayer(), state));
        }
        stack.shrink(1);
        return InteractionResult.SUCCESS;
    }
}

