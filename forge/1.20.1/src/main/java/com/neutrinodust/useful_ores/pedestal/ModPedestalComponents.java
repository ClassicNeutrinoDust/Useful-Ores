package com.neutrinodust.useful_ores.pedestal;

import com.neutrinodust.useful_ores.util.ItemState;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;

public final class ModPedestalComponents {
    public static final String LINKED_PEDESTAL = "LinkedPedestal";
    public static final String UNRESOLVED_PEDESTAL_MAP = "UnresolvedPedestalMap";

    private ModPedestalComponents() {}

    public static GlobalPos get(ItemStack stack) { return ItemState.getGlobalPos(stack, LINKED_PEDESTAL); }
    public static void set(ItemStack stack, GlobalPos value) { ItemState.setGlobalPos(stack, LINKED_PEDESTAL, value); }
    public static void clear(ItemStack stack) { ItemState.remove(stack, LINKED_PEDESTAL); }
    public static boolean isUnresolvedMap(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean(UNRESOLVED_PEDESTAL_MAP);
    }
    public static void markUnresolvedMap(ItemStack stack) {
        stack.getOrCreateTag().putBoolean(UNRESOLVED_PEDESTAL_MAP, true);
    }
    public static void init(IEventBus bus) {}
}
