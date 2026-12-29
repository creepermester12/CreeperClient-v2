package com.creeper;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DelayedSwapTest {
    private static class Fake implements BreachSwapFlow.Actions {
        final List<String> log = new ArrayList<>();
        boolean valid = true;

        public boolean select(int slot) { log.add("select " + slot); return true; }
        public boolean holdingBreachMace() { return true; }
        public boolean canStillAttack() { return valid; }
        public void attack() { log.add("attack"); }
    }

    private final DelayedSwap swap = new DelayedSwap();

    @Test
    void attacksOnceAfterTheDelayThenRestores() {
        Fake fake = new Fake();
        assertTrue(swap.start(fake, 0, 4, 2));
        swap.tick();
        assertEquals(List.of("select 4"), fake.log);
        swap.tick();
        swap.tick();
        assertEquals(List.of("select 4", "attack", "select 0"), fake.log);
        assertFalse(swap.active());
    }

    @Test
    void invalidTargetRestoresWithoutAttacking() {
        Fake fake = new Fake();
        swap.start(fake, 0, 4, 1);
        fake.valid = false;
        swap.tick();
        assertEquals(List.of("select 4", "select 0"), fake.log);
    }

    @Test
    void zeroDelayNeverStarts() {
        Fake fake = new Fake();
        assertFalse(swap.start(fake, 0, 4, 0));
        assertTrue(fake.log.isEmpty());
    }
}
