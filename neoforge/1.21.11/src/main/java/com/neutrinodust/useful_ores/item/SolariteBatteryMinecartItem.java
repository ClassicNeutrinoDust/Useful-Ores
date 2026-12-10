package com.neutrinodust.useful_ores.item;

import com.neutrinodust.useful_ores.entity.SolariteBatteryMinecartEntity;
import com.neutrinodust.useful_ores.init.ModEntities;
import com.neutrinodust.useful_ores.solar.ModSolarComponents;
import com.neutrinodust.useful_ores.solar.SolarBatteryItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.function.Consumer;

public class SolariteBatteryMinecartItem extends MinecartItem {

    public SolariteBatteryMinecartItem(Properties properties) {
        super(ModEntities.SOLARITE_BATTERY_MINECART.get(), properties);
    }

    public static int getEnergy(ItemStack stack) {
        Integer value = stack.get(ModSolarComponents.BATTERY_ENERGY.get());
        return value == null ? SolarBatteryItem.MAX_ENERGY : Math.max(0, Math.min(SolarBatteryItem.MAX_ENERGY, value));
    }

    public static void setEnergy(ItemStack stack, int energy) {
        stack.set(ModSolarComponents.BATTERY_ENERGY.get(), Math.max(0, Math.min(SolarBatteryItem.MAX_ENERGY, energy)));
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
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        int pct = Math.round(100.0F * getEnergy(stack) / SolarBatteryItem.MAX_ENERGY);
        tooltip.accept(Component.translatable("item.useful_ores.solar_battery.charge", pct)
                .withStyle(pct > 0 ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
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
            boolean ascending = shape == RailShape.ASCENDING_EAST || shape == RailShape.ASCENDING_WEST
                    || shape == RailShape.ASCENDING_NORTH || shape == RailShape.ASCENDING_SOUTH;
            double yOffset = ascending ? 0.5 : 0.0;
            SolariteBatteryMinecartEntity cart = new SolariteBatteryMinecartEntity(ModEntities.SOLARITE_BATTERY_MINECART.get(), serverLevel);
            cart.setPos(pos.getX() + 0.5, pos.getY() + 0.0625 + yOffset, pos.getZ() + 0.5);
            cart.setBatteryLevel(getEnergy(stack) / (float) SolarBatteryItem.MAX_ENERGY);
            if (stack.has(DataComponents.CUSTOM_NAME)) {
                cart.setCustomName(stack.getHoverName());
            }
            serverLevel.addFreshEntity(cart);
            serverLevel.gameEvent(GameEvent.ENTITY_PLACE, pos, GameEvent.Context.of(context.getPlayer(), state));
        }
        if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.SUCCESS;
    }
}
