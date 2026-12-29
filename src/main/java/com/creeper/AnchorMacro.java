package com.creeper;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

final class AnchorMacro {
    private enum Phase {
        INACTIVE, WAITING_FOR_PLACEMENT, CHARGING, WAITING_FOR_CHARGE, WAITING_FOR_EXPLOSION
    }

    private static Phase phase = Phase.INACTIVE;
    private static BlockPos anchorPos;
    private static World anchorWorld;
    private static int originalSlot = -1;
    private static int chargeDelay;
    private static int chargeWait;
    private static int explosionWait;

    private AnchorMacro() {}

    static ActionResult onUseBlock(net.minecraft.entity.player.PlayerEntity player, World world,
                                   Hand hand, BlockHitResult hit) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Module.ANCHORMACRO.enabled || !(player instanceof ClientPlayerEntity)
                || mc.player != player || world != mc.world
                || mc.currentScreen != null || mc.interactionManager == null
                || !player.getStackInHand(hand).isOf(Items.RESPAWN_ANCHOR)) {
            return ActionResult.PASS;
        }

        BlockState hitState = world.getBlockState(hit.getBlockPos());
        if (hitState.isOf(Blocks.RESPAWN_ANCHOR)) return ActionResult.PASS;

        BlockPos pos = hit.getBlockPos();
        if (!hitState.isReplaceable()) pos = pos.offset(hit.getSide());
        if (!world.getBlockState(pos).isAir() && !world.getBlockState(pos).isReplaceable()) {
            return ActionResult.PASS;
        }

        phase = Phase.WAITING_FOR_PLACEMENT;
        anchorPos = pos.toImmutable();
        anchorWorld = world;
        originalSlot = player.getInventory().getSelectedSlot();
        chargeDelay = Config.anchorMacroDelay;
        chargeWait = 20;
        return ActionResult.PASS;
    }

    static void tick(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.world == null) {
            reset();
            return;
        }
        if (!Module.ANCHORMACRO.enabled) {
            restoreAndReset(mc, player);
            return;
        }
        if (!player.isAlive() || anchorWorld != mc.world) {
            restoreAndReset(mc, player);
            return;
        }
        if (mc.currentScreen != null || mc.interactionManager == null
                || player.currentScreenHandler != player.playerScreenHandler) return;

        if (phase == Phase.WAITING_FOR_PLACEMENT) {
            if (anchorPos == null || !mc.world.getBlockState(anchorPos).isOf(Blocks.RESPAWN_ANCHOR)) {
                if (--chargeWait <= 0) reset();
                return;
            }
            int glowstoneSlot = findHotbarItem(player, Items.GLOWSTONE);
            if (glowstoneSlot < 0) {
                restoreAndReset(mc, player);
                return;
            }
            if (!selectSlot(mc, player, glowstoneSlot)) {
                restoreAndReset(mc, player);
                return;
            }
            phase = Phase.CHARGING;
            return;
        }

        if (phase == Phase.CHARGING) {
            if (!isOwnAnchor(mc, player)) {
                restoreAndReset(mc, player);
                return;
            }
            BlockHitResult hit = anchorHit(anchorPos);
            mc.interactionManager.interactBlock(player, Hand.MAIN_HAND, hit);
            player.swingHand(Hand.MAIN_HAND);
            phase = Phase.WAITING_FOR_CHARGE;
            chargeWait = 20;
            return;
        }

        if (phase == Phase.WAITING_FOR_CHARGE) {
            if (!isOwnAnchor(mc, player)) {
                restoreAndReset(mc, player);
                return;
            }
            BlockState state = mc.world.getBlockState(anchorPos);
            int charges = state.get(RespawnAnchorBlock.CHARGES);
            if (charges > 0) {
                if (mc.world.getRegistryKey().equals(World.NETHER)) {
                    restoreAndReset(mc, player);
                    return;
                }
                if (chargeDelay > 0) {
                    chargeDelay--;
                    return;
                }
                explode(mc, player);
                return;
            }
            if (--chargeWait <= 0) reset();
            return;
        }

        if (phase == Phase.WAITING_FOR_EXPLOSION) {
            if (!mc.world.getBlockState(anchorPos).isOf(Blocks.RESPAWN_ANCHOR)) {
                restoreAndReset(mc, player);
                return;
            }
            if (--explosionWait <= 0) restoreAndReset(mc, player);
        }
    }

    static void reset() {
        phase = Phase.INACTIVE;
        anchorPos = null;
        anchorWorld = null;
        originalSlot = -1;
        chargeDelay = 0;
        chargeWait = 0;
        explosionWait = 0;
    }

    private static boolean isOwnAnchor(MinecraftClient mc, ClientPlayerEntity player) {
        if (anchorPos == null || mc.world == null || player == null) return false;
        return mc.world.getBlockState(anchorPos).isOf(Blocks.RESPAWN_ANCHOR)
                && anchorPos.isWithinDistance(player.getEntityPos(), 5.5);
    }

    private static void explode(MinecraftClient mc, ClientPlayerEntity player) {
        if (mc.world == null || anchorPos == null
                || mc.world.getRegistryKey().equals(World.NETHER)) {
            restoreAndReset(mc, player);
            return;
        }

        int explodeSlot = findExplosionSlot(player);
        if (explodeSlot < 0 || !selectSlot(mc, player, explodeSlot)) {
            restoreAndReset(mc, player);
            return;
        }
        mc.interactionManager.interactBlock(player, Hand.MAIN_HAND, anchorHit(anchorPos));
        player.swingHand(Hand.MAIN_HAND);
        phase = Phase.WAITING_FOR_EXPLOSION;
        explosionWait = 60;
    }

    private static int findExplosionSlot(ClientPlayerEntity player) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            if (stack.isEmpty() || !stack.isOf(Items.GLOWSTONE)) return slot;
        }
        return -1;
    }

    private static int findHotbarItem(ClientPlayerEntity player, net.minecraft.item.Item item) {
        for (int slot = 0; slot < 9; slot++)
            if (player.getInventory().getStack(slot).isOf(item)) return slot;
        return -1;
    }

    private static boolean selectSlot(MinecraftClient mc, ClientPlayerEntity player, int slot) {
        if (slot < 0 || slot > 8 || mc.getNetworkHandler() == null) return false;
        player.getInventory().setSelectedSlot(slot);
        mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(slot));
        return true;
    }

    private static BlockHitResult anchorHit(BlockPos pos) {
        Vec3d point = pos.toCenterPos();
        return new BlockHitResult(point, Direction.UP, pos, false);
    }

    private static void restoreAndReset(MinecraftClient mc, ClientPlayerEntity player) {
        if (originalSlot >= 0 && player != null
                && player.getInventory().getSelectedSlot() != originalSlot) {
            selectSlot(mc, player, originalSlot);
        }
        reset();
    }
}
