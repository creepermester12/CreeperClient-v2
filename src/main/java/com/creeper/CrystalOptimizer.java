package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.HashSet;

final class CrystalOptimizer {
    private static final int SPAWN_GRACE_TICKS = 40;
    private static final Set<UUID> attackedCrystals = new HashSet<>();
    private static final Map<BlockPos, Long> pendingPlacements = new HashMap<>();

    private CrystalOptimizer() {}

    static void reset() {
        attackedCrystals.clear();
        pendingPlacements.clear();
    }

    static int effectiveCooldown(int configuredDelay) {
        if (!Module.CRYSTALOPTIMIZER.enabled) return configuredDelay;
        return Math.max(0, configuredDelay - Config.crystalOptimizerTickReduction);
    }

    static boolean allowsAttack(EndCrystalEntity crystal) {
        return !Module.CRYSTALOPTIMIZER.enabled || attackedCrystals.add(crystal.getUuid());
    }

    static boolean allowsPlacement(MinecraftClient mc, BlockPos base) {
        if (!Module.CRYSTALOPTIMIZER.enabled) return true;
        prune(mc);
        Long placedAt = pendingPlacements.get(base);
        if (placedAt == null) return true;
        return mc.world.getOtherEntities(null, new Box(base.getX(), base.getY() + 1, base.getZ(),
                base.getX() + 1, base.getY() + 3, base.getZ() + 1)).stream()
                .noneMatch(entity -> entity instanceof EndCrystalEntity);
    }

    static void markPlacement(MinecraftClient mc, BlockPos base) {
        if (Module.CRYSTALOPTIMIZER.enabled) pendingPlacements.put(base.toImmutable(), mc.world.getTime());
    }

    static void prune(MinecraftClient mc) {
        if (!Module.CRYSTALOPTIMIZER.enabled) {
            reset();
            return;
        }
        long now = mc.world.getTime();
        pendingPlacements.entrySet().removeIf(entry ->
                now - entry.getValue() > SPAWN_GRACE_TICKS
                        || mc.world.getBlockState(entry.getKey()).isAir());
    }

    static void pruneAttacks(Set<UUID> liveCrystals) {
        if (Module.CRYSTALOPTIMIZER.enabled) attackedCrystals.retainAll(liveCrystals);
    }
}
