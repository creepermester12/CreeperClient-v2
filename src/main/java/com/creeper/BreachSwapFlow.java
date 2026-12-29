package com.creeper;

/** Swap, hit once, swap back, all within one call so nothing is left pending between ticks. */
final class BreachSwapFlow {
    interface Actions {
        boolean select(int slot);
        boolean holdingBreachMace();
        boolean canStillAttack();
        void attack();
    }

    enum Result {
        /** Mace hit issued: the original attack must be cancelled. */
        ATTACKED,
        /** A swap is already running: the nested attack is swallowed. */
        BUSY,
        /** Nothing was sent: the normal attack may continue. */
        NOT_ATTACKED
    }

    private boolean running;

    /** Every sword and axe material, by item id. Pickaxes do not match "_axe". */
    static boolean isSwapWeapon(String itemPath) {
        return itemPath.endsWith("_sword") || itemPath.endsWith("_axe");
    }

    boolean running() {
        return running;
    }

    Result run(Actions actions, int originalSlot, int maceSlot, boolean stunSlamActive) {
        if (running) return Result.BUSY;
        if (stunSlamActive || originalSlot < 0 || originalSlot > 8 || maceSlot < 0 || maceSlot > 8
                || originalSlot == maceSlot) return Result.NOT_ATTACKED;
        running = true;
        try {
            if (!actions.select(maceSlot) || !actions.holdingBreachMace() || !actions.canStillAttack())
                return Result.NOT_ATTACKED;
            actions.attack();
            return Result.ATTACKED;
        } finally {
            actions.select(originalSlot);
            running = false;
        }
    }
}
