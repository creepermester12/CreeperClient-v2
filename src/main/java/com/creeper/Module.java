package com.creeper;

import net.minecraft.item.Item;
import net.minecraft.item.Items;
import java.util.List;

public class Module {
    public enum Category {
        COMBAT("Combat", Items.DIAMOND_SWORD, "nether_bricks"),
        MOVEMENT("Movement", Items.FEATHER, "moss_block"),
        RENDER("Render", Items.ENDER_EYE, "amethyst_block"),
        PLAYER("Player", Items.PLAYER_HEAD, "moss_block"),
        WORLD("World", Items.COMPASS, "stone_bricks"),
        MISC("Misc", Items.CRAFTING_TABLE, "deepslate_tiles");
        public final String title; public final Item icon; public final String texture;
        Category(String t, Item i, String tex) { title = t; icon = i; texture = tex; }
    }

    public final String name, desc; public final Category cat; public final Item icon; public final int color;
    public boolean enabled, favorite; public int key = -1;

    Module(String name, String desc, Category cat, Item icon, int color) {
        this.name = name; this.desc = desc; this.cat = cat; this.icon = icon; this.color = color;
    }

    public static final Module TRIGGER = new Module("Triggerbot", "Automatically attacks your crosshair target", Category.COMBAT, Items.NETHERITE_SWORD, 0xFFFF5555);
    public static final Module AUTOCLICKER = new Module("AutoClicker", "Configurable left and right auto clicks", Category.COMBAT, Items.STONE_BUTTON, 0xFF66FF99);
    public static final Module AUTOTOOL = new Module("AutoTool", "Picks the best tool", Category.COMBAT, Items.DIAMOND_PICKAXE, 0xFF55DDFF);
    public static final Module AUTOTOTEM = new Module("AutoTotem", "Equips a totem in your offhand at low health", Category.COMBAT, Items.TOTEM_OF_UNDYING, 0xFFFFAA33);
    public static final Module AIMASSIST = new Module("AimAssist", "Smoothly aims at visible living targets", Category.COMBAT, Items.SPYGLASS, 0xFFFF7777);
    public static final Module AUTOSHIELD = new Module("AutoShield", "Raise an offhand shield against nearby attackers", Category.COMBAT, Items.SHIELD, 0xFF77AAFF);
    public static final Module AUTOPOTION = new Module("AutoPotion", "Use configured healing and buff potions", Category.COMBAT, Items.SPLASH_POTION, 0xFFCC77FF);
    public static final Module AUTOCRYSTAL = new Module("AutoCrystal", "Place and break crystals with damage limits", Category.COMBAT, Items.END_CRYSTAL, 0xFFFF66CC);
    public static final Module ANCHORMACRO = new Module("Anchor Macro", "Charge and explode a newly placed respawn anchor", Category.COMBAT, Items.RESPAWN_ANCHOR, 0xFFFF7A33);
    public static final Module CRYSTALOPTIMIZER = new Module("Crystal Optimizer", "Reduce crystal interaction delays and duplicate actions", Category.COMBAT, Items.END_CRYSTAL, 0xFFDD88FF);
    public static final Module STUNSLAM = new Module("Stun Slam", "Follow a vanilla axe attack with a timed falling mace strike", Category.COMBAT, Items.MACE, 0xFFFF7744);
    public static final Module BREACHSWAP = new Module("Breach Swap", "Use a Breach mace for a crosshair attack", Category.COMBAT, Items.MACE, 0xFFFF5555);
    public static final Module MACETRIGGER = new Module("Mace Triggerbot", "Automatically attacks nearby players with a mace or a Stun Slam axe setup", Category.COMBAT, Items.MACE, 0xFFFF7744);
    public static final Module WTAP = new Module("W-Tap", "Briefly release forward movement after successful melee hits", Category.COMBAT, Items.LEATHER_BOOTS, 0xFFFFAA55);
    public static final Module SAFEANCHOR = new Module("Safe Anchor", "Protectively place Glowstone before activating a Respawn Anchor", Category.COMBAT, Items.GLOWSTONE, 0xFFFFAA55);
    public static final Module PEARLCATCH = new Module("Pearl Catch", "Follow an ender pearl with a timed wind charge", Category.MOVEMENT, Items.WIND_CHARGE, 0xFF55CCFF);
    public static final Module LUNGESWAP = new Module("Lunge Swap", "Swap to a Lunge spear for a vanilla cooldown-respecting strike", Category.MOVEMENT, Items.TRIDENT, 0xFFAA88FF);
    public static final Module GUI = new Module("gui", "Show active cheats on screen", Category.RENDER, Items.PAINTING, 0xFF55FF55);
    public static final Module PLAYERESP = new Module("PlayerESP", "See players through walls", Category.RENDER, Items.SPYGLASS, 0xFFFF4444);
    public static final Module NAMETAGS = new Module("Nametags", "Health, distance, item", Category.RENDER, Items.NAME_TAG, 0xFFFFFF55);
    public static final Module ITEMESP = new Module("ItemESP", "Find dropped items", Category.RENDER, Items.EMERALD, 0xFF55FFAA);
    public static final Module STORAGEESP = new Module("StorageESP", "All storage blocks and carts", Category.RENDER, Items.CHEST, 0xFFFFAA00);
    public static final Module BLOCKESP = new Module("BlockESP", "Any block (right-click)", Category.RENDER, Items.DIAMOND_ORE, 0xFF44FFFF);
    public static final Module TRACERS = new Module("Tracers", "Lines to players", Category.RENDER, Items.ARROW, 0xFFFF88FF);
    public static final Module FULLBRIGHT = new Module("Fullbright", "No more darkness", Category.RENDER, Items.GLOWSTONE, 0xFFFFEE88);
    public static final Module ZOOM = new Module("Zoom", "Hold C to zoom", Category.RENDER, Items.GLASS_PANE, 0xFFAACCFF);
    public static final Module INFO = new Module("Info", "FPS and coordinates", Category.RENDER, Items.COMPASS, 0xFFDDDDDD);
    public static final Module EFFECTSHUD = new Module("EffectsHUD", "Show active effect durations", Category.RENDER, Items.POTION, 0xFFBB77FF);
    public static final Module ARMORHUD = new Module("ArmorHUD", "Show equipped armor durability", Category.RENDER, Items.DIAMOND_CHESTPLATE, 0xFF55AAFF);
    public static final Module DURABILITYALERT = new Module("DurabilityAlert", "Notify when equipped gear is wearing out", Category.RENDER, Items.DAMAGED_ANVIL, 0xFFFFAA55);
    public static final Module TOTEMCOUNTER = new Module("TotemCounter", "Show carried totems", Category.RENDER, Items.TOTEM_OF_UNDYING, 0xFFFFFF55);
    public static final Module PINGDISPLAY = new Module("PingDisplay", "Show your current server latency", Category.RENDER, Items.CLOCK, 0xFF55FFFF);
    public static final Module CPSDISPLAY = new Module("CPSDisplay", "Show sampled clicks per second", Category.RENDER, Items.IRON_SWORD, 0xFFFF7777);
    public static final Module KEYSTROKES = new Module("Keystrokes", "Show movement and jump inputs", Category.RENDER, Items.OAK_SIGN, 0xFFAAFFAA);
    public static final Module REACHDISPLAY = new Module("ReachDisplay", "Show crosshair target distance", Category.RENDER, Items.SPYGLASS, 0xFFCCAAFF);
    public static final Module INVENTORYHUD = new Module("InventoryHUD", "Show the hotbar inventory", Category.RENDER, Items.CHEST, 0xFFFFCC66);
    public static final Module SESSIONINFO = new Module("SessionInfo", "Show elapsed world session time", Category.RENDER, Items.WRITABLE_BOOK, 0xFF99DDFF);
    public static final Module SERVERINFO = new Module("ServerInfo", "Show the current server address", Category.RENDER, Items.OAK_SIGN, 0xFF88FFCC);
    public static final Module KEYBINDHUD = new Module("KeybindHUD", "Show active modules and their bindings", Category.RENDER, Items.TRIPWIRE_HOOK, 0xFF66DDFF);
    public static final Module KEYBINDVISUALIZER = new Module("KeybindVisualizer", "Show currently pressed keys and modifiers", Category.RENDER, Items.LEVER, 0xFF66DDFF);
    public static final Module SHULKPREVIEW = new Module("ShulkerPreview", "Preview contents of the held shulker box", Category.RENDER, Items.SHULKER_BOX, 0xFFCC77FF);
    public static final Module ENCHANTMENTHELPER = new Module("EnchantmentHelper", "Show enchantments on the held item", Category.RENDER, Items.ENCHANTED_BOOK, 0xFF55AAFF);
    public static final Module PERFORMANCEMONITOR = new Module("PerformanceMonitor", "Show client memory and frame rate", Category.RENDER, Items.CLOCK, 0xFF55FFAA);
    public static final Module NOTIFICATIONS = new Module("Notifications", "Show local module and durability notices", Category.MISC, Items.BELL, 0xFF55FFAA);
    public static final Module CHATTWEAKS = new Module("ChatTweaks", "Locally filter repeated chat messages", Category.MISC, Items.WRITABLE_BOOK, 0xFF88DDFF);
    public static final Module ANTIAFK = new Module("AntiAFK", "Periodically hop while stationary in singleplayer", Category.MISC, Items.RABBIT_FOOT, 0xFFAAFF88);
    public static final Module ELYTRAFLY = new Module("ElytraFly", "Assist normal elytra gliding", Category.MOVEMENT, Items.ELYTRA, 0xFF77DDFF);
    public static final Module PARKOUR = new Module("Parkour", "Jump automatically into low obstacles", Category.MOVEMENT, Items.RABBIT_FOOT, 0xFF77FFAA);
    public static final Module SAFEWALK = new Module("SafeWalk", "Stop at unsupported block edges", Category.MOVEMENT, Items.LEATHER_BOOTS, 0xFF66DDAA);
    public static final Module SPRINTRESET = new Module("SprintReset", "Reset sprint briefly when attacking", Category.MOVEMENT, Items.IRON_SWORD, 0xFFFFAA55);
    public static final Module FREECAM = new Module("Freecam", "Fly the camera only", Category.PLAYER, Items.ENDER_PEARL, 0xFFBB77FF);
    public static final Module SPRINT = new Module("AutoSprint", "Always sprint", Category.PLAYER, Items.DIAMOND_BOOTS, 0xFF88FFFF);
    public static final Module RESPAWN = new Module("AutoRespawn", "Respawn instantly", Category.PLAYER, Items.TOTEM_OF_UNDYING, 0xFFFFDD55);
    public static final Module NAMEPROTECT = new Module("NameProtect", "Hides your name (right-click)", Category.PLAYER, Items.SHIELD, 0xFF99AAFF);
    public static final Module AUTOEAT = new Module("AutoEat", "Eats food from your inventory when hungry", Category.PLAYER, Items.COOKED_BEEF, 0xFFEEBB55);
    public static final Module WAYPOINTS = new Module("Waypoints", "Manage and display saved locations", Category.WORLD, Items.FILLED_MAP, 0xFF55FFAA);
    public static final Module AUTOMINE = new Module("AutoMine", "Mine selected blocks in reach", Category.WORLD, Items.IRON_PICKAXE, 0xFFAA8855);
    public static final Module INVENTORYMANAGER = new Module("InventoryManager", "Organize tools and supplies into preferred slots", Category.MISC, Items.CHEST, 0xFFCCAA66);
    public static final Module ARMORMANAGER = new Module("ArmorManager", "Equip armor into empty equipment slots", Category.MISC, Items.IRON_CHESTPLATE, 0xFF77AAFF);
    public static final Module CHESTSTEALER = new Module("ChestStealer", "Loot an already-open container with a delay", Category.MISC, Items.HOPPER, 0xFFFFAA55);
    public static final Module AUTOCRAFT = new Module("AutoCraft", "Take the selected recipe from an open crafting screen", Category.MISC, Items.CRAFTING_TABLE, 0xFFFFCC66);
    public static final Module DEATHCOORDS = new Module("DeathCoordinates", "Save coordinates when you die", Category.WORLD, Items.RECOVERY_COMPASS, 0xFFFF5555);
    public static final Module SELFDESTRUCT = new Module("SelfDestruct", "Disable CreeperClient and remove its own jar", Category.MISC, Items.FLINT_AND_STEEL, 0xFFFF5555);

