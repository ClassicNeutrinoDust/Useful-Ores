package com.neutrinodust.useful_ores.solar;

import com.neutrinodust.useful_ores.util.NbtCompat;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.neutrinodust.useful_ores.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class SolarBatteryBlockEntity extends BlockEntity {

    private int energy;

    public SolarBatteryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SOLAR_BATTERY.get(), pos, state);
    }

    public int getEnergy() {
        return energy;
    }

    public void setEnergy(int energy) {
        this.energy = Math.max(0, Math.min(SolarBatteryItem.MAX_ENERGY, energy));
        setChanged();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SolarBatteryBlockEntity be) {
        if (level.isClientSide()) return;
        int startEnergy = be.energy;
        int oldStage = SolarBatteryBlock.stageForEnergy(be.energy);

        boolean isDaytime = (level.getDayTime() % 24000L) < 12000L;
        if (be.energy < SolarBatteryItem.MAX_ENERGY && isDaytime && !level.isRaining() && level.canSeeSky(pos.above())) {
            be.energy = Math.min(SolarBatteryItem.MAX_ENERGY, be.energy + 1);
            be.setChanged();

            int newStage = SolarBatteryBlock.stageForEnergy(be.energy);
            if (newStage != oldStage) {
                level.setBlock(pos, state.setValue(SolarBatteryBlock.CHARGE, newStage), 3);
            }

            if (level instanceof ServerLevel serverLevel && level.getGameTime() % 5 == 0) {
                spawnSunPullParticles(serverLevel, pos);
            }
        }
    
        transferAdjacentEnergy(level, pos, be);

        if (be.energy != startEnergy) {
            be.setChanged();
            int newStage = SolarBatteryBlock.stageForEnergy(be.energy);
            if (newStage != oldStage) {
                level.setBlock(pos, state.setValue(SolarBatteryBlock.CHARGE, newStage), 3);
            }
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }
    }

    private static void spawnSunPullParticles(ServerLevel serverLevel, BlockPos origin) {
        RandomSource random = serverLevel.getRandom();
        double topY = origin.getY() + 1.0 + 0.3 + random.nextDouble() * 0.4;
        double px = origin.getX() + 0.25 + random.nextDouble() * 0.5;
        double pz = origin.getZ() + 0.25 + random.nextDouble() * 0.5;
        serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                px, topY, pz, 0, 0.0, -0.05, 0.0, 1.0);
    }

    @Override
    protected void saveAdditional(CompoundTag output, HolderLookup.Provider registries) {
        super.saveAdditional(output, registries);
        output.putInt("Energy", energy);
    }

    @Override
    protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
        super.loadAdditional(input, registries);
        energy = NbtCompat.getIntOr(input, "Energy", 0);
    }

    private int railOutputMask = 0;

    public boolean isOutputtingTo(net.minecraft.core.Direction dir) {
        return dir != null && dir.getAxis().isHorizontal()
                && (railOutputMask & (1 << dir.get2DDataValue())) != 0;
    }

    private static void setRailOutputMask(Level level, BlockPos pos, BlockState state, SolarBatteryBlockEntity be, int newMask) {
        if (be.railOutputMask != newMask) {
            be.railOutputMask = newMask;
            level.updateNeighborsAt(pos, state.getBlock());
        }
    }

    private static void transferAdjacentEnergy(Level level, BlockPos pos, SolarBatteryBlockEntity be) {
        BlockState state = level.getBlockState(pos);
        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
            if (be.energy <= 0) break;
            BlockPos adj = pos.relative(dir);
            BlockEntity neighborBe = level.getBlockEntity(adj);
            SolariteFurnaceBlockEntity furnace = null;
            if (neighborBe instanceof SolariteFurnaceBlockEntity directFurnace) {
                furnace = directFurnace;
            } else if (level.getBlockState(adj).getBlock() instanceof SolariteFurnacePartBlock) {
                BlockPos controllerPos = SolariteFurnacePartBlock.controllerPos(level.getBlockState(adj), adj);
                if (level.getBlockEntity(controllerPos) instanceof SolariteFurnaceBlockEntity partFurnace) {
                    furnace = partFurnace;
                }
            }
            if (furnace != null) {
                int accepted = furnace.acceptAdjacentBatteryCharge(Math.min(2, be.energy));
                if (accepted > 0) {
                    be.energy = Math.max(0, be.energy - accepted);
                }
            }
        }
        if (be.energy <= 0 || hasExternalDisableSignal(level, pos, be)) {
            setRailOutputMask(level, pos, state, be, 0);
            return;
        }
        powerConnectedSolariteRails(level, pos, state, be);
    }

    private static boolean hasExternalDisableSignal(Level level, BlockPos pos, SolarBatteryBlockEntity be) {
        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
            BlockPos nPos = pos.relative(dir);
            BlockState nState = level.getBlockState(nPos);
            boolean isOutputSide = dir.getAxis().isHorizontal() && be.isOutputtingTo(dir);
            if (isOutputSide && nState.is(net.minecraft.world.level.block.Blocks.REDSTONE_WIRE)) {
                int power = nState.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER);
                if (power > 8) {
                    return true;
                }
                continue;
            }
            if (level.getSignal(nPos, dir) > 0) {
                return true;
            }
        }
        return false;
    }

    private static void powerConnectedSolariteRails(Level level, BlockPos batteryPos, BlockState state, SolarBatteryBlockEntity be) {
        int newMask = 0;
        java.util.Set<BlockPos> activeWires = new java.util.LinkedHashSet<>();
        java.util.Set<BlockPos> seedRails = new java.util.LinkedHashSet<>();

        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos start = batteryPos.relative(dir);
            BlockState startState = level.getBlockState(start);
            if (!isBatteryUsableRedstoneDust(startState)) continue;

            java.util.ArrayDeque<BlockPos> wireQueue = new java.util.ArrayDeque<>();
            java.util.Map<BlockPos, Integer> wireDist = new java.util.HashMap<>();
            java.util.Set<BlockPos> sideSeeds = new java.util.LinkedHashSet<>();
            wireDist.put(start.immutable(), 0);
            wireQueue.add(start.immutable());

            while (!wireQueue.isEmpty()) {
                BlockPos cur = wireQueue.poll();
                int dist = wireDist.get(cur);
                for (net.minecraft.core.Direction wDir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    BlockPos[] offsets = new BlockPos[] { cur.relative(wDir), cur.relative(wDir).above(), cur.relative(wDir).below() };
                    for (BlockPos next : offsets) {
                        BlockState nextState = level.getBlockState(next);
                        if (nextState.getBlock() instanceof com.neutrinodust.useful_ores.block.rail.SolariteRailBlock) {
                            sideSeeds.add(next.immutable());
                            continue;
                        }
                        if (dist < 7 && isBatteryUsableRedstoneDust(nextState) && !wireDist.containsKey(next)) {
                            wireDist.put(next.immutable(), dist + 1);
                            wireQueue.add(next.immutable());
                        }
                    }
                }
            }

            if (!sideSeeds.isEmpty()) {
                newMask |= (1 << dir.get2DDataValue());
                activeWires.addAll(wireDist.keySet());
                seedRails.addAll(sideSeeds);
            }
        }

        setRailOutputMask(level, batteryPos, state, be, newMask);
        if (seedRails.isEmpty()) return;

        long now = level.getGameTime();
        long expires = now + 8L;
        for (BlockPos wirePos : activeWires) {
            SolariteRailPowerTracker.leaseWire(level, wirePos, expires);
        }

        java.util.ArrayDeque<BlockPos> railQueue = new java.util.ArrayDeque<>();
        java.util.Map<BlockPos, Integer> railDist = new java.util.HashMap<>();
        for (BlockPos seed : seedRails) {
            railDist.put(seed, 0);
            railQueue.add(seed);
        }

        while (!railQueue.isEmpty()) {
            BlockPos cur = railQueue.poll();
            int dist = railDist.get(cur);
            if (dist >= 8) continue;
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockPos[] offsets = new BlockPos[] { cur.relative(dir), cur.relative(dir).above(), cur.relative(dir).below() };
                for (BlockPos next : offsets) {
                    if (railDist.containsKey(next)) continue;
                    BlockState nextState = level.getBlockState(next);
                    if (nextState.getBlock() instanceof com.neutrinodust.useful_ores.block.rail.SolariteRailBlock) {
                        railDist.put(next.immutable(), dist + 1);
                        railQueue.add(next.immutable());
                    }
                }
            }
        }

        for (BlockPos railPos : railDist.keySet()) {
            SolariteRailPowerTracker.leaseRail(level, railPos, expires);
            com.neutrinodust.useful_ores.block.rail.SolariteRailBlock.refreshState(level, railPos);
            BlockState rState = level.getBlockState(railPos);
            if (rState.getBlock() instanceof com.neutrinodust.useful_ores.block.rail.SolariteRailBlock
                    && rState.hasProperty(com.neutrinodust.useful_ores.block.rail.SolariteRailBlock.STOPPER)
                    && rState.getValue(com.neutrinodust.useful_ores.block.rail.SolariteRailBlock.STOPPER) == 2) {
                net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(railPos).inflate(0.25D, 0.5D, 0.25D);
                java.util.List<com.neutrinodust.useful_ores.entity.SolariteBatteryMinecartEntity> carts =
                        level.getEntitiesOfClass(com.neutrinodust.useful_ores.entity.SolariteBatteryMinecartEntity.class, box);
                for (com.neutrinodust.useful_ores.entity.SolariteBatteryMinecartEntity cart : carts) {
                    if (be.energy <= 0) break;
                    if (cart.rechargeFromBlock(0.005F)) {
                        be.energy = Math.max(0, be.energy - 1);
                        if (level instanceof ServerLevel serverLevel && now % 5L == 0L) {
                            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                                    cart.getX(), cart.getY() + 0.6D, cart.getZ(), 2, 0.2D, 0.15D, 0.2D, 0.02D);
                        }
                    }
                }
            }
        }

        if (be.energy > 0 && now % 3L == 0L) {
            be.energy = Math.max(0, be.energy - 1);
        }
    }

    private static boolean isBatteryUsableRedstoneDust(BlockState state) {
        return state.is(net.minecraft.world.level.block.Blocks.REDSTONE_WIRE)
                && state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER)
                && state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER) <= 8;
    }
}
