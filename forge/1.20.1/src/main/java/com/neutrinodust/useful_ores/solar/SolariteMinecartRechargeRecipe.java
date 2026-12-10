package com.neutrinodust.useful_ores.solar;

import com.neutrinodust.useful_ores.item.SolariteBatteryMinecartItem;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public final class SolariteMinecartRechargeRecipe extends CustomRecipe {
    private final CraftingBookCategory category;
    public SolariteMinecartRechargeRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
        this.category = category;
    }

    @Override public CraftingBookCategory category() { return category; }

    private static int[] findSlots(CraftingContainer input) {
        int cartSlot = -1;
        int batterySlot = -1;
        for (int i = 0; i < input.getContainerSize(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;
            if (stack.getItem() instanceof SolariteBatteryMinecartItem) {
                if (cartSlot != -1) return null;
                cartSlot = i;
            } else if (stack.getItem() instanceof SolarBatteryItem) {
                if (batterySlot != -1) return null;
                batterySlot = i;
            } else {
                return null;
            }
        }
        if (cartSlot == -1 || batterySlot == -1) return null;
        int cartEnergy = SolariteBatteryMinecartItem.getEnergy(input.getItem(cartSlot));
        int batteryEnergy = SolarBatteryItem.getEnergy(input.getItem(batterySlot));
        if (cartEnergy >= SolarBatteryItem.MAX_ENERGY || batteryEnergy <= 0) return null;
        return new int[] { cartSlot, batterySlot };
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        return findSlots(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        int[] slots = findSlots(input);
        if (slots == null) return ItemStack.EMPTY;
        ItemStack cart = input.getItem(slots[0]);
        ItemStack battery = input.getItem(slots[1]);
        int cartEnergy = SolariteBatteryMinecartItem.getEnergy(cart);
        int batteryEnergy = SolarBatteryItem.getEnergy(battery);
        int transfer = Math.min(SolarBatteryItem.MAX_ENERGY - cartEnergy, batteryEnergy);
        ItemStack result = cart.copyWithCount(1);
        SolariteBatteryMinecartItem.setEnergy(result, cartEnergy + transfer);
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.getContainerSize(), ItemStack.EMPTY);
        int[] slots = findSlots(input);
        if (slots == null) return remaining;
        ItemStack cart = input.getItem(slots[0]);
        ItemStack battery = input.getItem(slots[1]);
        int cartEnergy = SolariteBatteryMinecartItem.getEnergy(cart);
        int batteryEnergy = SolarBatteryItem.getEnergy(battery);
        int transfer = Math.min(SolarBatteryItem.MAX_ENERGY - cartEnergy, batteryEnergy);
        ItemStack leftover = battery.copyWithCount(1);
        SolarBatteryItem.setEnergy(leftover, Math.max(0, batteryEnergy - transfer));
        remaining.set(slots[1], leftover);
        return remaining;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return com.neutrinodust.useful_ores.phosgene.ModPhosgeneRecipes.SOLARITE_MINECART_RECHARGE_SERIALIZER.get();
    }
}
