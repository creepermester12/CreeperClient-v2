package com.creeper;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StunSlamFlowTest {
    @Test
    void onlyAConfirmedAxeAttackSelectsTheMace() {
        StunSlamFlow flow = new StunSlamFlow();
        assertTrue(flow.start());
        assertEquals(AttackSequence.Phase.WAITING_FOR_ATTACK_CONFIRMATION, flow.phase());
        assertTrue(flow.confirmAxeAttack());
        assertEquals(AttackSequence.Phase.WAITING_FOR_MACE_SELECTION, flow.phase());

        assertFalse(flow.confirmMaceSelected(2, 4, true));
        assertFalse(flow.confirmMaceSelected(4, 4, false));
        assertTrue(flow.confirmMaceSelected(4, 4, true));
        assertEquals(AttackSequence.Phase.WAITING_FOR_FOLLOWUP, flow.phase());
    }

    @Test
    void unconfirmedVanillaAttackCancelsAtTheEndOfTheTick() {
        StunSlamFlow flow = new StunSlamFlow();
        assertTrue(flow.start());

        assertEquals(StunSlamFlow.Action.CANCEL,
                advance(flow, true, true, true, 2));
        assertFalse(flow.active());
    }

    @Test
    void followupAttacksImmediatelyAndOnlyOnce() {
        StunSlamFlow flow = startedWithMaceSelected();

        assertEquals(StunSlamFlow.Action.ATTACK_MACE, advance(flow, true, true, true, 5));
        assertEquals(StunSlamFlow.Action.NONE, advance(flow, true, true, true, 5));
    }

    @Test
    void restoresTheSlotAfterTheConfiguredTickDelayAndDoesNotRepeatTheAttack() {
        StunSlamFlow flow = startedWithMaceSelected();
        assertEquals(StunSlamFlow.Action.ATTACK_MACE,
                advance(flow, true, true, true, 2));
        assertEquals(StunSlamFlow.Action.NONE,
                advance(flow, true, true, true, 2));
        assertEquals(StunSlamFlow.Action.RESTORE_SLOT,
                advance(flow, true, true, true, 2));
        assertFalse(flow.active());
        assertEquals(StunSlamFlow.Action.NONE,
                advance(flow, true, true, true, 2));
    }

    @Test
    void invalidTargetsCancelWithoutAFollowup() {
        StunSlamFlow flow = startedWithMaceSelected();

        assertEquals(StunSlamFlow.Action.CANCEL,
                advance(flow, false, true, true, 2));
        assertFalse(flow.active());
    }

    @Test
    void targetDisappearingAfterFollowupDoesNotSkipDelayedSlotRestoration() {
        StunSlamFlow flow = startedWithMaceSelected();
        assertEquals(StunSlamFlow.Action.ATTACK_MACE,
                advance(flow, true, true, true, 2));
        assertEquals(StunSlamFlow.Action.NONE,
                advance(flow, false, true, false, 2));
        assertEquals(StunSlamFlow.Action.RESTORE_SLOT,
                advance(flow, false, true, false, 2));
    }

    @Test
    void swapBackMillisecondsRoundUpToClientTicks() {
        assertEquals(1, StunSlamFlow.ticksForMilliseconds(50));
        assertEquals(3, StunSlamFlow.ticksForMilliseconds(150));
        assertEquals(20, StunSlamFlow.ticksForMilliseconds(1000));
    }

    @Test
    void oldSchemaEightTickDelayMigratesToMilliseconds() {
        assertEquals(150, StunSlamFlow.legacyTicksToMilliseconds(3));
        assertEquals(50, StunSlamFlow.legacyTicksToMilliseconds(0));
        assertEquals(1000, StunSlamFlow.legacyTicksToMilliseconds(100));
    }


    @Test
    void maceHitDelayWaitsBeforeAttackingAndSwapBackHasAtLeastTwoTicks() {
        StunSlamFlow flow = startedWithMaceSelected();
        assertEquals(StunSlamFlow.Action.NONE, flow.advance(true, true, true, 2, 1));
        assertEquals(StunSlamFlow.Action.NONE, flow.advance(true, true, true, 2, 1));
        assertEquals(StunSlamFlow.Action.ATTACK_MACE, flow.advance(true, true, true, 2, 1));
        assertEquals(StunSlamFlow.Action.NONE, flow.advance(true, true, true, 2, 1));
        assertEquals(StunSlamFlow.Action.RESTORE_SLOT, flow.advance(true, true, true, 2, 1));
    }

    @Test
    void optionalHitDelayRoundsUpAndIsBounded() {
        assertEquals(0, StunSlamFlow.ticksForOptionalDelay(0));
        assertEquals(1, StunSlamFlow.ticksForOptionalDelay(1));
        assertEquals(1, StunSlamFlow.ticksForOptionalDelay(50));
        assertEquals(2, StunSlamFlow.ticksForOptionalDelay(51));
        assertEquals(10, StunSlamFlow.ticksForOptionalDelay(500));
        assertEquals(10, StunSlamFlow.ticksForOptionalDelay(900));
    }

    private static StunSlamFlow startedWithMaceSelected() {
        StunSlamFlow flow = new StunSlamFlow();
        assertTrue(flow.start());
        assertTrue(flow.confirmAxeAttack());
        assertTrue(flow.confirmMaceSelected(4, 4, true));
        return flow;
    }

    private static StunSlamFlow.Action advance(StunSlamFlow flow, boolean targetValid,
                                               boolean playerValid, boolean falling,
                                               int swapBackDelayTicks) {
        return flow.advance(targetValid, playerValid, falling, swapBackDelayTicks);
    }
}
