package com.neutrinodust.useful_ores.mixin;

import com.neutrinodust.useful_ores.block.rail.SolariteRailBlock;
import com.neutrinodust.useful_ores.entity.SolariteBatteryMinecartEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractMinecart.class)
public abstract class MixinAbstractMinecartSolariteRailBoost {
    private static final double SOLARITE_MAX_SPEED = 1.6D;
    private static final double SOLARITE_ACCELERATION = 0.10D;
    private static final double EPS = 1.0E-7D;

    private static final double SLOPE_SAFE_SPEED = 0.6D;
    private static final int SLOPE_LOOKAHEAD = 4;

    private boolean usefulOres$rampLimited;

    @Inject(method = "moveAlongTrack", at = @At("HEAD"), cancellable = true)
    private void usefulOres$limitSpeedBeforeClimb(BlockPos pos, BlockState state, CallbackInfo ci) {
        AbstractMinecart cart = (AbstractMinecart) (Object) this;
        if (cart instanceof SolariteBatteryMinecartEntity) return;
        if (!(cart.level() instanceof net.minecraft.server.level.ServerLevel)) return;

        if (SolariteRailBlock.isStopper(state)) {
            com.neutrinodust.useful_ores.solar.SolariteRailPowerTracker.rememberDirection(cart, cart.getDeltaMovement());
            SolariteRailBlock.snapCartToStopperCenter(cart, pos, state);
            ci.cancel();
            return;
        }

        Vec3 velocity = cart.getDeltaMovement();
        double speed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        if (speed > 0.01D) {
            BlockPos stopperAhead = usefulOres$findStopperAlongPath(cart, velocity, speed);
            if (stopperAhead != null) {
                BlockState stopState = cart.level().getBlockState(stopperAhead);
                com.neutrinodust.useful_ores.solar.SolariteRailPowerTracker.rememberDirection(cart, velocity);
                SolariteRailBlock.snapCartToStopperCenter(cart, stopperAhead, stopState);
                ci.cancel();
                return;
            }
        }

        usefulOres$rampLimited = false;
        if (speed <= SLOPE_SAFE_SPEED) {
            usefulOres$rampLimited = usefulOres$rampAhead(cart.level(), pos, state, velocity);
            return;
        }
        if (!usefulOres$rampAhead(cart.level(), pos, state, velocity)) return;

        double scale = SLOPE_SAFE_SPEED / speed;
        cart.setDeltaMovement(velocity.x * scale, velocity.y, velocity.z * scale);
        usefulOres$rampLimited = true;
    }

    private static BlockPos usefulOres$findStopperAlongPath(AbstractMinecart cart, Vec3 velocity, double speed) {
        Level level = cart.level();
        double maxDist = Math.min(speed, SOLARITE_MAX_SPEED);
        double ux = velocity.x / speed;
        double uz = velocity.z / speed;
        double cx = cart.getX();
        double cy = cart.getY();
        double cz = cart.getZ();
        for (double d = 0.25D; d <= maxDist + 0.1D; d += 0.25D) {
            double step = Math.min(d, maxDist);
            double sx = cx + ux * step;
            double sz = cz + uz * step;
            BlockPos base = BlockPos.containing(sx, cy, sz);
            for (BlockPos candidate : new BlockPos[] { base, base.below(), base.above() }) {
                BlockState s = level.getBlockState(candidate);
                if (SolariteRailBlock.isStopper(s)) {
                    return candidate;
                }
            }
        }
        return null;
    }

    private static boolean usefulOres$rampAhead(Level level, BlockPos start, BlockState startState, Vec3 velocity) {
        Direction dir = Math.abs(velocity.x) >= Math.abs(velocity.z)
                ? (velocity.x > 0.0D ? Direction.EAST : Direction.WEST)
                : (velocity.z > 0.0D ? Direction.SOUTH : Direction.NORTH);
        BlockPos cur = start;
        BlockState curState = startState;
        for (int i = 0; i <= SLOPE_LOOKAHEAD; i++) {
            if (BaseRailBlock.isRail(curState)) {
                RailShape shape = curState.getValue(((BaseRailBlock) curState.getBlock()).getShapeProperty());
                if (usefulOres$ascendsToward(shape, dir)) return true;
            }
            BlockPos next = cur.relative(dir);
            BlockPos found = null;
            for (BlockPos candidate : new BlockPos[] {next, next.above(), next.below()}) {
                if (BaseRailBlock.isRail(level.getBlockState(candidate))) {
                    found = candidate;
                    break;
                }
            }
            if (found == null) return false;
            cur = found;
            curState = level.getBlockState(found);
        }
        return false;
    }

    private static boolean usefulOres$ascendsToward(RailShape shape, Direction dir) {
        return switch (shape) {
            case ASCENDING_EAST -> dir == Direction.EAST;
            case ASCENDING_WEST -> dir == Direction.WEST;
            case ASCENDING_NORTH -> dir == Direction.NORTH;
            case ASCENDING_SOUTH -> dir == Direction.SOUTH;
            default -> false;
        };
    }

