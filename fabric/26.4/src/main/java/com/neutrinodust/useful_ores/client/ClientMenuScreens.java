package com.neutrinodust.useful_ores.client;

import com.neutrinodust.useful_ores.init.ModMenuTypes;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.WritableRegistry;

public class ClientMenuScreens {

    @SuppressWarnings("unchecked")
    public static void register() {
        var menuRegistry = (WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN;
        MenuScreens.register(menuRegistry, ModMenuTypes.SOLARITE_FURNACE, SolariteFurnaceScreen::new);
        MenuScreens.register(menuRegistry, ModMenuTypes.ARGENTITE_FILTER, ArgentiteFilterScreen::new);
    }

    private ClientMenuScreens() {}
}

