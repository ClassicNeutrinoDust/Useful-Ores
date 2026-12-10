package com.neutrinodust.useful_ores.lock;

import com.neutrinodust.useful_ores.item.TitaniumKeyItem;
import com.neutrinodust.useful_ores.item.TitaniumLockItem;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.UUID;

public class ChestLockEvents {

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {

        if (event.getHand() != InteractionHand.MAIN_HAND) return;

        Level level = event.getLevel();
        if (!(level instanceof ServerLevel serverLevel)) return;

        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack heldStack = event.getItemStack();
        if (heldStack.getItem() instanceof net.minecraft.world.item.BlockItem blockItem
                && blockItem.getBlock() instanceof ChestBlock chestBlock
                && !event.getEntity().isSecondaryUseActive()) {
            BlockPos placePos = state.canBeReplaced() ? pos
                    : (event.getFace() != null ? pos.relative(event.getFace()) : pos);
            ChestLockData data = ChestLockData.get(serverLevel);
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockPos adjPos = placePos.relative(dir);
                BlockState adjState = serverLevel.getBlockState(adjPos);
                if (adjState.getBlock() == chestBlock) {
                    ChestLockData.LockEntry adjLock = data.getForContainer(serverLevel, adjPos);
                    if (adjLock != null && !event.getEntity().getUUID().equals(adjLock.owner())) {
                        if (event.getEntity() instanceof ServerPlayer sp) {
                            sp.displayClientMessage(Component.translatable("message.useful_ores.titanium_lock.locked_deny"), true);
                        }
                        event.setCanceled(true);
                        event.setCancellationResult(InteractionResult.FAIL);
                        return;
                    }
                }
            }
        }
        if (!(state.getBlock() instanceof ChestBlock)) return;

        Player rawPlayer = event.getEntity();
        if (!(rawPlayer instanceof ServerPlayer player)) return;

        ChestLockData data = ChestLockData.get(serverLevel);
        ChestLockData.LockEntry rec = data.getForContainer(serverLevel, pos);
        ItemStack stack = event.getItemStack();

        if (rec == null) {
            if (stack.getItem() instanceof TitaniumLockItem) {
                data.lockContainer(serverLevel, pos, player.getUUID(), UUID.randomUUID());
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                for (BlockPos containerPos : ChestLockData.getContainerPositions(serverLevel, pos)) {
                    ChestLockSyncEvents.sendLockedToAll(serverLevel, containerPos);
                }
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.0F, 0.9F);
                player.displayClientMessage(Component.translatable("message.useful_ores.titanium_lock.locked"), true);
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }

            return;
        }

        if (stack.getItem() instanceof TitaniumLockItem) {

            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            player.displayClientMessage(Component.translatable("message.useful_ores.titanium_lock.already_locked"), true);
            return;
        }

        if (stack.getItem() instanceof TitaniumKeyItem) {
            if (!rec.bound()) {
                UUID alreadyBoundTo = TitaniumKeyItem.getBoundLockId(stack);
                if (alreadyBoundTo != null) {
                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.FAIL);
                    player.displayClientMessage(Component.translatable("message.useful_ores.titanium_lock.key_already_bound"), true);
                    return;
                }
                if (stack.getCount() != 1) {

                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.FAIL);
                    player.displayClientMessage(Component.translatable("message.useful_ores.titanium_lock.hold_one_key"), true);
                    return;
                }

                TitaniumKeyItem.bind(stack, rec.lockId());
                data.markContainerBound(serverLevel, pos);
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.0F, 1.4F);
                player.displayClientMessage(Component.translatable("message.useful_ores.titanium_lock.key_bound"), true);
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }

            UUID stackBoundId = TitaniumKeyItem.getBoundLockId(stack);
            if (stackBoundId != null && stackBoundId.equals(rec.lockId())) {

                data.unlockContainer(serverLevel, pos);
                stack.shrink(1);
                for (BlockPos containerPos : ChestLockData.getContainerPositions(serverLevel, pos)) {
                    ChestLockSyncEvents.sendUnlockedToAll(serverLevel, containerPos);
                }
                level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
                player.displayClientMessage(Component.translatable("message.useful_ores.titanium_lock.unlocked"), true);
                return;
            }

            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            player.displayClientMessage(Component.translatable("message.useful_ores.titanium_lock.wrong_key"), true);
            return;
        }

        if (player.isSecondaryUseActive()
                && !(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty())) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        player.displayClientMessage(Component.translatable("message.useful_ores.titanium_lock.locked_deny"), true);
    }

    @SubscribeEvent
    public void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) return;

        BlockPos pos = event.getPos();
        ChestLockData data = ChestLockData.get(serverLevel);
        ChestLockData.LockEntry rec = data.getForContainer(serverLevel, pos);
        if (rec == null) return;

        Player player = event.getPlayer();
        if (player != null && player.getUUID().equals(rec.owner())) {

            data.unlockContainer(serverLevel, pos);
            for (BlockPos containerPos : ChestLockData.getContainerPositions(serverLevel, pos)) {
                    ChestLockSyncEvents.sendUnlockedToAll(serverLevel, containerPos);
                }
            return;
        }

        event.setCanceled(true);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(Component.translatable("message.useful_ores.titanium_lock.locked_deny"), true);
        }
    }

    @SubscribeEvent
    public void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) return;

        ChestLockData data = ChestLockData.get(serverLevel);
        event.getAffectedBlocks().removeIf(pos -> data.isLocked(serverLevel, pos));
    }
}

