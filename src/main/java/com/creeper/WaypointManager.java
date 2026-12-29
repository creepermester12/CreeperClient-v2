package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import net.minecraft.world.debug.gizmo.TextGizmo;

import java.util.ArrayList;
import java.util.List;

public final class WaypointManager {
    public static final List<Waypoint> ALL = new ArrayList<>();
    private static final int[] COLORS = {
            0xFF55FFAA, 0xFFFF5555, 0xFFFFAA00, 0xFF55AAFF,
            0xFFFFFF55, 0xFFCC77FF, 0xFFFFFFFF, 0xFF55FFFF
    };

    private WaypointManager() {}

    public static final class Waypoint {
        public String name;
        public double x, y, z;
        public String dimension;
        public int color;
        public Boolean visible;
        public Boolean showDistance;

        public Waypoint() {}

        public Waypoint(String name, double x, double y, double z, String dimension, int color) {
            this.name = name;
            this.x = x;
            this.y = y;
            this.z = z;
            this.dimension = dimension;
            this.color = color;
            this.visible = true;
            this.showDistance = true;
        }

        public boolean isVisible() { return visible == null || visible; }
        public boolean showsDistance() { return showDistance == null || showDistance; }
    }

    public static void add(MinecraftClient mc, String name) {
        var player = mc.player;
        var world = mc.world;
        if (player == null || world == null || name == null || name.isBlank()) return;
        ALL.add(new Waypoint(name.trim(), player.getX(), player.getY(), player.getZ(),
                world.getRegistryKey().getValue().toString(), 0xFF55FFAA));
        Config.save();
    }

    public static void rename(int index, String name) {
        if (index < 0 || index >= ALL.size() || name == null || name.isBlank()) return;
        ALL.get(index).name = name.trim();
        Config.save();
    }

    public static void cycleColor(int index) {
        if (index < 0 || index >= ALL.size()) return;
        Waypoint point = ALL.get(index);
        int current = 0;
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == point.color) { current = i; break; }
        point.color = COLORS[(current + 1) % COLORS.length];
        Config.save();
    }

    public static void toggleVisibility(int index) {
        if (index < 0 || index >= ALL.size()) return;
        Waypoint point = ALL.get(index);
        point.visible = !point.isVisible();
        Config.save();
    }

    public static void toggleDistance(int index) {
        if (index < 0 || index >= ALL.size()) return;
        Waypoint point = ALL.get(index);
        point.showDistance = !point.showsDistance();
        Config.save();
    }

    public static void resetAppearance() {
        for (Waypoint point : ALL) {
            point.color = COLORS[0];
            point.visible = true;
            point.showDistance = true;
        }
        Config.save();
    }

    public static void remove(int index) {
        if (index < 0 || index >= ALL.size()) return;
        ALL.remove(index);
        Config.save();
    }

    static void render(MinecraftClient mc) {
        if (!Module.WAYPOINTS.enabled || mc.player == null || mc.world == null) return;
        String dimension = mc.world.getRegistryKey().getValue().toString();
        Vec3d playerPos = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        for (Waypoint waypoint : ALL) {
            if (waypoint == null || !waypoint.isVisible() || waypoint.dimension == null) continue;
            if (!dimension.equals(waypoint.dimension)) continue;
            Vec3d pos = new Vec3d(waypoint.x, waypoint.y, waypoint.z);
            float distance = (float) playerPos.distanceTo(pos);
            DrawStyle style = DrawStyle.filledAndStroked(waypoint.color, 1.5f,
                    (waypoint.color & 0x00FFFFFF) | 0x30000000);
            GizmoDrawing.box(new Box(pos.x - 0.35, pos.y, pos.z - 0.35,
                    pos.x + 0.35, pos.y + 1.6, pos.z + 0.35), style).ignoreOcclusion();
            String label = waypoint.name == null ? "Waypoint" : waypoint.name;
            if (waypoint.showsDistance()) label += " | " + Math.round(distance) + "m";
            GizmoDrawing.text(label,
                    pos.add(0, 1.9, 0), TextGizmo.Style.centered(waypoint.color).scaled(0.8f)).ignoreOcclusion();
        }
    }
}
