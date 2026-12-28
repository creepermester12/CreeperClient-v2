package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

final class PvpModules {
    private static RegistryEntry<Enchantment> breach;
    private static RegistryEntry<Enchantment> lunge;
    private static boolean enchantmentsResolved;
    private static boolean warnedMissingEnchantments;
    private static final Set<String> warnedMissingItems = new HashSet<>();
    private static UUID slamTarget;
    private static final Set<UUID> knownPearls = new HashSet<>();
    private static boolean useKeyWasPressed;
    private static boolean pearlPending;
    private static int pearlDelayRemaining;
    private static int pearlWaitRemaining;

    private PvpModules() {}

    static void reset() {
        breach = null;
        lunge = null;
        enchantmentsResolved = false;
        warnedMissingEnchantments = false;
        warnedMissingItems.clear();
        slamTarget = null;
        knownPearls.clear();
        useKeyWasPressed = false;
        pearlPending = false;
        pearlDelayRemaining = 0;
        pearlWaitRemaining = 0;
    }

    static void tick(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.world == null) {
            resetTransientState();
            return;
        }

        if (!Module.STUNSLAM.enabled || player.isOnGround()) slamTarget = null;

        boolean usePressed = mc.options.useKey.isPressed();
        boolean justPressed = usePressed && !useKeyWasPressed;
        useKeyWasPressed = usePressed;

        if (!Module.PEARLCATCH.enabled || mc.currentScreen != null || mc.interactionManager == null) {
            pearlPending = false;
            pearlDelayRemaining = 0;
            refreshKnownPearls(mc, player);
            return;
        }

        if (justPressed && player.getMainHandStack().isOf(Items.ENDER_PEARL)) {
            refreshKnownPearls(mc, player);
            pearlPending = true;
            pearlDelayRemaining = Config.pearlCatchDelay;
            pearlWaitRemaining = 20;
        }
        if (!pearlPending) {
            refreshKnownPearls(mc, player);
            return;
        }
        if (pearlDelayRemaining > 0) {
            pearlDelayRemaining--;
            return;
        }

        EnderPearlEntity pearl = findNewPearl(mc, player);
        if (pearl == null) {
            if (--pearlWaitRemaining <= 0) {
                NotificationManager.add("Pearl Catch: no owned pearl appeared", Module.PEARLCATCH.color);
                pearlPending = false;
            }
            return;
        }
        int chargeSlot = findHotbarItem(player, Items.WIND_CHARGE);
        if (chargeSlot < 0) {
            NotificationManager.add("Pearl Catch: wind charge not in hotbar", Module.PEARLCATCH.color);
            pearlPending = false;
            refreshKnownPearls(mc, player);
            return;
        }

