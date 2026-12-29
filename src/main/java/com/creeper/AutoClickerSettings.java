package com.creeper;

/** Persisted Auto Clicker options. No Minecraft types, so it can be unit tested. */
public final class AutoClickerSettings {
    public static final int MIN_CPS = 1, MAX_CPS = 40, MAX_DELAY_MS = 500;

    public boolean randomCps = false, left = true, right = false;
    public boolean requireMouse = true, weaponsOnly = false, requireFocus = true;
    public int fixedCps = 10, minCps = 8, maxCps = 12, delayMs = 0, randomDelayMs = 0;
    public int holdKey = -1, holdMouse = -1;

    AutoClickerSettings copy() {
        AutoClickerSettings c = new AutoClickerSettings();
        c.randomCps = randomCps; c.left = left; c.right = right;
        c.requireMouse = requireMouse; c.weaponsOnly = weaponsOnly; c.requireFocus = requireFocus;
        c.fixedCps = fixedCps; c.minCps = minCps; c.maxCps = maxCps;
        c.delayMs = delayMs; c.randomDelayMs = randomDelayMs;
        c.holdKey = holdKey; c.holdMouse = holdMouse;
        return c.sanitize();
    }

    AutoClickerSettings sanitize() {
        fixedCps = clamp(fixedCps, MIN_CPS, MAX_CPS);
        minCps = clamp(minCps, MIN_CPS, MAX_CPS);
        maxCps = clamp(maxCps, minCps, MAX_CPS);
        delayMs = clamp(delayMs, 0, MAX_DELAY_MS);
        randomDelayMs = clamp(randomDelayMs, 0, MAX_DELAY_MS);
        return this;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
