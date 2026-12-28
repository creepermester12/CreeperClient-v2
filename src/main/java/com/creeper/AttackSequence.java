package com.creeper;

final class AttackSequence {
    enum Phase {
        IDLE,
        WAITING_FOR_COOLDOWN,
        WAITING_FOR_ATTACK_CONFIRMATION,
        WAITING_FOR_MACE_SELECTION,
        WAITING_FOR_FOLLOWUP,
        WAITING_FOR_SWAP_BACK
    }

    private Phase phase = Phase.IDLE;
    private int ticksRemaining;

    boolean start(Phase initialPhase, int timeoutTicks) {
        if (phase != Phase.IDLE || initialPhase == Phase.IDLE || timeoutTicks < 1) return false;
        phase = initialPhase;
        ticksRemaining = timeoutTicks;
        return true;
    }

    boolean transition(Phase expectedPhase, Phase nextPhase, int timeoutTicks) {
        if (phase != expectedPhase || nextPhase == Phase.IDLE || timeoutTicks < 1) return false;
        phase = nextPhase;
        ticksRemaining = timeoutTicks;
        return true;
    }

    boolean tick() {
        if (phase == Phase.IDLE) return false;
        if (--ticksRemaining > 0) return false;
        reset();
        return true;
    }

    Phase phase() {
        return phase;
    }

    boolean active() {
        return phase != Phase.IDLE;
    }

    void reset() {
        phase = Phase.IDLE;
        ticksRemaining = 0;
    }
}