    @Inject(method = "getMaxSpeed", at = @At("HEAD"), cancellable = true)
    private void usefulOres$solariteMaxSpeed(CallbackInfoReturnable<Double> cir) {
        AbstractMinecart cart = (AbstractMinecart) (Object) this;
        if (cart instanceof SolariteBatteryMinecartEntity) return;
        if (usefulOres$rampLimited) return;
        if (usefulOres$isActiveSolariteRail(cart)) {
            cir.setReturnValue(SOLARITE_MAX_SPEED);
        }
    }

    @Inject(method = "getCurrentCartSpeedCapOnRail", at = @At("HEAD"), cancellable = true, remap = false)
    private void usefulOres$solariteRailSpeedCap(CallbackInfoReturnable<Float> cir) {
        AbstractMinecart cart = (AbstractMinecart) (Object) this;
        if (cart instanceof SolariteBatteryMinecartEntity) return;
        if (usefulOres$rampLimited) return;
        if (usefulOres$isActiveSolariteRail(cart)) {
            cir.setReturnValue((float) SOLARITE_MAX_SPEED);
        }
    }

    @Inject(method = "moveAlongTrack", at = @At("TAIL"))
    private void usefulOres$solariteDayBoost(BlockPos pos, BlockState state, CallbackInfo ci) {
        AbstractMinecart cart = (AbstractMinecart) (Object) this;
        if (cart instanceof SolariteBatteryMinecartEntity) return;
        if (!(cart.level() instanceof net.minecraft.server.level.ServerLevel)) return;
        if (!(state.getBlock() instanceof SolariteRailBlock)) return;
        if (SolariteRailBlock.isStopper(state)) {
            com.neutrinodust.useful_ores.solar.SolariteRailPowerTracker.rememberDirection(cart, cart.getDeltaMovement());
            SolariteRailBlock.snapCartToStopperCenter(cart, pos, state);
            return;
        }

        if (!SolariteRailBlock.shouldBeActive(cart.level(), pos)) return;
        if (usefulOres$rampLimited) {
            Vec3 v = cart.getDeltaMovement();
            double sp = Math.sqrt(v.x * v.x + v.z * v.z);
            if (sp > EPS && sp < SLOPE_SAFE_SPEED) {
                double k = SLOPE_SAFE_SPEED / sp;
                cart.setDeltaMovement(v.x * k, v.y, v.z * k);
            }
            return;
        }

        Vec3 velocity = cart.getDeltaMovement();
        Vec3 horizontal = new Vec3(velocity.x, 0.0D, velocity.z);
        double speed = horizontal.length();

        if (speed <= 0.01D) {
            Vec3 rebound = usefulOres$deadEndReboundDirection(cart.level(), pos, state);
            if (rebound.lengthSqr() > EPS) {
                cart.setDeltaMovement(rebound.x * 0.06D, velocity.y, rebound.z * 0.06D);
            }
            return;
        }

        double boostedSpeed = Math.min(SOLARITE_MAX_SPEED, speed + SOLARITE_ACCELERATION);
        if (boostedSpeed <= speed + EPS) return;

        double scale = boostedSpeed / speed;
        cart.setDeltaMovement(velocity.x * scale, velocity.y, velocity.z * scale);
    }

    private static Vec3 usefulOres$deadEndReboundDirection(Level level, BlockPos pos, BlockState state) {
        if (!state.hasProperty(SolariteRailBlock.SHAPE)) return Vec3.ZERO;
        RailShape shape = state.getValue(SolariteRailBlock.SHAPE);
        if (shape == RailShape.EAST_WEST) {
            boolean west = usefulOres$isSolidDeadEnd(level, pos.west());
            boolean east = usefulOres$isSolidDeadEnd(level, pos.east());
            if (west && !east) return new Vec3(1.0D, 0.0D, 0.0D);
            if (east && !west) return new Vec3(-1.0D, 0.0D, 0.0D);
        } else if (shape == RailShape.NORTH_SOUTH) {
            boolean north = usefulOres$isSolidDeadEnd(level, pos.north());
            boolean south = usefulOres$isSolidDeadEnd(level, pos.south());
            if (north && !south) return new Vec3(0.0D, 0.0D, 1.0D);
            if (south && !north) return new Vec3(0.0D, 0.0D, -1.0D);
        }
        return Vec3.ZERO;
    }

    private static boolean usefulOres$isSolidDeadEnd(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return !BaseRailBlock.isRail(s) && !s.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean usefulOres$isActiveSolariteRail(AbstractMinecart cart) {
        Level level = cart.level();
        BlockPos pos = usefulOres$railPos(cart);
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof SolariteRailBlock
                && SolariteRailBlock.shouldBeActive(level, pos);
    }

    private static BlockPos usefulOres$railPos(AbstractMinecart cart) {
        int x = net.minecraft.util.Mth.floor(cart.getX());
        int z = net.minecraft.util.Mth.floor(cart.getZ());
        double below = cart.getY() - 0.1D - 1.0E-5D;
        BlockPos candidate = BlockPos.containing(x, below, z);
        if (net.minecraft.world.level.block.BaseRailBlock.isRail(cart.level().getBlockState(candidate))) {
            return candidate;
        }
        return BlockPos.containing(cart.getX(), cart.getY(), cart.getZ());
    }
}
