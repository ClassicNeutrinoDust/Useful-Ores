package com.neutrinodust.useful_ores.client;

import com.neutrinodust.useful_ores.client.geo.GeoItemSpecialRenderer;
import com.neutrinodust.useful_ores.client.geo.GeoModelCache;
import com.neutrinodust.useful_ores.init.ModBlockEntities;
import com.neutrinodust.useful_ores.init.ModEntities;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = "useful_ores", value = Dist.CLIENT)
public class ClientBlockEntityRenderers {

    @SuppressWarnings({"unchecked", "rawtypes"})
    @SubscribeEvent
    public static void onRegisterClient(RegisterEvent event) {
        if (event.getRegistryKey().equals(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER.key())) {
            event.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER.key(), helper -> {
                helper.register(ModBlockEntities.SUPER_BEACON.getId(), (BlockEntityRendererProvider) ctx -> new BeaconRenderer<>());
                helper.register(ModBlockEntities.SOLARITE_FURNACE.getId(), (BlockEntityRendererProvider) SolariteFurnaceRenderer::new);
                helper.register(ModBlockEntities.FULGURITE_ELECTRIC_TRAP.getId(), (BlockEntityRendererProvider) FulguriteElectricTrapRenderer::new);
                helper.register(ModBlockEntities.NYXIUM_DARK_BARRIER.getId(), (BlockEntityRendererProvider) NyxiumDarkBarrierRenderer::new);
                helper.register(ModBlockEntities.WIRELESS_REDSTONE_RELAY.getId(), (BlockEntityRendererProvider) WirelessRedstoneRelayGlowRenderer::new);
                helper.register(ModBlockEntities.REDSTONE_CLOCK.getId(), (BlockEntityRendererProvider) RedstoneClockGlowRenderer::new);
                helper.register(ModBlockEntities.ARCANITE_XP_JAR.getId(), (BlockEntityRendererProvider) ArcaniteXpJarRenderer::new);
                helper.register(ModBlockEntities.ANCIENT_PEDESTAL.getId(), (BlockEntityRendererProvider) AncientPedestalRenderer::new);
                helper.register(ModBlockEntities.DARK_WORMHOLE_PORTAL.getId(), (BlockEntityRendererProvider) DarkWormholePortalRenderer::new);
            });
        } else if (event.getRegistryKey().equals(BuiltInClientRegistries.ENTITY_RENDERER.key())) {
            event.register(BuiltInClientRegistries.ENTITY_RENDERER.key(), helper -> {
                helper.register(ModEntities.METEORITE_PROJECTILE.getId(), (EntityRendererProvider) MeteoriteProjectileRenderer::new);
                helper.register(ModEntities.METEOR_BOMB.getId(), (EntityRendererProvider) ThrownItemRenderer::new);
                helper.register(ModEntities.SOLARITE_BATTERY_MINECART.getId(), (EntityRendererProvider) SolariteMinecartRenderer::new);
                helper.register(ModEntities.NYXIUMNITE_CUBE_PROJECTILE.getId(), (EntityRendererProvider) NyxiumniteCubeProjectileRenderer::new);
                helper.register(ModEntities.SCHEELITE_ARROW.getId(), (EntityRendererProvider) ctx -> new CustomArrowRenderer<>(ctx, net.minecraft.resources.Identifier.fromNamespaceAndPath("useful_ores", "textures/entity/projectiles/scheelite_arrow.png")));
                helper.register(ModEntities.ARCANITE_ARROW.getId(), (EntityRendererProvider) ctx -> new CustomArrowRenderer<>(ctx, net.minecraft.resources.Identifier.fromNamespaceAndPath("useful_ores", "textures/entity/projectiles/arcanite_arrow.png")));
                helper.register(ModEntities.NYXIUM_ARROW.getId(), (EntityRendererProvider) ctx -> new CustomArrowRenderer<>(ctx, net.minecraft.resources.Identifier.fromNamespaceAndPath("useful_ores", "textures/entity/projectiles/nyxium_arrow.png")));
            });
        } else if (event.getRegistryKey().equals(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE.key())) {
            event.register(
                    BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE.key(),
                    Identifier.fromNamespaceAndPath("useful_ores", "geo_item"),
                    () -> GeoItemSpecialRenderer.Unbaked.MAP_CODEC
            );
        }
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ClientModelLayers.SOLARITE_MINECART, SolariteMinecartModelData::createBodyLayer);
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddClientReloadListenersEvent event) {
        event.addListener(
                Identifier.fromNamespaceAndPath("useful_ores", "geo_model_cache"),
                (net.minecraft.server.packs.resources.ResourceManagerReloadListener) rm -> GeoModelCache.clear()
        );
    }
}
