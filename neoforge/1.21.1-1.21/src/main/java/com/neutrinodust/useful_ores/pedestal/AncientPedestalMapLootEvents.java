package com.neutrinodust.useful_ores.pedestal;

import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.LootTableLoadEvent;

public final class AncientPedestalMapLootEvents {
    private static final String PEDESTAL_LOOT_TABLE = "useful_ores:chests/ancient_pedestal_chamber";
    private static final String ANCIENT_CITY_LOOT_TABLE = "minecraft:chests/ancient_city";

    private static LootPool.Builder buildMapPool(boolean excludeNearest, boolean ancientCity) {
        LootPool.Builder pool = LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0F))
                .add(
                        LootItem.lootTableItem(Items.MAP)
                                .setWeight(1)
                                .apply(new AncientPedestalMapLootFunction.Builder(excludeNearest))
                );

        pool.add(EmptyLootItem.emptyItem().setWeight(ancientCity ? 4 : 19));
        return pool;
    }

    @SubscribeEvent
    public void onLootTableLoad(LootTableLoadEvent event) {
        if (!event.getName().getPath().startsWith("chests/")) return;

        String id = event.getName().toString();
        boolean pedestalChest = PEDESTAL_LOOT_TABLE.equals(id);
        boolean ancientCityChest = ANCIENT_CITY_LOOT_TABLE.equals(id);
        event.getTable().addPool(buildMapPool(pedestalChest, ancientCityChest).build());
    }

    @SubscribeEvent
    public void onRightClickItem(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem event) {
        net.minecraft.world.item.ItemStack stack = event.getItemStack();
        if (!Boolean.TRUE.equals(stack.get(ModPedestalComponents.UNRESOLVED_PEDESTAL_MAP.get()))) {
            return;
        }
        var player = event.getEntity();
        var level = event.getLevel();
        if (level.isClientSide()) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            return;
        }
        if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)
                || serverLevel.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.useful_ores.ancient_pedestal_map.overworld_only"), true);
            }
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.CONSUME);
            return;
        }
        net.minecraft.world.item.ItemStack resolved = AncientPedestalMapLogic.createMap(
                serverLevel, player.getBlockX(), player.getBlockZ(), false);
        if (resolved.isEmpty()) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.useful_ores.ancient_pedestal_map.not_found"), true);
            }
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.CONSUME);
            return;
        }
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                net.minecraft.sounds.SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1.0f);
        if (stack.getCount() == 1) {
            player.setItemInHand(event.getHand(), resolved);
        } else {
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            if (!player.getInventory().add(resolved)) {
                net.minecraft.world.level.block.Block.popResource(serverLevel, player.blockPosition(), resolved);
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
    }
}
