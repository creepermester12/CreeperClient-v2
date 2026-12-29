package com.creeper;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BreachSwapFlowTest {
    private static class Fake implements BreachSwapFlow.Actions {
        final List<String> log = new ArrayList<>();
        boolean mace = true, valid = true;
        int selected = 0;

        public boolean select(int slot) { selected = slot; log.add("select " + slot); return true; }
        public boolean holdingBreachMace() { return mace; }
        public boolean canStillAttack() { return valid; }
        public void attack() { log.add("attack with " + selected); }
    }

    private final BreachSwapFlow flow = new BreachSwapFlow();

    @Test
    void swapsAttacksOnceAndRestoresInOneCall() {
        Fake fake = new Fake();
        assertEquals(BreachSwapFlow.Result.ATTACKED, flow.run(fake, 0, 4, false));
        assertEquals(List.of("select 4", "attack with 4", "select 0"), fake.log);
        assertFalse(flow.running());
    }

    @Test
    void targetOrModuleBecomingInvalidRestoresWithoutAttacking() {
        Fake fake = new Fake();
        fake.valid = false;
        assertEquals(BreachSwapFlow.Result.NOT_ATTACKED, flow.run(fake, 0, 4, false));
        assertEquals(List.of("select 4", "select 0"), fake.log);
    }

    @Test
    void wrongItemInMaceSlotRestoresWithoutAttacking() {
        Fake fake = new Fake();
        fake.mace = false;
        assertEquals(BreachSwapFlow.Result.NOT_ATTACKED, flow.run(fake, 0, 4, false));
        assertEquals(0, fake.selected);
    }

    @Test
    void missingMaceTouchesNothingAndDoesNotBlockTheNextAttack() {
        Fake fake = new Fake();
        assertEquals(BreachSwapFlow.Result.NOT_ATTACKED, flow.run(fake, 0, -1, false));
        assertTrue(fake.log.isEmpty());
        assertEquals(BreachSwapFlow.Result.ATTACKED, flow.run(fake, 0, 4, false));
    }

    @Test
    void doesNothingWhileStunSlamIsActive() {
        Fake fake = new Fake();
        assertEquals(BreachSwapFlow.Result.NOT_ATTACKED, flow.run(fake, 0, 4, true));
        assertTrue(fake.log.isEmpty());
    }

    @Test
    void nestedAttackCannotSendASecondHit() {
        List<BreachSwapFlow.Result> nested = new ArrayList<>();
        Fake fake = new Fake();
        BreachSwapFlow.Actions reentrant = new BreachSwapFlow.Actions() {
            public boolean select(int slot) { return fake.select(slot); }
            public boolean holdingBreachMace() { return true; }
            public boolean canStillAttack() { return true; }
            public void attack() {
                fake.attack();
                nested.add(flow.run(fake, 0, 4, false));
            }
        };
        flow.run(reentrant, 0, 4, false);
        assertEquals(List.of(BreachSwapFlow.Result.BUSY), nested);
        assertEquals(1, fake.log.stream().filter(s -> s.startsWith("attack")).count());
    }

    @Test
    void restoresEvenIfTheAttackThrows() {
        Fake fake = new Fake();
        BreachSwapFlow.Actions failing = new BreachSwapFlow.Actions() {
            public boolean select(int slot) { return fake.select(slot); }
            public boolean holdingBreachMace() { return true; }
            public boolean canStillAttack() { return true; }
            public void attack() { throw new IllegalStateException(); }
        };
        assertThrows(IllegalStateException.class, () -> flow.run(failing, 0, 4, false));
        assertEquals(0, fake.selected);
        assertFalse(flow.running());
    }

    @Test
    void everySwordAndAxeMaterialQualifies() {
        for (String material : new String[]{"wooden", "stone", "copper", "iron", "golden", "diamond", "netherite"}) {
            assertTrue(BreachSwapFlow.isSwapWeapon(material + "_sword"));
            assertTrue(BreachSwapFlow.isSwapWeapon(material + "_axe"));
            assertFalse(BreachSwapFlow.isSwapWeapon(material + "_pickaxe"));
        }
        assertFalse(BreachSwapFlow.isSwapWeapon("mace"));
    }

    @Test
    void everyHotbarSlotPairSwapsAndRestores() {
        for (int original = 0; original < 9; original++) {
            for (int mace = 0; mace < 9; mace++) {
                Fake fake = new Fake();
                BreachSwapFlow.Result result = flow.run(fake, original, mace, false);
                if (original == mace) {
                    assertEquals(BreachSwapFlow.Result.NOT_ATTACKED, result);
                    assertTrue(fake.log.isEmpty());
                } else {
                    assertEquals(BreachSwapFlow.Result.ATTACKED, result);
                    assertEquals(List.of("select " + mace, "attack with " + mace, "select " + original), fake.log);
                }
            }
        }
    }
}
