package com.neutrinodust.useful_ores.integration.jei;

import com.neutrinodust.useful_ores.attribution.ModAttributedItems;
import com.neutrinodust.useful_ores.attribution.ModDataComponents;
import com.neutrinodust.useful_ores.init.ModItems;
import com.neutrinodust.useful_ores.solar.SolarBatteryItem;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

@JeiPlugin
public final class UsefulOresJeiPlugin implements IModPlugin {
    private static final Identifier UID =
            Identifier.fromNamespaceAndPath("useful_ores", "jei_plugin");

    @Override
    public Identifier getPluginUid() {
        return UID;
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        for (var registered : ModAttributedItems.ALL) {
            registration.registerSubtypeInterpreter(
                    registered.get(),
                    (ItemStack stack, mezz.jei.api.ingredients.subtypes.UidContext context) ->
                            stack.get(ModDataComponents.ATTRIBUTED_EFFECT)
            );
        }
        registration.registerSubtypeInterpreter(
                ModItems.SOLAR_BATTERY.get(),
                (ItemStack stack, mezz.jei.api.ingredients.subtypes.UidContext context) ->
                        SolarBatteryItem.getEnergy(stack)
        );
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addItemStackInfo(
                new ItemStack(ModItems.SOLAR_BATTERY.get()),
                Component.translatable("jei.useful_ores.info.solar_battery")
        );
        registration.addItemStackInfo(
                new ItemStack(ModItems.SOLARITE_FURNACE_COMPONENT.get()),
                Component.translatable("jei.useful_ores.info.solarite_furnace")
        );
        registration.addItemStackInfo(
                new ItemStack(ModItems.NYXIUM_DARK_BARRIER.get()),
                Component.translatable("jei.useful_ores.info.nyxium_dark_barrier")
        );
        registration.addItemStackInfo(
                new ItemStack(ModItems.ARCANITE_XP_JAR.get()),
                Component.translatable("jei.useful_ores.info.arcanite_xp_jar")
        );
        registration.addItemStackInfo(
                new ItemStack(ModItems.FULGURITE_ELECTRIC_TRAP.get()),
                Component.translatable("jei.useful_ores.info.fulgurite_electric_trap")
        );
        registration.addItemStackInfo(
                new ItemStack(ModItems.ARGENTITE_FILTER.get()),
                Component.translatable("jei.useful_ores.info.argentite_filter")
        );
        registration.addItemStackInfo(
                new ItemStack(ModItems.SPERRYLITE_CATALYTIC_VIAL.get()),
                Component.translatable("jei.useful_ores.info.sperrylite_vial")
        );
        registration.addItemStackInfo(
                new ItemStack(ModItems.PHOSGENE_POTION_POWDER.get()),
                Component.translatable("jei.useful_ores.info.phosgene_powder")
        );
        registration.addItemStackInfo(
                new ItemStack(ModItems.USEFUL_ORES_COMPENDIUM.get()),
                Component.translatable("jei.useful_ores.info.compendium")
        );
    }
}
