package com.neutrinodust.useful_ores.client;

import software.bernie.geckolib.renderer.GeoBlockRenderer;

import com.neutrinodust.useful_ores.init.ModBlockEntities;
import com.neutrinodust.useful_ores.block.FulguriteElectricTrapBlockEntity;
import com.neutrinodust.useful_ores.pedestal.DarkWormholePortalBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import com.neutrinodust.useful_ores.init.ModEntities;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.TippableArrowRenderer;

public class ClientBlockEntityRenderers {

    public static void register() {

        BlockEntityRendererRegistry.register(ModBlockEntities.SUPER_BEACON, ctx -> new SuperBeaconRenderer(ctx));

        EntityRendererRegistry.register(ModEntities.METEORITE_PROJECTILE, MeteoriteProjectileRenderer::new);

        EntityRendererRegistry.register(ModEntities.METEOR_BOMB, ThrownItemRenderer::new);

        BlockEntityRendererRegistry.register(ModBlockEntities.SOLARITE_FURNACE, ctx -> new SolariteFurnaceRenderer<>(ctx));

        EntityRendererRegistry.register(ModEntities.SOLARITE_BATTERY_MINECART, SolariteMinecartRenderer::new);

        BlockEntityRendererRegistry.register(ModBlockEntities.FULGURITE_ELECTRIC_TRAP, ctx -> new GeoBlockRenderer<FulguriteElectricTrapBlockEntity>(new FulguriteElectricTrapGeoModel()));

        BlockEntityRendererRegistry.register(ModBlockEntities.WIRELESS_REDSTONE_RELAY, WirelessRedstoneRelayGlowRenderer::new);

        BlockEntityRendererRegistry.register(ModBlockEntities.REDSTONE_CLOCK, RedstoneClockGlowRenderer::new);

        BlockEntityRendererRegistry.register(ModBlockEntities.NYXIUM_DARK_BARRIER, ctx -> new VisibleGeoBlockRenderer<>(new NyxiumDarkBarrierGeoModel(), new net.minecraft.world.phys.AABB(-2.0D, 0.0D, -2.0D, 3.0D, 4.5D, 3.0D)));

        BlockEntityRendererRegistry.register(ModBlockEntities.ARCANITE_XP_JAR, ArcaniteXpJarRenderer::new);

        BlockEntityRendererRegistry.register(ModBlockEntities.ANCIENT_PEDESTAL, ctx -> new VisibleGeoBlockRenderer<>(new AncientPedestalGeoModel()));
        BlockEntityRendererRegistry.register(ModBlockEntities.DARK_WORMHOLE_PORTAL, ctx -> new GeoBlockRenderer<DarkWormholePortalBlockEntity>(new DarkWormholePortalGeoModel()));

        EntityRendererRegistry.register(ModEntities.NYXIUMNITE_CUBE_PROJECTILE, NyxiumniteCubeProjectileRenderer::new);

        EntityRendererRegistry.register(ModEntities.SCHEELITE_ARROW, ctx -> new CustomArrowRenderer<>(ctx, new net.minecraft.resources.ResourceLocation("useful_ores", "textures/entity/projectiles/scheelite_arrow.png")));
        EntityRendererRegistry.register(ModEntities.ARCANITE_ARROW, ctx -> new CustomArrowRenderer<>(ctx, new net.minecraft.resources.ResourceLocation("useful_ores", "textures/entity/projectiles/arcanite_arrow.png")));
        EntityRendererRegistry.register(ModEntities.NYXIUM_ARROW, ctx -> new CustomArrowRenderer<>(ctx, new net.minecraft.resources.ResourceLocation("useful_ores", "textures/entity/projectiles/nyxium_arrow.png")));
    }

    private ClientBlockEntityRenderers() {}
}

