package com.creeper;

import java.util.random.RandomGenerator;

/** Decides how many clicks are due on a game tick. Runs on the client thread only; no allocations. */
final class ClickScheduler {
    /** 40 CPS at 20 ticks per second. */
    static final int MAX_PER_TICK = 2;
    private static final long MAX_BACKLOG_NANOS = 100_000_000L;
    private long next;
    private boolean armed;

    void reset() {
        armed = false;
    }

    int due(long now, AutoClickerSettings s, RandomGenerator random) {
        if (!armed) {
            // Wait one interval, so starting does not double the player's own first click.
            armed = true;
            next = now + intervalNanos(s, random);
            return 0;
        }
        if (now - next > MAX_BACKLOG_NANOS) next = now; // after a lag spike, never burst
        int clicks = 0;
        while (clicks < MAX_PER_TICK && now - next >= 0) {
            clicks++;
            next += intervalNanos(s, random);
        }
        return clicks;
    }

    static long intervalNanos(AutoClickerSettings s, RandomGenerator random) {
        double cps = s.randomCps && s.maxCps > s.minCps ? random.nextDouble(s.minCps, s.maxCps)
                : s.randomCps ? s.minCps : s.fixedCps;
        double ms = 1000.0 / cps + s.delayMs
                + (s.randomDelayMs > 0 ? random.nextDouble(s.randomDelayMs) : 0);
        return (long) (Math.max(1000.0 / AutoClickerSettings.MAX_CPS, ms) * 1_000_000.0);
    }

    /** All the conditions for clicking with one mouse button. */
    static boolean allowed(AutoClickerSettings s, boolean moduleEnabled, boolean inWorld, boolean screenOpen,
                           boolean focused, boolean holdKeyDown, boolean buttonEnabled, boolean mouseDown) {
        boolean holdAssigned = s.holdKey >= 0 || s.holdMouse >= 0;
        return moduleEnabled && buttonEnabled && inWorld && !screenOpen
                && (focused || !s.requireFocus)
                && (!holdAssigned || holdKeyDown)
                && (!s.requireMouse || mouseDown);
    }
}
