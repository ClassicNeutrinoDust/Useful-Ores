package com.neutrinodust.useful_ores.client;

import net.minecraft.client.Minecraft;

public class CompendiumClientHelper {
   public static void openBook() {
      Minecraft.getInstance().gui.setScreen(new CompendiumScreen());
   }

   public static void openBookForId(String id) {
      int[] entry = com.neutrinodust.useful_ores.compendium.CompendiumData.findEntryForId(id);
      if (entry != null) {
         Minecraft.getInstance().gui.setScreen(new CompendiumScreen(entry[0], entry[1]));
      } else {
         Minecraft.getInstance().gui.setScreen(new CompendiumScreen());
      }
   }
}
