package com.creeper;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AttackSequenceTest {
    @Test
    void transitionsRequireTheExpectedCurrentPhase() {
        AttackSequence sequence = new AttackSequence();

        assertTrue(sequence.start(AttackSequence.Phase.WAITING_FOR_COOLDOWN, 5));
        assertFalse(sequence.start(AttackSequence.Phase.WAITING_FOR_FOLLOWUP, 5));
        assertFalse(sequence.transition(AttackSequence.Phase.WAITING_FOR_ATTACK_CONFIRMATION,
                AttackSequence.Phase.WAITING_FOR_FOLLOWUP, 5));
        assertEquals(AttackSequence.Phase.WAITING_FOR_COOLDOWN, sequence.phase());
        assertTrue(sequence.transition(AttackSequence.Phase.WAITING_FOR_COOLDOWN,
                AttackSequence.Phase.WAITING_FOR_ATTACK_CONFIRMATION, 3));
        assertEquals(AttackSequence.Phase.WAITING_FOR_ATTACK_CONFIRMATION, sequence.phase());
    }

    @Test
    void timeoutExpiresOnTheConfiguredTickAndResetsTheSequence() {
        AttackSequence sequence = new AttackSequence();
        assertTrue(sequence.start(AttackSequence.Phase.WAITING_FOR_FOLLOWUP, 2));

        assertFalse(sequence.tick());
        assertTrue(sequence.active());
        assertTrue(sequence.tick());
        assertFalse(sequence.active());
        assertEquals(AttackSequence.Phase.IDLE, sequence.phase());
    }

    @Test
    void transitionRestartsThePhaseTimeout() {
        AttackSequence sequence = new AttackSequence();
        sequence.start(AttackSequence.Phase.WAITING_FOR_COOLDOWN, 1);
        assertTrue(sequence.transition(AttackSequence.Phase.WAITING_FOR_COOLDOWN,
                AttackSequence.Phase.WAITING_FOR_FOLLOWUP, 2));

        assertFalse(sequence.tick());
        assertTrue(sequence.tick());
    }
}
