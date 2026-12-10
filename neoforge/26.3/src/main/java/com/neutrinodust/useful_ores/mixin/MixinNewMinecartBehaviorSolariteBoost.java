package com.neutrinodust.useful_ores.mixin;

import com.neutrinodust.useful_ores.block.rail.SolariteRailBlock;
import com.neutrinodust.useful_ores.entity.SolariteBatteryMinecartEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.NewMinecartBehavior;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NewMinecartBehavior.class)
public abstract class MixinNewMinecartBehaviorSolariteBoost {

    private AbstractMinecart usefulOres$minecart() {
        return ((MixinMinecartBehaviorAccessor) (Object) this).usefulOres$getMinecart();
    }

    @Inject(method = "getMaxSpeed", at = @At("HEAD"), cancellable = true)
    private void usefulOres$solariteMaxSpeed(ServerLevel level, CallbackInfoReturnable<Double> cir) {
        AbstractMinecart cart = usefulOres$minecart();
        if (!(cart instanceof SolariteBatteryMinecartEntity) && isActiveSolariteRail(cart, level)) {
            cir.setReturnValue(1.6D);
            return;
        }

        int blocksPerSecond;
        try {
            blocksPerSecond = level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.MAX_MINECART_SPEED);
        } catch (IllegalArgumentException ex) {
            blocksPerSecond = 8;
        }
        double waterFactor = cart.isInWater() ? 0.5 : 1.0;
        cir.setReturnValue(blocksPerSecond * waterFactor / 20.0);
    }

    @Inject(method = "calculateBoostTrackSpeed", at = @At("HEAD"), cancellable = true)
    private void usefulOres$solariteBoost(Vec3 movement, BlockPos pos, BlockState state,
                                           CallbackInfoReturnable<Vec3> cir) {
        AbstractMinecart cart = usefulOres$minecart();
        if (SolariteRailBlock.isStopper(state)) {
            com.neutrinodust.useful_ores.solar.SolariteRailPowerTracker.rememberDirection(cart, movement);
            SolariteRailBlock.snapCartToStopperCenter(cart, pos, state);
            cir.setReturnValue(Vec3.ZERO);
            return;
        }
        if (cart instanceof SolariteBatteryMinecartEntity) return;
        if (!(state.getBlock() instanceof SolariteRailBlock) || !state.getValue(SolariteRailBlock.LIT)) return;

        double speed = movement.horizontalDistance();
        double max = 1.6D;

        if (speed < 0.01D) {

            Vec3 start = usefulOres$stationaryStartDirection(cart, state, pos);
            if (start.lengthSqr() > 1.0e-12) {
                cir.setReturnValue(start.scale(0.02D));
            }
            return;
        }

        double boosted = Math.min(max, speed + 0.10D);
        if (boosted > speed) {
            cir.setReturnValue(movement.scale(boosted / speed));
        }
    }


    @Inject(method = "stepAlongTrack", at = @At("HEAD"), cancellable = true)
    private void usefulOres$smoothSlopeStep(BlockPos pos, RailShape shape, double movementLeft,
                                            CallbackInfoReturnable<Double> cir) {
        AbstractMinecart cart = usefulOres$minecart();
        BlockState trackState = cart.level().getBlockState(pos);
        if (SolariteRailBlock.isStopper(trackState)) {
            com.neutrinodust.useful_ores.solar.SolariteRailPowerTracker.rememberDirection(cart, cart.getDeltaMovement());
            SolariteRailBlock.snapCartToStopperCenter(cart, pos, trackState);
            cir.setReturnValue(0.0D);
            return;
        }
        if (!(cart instanceof SolariteBatteryMinecartEntity)) return;
        if (!cart.isOnRails() || movementLeft <= 1.0e-5D) return;

        int ux;
        int uz;
        switch (shape) {
            case ASCENDING_EAST -> { ux = 1; uz = 0; }
            case ASCENDING_WEST -> { ux = -1; uz = 0; }
            case ASCENDING_SOUTH -> { ux = 0; uz = 1; }
            case ASCENDING_NORTH -> { ux = 0; uz = -1; }
            default -> { return; }
        }

        Vec3 movement = cart.getDeltaMovement();
        double signedSpeed = movement.x * ux + movement.z * uz;
        double hSpeed = Math.abs(signedSpeed);
        if (hSpeed < 1.0e-5D) return;

        boolean goingUphill = signedSpeed > 0.0D;
        int dx = goingUphill ? ux : -ux;
        int dz = goingUphill ? uz : -uz;

        BlockPos ahead = goingUphill ? pos.offset(ux, 1, uz) : pos.offset(-ux, 0, -uz);
        if (!cart.level().getBlockState(ahead).getCollisionShape(cart.level(), ahead).isEmpty()) {
            return;
        }

        net.minecraft.world.phys.AABB probe = cart.getBoundingBox().move(dx * 0.25D, goingUphill ? 0.25D : -0.25D, dz * 0.25D);
        if (!cart.level().getEntities(cart, probe, e -> e.isAlive() && !e.isSpectator()
                && !cart.hasPassenger(e)
                && (e instanceof net.minecraft.world.entity.player.Player || e instanceof AbstractMinecart)).isEmpty()) {
            return;
        }

        double t = switch (shape) {
            case ASCENDING_EAST -> cart.getX() - pos.getX();
            case ASCENDING_WEST -> (pos.getX() + 1.0D) - cart.getX();
            case ASCENDING_SOUTH -> cart.getZ() - pos.getZ();
            case ASCENDING_NORTH -> (pos.getZ() + 1.0D) - cart.getZ();
            default -> 0.0D;
        };

        double distToExit = Math.max(0.0D, goingUphill ? (1.0D - t) : t);
        double newT;
        double remaining;
        if (movementLeft >= distToExit - 1.0e-6D) {
            newT = goingUphill ? (1.0D + 1.0e-5D) : -1.0e-5D;
            remaining = Math.max(0.0D, movementLeft - distToExit);
        } else {
            newT = goingUphill ? (t + movementLeft) : (t - movementLeft);
            remaining = 0.0D;
        }

        double nx = switch (shape) {
            case ASCENDING_EAST -> pos.getX() + newT;
            case ASCENDING_WEST -> (pos.getX() + 1.0D) - newT;
            default -> pos.getX() + 0.5D;
        };
        double nz = switch (shape) {
            case ASCENDING_SOUTH -> pos.getZ() + newT;
            case ASCENDING_NORTH -> (pos.getZ() + 1.0D) - newT;
            default -> pos.getZ() + 0.5D;
        };
        double ny = pos.getY() + 0.1D + Math.max(0.0D, Math.min(1.0D, newT));

        cart.setPos(nx, ny, nz);
        cart.setOnRails(true);
        cart.horizontalCollision = false;
        cart.verticalCollision = false;
        cart.setDeltaMovement(new Vec3(dx * hSpeed, goingUphill ? hSpeed : -hSpeed, dz * hSpeed));
        cir.setReturnValue(remaining);
    }


    @Inject(method = "tick", at = @At("TAIL"))
    private void usefulOres$levelOnStopperRail(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        AbstractMinecart cart = usefulOres$minecart();
        BlockState state = cart.level().getBlockState(cart.getCurrentBlockPosOrRailBelow());
        if (SolariteRailBlock.isStopper(state) && state.hasProperty(SolariteRailBlock.SHAPE)) {
            RailShape shape = state.getValue(SolariteRailBlock.SHAPE);
            boolean ascending = shape == RailShape.ASCENDING_EAST || shape == RailShape.ASCENDING_WEST
                    || shape == RailShape.ASCENDING_NORTH || shape == RailShape.ASCENDING_SOUTH;
            if (!ascending) {
                cart.setXRot(0.0F);
                cart.xRotO = 0.0F;
            }
            if (cart.level().isClientSide()) {
                cart.setDeltaMovement(Vec3.ZERO);
            }
        }
    }

    private static boolean isActiveSolariteRail(AbstractMinecart cart, ServerLevel level) {
        BlockState state = level.getBlockState(cart.getCurrentBlockPosOrRailBelow());
        return state.getBlock() instanceof SolariteRailBlock
                && state.hasProperty(SolariteRailBlock.LIT)
                && state.getValue(SolariteRailBlock.LIT);
    }

    private static Vec3 usefulOres$stationaryStartDirection(AbstractMinecart cart, BlockState state, BlockPos pos) {
        if (!state.hasProperty(SolariteRailBlock.SHAPE)) return Vec3.ZERO;
        RailShape shape = state.getValue(SolariteRailBlock.SHAPE);
        if (shape == RailShape.EAST_WEST) {
            if (cart.isRedstoneConductor(pos.west())) return new Vec3(1, 0, 0);
            if (cart.isRedstoneConductor(pos.east())) return new Vec3(-1, 0, 0);
        } else if (shape == RailShape.NORTH_SOUTH) {
            if (cart.isRedstoneConductor(pos.north())) return new Vec3(0, 0, 1);
            if (cart.isRedstoneConductor(pos.south())) return new Vec3(0, 0, -1);
        }
        return Vec3.ZERO;
    }
}

