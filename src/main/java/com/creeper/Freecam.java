package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class Freecam {
    public static Vec3d pos = Vec3d.ZERO, prev = Vec3d.ZERO;
    public static float yaw, pitch;

    static void set(boolean on) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (on && mc.player == null) { Module.FREECAM.enabled = false; return; }
        if (on) {
            pos = prev = mc.player.getCameraPosVec(1f);
            yaw = mc.player.getYaw(); pitch = mc.player.getPitch();
        }
        mc.chunkCullingEnabled = !on;
    }

    public static void look(double dx, double dy) {
        yaw += (float) (dx * 0.15);
        pitch = MathHelper.clamp(pitch + (float) (dy * 0.15), -90f, 90f);
    }

    static void tick(MinecraftClient mc) {
        prev = pos;
        if (mc.currentScreen != null) return;
        var o = mc.options;
        double f = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
        double s = (o.leftKey.isPressed() ? 1 : 0) - (o.rightKey.isPressed() ? 1 : 0);
        double up = (o.jumpKey.isPressed() ? 1 : 0) - (o.sneakKey.isPressed() ? 1 : 0);
        double speed = o.sprintKey.isPressed() ? 2.0 : 0.7;
        double r = Math.toRadians(yaw);
        pos = pos.add((-Math.sin(r) * f + Math.cos(r) * s) * speed, up * speed, (Math.cos(r) * f + Math.sin(r) * s) * speed);
    }
}
