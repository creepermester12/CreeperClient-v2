package com.creeper;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.VehicleInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.*;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import net.minecraft.world.debug.gizmo.TextGizmo;
import java.util.*;

public class Esp {
    private static final Map<Long, List<BlockPos>> found = new HashMap<>();
    private static List<BlockPos> nearest = List.of();
    private static int cursor, timer;

    public static void reset() { found.clear(); nearest = List.of(); cursor = 0; }

    /** Scans a few chunks each tick so the game doesn't stutter. */
    static void tick(MinecraftClient mc) {
        if (!Module.BLOCKESP.enabled) return;
        int r = mc.options.getViewDistance().getValue(), side = r * 2 + 1;
        ChunkPos center = mc.player.getChunkPos();
        for (int i = 0; i < 8; i++, cursor++) {
            int n = Math.floorMod(cursor, side * side);
            scan(mc, center.x - r + n % side, center.z - r + n / side);
        }
        if (++timer % 10 != 0) return;
        found.keySet().removeIf(k -> Math.abs(ChunkPos.getPackedX(k) - center.x) > r || Math.abs(ChunkPos.getPackedZ(k) - center.z) > r);
        BlockPos me = mc.player.getBlockPos();
        nearest = found.values().stream().flatMap(List::stream)
                .sorted(Comparator.comparingDouble((BlockPos p) -> p.getSquaredDistance(me))).limit(1500).toList();
    }

    private static void scan(MinecraftClient mc, int cx, int cz) {
        WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cx, cz);
        if (chunk == null) return;
        List<BlockPos> list = new ArrayList<>();
        ChunkSection[] sections = chunk.getSectionArray();
        for (int i = 0; i < sections.length && list.size() < 512; i++) {
            ChunkSection s = sections[i];
            if (s.isEmpty() || !s.hasAny(Esp::wanted)) continue;
            int baseY = (mc.world.getBottomSectionCoord() + i) * 16;
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++)
                if (list.size() < 512 && wanted(s.getBlockState(x, y, z)))
                    list.add(new BlockPos(cx * 16 + x, baseY + y, cz * 16 + z));
        }
        found.put(ChunkPos.toLong(cx, cz), list);
    }

    private static boolean wanted(BlockState s) {
        return !s.isAir() && Config.blocks.contains(Registries.BLOCK.getId(s.getBlock()).toString());
    }

    private static void box(Box b, int color) {
        DrawStyle style = DrawStyle.filledAndStroked(color, 2f, (color & 0x00FFFFFF) | 0x30000000);
        GizmoDrawing.box(b, style).ignoreOcclusion();
    }

    private static void label(String text, Vec3d pos, int color, float scale) {
        GizmoDrawing.text(text, pos, TextGizmo.Style.centered(color).scaled(scale)).ignoreOcclusion();
    }

    static void render(MinecraftClient mc) {
        if (mc.world == null || mc.player == null) return;
        WaypointManager.render(mc);
        boolean players = Module.PLAYERESP.enabled || Module.TRACERS.enabled || Module.NAMETAGS.enabled;
        boolean items = Module.ITEMESP.enabled;
        boolean vehicles = Module.STORAGEESP.enabled;
        float tp = mc.getRenderTickCounter().getTickProgress(false);
        boolean free = Module.FREECAM.enabled;
        Vec3d eye = free ? Freecam.prev.lerp(Freecam.pos, tp) : mc.player.getCameraPosVec(tp);
        Vec3d dir = free ? Vec3d.fromPolar(Freecam.pitch, Freecam.yaw) : mc.player.getRotationVec(tp);

        if (players || items || vehicles) for (Entity e : mc.world.getEntities()) {
            Vec3d at = e.getLerpedPos(tp);
            Box b = e.getBoundingBox().offset(at.subtract(e.getEntityPos()));
            if (players && e instanceof PlayerEntity p && (p != mc.player || free)) {
                boolean friend = FriendsManager.isFriend(p);
                if (Module.PLAYERESP.enabled && (!friend || Config.playerEspShowFriends))
                    box(b, friend ? 0xFF55FF77 : Module.PLAYERESP.color);
                if (Module.TRACERS.enabled && p != mc.player && (!friend || Config.tracersShowFriends))
                    GizmoDrawing.line(eye.add(dir), b.getCenter(),
                            friend ? 0xFF55FF77 : Module.TRACERS.color, 1.5f).ignoreOcclusion();
                if (Module.NAMETAGS.enabled && (!friend || Config.nametagsShowFriends)) {
                    String name = p == mc.player && Module.NAMEPROTECT.enabled
                            ? Config.fakeName : p.getGameProfile().name();
                    if (friend) name += " [Friend]";
                    String held = p.getMainHandStack().isEmpty() ? "" : " | " + p.getMainHandStack().getName().getString();
                    float scale = (float) Math.max(0.5, eye.distanceTo(at) / 20);
                    label(name + " | " + Math.round(p.getHealth() + p.getAbsorptionAmount()) + " HP | "
                            + Math.round(mc.player.distanceTo(p)) + "m" + held,
                            at.add(0, p.getHeight() + 0.9, 0), friend ? 0xFF55FF77 : 0xFFFFFF55, scale);
                }
            } else if (items && e instanceof ItemEntity item) {
                box(b, Module.ITEMESP.color);
                label(item.getStack().getCount() + "x " + item.getStack().getName().getString(), at.add(0, 0.7, 0), Module.ITEMESP.color, 0.5f);
            } else if (vehicles && e instanceof VehicleInventory) {
                box(b, 0xFFFFFFFF);
            }
        }

        if (Module.STORAGEESP.enabled) {
            ChunkPos c = mc.player.getChunkPos();
            int r = mc.options.getViewDistance().getValue();
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(c.x + x, c.z + z);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof Inventory || be instanceof EnderChestBlockEntity)
                        box(new Box(be.getPos()).contract(0.06), storageColor(be));
                }
            }
        }

        if (Module.BLOCKESP.enabled)
            for (BlockPos p : nearest) {
                BlockState s = mc.world.getBlockState(p);
                if (wanted(s)) box(new Box(p), 0xFF000000 | brighten(s.getMapColor(mc.world, p).color));
            }
    }

    private static int brighten(int c) { return c == 0 ? 0xFFFFFF : c; }

    private static int storageColor(BlockEntity be) {
        if (be instanceof EnderChestBlockEntity) return 0xFFAA00FF;
        if (be instanceof ShulkerBoxBlockEntity) return 0xFFFF55FF;
        if (be instanceof TrappedChestBlockEntity) return 0xFFFF3333;
        if (be instanceof ChestBlockEntity) return 0xFFFFAA00;
        if (be instanceof BarrelBlockEntity) return 0xFFC08040;
        if (be instanceof HopperBlockEntity || be instanceof DispenserBlockEntity) return 0xFFAAAAAA;
        if (be instanceof AbstractFurnaceBlockEntity) return 0xFFFF7733;
        return 0xFF55AAFF; // brewing stand, crafter, shelf, bookshelf, pot...
    }
}
