package com.neutrinodust.useful_ores.solar;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

public final class SolariteRailPowerTracker {

    private static final Map<Level, Map<BlockPos, Long>> RAIL_LEASES = new WeakHashMap<>();
    private static final Map<Level, Map<BlockPos, Long>> WIRE_LEASES = new WeakHashMap<>();
    private static final Map<Entity, Vec3> STOPPED_DIRECTIONS = new WeakHashMap<>();

    private SolariteRailPowerTracker() {}

    public static void leaseRail(Level level, BlockPos pos, long expiresAtTick) {
        if (level == null || level.isClientSide()) return;
        Map<BlockPos, Long> map = RAIL_LEASES.computeIfAbsent(level, k -> new HashMap<>());
        BlockPos key = pos.immutable();
        Long existing = map.get(key);
        if (existing == null || expiresAtTick > existing) {
            map.put(key, expiresAtTick);
        }
    }

    public static boolean isBatteryPowered(Level level, BlockPos pos) {
        if (level == null || level.isClientSide()) return false;
        Map<BlockPos, Long> map = RAIL_LEASES.get(level);
        if (map == null || map.isEmpty()) return false;
        Long expires = map.get(pos);
        if (expires == null) return false;
        long now = level.getGameTime();
        if (now <= expires) {
            return true;
        }
        map.remove(pos);
        return false;
    }

    public static void leaseWire(Level level, BlockPos pos, long expiresAtTick) {
        if (level == null || level.isClientSide()) return;
        Map<BlockPos, Long> map = WIRE_LEASES.computeIfAbsent(level, k -> new HashMap<>());
        BlockPos key = pos.immutable();
        Long existing = map.get(key);
        if (existing == null || expiresAtTick > existing) {
            map.put(key, expiresAtTick);
        }
    }

    public static boolean isBatteryWire(Level level, BlockPos pos) {
        if (level == null || level.isClientSide()) return false;
        Map<BlockPos, Long> map = WIRE_LEASES.get(level);
        if (map == null || map.isEmpty()) return false;
        Long expires = map.get(pos);
        if (expires == null) return false;
        long now = level.getGameTime();
        if (now <= expires) {
            return true;
        }
        map.remove(pos);
        return false;
    }

    public static void pruneExpired(Level level) {
        if (level == null || level.isClientSide()) return;
        long now = level.getGameTime();
        pruneMap(RAIL_LEASES.get(level), now);
        pruneMap(WIRE_LEASES.get(level), now);
    }

    private static void pruneMap(Map<BlockPos, Long> map, long now) {
        if (map == null || map.isEmpty()) return;
        Iterator<Map.Entry<BlockPos, Long>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            if (now > it.next().getValue()) {
                it.remove();
            }
        }
    }

    public static void rememberDirection(Entity cart, Vec3 movement) {
        if (cart == null || movement == null) return;
        double h = Math.hypot(movement.x, movement.z);
        if (h > 0.01D) {
            STOPPED_DIRECTIONS.put(cart, new Vec3(movement.x / h, 0.0D, movement.z / h));
        }
    }

    public static Vec3 consumeDirection(Entity cart) {
        if (cart == null) return Vec3.ZERO;
        Vec3 dir = STOPPED_DIRECTIONS.remove(cart);
        return dir == null ? Vec3.ZERO : dir;
    }
}
