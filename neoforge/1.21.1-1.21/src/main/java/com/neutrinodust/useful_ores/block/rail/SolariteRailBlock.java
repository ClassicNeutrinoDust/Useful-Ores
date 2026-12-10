package com.neutrinodust.useful_ores.block.rail;

import com.mojang.serialization.MapCodec;
import com.neutrinodust.useful_ores.entity.SolariteBatteryMinecartEntity;
import com.neutrinodust.useful_ores.solar.SolariteRailPowerTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class SolariteRailBlock extends BaseRailBlock {
    public static final MapCodec<SolariteRailBlock> CODEC = simpleCodec(SolariteRailBlock::new);
    public static final EnumProperty<RailShape> SHAPE = BlockStateProperties.RAIL_SHAPE;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    public static final BooleanProperty LIT = BooleanProperty.create("lit");
    public static final IntegerProperty STOPPER = IntegerProperty.create("stopper", 0, 2);

    private static final int CHECK_PERIOD = 5;

    public SolariteRailBlock(Properties properties) {
        super(true, properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(SHAPE, RailShape.NORTH_SOUTH)
                .setValue(WATERLOGGED, false)
                .setValue(LIT, false)
                .setValue(STOPPER, 0));
    }

    @Override
    public MapCodec<SolariteRailBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, WATERLOGGED, LIT, STOPPER);
    }

    @Override
    public EnumProperty<RailShape> getShapeProperty() {
        return SHAPE;
    }

    @Override
    public float getRailMaxSpeed(BlockState state, Level level, BlockPos pos, AbstractMinecart cart) {
        if (shouldBeActive(level, pos) && !isStopper(state)) {
            return 1.6F;
        }
        return 0.4F;
    }


    public static boolean isActive(BlockState state) {
        return state.getBlock() instanceof SolariteRailBlock
                && state.hasProperty(LIT)
                && state.getValue(LIT);
    }

    public static void snapCartToStopperCenter(net.minecraft.world.entity.Entity cart, BlockPos pos, BlockState state) {
        if (cart == null || pos == null || state == null) return;
        double cx = pos.getX() + 0.5D;
        double cz = pos.getZ() + 0.5D;
        boolean ascending = false;
        if (state.hasProperty(SHAPE)) {
            RailShape shape = state.getValue(SHAPE);
            ascending = shape == RailShape.ASCENDING_EAST || shape == RailShape.ASCENDING_WEST
                    || shape == RailShape.ASCENDING_NORTH || shape == RailShape.ASCENDING_SOUTH;
        }
        double cy = ascending ? (pos.getY() + 0.5625D) : cart.getY();
        if (Math.abs(cart.getX() - cx) > 0.002D || Math.abs(cart.getZ() - cz) > 0.002D || (ascending && Math.abs(cart.getY() - cy) > 0.02D)) {
            cart.setPos(cx, cy, cz);
        }
        if (!ascending) {
            cart.setXRot(0.0F);
        }
        cart.setDeltaMovement(Vec3.ZERO);
    }

    public static boolean isStopper(BlockState state) {
        return state.getBlock() instanceof SolariteRailBlock
                && state.hasProperty(STOPPER)
                && state.getValue(STOPPER) > 0;
    }

    public static boolean isDaytimeActive(Level level, BlockPos pos) {
        return level.dimension() == Level.OVERWORLD && Math.floorMod(level.getDayTime(), 24000L) < 12000L && level.getSkyDarken() < 4;
    }

    public static boolean shouldBeActive(Level level, BlockPos pos) {
        return isDaytimeActive(level, pos) || SolariteRailPowerTracker.isBatteryPowered(level, pos);
    }

    public static boolean hasExternalRedstoneSignal(Level level, BlockPos pos) {
        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
            BlockPos nPos = pos.relative(dir);
            BlockState nState = level.getBlockState(nPos);
            if (nState.is(net.minecraft.world.level.block.Blocks.REDSTONE_WIRE)) {
                int power = nState.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER);
                if (power > 0) {
                    if (SolariteRailPowerTracker.isBatteryWire(level, nPos) && power <= 8) {
                        continue;
                    }
                    return true;
                }
            } else if (level.getSignal(nPos, dir) > 0) {
                return true;
            }
        }
        return false;
    }

    public static int computeStopperMode(Level level, BlockPos pos) {
        if (!hasExternalRedstoneSignal(level, pos)) return 0;
        return SolariteRailPowerTracker.isBatteryPowered(level, pos) ? 2 : 1;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState placed = super.getStateForPlacement(context);
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        return placed
                .setValue(LIT, shouldBeActive(level, pos))
                .setValue(STOPPER, computeStopperMode(level, pos));
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && oldState.getBlock() != this) {
            refreshState(level, pos);
            level.scheduleTick(pos, this, CHECK_PERIOD);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, neighborPos, movedByPiston);
        if (!level.isClientSide()) {
            refreshState(level, pos);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        refreshState(level, pos);
        level.scheduleTick(pos, this, CHECK_PERIOD);
    }

    public static void refreshState(Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof SolariteRailBlock)) return;
        boolean newLit = shouldBeActive(level, pos);
        int oldStopper = state.getValue(STOPPER);
        int newStopper = computeStopperMode(level, pos);
        if (state.getValue(LIT) != newLit || oldStopper != newStopper) {
            BlockState updated = state.setValue(LIT, newLit).setValue(STOPPER, newStopper);
            level.setBlock(pos, updated, 3);
            if (oldStopper > 0 && newStopper == 0) {
                releaseStoppedMinecarts(level, pos, updated);
            }
        }
    }

    private static void releaseStoppedMinecarts(Level level, BlockPos pos, BlockState state) {
        AABB box = new AABB(pos).inflate(0.25D, 0.5D, 0.25D);
        List<AbstractMinecart> carts = level.getEntitiesOfClass(AbstractMinecart.class, box);
        if (carts.isEmpty()) return;
        boolean lit = state.getValue(LIT);
        for (AbstractMinecart cart : carts) {
            Vec3 dir = resolveLaunchDirection(level, pos, state, cart);
            if (dir.lengthSqr() < 1.0E-8D) continue;
            if (cart instanceof SolariteBatteryMinecartEntity solarCart) {
                double speed = lit ? SolariteBatteryMinecartEntity.SOLARITE_MAX_SPEED
                        : Math.max(0.2D, solarCart.getCruiseSpeed());
                solarCart.setLastPropulsionDirection(dir);
                solarCart.setDeltaMovement(dir.x * speed, 0.0D, dir.z * speed);
            } else {
                double pushSpeed = lit ? 1.6D : 0.8D;
                cart.setDeltaMovement(dir.x * pushSpeed, 0.0D, dir.z * pushSpeed);
            }
        }
    }

    private static Vec3 resolveLaunchDirection(Level level, BlockPos pos, BlockState state, AbstractMinecart cart) {
        Vec3 stored = SolariteRailPowerTracker.consumeDirection(cart);
        RailShape shape = state.getValue(SHAPE);
        if (stored.lengthSqr() > 1.0E-8D) {
            Vec3 projected = projectOntoAxis(stored, shape);
            if (projected.lengthSqr() > 1.0E-8D) return projected.normalize();
            return stored.normalize();
        }
        if (shape == RailShape.EAST_WEST || shape == RailShape.ASCENDING_EAST || shape == RailShape.ASCENDING_WEST) {
            if (level.getBlockState(pos.west()).isRedstoneConductor(level, pos.west())) return new Vec3(1.0D, 0.0D, 0.0D);
            if (level.getBlockState(pos.east()).isRedstoneConductor(level, pos.east())) return new Vec3(-1.0D, 0.0D, 0.0D);
            return new Vec3(1.0D, 0.0D, 0.0D);
        }
        if (shape == RailShape.NORTH_SOUTH || shape == RailShape.ASCENDING_NORTH || shape == RailShape.ASCENDING_SOUTH) {
            if (level.getBlockState(pos.north()).isRedstoneConductor(level, pos.north())) return new Vec3(0.0D, 0.0D, 1.0D);
            if (level.getBlockState(pos.south()).isRedstoneConductor(level, pos.south())) return new Vec3(0.0D, 0.0D, -1.0D);
            return new Vec3(0.0D, 0.0D, 1.0D);
        }
        return switch (shape) {
            case SOUTH_EAST -> new Vec3(0.70710678D, 0.0D, -0.70710678D);
            case SOUTH_WEST -> new Vec3(-0.70710678D, 0.0D, -0.70710678D);
            case NORTH_WEST -> new Vec3(-0.70710678D, 0.0D, 0.70710678D);
            case NORTH_EAST -> new Vec3(0.70710678D, 0.0D, 0.70710678D);
            default -> new Vec3(1.0D, 0.0D, 0.0D);
        };
    }

    private static Vec3 projectOntoAxis(Vec3 vec, RailShape shape) {
        return switch (shape) {
            case NORTH_SOUTH, ASCENDING_NORTH, ASCENDING_SOUTH -> new Vec3(0.0D, 0.0D, vec.z);
            case EAST_WEST, ASCENDING_EAST, ASCENDING_WEST -> new Vec3(vec.x, 0.0D, 0.0D);
            default -> new Vec3(vec.x, 0.0D, vec.z);
        };
    }
}
