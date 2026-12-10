package com.neutrinodust.useful_ores.block.rail;

import com.neutrinodust.useful_ores.entity.SolariteBatteryMinecartEntity;
import com.neutrinodust.useful_ores.mixin.AbstractMinecartAccessor;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraftforge.event.TickEvent.ServerTickEvent;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.phys.Vec3;

public class EnderiumRailLaunchEnforcer {
    private static final int ENTRY_STOP_TICKS = 3;
    private static final int EXIT_STOP_TICKS = 2;
    private static final double RAIL_SURFACE_Y = 0.0625D;

    private static final Set<UUID> HELD_CARTS = ConcurrentHashMap.newKeySet();

    static final class PendingLaunch {
        BlockPos sourcePos;
        final BlockPos landingPos;
        final Direction direction;
        final double speed;
        final double velocityY;
        int entryStopTicks = ENTRY_STOP_TICKS;
        int exitStopTicks = EXIT_STOP_TICKS;
        boolean landed;
        int ticksRemaining;

        PendingLaunch(BlockPos landingPos, Direction direction, double speed, double velocityY) {
            this(null, landingPos, direction, speed, velocityY, 1);
        }

        PendingLaunch(BlockPos landingPos, Direction direction, double speed, double velocityY, int ticksRemaining) {
            this(null, landingPos, direction, speed, velocityY, ticksRemaining);
        }

        PendingLaunch(BlockPos sourcePos, BlockPos landingPos, Direction direction,
                      double speed, double velocityY, int ticksRemaining) {
            this.sourcePos = sourcePos == null ? null : sourcePos.immutable();
            this.landingPos = landingPos.immutable();
            this.direction = direction;
            this.speed = speed;
            this.velocityY = velocityY;
            this.ticksRemaining = ticksRemaining;
        }
    }

    public EnderiumRailLaunchEnforcer() {
    }

    public static boolean isHolding(UUID cartId) {
        return HELD_CARTS.contains(cartId);
    }

    public static boolean queueTeleport(ServerLevel level, UUID cartId, BlockPos landingPos, Direction direction,
                                        double speed, double velocityY) {
        return queueTeleport(level, cartId, null, landingPos, direction, speed, velocityY);
    }

    public static boolean queueTeleport(ServerLevel level, UUID cartId, BlockPos sourcePos, BlockPos landingPos,
                                        Direction direction, double speed, double velocityY) {
        EnderiumPendingLaunchData data = EnderiumPendingLaunchData.get(level);
        if (data.pending.containsKey(cartId)) return false;
        PendingLaunch launch = new PendingLaunch(sourcePos, landingPos, direction, speed, 0.0D, 1);
        data.pending.put(cartId, launch);
        HELD_CARTS.add(cartId);
        if (level.getEntity(cartId) instanceof AbstractMinecart cart) {
            BlockPos anchor = sourcePos != null ? sourcePos : cart.blockPosition();
            launch.sourcePos = anchor.immutable();
            holdAtRail(cart, anchor);
        }
        data.setDirty();
        return true;
    }

    private static void holdAtRail(AbstractMinecart cart, BlockPos railPos) {
        cart.setPos(railPos.getX() + 0.5D, railPos.getY() + RAIL_SURFACE_Y, railPos.getZ() + 0.5D);
        cart.setDeltaMovement(Vec3.ZERO);
        cart.setXRot(0.0F);
        cart.resetFallDistance();
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public void onServerTick(ServerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        EnderiumPendingLaunchData data = EnderiumPendingLaunchData.get(server.overworld());
        Map<UUID, PendingLaunch> pending = data.pending;
        if (pending.isEmpty()) {
            HELD_CARTS.clear();
            return;
        }

        boolean changed = false;
        for (ServerLevel level : server.getAllLevels()) {
            for (UUID cartId : java.util.List.copyOf(pending.keySet())) {
                AbstractMinecart cart = null;
                if (level.getEntity(cartId) instanceof AbstractMinecart found) cart = found;
                if (cart == null) continue;

                PendingLaunch launch = pending.get(cartId);
                if (launch == null) continue;

                if (launch.entryStopTicks > 0) {
                    HELD_CARTS.add(cartId);
                    BlockPos anchor = launch.sourcePos != null ? launch.sourcePos : cart.blockPosition();
                    launch.sourcePos = anchor.immutable();
                    holdAtRail(cart, anchor);
                    launch.entryStopTicks--;
                    changed = true;
                    continue;
                }

                if (!launch.landed) {
                    BlockPos source = launch.sourcePos != null ? launch.sourcePos : cart.blockPosition();
                    spawnTeleportParticles(level, source, false);

                    float baseYaw = 180.0F - (float) (Math.atan2(launch.direction.getStepZ(), launch.direction.getStepX())
                            * 180.0D / Math.PI);
                    float currentYaw = cart.getYRot();
                    float noFlipDelta = Math.abs(Mth.wrapDegrees(baseYaw - currentYaw));
                    float flipDelta = Math.abs(Mth.wrapDegrees(baseYaw + 180.0F - currentYaw));
                    boolean flipped = flipDelta < noFlipDelta;
                    float destinationYaw = flipped ? baseYaw + 180.0F : baseYaw;

                    cart.setPos(launch.landingPos.getX() + 0.5D, launch.landingPos.getY() + RAIL_SURFACE_Y,
                            launch.landingPos.getZ() + 0.5D);
                    ((AbstractMinecartAccessor) (Object) cart).useful_ores$setFlipped(flipped);
                    cart.setYRot(destinationYaw % 360.0F);
                    cart.setXRot(0.0F);
                    cart.setDeltaMovement(Vec3.ZERO);
                    cart.resetFallDistance();
                    cart.setOldPosAndRot();
                    if (cart instanceof SolariteBatteryMinecartEntity solarite) {
                        solarite.setLastPropulsionDirection(new Vec3(launch.direction.getStepX(), 0.0D, launch.direction.getStepZ()));
                    }
                    EnderiumRailBlockEntity.markTeleported(cart.getUUID(), launch.landingPos, level.getGameTime());
                    spawnTeleportParticles(level, launch.landingPos, true);
                    launch.landed = true;
                    changed = true;
                }

                if (launch.exitStopTicks > 0) {
                    HELD_CARTS.add(cartId);
                    holdAtRail(cart, launch.landingPos);
                    launch.exitStopTicks--;
                    changed = true;
                    continue;
                }

                HELD_CARTS.remove(cartId);
                pending.remove(cartId);
                Vec3 forced = new Vec3(
                        launch.direction.getStepX() * launch.speed,
                        0.0D,
                        launch.direction.getStepZ() * launch.speed);
                cart.setDeltaMovement(forced);
                cart.setXRot(0.0F);
                cart.resetFallDistance();
                if (cart instanceof SolariteBatteryMinecartEntity solarite) {
                    solarite.setLastPropulsionDirection(new Vec3(launch.direction.getStepX(), 0.0D, launch.direction.getStepZ()));
                }
                changed = true;
            }
        }

        if (changed) data.setDirty();
    }

    private static void spawnTeleportParticles(ServerLevel level, BlockPos pos, boolean arrival) {
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 0.55D;
        double z = pos.getZ() + 0.5D;
        level.sendParticles(arrival ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.PORTAL,
                x, y, z, 18, 0.28D, 0.28D, 0.28D, 0.02D);
    }
}
