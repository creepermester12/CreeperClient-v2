package com.creeper;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoTotemSlotMapperTest {
    @Test
    void mapsHotbarAndMainInventorySlotsToPlayerHandlerSlots() {
        assertEquals(36, AutoTotemSlotMapper.inventorySlotToHandlerSlot(0));
        assertEquals(44, AutoTotemSlotMapper.inventorySlotToHandlerSlot(8));
        assertEquals(9, AutoTotemSlotMapper.inventorySlotToHandlerSlot(9));
        assertEquals(35, AutoTotemSlotMapper.inventorySlotToHandlerSlot(35));
    }

    @Test
    void keepsOffhandInventoryIndexSeparateFromSwapButton() {
        assertEquals(40, AutoTotemSlotMapper.OFFHAND_INVENTORY_INDEX);
        assertEquals(40, AutoTotemSlotMapper.OFFHAND_SWAP_BUTTON);
        assertTrue(AutoTotemSlotMapper.isOffhandInventoryIndex(40));
        assertFalse(AutoTotemSlotMapper.isOffhandInventoryIndex(45));
    }

    @Test
    void findsTotemInHotbar() {
        assertEquals(3, AutoTotemSlotMapper.findTotemInventorySlot(slot -> slot == 3));
    }

    @Test
    void findsTotemInMainInventory() {
        assertEquals(24, AutoTotemSlotMapper.findTotemInventorySlot(slot -> slot == 24));
    }

    @Test
    void returnsNoTotemWhenInventoryIsEmpty() {
        assertEquals(-1, AutoTotemSlotMapper.findTotemInventorySlot(slot -> false));
    }
}
