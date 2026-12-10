package com.neutrinodust.useful_ores.item;

import com.neutrinodust.useful_ores.init.ModEntities;
import com.neutrinodust.useful_ores.init.ModItems;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

public class ScheeliteArrowItem extends ArrowItem {

    private static final double DAMAGE_MULTIPLIER = 1.5;

    private static final double VANILLA_ARROW_BASE_DAMAGE = 2.0;

    public ScheeliteArrowItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public AbstractArrow createArrow(Level level, ItemStack itemStack, LivingEntity owner, @Nullable ItemStack firedFromWeapon) {
        ScheeliteArrow arrow = new ScheeliteArrow(level, owner, itemStack.copyWithCount(1), firedFromWeapon);
        arrow.setBaseDamage(VANILLA_ARROW_BASE_DAMAGE * DAMAGE_MULTIPLIER);
        return arrow;
    }

    @Override
    public Projectile asProjectile(Level level, Position position, ItemStack itemStack, Direction direction) {
        ScheeliteArrow arrow = new ScheeliteArrow(level, position.x(), position.y(), position.z(), itemStack.copyWithCount(1), null);
        arrow.pickup = AbstractArrow.Pickup.ALLOWED;
        arrow.setBaseDamage(VANILLA_ARROW_BASE_DAMAGE * DAMAGE_MULTIPLIER);
        return arrow;
    }

    public static class ScheeliteArrow extends AbstractArrow {

        public ScheeliteArrow(EntityType<? extends ScheeliteArrow> type, Level level) {
            super(type, level);
        }

        public ScheeliteArrow(Level level, LivingEntity owner, ItemStack pickupItem, @Nullable ItemStack firedFromWeapon) {
            super(ModEntities.SCHEELITE_ARROW.get(), owner, level, pickupItem, firedFromWeapon);
        }

        public ScheeliteArrow(Level level, double x, double y, double z, ItemStack pickupItem, @Nullable ItemStack firedFromWeapon) {
            super(ModEntities.SCHEELITE_ARROW.get(), x, y, z, level, pickupItem, firedFromWeapon);
        }

        @Override
        protected ItemStack getDefaultPickupItem() {
            return new ItemStack(ModItems.SCHEELITE_ARROW.get());
        }
    }
}