        useWindChargeAtPearl(mc, player, pearl, chargeSlot);
        pearlPending = false;
        refreshKnownPearls(mc, player);
    }

    static boolean onPreAttack(MinecraftClient mc, ClientPlayerEntity player, int clickCount) {
        if (mc.world == null || mc.interactionManager == null || mc.currentScreen != null || player.isUsingItem())
            return false;

        if (Module.STUNSLAM.enabled) {
            Boolean handled = handleStunSlam(mc, player);
            if (handled != null) return handled;
        }
        if (Module.BREACHSWAP.enabled) {
            Boolean handled = handleBreachSwap(mc, player);
            if (handled != null) return handled;
        }
        if (Module.LUNGESWAP.enabled) {
            Boolean handled = handleLungeSwap(mc, player);
            if (handled != null) return handled;
        }
        return false;
    }

    private static Boolean handleStunSlam(MinecraftClient mc, ClientPlayerEntity player) {
        PlayerEntity target = crosshairTarget(mc, player, Config.stunSlamRange);
        if (target == null) return null;
        if (FriendsManager.isFriend(target)) return true;
        if (player.isOnGround() || player.getVelocity().y >= 0.0 || player.fallDistance > 8.0f)
            return null;

        boolean followingShieldHit = target.getUuid().equals(slamTarget);
        if (Config.stunSlamDisableShield && target.isBlocking() && !followingShieldHit) {
            int axeSlot = findHotbarAxe(player);
            if (axeSlot < 0) {
                warnMissingItem("stun-axe", "Stun Slam: a hotbar axe is required", Module.STUNSLAM);
                return null;
            }
            if (strikeWithSlot(mc, player, target, axeSlot)) slamTarget = target.getUuid();
            return true;
        }
        if (player.fallDistance < Config.stunSlamMinFall) return true;

        int maceSlot = findHotbarItem(player, Items.MACE);
        if (maceSlot < 0) {
            warnMissingItem("stun-mace", "Stun Slam: a hotbar mace is required", Module.STUNSLAM);
            return null;
        }
        if (!player.isGliding() && !player.isTouchingWater()
                && strikeWithSlot(mc, player, target, maceSlot)) slamTarget = null;
        return true;
    }

    private static Boolean handleBreachSwap(MinecraftClient mc, ClientPlayerEntity player) {
        PlayerEntity target = crosshairTarget(mc, player, Config.breachSwapRange);
        if (target == null) return null;
        if (FriendsManager.isFriend(target)) return true;
        String heldPath = Registries.ITEM.getId(player.getMainHandStack().getItem()).getPath();
        if (!heldPath.endsWith("_sword") && !heldPath.endsWith("_axe")) return null;
        if (!resolveEnchantments(mc)) return null;

        int slot = findEnchantedItem(player, Items.MACE, breach);
        if (slot < 0) {
            warnMissingItem("breach-mace", "Breach Swap: no Breach-enchanted mace in hotbar", Module.BREACHSWAP);
            return null;
        }
        strikeWithSlot(mc, player, target, slot);
        return true;
    }

    private static Boolean handleLungeSwap(MinecraftClient mc, ClientPlayerEntity player) {
        PlayerEntity target = crosshairTarget(mc, player, Config.lungeSwapRange);
        if (target == null) return null;
        if (FriendsManager.isFriend(target)) return true;
        String heldPath = Registries.ITEM.getId(player.getMainHandStack().getItem()).getPath();
        if (!heldPath.endsWith("_sword") && !heldPath.endsWith("_axe")) return null;
        if (!resolveEnchantments(mc)) return null;

        int slot = findLungeSpear(player);
        if (slot < 0) {
            warnMissingItem("lunge-spear", "Lunge Swap: no Lunge-enchanted spear in hotbar", Module.LUNGESWAP);
            return null;
        }
        strikeWithSlot(mc, player, target, slot);
        return true;
    }

    private static PlayerEntity crosshairTarget(MinecraftClient mc, ClientPlayerEntity player, float range) {
        if (!(mc.crosshairTarget instanceof net.minecraft.util.hit.EntityHitResult hit)
                || !(hit.getEntity() instanceof PlayerEntity target) || !target.isAlive()
                || target.isSpectator() || target.isCreative()) return null;
        return player.squaredDistanceTo(target) <= range * range ? target : null;
    }

    private static boolean strikeWithSlot(MinecraftClient mc, ClientPlayerEntity player,
                                           PlayerEntity target, int selectedSlot) {
        int originalSlot = player.getInventory().getSelectedSlot();
        if (selectedSlot != originalSlot) {
            player.getInventory().setSelectedSlot(selectedSlot);
            sendSelectedSlot(mc, selectedSlot);
        }
        boolean ready = player.getAttackCooldownProgress(0.0f) >= 1.0f;
        if (ready) {
            mc.interactionManager.attackEntity(player, target);
            player.swingHand(Hand.MAIN_HAND);
        }
        if (selectedSlot != originalSlot) {
            player.getInventory().setSelectedSlot(originalSlot);
            sendSelectedSlot(mc, originalSlot);
        }
        return ready;
    }

    private static int findHotbarAxe(ClientPlayerEntity player) {
        for (int slot = 0; slot < 9; slot++) {
            String path = Registries.ITEM.getId(player.getInventory().getStack(slot).getItem()).getPath();
            if (path.endsWith("_axe")) return slot;
        }
        return -1;
    }

    private static void warnMissingItem(String key, String message, Module module) {
        if (warnedMissingItems.add(key)) NotificationManager.add(message, module.color);
    }

    private static int findHotbarItem(ClientPlayerEntity player, net.minecraft.item.Item item) {
        for (int slot = 0; slot < 9; slot++)
            if (player.getInventory().getStack(slot).isOf(item)) return slot;
        return -1;
    }

    private static int findEnchantedItem(ClientPlayerEntity player, net.minecraft.item.Item item,
                                         RegistryEntry<Enchantment> enchantment) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            if (stack.isOf(item) && EnchantmentHelper.getLevel(enchantment, stack) > 0) return slot;
        }
        return -1;
    }

    private static int findLungeSpear(ClientPlayerEntity player) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            if (Registries.ITEM.getId(stack.getItem()).getPath().endsWith("_spear")
                    && EnchantmentHelper.getLevel(lunge, stack) > 0) return slot;
        }
        return -1;
    }

    private static boolean resolveEnchantments(MinecraftClient mc) {
        if (!enchantmentsResolved) {
            enchantmentsResolved = true;
            var registry = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
            breach = registry.getEntry(Identifier.ofVanilla("breach")).orElse(null);
            lunge = registry.getEntry(Identifier.ofVanilla("lunge")).orElse(null);
        }
        if (breach != null && lunge != null) return true;
        if (!warnedMissingEnchantments) {
            Creeper.LOGGER.warn("PvP weapon swaps are unavailable: Breach or Lunge is missing from the world registry.");
            warnedMissingEnchantments = true;
        }
        return false;
    }

    private static EnderPearlEntity findNewPearl(MinecraftClient mc, ClientPlayerEntity player) {
        return mc.world.getEntitiesByClass(EnderPearlEntity.class, player.getBoundingBox().expand(64.0),
                        pearl -> pearl.getOwner() == player && !knownPearls.contains(pearl.getUuid()))
                .stream()
                .min((left, right) -> Double.compare(player.squaredDistanceTo(left), player.squaredDistanceTo(right)))
                .orElse(null);
    }

    private static void refreshKnownPearls(MinecraftClient mc, ClientPlayerEntity player) {
        if (mc.world == null) {
            knownPearls.clear();
            return;
        }
        knownPearls.clear();
        for (EnderPearlEntity pearl : mc.world.getEntitiesByClass(EnderPearlEntity.class,
                player.getBoundingBox().expand(64.0), entity -> entity.getOwner() == player))
            knownPearls.add(pearl.getUuid());
    }

    private static void useWindChargeAtPearl(MinecraftClient mc, ClientPlayerEntity player,
                                              EnderPearlEntity pearl, int chargeSlot) {
        Vec3d aim = pearl.getEntityPos().add(pearl.getVelocity().multiply(1.5));
        double yawRadians = Math.toRadians(player.getYaw());
        double forwardX = -Math.sin(yawRadians);
        double forwardZ = Math.cos(yawRadians);
        if (Config.pearlCatchMode.equals("up")) {
            aim = aim.add(0.0, -0.15, 0.0);
        } else {
            aim = aim.add(-forwardX * 0.15, -0.15, -forwardZ * 0.15);
        }

        double dx = aim.x - player.getX();
        double dz = aim.z - player.getZ();
        double dy = aim.y - player.getEyeY();
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = MathHelper.clamp((float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))),
                -89.0f, 89.0f);
        float originalYaw = player.getYaw();
        float originalPitch = player.getPitch();
        int originalSlot = player.getInventory().getSelectedSlot();

        player.setYaw(yaw);
        player.setPitch(pitch);
        player.getInventory().setSelectedSlot(chargeSlot);
        sendSelectedSlot(mc, chargeSlot);
        mc.interactionManager.interactItem(player, Hand.MAIN_HAND);
        player.swingHand(Hand.MAIN_HAND);
        player.getInventory().setSelectedSlot(originalSlot);
        sendSelectedSlot(mc, originalSlot);
        player.setYaw(originalYaw);
        player.setPitch(originalPitch);
    }

    private static void sendSelectedSlot(MinecraftClient mc, int slot) {
        if (mc.getNetworkHandler() != null)
            mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(slot));
    }

    private static void resetTransientState() {
        slamTarget = null;
        knownPearls.clear();
        pearlPending = false;
        pearlDelayRemaining = 0;
        pearlWaitRemaining = 0;
        useKeyWasPressed = false;
    }
}
