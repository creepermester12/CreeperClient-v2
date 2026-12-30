package com.creeper;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.Comparator;

final class SafeAnchor {
    private enum Phase {
        INACTIVE, WAITING_FOR_ANCHOR, FILLING, WAITING_FOR_FILL,
        PLACING_PROTECTIVE, WAITING_FOR_PROTECTIVE, SWITCH_FOR_DETONATION,
        WAITING_FOR_DETONATION_SLOT, DETONATING, WAITING_FOR_EXPLOSION,
        RESTORE_SLOT, COMPLETE, ABORTED
    }

    private static Phase phase = Phase.INACTIVE;
    private static BlockPos anchorPos;
    private static BlockPos protectionPos;
    private static Direction protectionFace;
    private static World anchorWorld;
    private static int originalSlot = -1;
    private static int glowstoneHotbarSlot = -1;
    private static int pendingInventorySource = -1;
    private static int pendingHandlerRevision = -1;
    private static int pendingTicks;
    private static int confirmationTicks;
    private static int lastKnownCharges;
    private static int detonationSlot = -1;
    private static long nextActionAt;

    private SafeAnchor() {}

    static ActionResult onUseBlock(PlayerEntity player, World world, Hand hand, BlockHitResult hit) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Module.SAFEANCHOR.enabled || !(player instanceof ClientPlayerEntity localPlayer)
                || mc.player != localPlayer || world != mc.world || mc.currentScreen != null
                || mc.interactionManager == null) {
            return ActionResult.PASS;
        }

        BlockPos hitPos = hit.getBlockPos();
        if (world.getBlockState(hitPos).isOf(Blocks.RESPAWN_ANCHOR)) {
            if (phase != Phase.INACTIVE) return ActionResult.SUCCESS;
            if (world.getRegistryKey().equals(World.NETHER)) return ActionResult.PASS;
            if (Config.safeAnchorRequireCharged
                    && world.getBlockState(hitPos).get(RespawnAnchorBlock.CHARGES) <= 0) return ActionResult.PASS;
            startSequence(localPlayer, world, hitPos);
            Creeper.LOGGER.info("Safe Anchor: existing anchor selected at {}", hitPos);
            return ActionResult.SUCCESS;
        }

        if (!localPlayer.getStackInHand(hand).isOf(Items.RESPAWN_ANCHOR)) return ActionResult.PASS;
        BlockPos placedPos = world.getBlockState(hitPos).isReplaceable()
                ? hitPos : hitPos.offset(hit.getSide());
        if (phase != Phase.INACTIVE) return ActionResult.PASS;
        startSequence(localPlayer, world, placedPos);
        Creeper.LOGGER.info("Safe Anchor: anchor placement detected at {}", placedPos);
        return ActionResult.PASS;
    }

    static void tick(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.world == null) {
            restoreAndReset(mc, player);
            return;
        }
        if (!Module.SAFEANCHOR.enabled || !player.isAlive() || anchorWorld != mc.world
                || mc.currentScreen != null || mc.interactionManager == null) {
            restoreAndReset(mc, player);
            return;
        }
        if (phase == Phase.INACTIVE) return;

        if (phase == Phase.WAITING_FOR_ANCHOR) {
            if (mc.world.getBlockState(anchorPos).isOf(Blocks.RESPAWN_ANCHOR)) {
                int confirmedCharges = charges(mc);
                if (confirmedCharges > 1) {
                    abort(mc, player, "anchor already has " + confirmedCharges + " charges");
                    return;
                }
                phase = confirmedCharges == 1 ? Phase.PLACING_PROTECTIVE : Phase.FILLING;
                nextActionAt = System.nanoTime();
                Creeper.LOGGER.info("Safe Anchor: placement confirmed at {}", anchorPos);
            } else if (--confirmationTicks <= 0) {
                abort(mc, player, "placed anchor was not confirmed");
            }
            return;
        }

        if (!validAnchor(mc, player)) {
            abort(mc, player, "anchor changed, moved out of range, or left explosive dimension");
            return;
        }

        if (phase == Phase.FILLING) {
            int charges = charges(mc);
            if (charges == 1) {
                phase = Phase.PLACING_PROTECTIVE;
                nextActionAt = System.nanoTime();
                Creeper.LOGGER.info("Safe Anchor: one charge confirmed");
                return;
            }
            if (charges > 1) {
                abort(mc, player, "anchor already has " + charges + " charges");
                return;
            }
            if (System.nanoTime() < nextActionAt) return;
            if (!ensureGlowstoneSelected(mc, player)) {
                if (pendingInventorySource >= 0) return;
                abort(mc, player, "Glowstone unavailable");
                return;
            }
            phase = Phase.WAITING_FOR_FILL;
            confirmationTicks = 60;
            interactWithAnchor(mc, player);
            return;
        }

        if (phase == Phase.WAITING_FOR_FILL) {
            int charges = charges(mc);
            if (charges == 1) {
                phase = Phase.PLACING_PROTECTIVE;
                nextActionAt = System.nanoTime()
                        + msToNanos(Config.safeAnchorFillDelayMs);
                return;
            }
            if (charges > 1) {
                abort(mc, player, "anchor changed to " + charges + " charges");
                return;
            }
            if (--confirmationTicks <= 0)
                abort(mc, player, "anchor charge state did not update");
            return;
        }

        if (phase == Phase.PLACING_PROTECTIVE) {
            if (System.nanoTime() < nextActionAt) return;
            protectionPos = findProtectivePosition(mc, player, anchorPos);
            protectionFace = protectionPos == null ? null : findPlacementFace(mc.world, protectionPos);
            if (protectionPos == null || protectionFace == null) {
                abort(mc, player, "no valid protective placement");
                return;
            }
            if (!ensureGlowstoneSelected(mc, player)) {
                if (pendingInventorySource >= 0) return;
                abort(mc, player, "Glowstone unavailable for protective block");
                return;
            }
            placeProtectiveBlock(mc, player);
            phase = Phase.WAITING_FOR_PROTECTIVE;
            confirmationTicks = 60;
            return;
        }

        if (phase == Phase.WAITING_FOR_PROTECTIVE) {
            if (mc.world.getBlockState(protectionPos).isOf(Blocks.GLOWSTONE)) {
                phase = Phase.SWITCH_FOR_DETONATION;
                Creeper.LOGGER.info("Safe Anchor: protective Glowstone confirmed");
                return;
            }
            if (--confirmationTicks <= 0)
                abort(mc, player, "protective Glowstone was not confirmed");
            return;
        }

        if (phase == Phase.SWITCH_FOR_DETONATION) {
            detonationSlot = findNonGlowstoneHotbarSlot(player);
            if (detonationSlot < 0) {
                abort(mc, player, "no non-Glowstone hotbar item available");
                return;
            }
            if (player.getInventory().getSelectedSlot() == detonationSlot) {
                phase = Phase.DETONATING;
                nextActionAt = System.nanoTime()
                        + msToNanos(Config.safeAnchorDetonationDelayMs);
                return;
            }
            selectSlot(mc, player, detonationSlot);
            phase = Phase.WAITING_FOR_DETONATION_SLOT;
            confirmationTicks = 60;
            return;
        }

        if (phase == Phase.WAITING_FOR_DETONATION_SLOT) {
            if (player.getInventory().getSelectedSlot() == detonationSlot
                    && !player.getMainHandStack().isOf(Items.GLOWSTONE)) {
                phase = Phase.DETONATING;
                nextActionAt = System.nanoTime()
                        + msToNanos(Config.safeAnchorDetonationDelayMs);
                return;
            }
            if (--confirmationTicks <= 0)
                abort(mc, player, "selected slot did not switch before detonation");
            return;
        }

        if (phase == Phase.DETONATING) {
            if (System.nanoTime() < nextActionAt) return;
            if (Config.safeAnchorSafetyCheck
                    && !protectivePlacementIsSafe(mc, player)) {
                abort(mc, player, "protective placement safety check failed");
                return;
            }
            if (charges(mc) != 1 || !mc.world.getBlockState(protectionPos).isOf(Blocks.GLOWSTONE)) {
                abort(mc, player, "anchor or protective block changed");
                return;
            }
            mc.interactionManager.interactBlock(player, Hand.MAIN_HAND, anchorHit(anchorPos));
            player.swingHand(Hand.MAIN_HAND);
            phase = Phase.WAITING_FOR_EXPLOSION;
            confirmationTicks = 60;
            return;
        }

        if (phase == Phase.WAITING_FOR_EXPLOSION) {
            BlockState state = mc.world.getBlockState(anchorPos);
            if (!state.isOf(Blocks.RESPAWN_ANCHOR) || state.get(RespawnAnchorBlock.CHARGES) == 0) {
                phase = Config.safeAnchorRestoreSlot ? Phase.RESTORE_SLOT : Phase.COMPLETE;
                Creeper.LOGGER.info("Safe Anchor: detonation confirmed");
                return;
            }
            if (--confirmationTicks <= 0)
                abort(mc, player, "detonation confirmation timed out");
        }

        if (phase == Phase.RESTORE_SLOT) {
            if (originalSlot >= 0 && player.getInventory().getSelectedSlot() != originalSlot) {
                selectSlot(mc, player, originalSlot);
                phase = Phase.COMPLETE;
                return;
            }
            phase = Phase.COMPLETE;
        }

        if (phase == Phase.COMPLETE) {
            reset();
        }
    }

    static void reset() {
        phase = Phase.INACTIVE;
        anchorPos = protectionPos = null;
        anchorWorld = null;
        protectionFace = null;
        originalSlot = glowstoneHotbarSlot = pendingInventorySource = pendingHandlerRevision = -1;
        pendingTicks = confirmationTicks = 0;
        lastKnownCharges = detonationSlot = 0;
        nextActionAt = 0;
    }

    private static void startSequence(ClientPlayerEntity player, World world, BlockPos pos) {
        phase = world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR)
                ? Phase.FILLING : Phase.WAITING_FOR_ANCHOR;
        anchorPos = pos.toImmutable();
        anchorWorld = world;
        originalSlot = player.getInventory().getSelectedSlot();
        glowstoneHotbarSlot = -1;
        pendingInventorySource = pendingHandlerRevision = -1;
        pendingTicks = 0;
        confirmationTicks = 60;
        lastKnownCharges = world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR)
                ? world.getBlockState(pos).get(RespawnAnchorBlock.CHARGES) : 0;
        detonationSlot = -1;
        nextActionAt = System.nanoTime();
    }

    private static boolean ensureGlowstoneSelected(MinecraftClient mc, ClientPlayerEntity player) {
        if (pendingInventorySource >= 0) {
            if (pendingTicks++ >= 60) {
                pendingInventorySource = pendingHandlerRevision = -1;
                pendingTicks = 0;
                return false;
            }
            int revision = player.playerScreenHandler.getRevision();
            if (revision == pendingHandlerRevision) return false;
            pendingInventorySource = pendingHandlerRevision = -1;
            pendingTicks = 0;
        }

        glowstoneHotbarSlot = findHotbarItem(player, Items.GLOWSTONE);
        if (glowstoneHotbarSlot >= 0) {
            if (Config.safeAnchorAutoSwitch) selectSlot(mc, player, glowstoneHotbarSlot);
            return true;
        }
        if (!Config.safeAnchorAutoSwitch) return false;

        int mainInventorySlot = findMainInventoryItem(player, Items.GLOWSTONE);
        if (mainInventorySlot < 0) return false;
        int selectedSlot = player.getInventory().getSelectedSlot();
        int sourceSlotId = mainInventorySlot;
        int revision = player.playerScreenHandler.getRevision();
        mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, sourceSlotId,
                selectedSlot, net.minecraft.screen.slot.SlotActionType.SWAP, player);
        pendingInventorySource = sourceSlotId;
        pendingHandlerRevision = revision;
        pendingTicks = 0;
        return false;
    }

    private static void interactWithAnchor(MinecraftClient mc, ClientPlayerEntity player) {
        mc.interactionManager.interactBlock(player, Hand.MAIN_HAND, anchorHit(anchorPos));
        player.swingHand(Hand.MAIN_HAND);
        Creeper.LOGGER.info("Safe Anchor: charging anchor at {}", anchorPos);
    }

    private static void placeProtectiveBlock(MinecraftClient mc, ClientPlayerEntity player) {
        BlockHitResult hit = new BlockHitResult(
                Vec3d.ofCenter(protectionPos), protectionFace,
                protectionPos.offset(protectionFace.getOpposite()), false);
        mc.interactionManager.interactBlock(player, Hand.MAIN_HAND, hit);
        player.swingHand(Hand.MAIN_HAND);
        Creeper.LOGGER.info("Safe Anchor: placing protective Glowstone at {}", protectionPos);
    }

    private static int charges(MinecraftClient mc) {
        return mc.world.getBlockState(anchorPos).get(RespawnAnchorBlock.CHARGES);
    }

    private static boolean validAnchor(MinecraftClient mc, ClientPlayerEntity player) {
        if (anchorPos == null || mc.world == null
                || !mc.world.getBlockState(anchorPos).isOf(Blocks.RESPAWN_ANCHOR)
                || mc.world.getRegistryKey().equals(World.NETHER)
                || !anchorPos.isWithinDistance(player.getEntityPos(), Config.safeAnchorPlacementRange)) {
            return false;
        }
        return true;
    }

    private static BlockPos findProtectivePosition(MinecraftClient mc, ClientPlayerEntity player, BlockPos anchor) {
        Vec3d anchorCenter = anchor.toCenterPos();
        Vec3d playerPos = player.getEntityPos();
        Vec3d away = playerPos.subtract(anchorCenter);
        if (away.lengthSquared() < 0.01) away = new Vec3d(0, 0, 1);
        away = away.normalize();

        Direction preferred = Direction.fromVector((int) Math.round(away.x),
                (int) Math.round(away.y), (int) Math.round(away.z), null);
        if (preferred == null) preferred = Direction.NORTH;
        Direction preferredDirection = preferred;

        return java.util.stream.Stream.of(Direction.NORTH, Direction.SOUTH, Direction.WEST,
                        Direction.EAST, Direction.UP)
                .map(anchor::offset)
                .filter(pos -> player.squaredDistanceTo(Vec3d.ofCenter(pos))
                        <= Config.safeAnchorPlacementRange * Config.safeAnchorPlacementRange)
                .filter(pos -> {
                    BlockState state = mc.world.getBlockState(pos);
                    return state.isAir() || state.isReplaceable();
                })
                .filter(pos -> findPlacementFace(mc.world, pos) != null)
                .filter(pos -> mc.world.getOtherEntities(null, new Box(pos.getX(), pos.getY(), pos.getZ(),
                                pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1)).isEmpty())
                .sorted(Comparator.comparingDouble(pos -> protectionScore(anchorCenter, playerPos,
                        Vec3d.ofCenter(pos), preferredDirection)))
                .findFirst()
                .orElse(null);
    }

    private static double protectionScore(Vec3d anchor, Vec3d player, Vec3d candidate, Direction preferred) {
        Vec3d anchorToPlayer = player.subtract(anchor).normalize();
        Vec3d anchorToCandidate = candidate.subtract(anchor).normalize();
        double alignment = anchorToPlayer.dotProduct(anchorToCandidate);
        double distance = candidate.distanceTo(player);
        double facePenalty = Direction.fromVector((int) Math.round(anchorToCandidate.x),
                (int) Math.round(anchorToCandidate.y), (int) Math.round(anchorToCandidate.z), null) == preferred ? 0 : 0.25;
        return -alignment + distance * 0.01 + facePenalty;
    }

    private static Direction findPlacementFace(World world, BlockPos pos) {
        for (Direction face : Direction.values()) {
            BlockPos support = pos.offset(face);
            BlockState state = world.getBlockState(support);
            if (!state.isAir() && state.isOpaqueFullCube()) return face.getOpposite();
        }
        return null;
    }

    private static boolean protectivePlacementIsSafe(MinecraftClient mc, ClientPlayerEntity player) {
        if (anchorPos == null || protectionPos == null
                || !mc.world.getBlockState(protectionPos).isOf(Blocks.GLOWSTONE)) return false;
        Vec3d anchor = anchorPos.toCenterPos();
        Vec3d playerPos = player.getEntityPos();
        Vec3d cover = protectionPos.toCenterPos();
        return cover.distanceTo(anchor) > 0.25 && cover.distanceTo(playerPos) > 0.25
                && anchor.distanceTo(playerPos) > cover.distanceTo(playerPos);
    }

    private static int findHotbarItem(PlayerEntity player, net.minecraft.item.Item item) {
        for (int slot = 0; slot < 9; slot++)
            if (player.getInventory().getStack(slot).isOf(item)) return slot;
        return -1;
    }

    private static int findMainInventoryItem(PlayerEntity player, net.minecraft.item.Item item) {
        for (int slot = 9; slot < 36; slot++)
            if (player.getInventory().getStack(slot).isOf(item)) return slot;
        return -1;
    }

    private static int findNonGlowstoneHotbarSlot(ClientPlayerEntity player) {
        for (int slot = 0; slot < 9; slot++) {
            if (!player.getInventory().getStack(slot).isEmpty()
                    && !player.getInventory().getStack(slot).isOf(Items.GLOWSTONE)) return slot;
        }
        return -1;
    }

    private static boolean selectSlot(MinecraftClient mc, ClientPlayerEntity player, int slot) {
        if (slot < 0 || slot > 8 || mc.getNetworkHandler() == null) return false;
        player.getInventory().setSelectedSlot(slot);
        mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(slot));
        return true;
    }

    private static BlockHitResult anchorHit(BlockPos pos) {
        return new BlockHitResult(pos.toCenterPos().add(0, 0.5, 0), Direction.UP, pos, false);
    }

    private static void abort(MinecraftClient mc, ClientPlayerEntity player, String reason) {
        Creeper.LOGGER.warn("Safe Anchor aborted: {}", reason);
        restoreAndReset(mc, player);
    }

    private static void restoreAndReset(MinecraftClient mc, ClientPlayerEntity player) {
        if (Config.safeAnchorRestoreSlot && originalSlot >= 0 && player != null
                && player.getInventory().getSelectedSlot() != originalSlot) {
            selectSlot(mc, player, originalSlot);
        }
        reset();
    }

    private static long msToNanos(int milliseconds) {
        return (long) milliseconds * 1_000_000L;
    }
}
