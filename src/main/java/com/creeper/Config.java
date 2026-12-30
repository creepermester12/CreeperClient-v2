package com.creeper;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.*;

public class Config {
    public static String fakeName = "Creeper";
    public static boolean playersOnly = false;
    public static boolean playerEspShowFriends = true, nametagsShowFriends = true;
    public static boolean tracersShowFriends = true, reachDisplayShowFriends = true;
    public static int totemHealth = 8;
    public static int autoTotemSwapDelayMs = 0;
    public static int eatHunger = 16;
    public static int shieldHealth = 10;
    public static int potionHealth = 8;
    public static boolean potionBuffs = true;
    public static int potionDelay = 20;
    public static final List<String> SUPPORTED_POTION_EFFECTS = List.of(
            "minecraft:instant_health", "minecraft:regeneration", "minecraft:speed",
            "minecraft:strength", "minecraft:fire_resistance", "minecraft:night_vision",
            "minecraft:invisibility", "minecraft:slow_falling", "minecraft:water_breathing");
    public static final Set<String> potionEffects = new TreeSet<>(SUPPORTED_POTION_EFFECTS);
    public static final List<String> potionPriority = new ArrayList<>(List.of(
            "minecraft:instant_health", "minecraft:regeneration", "minecraft:strength",
            "minecraft:speed", "minecraft:fire_resistance", "minecraft:night_vision",
            "minecraft:invisibility", "minecraft:slow_falling", "minecraft:water_breathing"));
    public static final Set<String> potionIgnore = new TreeSet<>();
    public static float crystalRange = 5.5f, crystalMinDamage = 5.0f, crystalMaxSelfDamage = 4.0f;
    public static int crystalDelay = 4;
    public static String crystalTargetPriority = "nearest";
    public static boolean crystalPlace = true, crystalBreak = true;
    public static int anchorMacroDelay = 2;
    public static int crystalOptimizerTickReduction = 2;
    public static int wTapReleaseDelayMs = 50;
    public static int wTapRepressDelayMs = 50;
    public static boolean wTapOnlyWhileSprinting = true;
    public static boolean wTapRequireForwardMovement = true;
    public static int safeAnchorPlacementDelayMs = 50;
    public static int safeAnchorFillDelayMs = 50;
    public static int safeAnchorDetonationDelayMs = 50;
    public static float safeAnchorPlacementRange = 5.0f;
    public static boolean safeAnchorAutoSwitch = true;
    public static boolean safeAnchorRestoreSlot = true;
    public static boolean safeAnchorRequireCharged = true;
    public static boolean safeAnchorSafetyCheck = true;
    public static float stunSlamMinFall = 3.0f;
    public static int stunSlamSwapBackAfterMs = 150;
    public static int stunSlamMaceHitDelayMs = 0;
    public static float breachSwapRange = 4.5f, lungeSwapRange = 4.5f;
    public static int lungeSwapDelayMs = 0;
    public static int breachSwapTimeout = 60;
    public static int pearlCatchDelay = 3;
    public static String pearlCatchMode = "up";
    public static int zoomMultiplier = 4;
    public static float aimRange = 4.0f, mineRange = 4.5f, shieldRange = 4.5f;
    public static float elytraSpeed = 0.4f;
    public static int aimFov = 90, aimStrength = 25;
    public static boolean aimPlayersOnly = true;
    public static String aimPriority = "nearest";
    public static final Set<String> blocks = new HashSet<>(List.of(
            "minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", "minecraft:ancient_debris"));
    public static final Set<String> mineBlocks = new HashSet<>(List.of("minecraft:stone", "minecraft:deepslate"));
    public static final List<String> INVENTORY_ROLES = List.of("none", "sword", "pickaxe", "axe", "shovel",
            "food", "blocks", "bow", "crossbow", "totem", "shield", "pearl", "potion");
    public static final Map<Integer, String> inventorySlots = new HashMap<>(Map.of(
            0, "sword", 1, "pickaxe", 2, "axe", 3, "food", 4, "blocks",
            5, "none", 6, "none", 7, "none", 8, "none"));
    public static final List<String> inventoryPriority = new ArrayList<>(List.of(
            "sword", "pickaxe", "axe", "food", "blocks", "bow", "crossbow", "shovel", "totem", "shield", "pearl", "potion"));
    public static final Set<String> inventoryIgnore = new TreeSet<>();
    public static boolean inventoryUseMainInventory = true, inventorySortToolTier = true, inventorySortStacks = true;
    public static int armorManagerDelay = 10, armorManagerMinDurability = 15;
    public static int chestStealerDelay = 4, autoCraftDelay = 4, shulkerPreviewLines = 8;
    public static boolean chestStealerValuablesOnly;
    public static int effectsHudX = 4, effectsHudY = 4, effectsHudTextSize = 11, effectsHudColor = 0xFFBB77FF;
    public static float effectsHudScale = 1.0f;
    public static boolean effectsHudBackground = true, effectsHudShowDuration = true;
    public static String effectsHudSort = "name";
    public static float guiScale = 1f;
    public static int guiOffsetX, guiOffsetY, guiAccentColor = 0xFF3BD64A;
    public static boolean guiBlur;
    public static boolean guiSounds;
    public static float guiBlurIntensity = 1f;
    public static String guiFontPath = "", hudFontPath = "";
    public static int guiFontSize = 11, hudFontSize = 11;
    public static String startupProfile = "";
    public static final List<String> categoryOrder = new ArrayList<>(List.of(
            "Combat", "Movement", "Render", "Player", "World", "Misc"));
    public static int durabilityAlertPercent = 20, antiAfkInterval = 200;
    public static float maceTriggerRange = 3.5f;
    public static final Set<String> favorites = new LinkedHashSet<>();
    public static final List<String> recentModules = new ArrayList<>();
    public static final Map<String, HudSettings> hudElements = new HashMap<>();
    public static final List<DeathCoordinates.Marker> deathCoordinates = new ArrayList<>();
    public static final Map<String, PanelPosition> modulePanelPositions = new HashMap<>();
    public static final Map<String, Set<String>> moduleDependencies = new TreeMap<>();
    public static final Map<String, Set<String>> moduleConflicts = new TreeMap<>();

    public static final class PanelPosition {
        public int x, y;
        public PanelPosition() {}
        public PanelPosition(int x, int y) { this.x = x; this.y = y; }
    }

    public static final class HudSettings {
        public int x, y, color = 0xFFFFFFFF, textSize = 11;
        public int secondaryColor = 0xFFFFFFFF;
        public float scale = 1f, opacity = 1f;
        public boolean background = true;
        public boolean gradient, rounded;
        public String animation = "None";

        public HudSettings() {}

        public HudSettings(int x, int y, int color) {
            this.x = x;
            this.y = y;
            this.color = color;
            this.secondaryColor = color;
        }

        public HudSettings copy() {
            HudSettings copy = new HudSettings(x, y, color);
            copy.textSize = textSize;
            copy.scale = scale;
            copy.background = background;
            copy.secondaryColor = secondaryColor;
            copy.opacity = opacity;
            copy.gradient = gradient;
            copy.rounded = rounded;
            copy.animation = animation;
            return copy;
        }
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("creeperclient.json");
    private static final Path PROFILES = FabricLoader.getInstance().getConfigDir().resolve("creeperclient-profiles");
    private static final Path BACKUPS = FabricLoader.getInstance().getConfigDir().resolve("creeperclient-backups");
    private static final Path KEYBIND_PROFILES = FabricLoader.getInstance().getConfigDir().resolve("creeperclient-keybind-profiles");
    private static final Path HUD_PROFILES = FabricLoader.getInstance().getConfigDir().resolve("creeperclient-hud-profiles");
    private static final Path GUI_PROFILES = FabricLoader.getInstance().getConfigDir().resolve("creeperclient-gui-profiles");
    private static final Path MODULE_PROFILES = FabricLoader.getInstance().getConfigDir().resolve("creeperclient-module-profiles");
    private static final Path EXPORT_FILE = FabricLoader.getInstance().getConfigDir().resolve("creeperclient-export.json");

    public static AutoClickerSettings autoClicker = new AutoClickerSettings();

    private static class Data {
        AutoClickerSettings autoClicker;
        Integer schemaVersion;
        String fakeName; boolean playersOnly;
        Boolean playerEspShowFriends, nametagsShowFriends, tracersShowFriends, reachDisplayShowFriends;
        Boolean potionBuffs, crystalPlace, crystalBreak;
        int totemHealth, eatHunger, shieldHealth, potionHealth, potionDelay, zoomMultiplier, crystalDelay;
        Integer autoTotemSwapDelayMs;
        Float crystalRange, crystalMinDamage, crystalMaxSelfDamage;
        String crystalTargetPriority;
        Integer anchorMacroDelay, crystalOptimizerTickReduction;
        Integer wTapReleaseDelayMs, wTapRepressDelayMs;
        Boolean wTapOnlyWhileSprinting, wTapRequireForwardMovement;
        Integer safeAnchorPlacementDelayMs, safeAnchorDetonationDelayMs;
        Integer safeAnchorFillDelayMs;
        Float safeAnchorPlacementRange;
        Boolean safeAnchorAutoSwitch, safeAnchorRestoreSlot, safeAnchorRequireCharged, safeAnchorSafetyCheck;
        Float stunSlamMinFall, breachSwapRange, lungeSwapRange;
        Integer lungeSwapDelayMs;
        Integer stunSlamSwapBackAfterMs, stunSlamSwapBackDelay, stunSlamMaceHitDelayMs, breachSwapTimeout; // old schema-8 delay in ticks
        Integer pearlCatchDelay;
        String pearlCatchMode;
        int aimFov, aimStrength; Boolean aimPlayersOnly; float aimRange, mineRange, shieldRange, elytraSpeed;
        String aimPriority;
        Set<String> blocks, mineBlocks, enabled; Map<String, Integer> keys; List<WaypointManager.Waypoint> waypoints;
        Set<String> potionEffects, potionIgnore, inventoryIgnore;
        List<String> potionPriority, inventoryPriority;
        List<FriendsManager.Friend> friends;
        Map<Integer, String> inventorySlots;
        Boolean inventoryUseMainInventory, inventorySortToolTier, inventorySortStacks;
        Integer effectsHudX, effectsHudY, effectsHudTextSize, effectsHudColor;
        Float effectsHudScale;
        Boolean effectsHudBackground, effectsHudShowDuration;
        String effectsHudSort;
        List<KeybindManager.Binding> keybinds;
        Set<String> favorites;
        List<String> recentModules;
        Float guiScale;
        Integer guiOffsetX, guiOffsetY, guiAccentColor, durabilityAlertPercent, antiAfkInterval;
        Map<String, HudSettings> hudElements;
        Map<String, PanelPosition> modulePanelPositions;
        Float maceTriggerRange;
        Boolean guiBlur;
        Boolean guiSounds, chestStealerValuablesOnly;
        String startupProfile;
        Float guiBlurIntensity;
        String guiFontPath, hudFontPath;
        Integer guiFontSize, hudFontSize;
        Integer armorManagerDelay, armorManagerMinDurability, chestStealerDelay, autoCraftDelay, shulkerPreviewLines;
        List<DeathCoordinates.Marker> deathCoordinates;
        List<KeybindManager.ModuleGroup> keybindGroups;
        List<KeybindManager.Sequence> keybindSequences;
        List<KeybindManager.Macro> keybindMacros;
        Integer emergencyKey, emergencyModifiers;
        List<String> categoryOrder;
        Map<String, List<String>> moduleDependencies, moduleConflicts;
    }

