package com.neutrinodust.useful_ores.client;

import com.neutrinodust.useful_ores.init.ModBlockEntities;
import com.neutrinodust.useful_ores.init.ModEntities;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.core.WritableRegistry;

public class ClientBlockEntityRenderers {

    @SuppressWarnings("unchecked")
    public static void register() {
        var berRegistry = (WritableRegistry<BlockEntityRendererProvider<?, ?>>) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER;

        BlockEntityRenderers.register(berRegistry, ModBlockEntities.SUPER_BEACON, ctx -> new BeaconRenderer<>());

        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModEntities.METEORITE_PROJECTILE, MeteoriteProjectileRenderer::new);

        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModEntities.METEOR_BOMB, ThrownItemRenderer::new);

        BlockEntityRenderers.register(berRegistry, ModBlockEntities.SOLARITE_FURNACE, ctx -> new SolariteFurnaceRenderer<>(ctx));

        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModEntities.SOLARITE_BATTERY_MINECART, SolariteMinecartRenderer::new);

        BlockEntityRenderers.register(berRegistry, ModBlockEntities.FULGURITE_ELECTRIC_TRAP, FulguriteElectricTrapRenderer::new);

        BlockEntityRenderers.register(berRegistry, ModBlockEntities.WIRELESS_REDSTONE_RELAY, WirelessRedstoneRelayGlowRenderer::new);

        BlockEntityRenderers.register(berRegistry, ModBlockEntities.REDSTONE_CLOCK, RedstoneClockGlowRenderer::new);

        BlockEntityRenderers.register(berRegistry, ModBlockEntities.NYXIUM_DARK_BARRIER, NyxiumDarkBarrierRenderer::new);

        BlockEntityRenderers.register(berRegistry, ModBlockEntities.ARCANITE_XP_JAR, ArcaniteXpJarRenderer::new);

        BlockEntityRenderers.register(berRegistry, ModBlockEntities.ANCIENT_PEDESTAL, AncientPedestalRenderer::new);
        BlockEntityRenderers.register(berRegistry, ModBlockEntities.DARK_WORMHOLE_PORTAL, DarkWormholePortalRenderer::new);

        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModEntities.NYXIUMNITE_CUBE_PROJECTILE, NyxiumniteCubeProjectileRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModEntities.SCHEELITE_ARROW, ctx -> new CustomArrowRenderer<>(ctx, net.minecraft.resources.Identifier.fromNamespaceAndPath("useful_ores", "textures/entity/projectiles/scheelite_arrow.png")));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModEntities.ARCANITE_ARROW, ctx -> new CustomArrowRenderer<>(ctx, net.minecraft.resources.Identifier.fromNamespaceAndPath("useful_ores", "textures/entity/projectiles/arcanite_arrow.png")));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModEntities.NYXIUM_ARROW, ctx -> new CustomArrowRenderer<>(ctx, net.minecraft.resources.Identifier.fromNamespaceAndPath("useful_ores", "textures/entity/projectiles/nyxium_arrow.png")));
    }

    private ClientBlockEntityRenderers() {}
}

