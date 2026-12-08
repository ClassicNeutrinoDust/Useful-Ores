package com.neutrinodust.useful_ores.client;

import com.neutrinodust.useful_ores.init.ModMenuTypes;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = "useful_ores", value = Dist.CLIENT)
public class ClientMenuScreens {

    @SubscribeEvent
    public static void registerScreens(RegisterEvent event) {
        if (!event.getRegistryKey().equals(BuiltInClientRegistries.MENU_SCREEN.key())) return;
        event.register(BuiltInClientRegistries.MENU_SCREEN.key(), helper -> {
            helper.register(ModMenuTypes.SOLARITE_FURNACE.getId(),
                    (MenuScreens.ScreenConstructor<com.neutrinodust.useful_ores.solar.SolariteFurnaceMenu, SolariteFurnaceScreen>) SolariteFurnaceScreen::new);
            helper.register(ModMenuTypes.ARGENTITE_FILTER.getId(),
                    (MenuScreens.ScreenConstructor<com.neutrinodust.useful_ores.filter.ArgentiteFilterMenu, ArgentiteFilterScreen>) ArgentiteFilterScreen::new);
        });
    }
}
