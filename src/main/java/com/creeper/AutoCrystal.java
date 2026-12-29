package com.creeper;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.DamageUtil;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.explosion.ExplosionImpl;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;

final class AutoCrystal {
    private static final float CRYSTAL_POWER = 6.0f;
    private static final float DAMAGE_RADIUS = CRYSTAL_POWER * 2.0f;
    private static final List<EquipmentSlot> ARMOR_SLOTS = List.of(
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static int cooldown;
    private static RegistryEntry<Enchantment> protection;
    private static RegistryEntry<Enchantment> blastProtection;
    private static boolean enchantmentsResolved;
    private static boolean warnedMissingEnchantments;
    private static PendingPlacement pendingPlacement;

    private record PendingPlacement(BlockPos base, int sourceSlot, int selectedSlot,
                                    int revision, int ticks) {
        PendingPlacement withTicks(int value) {
            return new PendingPlacement(base, sourceSlot, selectedSlot, revision, value);
        }
    }

    private AutoCrystal() {}

    static void reset() {
        cooldown = 0;
        CrystalOptimizer.reset();
        pendingPlacement = null;
        protection = null;
        blastProtection = null;
        enchantmentsResolved = false;
        warnedMissingEnchantments = false;
    }

    static void tick(MinecraftClient mc, ClientPlayerEntity player) {
        if (!Module.AUTOCRYSTAL.enabled) {
            cooldown = 0;
            pendingPlacement = null;
            return;
        }
        if (mc.currentScreen != null || mc.interactionManager == null || mc.world == null
                || player.currentScreenHandler != player.playerScreenHandler || Module.FREECAM.enabled
                || player.isUsingItem()) return;
        if (pendingPlacement != null) {
            if (!advancePendingPlacement(mc, player)) return;
        }
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (!resolveEnchantments(mc)) return;

        PlayerEntity target = chooseTarget(mc, player);
        if (target == null) return;
        double rangeSquared = Config.crystalRange * Config.crystalRange;
        List<PlayerEntity> friends = mc.world.getEntitiesByClass(PlayerEntity.class,
                player.getBoundingBox().expand(Config.crystalRange + DAMAGE_RADIUS + 1),
                FriendsManager::isFriend);

        if (Config.crystalBreak) {
            List<EndCrystalEntity> crystals = mc.world.getEntitiesByClass(EndCrystalEntity.class,
                            player.getBoundingBox().expand(Config.crystalRange),
                            candidate -> candidate.isAlive() && player.squaredDistanceTo(candidate) <= rangeSquared);
            CrystalOptimizer.pruneAttacks(crystals.stream().map(EndCrystalEntity::getUuid).collect(java.util.stream.Collectors.toSet()));
            EndCrystalEntity crystal = crystals
                    .stream()
                    .filter(candidate -> noFriendInBlastRange(friends, candidate.getEntityPos())
                            && safeDamage(candidate.getEntityPos(), player, target))
                    .max(Comparator.comparingDouble(candidate -> estimateDamage(candidate.getEntityPos(), target)))
                    .orElse(null);
            if (crystal != null && CrystalOptimizer.allowsAttack(crystal)) {
                mc.interactionManager.attackEntity(player, crystal);
                player.swingHand(Hand.MAIN_HAND);
                cooldown = CrystalOptimizer.effectiveCooldown(Config.crystalDelay);
                return;
            }
        }

        if (Config.crystalPlace) placeBestCrystal(mc, player, target, rangeSquared, friends);
    }

    private static PlayerEntity chooseTarget(MinecraftClient mc, PlayerEntity player) {
        return mc.world.getEntitiesByClass(PlayerEntity.class, player.getBoundingBox().expand(Config.crystalRange),
                        candidate -> candidate != player && candidate.isAlive() && !candidate.isSpectator()
                                && !candidate.isCreative() && candidate.canTakeDamage()
                                && !FriendsManager.isFriend(candidate)
                                && player.squaredDistanceTo(candidate) <= Config.crystalRange * Config.crystalRange)
                .stream()
                .min(Comparator.comparingDouble(candidate -> Config.crystalTargetPriority.equals("lowest_health")
                        ? candidate.getHealth() : player.squaredDistanceTo(candidate)))
                .orElse(null);
    }

    private static void placeBestCrystal(MinecraftClient mc, ClientPlayerEntity player, PlayerEntity target,
                                         double rangeSquared, List<PlayerEntity> friends) {
        var inventory = player.getInventory();
        int sourceSlot = -1;
        for (int slot = 0; slot < 9; slot++)
            if (inventory.getStack(slot).isOf(Items.END_CRYSTAL)) {
                sourceSlot = slot;
                break;
            }
        if (sourceSlot < 0) {
            for (int slot = 9; slot < 36; slot++)
                if (inventory.getStack(slot).isOf(Items.END_CRYSTAL)) {
                    sourceSlot = slot;
                    break;
                }
        }
        if (sourceSlot < 0) return;

        BlockPos center = player.getBlockPos();
        int radius = (int) Math.ceil(Config.crystalRange);
        int minY = center.getY() - radius;
        int maxY = center.getY() + radius;
        BlockPos bestBase = null;
        float bestTargetDamage = Config.crystalMinDamage;
        float bestSelfDamage = Float.MAX_VALUE;

        for (int x = center.getX() - radius; x <= center.getX() + radius; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = center.getZ() - radius; z <= center.getZ() + radius; z++) {
                    BlockPos base = new BlockPos(x, y, z);
                    Vec3d explosionPos = new Vec3d(x + 0.5, y + 1.0, z + 0.5);
                    if (!validCrystalBase(mc, base) || !CrystalOptimizer.allowsPlacement(mc, base)
                            || player.squaredDistanceTo(explosionPos) > rangeSquared) continue;
                    if (!noFriendInBlastRange(friends, explosionPos)) continue;
                    float targetDamage = estimateDamage(explosionPos, target);
                    if (targetDamage < Config.crystalMinDamage) continue;
                    float selfDamage = estimateDamage(explosionPos, player);
                    if (selfDamage > Config.crystalMaxSelfDamage || selfDamage >= player.getHealth()) continue;
                    if (targetDamage > bestTargetDamage
                            || (targetDamage == bestTargetDamage && selfDamage < bestSelfDamage)) {
                        bestBase = base;
                        bestTargetDamage = targetDamage;
                        bestSelfDamage = selfDamage;
                    }
                }
            }
        }
        if (bestBase == null) {
            cooldown = Config.crystalDelay;
            return;
        }

