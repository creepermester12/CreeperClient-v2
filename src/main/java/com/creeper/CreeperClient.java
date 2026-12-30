package com.creeper;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.BlockItem;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public class CreeperClient implements ClientModInitializer {
    private final Set<Integer> held = new HashSet<>();
    private int autoEatHotbarSlot = -1, autoEatOriginSlot = -1, autoEatPreviousSlot = -1, autoEatTicks;
    private int sprintResetTicks;
    private int inventorySortCooldown;
    private int shieldRetryCooldown;
    private boolean shieldUsing;
    private int potionSlot = -1, potionPreviousSlot = -1, potionWaitTicks, potionCooldown;
    private int potionInventorySource = -1;
    private Item potionItem;
    private boolean potionStarted, potionRequested, potionSwapped;
    private BlockPos autoMineTarget;
    private Item autoEatItem;
    private boolean autoEatSwapped, autoEatStarted, autoEatRequested;
    private int antiAfkTicks;
    private int pendingTotemSource = -1;
    private int pendingTotemHandlerRevision = -1;
    private int pendingTotemTicks;
    private World autoTotemWorld;
    private boolean autoTotemPreviousOffhandWasTotem;
    private long autoTotemPopReadyAtNanos;

    @Override
    public void onInitializeClient() {
        Config.load();
        FontManager.initialize();
        ClientCommandRegistrationCallback.EVENT.register(ClientCommands::register);
        AttackEntityCallback.EVENT.register(PvpModules::onAttackEntity);
        UseBlockCallback.EVENT.register(AnchorMacro::onUseBlock);
        UseBlockCallback.EVENT.register(SafeAnchor::onUseBlock);
        ClientPreAttackCallback.EVENT.register(PvpModules::onPreAttack);
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        // start of tick: queued clicks are handled by vanilla input in the same tick
        ClientTickEvents.START_CLIENT_TICK.register(AutoClicker::tick);
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(ctx -> Esp.render(MinecraftClient.getInstance()));
        HudElementRegistry.addLast(Creeper.id("hud"), (ctx, counter) -> hud(ctx));
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> {
            if (Module.FREECAM.enabled) Module.FREECAM.toggle();
            Esp.reset();
            AnchorMacro.reset();
            SafeAnchor.reset();
            resetAutoTotem();
                WTap.reset();
            resetAutoEat();
            AutoCrystal.reset();
            PvpModules.reset();
            maceTriggerTargets.clear();
            AutoClicker.reset();
            UtilityModules.reset();
            HudRenderer.resetSession();
            NotificationManager.clear();
            KeybindManager.resetTransientState();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(FontManager::close);
    }

    /** True only on the first tick a key goes down. */
    private boolean pressed(MinecraftClient mc, int key) {
        if (!InputUtil.isKeyPressed(mc.getWindow(), key)) { held.remove(key); return false; }
        return held.add(key);
    }

    private void tick(MinecraftClient mc) {
        FriendsManager.tick(mc);
        boolean open = pressed(mc, GLFW.GLFW_KEY_RIGHT_SHIFT);
        HudRenderer.tick(mc);
        if (mc.player == null || mc.world == null) {
            resetAutoTotem();
            WTap.reset();
            SafeAnchor.reset();
            return;
        }
        if (open && mc.currentScreen == null) mc.setScreen(new ClickGui());
        KeybindManager.tick(mc);

        var p = mc.player;
        if (Module.RESPAWN.enabled && mc.currentScreen instanceof DeathScreen) { p.requestRespawn(); mc.setScreen(null); }
        if (Module.FREECAM.enabled) Freecam.tick(mc);
        Esp.tick(mc);
        WTap.tick(mc);
        SafeAnchor.tick(mc);

        autoTotem(mc, p);
        CrystalOptimizer.tick(mc);
        AnchorMacro.tick(mc);
        autoShield(mc, p);
        autoPotion(mc, p);
        autoEat(mc, p);
        inventoryManager(mc, p);
        UtilityModules.tick(mc);
        AutoCrystal.tick(mc, p);
        PvpModules.tick(mc);
        maceTriggerbot(mc, p);

        if (Module.FULLBRIGHT.enabled)
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, false, false, false));
        if (Module.ANTIAFK.enabled && mc.isInSingleplayer() && mc.currentScreen == null
                && p.isOnGround() && p.getVelocity().horizontalLengthSquared() < 0.0001) {
            if (++antiAfkTicks >= Config.antiAfkInterval) {
                p.jump();
                antiAfkTicks = 0;
            }
        } else antiAfkTicks = 0;
        if (mc.currentScreen != null || Module.FREECAM.enabled) return;

        aimAssist(mc, p);
        autoMine(mc, p);
        elytraFly(mc, p);

        if (Module.PARKOUR.enabled && p.isOnGround() && p.horizontalCollision
                && mc.options.forwardKey.isPressed() && !p.isSneaking()) p.jump();

        boolean resettingSprint = Module.SPRINTRESET.enabled && mc.options.attackKey.isPressed()
                && mc.crosshairTarget instanceof EntityHitResult;
        if (resettingSprint) sprintResetTicks = 2;
        if (sprintResetTicks > 0) {
            p.setSprinting(false);
            sprintResetTicks--;
        } else if (Module.SPRINT.enabled && mc.options.forwardKey.isPressed() && !p.isSneaking()
                && !p.horizontalCollision && p.getHungerManager().getFoodLevel() > 6) {
            p.setSprinting(true);
        }

        if (Module.AUTOTOOL.enabled && mc.options.attackKey.isPressed()
                && mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            var state = mc.world.getBlockState(hit.getBlockPos());
            var inv = p.getInventory();
            int best = inv.getSelectedSlot();
            for (int i = 0; i < 9; i++)
                if (inv.getStack(i).getMiningSpeedMultiplier(state) > inv.getStack(best).getMiningSpeedMultiplier(state)) best = i;
            inv.setSelectedSlot(best);
        }

        if (Module.TRIGGER.enabled && mc.crosshairTarget instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity target && target.isAlive()
                && (!Config.playersOnly || target instanceof PlayerEntity)
                && (!(target instanceof PlayerEntity targetPlayer) || !FriendsManager.isFriend(targetPlayer))
                && !p.isUsingItem() && p.getAttackCooldownProgress(0f) >= 1f) {
            mc.interactionManager.attackEntity(p, target);
            p.swingHand(Hand.MAIN_HAND);
        }
    }

    private final java.util.Set<java.util.UUID> maceTriggerTargets = new java.util.HashSet<>();

    private void maceTriggerbot(MinecraftClient mc, PlayerEntity player) {
        if (!Module.MACETRIGGER.enabled || Module.FREECAM.enabled || mc.world == null
                || mc.interactionManager == null || mc.currentScreen != null || player.isUsingItem()) {
            maceTriggerTargets.clear();
            return;
        }

        // Normal mode attacks with a held mace. When Stun Slam is enabled, an axe
        // can also trigger the first hit; Stun Slam's attack hook immediately swaps
        // to the hotbar mace and performs its follow-up hit without waiting for cooldown.
        boolean holdingMace = player.getMainHandStack().isOf(Items.MACE);
        boolean holdingAxeForStun = Module.STUNSLAM.enabled
                && player.getMainHandStack().isIn(net.minecraft.registry.tag.ItemTags.AXES);
        if (!holdingMace && !holdingAxeForStun) {
            maceTriggerTargets.clear();
            return;
        }

        double range = Math.max(1.0, Math.min(6.0, Config.maceTriggerRange));
        double rangeSquared = range * range;
        java.util.Set<java.util.UUID> nowInRange = new java.util.HashSet<>();
        PlayerEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (PlayerEntity target : mc.world.getPlayers()) {
            if (target == player || !target.isAlive() || target.isSpectator()
                    || FriendsManager.isFriend(target)) continue;
            double distance = player.squaredDistanceTo(target);
            if (distance > rangeSquared) continue;
            if (holdingAxeForStun && !PvpModules.canAutoTriggerStunSlam(mc, player, target)) continue;
            nowInRange.add(target.getUuid());
            if (!maceTriggerTargets.contains(target.getUuid()) && distance < nearestDistance) {
                nearest = target;
                nearestDistance = distance;
            }
        }
        maceTriggerTargets.retainAll(nowInRange);
        if (nearest != null) {
            // Deliberately issue the attack directly: no vanilla attack-cooldown wait.
            // The Stun Slam callback sees this axe attack and owns the mace swap/hit.
            if (holdingAxeForStun) player.swingHand(Hand.MAIN_HAND);
            mc.interactionManager.attackEntity(player, nearest);
            if (holdingMace) player.swingHand(Hand.MAIN_HAND);
            maceTriggerTargets.add(nearest.getUuid());
        }
    }

    private void elytraFly(MinecraftClient mc, PlayerEntity player) {
        if (!Module.ELYTRAFLY.enabled || mc.currentScreen != null || !player.isGliding()) return;
        Vec3d velocity = player.getVelocity();
        Vec3d look = player.getRotationVec(1f);
        double forward = (mc.options.forwardKey.isPressed() ? 1 : 0) - (mc.options.backKey.isPressed() ? 1 : 0);
        double vertical = (mc.options.jumpKey.isPressed() ? 0.04 : 0)
                - (mc.options.sneakKey.isPressed() ? 0.04 : 0);
        player.setVelocity(velocity.x + look.x * forward * Config.elytraSpeed * 0.05,
                velocity.y + vertical, velocity.z + look.z * forward * Config.elytraSpeed * 0.05);
    }

    private void inventoryManager(MinecraftClient mc, PlayerEntity player) {
        if (inventorySortCooldown > 0) inventorySortCooldown--;
        if (!Module.INVENTORYMANAGER.enabled || !(mc.currentScreen instanceof InventoryScreen)
                || player.currentScreenHandler != player.playerScreenHandler
                || mc.interactionManager == null || inventorySortCooldown > 0) return;
        var inventory = player.getInventory();
        List<Integer> slots = new ArrayList<>();
        for (int slot = 0; slot < 9; slot++) slots.add(slot);
        slots.sort(Comparator.comparingInt(slot -> {
            int rank = Config.inventoryPriority.indexOf(Config.inventorySlots.getOrDefault(slot, "none"));
            return rank < 0 ? Integer.MAX_VALUE : rank;
        }));
        for (int hotbar : slots) {
            String role = Config.inventorySlots.getOrDefault(hotbar, "none");
            if (role.equals("none")) continue;
            ItemStack current = inventory.getStack(hotbar);
            int source = -1;
            double bestQuality = matchesInventoryRole(current, role) && !inventoryIgnored(current)
                    ? inventoryQuality(current, role) : Double.NEGATIVE_INFINITY;
            if (!Config.inventoryUseMainInventory) continue;
            for (int slot = 9; slot < 36; slot++) {
                ItemStack candidate = inventory.getStack(slot);
                if (!matchesInventoryRole(candidate, role) || inventoryIgnored(candidate)) continue;
                double quality = inventoryQuality(candidate, role);
                if (quality > bestQuality) {
                    source = slot;
                    bestQuality = quality;
                }
            }
            if (source < 0) continue;
            mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, source, hotbar,
                    SlotActionType.SWAP, player);
            inventorySortCooldown = 8;
            return;
        }
    }

    private boolean inventoryIgnored(ItemStack stack) {
        return stack.isEmpty() || Config.inventoryIgnore.contains(
                net.minecraft.registry.Registries.ITEM.getId(stack.getItem()).toString());
    }

    private boolean matchesInventoryRole(ItemStack stack, String role) {
        if (stack.isEmpty()) return false;
        String id = net.minecraft.registry.Registries.ITEM.getId(stack.getItem()).getPath();
        return switch (role) {
            case "sword" -> id.endsWith("_sword");
            case "pickaxe" -> id.endsWith("_pickaxe");
            case "axe" -> id.endsWith("_axe");
            case "shovel" -> id.endsWith("_shovel");
            case "food" -> stack.get(DataComponentTypes.FOOD) != null;
            case "blocks" -> stack.getItem() instanceof BlockItem;
            case "bow" -> stack.isOf(Items.BOW);
            case "crossbow" -> stack.isOf(Items.CROSSBOW);
            case "totem" -> stack.isOf(Items.TOTEM_OF_UNDYING);
            case "shield" -> stack.isOf(Items.SHIELD);
            case "pearl" -> stack.isOf(Items.ENDER_PEARL);
            case "potion" -> stack.isOf(Items.POTION) || stack.isOf(Items.SPLASH_POTION);
            default -> false;
        };
    }

    private double inventoryQuality(ItemStack stack, String role) {
        double quality = 0;
        if (Config.inventorySortToolTier && List.of("sword", "pickaxe", "axe", "shovel").contains(role)) {
            String id = net.minecraft.registry.Registries.ITEM.getId(stack.getItem()).getPath();
            quality += id.startsWith("netherite_") ? 6 : id.startsWith("diamond_") ? 5
                    : id.startsWith("iron_") ? 4 : id.startsWith("golden_") ? 3
                    : id.startsWith("stone_") ? 2 : id.startsWith("wooden_") ? 1 : 0;
        }
        if (Config.inventorySortStacks && (role.equals("food") || role.equals("blocks") || role.equals("potion")))
            quality += stack.getCount() / 64.0;
        return quality;
    }

    private void autoShield(MinecraftClient mc, PlayerEntity player) {
        if (shieldRetryCooldown > 0) shieldRetryCooldown--;
        boolean threatened = Module.AUTOSHIELD.enabled && mc.currentScreen == null
                && mc.world.getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(Config.shieldRange),
                entity -> entity != player && entity.isAlive() && entity.getAttacking() == player
                        && (!(entity instanceof PlayerEntity attacker) || !FriendsManager.isFriend(attacker))).size() > 0;
        if (Module.AUTOSHIELD.enabled && player.getHealth() <= Config.shieldHealth) threatened = true;
        if (!threatened) {
            if (shieldUsing && player.isUsingItem() && player.getActiveItem().isOf(Items.SHIELD)) player.stopUsingItem();
            shieldUsing = false;
            return;
        }
        if (mc.currentScreen != null) return;
        if (mc.interactionManager == null || player.currentScreenHandler != player.playerScreenHandler) return;
        if (!player.getOffHandStack().isOf(Items.SHIELD)) {
            if (!player.getOffHandStack().isEmpty()) return;
            for (int i = 0; i < 36; i++) {
                if (!player.getInventory().getStack(i).isOf(Items.SHIELD)) continue;
                mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, i < 9 ? i + 36 : i,
                        40, SlotActionType.SWAP, player);
                break;
            }
        }
        if (player.getOffHandStack().isOf(Items.SHIELD) && !player.isUsingItem() && shieldRetryCooldown == 0) {
            mc.interactionManager.interactItem(player, Hand.OFF_HAND);
            shieldUsing = true;
            shieldRetryCooldown = 10;
        }
    }

    private void autoPotion(MinecraftClient mc, PlayerEntity player) {
        if (potionCooldown > 0) potionCooldown--;
        if (potionSlot != -1) {
            if (player.isUsingItem() && player.getActiveItem().getItem() == potionItem) {
                potionStarted = true;
                return;
            }
            if (!potionStarted && !Module.AUTOPOTION.enabled) {
                if (mc.currentScreen != null || player.currentScreenHandler != player.playerScreenHandler) return;
                finishAutoPotion(mc, player);
            } else if (!potionStarted && !potionRequested && mc.currentScreen == null
                    && mc.interactionManager != null && player.currentScreenHandler == player.playerScreenHandler) {
                mc.interactionManager.interactItem(player, Hand.MAIN_HAND);
                potionRequested = true;
                return;
            } else if (!potionStarted && potionWaitTicks++ < 10) {
                return;
            }
            if (mc.currentScreen != null || player.currentScreenHandler != player.playerScreenHandler) return;
            if (potionSlot != -1) {
                finishAutoPotion(mc, player);
                potionCooldown = Config.potionDelay;
            }
        }

        if (!Module.AUTOPOTION.enabled || potionCooldown > 0 || mc.currentScreen != null
                || mc.interactionManager == null || player.currentScreenHandler != player.playerScreenHandler
                || player.isUsingItem()) return;
        boolean needsHealing = player.getHealth() <= Config.potionHealth;
        var inventory = player.getInventory();
        int found = -1, bestPriority = Integer.MAX_VALUE;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getStack(slot);
            int priority = potionPriority(stack, player, needsHealing);
            if (priority >= 0 && priority < bestPriority) {
                found = slot;
                bestPriority = priority;
            }
        }
        if (found < 0) return;
        potionPreviousSlot = inventory.getSelectedSlot();
        potionInventorySource = found >= 9 ? found : -1;
        potionSwapped = potionInventorySource >= 0;
        if (potionSwapped) {
            mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, potionInventorySource,
                    potionPreviousSlot, SlotActionType.SWAP, player);
            potionSlot = potionPreviousSlot;
        } else {
            potionSlot = found;
            inventory.setSelectedSlot(found);
        }
        potionItem = inventory.getStack(potionSlot).getItem();
        potionStarted = potionRequested = false;
        potionWaitTicks = 0;
    }

    private int potionPriority(ItemStack stack, PlayerEntity player, boolean needsHealing) {
        if (stack.isEmpty() || (!stack.isOf(Items.POTION) && !stack.isOf(Items.SPLASH_POTION))
                || Config.potionIgnore.contains(net.minecraft.registry.Registries.ITEM.getId(stack.getItem()).toString()))
            return -1;
        var contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents == null) return -1;
        int best = Integer.MAX_VALUE;
        for (var effect : contents.getEffects()) {
            var type = effect.getEffectType();
            String effectId = net.minecraft.registry.Registries.STATUS_EFFECT.getId(type.value()).toString();
            if (!Config.potionEffects.contains(effectId)) continue;
            boolean healing = type.equals(StatusEffects.INSTANT_HEALTH) || type.equals(StatusEffects.REGENERATION);
            if (needsHealing ? !healing : (!Config.potionBuffs || healing || player.hasStatusEffect(type))) continue;
            int rank = Config.potionPriority.indexOf(effectId);
            if (rank >= 0) best = Math.min(best, rank);
        }
        return best == Integer.MAX_VALUE ? -1 : best;
    }

    private void finishAutoPotion(MinecraftClient mc, PlayerEntity player) {
        if (potionSwapped && mc.interactionManager != null
                && player.currentScreenHandler == player.playerScreenHandler) {
            mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, potionInventorySource,
                    potionPreviousSlot, SlotActionType.SWAP, player);
        }
        if (potionPreviousSlot >= 0) player.getInventory().setSelectedSlot(potionPreviousSlot);
        potionSlot = potionPreviousSlot = -1;
        potionInventorySource = -1;
        potionItem = null;
        potionStarted = potionRequested = potionSwapped = false;
        potionWaitTicks = 0;
    }

    private void aimAssist(MinecraftClient mc, PlayerEntity player) {
        if (!Module.AIMASSIST.enabled || mc.currentScreen != null) return;
        LivingEntity target = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity candidate : mc.world.getEntitiesByClass(LivingEntity.class,
                player.getBoundingBox().expand(Config.aimRange), entity -> entity != player && entity.isAlive()
                        && (!(entity instanceof PlayerEntity targetPlayer) || !FriendsManager.isFriend(targetPlayer))
                        && (!Config.aimPlayersOnly || entity instanceof PlayerEntity) && player.canSee(entity))) {
            double dx = candidate.getX() - player.getX();
            double dz = candidate.getZ() - player.getZ();
            float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            float yawDifference = MathHelper.wrapDegrees(targetYaw - player.getYaw());
            if (Math.abs(yawDifference) > Config.aimFov / 2f) continue;
            double score = Config.aimPriority.equals("lowest_health")
                    ? candidate.getHealth() : player.squaredDistanceTo(candidate);
            if (score < best) {
                best = score;
                target = candidate;
            }
        }
        if (target == null) return;
        double dx = target.getX() - player.getX();
        double dz = target.getZ() - player.getZ();
        double dy = target.getEyeY() - player.getEyeY();
        float desiredYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float desiredPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        float strength = Config.aimStrength / 100f;
        player.setYaw(player.getYaw() + MathHelper.wrapDegrees(desiredYaw - player.getYaw()) * strength);
        player.setPitch(player.getPitch() + (desiredPitch - player.getPitch()) * strength);
    }

    private void autoMine(MinecraftClient mc, PlayerEntity player) {
        if (!Module.AUTOMINE.enabled || mc.interactionManager == null
                || !(mc.crosshairTarget instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK
                || player.squaredDistanceTo(Vec3d.ofCenter(hit.getBlockPos())) > Config.mineRange * Config.mineRange
                || !Config.mineBlocks.contains(net.minecraft.registry.Registries.BLOCK
                        .getId(mc.world.getBlockState(hit.getBlockPos()).getBlock()).toString())) {
            autoMineTarget = null;
            return;
        }
        BlockPos pos = hit.getBlockPos();
        if (!pos.equals(autoMineTarget)) {
            autoMineTarget = pos.toImmutable();
            mc.interactionManager.attackBlock(pos, hit.getSide());
        } else {
            mc.interactionManager.updateBlockBreakingProgress(pos, hit.getSide());
        }
    }

    private void autoTotem(MinecraftClient mc, PlayerEntity player) {
        if (!Module.AUTOTOTEM.enabled) {
            resetAutoTotem();
            return;
        }
        if (!player.isAlive() || autoTotemWorld != mc.world) resetAutoTotem();
        autoTotemWorld = mc.world;
        boolean offhandHasTotem = player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
        if (offhandHasTotem) {
            autoTotemPreviousOffhandWasTotem = true;
            pendingTotemSource = -1;
            pendingTotemHandlerRevision = -1;
            pendingTotemTicks = 0;
            autoTotemPopReadyAtNanos = 0;
            return;
        }
        if (autoTotemPreviousOffhandWasTotem) {
            autoTotemPreviousOffhandWasTotem = false;
            autoTotemPopReadyAtNanos = System.nanoTime()
                    + (long) Config.autoTotemSwapDelayMs * 1_000_000L;
        }
        if (autoTotemPopReadyAtNanos > System.nanoTime()) return;
        if (mc.interactionManager == null
                || (mc.currentScreen != null && !(mc.currentScreen instanceof InventoryScreen))
                || player.currentScreenHandler != player.playerScreenHandler) return;

        int revision = player.playerScreenHandler.getRevision();
        if (pendingTotemSource >= 0) {
            if (pendingTotemTicks++ < 40) {
                if (revision != pendingTotemHandlerRevision
                        && !player.playerScreenHandler.getSlot(pendingTotemSource).getStack().isOf(Items.TOTEM_OF_UNDYING)) {
                    resetAutoTotem();
                } else {
                    return;
                }
            }
            resetAutoTotem();
        }

        var inventory = player.getInventory();
        int inventorySlot = AutoTotemSlotMapper.findTotemInventorySlot(
                slot -> inventory.getStack(slot).isOf(Items.TOTEM_OF_UNDYING));
        if (inventorySlot >= 0) {
            int slotId = AutoTotemSlotMapper.inventorySlotToHandlerSlot(inventorySlot);
            mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, slotId, AutoTotemSlotMapper.OFFHAND_SWAP_BUTTON,
                    SlotActionType.SWAP, player);
            pendingTotemSource = slotId;
            pendingTotemHandlerRevision = revision;
            pendingTotemTicks = 0;
            return;
        }
        resetAutoTotem();
    }

    private void resetAutoTotem() {
        pendingTotemSource = -1;
        pendingTotemHandlerRevision = -1;
        pendingTotemTicks = 0;
        autoTotemWorld = null;
        autoTotemPreviousOffhandWasTotem = false;
        autoTotemPopReadyAtNanos = 0;
    }

    private boolean isSafeFood(ItemStack stack) {
        return stack.get(DataComponentTypes.FOOD) != null
                && !stack.isOf(Items.ROTTEN_FLESH)
                && !stack.isOf(Items.POISONOUS_POTATO)
                && !stack.isOf(Items.PUFFERFISH)
                && !stack.isOf(Items.CHICKEN);
    }

    private void autoEat(MinecraftClient mc, PlayerEntity player) {
        if (autoEatHotbarSlot != -1) {
            if (player.isUsingItem() && player.getActiveItem().getItem() == autoEatItem) {
                autoEatStarted = true;
                return;
            }
            if (!autoEatStarted && !Module.AUTOEAT.enabled) {
                if (mc.currentScreen != null || mc.interactionManager == null
                        || player.currentScreenHandler != player.playerScreenHandler) return;
                finishAutoEat(mc, player);
            } else if (!autoEatStarted && !autoEatRequested && mc.currentScreen == null
                    && mc.interactionManager != null
                    && player.currentScreenHandler == player.playerScreenHandler) {
                mc.interactionManager.interactItem(player, Hand.MAIN_HAND);
                autoEatRequested = true;
                return;
            } else if (!autoEatStarted && autoEatTicks++ < 20) {
                return;
            }
            if (mc.currentScreen != null || mc.interactionManager == null
                    || player.currentScreenHandler != player.playerScreenHandler) return;
            if (autoEatHotbarSlot != -1) finishAutoEat(mc, player);
        }

        if (!Module.AUTOEAT.enabled || mc.currentScreen != null || mc.interactionManager == null
                || player.currentScreenHandler != player.playerScreenHandler
                || player.isUsingItem() || player.getHungerManager().getFoodLevel() >= 20
                || player.getHungerManager().getFoodLevel() > Config.eatHunger) return;

        var inventory = player.getInventory();
        int foodSlot = -1;
        for (int i = 0; i < 9; i++) {
            if (isSafeFood(inventory.getStack(i))) {
                foodSlot = i;
                break;
            }
        }
        if (foodSlot == -1) {
            for (int i = 9; i < 36; i++) {
                if (isSafeFood(inventory.getStack(i))) {
                    foodSlot = i;
                    break;
                }
            }
        }
        if (foodSlot == -1) return;

        autoEatPreviousSlot = inventory.getSelectedSlot();
        autoEatHotbarSlot = foodSlot < 9 ? foodSlot : autoEatPreviousSlot;
        autoEatItem = inventory.getStack(foodSlot).getItem();
        autoEatSwapped = foodSlot >= 9;
        autoEatOriginSlot = foodSlot >= 9 ? foodSlot : -1;
        autoEatTicks = 0;
        autoEatStarted = false;
        autoEatRequested = false;
        if (autoEatSwapped) {
            mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, autoEatOriginSlot,
                    autoEatHotbarSlot, SlotActionType.SWAP, player);
        }
        inventory.setSelectedSlot(autoEatHotbarSlot);
    }

    private void finishAutoEat(MinecraftClient mc, PlayerEntity player) {
        if (autoEatSwapped) {
            mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, autoEatOriginSlot,
                    autoEatHotbarSlot, SlotActionType.SWAP, player);
        }
        player.getInventory().setSelectedSlot(autoEatPreviousSlot);
        autoEatHotbarSlot = autoEatOriginSlot = autoEatPreviousSlot = -1;
        autoEatItem = null;
        autoEatSwapped = autoEatStarted = false;
        autoEatRequested = false;
        autoEatTicks = 0;
    }

    private void resetAutoEat() {
        autoEatHotbarSlot = autoEatOriginSlot = autoEatPreviousSlot = -1;
        autoEatItem = null;
        autoEatSwapped = autoEatStarted = autoEatRequested = false;
        autoEatTicks = 0;
        potionSlot = potionPreviousSlot = -1;
        potionInventorySource = -1;
        potionItem = null;
        potionStarted = potionRequested = potionSwapped = false;
        potionWaitTicks = potionCooldown = 0;
        shieldUsing = false;
        shieldRetryCooldown = 0;
        autoMineTarget = null;
    }

    static void clearNightVision() {
        var p = MinecraftClient.getInstance().player;
        if (p != null) p.removeStatusEffect(StatusEffects.NIGHT_VISION);
    }

    private void hud(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.currentScreen instanceof HudEditorScreen) return;
        HudRenderer.render(ctx, false);
        BreachDebug.render(ctx, mc);
    }
}
