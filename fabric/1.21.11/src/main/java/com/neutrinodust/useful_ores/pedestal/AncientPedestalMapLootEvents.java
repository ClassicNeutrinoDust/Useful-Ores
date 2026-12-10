package com.neutrinodust.useful_ores.pedestal;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

public final class AncientPedestalMapLootEvents {
    private static final String PEDESTAL_LOOT_TABLE = "useful_ores:chests/ancient_pedestal_chamber";
    private static final String ANCIENT_CITY_LOOT_TABLE = "minecraft:chests/ancient_city";

    private AncientPedestalMapLootEvents() {}

    public static void register() {
        LootTableEvents.MODIFY_DROPS.register((entry, context, drops) -> {
            ResourceKey<LootTable> key = entry.unwrapKey().orElse(null);
            if (key == null || !key.identifier().getPath().startsWith("chests/")) return;
            if (context.getLevel().dimension() != Level.OVERWORLD) return;

            String id = key.identifier().toString();
            boolean pedestalChest = PEDESTAL_LOOT_TABLE.equals(id);
            boolean ancientCityChest = ANCIENT_CITY_LOOT_TABLE.equals(id);

            int denominator = ancientCityChest ? 5 : 20;
            if (context.getRandom().nextInt(denominator) != 0) return;

            var origin = context.getOptionalParameter(LootContextParams.ORIGIN);
            if (origin == null) return;

            var map = AncientPedestalMapLogic.createMap(
                    context.getLevel(),
                    (int) Math.floor(origin.x()),
                    (int) Math.floor(origin.z()),
                    pedestalChest
            );
            if (!map.isEmpty()) drops.add(map);
        });

        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!Boolean.TRUE.equals(stack.get(ModPedestalComponents.UNRESOLVED_PEDESTAL_MAP))) {
                return InteractionResult.PASS;
            }
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            if (!(level instanceof ServerLevel serverLevel) || serverLevel.dimension() != Level.OVERWORLD) {
                if (player instanceof ServerPlayer sp) {
                    sp.sendSystemMessage(Component.translatable("message.useful_ores.ancient_pedestal_map.overworld_only"), true);
                }
                return InteractionResult.CONSUME;
            }
            ItemStack resolved = AncientPedestalMapLogic.createMap(
                    serverLevel, player.getBlockX(), player.getBlockZ(), false);
            if (resolved.isEmpty()) {
                if (player instanceof ServerPlayer sp) {
                    sp.sendSystemMessage(Component.translatable("message.useful_ores.ancient_pedestal_map.not_found"), true);
                }
                return InteractionResult.CONSUME;
            }
            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 0.8f, 1.0f);
            if (stack.getCount() == 1) {
                player.setItemInHand(hand, resolved);
            } else {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                if (!player.getInventory().add(resolved)) {
                    net.minecraft.world.level.block.Block.popResource(serverLevel, player.blockPosition(), resolved);
                }
            }
            return InteractionResult.SUCCESS;
        });
    }
}
