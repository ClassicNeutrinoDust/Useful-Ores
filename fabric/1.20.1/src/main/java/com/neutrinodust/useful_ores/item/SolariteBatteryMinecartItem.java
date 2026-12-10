package com.neutrinodust.useful_ores.item;

import com.neutrinodust.useful_ores.entity.SolariteBatteryMinecartEntity;
import com.neutrinodust.useful_ores.init.ModEntities;
import com.neutrinodust.useful_ores.solar.ModSolarComponents;
import com.neutrinodust.useful_ores.solar.SolarBatteryItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

import java.util.List;

public class SolariteBatteryMinecartItem extends Item {
    public SolariteBatteryMinecartItem(Properties properties) {
        super(properties);
    }

    public static int getEnergy(ItemStack stack) {
        Integer value = ModSolarComponents.BATTERY_ENERGY.get(stack);
        return value == null ? SolarBatteryItem.MAX_ENERGY : Math.max(0, Math.min(SolarBatteryItem.MAX_ENERGY, value));
    }

    public static void setEnergy(ItemStack stack, int energy) {
        ModSolarComponents.BATTERY_ENERGY.set(stack, Math.max(0, Math.min(SolarBatteryItem.MAX_ENERGY, energy)));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * getEnergy(stack) / SolarBatteryItem.MAX_ENERGY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float pct = getEnergy(stack) / (float) SolarBatteryItem.MAX_ENERGY;
        int red = Math.round((1.0F - pct) * 255.0F);
        int green = Math.round(pct * 255.0F);
        return (red << 16) | (green << 8);
    }

    @Override
    public void appendHoverText(ItemStack stack, @javax.annotation.Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        int pct = Math.round(100.0F * getEnergy(stack) / SolarBatteryItem.MAX_ENERGY);
        tooltip.add(Component.translatable("item.useful_ores.solar_battery.charge", pct)
                .withStyle(pct > 0 ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(BlockTags.RAILS)) return InteractionResult.FAIL;
        ItemStack stack = context.getItemInHand();
        if (level instanceof ServerLevel server) {
            RailShape shape = state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.RAIL_SHAPE)
                    ? state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.RAIL_SHAPE)
                    : RailShape.NORTH_SOUTH;
            boolean ascending = shape == RailShape.ASCENDING_EAST || shape == RailShape.ASCENDING_WEST
                    || shape == RailShape.ASCENDING_NORTH || shape == RailShape.ASCENDING_SOUTH;
            double yOffset = ascending ? 0.5625D : 0.0625D;
            SolariteBatteryMinecartEntity cart = new SolariteBatteryMinecartEntity(ModEntities.SOLARITE_BATTERY_MINECART, server);
            cart.setPos(pos.getX() + 0.5D, pos.getY() + yOffset, pos.getZ() + 0.5D);
            cart.setBatteryLevel(getEnergy(stack) / (float) SolarBatteryItem.MAX_ENERGY);
            if (stack.hasCustomHoverName()) cart.setCustomName(stack.getHoverName());
            com.neutrinodust.useful_ores.util.EntityCompat.setOldPosAndRot(cart);
            cart.getBehavior().adjustToRails(pos, state, true);
            cart.getBehavior().lerpSteps.clear();
            cart.setOnRails(true);
            server.addFreshEntity(cart);
            if (context.getPlayer() != null && !context.getPlayer().getAbilities().instabuild) stack.shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
