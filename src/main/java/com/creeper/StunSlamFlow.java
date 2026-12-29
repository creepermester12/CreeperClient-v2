package com.creeper;

final class StunSlamFlow {
    static final int MAX_SEQUENCE_TICKS = 60;

    enum Action {
        NONE,
        ATTACK_MACE,
        RESTORE_SLOT,
        CANCEL,
        TIMEOUT
    }

    private final AttackSequence sequence = new AttackSequence();
    private int swapBackTicksRemaining;
    private int maceHitDelayTicksRemaining;
    private int configuredSwapBackTicks;
    private boolean hitDelayInitialized;

    boolean start() {
        swapBackTicksRemaining = 0;
        maceHitDelayTicksRemaining = 0;
        configuredSwapBackTicks = 2;
        hitDelayInitialized = false;
        return sequence.start(AttackSequence.Phase.WAITING_FOR_ATTACK_CONFIRMATION, MAX_SEQUENCE_TICKS);
    }

    AttackSequence.Phase phase() {
        return sequence.phase();
    }

    boolean active() {
        return sequence.active();
    }

    boolean confirmAxeAttack() {
        return sequence.transition(AttackSequence.Phase.WAITING_FOR_ATTACK_CONFIRMATION,
                AttackSequence.Phase.WAITING_FOR_MACE_SELECTION, MAX_SEQUENCE_TICKS);
    }

    boolean confirmMaceSelected(int selectedSlot, int maceSlot, boolean selectedStackIsMace) {
        if (selectedSlot != maceSlot || maceSlot < 0 || maceSlot > 8 || !selectedStackIsMace)
            return false;
        return sequence.transition(AttackSequence.Phase.WAITING_FOR_MACE_SELECTION,
                AttackSequence.Phase.WAITING_FOR_FOLLOWUP, MAX_SEQUENCE_TICKS);
    }

    static int ticksForMilliseconds(int milliseconds) {
        int bounded = Math.max(50, Math.min(1000, milliseconds));
        return (bounded + 49) / 50;
    }

    static int ticksForOptionalDelay(int milliseconds) {
        int bounded = Math.max(0, Math.min(500, milliseconds));
        return (bounded + 49) / 50;
    }

    static int legacyTicksToMilliseconds(int ticks) {
        return Math.max(1, Math.min(20, ticks)) * 50;
    }

    Action advance(boolean targetValid, boolean playerValid, boolean falling,
                   int swapBackDelayTicks) {
        return advance(targetValid, playerValid, falling, 0, swapBackDelayTicks);
    }

    Action advance(boolean targetValid, boolean playerValid, boolean falling,
                   int maceHitDelayTicks, int swapBackDelayTicks) {
        if (!sequence.active()) return Action.NONE;
        if (!playerValid || (sequence.phase() != AttackSequence.Phase.WAITING_FOR_SWAP_BACK && !targetValid))
            return cancel();
        if (sequence.tick()) return finish(Action.TIMEOUT);

        if (sequence.phase() == AttackSequence.Phase.WAITING_FOR_ATTACK_CONFIRMATION
                || sequence.phase() == AttackSequence.Phase.WAITING_FOR_MACE_SELECTION)
            return cancel();

        if (sequence.phase() == AttackSequence.Phase.WAITING_FOR_FOLLOWUP) {
            if (!falling) return cancel();
            if (!hitDelayInitialized) {
                hitDelayInitialized = true;
                maceHitDelayTicksRemaining = Math.max(0, Math.min(10, maceHitDelayTicks));
                configuredSwapBackTicks = Math.max(2, Math.min(20, swapBackDelayTicks));
            }
            if (maceHitDelayTicksRemaining > 0) {
                maceHitDelayTicksRemaining--;
                return Action.NONE;
            }
            int swapBackTimeout = Math.max(MAX_SEQUENCE_TICKS, configuredSwapBackTicks + 1);
            if (!sequence.transition(AttackSequence.Phase.WAITING_FOR_FOLLOWUP,
                    AttackSequence.Phase.WAITING_FOR_SWAP_BACK, swapBackTimeout))
                return cancel();
            swapBackTicksRemaining = configuredSwapBackTicks;
            return Action.ATTACK_MACE;
        }

        if (sequence.phase() == AttackSequence.Phase.WAITING_FOR_SWAP_BACK) {
            if (--swapBackTicksRemaining <= 0) return finish(Action.RESTORE_SLOT);
        }
        return Action.NONE;
    }

    void reset() {
        sequence.reset();
        swapBackTicksRemaining = 0;
        maceHitDelayTicksRemaining = 0;
        configuredSwapBackTicks = 2;
        hitDelayInitialized = false;
    }

    private Action cancel() {
        return finish(Action.CANCEL);
    }

    private Action finish(Action action) {
        reset();
        return action;
    }
}
