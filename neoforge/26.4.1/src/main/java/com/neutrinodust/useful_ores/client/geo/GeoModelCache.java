package com.neutrinodust.useful_ores.client.geo;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.neutrinodust.useful_ores.Constants;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.jspecify.annotations.Nullable;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class GeoModelCache {

    private static final Map<Identifier, BedrockGeoModel> CACHE = new ConcurrentHashMap<>();

    private GeoModelCache() {}

    public static @Nullable BedrockGeoModel get(Identifier modelId) {
        BedrockGeoModel cached = CACHE.get(modelId);
        if (cached != null) {
            return cached;
        }
        Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(modelId);
        if (res.isEmpty()) {
            return null;
        }
        try (var reader = new InputStreamReader(res.get().open(), StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            BedrockGeoModel parsed = BedrockGeoModel.parse(json);
            CACHE.put(modelId, parsed);
            return parsed;
        } catch (Exception e) {
            Constants.LOG.error("Failed to load Bedrock geo model {}", modelId, e);
            return null;
        }
    }

    public static void clear() {
        CACHE.clear();
    }
}
