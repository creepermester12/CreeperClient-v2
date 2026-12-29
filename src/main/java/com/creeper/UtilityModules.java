package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.CraftingScreen;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.screen.CraftingScreenHandler;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.HopperScreenHandler;
import net.minecraft.screen.ShulkerBoxScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import java.util.List;

public final class UtilityModules {
    private static int armorDelay, chestDelay, craftDelay;
    private static boolean deathCaptured;

    private UtilityModules() {}

    public static void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            reset();
            return;
        }
        var player = client.player;
        armorManager(client, player);
        chestStealer(client, player);
        autoCraft(client, player);
        deathCoordinates(client, player);
    }

    private static void armorManager(MinecraftClient client, net.minecraft.entity.player.PlayerEntity player) {
        if (!Module.ARMORMANAGER.enabled) {
            armorDelay = 0;
            return;
        }
        if (armorDelay > 0) armorDelay--;
        if (armorDelay > 0 || client.currentScreen != null || client.interactionManager == null
                || player.currentScreenHandler != player.playerScreenHandler) return;

        for (int inventoryIndex = 0; inventoryIndex < 36; inventoryIndex++) {
            ItemStack stack = player.getInventory().getStack(inventoryIndex);
            var equippable = stack.get(DataComponentTypes.EQUIPPABLE);
            if (equippable == null || stack.isEmpty() || !durabilityAllowed(stack)) continue;
            EquipmentSlot equipmentSlot = equippable.slot();
            if (!isArmorSlot(equipmentSlot) || !player.getEquippedStack(equipmentSlot).isEmpty()) continue;
            int handlerSlot = inventoryIndex < 9 ? inventoryIndex + 36 : inventoryIndex;
            client.interactionManager.clickSlot(player.playerScreenHandler.syncId, handlerSlot, 0,
                    SlotActionType.QUICK_MOVE, player);
            armorDelay = Config.armorManagerDelay;
            return;
        }
    }

    private static boolean durabilityAllowed(ItemStack stack) {
        if (!stack.isDamageable()) return true;
        int remaining = 100 - Math.round(stack.getDamage() * 100f / stack.getMaxDamage());
        return remaining >= Config.armorManagerMinDurability;
    }

    private static boolean isArmorSlot(EquipmentSlot slot) {
        return slot == EquipmentSlot.HEAD || slot == EquipmentSlot.CHEST
                || slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET;
    }

    private static void chestStealer(MinecraftClient client, net.minecraft.entity.player.PlayerEntity player) {
        if (!Module.CHESTSTEALER.enabled) {
            chestDelay = 0;
            return;
        }
        if (chestDelay > 0) chestDelay--;
        if (chestDelay > 0 || client.interactionManager == null
                || player.currentScreenHandler == player.playerScreenHandler
                || !(client.currentScreen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen<?>)
                || !(player.currentScreenHandler instanceof GenericContainerScreenHandler
                || player.currentScreenHandler instanceof ShulkerBoxScreenHandler
                || player.currentScreenHandler instanceof HopperScreenHandler)) return;

        for (var slot : player.currentScreenHandler.slots) {
            if (slot.inventory == player.getInventory() || !slot.hasStack()
                    || !slot.canTakeItems(player) || !shouldTake(slot.getStack())) continue;
            client.interactionManager.clickSlot(player.currentScreenHandler.syncId, slot.id, 0,
                    SlotActionType.QUICK_MOVE, player);
            chestDelay = Config.chestStealerDelay;
            return;
        }
    }

    private static boolean shouldTake(ItemStack stack) {
        if (!Config.chestStealerValuablesOnly) return true;
        String path = net.minecraft.registry.Registries.ITEM.getId(stack.getItem()).getPath();
        return List.of("diamond", "emerald", "netherite_ingot", "netherite_scrap",
                "gold_ingot", "iron_ingot", "ancient_debris", "totem_of_undying",
                "enchanted_golden_apple", "golden_apple").contains(path);
    }

    private static void autoCraft(MinecraftClient client, net.minecraft.entity.player.PlayerEntity player) {
        if (!Module.AUTOCRAFT.enabled) {
            craftDelay = 0;
            return;
        }
        if (craftDelay > 0) craftDelay--;
        if (craftDelay > 0 || client.interactionManager == null
                || !(client.currentScreen instanceof CraftingScreen)
                || !(player.currentScreenHandler instanceof CraftingScreenHandler handler)
                || !player.currentScreenHandler.getCursorStack().isEmpty()
                || !handler.getOutputSlot().hasStack()) return;
        client.interactionManager.clickSlot(handler.syncId, handler.getOutputSlot().id, 0,
                SlotActionType.PICKUP, player);
        craftDelay = Config.autoCraftDelay;
    }

    private static void deathCoordinates(MinecraftClient client, net.minecraft.entity.player.PlayerEntity player) {
        if (!Module.DEATHCOORDS.enabled) {
            deathCaptured = false;
            return;
        }
        if (player.getHealth() > 0) {
            deathCaptured = false;
            return;
        }
        if (deathCaptured) return;
        var pos = player.getBlockPos();
        Config.deathCoordinates.add(new DeathCoordinates.Marker(
                client.world.getRegistryKey().getValue().toString(), pos.getX(), pos.getY(), pos.getZ(),
                System.currentTimeMillis()));
        while (Config.deathCoordinates.size() > 32) Config.deathCoordinates.removeFirst();
        Config.save();
        NotificationManager.add("Death coordinates saved: " + pos.getX() + " " + pos.getY() + " " + pos.getZ(),
                Module.DEATHCOORDS.color);
        deathCaptured = true;
    }

    public static void reset() {
        armorDelay = chestDelay = craftDelay = 0;
        deathCaptured = false;
    }

    public static ItemStack previewStack(MinecraftClient client) {
        if (client.player == null) return ItemStack.EMPTY;
        ItemStack main = client.player.getMainHandStack();
        return main.isOf(Items.SHULKER_BOX) || main.getItem() instanceof net.minecraft.item.BlockItem
                && net.minecraft.block.Block.getBlockFromItem(main.getItem()) instanceof net.minecraft.block.ShulkerBoxBlock
                ? main : client.player.getOffHandStack();
    }
}
