package com.neutrinodust.useful_ores.pedestal;

import net.fabricmc.fabric.api.loot.v2.LootTableEvents;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

public final class AncientPedestalMapLootEvents {
    private static final String PEDESTAL_LOOT_TABLE = "useful_ores:chests/ancient_pedestal_chamber";
    private static final String ANCIENT_CITY_LOOT_TABLE = "minecraft:chests/ancient_city";

    private static LootPool.Builder buildMapPool(boolean excludeNearest, boolean ancientCity) {
        return LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0F))
                .add(
                        LootItem.lootTableItem(Items.MAP)
                                .setWeight(1)
                                .apply(new AncientPedestalMapLootFunction.Builder(excludeNearest))
                )
                .add(EmptyLootItem.emptyItem().setWeight(ancientCity ? 4 : 19));
    }

    private AncientPedestalMapLootEvents() {}

    public static void register() {
        LootTableEvents.MODIFY.register((resourceManager, lootManager, lootTableId, tableBuilder, source) -> {
            String id = lootTableId.toString();
            if (ANCIENT_CITY_LOOT_TABLE.equals(id)) {
                tableBuilder.pool(buildMapPool(false, true).build());
            } else if (PEDESTAL_LOOT_TABLE.equals(id)) {
                tableBuilder.pool(buildMapPool(true, false).build());
            }
        });

        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) -> {
            net.minecraft.world.item.ItemStack stack = player.getItemInHand(hand);
            if (!Boolean.TRUE.equals(ModPedestalComponents.UNRESOLVED_PEDESTAL_MAP.get(stack))) {
                return net.minecraft.world.InteractionResultHolder.pass(stack);
            }
            if (level.isClientSide()) {
                return net.minecraft.world.InteractionResultHolder.success(stack);
            }
            if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)
                    || serverLevel.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                    sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.useful_ores.ancient_pedestal_map.overworld_only"), true);
                }
                return net.minecraft.world.InteractionResultHolder.consume(stack);
            }
            net.minecraft.world.item.ItemStack resolved = AncientPedestalMapLogic.createMap(
                    serverLevel, player.getBlockX(), player.getBlockZ(), false);
            if (resolved.isEmpty()) {
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                    sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.useful_ores.ancient_pedestal_map.not_found"), true);
                }
                return net.minecraft.world.InteractionResultHolder.consume(stack);
            }
            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    net.minecraft.sounds.SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT,
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1.0f);
            if (stack.getCount() == 1) {
                player.setItemInHand(hand, resolved);
                return net.minecraft.world.InteractionResultHolder.success(resolved);
            }
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            if (!player.getInventory().add(resolved)) {
                net.minecraft.world.level.block.Block.popResource(serverLevel, player.blockPosition(), resolved);
            }
            return net.minecraft.world.InteractionResultHolder.success(stack);
        });
    }
}
