package com.creeper;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoCrystalLogicTest {
    @Test
    void acceptsOnlyClearValidPlacementLocations() {
        assertTrue(AutoCrystal.validCrystalPlacementState(true, true, true));
        assertFalse(AutoCrystal.validCrystalPlacementState(false, true, true));
        assertFalse(AutoCrystal.validCrystalPlacementState(true, false, true));
        assertFalse(AutoCrystal.validCrystalPlacementState(true, true, false));
    }

    @Test
    void rejectsDuplicateOrRemovedCrystalInteractions() {
        assertTrue(AutoCrystal.shouldAttackCrystal(true, true, true, false));
        assertFalse(AutoCrystal.shouldAttackCrystal(false, true, true, false));
        assertFalse(AutoCrystal.shouldAttackCrystal(true, false, true, false));
        assertFalse(AutoCrystal.shouldAttackCrystal(true, true, false, false));
        assertFalse(AutoCrystal.shouldAttackCrystal(true, true, true, true));
    }
}
