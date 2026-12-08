package com.neutrinodust.useful_ores.client;

import com.neutrinodust.useful_ores.particle.ModParticleTypes;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.particle.ParticleResources;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = "useful_ores", value = Dist.CLIENT)
public class ClientParticleEvents {

    @SubscribeEvent
    public static void registerParticleProviders(RegisterEvent event) {
        if (!event.getRegistryKey().equals(BuiltInClientRegistries.PARTICLE_PROVIDER.key())) return;
        event.register(BuiltInClientRegistries.PARTICLE_PROVIDER.key(), helper -> {
            helper.register(ModParticleTypes.COLORED_FLAME.getId(),
                    ParticleResources.instantiateSpriteParticleRegistration(
                            ModParticleTypes.COLORED_FLAME.get(), ColoredFlameParticle.Provider::new));
            helper.register(ModParticleTypes.WIFI_RING.getId(),
                    ParticleResources.instantiateSpriteParticleRegistration(
                            ModParticleTypes.WIFI_RING.get(), WifiRingParticle.Provider::new));
        });
    }
}