    public static final List<Module> ALL = List.of(TRIGGER, MACETRIGGER, AUTOCLICKER, AUTOTOOL, AUTOTOTEM, AIMASSIST, AUTOSHIELD, AUTOPOTION, AUTOCRYSTAL,
            ANCHORMACRO, CRYSTALOPTIMIZER, WTAP, SAFEANCHOR,
            STUNSLAM, BREACHSWAP, PEARLCATCH, LUNGESWAP, GUI, PLAYERESP, NAMETAGS, ITEMESP, STORAGEESP,
            BLOCKESP, TRACERS, FULLBRIGHT, ZOOM, INFO, EFFECTSHUD, ARMORHUD, DURABILITYALERT, TOTEMCOUNTER,
            PINGDISPLAY, CPSDISPLAY, KEYSTROKES, REACHDISPLAY, INVENTORYHUD, SESSIONINFO, SERVERINFO, KEYBINDHUD,
            KEYBINDVISUALIZER, SHULKPREVIEW, ENCHANTMENTHELPER, PERFORMANCEMONITOR,
            FREECAM, SPRINT, RESPAWN, NAMEPROTECT, AUTOEAT, PARKOUR, SAFEWALK, SPRINTRESET, ELYTRAFLY,
            WAYPOINTS, AUTOMINE, DEATHCOORDS, INVENTORYMANAGER, ARMORMANAGER, CHESTSTEALER, AUTOCRAFT,
            NOTIFICATIONS, CHATTWEAKS, ANTIAFK, SELFDESTRUCT);

    public static List<String> categoryTitles() {
        return java.util.Arrays.stream(Category.values()).map(category -> category.title).toList();
    }

    public void toggle() {
        if (this == SELFDESTRUCT) return;
        setEnabled(!enabled);
    }

    public void setEnabled(boolean value) {
        setEnabled(value, true);
    }

    public void setEnabled(boolean value, boolean persist) {
        if (this == SELFDESTRUCT || enabled == value) return;
        if (value && !ModuleDependencyManager.allowEnable(this)) return;
        if (!value && !ModuleDependencyManager.allowDisable(this)) return;
        enabled = value;
        if (this == FREECAM) Freecam.set(enabled);
        if (this == FULLBRIGHT && !enabled) CreeperClient.clearNightVision();
        if (this == BLOCKESP) Esp.reset();
        if (this != NOTIFICATIONS && Module.NOTIFICATIONS.enabled)
            NotificationManager.add(name + (enabled ? " enabled" : " disabled"), color);
        if (this == NOTIFICATIONS && enabled) NotificationManager.add(name + " enabled", color);
        if (persist) Config.save();
    }
}
