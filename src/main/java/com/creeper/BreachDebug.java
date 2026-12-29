package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/** Temporary on-screen trace of Breach Swap. Not saved to config: it resets on restart. */
public final class BreachDebug {
    public static boolean enabled;
    /** Ticks to hold the mace before attacking. Singleplayer with debug on only; 0 = normal timing. */
    public static int delayTicks;
    static final DelayedSwap delayed = new DelayedSwap();
    static boolean attacking;

    private static final List<String> lines = new ArrayList<>();
    private static long startNanos, startTick, shownAt;

    static boolean delayApplies(MinecraftClient mc) {
        return enabled && delayTicks > 0 && mc.isInSingleplayer();
    }

    static void begin(MinecraftClient mc, int originalSlot, boolean slowed) {
        if (!enabled) return;
        lines.clear();
        startNanos = System.nanoTime();
        startTick = mc.world.getTime();
        lines.add(slowed ? "DELAY TEST: plain mace hit, NOT an attribute swap" : "Normal timing");
        add(mc, "Original weapon: slot " + (originalSlot + 1));
    }

    static void add(MinecraftClient mc, String message) {
        if (!enabled || mc.world == null) return;
        shownAt = System.currentTimeMillis();
        lines.add(String.format("%s  (+%.2f ms, +%d ticks)", message,
                (System.nanoTime() - startNanos) / 1_000_000.0, mc.world.getTime() - startTick));
    }

    static void tick(MinecraftClient mc) {
        if (!delayed.active()) return;
        if (!Module.BREACHSWAP.enabled || mc.currentScreen != null || !mc.isInSingleplayer()) {
            add(mc, "Delayed attack cancelled");
            delayed.cancel();
        } else delayed.tick();
    }

    static void render(DrawContext ctx, MinecraftClient mc) {
        if (!enabled || lines.isEmpty() || System.currentTimeMillis() - shownAt > 10_000) return;
        int y = mc.getWindow().getScaledHeight() / 2 - 40;
        for (String line : lines) {
            ctx.fill(4, y - 2, 10 + mc.textRenderer.getWidth(line), y + 10, 0xB0000000);
            ctx.drawTextWithShadow(mc.textRenderer, line, 7, y, 0xFF55FF55);
            y += 12;
        }
    }
}
