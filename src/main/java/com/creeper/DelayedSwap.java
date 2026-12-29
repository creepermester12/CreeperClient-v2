package com.creeper;

/** Singleplayer debugging only: holds the mace for a few ticks before attacking. */
final class DelayedSwap {
    private BreachSwapFlow.Actions actions;
    private int originalSlot, ticksLeft;

    boolean active() {
        return actions != null;
    }

    boolean start(BreachSwapFlow.Actions next, int original, int mace, int ticks) {
        if (active() || ticks <= 0) return false;
        if (!next.select(mace) || !next.holdingBreachMace()) {
            next.select(original);
            return false;
        }
        actions = next;
        originalSlot = original;
        ticksLeft = ticks;
        return true;
    }

    void tick() {
        if (!active() || --ticksLeft > 0) return;
        try {
            if (actions.holdingBreachMace() && actions.canStillAttack()) actions.attack();
        } finally {
            cancel();
        }
    }

    /** Restores the original slot and forgets the pending attack. */
    void cancel() {
        BreachSwapFlow.Actions current = actions;
        actions = null;
        if (current != null) current.select(originalSlot);
    }

    void forget() {
        actions = null;
    }
}
