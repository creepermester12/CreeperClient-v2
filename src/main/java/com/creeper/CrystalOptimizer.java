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
import java.util.Iterator;

public final class CrystalOptimizer {
    private static final int SPAWN_GRACE_TICKS = 40;
    private static final Set<UUID> attackedCrystals = new HashSet<>();
    private static final Map<BlockPos, Long> pendingPlacements = new HashMap<>();
    private static final Map<UUID, KeptCrystal> keptCrystals = new HashMap<>();
    private static final int KEPT_CRYSTAL_TICKS = 30;
    private static long ticks;

    private record KeptCrystal(long keptAt, int sequence) {}

    private CrystalOptimizer() {}

    static void reset() {
        attackedCrystals.clear();
        pendingPlacements.clear();
        keptCrystals.clear();
        ticks = 0;
    }

    public static void tick(MinecraftClient mc) {
        if (!Module.CRYSTALOPTIMIZER.enabled) {
            reset();
            return;
        }
        ticks++;
        Iterator<Map.Entry<UUID, KeptCrystal>> iterator = keptCrystals.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, KeptCrystal> entry = iterator.next();
            if (ticks - entry.getValue().keptAt > KEPT_CRYSTAL_TICKS) iterator.remove();
        }
        attackedCrystals.removeIf(uuid -> !keptCrystals.containsKey(uuid));
    }

    public static void markAttack(EndCrystalEntity crystal, int sequence) {
        if (!Module.CRYSTALOPTIMIZER.enabled || crystal == null || crystal.isRemoved()) return;
        keptCrystals.put(crystal.getUuid(), new KeptCrystal(ticks, sequence));
        attackedCrystals.add(crystal.getUuid());
    }

    public static void acknowledge(int sequence) {
        keptCrystals.entrySet().removeIf(entry -> entry.getValue().sequence < sequence);
    }

    public static boolean isHidden(net.minecraft.entity.Entity entity) {
        if (!Module.CRYSTALOPTIMIZER.enabled || !(entity instanceof EndCrystalEntity)) return false;
        KeptCrystal kept = keptCrystals.get(entity.getUuid());
        return kept != null && ticks - kept.keptAt <= KEPT_CRYSTAL_TICKS;
    }

    public static java.util.function.Predicate<net.minecraft.entity.Entity> hide(
            java.util.function.Predicate<net.minecraft.entity.Entity> predicate) {
        if (!Module.CRYSTALOPTIMIZER.enabled) return predicate;
        return entity -> !isHidden(entity) && predicate.test(entity);
    }

    public static Iterable<net.minecraft.entity.Entity> hide(Iterable<net.minecraft.entity.Entity> entities) {
        if (!Module.CRYSTALOPTIMIZER.enabled) return entities;
        return () -> {
            Iterator<net.minecraft.entity.Entity> source = entities.iterator();
            return new Iterator<>() {
                private net.minecraft.entity.Entity next;
                private boolean ready;

                private void prepare() {
                    while (!ready && source.hasNext()) {
                        next = source.next();
                        ready = !isHidden(next);
                    }
                }

                @Override public boolean hasNext() {
                    prepare();
                    return ready;
                }

                @Override public net.minecraft.entity.Entity next() {
                    prepare();
                    ready = false;
                    return next;
                }
            };
        };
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