    public static void save() {
        try { saveStrict(); }
        catch (Exception e) { Creeper.LOGGER.warn("Could not save config", e); }
    }

    public static void saveOrThrow() throws java.io.IOException {
        saveStrict();
    }

    private static void saveStrict() throws java.io.IOException {
        Files.createDirectories(FILE.getParent());
        String json = new Gson().toJson(snapshot());
        if (Files.exists(FILE) && !Files.readString(FILE).equals(json)) createBackup();
        Path temp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
        Files.writeString(temp, json, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        try {
            Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void createBackup() throws java.io.IOException {
        Files.createDirectories(BACKUPS);
        try (var paths = Files.list(BACKUPS)) {
            Optional<Path> latest = paths.filter(Files::isRegularFile)
                    .max(Comparator.comparingLong(path -> path.toFile().lastModified()));
            if (latest.isPresent() && System.currentTimeMillis() - Files.getLastModifiedTime(latest.get()).toMillis() < 300_000)
                return;
        }
        String stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        for (int suffix = 0; ; suffix++) {
            String name = "creeperclient-" + stamp + (suffix == 0 ? "" : "-" + suffix) + ".json";
            try {
                Files.copy(FILE, BACKUPS.resolve(name));
                break;
            } catch (FileAlreadyExistsException e) {
                if (suffix == 999) throw e;
            }
        }
        try (var paths = Files.list(BACKUPS)) {
            List<Path> old = paths.filter(Files::isRegularFile)
                    .sorted(Comparator.comparingLong((Path path) -> path.toFile().lastModified()).reversed()).toList();
            for (Path path : old.stream().skip(5).toList()) Files.deleteIfExists(path);
        }
    }

    private static Data snapshot() {
        Data d = new Data();
        d.schemaVersion = 8;
        d.autoClicker = autoClicker.copy();
        d.fakeName = fakeName; d.playersOnly = playersOnly;
        d.playerEspShowFriends = playerEspShowFriends;
        d.nametagsShowFriends = nametagsShowFriends;
        d.tracersShowFriends = tracersShowFriends;
        d.reachDisplayShowFriends = reachDisplayShowFriends;
        d.friends = FriendsManager.list();
        d.totemHealth = totemHealth;
        d.autoTotemSwapDelayMs = autoTotemSwapDelayMs;
        d.eatHunger = eatHunger; d.shieldHealth = shieldHealth; d.potionHealth = potionHealth;
        d.potionBuffs = potionBuffs; d.zoomMultiplier = zoomMultiplier; d.blocks = new HashSet<>(blocks);
        d.potionDelay = potionDelay; d.potionEffects = new TreeSet<>(potionEffects);
        d.potionPriority = new ArrayList<>(potionPriority); d.potionIgnore = new TreeSet<>(potionIgnore);
        d.crystalRange = crystalRange; d.crystalMinDamage = crystalMinDamage;
        d.crystalMaxSelfDamage = crystalMaxSelfDamage; d.crystalDelay = crystalDelay;
        d.crystalTargetPriority = crystalTargetPriority; d.crystalPlace = crystalPlace; d.crystalBreak = crystalBreak;
        d.anchorMacroDelay = anchorMacroDelay;
        d.crystalOptimizerTickReduction = crystalOptimizerTickReduction;
        d.wTapReleaseDelayMs = wTapReleaseDelayMs;
        d.wTapRepressDelayMs = wTapRepressDelayMs;
        d.wTapOnlyWhileSprinting = wTapOnlyWhileSprinting;
        d.wTapRequireForwardMovement = wTapRequireForwardMovement;
        d.safeAnchorPlacementDelayMs = safeAnchorPlacementDelayMs;
        d.safeAnchorFillDelayMs = safeAnchorFillDelayMs;
        d.safeAnchorDetonationDelayMs = safeAnchorDetonationDelayMs;
        d.safeAnchorPlacementRange = safeAnchorPlacementRange;
        d.safeAnchorAutoSwitch = safeAnchorAutoSwitch;
        d.safeAnchorRestoreSlot = safeAnchorRestoreSlot;
        d.safeAnchorRequireCharged = safeAnchorRequireCharged;
        d.safeAnchorSafetyCheck = safeAnchorSafetyCheck;
        d.stunSlamMinFall = stunSlamMinFall;
        d.stunSlamSwapBackAfterMs = stunSlamSwapBackAfterMs;
        d.stunSlamMaceHitDelayMs = stunSlamMaceHitDelayMs;
        d.breachSwapRange = breachSwapRange;
        d.breachSwapTimeout = breachSwapTimeout;
        d.lungeSwapRange = lungeSwapRange; d.lungeSwapDelayMs = lungeSwapDelayMs; d.pearlCatchDelay = pearlCatchDelay;
        d.pearlCatchMode = pearlCatchMode;
        d.aimFov = aimFov; d.aimStrength = aimStrength; d.aimPlayersOnly = aimPlayersOnly;
        d.aimRange = aimRange; d.aimPriority = aimPriority; d.mineRange = mineRange; d.shieldRange = shieldRange;
        d.elytraSpeed = elytraSpeed;
        d.mineBlocks = new HashSet<>(mineBlocks); d.waypoints = new ArrayList<>(WaypointManager.ALL);
        d.inventorySlots = new HashMap<>(inventorySlots); d.inventoryPriority = new ArrayList<>(inventoryPriority);
        d.inventoryIgnore = new TreeSet<>(inventoryIgnore); d.inventoryUseMainInventory = inventoryUseMainInventory;
        d.inventorySortToolTier = inventorySortToolTier; d.inventorySortStacks = inventorySortStacks;
        d.effectsHudX = effectsHudX; d.effectsHudY = effectsHudY; d.effectsHudScale = effectsHudScale;
        d.effectsHudTextSize = effectsHudTextSize; d.effectsHudBackground = effectsHudBackground;
        d.effectsHudColor = effectsHudColor; d.effectsHudSort = effectsHudSort;
        d.effectsHudShowDuration = effectsHudShowDuration;
        d.keybinds = KeybindManager.BINDINGS.stream().map(KeybindManager.Binding::copy).toList();
        d.favorites = new LinkedHashSet<>(favorites);
        d.recentModules = new ArrayList<>(recentModules);
        d.guiScale = guiScale; d.guiOffsetX = guiOffsetX; d.guiOffsetY = guiOffsetY;
        d.guiAccentColor = guiAccentColor; d.durabilityAlertPercent = durabilityAlertPercent;
        d.guiBlur = guiBlur; d.categoryOrder = new ArrayList<>(categoryOrder);
        d.antiAfkInterval = antiAfkInterval;
        d.maceTriggerRange = maceTriggerRange;
        d.armorManagerDelay = armorManagerDelay; d.armorManagerMinDurability = armorManagerMinDurability;
        d.chestStealerDelay = chestStealerDelay; d.chestStealerValuablesOnly = chestStealerValuablesOnly;
        d.autoCraftDelay = autoCraftDelay; d.shulkerPreviewLines = shulkerPreviewLines;
        d.deathCoordinates = new ArrayList<>(deathCoordinates);
        d.keybindGroups = KeybindManager.GROUPS.stream().map(Config::copyGroup).toList();
        d.keybindSequences = KeybindManager.SEQUENCES.stream().map(Config::copySequence).toList();
        d.keybindMacros = KeybindManager.MACROS.stream().map(Config::copyMacro).toList();
        d.emergencyKey = KeybindManager.emergencyKey;
        d.emergencyModifiers = KeybindManager.emergencyModifiers;
        d.guiSounds = guiSounds; d.guiBlurIntensity = guiBlurIntensity;
        d.guiFontPath = guiFontPath; d.hudFontPath = hudFontPath;
        d.guiFontSize = guiFontSize; d.hudFontSize = hudFontSize;
        d.startupProfile = startupProfile;
        d.hudElements = new HashMap<>();
        hudElements.forEach((key, value) -> d.hudElements.put(key, value.copy()));
        d.modulePanelPositions = new HashMap<>();
        modulePanelPositions.forEach((key, value) ->
                d.modulePanelPositions.put(key, new PanelPosition(value.x, value.y)));
        d.moduleDependencies = copyRelations(moduleDependencies);
        d.moduleConflicts = copyRelations(moduleConflicts);
        d.enabled = new HashSet<>(); d.keys = new HashMap<>();
        for (Module m : Module.ALL) {
            if (m.enabled && m != Module.FREECAM) d.enabled.add(m.name);
            if (m.key != -1) d.keys.put(m.name, m.key);
            if (m.favorite) d.favorites.add(m.name);
        }
        return d;
    }

    private static void apply(Data d) {
        if (d == null) throw new IllegalArgumentException("Profile has no configuration data");
        if (d.schemaVersion != null && d.schemaVersion > 8)
            throw new IllegalArgumentException("Configuration was created by a newer CreeperClient version.");
        boolean wasFreecamEnabled = Module.FREECAM.enabled;
        boolean wasFullbrightEnabled = Module.FULLBRIGHT.enabled;
        if (d.fakeName != null) fakeName = d.fakeName;
        playersOnly = d.playersOnly;
        if (d.playerEspShowFriends != null) playerEspShowFriends = d.playerEspShowFriends;
        if (d.nametagsShowFriends != null) nametagsShowFriends = d.nametagsShowFriends;
        if (d.tracersShowFriends != null) tracersShowFriends = d.tracersShowFriends;
        if (d.reachDisplayShowFriends != null) reachDisplayShowFriends = d.reachDisplayShowFriends;
        if (d.friends != null) FriendsManager.replaceFromConfig(d.friends);
        if (d.totemHealth > 0) totemHealth = Math.max(1, Math.min(20, d.totemHealth));
        if (d.autoTotemSwapDelayMs != null)
            autoTotemSwapDelayMs = Math.max(0, Math.min(10000, d.autoTotemSwapDelayMs));
        if (d.eatHunger > 0) eatHunger = Math.max(1, Math.min(20, d.eatHunger));
        if (d.shieldHealth > 0) shieldHealth = Math.max(1, Math.min(20, d.shieldHealth));
        if (d.potionHealth > 0) potionHealth = Math.max(1, Math.min(20, d.potionHealth));
        if (d.potionBuffs != null) potionBuffs = d.potionBuffs;
        if (d.potionDelay > 0) potionDelay = Math.max(1, Math.min(200, d.potionDelay));
        if (d.potionEffects != null) {
            potionEffects.clear();
            for (String effect : d.potionEffects)
                if (effect != null && SUPPORTED_POTION_EFFECTS.contains(effect)) potionEffects.add(effect);
        }
        if (d.potionPriority != null) {
            potionPriority.clear();
            for (String effect : d.potionPriority)
                if (effect != null && potionEffects.contains(effect) && !potionPriority.contains(effect)) potionPriority.add(effect);
            for (String effect : potionEffects) if (!potionPriority.contains(effect)) potionPriority.add(effect);
        }
        if (d.potionIgnore != null) replaceSafeIds(potionIgnore, d.potionIgnore);
        if (d.crystalRange != null && Float.isFinite(d.crystalRange)) crystalRange = Math.max(2f, Math.min(8f, d.crystalRange));
        if (d.crystalMinDamage != null && Float.isFinite(d.crystalMinDamage)) crystalMinDamage = Math.max(0f, Math.min(20f, d.crystalMinDamage));
        if (d.crystalMaxSelfDamage != null && Float.isFinite(d.crystalMaxSelfDamage))
            crystalMaxSelfDamage = Math.max(0.5f, Math.min(20f, d.crystalMaxSelfDamage));
        if (d.crystalDelay > 0) crystalDelay = Math.max(1, Math.min(20, d.crystalDelay));
        if (d.crystalTargetPriority != null && List.of("nearest", "lowest_health").contains(d.crystalTargetPriority))
            crystalTargetPriority = d.crystalTargetPriority;
        if (d.crystalPlace != null) crystalPlace = d.crystalPlace;
        if (d.autoClicker != null) autoClicker = d.autoClicker.copy();
        if (d.crystalBreak != null) crystalBreak = d.crystalBreak;
        if (d.anchorMacroDelay != null) anchorMacroDelay = Math.max(0, Math.min(20, d.anchorMacroDelay));
        if (d.crystalOptimizerTickReduction != null)
            crystalOptimizerTickReduction = Math.max(0, Math.min(4, d.crystalOptimizerTickReduction));
        if (d.wTapReleaseDelayMs != null)
            wTapReleaseDelayMs = Math.max(0, Math.min(500, d.wTapReleaseDelayMs));
        if (d.wTapRepressDelayMs != null)
            wTapRepressDelayMs = Math.max(0, Math.min(500, d.wTapRepressDelayMs));
        if (d.wTapOnlyWhileSprinting != null) wTapOnlyWhileSprinting = d.wTapOnlyWhileSprinting;
        if (d.wTapRequireForwardMovement != null)
            wTapRequireForwardMovement = d.wTapRequireForwardMovement;
        if (d.safeAnchorPlacementDelayMs != null)
            safeAnchorPlacementDelayMs = Math.max(0, Math.min(500, d.safeAnchorPlacementDelayMs));
        if (d.safeAnchorFillDelayMs != null)
            safeAnchorFillDelayMs = Math.max(0, Math.min(500, d.safeAnchorFillDelayMs));
        if (d.safeAnchorDetonationDelayMs != null)
            safeAnchorDetonationDelayMs = Math.max(0, Math.min(500, d.safeAnchorDetonationDelayMs));
        if (d.safeAnchorPlacementRange != null && Float.isFinite(d.safeAnchorPlacementRange))
            safeAnchorPlacementRange = Math.max(2f, Math.min(6f, d.safeAnchorPlacementRange));
        if (d.safeAnchorAutoSwitch != null) safeAnchorAutoSwitch = d.safeAnchorAutoSwitch;
        if (d.safeAnchorRestoreSlot != null) safeAnchorRestoreSlot = d.safeAnchorRestoreSlot;
        if (d.safeAnchorRequireCharged != null) safeAnchorRequireCharged = d.safeAnchorRequireCharged;
        if (d.safeAnchorSafetyCheck != null) safeAnchorSafetyCheck = d.safeAnchorSafetyCheck;
        if (d.stunSlamMinFall != null && Float.isFinite(d.stunSlamMinFall))
            stunSlamMinFall = Math.max(1f, Math.min(20f, d.stunSlamMinFall));
        if (d.stunSlamSwapBackAfterMs != null)
            stunSlamSwapBackAfterMs = Math.max(100, Math.min(1000, d.stunSlamSwapBackAfterMs));
            if (d.stunSlamMaceHitDelayMs != null) stunSlamMaceHitDelayMs = Math.max(0, Math.min(500, d.stunSlamMaceHitDelayMs));
        else if (d.stunSlamSwapBackDelay != null)
            stunSlamSwapBackAfterMs = StunSlamFlow.legacyTicksToMilliseconds(d.stunSlamSwapBackDelay);
        if (d.breachSwapRange != null && Float.isFinite(d.breachSwapRange))
            breachSwapRange = Math.max(2f, Math.min(6f, d.breachSwapRange));
        if (d.breachSwapTimeout != null) breachSwapTimeout = Math.max(10, Math.min(100, d.breachSwapTimeout));
        if (d.lungeSwapRange != null && Float.isFinite(d.lungeSwapRange))
            lungeSwapRange = Math.max(2f, Math.min(6f, d.lungeSwapRange));
        if (d.lungeSwapDelayMs != null) lungeSwapDelayMs = Math.max(0, Math.min(500, d.lungeSwapDelayMs));
        if (d.pearlCatchDelay != null) pearlCatchDelay = Math.max(1, Math.min(10, d.pearlCatchDelay));
        if (d.pearlCatchMode != null && List.of("up", "diagonal").contains(d.pearlCatchMode))
            pearlCatchMode = d.pearlCatchMode;
        if (d.zoomMultiplier > 0) zoomMultiplier = Math.max(2, Math.min(8, d.zoomMultiplier));
        if (d.aimFov > 0) aimFov = Math.max(5, Math.min(180, d.aimFov));
        if (d.aimStrength > 0) aimStrength = Math.max(1, Math.min(100, d.aimStrength));
        if (d.aimRange > 0) aimRange = Math.max(1, Math.min(8, d.aimRange));
        if (d.aimPlayersOnly != null) aimPlayersOnly = d.aimPlayersOnly;
        if (d.mineRange > 0) mineRange = Math.max(1, Math.min(6, d.mineRange));
        if (d.shieldRange > 0) shieldRange = Math.max(1, Math.min(8, d.shieldRange));
        if (d.elytraSpeed > 0) elytraSpeed = Math.max(0.05f, Math.min(1f, d.elytraSpeed));
        if (d.aimPriority != null && (d.aimPriority.equals("nearest") || d.aimPriority.equals("lowest_health")))
            aimPriority = d.aimPriority;
        if (d.blocks != null) { blocks.clear(); blocks.addAll(d.blocks); }
        if (d.mineBlocks != null) { mineBlocks.clear(); mineBlocks.addAll(d.mineBlocks); }
        if (d.inventorySlots != null) {
            for (int slot = 0; slot < 9; slot++) {
                String role = d.inventorySlots.get(slot);
                if (role != null && INVENTORY_ROLES.contains(role)) inventorySlots.put(slot, role);
            }
        }
        if (d.inventoryPriority != null) {
            inventoryPriority.clear();
            for (String role : d.inventoryPriority)
                if (role != null && INVENTORY_ROLES.contains(role) && !role.equals("none") && !inventoryPriority.contains(role))
                    inventoryPriority.add(role);
            for (String role : INVENTORY_ROLES)
                if (!role.equals("none") && !inventoryPriority.contains(role)) inventoryPriority.add(role);
        }
        if (d.inventoryIgnore != null) replaceSafeIds(inventoryIgnore, d.inventoryIgnore);
        if (d.inventoryUseMainInventory != null) inventoryUseMainInventory = d.inventoryUseMainInventory;
        if (d.inventorySortToolTier != null) inventorySortToolTier = d.inventorySortToolTier;
        if (d.inventorySortStacks != null) inventorySortStacks = d.inventorySortStacks;
        if (d.armorManagerDelay != null) armorManagerDelay = Math.max(1, Math.min(40, d.armorManagerDelay));
        if (d.armorManagerMinDurability != null)
            armorManagerMinDurability = Math.max(0, Math.min(100, d.armorManagerMinDurability));
        if (d.chestStealerDelay != null) chestStealerDelay = Math.max(1, Math.min(40, d.chestStealerDelay));
        if (d.chestStealerValuablesOnly != null) chestStealerValuablesOnly = d.chestStealerValuablesOnly;
        if (d.autoCraftDelay != null) autoCraftDelay = Math.max(1, Math.min(40, d.autoCraftDelay));
        if (d.shulkerPreviewLines != null) shulkerPreviewLines = Math.max(1, Math.min(16, d.shulkerPreviewLines));
        if (d.effectsHudX != null) effectsHudX = Math.max(0, Math.min(10000, d.effectsHudX));
        if (d.effectsHudY != null) effectsHudY = Math.max(0, Math.min(10000, d.effectsHudY));
        if (d.effectsHudScale != null && Float.isFinite(d.effectsHudScale))
            effectsHudScale = Math.max(0.5f, Math.min(3f, d.effectsHudScale));
        if (d.effectsHudTextSize != null) effectsHudTextSize = Math.max(8, Math.min(24, d.effectsHudTextSize));
        if (d.effectsHudColor != null) effectsHudColor = 0xFF000000 | (d.effectsHudColor & 0x00FFFFFF);
        if (d.effectsHudBackground != null) effectsHudBackground = d.effectsHudBackground;
        if (d.effectsHudShowDuration != null) effectsHudShowDuration = d.effectsHudShowDuration;
        if (d.effectsHudSort != null && List.of("name", "duration", "amplifier").contains(d.effectsHudSort))
            effectsHudSort = d.effectsHudSort;
        if (d.guiScale != null && Float.isFinite(d.guiScale)) guiScale = Math.max(0.65f, Math.min(1.5f, d.guiScale));
        if (d.guiOffsetX != null) guiOffsetX = Math.max(-800, Math.min(800, d.guiOffsetX));
        if (d.guiOffsetY != null) guiOffsetY = Math.max(-500, Math.min(500, d.guiOffsetY));
        if (d.guiAccentColor != null) guiAccentColor = 0xFF000000 | (d.guiAccentColor & 0x00FFFFFF);
        if (d.guiBlur != null) guiBlur = d.guiBlur;
        if (d.categoryOrder != null) {
            categoryOrder.clear();
            for (String title : d.categoryOrder)
                if (Module.categoryTitles().contains(title) && !categoryOrder.contains(title)) categoryOrder.add(title);
            for (String title : Module.categoryTitles()) if (!categoryOrder.contains(title)) categoryOrder.add(title);
        }
        ModuleDependencyManager.load(d.moduleDependencies, d.moduleConflicts);
        if (d.durabilityAlertPercent != null)
            durabilityAlertPercent = Math.max(1, Math.min(80, d.durabilityAlertPercent));
        if (d.antiAfkInterval != null) antiAfkInterval = Math.max(40, Math.min(1200, d.antiAfkInterval));
        if (d.maceTriggerRange != null && Float.isFinite(d.maceTriggerRange))
            maceTriggerRange = Math.max(1f, Math.min(6f, Math.round(d.maceTriggerRange * 2f) / 2f));
        if (d.favorites != null) {
            favorites.clear();
            for (String name : d.favorites)
                if (KeybindManager.findModule(name) != null) favorites.add(name);
        }
        if (d.recentModules != null) {
            recentModules.clear();
            for (String name : d.recentModules)
                if (KeybindManager.findModule(name) != null && !recentModules.contains(name) && recentModules.size() < 8)
                    recentModules.add(name);
        }
        if (d.hudElements != null) {
            hudElements.clear();
            d.hudElements.forEach((key, value) -> {
                if (knownHudElement(key) && value != null) {
                    HudSettings safe = value.copy();
                    safe.x = key.equals("ActiveModules") && safe.x == -1
                            ? -1 : Math.max(0, Math.min(10000, safe.x));
                    safe.y = Math.max(0, Math.min(10000, safe.y));
                    safe.scale = Float.isFinite(safe.scale) ? Math.max(0.5f, Math.min(3f, safe.scale)) : 1f;
                    safe.textSize = Math.max(8, Math.min(24, safe.textSize));
                    safe.color = 0xFF000000 | (safe.color & 0x00FFFFFF);
                    safe.secondaryColor = 0xFF000000 | (safe.secondaryColor & 0x00FFFFFF);
                    safe.opacity = Float.isFinite(safe.opacity) ? Math.max(0.05f, Math.min(1f, safe.opacity)) : 1f;
                    if (safe.animation == null || !List.of("None", "Fade", "Slide").contains(safe.animation))
                        safe.animation = "None";
                    hudElements.put(key, safe);
                }
            });
        }
        if (d.modulePanelPositions != null) {
            modulePanelPositions.clear();
            d.modulePanelPositions.forEach((key, value) -> {
                if (Module.categoryTitles().contains(key) && value != null)
                    modulePanelPositions.put(key, new PanelPosition(
                            Math.max(0, Math.min(10000, value.x)), Math.max(0, Math.min(10000, value.y))));
            });
        }
        HudSettings effects = getHudSettings("EffectsHUD");
        if (d.effectsHudX != null) effects.x = effectsHudX;
        if (d.effectsHudY != null) effects.y = effectsHudY;
        if (d.waypoints != null) {
            WaypointManager.ALL.clear();
            for (WaypointManager.Waypoint waypoint : d.waypoints)
                if (waypoint != null && waypoint.name != null && waypoint.dimension != null
                        && Double.isFinite(waypoint.x) && Double.isFinite(waypoint.y) && Double.isFinite(waypoint.z))
                    WaypointManager.ALL.add(waypoint);
        }
        if (d.deathCoordinates != null) {
            deathCoordinates.clear();
            for (DeathCoordinates.Marker marker : d.deathCoordinates)
                if (marker != null && marker.dimension != null && marker.dimension.length() <= 128
                        && Double.isFinite(marker.x) && Double.isFinite(marker.y) && Double.isFinite(marker.z)
                        && marker.dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) deathCoordinates.add(marker);
            while (deathCoordinates.size() > 32) deathCoordinates.removeFirst();
        }
        for (Module m : Module.ALL) {
            if (m == Module.SELFDESTRUCT) {
                m.enabled = false;
                m.key = -1;
                m.favorite = false;
                continue;
            }
            m.enabled = d.enabled != null && d.enabled.contains(m.name);
            m.favorite = favorites.contains(m.name);
            m.key = -1;
        }
        ModuleDependencyManager.reconcileLoadedState();
        KeybindManager.BINDINGS.clear();
        if (d.keybinds != null) {
            for (KeybindManager.Binding binding : d.keybinds) {
                if (validBinding(binding)) KeybindManager.BINDINGS.add(binding.copy());
            }
        } else if (d.keys != null) {
            for (Map.Entry<String, Integer> entry : d.keys.entrySet()) {
                if (KeybindManager.findModule(entry.getKey()) != null && entry.getValue() != null
                        && entry.getValue() >= 0 && entry.getValue() <= GLFW_KEY_LAST
                        && entry.getValue() != RIGHT_SHIFT_KEY)
                    KeybindManager.BINDINGS.add(new KeybindManager.Binding(entry.getKey(), entry.getValue()));
            }
        }
        KeybindManager.GROUPS.clear();
        if (d.keybindGroups != null) for (KeybindManager.ModuleGroup group : d.keybindGroups)
            if (validGroup(group)) KeybindManager.GROUPS.add(copyGroup(group));
        KeybindManager.SEQUENCES.clear();
        if (d.keybindSequences != null) for (KeybindManager.Sequence sequence : d.keybindSequences)
            if (validSequence(sequence)) KeybindManager.SEQUENCES.add(copySequence(sequence));
        KeybindManager.MACROS.clear();
        if (d.keybindMacros != null) for (KeybindManager.Macro macro : d.keybindMacros)
            if (validMacro(macro)) KeybindManager.MACROS.add(copyMacro(macro));
        if (d.emergencyKey != null && d.emergencyKey >= -1 && d.emergencyKey <= GLFW_KEY_LAST
                && d.emergencyKey != RIGHT_SHIFT_KEY) KeybindManager.emergencyKey = d.emergencyKey;
        if (d.emergencyModifiers != null && (d.emergencyModifiers & ~7) == 0)
            KeybindManager.emergencyModifiers = d.emergencyModifiers;
        if (d.guiSounds != null) guiSounds = d.guiSounds;
        if (d.guiBlurIntensity != null && Float.isFinite(d.guiBlurIntensity))
            guiBlurIntensity = Math.max(0f, Math.min(1f, d.guiBlurIntensity));
        if (d.guiFontPath != null && d.guiFontPath.length() <= 2048) guiFontPath = d.guiFontPath;
        if (d.hudFontPath != null && d.hudFontPath.length() <= 2048) hudFontPath = d.hudFontPath;
        if (d.guiFontSize != null) guiFontSize = Math.max(8, Math.min(32, d.guiFontSize));
        if (d.hudFontSize != null) hudFontSize = Math.max(8, Math.min(32, d.hudFontSize));
        if (d.startupProfile != null && d.startupProfile.length() <= 32
                && (d.startupProfile.isEmpty() || d.startupProfile.matches("[A-Za-z0-9 _-]{1,32}")))
            startupProfile = d.startupProfile;
        KeybindManager.syncLegacyKeys();
        KeybindManager.resetTransientState();
        if (wasFreecamEnabled != Module.FREECAM.enabled) Freecam.set(Module.FREECAM.enabled);
        if (wasFullbrightEnabled && !Module.FULLBRIGHT.enabled) CreeperClient.clearNightVision();
        Esp.reset();
    }

    private static final int GLFW_KEY_LAST = 348, RIGHT_SHIFT_KEY = 344;

    private static Map<String, List<String>> copyRelations(Map<String, Set<String>> source) {
        Map<String, List<String>> copy = new TreeMap<>();
        source.forEach((module, targets) -> copy.put(module, targets.stream().sorted().toList()));
        return copy;
    }

    private static boolean validBinding(KeybindManager.Binding binding) {
        if (binding == null || binding.module == null || KeybindManager.findModule(binding.module) == null
                || binding.module.equals(Module.SELFDESTRUCT.name)) return false;
        if (binding.key < -1 || binding.key > GLFW_KEY_LAST || binding.mouse < -1 || binding.mouse > 7
                || (binding.key >= 0 && binding.mouse >= 0) || (binding.modifiers & ~7) != 0
                || binding.delayTicks < 0 || binding.delayTicks > 200) return false;
        if (binding.key == RIGHT_SHIFT_KEY) return false;
        binding.activation = KeybindManager.normalizedMode(binding.activation);
        if (!List.of("Any", "InGame", "Singleplayer", "Multiplayer", "overworld", "the_nether", "the_end")
                .contains(binding.context)) binding.context = "Any";
        if (!List.of("Always", "HealthBelow", "HungerBelow", "OnGround", "Moving", "UsingItem")
                .contains(binding.condition)) binding.condition = "Always";
        binding.conditionValue = Math.max(1, Math.min(20, binding.conditionValue));
        return true;
    }

    private static boolean validGroup(KeybindManager.ModuleGroup group) {
        return group != null && group.name != null && group.name.matches("[A-Za-z0-9 _-]{1,32}")
                && validInput(group.key, group.mouse, group.modifiers)
                && group.delayTicks >= 0 && group.delayTicks <= 200
                && group.modules != null && group.modules.stream().anyMatch(name ->
                KeybindManager.findModule(name) != null && !name.equals(Module.SELFDESTRUCT.name))
                && group.modules.stream().allMatch(name ->
                KeybindManager.findModule(name) != null && !name.equals(Module.SELFDESTRUCT.name));
    }

    private static boolean validSequence(KeybindManager.Sequence sequence) {
        return sequence != null && sequence.name != null && sequence.name.matches("[A-Za-z0-9 _-]{1,32}")
                && KeybindManager.findModule(sequence.module) != null
                && !sequence.module.equals(Module.SELFDESTRUCT.name)
                && sequence.steps != null && sequence.steps.size() >= 2 && sequence.steps.size() <= 8
                && sequence.delayTicks >= 0 && sequence.delayTicks <= 200
                && sequence.windowMillis >= 100 && sequence.windowMillis <= 5000
                && sequence.steps.stream().allMatch(step -> step != null && validInput(step.key, step.mouse, step.modifiers)
                && (step.key >= 0 || step.mouse >= 0));
    }

    private static boolean validMacro(KeybindManager.Macro macro) {
        return macro != null && macro.name != null && macro.name.matches("[A-Za-z0-9 _-]{1,32}")
                && validInput(macro.key, macro.mouse, macro.modifiers)
                && macro.delayTicks >= 0 && macro.delayTicks <= 200
                && macro.actions != null && macro.actions.size() <= 64
                && macro.actions.stream().allMatch(action -> action != null
                && KeybindManager.findModule(action.module) != null && !action.module.equals(Module.SELFDESTRUCT.name)
                && action.delayTicks >= 0 && action.delayTicks <= 200);
    }

    private static boolean validInput(int key, int mouse, int modifiers) {
        return key >= -1 && key <= GLFW_KEY_LAST && mouse >= -1 && mouse <= 7
                && !(key >= 0 && mouse >= 0) && !(key == RIGHT_SHIFT_KEY)
                && (modifiers & ~7) == 0;
    }

    private static KeybindManager.ModuleGroup copyGroup(KeybindManager.ModuleGroup source) {
        KeybindManager.ModuleGroup copy = new KeybindManager.ModuleGroup(source.name);
        copy.key = source.key; copy.mouse = source.mouse; copy.modifiers = source.modifiers;
        copy.delayTicks = source.delayTicks; copy.modules.addAll(source.modules);
        return copy;
    }

    private static KeybindManager.Sequence copySequence(KeybindManager.Sequence source) {
        KeybindManager.Sequence copy = new KeybindManager.Sequence();
        copy.name = source.name; copy.module = source.module; copy.windowMillis = source.windowMillis;
        copy.delayTicks = source.delayTicks;
        for (KeybindManager.KeyStep step : source.steps)
            copy.steps.add(new KeybindManager.KeyStep(step.key, step.mouse, step.modifiers));
        return copy;
    }

    private static KeybindManager.Macro copyMacro(KeybindManager.Macro source) {
        KeybindManager.Macro copy = new KeybindManager.Macro();
        copy.name = source.name; copy.key = source.key; copy.mouse = source.mouse;
        copy.modifiers = source.modifiers; copy.delayTicks = source.delayTicks;
        for (KeybindManager.MacroAction action : source.actions)
            copy.actions.add(new KeybindManager.MacroAction(action.module, action.enabled, action.delayTicks));
        return copy;
    }

    private static boolean knownHudElement(String name) {
        return List.of("Info", "EffectsHUD", "ActiveModules", "ArmorHUD", "DurabilityAlert",
                "TotemCounter", "PingDisplay", "CPSDisplay", "Keystrokes", "ReachDisplay",
                "InventoryHUD", "SessionInfo", "ServerInfo", "KeybindHUD", "Notifications",
                "KeybindVisualizer", "ShulkerPreview", "EnchantmentHelper", "PerformanceMonitor",
                "DeathCoordinates").contains(name);
    }

    public static HudSettings getHudSettings(String name) {
        return hudElements.computeIfAbsent(name, key -> switch (key) {
            case "Info" -> {
                HudSettings settings = new HudSettings(4, 4, 0xFF55FF55);
                settings.background = false;
                yield settings;
            }
            case "EffectsHUD" -> new HudSettings(effectsHudX, effectsHudY, effectsHudColor);
            case "ActiveModules" -> new HudSettings(-1, 4, 0xFF55FF55);
            case "ArmorHUD" -> new HudSettings(4, 28, 0xFFFFFFFF);
            case "DurabilityAlert" -> new HudSettings(4, 52, 0xFFFFAA55);
            case "TotemCounter" -> new HudSettings(4, 76, 0xFFFFFF55);
            case "PingDisplay" -> new HudSettings(4, 100, 0xFF55FFFF);
            case "CPSDisplay" -> new HudSettings(4, 124, 0xFFFF7777);
            case "Keystrokes" -> new HudSettings(4, 148, 0xFFAAFFAA);
            case "ReachDisplay" -> new HudSettings(4, 172, 0xFFCCAAFF);
            case "InventoryHUD" -> new HudSettings(4, 196, 0xFFFFCC66);
            case "SessionInfo" -> new HudSettings(4, 220, 0xFF99DDFF);
            case "ServerInfo" -> new HudSettings(4, 244, 0xFF88FFCC);
            case "KeybindHUD" -> new HudSettings(4, 268, 0xFF66DDFF);
            default -> new HudSettings(4, 292, 0xFF55FFAA);
        });
    }

    private static String profileName(String name) {
        String normalized = name == null ? "" : name.trim();
        if (!normalized.matches("[A-Za-z0-9 _-]{1,32}"))
            throw new IllegalArgumentException("Profile names may use 1-32 letters, numbers, spaces, _ or -.");
        return normalized;
    }

    private static Path profilePath(String name) {
        return PROFILES.resolve(profileName(name) + ".json");
    }

    private static void replaceSafeIds(Set<String> target, Set<String> source) {
        target.clear();
        for (String id : source)
            if (id != null && id.length() <= 128 && id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) target.add(id);
    }

    public static List<String> profiles() throws java.io.IOException {
        if (!Files.isDirectory(PROFILES)) return List.of();
        try (var paths = Files.list(PROFILES)) {
            return paths.filter(Files::isRegularFile).map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(".json")).map(n -> n.substring(0, n.length() - 5)).sorted().toList();
        }
    }

    public static void setStartupProfile(String name) throws java.io.IOException {
        if (name == null || name.isEmpty()) {
            startupProfile = "";
        } else {
            String safe = profileName(name);
            if (!Files.isRegularFile(profilePath(safe)))
                throw new java.io.IOException("Startup profile does not exist.");
            startupProfile = safe;
        }
        saveStrict();
    }

    public static void saveProfile(String name) throws java.io.IOException {
        Files.createDirectories(PROFILES);
        Data profile = snapshot();
        profile.friends = null;
        Files.writeString(profilePath(name), new Gson().toJson(profile), StandardOpenOption.CREATE_NEW);
    }

    public static void loadProfile(String name) throws java.io.IOException {
        Data d = new Gson().fromJson(Files.readString(profilePath(name)), Data.class);
        if (d == null) throw new java.io.IOException("Profile is invalid.");
        Data previous = snapshot();
        try {
            d.friends = previous.friends;
            apply(d);
            saveStrict();
        } catch (RuntimeException | java.io.IOException e) {
            apply(previous);
            throw e;
        }
    }

    public static List<String> previewProfile(String name) throws java.io.IOException {
        Gson gson = new Gson();
        JsonObject current = gson.toJsonTree(snapshot()).getAsJsonObject();
        JsonObject saved = gson.fromJson(Files.readString(profilePath(name)), JsonObject.class);
        if (saved == null) throw new java.io.IOException("Profile is invalid.");
        Set<String> keys = new TreeSet<>(current.keySet());
        keys.addAll(saved.keySet());
        keys.remove("friends");
        return keys.stream().filter(key -> !Objects.equals(current.get(key), saved.get(key))).toList();
    }

    public static List<String> quickProfiles() {
        return List.of("Survival", "Combat", "Building");
    }

    private static Set<String> quickProfileModules(String name) {
        return switch (name) {
            case "Survival" -> Set.of(Module.AUTOTOTEM.name, Module.AUTOEAT.name, Module.RESPAWN.name,
                    Module.SPRINT.name, Module.ARMORHUD.name, Module.DURABILITYALERT.name,
                    Module.TOTEMCOUNTER.name, Module.INFO.name, Module.WAYPOINTS.name,
                    Module.DEATHCOORDS.name, Module.INVENTORYHUD.name, Module.PERFORMANCEMONITOR.name);
            case "Combat" -> Set.of(Module.AUTOTOOL.name, Module.AUTOTOTEM.name, Module.AUTOSHIELD.name,
                    Module.AUTOPOTION.name, Module.AUTOCRYSTAL.name, Module.TRIGGER.name,
                    Module.AIMASSIST.name, Module.PLAYERESP.name, Module.NAMETAGS.name,
                    Module.TRACERS.name, Module.ARMORHUD.name, Module.TOTEMCOUNTER.name,
                    Module.PERFORMANCEMONITOR.name);
            case "Building" -> Set.of(Module.AUTOTOOL.name, Module.INVENTORYMANAGER.name,
                    Module.ARMORMANAGER.name, Module.SAFEWALK.name, Module.WAYPOINTS.name,
                    Module.INFO.name, Module.INVENTORYHUD.name, Module.KEYBINDHUD.name);
            default -> throw new IllegalArgumentException("Unknown quick profile: " + name);
        };
    }

    public static List<String> previewQuickProfile(String name) {
        Set<String> desired = ModuleDependencyManager.expandModuleSet(quickProfileModules(name));
        Set<String> current = new HashSet<>();
        for (Module module : Module.ALL) if (module.enabled && module != Module.SELFDESTRUCT) current.add(module.name);
        List<String> enable = desired.stream().filter(module -> !current.contains(module)).sorted().toList();
        List<String> disable = current.stream().filter(module -> !desired.contains(module)).sorted().toList();
        return List.of("Enable: " + (enable.isEmpty() ? "none" : String.join(", ", enable)),
                "Disable: " + (disable.isEmpty() ? "none" : String.join(", ", disable)));
    }

    public static void applyQuickProfile(String name) throws java.io.IOException {
        Set<String> previous = new HashSet<>();
        for (Module module : Module.ALL) if (module.enabled && module != Module.SELFDESTRUCT) previous.add(module.name);
        try {
            ModuleDependencyManager.applyModuleSet(quickProfileModules(name));
            saveStrict();
        } catch (RuntimeException | java.io.IOException e) {
            ModuleDependencyManager.applyModuleSet(previous);
            throw e;
        }
    }

    public static void renameProfile(String oldName, String newName) throws java.io.IOException {
        Files.move(profilePath(oldName), profilePath(newName));
    }

    public static void deleteProfile(String name) throws java.io.IOException {
        Files.delete(profilePath(name));
    }

    public static Path exportConfig() throws java.io.IOException {
        Files.writeString(EXPORT_FILE, new Gson().toJson(snapshot()), StandardOpenOption.CREATE_NEW);
        return EXPORT_FILE;
    }

    public static Path exportFile() {
        return EXPORT_FILE;
    }

    public static void importConfig() throws java.io.IOException {
        Data imported = new Gson().fromJson(Files.readString(EXPORT_FILE), Data.class);
        Data previous = snapshot();
        try {
            apply(imported);
            saveStrict();
        } catch (RuntimeException | java.io.IOException e) {
            apply(previous);
            throw e;
        }
    }

    public static List<String> compareWithExport() throws java.io.IOException {
        if (!Files.isRegularFile(EXPORT_FILE)) throw new java.io.IOException("Export file does not exist.");
        Gson gson = new Gson();
        JsonObject current = gson.toJsonTree(snapshot()).getAsJsonObject();
        JsonObject exported = gson.fromJson(Files.readString(EXPORT_FILE), JsonObject.class);
        if (exported == null) throw new java.io.IOException("Export file is invalid.");
        Set<String> keys = new TreeSet<>(current.keySet());
        keys.addAll(exported.keySet());
        return keys.stream().filter(key -> !Objects.equals(current.get(key), exported.get(key))).toList();
    }

    public static List<Path> backups() throws java.io.IOException {
        if (!Files.isDirectory(BACKUPS)) return List.of();
        try (var paths = Files.list(BACKUPS)) {
            return paths.filter(Files::isRegularFile).sorted(
                    Comparator.comparingLong((Path path) -> path.toFile().lastModified()).reversed()).toList();
        }
    }

    public static void restoreLatestBackup() throws java.io.IOException {
        List<Path> paths = backups();
        if (paths.isEmpty()) throw new java.io.IOException("No configuration backup is available.");
        Data previous = new Gson().fromJson(Files.readString(paths.getFirst()), Data.class);
        Data current = snapshot();
        try {
            apply(previous);
            saveStrict();
        } catch (RuntimeException | java.io.IOException e) {
            apply(current);
            throw e;
        }
    }

    private static Path namedPath(Path folder, String name) throws java.io.IOException {
        Files.createDirectories(folder);
        return folder.resolve(profileName(name) + ".json");
    }

    private static class KeybindProfile {
        Integer version;
        List<KeybindManager.Binding> bindings;
        List<KeybindManager.ModuleGroup> groups;
        List<KeybindManager.Sequence> sequences;
        List<KeybindManager.Macro> macros;
        Integer emergencyKey, emergencyModifiers;
    }

    public static void saveKeybindProfile(String name) throws java.io.IOException {
        KeybindProfile profile = new KeybindProfile();
        profile.version = 2;
        profile.bindings = KeybindManager.BINDINGS.stream().map(KeybindManager.Binding::copy).toList();
        profile.groups = KeybindManager.GROUPS.stream().map(Config::copyGroup).toList();
        profile.sequences = KeybindManager.SEQUENCES.stream().map(Config::copySequence).toList();
        profile.macros = KeybindManager.MACROS.stream().map(Config::copyMacro).toList();
        profile.emergencyKey = KeybindManager.emergencyKey;
        profile.emergencyModifiers = KeybindManager.emergencyModifiers;
        Files.writeString(namedPath(KEYBIND_PROFILES, name), new Gson().toJson(profile), StandardOpenOption.CREATE_NEW);
    }

    public static List<String> keybindProfiles() throws java.io.IOException {
        return listProfileNames(KEYBIND_PROFILES);
    }

    public static void loadKeybindProfile(String name) throws java.io.IOException {
        KeybindProfile profile = new Gson().fromJson(Files.readString(namedPath(KEYBIND_PROFILES, name)), KeybindProfile.class);
        if (profile == null || profile.bindings == null) throw new java.io.IOException("Keybind profile is invalid.");
        List<KeybindManager.Binding> safe = new ArrayList<>();
        for (KeybindManager.Binding binding : profile.bindings)
            if (validBinding(binding)) safe.add(binding.copy());
        KeybindManager.BINDINGS.clear();
        KeybindManager.BINDINGS.addAll(safe);
        KeybindManager.GROUPS.clear();
        if (profile.groups != null) for (KeybindManager.ModuleGroup group : profile.groups)
            if (validGroup(group)) KeybindManager.GROUPS.add(copyGroup(group));
        KeybindManager.SEQUENCES.clear();
        if (profile.sequences != null) for (KeybindManager.Sequence sequence : profile.sequences)
            if (validSequence(sequence)) KeybindManager.SEQUENCES.add(copySequence(sequence));
        KeybindManager.MACROS.clear();
        if (profile.macros != null) for (KeybindManager.Macro macro : profile.macros)
            if (validMacro(macro)) KeybindManager.MACROS.add(copyMacro(macro));
        if (profile.emergencyKey != null && profile.emergencyKey >= -1
                && profile.emergencyKey <= GLFW_KEY_LAST && profile.emergencyKey != RIGHT_SHIFT_KEY)
            KeybindManager.emergencyKey = profile.emergencyKey;
        if (profile.emergencyModifiers != null && (profile.emergencyModifiers & ~7) == 0)
            KeybindManager.emergencyModifiers = profile.emergencyModifiers;
        KeybindManager.recordingMacro = null;
        KeybindManager.syncLegacyKeys();
        KeybindManager.resetTransientState();
        save();
    }

    private static class GuiProfile {
        Float scale;
        Integer offsetX, offsetY, accent;
        Boolean blur, sounds;
        Float blurIntensity;
        String fontPath;
        Integer fontSize;
        List<String> categoryOrder;
        Map<String, PanelPosition> modulePanelPositions;
    }

    private static class HudProfile {
        Map<String, HudSettings> elements;
        Integer effectsColor, effectsTextSize;
        Float effectsScale;
        Boolean effectsBackground, effectsDuration;
        String effectsSort;
        String fontPath;
        Integer fontSize;
    }

    private static class ModuleProfile {
        Integer version;
        String module;
        Boolean enabled;
        JsonObject settings;
        List<KeybindManager.Binding> bindings;
    }

    private static List<String> moduleSettingsFields(Module module) {
        if (module == Module.TRIGGER) return List.of("playersOnly");
        if (module == Module.MACETRIGGER) return List.of("maceTriggerRange");
        if (module == Module.AUTOCLICKER) return List.of("autoClicker");
        if (module == Module.PLAYERESP) return List.of("playerEspShowFriends");
        if (module == Module.NAMETAGS) return List.of("nametagsShowFriends");
        if (module == Module.TRACERS) return List.of("tracersShowFriends");
        if (module == Module.REACHDISPLAY) return List.of("reachDisplayShowFriends");
        if (module == Module.AUTOTOTEM) return List.of("totemHealth", "autoTotemSwapDelayMs");
        if (module == Module.AUTOSHIELD) return List.of("shieldHealth", "shieldRange");
        if (module == Module.AUTOPOTION) return List.of("potionHealth", "potionBuffs", "potionDelay",
                "potionEffects", "potionPriority", "potionIgnore");
        if (module == Module.AUTOCRYSTAL) return List.of("crystalRange", "crystalMinDamage",
                "crystalMaxSelfDamage", "crystalDelay", "crystalTargetPriority", "crystalPlace", "crystalBreak");
        if (module == Module.ANCHORMACRO) return List.of("anchorMacroDelay");
        if (module == Module.CRYSTALOPTIMIZER) return List.of("crystalOptimizerTickReduction");
        if (module == Module.WTAP) return List.of("wTapReleaseDelayMs", "wTapRepressDelayMs",
                "wTapOnlyWhileSprinting", "wTapRequireForwardMovement");
        if (module == Module.SAFEANCHOR) return List.of("safeAnchorPlacementDelayMs",
                "safeAnchorFillDelayMs", "safeAnchorDetonationDelayMs", "safeAnchorPlacementRange", "safeAnchorAutoSwitch",
                "safeAnchorRestoreSlot", "safeAnchorRequireCharged", "safeAnchorSafetyCheck");
        if (module == Module.STUNSLAM)
            return List.of("stunSlamMinFall", "stunSlamSwapBackAfterMs", "stunSlamMaceHitDelayMs");
        if (module == Module.BREACHSWAP) return List.of("breachSwapRange", "breachSwapTimeout");
        if (module == Module.PEARLCATCH) return List.of("pearlCatchDelay", "pearlCatchMode");
        if (module == Module.LUNGESWAP) return List.of("lungeSwapRange", "lungeSwapDelayMs");
        if (module == Module.AUTOEAT) return List.of("eatHunger");
        if (module == Module.AIMASSIST) return List.of("aimRange", "aimFov", "aimStrength", "aimPlayersOnly", "aimPriority");
        if (module == Module.AUTOMINE) return List.of("mineRange", "mineBlocks");
        if (module == Module.ZOOM) return List.of("zoomMultiplier");
        if (module == Module.NAMEPROTECT) return List.of("fakeName");
        if (module == Module.BLOCKESP) return List.of("blocks");
        if (module == Module.ELYTRAFLY) return List.of("elytraSpeed");
        if (module == Module.INVENTORYMANAGER) return List.of("inventorySlots", "inventoryPriority", "inventoryIgnore",
                "inventoryUseMainInventory", "inventorySortToolTier", "inventorySortStacks");
        if (module == Module.ARMORMANAGER) return List.of("armorManagerDelay", "armorManagerMinDurability");
        if (module == Module.CHESTSTEALER) return List.of("chestStealerDelay", "chestStealerValuablesOnly");
        if (module == Module.AUTOCRAFT) return List.of("autoCraftDelay");
        if (module == Module.DEATHCOORDS) return List.of("deathCoordinates");
        if (module == Module.SHULKPREVIEW) return List.of("shulkerPreviewLines");
        if (module == Module.EFFECTSHUD) return List.of("effectsHudX", "effectsHudY", "effectsHudScale",
                "effectsHudTextSize", "effectsHudBackground", "effectsHudColor", "effectsHudSort",
                "effectsHudShowDuration");
        if (module == Module.WAYPOINTS) return List.of("waypoints");
        if (module == Module.DURABILITYALERT) return List.of("durabilityAlertPercent");
        if (module == Module.ANTIAFK) return List.of("antiAfkInterval");
        return List.of();
    }

    private static String moduleHudElement(Module module) {
        if (module == Module.INFO) return "Info";
        if (module == Module.GUI) return "ActiveModules";
        if (module == Module.EFFECTSHUD) return "EffectsHUD";
        if (module == Module.ARMORHUD) return "ArmorHUD";
        if (module == Module.DURABILITYALERT) return "DurabilityAlert";
        if (module == Module.TOTEMCOUNTER) return "TotemCounter";
        if (module == Module.PINGDISPLAY) return "PingDisplay";
        if (module == Module.CPSDISPLAY) return "CPSDisplay";
        if (module == Module.KEYSTROKES) return "Keystrokes";
        if (module == Module.REACHDISPLAY) return "ReachDisplay";
        if (module == Module.INVENTORYHUD) return "InventoryHUD";
        if (module == Module.SESSIONINFO) return "SessionInfo";
        if (module == Module.SERVERINFO) return "ServerInfo";
        if (module == Module.KEYBINDHUD) return "KeybindHUD";
        if (module == Module.KEYBINDVISUALIZER) return "KeybindVisualizer";
        if (module == Module.SHULKPREVIEW) return "ShulkerPreview";
        if (module == Module.ENCHANTMENTHELPER) return "EnchantmentHelper";
        if (module == Module.PERFORMANCEMONITOR) return "PerformanceMonitor";
        if (module == Module.NOTIFICATIONS) return "Notifications";
        if (module == Module.DEATHCOORDS) return "DeathCoordinates";
        return null;
    }

    public static void saveModuleProfile(Module module, String name) throws java.io.IOException {
        if (module == null || module == Module.SELFDESTRUCT)
            throw new IllegalArgumentException("Select a valid module.");
        Gson gson = new Gson();
        JsonObject snapshot = gson.toJsonTree(snapshot()).getAsJsonObject();
        ModuleProfile profile = new ModuleProfile();
        profile.version = 1;
        profile.module = module.name;
        profile.enabled = module.enabled;
        profile.bindings = KeybindManager.BINDINGS.stream().filter(binding -> module.name.equals(binding.module))
                .map(KeybindManager.Binding::copy).toList();
        profile.settings = new JsonObject();
        for (String field : moduleSettingsFields(module))
            if (snapshot.has(field)) profile.settings.add(field, snapshot.get(field).deepCopy());
        String hudElement = moduleHudElement(module);
        if (hudElement != null && snapshot.has("hudElements")) {
            JsonObject hud = snapshot.getAsJsonObject("hudElements");
            JsonObject one = new JsonObject();
            if (hud.has(hudElement)) one.add(hudElement, hud.get(hudElement).deepCopy());
            profile.settings.add("hudElements", one);
        }
        Path folder = MODULE_PROFILES.resolve(module.name);
        Files.createDirectories(folder);
        Files.writeString(namedPath(folder, name), gson.toJson(profile), StandardOpenOption.CREATE_NEW);
    }

    public static void loadModuleProfile(Module module, String name) throws java.io.IOException {
        if (module == null || module == Module.SELFDESTRUCT)
            throw new IllegalArgumentException("Select a valid module.");
        Path path = namedPath(MODULE_PROFILES.resolve(module.name), name);
        Gson gson = new Gson();
        ModuleProfile profile = gson.fromJson(Files.readString(path), ModuleProfile.class);
        if (profile == null || !module.name.equals(profile.module) || profile.settings == null
                || profile.bindings == null) throw new java.io.IOException("Module profile is invalid.");
        Data current = snapshot();
        JsonObject merged = gson.toJsonTree(current).getAsJsonObject();
        for (String field : moduleSettingsFields(module))
            if (profile.settings.has(field)) merged.add(field, profile.settings.get(field).deepCopy());
        if (module == Module.STUNSLAM && !profile.settings.has("stunSlamSwapBackAfterMs")
                && profile.settings.has("stunSlamSwapBackDelay")) {
            Integer legacyTicks = gson.fromJson(profile.settings.get("stunSlamSwapBackDelay"), Integer.class);
            if (legacyTicks != null)
                merged.add("stunSlamSwapBackAfterMs",
                        gson.toJsonTree(StunSlamFlow.legacyTicksToMilliseconds(legacyTicks)));
        }
        String hudElement = moduleHudElement(module);
        if (hudElement != null && profile.settings.has("hudElements")) {
            JsonObject hud = merged.getAsJsonObject("hudElements");
            JsonObject saved = profile.settings.getAsJsonObject("hudElements");
            if (saved.has(hudElement)) hud.add(hudElement, saved.get(hudElement).deepCopy());
        }
        Set<String> enabled = current.enabled == null ? new HashSet<>() : new HashSet<>(current.enabled);
        if (Boolean.TRUE.equals(profile.enabled)) enabled.add(module.name); else enabled.remove(module.name);
        merged.add("enabled", gson.toJsonTree(enabled));
        List<KeybindManager.Binding> bindings = new ArrayList<>(KeybindManager.BINDINGS.stream()
                .filter(binding -> !module.name.equals(binding.module)).map(KeybindManager.Binding::copy).toList());
        for (KeybindManager.Binding binding : profile.bindings)
            if (module.name.equals(binding.module) && validBinding(binding)) bindings.add(binding.copy());
        merged.add("keybinds", gson.toJsonTree(bindings));
        Data previous = current;
        try {
            apply(gson.fromJson(merged, Data.class));
            saveStrict();
        } catch (RuntimeException | java.io.IOException e) {
            apply(previous);
            throw e;
        }
    }

    public static List<String> moduleProfiles(Module module) throws java.io.IOException {
        if (module == null || module == Module.SELFDESTRUCT) return List.of();
        return listProfileNames(MODULE_PROFILES.resolve(module.name));
    }

    public static void deleteModuleProfile(Module module, String name) throws java.io.IOException {
        if (module == null || module == Module.SELFDESTRUCT)
            throw new IllegalArgumentException("Select a valid module.");
        Files.delete(namedPath(MODULE_PROFILES.resolve(module.name), name));
    }

    public static void saveGuiProfile(String name) throws java.io.IOException {
        GuiProfile profile = new GuiProfile();
        profile.scale = guiScale; profile.offsetX = guiOffsetX; profile.offsetY = guiOffsetY; profile.accent = guiAccentColor;
        profile.blur = guiBlur; profile.sounds = guiSounds; profile.blurIntensity = guiBlurIntensity;
        profile.fontPath = guiFontPath; profile.fontSize = guiFontSize;
        profile.categoryOrder = new ArrayList<>(categoryOrder);
        profile.modulePanelPositions = new HashMap<>();
        modulePanelPositions.forEach((key, value) ->
                profile.modulePanelPositions.put(key, new PanelPosition(value.x, value.y)));
        Files.writeString(namedPath(GUI_PROFILES, name), new Gson().toJson(profile), StandardOpenOption.CREATE_NEW);
    }

    public static void loadGuiProfile(String name) throws java.io.IOException {
        GuiProfile profile = new Gson().fromJson(Files.readString(namedPath(GUI_PROFILES, name)), GuiProfile.class);
        if (profile == null) throw new java.io.IOException("GUI profile is invalid.");
        if (profile.scale != null && Float.isFinite(profile.scale)) guiScale = Math.max(0.65f, Math.min(1.5f, profile.scale));
        if (profile.offsetX != null) guiOffsetX = Math.max(-800, Math.min(800, profile.offsetX));
        if (profile.offsetY != null) guiOffsetY = Math.max(-500, Math.min(500, profile.offsetY));
        if (profile.accent != null) guiAccentColor = 0xFF000000 | (profile.accent & 0x00FFFFFF);
        if (profile.blur != null) guiBlur = profile.blur;
        if (profile.sounds != null) guiSounds = profile.sounds;
        if (profile.blurIntensity != null && Float.isFinite(profile.blurIntensity))
            guiBlurIntensity = Math.max(0f, Math.min(1f, profile.blurIntensity));
        if (profile.fontPath != null && profile.fontPath.length() <= 2048) guiFontPath = profile.fontPath;
        if (profile.fontSize != null) guiFontSize = Math.max(8, Math.min(32, profile.fontSize));
        if (profile.categoryOrder != null) {
            categoryOrder.clear();
            for (String title : profile.categoryOrder)
                if (Module.categoryTitles().contains(title) && !categoryOrder.contains(title)) categoryOrder.add(title);
            for (String title : Module.categoryTitles()) if (!categoryOrder.contains(title)) categoryOrder.add(title);
        }
        if (profile.modulePanelPositions != null) {
            modulePanelPositions.clear();
            profile.modulePanelPositions.forEach((key, value) -> {
                if (Module.categoryTitles().contains(key) && value != null)
                    modulePanelPositions.put(key, new PanelPosition(
                            Math.max(0, Math.min(10000, value.x)), Math.max(0, Math.min(10000, value.y))));
            });
        }
        save();
    }

    public static void saveHudProfile(String name) throws java.io.IOException {
        HudProfile profile = new HudProfile();
        profile.elements = new HashMap<>();
        hudElements.forEach((key, value) -> profile.elements.put(key, value.copy()));
        profile.effectsColor = effectsHudColor; profile.effectsTextSize = effectsHudTextSize;
        profile.effectsScale = effectsHudScale; profile.effectsBackground = effectsHudBackground;
        profile.effectsDuration = effectsHudShowDuration; profile.effectsSort = effectsHudSort;
        profile.fontPath = hudFontPath; profile.fontSize = hudFontSize;
        Files.writeString(namedPath(HUD_PROFILES, name), new Gson().toJson(profile), StandardOpenOption.CREATE_NEW);
    }

    public static void loadHudProfile(String name) throws java.io.IOException {
        HudProfile profile = new Gson().fromJson(Files.readString(namedPath(HUD_PROFILES, name)), HudProfile.class);
        if (profile == null) throw new java.io.IOException("HUD profile is invalid.");
        if (profile.elements != null) {
            hudElements.clear();
            profile.elements.forEach((key, value) -> {
                if (knownHudElement(key) && value != null) hudElements.put(key, value.copy());
            });
        }
        HudSettings effects = hudElements.get("EffectsHUD");
        if (effects != null) {
            effectsHudX = effects.x;
            effectsHudY = effects.y;
            effectsHudColor = effects.color;
            effectsHudTextSize = effects.textSize;
            effectsHudScale = effects.scale;
            effectsHudBackground = effects.background;
        }
        if (profile.effectsColor != null) effectsHudColor = 0xFF000000 | (profile.effectsColor & 0x00FFFFFF);
        if (profile.effectsTextSize != null) effectsHudTextSize = Math.max(8, Math.min(24, profile.effectsTextSize));
        if (profile.effectsScale != null && Float.isFinite(profile.effectsScale))
            effectsHudScale = Math.max(0.5f, Math.min(3f, profile.effectsScale));
        if (profile.effectsBackground != null) effectsHudBackground = profile.effectsBackground;
        if (profile.effectsDuration != null) effectsHudShowDuration = profile.effectsDuration;
        if (profile.effectsSort != null && List.of("name", "duration", "amplifier").contains(profile.effectsSort))
            effectsHudSort = profile.effectsSort;
        if (profile.fontPath != null && profile.fontPath.length() <= 2048) hudFontPath = profile.fontPath;
        if (profile.fontSize != null) hudFontSize = Math.max(8, Math.min(32, profile.fontSize));
        save();
    }

    public static List<String> guiProfiles() throws java.io.IOException { return listProfileNames(GUI_PROFILES); }
    public static List<String> hudProfiles() throws java.io.IOException { return listProfileNames(HUD_PROFILES); }

    private static List<String> listProfileNames(Path directory) throws java.io.IOException {
        if (!Files.isDirectory(directory)) return List.of();
        try (var paths = Files.list(directory)) {
            return paths.filter(Files::isRegularFile).map(path -> path.getFileName().toString())
                    .filter(file -> file.endsWith(".json")).map(file -> file.substring(0, file.length() - 5))
                    .sorted().toList();
        }
    }

    public static void resetAll() {
        ModuleDependencyManager.resetDefaults();
        fakeName = "Creeper";
        playersOnly = false;
        playerEspShowFriends = nametagsShowFriends = tracersShowFriends = reachDisplayShowFriends = true;
        totemHealth = 8;
        autoTotemSwapDelayMs = 0;
        eatHunger = 16;
        shieldHealth = 10;
        potionHealth = 8;
        armorManagerDelay = 10;
        armorManagerMinDurability = 15;
        chestStealerDelay = 4;
        chestStealerValuablesOnly = false;
        autoCraftDelay = 4;
        shulkerPreviewLines = 8;
        deathCoordinates.clear();
        KeybindManager.GROUPS.clear();
        KeybindManager.SEQUENCES.clear();
        KeybindManager.MACROS.clear();
        KeybindManager.emergencyKey = -1;
        KeybindManager.emergencyModifiers = 0;
        KeybindManager.recordingMacro = null;
        potionBuffs = true;
        resetPotionSettings();
        resetCrystalSettings();
        autoClicker = new AutoClickerSettings();
        stunSlamMinFall = 3.0f;
        stunSlamSwapBackAfterMs = 150;
        stunSlamMaceHitDelayMs = 0;
        breachSwapRange = lungeSwapRange = 4.5f;
        lungeSwapDelayMs = 0;
        breachSwapTimeout = 60;
        pearlCatchDelay = 3;
        pearlCatchMode = "up";
        anchorMacroDelay = 2;
        crystalOptimizerTickReduction = 2;
        wTapReleaseDelayMs = 50;
        wTapRepressDelayMs = 50;
        wTapOnlyWhileSprinting = true;
        wTapRequireForwardMovement = true;
        safeAnchorPlacementDelayMs = 50;
        safeAnchorFillDelayMs = 50;
        safeAnchorDetonationDelayMs = 50;
        safeAnchorPlacementRange = 5f;
        safeAnchorAutoSwitch = true;
        safeAnchorRestoreSlot = true;
        safeAnchorRequireCharged = true;
        safeAnchorSafetyCheck = true;
        resetInventorySettings();
        resetEffectsHudSettings();
        zoomMultiplier = 4;
        aimRange = 4.0f;
        aimFov = 90;
        aimStrength = 25;
        aimPlayersOnly = true;
        aimPriority = "nearest";
        mineRange = 4.5f;
        shieldRange = 4.5f;
        elytraSpeed = 0.4f;
        guiScale = 1f;
        guiOffsetX = guiOffsetY = 0;
        guiAccentColor = 0xFF3BD64A;
        guiBlur = false;
        guiSounds = false;
        guiBlurIntensity = 1f;
        guiFontPath = hudFontPath = "";
        guiFontSize = hudFontSize = 11;
        startupProfile = "";
        categoryOrder.clear();
        categoryOrder.addAll(Module.categoryTitles());
        modulePanelPositions.clear();
        durabilityAlertPercent = 20;
        antiAfkInterval = 200;
        maceTriggerRange = 3.5f;
        favorites.clear();
        recentModules.clear();
        hudElements.clear();
        KeybindManager.BINDINGS.clear();
        KeybindManager.resetTransientState();
        blocks.clear();
        blocks.addAll(List.of("minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", "minecraft:ancient_debris"));
        mineBlocks.clear();
        mineBlocks.addAll(List.of("minecraft:stone", "minecraft:deepslate"));
        for (Module module : Module.ALL) {
            if (module == Module.FREECAM && module.enabled) Freecam.set(false);
            if (module == Module.FULLBRIGHT && module.enabled) CreeperClient.clearNightVision();
            module.enabled = false;
            module.key = -1;
            module.favorite = false;
        }
        Module.GUI.enabled = true;
        Esp.reset();
        WaypointManager.resetAppearance();
        save();
    }

    public static void resetModule(Module module) {
        resetModule(module, true);
    }

    private static void resetModule(Module module, boolean persist) {
        String hudElement = moduleHudElement(module);
        if (hudElement != null) hudElements.remove(hudElement);
        if (module == Module.TRIGGER) playersOnly = false;
        else if (module == Module.AUTOCLICKER) autoClicker = new AutoClickerSettings();
        else if (module == Module.PLAYERESP) playerEspShowFriends = true;
        else if (module == Module.NAMETAGS) nametagsShowFriends = true;
        else if (module == Module.TRACERS) tracersShowFriends = true;
        else if (module == Module.REACHDISPLAY) reachDisplayShowFriends = true;
        else if (module == Module.AUTOTOTEM) {
            totemHealth = 8;
            autoTotemSwapDelayMs = 0;
        }
        else if (module == Module.AUTOSHIELD) { shieldHealth = 10; shieldRange = 4.5f; }
        else if (module == Module.AUTOPOTION) { potionHealth = 8; potionBuffs = true; resetPotionSettings(); }
        else if (module == Module.AUTOEAT) eatHunger = 16;
        else if (module == Module.AIMASSIST) {
            aimRange = 4.0f; aimFov = 90; aimStrength = 25; aimPlayersOnly = true; aimPriority = "nearest";
        } else if (module == Module.AUTOMINE) {
            mineRange = 4.5f;
            mineBlocks.clear();
            mineBlocks.addAll(List.of("minecraft:stone", "minecraft:deepslate"));
        } else if (module == Module.ZOOM) zoomMultiplier = 4;
        else if (module == Module.NAMEPROTECT) fakeName = "Creeper";
        else if (module == Module.BLOCKESP) {
            blocks.clear();
            blocks.addAll(List.of("minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", "minecraft:ancient_debris"));
            Esp.reset();
        } else if (module == Module.ELYTRAFLY) elytraSpeed = 0.4f;
        else if (module == Module.AUTOCRYSTAL) resetCrystalSettings();
        else if (module == Module.ANCHORMACRO) anchorMacroDelay = 2;
        else if (module == Module.CRYSTALOPTIMIZER) crystalOptimizerTickReduction = 2;
        else if (module == Module.WTAP) {
            wTapReleaseDelayMs = 50;
            wTapRepressDelayMs = 50;
            wTapOnlyWhileSprinting = true;
            wTapRequireForwardMovement = true;
        }
        else if (module == Module.SAFEANCHOR) {
            safeAnchorPlacementDelayMs = 50;
            safeAnchorFillDelayMs = 50;
            safeAnchorDetonationDelayMs = 50;
            safeAnchorPlacementRange = 5f;
            safeAnchorAutoSwitch = true;
            safeAnchorRestoreSlot = true;
            safeAnchorRequireCharged = true;
            safeAnchorSafetyCheck = true;
        }
        else if (module == Module.STUNSLAM) {
            stunSlamMinFall = 3.0f;
            stunSlamSwapBackAfterMs = 150;
        stunSlamMaceHitDelayMs = 0;
        } else if (module == Module.BREACHSWAP) {
            breachSwapRange = 4.5f;
            breachSwapTimeout = 60;
        }
        else if (module == Module.PEARLCATCH) { pearlCatchDelay = 3; pearlCatchMode = "up"; }
        else if (module == Module.LUNGESWAP) { lungeSwapRange = 4.5f; lungeSwapDelayMs = 0; }
        else if (module == Module.INVENTORYMANAGER) resetInventorySettings();
        else if (module == Module.ARMORMANAGER) { armorManagerDelay = 10; armorManagerMinDurability = 15; }
        else if (module == Module.CHESTSTEALER) { chestStealerDelay = 4; chestStealerValuablesOnly = false; }
        else if (module == Module.AUTOCRAFT) autoCraftDelay = 4;
        else if (module == Module.DEATHCOORDS) deathCoordinates.clear();
        else if (module == Module.SHULKPREVIEW) shulkerPreviewLines = 8;
        else if (module == Module.EFFECTSHUD) resetEffectsHudSettings();
        else if (module == Module.WAYPOINTS) WaypointManager.resetAppearance();
        else if (module == Module.DURABILITYALERT) durabilityAlertPercent = 20;
        else if (module == Module.ANTIAFK) antiAfkInterval = 200;
        else if (module == Module.MACETRIGGER) maceTriggerRange = 3.5f;
        else if (module == Module.INFO) hudElements.remove("Info");
        else if (module == Module.GUI) hudElements.remove("ActiveModules");
        else if (module == Module.ARMORHUD) hudElements.remove("ArmorHUD");
        else if (module == Module.TOTEMCOUNTER) hudElements.remove("TotemCounter");
        else if (module == Module.PINGDISPLAY) hudElements.remove("PingDisplay");
        else if (module == Module.CPSDISPLAY) hudElements.remove("CPSDisplay");
        else if (module == Module.KEYSTROKES) hudElements.remove("Keystrokes");
        else if (module == Module.REACHDISPLAY) hudElements.remove("ReachDisplay");
        else if (module == Module.INVENTORYHUD) hudElements.remove("InventoryHUD");
        else if (module == Module.SESSIONINFO) hudElements.remove("SessionInfo");
        else if (module == Module.SERVERINFO) hudElements.remove("ServerInfo");
        else if (module == Module.KEYBINDHUD) hudElements.remove("KeybindHUD");
        else if (module == Module.KEYBINDVISUALIZER) hudElements.remove("KeybindVisualizer");
        else if (module == Module.SHULKPREVIEW) hudElements.remove("ShulkerPreview");
        else if (module == Module.ENCHANTMENTHELPER) hudElements.remove("EnchantmentHelper");
        else if (module == Module.PERFORMANCEMONITOR) hudElements.remove("PerformanceMonitor");
        if (persist) save();
    }

    public static void resetCategory(Module.Category category) {
        for (Module module : Module.ALL) {
            if (module.cat != category || module == Module.SELFDESTRUCT) continue;
            module.setEnabled(false, false);
            module.favorite = false;
            resetModule(module, false);
            KeybindManager.BINDINGS.removeIf(binding -> binding.module.equals(module.name));
            KeybindManager.GROUPS.forEach(group -> group.modules.remove(module.name));
            KeybindManager.SEQUENCES.removeIf(sequence -> sequence.module.equals(module.name));
            KeybindManager.MACROS.forEach(macro -> macro.actions.removeIf(action -> action.module.equals(module.name)));
        }
        KeybindManager.GROUPS.removeIf(group -> group.modules.isEmpty());
        KeybindManager.MACROS.removeIf(macro -> macro.actions.isEmpty());

        favorites.removeIf(name -> Module.ALL.stream().anyMatch(module ->
                module.name.equals(name) && module.cat == category));
        recentModules.removeIf(name -> Module.ALL.stream().anyMatch(module ->
                module.name.equals(name) && module.cat == category));
        KeybindManager.syncLegacyKeys();
        KeybindManager.resetTransientState();
        save();
    }

    public static void resetGuiLayout() {
        guiScale = 1f;
        guiOffsetX = guiOffsetY = 0;
        guiAccentColor = 0xFF3BD64A;
        guiBlur = false;
        categoryOrder.clear();
        categoryOrder.addAll(Module.categoryTitles());
        modulePanelPositions.clear();
        save();
    }

    private static void resetPotionSettings() {
        potionDelay = 20;
        potionEffects.clear();
        potionEffects.addAll(SUPPORTED_POTION_EFFECTS);
        potionPriority.clear();
        potionPriority.addAll(List.of("minecraft:instant_health", "minecraft:regeneration", "minecraft:strength",
                "minecraft:speed", "minecraft:fire_resistance", "minecraft:night_vision",
                "minecraft:invisibility", "minecraft:slow_falling", "minecraft:water_breathing"));
        potionIgnore.clear();
    }

    private static void resetCrystalSettings() {
        crystalRange = 5.5f;
        crystalMinDamage = 5f;
        crystalMaxSelfDamage = 4f;
        crystalDelay = 4;
        crystalTargetPriority = "nearest";
        crystalPlace = crystalBreak = true;
    }

    private static void resetInventorySettings() {
        inventorySlots.clear();
        inventorySlots.putAll(Map.of(0, "sword", 1, "pickaxe", 2, "axe", 3, "food", 4, "blocks",
                5, "none", 6, "none", 7, "none", 8, "none"));
        inventoryPriority.clear();
        inventoryPriority.addAll(List.of("sword", "pickaxe", "axe", "food", "blocks", "bow", "crossbow",
                "shovel", "totem", "shield", "pearl", "potion"));
        inventoryIgnore.clear();
        inventoryUseMainInventory = inventorySortToolTier = inventorySortStacks = true;
    }

    private static void resetEffectsHudSettings() {
        effectsHudX = effectsHudY = 4;
        effectsHudScale = 1f;
        effectsHudTextSize = 11;
        effectsHudBackground = effectsHudShowDuration = true;
        effectsHudColor = 0xFFBB77FF;
        effectsHudSort = "name";
    }

    public static void load() {
        if (!Files.exists(FILE)) { Module.GUI.enabled = true; return; }
        Data baseline = snapshot();
        try {
            Data data = new Gson().fromJson(Files.readString(FILE), Data.class);
            apply(data);
            if (!startupProfile.isEmpty()) {
                try {
                    Data startup = new Gson().fromJson(Files.readString(profilePath(startupProfile)), Data.class);
                    String selectedStartup = startupProfile;
                    startup.friends = data.friends == null ? FriendsManager.list() : data.friends;
                    apply(startup);
                    startupProfile = selectedStartup;
                    if (startup.schemaVersion == null || startup.schemaVersion < 8) save();
                } catch (Exception e) {
                    apply(data);
                    Creeper.LOGGER.warn("Could not load startup profile " + startupProfile, e);
                }
            }
            if (data.schemaVersion == null || data.schemaVersion < 8) save();
        } catch (Exception e) {
            if (e instanceof IllegalArgumentException
                    && e.getMessage() != null && e.getMessage().contains("newer CreeperClient version")) {
                Creeper.LOGGER.error("Config was created by a newer CreeperClient version; preserving it.", e);
                return;
            }
            recoverConfig(e, baseline);
        }
    }

    private static void recoverConfig(Exception loadError, Data baseline) {
        Creeper.LOGGER.warn("Could not load config; attempting backup recovery", loadError);
        List<Path> candidates;
        try {
            candidates = backups();
        } catch (java.io.IOException e) {
            Creeper.LOGGER.error("Could not list configuration backups", e);
            return;
        }
        for (Path candidate : candidates) {
            try {
                Data recovered = new Gson().fromJson(Files.readString(candidate), Data.class);
                apply(baseline);
                apply(recovered);
                String stamp = java.time.LocalDateTime.now().format(
                        java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
                Path preserved = FILE.resolveSibling(FILE.getFileName() + ".corrupt-" + stamp);
                Files.move(FILE, preserved);
                saveStrict();
                Creeper.LOGGER.warn("Recovered CreeperClient config from {}", candidate.getFileName());
                return;
            } catch (Exception e) {
                try { apply(baseline); } catch (Exception restoreError) {
                    Creeper.LOGGER.error("Could not restore defaults after failed config recovery", restoreError);
                }
                Creeper.LOGGER.warn("Could not recover CreeperClient config from " + candidate.getFileName(), e);
            }
        }
        Creeper.LOGGER.error("No valid CreeperClient config backup was available; the original file was preserved.");
    }
}
