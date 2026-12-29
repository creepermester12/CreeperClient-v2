package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PiercingWeaponComponent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class PvpModules {
    private static final float STUN_SLAM_RANGE = 4.5f;
    private static RegistryEntry<Enchantment> breach;
    private static RegistryEntry<Enchantment> lunge;
    private static boolean warnedMissingEnchantments;
    private static final Set<String> warnedMissingItems = new HashSet<>();
    private static final StunSlamFlow stunFlow = new StunSlamFlow();
    private static LivingEntity stunTarget;
    private static UUID stunTargetUuid;
    private static World stunWorld;
    private static ClientPlayerEntity stunPlayer;
    private static int stunOriginalSlot = -1;
    private static int stunMaceSlot = -1;
    private static final BreachSwapFlow breachFlow = new BreachSwapFlow();
    private static final Set<UUID> knownPearls = new HashSet<>();
    private static boolean useKeyWasPressed;
    private static boolean pearlPending;
    private static int pearlDelayRemaining;
    private static int pearlWaitRemaining;

    private PvpModules() {}

    static void reset() {
        breach = null;
        lunge = null;
        warnedMissingEnchantments = false;
        warnedMissingItems.clear();
        stunFlow.reset();
        stunTarget = null;
        stunTargetUuid = null;
        stunWorld = null;
        stunPlayer = null;
        stunOriginalSlot = stunMaceSlot = -1;
        knownPearls.clear();
        useKeyWasPressed = false;
        pearlPending = false;
        pearlDelayRemaining = 0;
        pearlWaitRemaining = 0;
        clearPendingLunge();
    }

    private static void clearPendingLunge() {
        pendingLungePlayer = null;
        pendingLungeOriginalSlot = pendingLungeSpearSlot = -1;
        pendingLungeTicks = 0;
    }

    static void tick(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.world == null) {
            resetTransientState();
            return;
        }

        advanceStunSlam(mc, player);
        advancePendingLunge(mc, player);
        BreachDebug.tick(mc);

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

    static ActionResult onAttackEntity(PlayerEntity player, World world, Hand hand, Entity entity,
                                       EntityHitResult hitResult) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!(player instanceof ClientPlayerEntity localPlayer) || mc.player != localPlayer
                || world != mc.world || !world.isClient() || hand != Hand.MAIN_HAND
                || !(entity instanceof LivingEntity target) || !Module.STUNSLAM.enabled
                || stunFlow.active() || breachFlow.running()
                || !localPlayer.getMainHandStack().isIn(ItemTags.AXES)) return ActionResult.PASS;
        if (!eligibleStunAttack(mc, localPlayer, target)) {
            Creeper.LOGGER.info("Stun Slam: axe hit ignored (onGround={}, velocityY={}, fallDistance={}, "
                            + "minFall={}, distance={}, friend/creative/other checks may also apply)",
                    localPlayer.isOnGround(), localPlayer.getVelocity().y, localPlayer.fallDistance,
                    Config.stunSlamMinFall, localPlayer.distanceTo(target));
            return ActionResult.PASS;
        }

        int maceSlot = findHotbarItem(localPlayer, Items.MACE);
        if (maceSlot < 0) {
            warnMissingItem("stun-mace", "Stun Slam: a hotbar mace is required", Module.STUNSLAM);
            return ActionResult.PASS;
        }
        if (!stunFlow.start()) return ActionResult.PASS;

        stunTarget = target;
        stunTargetUuid = target.getUuid();
        stunWorld = world;
        stunPlayer = localPlayer;
        stunOriginalSlot = localPlayer.getInventory().getSelectedSlot();
        stunMaceSlot = maceSlot;
        Creeper.LOGGER.info("Stun Slam: axe attack detected for {} in slot {}",
                target.getName().getString(), stunOriginalSlot);
        return ActionResult.PASS;
    }

    public static void onVanillaAttackIssued(PlayerEntity player, Entity target) {
        if (stunFlow.phase() != AttackSequence.Phase.WAITING_FOR_ATTACK_CONFIRMATION) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!(player instanceof ClientPlayerEntity localPlayer) || localPlayer != stunPlayer
                || !(target instanceof LivingEntity livingTarget) || stunTargetUuid == null
                || !stunTargetUuid.equals(livingTarget.getUuid())) {
            if (stunPlayer != null)
                cancelStunSlam(mc, stunPlayer, false, "post-attack hook target/player mismatch");
            return;
        }

        if (!stunFlow.confirmAxeAttack()) {
            cancelStunSlam(mc, localPlayer, false, "could not confirm vanilla axe attack");
            return;
        }
        Creeper.LOGGER.info("Stun Slam: original axe attack confirmed for {}",
                livingTarget.getName().getString());

        if (!Module.STUNSLAM.enabled || mc.world != stunWorld || !localPlayer.isAlive()
                || !isStunFalling(localPlayer) || !validStunTarget(mc, localPlayer)
                || localPlayer.getInventory().getSelectedSlot() != stunOriginalSlot
                || !localPlayer.getMainHandStack().isIn(ItemTags.AXES)) {
            cancelStunSlam(mc, localPlayer, true, "target, player, fall, or axe state changed after attack");
            return;
        }

        int maceSlot = findHotbarItem(localPlayer, Items.MACE);
        if (maceSlot < 0) {
            warnMissingItem("stun-mace", "Stun Slam: a hotbar mace is required", Module.STUNSLAM);
            cancelStunSlam(mc, localPlayer, true, "mace no longer found in hotbar");
            return;
        }
        stunMaceSlot = maceSlot;
        Creeper.LOGGER.info("Stun Slam: mace found in hotbar slot {}", maceSlot);

        if (!selectSlot(mc, localPlayer, maceSlot)) {
            cancelStunSlam(mc, localPlayer, true, "mace slot selection packet failed");
            return;
        }
        boolean selectedMace = localPlayer.getInventory().getSelectedSlot() == maceSlot
                && localPlayer.getMainHandStack().isOf(Items.MACE);
        if (!stunFlow.confirmMaceSelected(localPlayer.getInventory().getSelectedSlot(), maceSlot, selectedMace)) {
            cancelStunSlam(mc, localPlayer, true, "selected slot did not contain the mace");
            return;
        }
        Creeper.LOGGER.info("Stun Slam: mace selected in hotbar slot {}", maceSlot);
        // Attack now, in the same tick as the axe hit: waiting a tick let landing cancel the follow-up.
        if (stunFlow.advance(true, true, true, StunSlamFlow.ticksForMilliseconds(Config.stunSlamSwapBackAfterMs))
                == StunSlamFlow.Action.ATTACK_MACE) attackWithStunMace(mc, localPlayer);
    }

    /**
     * Intercepts the real interaction-manager attack. Returns true only when this
     * click was consumed by Breach Swap (or intentionally blocked for a friend).
     *
     * The nested attack issued by BreachSwapFlow is allowed through while the
     * flow's re-entrancy guard is active.
     */
    public static boolean onBreachSwapAttack(PlayerEntity player, Entity entity) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!(player instanceof ClientPlayerEntity localPlayer)
                || mc.player != localPlayer || mc.world == null || mc.interactionManager == null
                || mc.getNetworkHandler() == null) {
            return false;
        }

        // The inner attackEntity() call made by the flow must reach vanilla.
        if (breachFlow.running() || BreachDebug.attacking) return false;
        if (BreachDebug.delayed.active()) return true;
        if (!Module.BREACHSWAP.enabled || stunFlow.active()
                || mc.currentScreen != null || localPlayer.isUsingItem()
                || !localPlayer.isAlive() || localPlayer.isSpectator()) {
            return false;
        }
        if (!(entity instanceof LivingEntity target) || !validBreachTarget(localPlayer, target)) {
            Creeper.LOGGER.info("[BreachSwap] skipped: target is not a living entity, or is excluded or out of range");
            return false;
        }
        if (Module.STUNSLAM.enabled && !localPlayer.isOnGround()
                && localPlayer.getMainHandStack().isIn(ItemTags.AXES)
                && findHotbarItem(localPlayer, Items.MACE) >= 0) {
            Creeper.LOGGER.info("[BreachSwap] skipped: airborne axe hit is reserved for Stun Slam");
            return false;
        }
        if (localPlayer.getMainHandStack().isOf(Items.MACE)) {
            // Nothing to swap: vanilla carries on and performs this mace attack itself.
            Creeper.LOGGER.info("[BreachSwap] mace already held, vanilla attack continues");
            return false;
        }
        if (!isMainWeapon(localPlayer.getMainHandStack())) {
            Creeper.LOGGER.info("[BreachSwap] skipped: not holding a sword or axe");
            return false;
        }

        if (target instanceof PlayerEntity other && FriendsManager.isFriend(other)) {
            Creeper.LOGGER.info("[BreachSwap] blocked attack on friend {}", other.getName().getString());
            return true;
        }
        if (!resolveEnchantments(mc) || breach == null) {
            Creeper.LOGGER.warn("[BreachSwap] cancelled: enchantment lookup failed");
            return false;
        }

        int originalSlot = localPlayer.getInventory().getSelectedSlot();
        int maceSlot = findEnchantedItem(localPlayer, Items.MACE, breach);
        if (maceSlot < 0) {
            Creeper.LOGGER.info("[BreachSwap] cancelled: no Breach mace in hotbar");
            warnMissingItem("breach-mace", "Breach Swap: no Breach-enchanted mace in hotbar",
                    Module.BREACHSWAP);
            return false;
        }

        Creeper.LOGGER.info("[BreachSwap] attack hook reached: target={}, originalSlot={}, maceSlot={}",
                target.getName().getString(), originalSlot, maceSlot);

        BreachSwapFlow.Actions actions = new BreachSwapFlow.Actions() {
            @Override
            public boolean select(int slot) {
                boolean selected = selectSlot(mc, localPlayer, slot)
                        && localPlayer.getInventory().getSelectedSlot() == slot;
                Creeper.LOGGER.info("[BreachSwap] select slot {} success={}", slot, selected);
                BreachDebug.add(mc, (slot == maceSlot ? "Breach mace selected: slot "
                        : "Original slot restored: slot ") + (slot + 1) + (selected ? "" : " FAILED"));
                return selected;
            }

            @Override
            public boolean holdingBreachMace() {
                ItemStack held = localPlayer.getMainHandStack();
                boolean verified = localPlayer.getInventory().getSelectedSlot() == maceSlot
                        && held.isOf(Items.MACE) && EnchantmentHelper.getLevel(breach, held) > 0;
                Creeper.LOGGER.info("[BreachSwap] mace verification={}", verified);
                return verified;
            }

            @Override
            public boolean canStillAttack() {
                return Module.BREACHSWAP.enabled && mc.world != null
                        && mc.player == localPlayer && localPlayer.isAlive()
                        && validBreachTarget(localPlayer, target);
            }

            @Override
            public void attack() {
                Creeper.LOGGER.info("[BreachSwap] issuing one mace attack on {}",
                        target.getName().getString());
                // attackEntity() performs the normal swing itself; do not animate twice.
                BreachDebug.attacking = true;
                try {
                    mc.interactionManager.attackEntity(localPlayer, target);
                } finally {
                    BreachDebug.attacking = false;
                }
                BreachDebug.add(mc, "Attack sent with slot "
                        + (localPlayer.getInventory().getSelectedSlot() + 1));
            }
        };

        boolean slowed = BreachDebug.delayApplies(mc);
        BreachDebug.begin(mc, originalSlot, slowed);
        if (slowed) return BreachDebug.delayed.start(actions, originalSlot, maceSlot, BreachDebug.delayTicks);
        BreachSwapFlow.Result result = breachFlow.run(actions, originalSlot, maceSlot, stunFlow.active());

        Creeper.LOGGER.info("[BreachSwap] result={}, restoredSlot={}", result,
                localPlayer.getInventory().getSelectedSlot());
        // The swap happens within one tick, so show that it ran.
        if (result == BreachSwapFlow.Result.ATTACKED)
            NotificationManager.add("Breach Swap: mace hit sent", Module.BREACHSWAP.color);
        return result == BreachSwapFlow.Result.ATTACKED;
    }

    static boolean onPreAttack(MinecraftClient mc, ClientPlayerEntity player, int clickCount) {
        if (mc.world == null || mc.interactionManager == null) return false;

        if (stunFlow.active()) {
            if (!Module.STUNSLAM.enabled || mc.currentScreen != null || player.isUsingItem()
                    || mc.getNetworkHandler() == null) {
                cancelStunSlam(mc, player, mc.getNetworkHandler() != null,
                        !Module.STUNSLAM.enabled ? "module disabled" : "screen, item use, or connection changed");
                return false;
            }
            return true;
        }
        if (clickCount > 0) Creeper.LOGGER.debug("[BreachSwap] click received: enabled={}, usingItem={}, screenOpen={}",
                Module.BREACHSWAP.enabled, player.isUsingItem(), mc.currentScreen != null);
        if (mc.getNetworkHandler() == null || mc.currentScreen != null || player.isUsingItem()) return false;
        if (clickCount == 0) return false;

        if (Module.STUNSLAM.enabled && mc.crosshairTarget instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity target
                && eligibleStunAttack(mc, player, target)) {
            int maceSlot = findHotbarItem(player, Items.MACE);
            if (maceSlot >= 0) return false;
            warnMissingItem("stun-mace", "Stun Slam: a hotbar mace is required", Module.STUNSLAM);
        }
        if (Module.STUNSLAM.enabled && !player.isOnGround()
                && mc.crosshairTarget instanceof EntityHitResult
                && player.getMainHandStack().isIn(ItemTags.AXES)) {
            Creeper.LOGGER.info("[BreachSwap] skipped: airborne axe hit is reserved for Stun Slam");
            return false;
        }
        // Breach Swap runs in the attackEntity hook. Let vanilla reach it before Lunge Swap can take the click.
        if (Module.BREACHSWAP.enabled && mc.crosshairTarget instanceof EntityHitResult swapHit
                && breachApplies(mc, player, swapHit.getEntity())) return false;
        if (Module.LUNGESWAP.enabled) {
            Boolean handled = handleLungeSwap(mc, player);
            if (handled != null) return handled;
        }
        return false;
    }

    /** Used by Mace Triggerbot to decide whether an automatic axe hit can start Stun Slam. */
    static boolean canAutoTriggerStunSlam(MinecraftClient mc, PlayerEntity player, PlayerEntity target) {
        return player instanceof ClientPlayerEntity localPlayer
                && mc.player == localPlayer
                && Module.STUNSLAM.enabled
                && !stunFlow.active()
                && !breachFlow.running()
                && eligibleStunAttack(mc, localPlayer, target);
    }

    private static boolean eligibleStunAttack(MinecraftClient mc, ClientPlayerEntity player,
                                              LivingEntity target) {
        if (mc.world == null || mc.currentScreen != null || mc.interactionManager == null
                || mc.getNetworkHandler() == null || !player.isAlive() || player.isUsingItem()
                || target == null || target == player || target.isRemoved() || !target.isAlive()
                || player.isSpectator() || !isStunFalling(player)
                || !player.getMainHandStack().isIn(ItemTags.AXES)
                || target.getBoundingBox().squaredMagnitude(player.getEyePos()) > STUN_SLAM_RANGE * STUN_SLAM_RANGE
                || (target instanceof PlayerEntity targetPlayer
                    && (targetPlayer.isSpectator() || targetPlayer.isCreative()
                        || FriendsManager.isFriend(targetPlayer)))) return false;
        return true;
    }

    private static boolean breachApplies(MinecraftClient mc, ClientPlayerEntity player, Entity entity) {
        return entity instanceof LivingEntity target && validBreachTarget(player, target)
                && isMainWeapon(player.getMainHandStack()) && resolveEnchantments(mc) && breach != null
                && findEnchantedItem(player, Items.MACE, breach) >= 0;
    }

    private static final BreachSwapFlow lungeFlow = new BreachSwapFlow();
    private static ClientPlayerEntity pendingLungePlayer;
    private static int pendingLungeOriginalSlot = -1;
    private static int pendingLungeSpearSlot = -1;
    private static int pendingLungeTicks;

    /** Swap to the Lunge spear, jab (works in empty air) and swap back in the same tick. */
    private static Boolean handleLungeSwap(MinecraftClient mc, ClientPlayerEntity player) {
        // Lunge Swap accepts any starting hotbar item (including Wind Charges).
        // Left-click is the trigger; do not use or consume the starting item.
        // Keep block targeting vanilla so mining/interacting is not hijacked.
        if (mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.BLOCK) return null;
        if (mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof PlayerEntity other
                && FriendsManager.isFriend(other)) return true;
        Creeper.LOGGER.info("[LungeSwap] click with sword/axe detected");
        if (!resolveEnchantments(mc) || lunge == null) {
            Creeper.LOGGER.warn("[LungeSwap] skipped: Lunge enchantment not in registry");
            return null;
        }
        int slot = findLungeSpear(player);
        if (slot < 0) {
            Creeper.LOGGER.info("[LungeSwap] skipped: no Lunge spear in hotbar");
            warnMissingItem("lunge-spear", "Lunge Swap: no Lunge-enchanted spear in hotbar", Module.LUNGESWAP);
            return null;
        }
        ItemStack spear = player.getInventory().getStack(slot);
        if (spear.get(DataComponentTypes.PIERCING_WEAPON) == null
                || player.getAttackCooldownProgress(0.0f) < 1.0f
                || player.getItemCooldownManager().isCoolingDown(spear)) {
            Creeper.LOGGER.info("[LungeSwap] skipped: attack or item cooldown not ready");
            return null;
        }
        if (!player.isCreative() && player.getHungerManager().getFoodLevel() < 7)
            Creeper.LOGGER.info("[LungeSwap] note: hunger is too low for Lunge to push you");
        int original = player.getInventory().getSelectedSlot();
        int delayTicks = (Config.lungeSwapDelayMs + 49) / 50;
        if (delayTicks > 0) {
            if (pendingLungePlayer != null) return true;
            pendingLungePlayer = player;
            pendingLungeOriginalSlot = original;
            pendingLungeSpearSlot = slot;
            pendingLungeTicks = delayTicks;
            Creeper.LOGGER.info("[LungeSwap] queued with {} tick delay", delayTicks);
            return true;
        }
        return performLungeSwap(mc, player, original, slot) ? true : null;
    }

    private static void advancePendingLunge(MinecraftClient mc, ClientPlayerEntity player) {
        if (pendingLungePlayer == null) return;
        if (!Module.LUNGESWAP.enabled || pendingLungePlayer != player || mc.currentScreen != null
                || mc.interactionManager == null || mc.getNetworkHandler() == null || stunFlow.active()) {
            clearPendingLunge();
            return;
        }
        if (pendingLungeTicks > 0) {
            pendingLungeTicks--;
            if (pendingLungeTicks > 0) return;
        }
        int original = pendingLungeOriginalSlot;
        int spearSlot = pendingLungeSpearSlot;
        clearPendingLunge();
        performLungeSwap(mc, player, original, spearSlot);
    }

    private static boolean performLungeSwap(MinecraftClient mc, ClientPlayerEntity player, int original, int slot) {
        if (player.getInventory().getSelectedSlot() != original || slot < 0 || slot > 8
                || slot == original || !resolveEnchantments(mc) || lunge == null) return false;
        ItemStack spear = player.getInventory().getStack(slot);
        PiercingWeaponComponent jab = spear.get(DataComponentTypes.PIERCING_WEAPON);
        if (jab == null || EnchantmentHelper.getLevel(lunge, spear) <= 0
                || player.getAttackCooldownProgress(0.0f) < 1.0f
                || player.getItemCooldownManager().isCoolingDown(spear)) return false;
        BreachSwapFlow.Result result = lungeFlow.run(new BreachSwapFlow.Actions() {
            public boolean select(int target) {
                boolean ok = selectSlot(mc, player, target);
                Creeper.LOGGER.info("[LungeSwap] selected slot {} ok={}", target, ok);
                return ok;
            }
            public boolean holdingBreachMace() {
                return EnchantmentHelper.getLevel(lunge, player.getMainHandStack()) > 0;
            }
            public boolean canStillAttack() { return Module.LUNGESWAP.enabled; }
            public void attack() {
                mc.interactionManager.attackWithPiercingWeapon(jab);
                player.swingHand(Hand.MAIN_HAND);
                Creeper.LOGGER.info("[LungeSwap] jab sent");
            }
        }, original, slot, stunFlow.active());
        Creeper.LOGGER.info("[LungeSwap] result={}, slot now {}", result, player.getInventory().getSelectedSlot());
        return result == BreachSwapFlow.Result.ATTACKED;
    }

    private static void attackWithStunMace(MinecraftClient mc, ClientPlayerEntity player) {
        Creeper.LOGGER.info("Stun Slam: follow-up mace attack attempted for {}", stunTarget.getName().getString());
        mc.interactionManager.attackEntity(player, stunTarget);
        player.swingHand(Hand.MAIN_HAND);
    }

    private static void advanceStunSlam(MinecraftClient mc, ClientPlayerEntity player) {
        if (!stunFlow.active()) return;
        if (mc.world != stunWorld || player != stunPlayer) {
            cancelStunSlam(mc, player, false, "player or world changed");
            return;
        }
        if (!Module.STUNSLAM.enabled || mc.currentScreen != null || mc.interactionManager == null
                || player.isUsingItem() || mc.getNetworkHandler() == null
                || !player.isAlive()) {
            cancelStunSlam(mc, player, true, "module, player, screen, or connection became invalid");
            return;
        }

        AttackSequence.Phase phase = stunFlow.phase();
        if (phase == AttackSequence.Phase.WAITING_FOR_ATTACK_CONFIRMATION) {
            cancelStunSlam(mc, player, false, "vanilla attack did not reach the post-attack hook");
            return;
        }
        if (phase == AttackSequence.Phase.WAITING_FOR_MACE_SELECTION) {
            cancelStunSlam(mc, player, true, "mace selection was not confirmed");
            return;
        }

        int expectedSlot = stunMaceSlot;
        if (stunMaceSlot < 0 || stunMaceSlot > 8
                || !player.getInventory().getStack(stunMaceSlot).isOf(Items.MACE)) {
            cancelStunSlam(mc, player, true, "selected mace was removed or replaced");
            return;
        }
        boolean expectedSlotSelected = expectedSlot >= 0 && expectedSlot <= 8
                && player.getInventory().getSelectedSlot() == expectedSlot;
        if (expectedSlot < 0 || expectedSlot > 8) {
            cancelStunSlam(mc, player, false, "saved hotbar slot is invalid");
            return;
        }
        ItemStack expectedStack = player.getInventory().getStack(expectedSlot);
        boolean expectedItem = expectedStack.isOf(Items.MACE);
        if (!expectedSlotSelected || !expectedItem) {
            cancelStunSlam(mc, player, expectedSlotSelected,
                    expectedSlotSelected ? "expected weapon was changed" : "manual hotbar change detected");
            return;
        }

        boolean targetValid = validStunTarget(mc, player);
        if (phase != AttackSequence.Phase.WAITING_FOR_SWAP_BACK && !targetValid) {
            cancelStunSlam(mc, player, true, "target is no longer valid");
            return;
        }
        boolean falling = isStunFalling(player);
        if (phase == AttackSequence.Phase.WAITING_FOR_FOLLOWUP && !falling) {
            cancelStunSlam(mc, player, true, "falling ended before the mace follow-up");
            return;
        }
        StunSlamFlow.Action action = stunFlow.advance(targetValid, player.isAlive(),
                falling,
                StunSlamFlow.ticksForMilliseconds(Math.max(100, Config.stunSlamSwapBackAfterMs)),
                StunSlamFlow.ticksForOptionalDelay(Config.stunSlamMaceHitDelayMs));
        if (action == StunSlamFlow.Action.ATTACK_MACE) {
            attackWithStunMace(mc, player);
            return;
        }
        if (action == StunSlamFlow.Action.TIMEOUT) {
            NotificationManager.add("Stun Slam: sequence timed out", Module.STUNSLAM.color);
            cancelStunSlam(mc, player, true, "sequence timed out");
            return;
        }
        if (action == StunSlamFlow.Action.RESTORE_SLOT) {
            cancelStunSlam(mc, player, true, "sequence completed");
            return;
        }
        if (action == StunSlamFlow.Action.CANCEL) {
            cancelStunSlam(mc, player, true, "sequence state became invalid");
        }
    }

    private static boolean isStunFalling(ClientPlayerEntity player) {
        return !player.isOnGround() && player.getVelocity().y < 0.0
                && player.fallDistance >= Config.stunSlamMinFall
                && !player.isGliding() && !player.isTouchingWater();
    }

    private static boolean validStunTarget(MinecraftClient mc, ClientPlayerEntity player) {
        if (mc.world != stunWorld || stunTarget == null || stunTargetUuid == null
                || !stunTargetUuid.equals(stunTarget.getUuid()) || stunTarget.isRemoved()
                || !stunTarget.isAlive() || player.squaredDistanceTo(stunTarget)
                > STUN_SLAM_RANGE * STUN_SLAM_RANGE
                && stunTarget.getBoundingBox().squaredMagnitude(player.getEyePos())
                > STUN_SLAM_RANGE * STUN_SLAM_RANGE) return false;
        return !(stunTarget instanceof PlayerEntity targetPlayer)
                || (!targetPlayer.isSpectator() && !targetPlayer.isCreative()
                    && !FriendsManager.isFriend(targetPlayer));
    }

    private static boolean validBreachTarget(ClientPlayerEntity player, LivingEntity target) {
        if (target == player || target.isRemoved() || !target.isAlive() || target.isSpectator()
                || target instanceof net.minecraft.entity.decoration.ArmorStandEntity
                || (target instanceof PlayerEntity other && other.isCreative())) return false;
        return player.squaredDistanceTo(target) <= Config.breachSwapRange * Config.breachSwapRange;
    }

    private static boolean isMainWeapon(ItemStack stack) {
        String path = Registries.ITEM.getId(stack.getItem()).getPath();
        return BreachSwapFlow.isSwapWeapon(path);
    }

    private static boolean selectSlot(MinecraftClient mc, ClientPlayerEntity player, int slot) {
        if (slot < 0 || slot > 8 || mc.getNetworkHandler() == null) return false;
        if (player.getInventory().getSelectedSlot() == slot) return true;
        player.getInventory().setSelectedSlot(slot);
        sendSelectedSlot(mc, slot);
        return true;
    }

    private static void cancelStunSlam(MinecraftClient mc, ClientPlayerEntity player,
                                       boolean restoreSlot, String reason) {
        int selectedSlot = player.getInventory().getSelectedSlot();
        if (stunFlow.active()) {
            if ("sequence completed".equals(reason))
                Creeper.LOGGER.info("Stun Slam: sequence completed");
            else
                Creeper.LOGGER.info("Stun Slam: follow-up cancelled: {}", reason);
        }
        if (restoreSlot && stunOriginalSlot >= 0
                && (selectedSlot == stunOriginalSlot || selectedSlot == stunMaceSlot)) {
            if (selectSlot(mc, player, stunOriginalSlot)
                    && player.getInventory().getSelectedSlot() == stunOriginalSlot)
                Creeper.LOGGER.info("Stun Slam: original slot {} restored", stunOriginalSlot);
            else
                Creeper.LOGGER.warn("Stun Slam: failed to restore original slot {}", stunOriginalSlot);
        } else if (restoreSlot && selectedSlot != stunOriginalSlot) {
            Creeper.LOGGER.info("Stun Slam: preserving manual hotbar selection in slot {}", selectedSlot);
        }
        stunFlow.reset();
        stunTarget = null;
        stunTargetUuid = null;
        stunWorld = null;
        stunPlayer = null;
        stunOriginalSlot = stunMaceSlot = -1;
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
        if (selectedSlot != originalSlot && !selectSlot(mc, player, selectedSlot)) return false;
        boolean ready = player.getAttackCooldownProgress(0.0f) >= 1.0f;
        if (ready) {
            mc.interactionManager.attackEntity(player, target);
            player.swingHand(Hand.MAIN_HAND);
        }
        if (selectedSlot != originalSlot) selectSlot(mc, player, originalSlot);
        return ready;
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
        {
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
        BreachDebug.delayed.forget();
        stunFlow.reset();
        stunTarget = null;
        stunTargetUuid = null;
        stunWorld = null;
        stunPlayer = null;
        stunOriginalSlot = stunMaceSlot = -1;
        knownPearls.clear();
        pearlPending = false;
        pearlDelayRemaining = 0;
        pearlWaitRemaining = 0;
        useKeyWasPressed = false;
        clearPendingLunge();
    }
}
