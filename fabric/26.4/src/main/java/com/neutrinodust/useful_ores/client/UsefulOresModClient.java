package com.neutrinodust.useful_ores.client;

import com.neutrinodust.useful_ores.Constants;
import com.neutrinodust.useful_ores.UsefulOresMod;
import com.neutrinodust.useful_ores.bioluminescence.BioluminescentOverlayRenderer;
import com.neutrinodust.useful_ores.entity.SolariteCartXpHudRenderer;
import com.neutrinodust.useful_ores.network.ModNetworking;
import com.neutrinodust.useful_ores.phosgene.PhosgenePowderOverlayRenderer;
import com.neutrinodust.useful_ores.client.geo.GeoItemSpecialRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

public class UsefulOresModClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {

        ModNetworking.initClient();

        ModelLayerRegistry.registerModelLayer(ClientModelLayers.SOLARITE_MINECART, SolariteMinecartModelData::createBodyLayer);

        Registry.register(
                BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE,
                Identifier.fromNamespaceAndPath("useful_ores", "geo_item"),
                GeoItemSpecialRenderer.Unbaked.MAP_CODEC);

        ClientBlockEntityRenderers.register();
        ClientMenuScreens.register();
        ClientParticleEvents.register();
        PhosgenePowderClientEvents.register();

        net.fabricmc.fabric.api.resource.v1.ResourceLoader.get(net.minecraft.server.packs.PackType.CLIENT_RESOURCES)
                .registerReloadListener(
                        Identifier.fromNamespaceAndPath("useful_ores", "geo_model_cache"),
                        (net.minecraft.server.packs.resources.ResourceManagerReloadListener) rm ->
                                com.neutrinodust.useful_ores.client.geo.GeoModelCache.clear());

        if (!UsefulOresMod.isVanillaMode()) {
            SolariteCartInputHandler.register();
            WirelessRelayKeyHandler.register();

            LevelRenderEvents.COLLECT_SUBMITS.register(BioluminescentOverlayRenderer::onRenderAfterTranslucent);
            LevelRenderEvents.COLLECT_SUBMITS.register(PhosgenePowderOverlayRenderer::onCollectSubmits);

            SolariteCartXpHudRenderer.register();
        } else {
            Constants.LOG.warn("[Useful Ores] Client running in VANILLA MODE: all client tick/render/HUD hooks are DISABLED.");
        }
    }

}