        int selectedSlot = inventory.getSelectedSlot();
        boolean swapped = sourceSlot >= 9;
        if (swapped) {
            mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, sourceSlot,
                    selectedSlot, SlotActionType.SWAP, player);
            pendingPlacement = new PendingPlacement(bestBase, sourceSlot, selectedSlot,
                    player.playerScreenHandler.getRevision(), 0);
            cooldown = CrystalOptimizer.effectiveCooldown(Config.crystalDelay);
            return;
        } else {
            inventory.setSelectedSlot(sourceSlot);
            sendSelectedSlot(mc, sourceSlot);
        }

        BlockHitResult hit = new BlockHitResult(bestBase.toCenterPos().add(0, 0.5, 0),
                Direction.UP, bestBase, false);
        mc.interactionManager.interactBlock(player, Hand.MAIN_HAND, hit);
        player.swingHand(Hand.MAIN_HAND);
        CrystalOptimizer.markPlacement(mc, bestBase);

        if (!swapped) {
            inventory.setSelectedSlot(selectedSlot);
            sendSelectedSlot(mc, selectedSlot);
        }
        cooldown = CrystalOptimizer.effectiveCooldown(Config.crystalDelay);
    }

    private static boolean advancePendingPlacement(MinecraftClient mc, ClientPlayerEntity player) {
        if (mc.interactionManager == null
                || player.currentScreenHandler != player.playerScreenHandler
                || pendingPlacement.ticks >= 40) {
            restorePendingPlacement(mc, player);
            pendingPlacement = null;
            return false;
        }
        if (mc.currentScreen != null) return false;
        PendingPlacement pending = pendingPlacement;
        if (player.getInventory().getStack(pending.selectedSlot).isOf(Items.END_CRYSTAL)
                && player.playerScreenHandler.getRevision() != pending.revision) {
            BlockHitResult hit = new BlockHitResult(pending.base.toCenterPos().add(0, 0.5, 0),
                    Direction.UP, pending.base, false);
            mc.interactionManager.interactBlock(player, Hand.MAIN_HAND, hit);
            player.swingHand(Hand.MAIN_HAND);
            mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, pending.sourceSlot,
                    pending.selectedSlot, SlotActionType.SWAP, player);
            CrystalOptimizer.markPlacement(mc, pending.base);
            pendingPlacement = null;
            return false;
        }
        pendingPlacement = pending.withTicks(pending.ticks + 1);
        return false;
    }

    private static void restorePendingPlacement(MinecraftClient mc, ClientPlayerEntity player) {
        if (pendingPlacement == null || mc.interactionManager == null) return;
        mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, pendingPlacement.sourceSlot,
                pendingPlacement.selectedSlot, SlotActionType.SWAP, player);
    }

    private static void sendSelectedSlot(MinecraftClient mc, int slot) {
        if (mc.getNetworkHandler() != null)
            mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(slot));
    }

    static boolean validCrystalPlacementState(boolean validBase, boolean aboveClear, boolean collisionFree) {
        return validBase && aboveClear && collisionFree;
    }

    static boolean shouldAttackCrystal(boolean alive, boolean inRange, boolean safe, boolean alreadyAttacked) {
        return alive && inRange && safe && !alreadyAttacked;
    }

    private static boolean validCrystalBase(MinecraftClient mc, BlockPos base) {
        var state = mc.world.getBlockState(base);
        boolean validBase = state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK);
        boolean aboveClear = mc.world.isAir(base.up());
        Box placementSpace = new Box(base.getX(), base.getY() + 1, base.getZ(),
                base.getX() + 1, base.getY() + 3, base.getZ() + 1);
        boolean collisionFree = mc.world.getOtherEntities(null, placementSpace).isEmpty();
        return validCrystalPlacementState(validBase, aboveClear, collisionFree);
    }

    private static boolean safeDamage(Vec3d position, PlayerEntity player, PlayerEntity target) {
        float targetDamage = estimateDamage(position, target);
        float selfDamage = estimateDamage(position, player);
        return targetDamage >= Config.crystalMinDamage
                && selfDamage <= Config.crystalMaxSelfDamage
                && selfDamage < player.getHealth();
    }

    private static boolean noFriendInBlastRange(List<PlayerEntity> friends, Vec3d position) {
        double radiusSquared = DAMAGE_RADIUS * DAMAGE_RADIUS;
        return friends.stream().noneMatch(friend ->
                friend.getEntityPos().squaredDistanceTo(position) <= radiusSquared);
    }

    private static float estimateDamage(Vec3d position, PlayerEntity entity) {
        double distance = Math.sqrt(entity.squaredDistanceTo(position));
        if (distance > DAMAGE_RADIUS) return 0;
        float exposure = ExplosionImpl.calculateReceivedDamage(position, entity);
        double impact = (1.0 - distance / DAMAGE_RADIUS) * exposure;
        float damage = (float) (((impact * impact + impact) / 2.0) * 7.0 * DAMAGE_RADIUS + 1.0);

        float armor = entity.getArmor();
        float toughness = (float) entity.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
        float armorReduction = MathHelper.clamp(armor - damage / (2.0f + toughness / 4.0f),
                armor * 0.2f, 20.0f);
        damage *= 1.0f - armorReduction / 25.0f;

        int protectionLevel = 0;
        for (var slot : ARMOR_SLOTS) {
            ItemStack stack = entity.getEquippedStack(slot);
            protectionLevel += EnchantmentHelper.getLevel(protection, stack)
                    + 2 * EnchantmentHelper.getLevel(blastProtection, stack);
        }
        damage = DamageUtil.getInflictedDamage(damage, Math.min(20, protectionLevel));
        var resistanceEffect = entity.getStatusEffect(StatusEffects.RESISTANCE);
        if (resistanceEffect != null) {
            int resistance = 25 - 5 * (resistanceEffect.getAmplifier() + 1);
            damage *= Math.max(0, resistance) / 25.0f;
        }
        return damage;
    }

    private static boolean resolveEnchantments(MinecraftClient mc) {
        if (enchantmentsResolved) return protection != null && blastProtection != null;
        enchantmentsResolved = true;
        var registry = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
        protection = registry.getEntry(Enchantments.PROTECTION.getValue()).orElse(null);
        blastProtection = registry.getEntry(Enchantments.BLAST_PROTECTION.getValue()).orElse(null);
        if (protection == null || blastProtection == null) {
            if (!warnedMissingEnchantments) {
                Creeper.LOGGER.warn("AutoCrystal is disabled: protection enchantments are missing from the world registry.");
                warnedMissingEnchantments = true;
            }
            return false;
        }
        return true;
    }
}
