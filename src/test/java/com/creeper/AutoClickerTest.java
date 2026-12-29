package com.creeper;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class AutoClickerTest {
    private static final long TICK = 50_000_000L;

    private static int clicksOver(AutoClickerSettings s, int ticks) {
        ClickScheduler scheduler = new ClickScheduler();
        Random random = new Random(1);
        int total = 0;
        for (int i = 0; i <= ticks; i++) total += scheduler.due(1 + i * TICK, s, random);
        return total;
    }

    @Test
    void fixedCpsAveragesTheSetRate() {
        for (int cps : new int[]{1, 7, 10, 20, 40}) {
            AutoClickerSettings s = new AutoClickerSettings();
            s.fixedCps = cps;
            int clicks = clicksOver(s, 200); // ten seconds
            assertTrue(Math.abs(clicks - cps * 10) <= 1, cps + " gave " + clicks);
        }
    }

    @Test
    void randomIntervalsStayWithinBounds() {
        AutoClickerSettings s = new AutoClickerSettings();
        s.randomCps = true;
        Random random = new Random(2);
        for (int i = 0; i < 1000; i++) {
            long interval = ClickScheduler.intervalNanos(s, random);
            assertTrue(interval >= 83_000_000L && interval <= 125_000_000L);
        }
    }

    @Test
    void boundariesAreClamped() {
        AutoClickerSettings s = new AutoClickerSettings();
        s.fixedCps = 99;
        s.minCps = 30;
        s.maxCps = 2;
        s.sanitize();
        assertEquals(40, s.fixedCps);
        assertEquals(30, s.maxCps);
    }

    @Test
    void lagNeverCausesABurstAndResetStops() {
        AutoClickerSettings s = new AutoClickerSettings();
        s.fixedCps = 40;
        ClickScheduler scheduler = new ClickScheduler();
        Random random = new Random(3);
        scheduler.due(0, s, random);
        assertTrue(scheduler.due(10_000_000_000L, s, random) <= ClickScheduler.MAX_PER_TICK);
        scheduler.reset();
        assertEquals(0, scheduler.due(20_000_000_000L, s, random));
    }

    @Test
    void guiFocusDisableHoldAndMouseRulesBlockClicks() {
        AutoClickerSettings s = new AutoClickerSettings();
        assertTrue(ClickScheduler.allowed(s, true, true, false, true, false, true, true));
        assertFalse(ClickScheduler.allowed(s, false, true, false, true, false, true, true));
        assertFalse(ClickScheduler.allowed(s, true, false, false, true, false, true, true));
        assertFalse(ClickScheduler.allowed(s, true, true, true, true, false, true, true));
        assertFalse(ClickScheduler.allowed(s, true, true, false, false, false, true, true));
        assertFalse(ClickScheduler.allowed(s, true, true, false, true, false, false, true));
        assertFalse(ClickScheduler.allowed(s, true, true, false, true, false, true, false));
        s.holdKey = 70;
        assertFalse(ClickScheduler.allowed(s, true, true, false, true, false, true, true));
        assertTrue(ClickScheduler.allowed(s, true, true, false, true, true, true, true));
    }
}
