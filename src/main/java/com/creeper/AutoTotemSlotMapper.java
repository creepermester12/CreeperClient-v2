package com.creeper;

import java.util.function.IntPredicate;

final class AutoTotemSlotMapper {
    static final int OFFHAND_SWAP_BUTTON = 40;
    static final int OFFHAND_INVENTORY_INDEX = 40;

    private AutoTotemSlotMapper() {}

    static int findTotemInventorySlot(IntPredicate isTotem) {
        for (int slot = 0; slot < 36; slot++)
            if (isTotem.test(slot)) return slot;
        return -1;
    }

    static int inventorySlotToHandlerSlot(int inventorySlot) {
        if (inventorySlot < 0 || inventorySlot >= 36)
            throw new IllegalArgumentException("Inventory slot must be in 0-35");
        return inventorySlot < 9 ? inventorySlot + 36 : inventorySlot;
    }

    static boolean isOffhandInventoryIndex(int inventorySlot) {
        return inventorySlot == OFFHAND_INVENTORY_INDEX;
    }
}
