package com.creeper;

import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ClickGui extends Screen {
    private static final int W = 420, H = 260;
    private static final int SETTINGS_H = 350;
    private final Screen parent;
    private static Module.Category tab = Module.Category.COMBAT;
    private boolean picking, naming;
    private Module binding, settings;
    private String search = "", moduleSearch = "";
    private int scroll, moduleScroll;
    private boolean searchFocused;
    private boolean profileScreen, profileNameFocused, resetAllArmed, resetCategoryArmed;
    private boolean selfDestructArmed;
    private boolean waypointNaming;
    private String waypointNameInput = "";
    private String profileName = "", selectedProfile = "", profileMessage = "";
    private int waypointEdit = -1, waypointScroll;
    private int settingsPage, inventoryPriorityIndex, potionPriorityIndex, inventoryIgnoreScroll, potionIgnoreScroll;
    private String inventoryIgnoreInput = "", potionIgnoreInput = "", settingsMessage = "";
    private boolean inventoryIgnoreEditing, potionIgnoreEditing;
    private boolean favoritesTab, recentTab, draggingPanel, resizingPanel;
    private boolean moduleProfileNameFocused;
    private String moduleProfileName = "";
    private long categoryAnimationAt;

    private final AutoClickerPanel autoClickerPanel = new AutoClickerPanel(this::text);

    private final KeybindPanel keybindPanel = new KeybindPanel(this::text);
    private boolean keybindView;

    public ClickGui() { this(null); }

    private ClickGui(Screen parent) {
        super(Text.literal("CreeperClient"));
        this.parent = parent;
    }

    static ClickGui settingsScreen(Module module, Screen parent) {
        ClickGui screen = new ClickGui(parent);
        screen.settings = module;
        return screen;
    }

    private int left() { return -W / 2; }
    private int panelHeight() {
        if (profileScreen) return H;
        return settings == Module.AUTOPOTION || settings == Module.INVENTORYMANAGER
                || settings == Module.EFFECTSHUD || settings == Module.WAYPOINTS
                || settings == Module.AUTOCLICKER || settings == Module.STUNSLAM ? SETTINGS_H : H;
    }

    private static int blendColor(int from, int to, float amount) {
        int alpha = (from >>> 24) & 0xFF;
        int red = Math.round(((from >>> 16) & 0xFF) * (1 - amount) + ((to >>> 16) & 0xFF) * amount);
        int green = Math.round(((from >>> 8) & 0xFF) * (1 - amount) + ((to >>> 8) & 0xFF) * amount);
        int blue = Math.round((from & 0xFF) * (1 - amount) + (to & 0xFF) * amount);
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    private static List<Module.Category> orderedCategories() {
        return Arrays.stream(Module.Category.values()).sorted(Comparator.comparingInt(category -> {
            int index = Config.categoryOrder.indexOf(category.title);
            return index < 0 ? Integer.MAX_VALUE : index;
        })).toList();
    }
    private int top() { return -panelHeight() / 2; }
    private double localX(double x) { return (x - width / 2.0 - Config.guiOffsetX) / Config.guiScale; }
    private double localY(double y) { return (y - height / 2.0 - Config.guiOffsetY) / Config.guiScale; }

    @Override public boolean shouldPause() { return false; }
    @Override public void renderBackground(DrawContext c, int mx, int my, float d) {
        if (Config.guiBlur && Config.guiBlurIntensity > 0f) {
            var blurOption = MinecraftClient.getInstance().options.getMenuBackgroundBlurriness();
            int original = blurOption.getValue();
            blurOption.setValue(Math.max(1, Math.min(10, Math.round(Config.guiBlurIntensity * 10f))));
            try {
                applyBlur(c);
            } finally {
                blurOption.setValue(original);
            }
        }
        c.fill(0, 0, width, height, 0x80000000);
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Tiles a vanilla block texture, tinted dark so text stays readable. */
    private void texture(DrawContext c, String name, int x, int y, int w, int h, int tint) {
        Identifier id = Identifier.ofVanilla("textures/block/" + name + ".png");
        for (int i = 0; i < w; i += 16) for (int j = 0; j < h; j += 16)
            c.drawTexture(RenderPipelines.GUI_TEXTURED, id, x + i, y + j, 0f, 0f,
                    Math.min(16, w - i), Math.min(16, h - j), 16, 16, tint);
    }

    private void text(DrawContext c, String s, int x, int y, int color) {
        FontManager.drawTextWithShadow(c, s, x, y, color, FontManager.Scope.GUI);
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, Math.max(1, max - 3)) + "...";
    }

    private List<Block> matches() {
        String q = search.toLowerCase(Locale.ROOT);
        return Registries.BLOCK.stream().filter(b -> b.getName().getString().toLowerCase(Locale.ROOT).contains(q)
                        || Registries.BLOCK.getId(b).getPath().contains(q)).toList();
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        mx = (int) localX(mx);
        my = (int) localY(my);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(width / 2f + Config.guiOffsetX, height / 2f + Config.guiOffsetY);
        c.getMatrices().scale(Config.guiScale, Config.guiScale);
        int x = left(), y = top();
        c.fill(x - 2, y - 2, x + W + 2, y + panelHeight() + 2, Config.guiAccentColor);
        texture(c, "deepslate_tiles", x, y, W, panelHeight(), 0xFF666666);
        texture(c, tab.texture, x, y, W, 26, Config.guiAccentColor);
        face(c, x + 6, y + 5);
        text(c, "CreeperClient", x + 28, y + 9, Config.guiAccentColor);
        c.fill(x + W - 320, y + 4, x + W - 264, y + 22, 0xCC222222);
        text(c, "Panels", x + W - 308, y + 9, 0xFFFFFFFF);
        c.fill(x + W - 258, y + 4, x + W - 216, y + 22, 0xCC222222);
        text(c, "B", x + W - 248, y + 9, Config.guiBlur ? Config.guiAccentColor : 0xFFFFFFFF);
        text(c, Math.round(Config.guiBlurIntensity * 100) + "%", x + W - 235, y + 9, 0xFFCCCCCC);
        c.fill(x + W - 214, y + 4, x + W - 174, y + 22, 0xCC222222);
        text(c, "Reset", x + W - 209, y + 9, 0xFFFFFFFF);
        c.fill(x + W - 166, y + 4, x + W - 116, y + 22, 0xCC222222);
        text(c, "HUD", x + W - 154, y + 9, 0xFFFFFFFF);
        c.fill(x + W - 112, y + 4, x + W - 62, y + 22, 0xCC222222);
        text(c, "Keys", x + W - 101, y + 9, 0xFFFFFFFF);
        c.fill(x + W - 58, y + 4, x + W - 5, y + 22, profileScreen ? 0xFF347A39 : 0xCC222222);
        text(c, "Profiles", x + W - 53, y + 9, 0xFFFFFFFF);
        c.fill(x + W - 12, y + panelHeight() - 12, x + W, y + panelHeight(), Config.guiAccentColor);

        int ty = y + 30;
        float transition = Math.min(1f, (System.currentTimeMillis() - categoryAnimationAt) / 180f);
        int activeTabColor = blendColor(0xE02E7D32, Config.guiAccentColor, transition);
        for (Module.Category cat : orderedCategories()) {
            boolean sel = cat == tab;
            c.fill(x + 4, ty, x + 86, ty + 22, sel ? activeTabColor
                    : in(mx, my, x + 4, ty, 82, 22) ? 0xC0444444 : 0xA0111111);
            c.drawItem(new ItemStack(cat.icon), x + 8, ty + 3);
            text(c, cat.title, x + 30, ty + 7, 0xFFFFFFFF);
            ty += 25;
        }
        c.fill(x + 4, y + 184, x + 86, y + 204, favoritesTab ? Config.guiAccentColor : 0xA0111111);
        text(c, "Favorites", x + 10, y + 190, 0xFFFFFFFF);
        c.fill(x + 4, y + 206, x + 86, y + 226, recentTab ? Config.guiAccentColor : 0xA0111111);
        text(c, "Recent", x + 10, y + 212, 0xFFFFFFFF);
        c.fill(x + 4, y + 230, x + 86, y + 250, 0xA0111111);
        text(c, "Friends", x + 10, y + 236, 0xFF6BFF75);

        if (profileScreen) renderProfiles(c, mx, my);
        else if (picking) renderPicker(c, mx, my);
        else if (naming) {
            text(c, "Fake name (type, Enter to save):", x + 96, y + 40, 0xFFFFFFFF);
            c.fill(x + 96, y + 54, x + 300, y + 72, 0xE0000000);
            text(c, Config.fakeName + "_", x + 101, y + 59, 0xFF6BFF75);
        } else if (settings != null) renderSettings(c, mx, my);
        else {
            c.fill(x + 92, y + 30, x + W - 8, y + 47, searchFocused ? 0xFF24452B : 0xC0111111);
            text(c, "Search modules: " + moduleSearch + (searchFocused ? "_" : ""), x + 98, y + 35, 0xFFCCCCCC);
            renderCards(c, mx, my);
        }
        c.getMatrices().popMatrix();
    }

    private void renderProfiles(DrawContext c, int mx, int my) {
        int x = left() + 96, y = top() + 36;
        text(c, "Configuration profiles", x, y, 0xFF6BFF75);
        c.fill(x, y + 24, x + 150, y + 44, profileNameFocused ? 0xFF24452B : 0xC0111111);
        text(c, "Name: " + profileName + (profileNameFocused ? "_" : ""), x + 5, y + 30, 0xFFFFFFFF);
        profileAction(c, mx, my, x + 154, y + 24, 62, "Save");
        profileAction(c, mx, my, x + 220, y + 24, 48, "Theme save");
        profileAction(c, mx, my, x + 272, y + 24, 48, "Theme load");
        c.fill(x, y + 50, x + 96, y + 70, resetAllArmed ? 0xFF992222 : 0xCC222222);
        text(c, resetAllArmed ? "Click reset" : "Reset all", x + 12, y + 56, 0xFFFFFFFF);
        profileAction(c, mx, my, x + 108, y + 50, 82,
                resetCategoryArmed ? "Confirm " + tab.title : "Reset category");
        profileAction(c, mx, my, x + 194, y + 50, 38, "Export");
        profileAction(c, mx, my, x + 236, y + 50, 38, "Import");
        profileAction(c, mx, my, x + 278, y + 50, 46, "Restore");

        List<String> profiles = readProfiles();
        for (int i = 0; i < Math.min(5, profiles.size()); i++) {
            String name = profiles.get(i);
            int rowY = y + 78 + i * 24;
            c.fill(x, rowY, x + 126, rowY + 20, name.equals(selectedProfile) ? 0xFF24452B : 0xC0111111);
            text(c, (name.equals(Config.startupProfile) ? "* " : "") + name, x + 4, rowY + 6, 0xFFFFFFFF);
            profileButton(c, mx, my, x + 132, rowY, "Load", name.equals(selectedProfile));
            profileButton(c, mx, my, x + 182, rowY, "Rename", name.equals(selectedProfile));
            profileButton(c, mx, my, x + 242, rowY, "Delete", name.equals(selectedProfile));
        }
        text(c, profileMessage.isEmpty() ? "R-click profile=startup; Export=compare." : truncate(profileMessage, 50),
                x, top() + H - 42, profileMessage.startsWith("Error") ? 0xFFFF7777 : 0xFFAAAAAA);
        int backY = top() + H - 30;
        c.fill(x, backY, x + 96, backY + 20, 0xCC222222);
        text(c, "Back", x + 34, backY + 6, 0xFFFFFFFF);
    }

    private void profileButton(DrawContext c, int mx, int my, int x, int y, String label, boolean selected) {
        c.fill(x, y, x + (label.equals("Rename") ? 56 : 46), y + 20,
                in(mx, my, x, y, label.equals("Rename") ? 56 : 46, 20) ? 0xFF347A39 : 0xCC222222);
        text(c, label, x + 4, y + 6, selected ? 0xFF6BFF75 : 0xFFFFFFFF);
    }

    private void profileAction(DrawContext c, int mx, int my, int x, int y, int width, String label) {
        c.fill(x, y, x + width, y + 20, in(mx, my, x, y, width, 20) ? 0xFF347A39 : 0xCC222222);
        text(c, label, x + 4, y + 6, 0xFFFFFFFF);
    }

    private List<String> readProfiles() {
        try {
            return Config.profiles();
        } catch (IOException e) {
            profileMessage = "Error: " + e.getMessage();
            Creeper.LOGGER.warn("Could not list CreeperClient profiles", e);
            return List.of();
        }
    }

    private void profileError(Exception e) {
        profileMessage = "Error: " + e.getMessage();
        Creeper.LOGGER.warn("Could not update CreeperClient profile", e);
    }

    private void renderCards(DrawContext c, int mx, int my) {
        List<Module> mods = visibleModules();
        int maxScroll = Math.max(0, mods.size() - 8);
        moduleScroll = clamp(moduleScroll, 0, maxScroll);
        for (int visible = 0; visible < Math.min(8, mods.size() - moduleScroll); visible++) {
            int i = visible + moduleScroll;
            Module m = mods.get(i);
            int cx = left() + 92 + (visible % 2) * 163, cy = top() + 52 + (visible / 2) * 38;
            c.fill(cx, cy, cx + 159, cy + 34, in(mx, my, cx, cy, 159, 34) ? 0xE0333333 : 0xD0111111);
            c.fill(cx, cy, cx + 3, cy + 34, m.enabled ? m.color : 0xFF555555);
            c.drawItem(new ItemStack(m.icon), cx + 8, cy + 9);
            String bound = ModuleKeybinds.label(m);
            String key = binding == m ? " [press key]" : bound.isEmpty() ? "" : " [" + bound + "]";
            text(c, m.name + key, cx + 30, cy + 6, m.enabled ? m.color : 0xFFDDDDDD);
            // small description
            c.getMatrices().pushMatrix();
            c.getMatrices().translate(cx + 30, cy + 21);
            c.getMatrices().scale(0.6f, 0.6f);
            text(c, m == Module.TRIGGER ? "Auto-hit | right-click for options" : m.desc, 0, 0, 0xFFAAAAAA);
            c.getMatrices().popMatrix();
            c.fill(cx + 138, cy + 5, cx + 154, cy + 13, m.enabled ? 0xFF3BD64A : 0xFF555555);
            c.fill(cx + (m.enabled ? 147 : 139), cy + 6, cx + (m.enabled ? 153 : 145), cy + 12, 0xFFFFFFFF);
            text(c, m.favorite ? "F" : ".", cx + 143, cy + 18, m.favorite ? Config.guiAccentColor : 0xFF777777);
        }
    }

    private List<Module> visibleModules() {
        String query = moduleSearch.toLowerCase(Locale.ROOT);
        return Module.ALL.stream().filter(m -> (query.isEmpty()
                        ? favoritesTab ? m.favorite : recentTab ? Config.recentModules.contains(m.name) : m.cat == tab
                        : true)
                && (query.isEmpty() || m.name.toLowerCase(Locale.ROOT).contains(query)
                || m.desc.toLowerCase(Locale.ROOT).contains(query)
                || settingsSearchTerms(m).contains(query))).toList();
    }

    private static String settingsSearchTerms(Module module) {
        if (module == Module.AUTOTOTEM || module == Module.AUTOPOTION)
            return "health threshold delay potion priority buff ignore";
        if (module == Module.AUTOSHIELD) return "health range threat";
        if (module == Module.AUTOCRYSTAL) return "range damage self delay priority place break";
        if (module == Module.ANCHORMACRO) return "respawn anchor glowstone charge explode nether end delay";
        if (module == Module.CRYSTALOPTIMIZER) return "end crystal placement breaking timing delay duplicate";
        if (module == Module.WTAP) return "w tap sprint forward melee hit release repress delay";
        if (module == Module.SAFEANCHOR) return "safe anchor glowstone respawn anchor protective placement detonation";
        if (module == Module.STUNSLAM) return "stun shield axe mace falling fall distance range";
        if (module == Module.BREACHSWAP) return "breach mace sword axe range cooldown";
        if (module == Module.PEARLCATCH) return "pearl wind charge delay timing up diagonal";
        if (module == Module.LUNGESWAP) return "lunge spear range delay cooldown";
        if (module == Module.EFFECTSHUD) return "position x y scale text size background color sort duration";
        if (module == Module.INVENTORYMANAGER) return "hotbar slot item priority ignore sorting";
        if (module == Module.WAYPOINTS) return "name color distance visibility";
        if (module == Module.AIMASSIST) return "range fov strength priority players";
        if (module == Module.DURABILITYALERT) return "threshold percent";
        if (module == Module.ANTIAFK) return "interval singleplayer";
        if (module == Module.ARMORMANAGER) return "armor durability equip delay";
        if (module == Module.CHESTSTEALER) return "chest container valuables delay filter";
        if (module == Module.AUTOCRAFT) return "crafting recipe delay";
        if (module == Module.DEATHCOORDS) return "death location coordinates history";
        if (module == Module.SHULKPREVIEW) return "shulker box container preview lines";
        return "";
    }

    private void renderSettings(DrawContext c, int mx, int my) {
        int x = left() + 96, y = top() + 38;
        text(c, settings.name + " settings", x, y, settings.color);
        text(c, settings.desc, x, y + 18, 0xFFBBBBBB);

        if (settings != Module.SELFDESTRUCT) {
            c.fill(x + 190, y - 4, x + 316, y + 12, keybindView ? 0xFF2E7D32 : 0xF0333333);
            String bound = ModuleKeybinds.label(settings);
            text(c, keybindView ? "Back to settings" : "Keybind: " + truncate(bound.isEmpty() ? "none" : bound, 10),
                    x + 195, y, 0xFFFFFFFF);
        }

        if (keybindView) {
            keybindPanel.render(c, settings, x, y + 44);
        } else if (settings == Module.AUTOCLICKER) {
            autoClickerPanel.render(c, mx, my, x, y + 44);
        } else if (settings == Module.TRIGGER) {
            settingToggle(c, mx, my, x, y + 54, "Players only", Config.playersOnly);
        } else if (settings == Module.MACETRIGGER) {
            settingAdjust(c, mx, my, x, y + 54, "Attack range", String.format("%.1f blocks", Config.maceTriggerRange));
            text(c, "Mace: direct hit. Axe + Stun Slam: axe hit, then mace swap/hit.", x, y + 82, 0xFFAAAAAA);
        } else if (settings == Module.AUTOTOTEM) {
            settingAdjust(c, mx, my, x, y + 54, "Equip below", Config.totemHealth + " HP");
            settingAdjust(c, mx, my, x, y + 80, "Post-pop seconds",
                    (Config.autoTotemSwapDelayMs / 1000) + " s");
            settingAdjust(c, mx, my, x, y + 106, "Post-pop milliseconds",
                    (Config.autoTotemSwapDelayMs % 1000) + " ms");
        } else if (settings == Module.AUTOSHIELD) {
            settingAdjust(c, mx, my, x, y + 54, "Block below", Config.shieldHealth + " HP");
            settingAdjust(c, mx, my, x, y + 80, "Threat range", String.format("%.1f blocks", Config.shieldRange));
        } else if (settings == Module.AUTOPOTION) {
            renderPotionSettings(c, mx, my, x, y);
        } else if (settings == Module.AUTOCRYSTAL) {
            compactAdjust(c, mx, my, x, y + 54, "Range", String.format("%.1f", Config.crystalRange));
            compactAdjust(c, mx, my, x + 148, y + 54, "Min dmg", String.format("%.1f", Config.crystalMinDamage));
            compactAdjust(c, mx, my, x, y + 80, "Max self", String.format("%.1f", Config.crystalMaxSelfDamage));
            compactAdjust(c, mx, my, x + 148, y + 80, "Delay", Config.crystalDelay + "t");
            text(c, "Target: " + Config.crystalTargetPriority, x, y + 111, 0xFFFFFFFF);
            settingButton(c, mx, my, x + 220, y + 104, "Cycle");
            compactToggle(c, mx, my, x, y + 132, "Place", Config.crystalPlace);
            compactToggle(c, mx, my, x + 148, y + 132, "Break", Config.crystalBreak);
        } else if (settings == Module.ANCHORMACRO) {
            settingAdjust(c, mx, my, x, y + 54, "Action delay", Config.anchorMacroDelay + "t");
            text(c, "Only newly placed anchors; explosion is disabled in the Overworld.", x, y + 82, 0xFFAAAAAA);
        } else if (settings == Module.CRYSTALOPTIMIZER) {
            settingAdjust(c, mx, my, x, y + 54, "Cooldown reduction",
                    Config.crystalOptimizerTickReduction + "t");
            text(c, "Keeps duplicate crystal actions suppressed while preserving server timing.", x, y + 82, 0xFFAAAAAA);
        } else if (settings == Module.WTAP) {
            settingAdjust(c, mx, my, x, y + 54, "Release delay",
                    Config.wTapReleaseDelayMs + " ms");
            settingAdjust(c, mx, my, x, y + 80, "Repress delay",
                    Config.wTapRepressDelayMs + " ms");
            compactToggle(c, mx, my, x, y + 106, "Only sprinting", Config.wTapOnlyWhileSprinting);
            compactToggle(c, mx, my, x + 148, y + 106, "Forward only", Config.wTapRequireForwardMovement);
        } else if (settings == Module.SAFEANCHOR) {
            settingAdjust(c, mx, my, x, y + 54, "Placement delay",
                    Config.safeAnchorPlacementDelayMs + " ms");
            settingAdjust(c, mx, my, x, y + 80, "Fill delay",
                    Config.safeAnchorFillDelayMs + " ms");
            settingAdjust(c, mx, my, x, y + 106, "Detonation delay",
                    Config.safeAnchorDetonationDelayMs + " ms");
            settingAdjust(c, mx, my, x, y + 132, "Placement range",
                    String.format("%.1f", Config.safeAnchorPlacementRange));
            compactToggle(c, mx, my, x, y + 158, "Auto switch", Config.safeAnchorAutoSwitch);
            compactToggle(c, mx, my, x + 148, y + 158, "Restore slot", Config.safeAnchorRestoreSlot);
            compactToggle(c, mx, my, x, y + 184, "Require charged", Config.safeAnchorRequireCharged);
            compactToggle(c, mx, my, x + 148, y + 184, "Safety check", Config.safeAnchorSafetyCheck);
        } else if (settings == Module.STUNSLAM) {
            settingAdjust(c, mx, my, x, y + 54, "Fall Distance",
                    String.format("%.1f blocks", Config.stunSlamMinFall));
            settingAdjust(c, mx, my, x, y + 80, "Swap Back After",
                    Config.stunSlamSwapBackAfterMs + " ms");
            settingAdjust(c, mx, my, x, y + 106, "Mace Hit Delay",
                    Config.stunSlamMaceHitDelayMs + " ms");
            text(c, "Swap-back minimum: 100 ms after the mace hit.", x, y + 132, 0xFFAAAAAA);
        } else if (settings == Module.BREACHSWAP) {
            compactAdjust(c, mx, my, x, y + 54, "Range", String.format("%.1f", Config.breachSwapRange));
            compactAdjust(c, mx, my, x + 148, y + 54, "Wait", Config.breachSwapTimeout + "t");
            text(c, "Needs a Breach mace and sword/axe; waits with mace selected.", x, y + 82, 0xFFAAAAAA);
            text(c, "Uses vanilla cooldown and restores after one attack.", x, y + 98, 0xFFAAAAAA);
            compactToggle(c, mx, my, x, y + 114, "Debug", BreachDebug.enabled);
            compactAdjust(c, mx, my, x + 148, y + 114, "SP delay", BreachDebug.delayTicks + "t");
        } else if (settings == Module.PEARLCATCH) {
            compactAdjust(c, mx, my, x, y + 54, "Delay", Config.pearlCatchDelay + "t");
            text(c, "Push mode: " + (Config.pearlCatchMode.equals("up") ? "Up" : "Diagonal"), x, y + 86, 0xFFFFFFFF);
            settingButton(c, mx, my, x + 220, y + 78, "Next");
            text(c, "Right-click a held pearl; wind charge must be in hotbar.", x, y + 112, 0xFFAAAAAA);
        } else if (settings == Module.LUNGESWAP) {
            compactAdjust(c, mx, my, x, y + 54, "Range", String.format("%.1f", Config.lungeSwapRange));
            compactAdjust(c, mx, my, x + 148, y + 54, "Delay", Config.lungeSwapDelayMs + " ms");
            text(c, "Any starting item works; keep a Lunge spear in your hotbar.", x, y + 82, 0xFFAAAAAA);
            text(c, "Delay is tick-based (50 ms steps); 0 ms is instant.", x, y + 98, 0xFFFFCC88);
        } else if (settings == Module.INVENTORYMANAGER) {
            renderInventorySettings(c, mx, my, x, y);
        } else if (settings == Module.EFFECTSHUD) {
            compactAdjust(c, mx, my, x, y + 54, "X", effectsPositionX());
            compactAdjust(c, mx, my, x + 148, y + 54, "Y", effectsPositionY());
            compactAdjust(c, mx, my, x, y + 80, "Scale", String.format("%.1f", Config.effectsHudScale));
            compactAdjust(c, mx, my, x + 148, y + 80, "Text", Config.effectsHudTextSize + "px");
            compactToggle(c, mx, my, x, y + 106, "Background", Config.effectsHudBackground);
            compactToggle(c, mx, my, x + 148, y + 106, "Duration", Config.effectsHudShowDuration);
            text(c, "Color: " + colorName(Config.effectsHudColor), x, y + 143, Config.effectsHudColor);
            settingButton(c, mx, my, x + 116, y + 136, "Cycle");
            text(c, "Sort: " + Config.effectsHudSort, x + 148, y + 143, 0xFFFFFFFF);
            settingButton(c, mx, my, x + 264, y + 136, "Next");
        } else if (settings == Module.AUTOEAT) {
            settingAdjust(c, mx, my, x, y + 54, "Eat at or below", Config.eatHunger + " hunger");
        } else if (settings == Module.ELYTRAFLY) {
            settingAdjust(c, mx, my, x, y + 54, "Glide assist", String.format("%.2f", Config.elytraSpeed));
        } else if (settings == Module.AIMASSIST) {
            settingAdjust(c, mx, my, x, y + 44, "Range", String.format("%.1f blocks", Config.aimRange));
            settingAdjust(c, mx, my, x, y + 68, "FOV", Config.aimFov + " degrees");
            settingAdjust(c, mx, my, x, y + 92, "Strength", Config.aimStrength + "%");
            text(c, "Target priority: " + Config.aimPriority, x, y + 122, 0xFFCCCCCC);
            settingButton(c, mx, my, x + 220, y + 116, "Cycle");
            settingToggle(c, mx, my, x, y + 140, "Players only", Config.aimPlayersOnly);
        } else if (settings == Module.PLAYERESP) {
            settingToggle(c, mx, my, x, y + 54, "Show friends", Config.playerEspShowFriends);
            text(c, "Friends are highlighted green.", x, y + 82, 0xFFAAAAAA);
        } else if (settings == Module.NAMETAGS) {
            settingToggle(c, mx, my, x, y + 54, "Show friends", Config.nametagsShowFriends);
            text(c, "Friends receive a green [Friend] label.", x, y + 82, 0xFFAAAAAA);
        } else if (settings == Module.TRACERS) {
            settingToggle(c, mx, my, x, y + 54, "Show friends", Config.tracersShowFriends);
            text(c, "Friend tracers use green.", x, y + 82, 0xFFAAAAAA);
        } else if (settings == Module.REACHDISPLAY) {
            settingToggle(c, mx, my, x, y + 54, "Show friends", Config.reachDisplayShowFriends);
            text(c, "Hide reach data while targeting a friend.", x, y + 82, 0xFFAAAAAA);
        } else if (settings == Module.AUTOMINE) {
            text(c, Config.mineBlocks.size() + " block types selected", x, y + 58, 0xFFFFFFFF);
            text(c, "Click to choose blocks", x, y + 76, 0xFFAAAAAA);
            settingAdjust(c, mx, my, x, y + 100, "Mining range", String.format("%.1f blocks", Config.mineRange));
        } else if (settings == Module.ZOOM) {
            settingAdjust(c, mx, my, x, y + 54, "Zoom strength", Config.zoomMultiplier + "x");
        } else if (settings == Module.NAMEPROTECT) {
            text(c, "Replacement name: " + Config.fakeName, x, y + 58, 0xFFFFFFFF);
            text(c, "Click here to edit", x, y + 76, 0xFFAAAAAA);
        } else if (settings == Module.BLOCKESP) {
            text(c, Config.blocks.size() + " block types selected", x, y + 58, 0xFFFFFFFF);
            text(c, "Click here to search blocks", x, y + 76, 0xFFAAAAAA);
        } else if (settings == Module.WAYPOINTS) {
            renderWaypointSettings(c, mx, my, x, y);
        } else if (settings == Module.ANTIAFK) {
            settingAdjust(c, mx, my, x, y + 54, "Hop interval", Config.antiAfkInterval + " ticks");
            text(c, "Singleplayer only; hops when stationary and grounded.", x, y + 82, 0xFFAAAAAA);
        } else if (settings == Module.DURABILITYALERT) {
            settingAdjust(c, mx, my, x, y + 54, "Alert below", Config.durabilityAlertPercent + "%");
        } else if (settings == Module.ARMORMANAGER) {
            compactAdjust(c, mx, my, x, y + 54, "Min durability", Config.armorManagerMinDurability + "%");
            compactAdjust(c, mx, my, x + 148, y + 54, "Delay", Config.armorManagerDelay + "t");
            text(c, "Only fills empty armor slots; items stay above the durability limit.", x, y + 84, 0xFFAAAAAA);
        } else if (settings == Module.CHESTSTEALER) {
            compactAdjust(c, mx, my, x, y + 54, "Delay", Config.chestStealerDelay + "t");
            compactToggle(c, mx, my, x + 148, y + 54, "Valuables only", Config.chestStealerValuablesOnly);
            text(c, "Runs only in player-opened chest, shulker, and hopper screens.", x, y + 82, 0xFFAAAAAA);
        } else if (settings == Module.AUTOCRAFT) {
            compactAdjust(c, mx, my, x, y + 54, "Delay", Config.autoCraftDelay + "t");
            text(c, "Takes the result selected by the vanilla crafting screen.", x, y + 82, 0xFFAAAAAA);
        } else if (settings == Module.DEATHCOORDS) {
            text(c, "Saved locations: " + Config.deathCoordinates.size(), x, y + 58, 0xFFFFFFFF);
            text(c, "Coordinates are recorded only while this module is enabled.", x, y + 78, 0xFFAAAAAA);
            settingButton(c, mx, my, x + 220, y + 94, "Clear");
        } else if (settings == Module.SHULKPREVIEW) {
            settingAdjust(c, mx, my, x, y + 54, "Preview lines", Config.shulkerPreviewLines + " lines");
            text(c, "Previews non-empty contents of the held shulker box.", x, y + 82, 0xFFAAAAAA);
        } else if (settings == Module.SELFDESTRUCT) {
            text(c, "Disables every module and immediately tries to delete", x, y + 58, 0xFFFFFFFF);
            text(c, "only CreeperClient's jar. No terminal is opened.", x, y + 72, 0xFFFFFFFF);
            text(c, "If Windows locks the jar, remove it after closing MC.", x, y + 86, 0xFFAAAAAA);
            c.fill(x, y + 112, x + 176, y + 136, selfDestructArmed ? 0xFF992222 : 0xCC552222);
            text(c, selfDestructArmed ? "Confirm removal" : "Disable / uninstall", x + 12, y + 120, 0xFFFFFFFF);
        } else {
            text(c, "No adjustable options for this module.", x, y + 58, 0xFFAAAAAA);
        }

        int backY = top() + panelHeight() - 30;
        int moduleProfileY = top() + panelHeight() - 50;
        c.fill(x, moduleProfileY, x + 116, moduleProfileY + 17,
                moduleProfileNameFocused ? 0xFF24452B : 0xC0111111);
        text(c, "Module profile: " + moduleProfileName + (moduleProfileNameFocused ? "_" : ""),
                x + 3, moduleProfileY + 5, 0xFFFFFFFF);
        profileAction(c, mx, my, x + 120, moduleProfileY, 48, "Save");
        profileAction(c, mx, my, x + 172, moduleProfileY, 48, "Load");
        profileAction(c, mx, my, x + 224, moduleProfileY, 48, "Delete");
        c.fill(x, backY, x + 96, backY + 20, in(mx, my, x, backY, 96, 20) ? 0xFF347A39 : 0xCC222222);
        text(c, "Back", x + 34, backY + 6, 0xFFFFFFFF);
        if (hasResettableSettings(settings)) {
            c.fill(x + 210, backY, x + 290, backY + 20, in(mx, my, x + 210, backY, 80, 20) ? 0xFF347A39 : 0xCC222222);
            text(c, "Reset", x + 235, backY + 6, 0xFFFFFFFF);
        }
        if (hasSettingsPages(settings)) {
            c.fill(x + 112, backY, x + 202, backY + 20, 0xCC222222);
            text(c, "Page " + (settingsPage + 1) + "/2", x + 133, backY + 6, 0xFFFFFFFF);
        }
        if (!settingsMessage.isEmpty())
            text(c, settingsMessage, x, y + 34, settingsMessage.startsWith("Error") ? 0xFFFF7777 : 0xFFAAAAAA);
    }

    private boolean hasResettableSettings(Module module) {
        return module == Module.TRIGGER || module == Module.MACETRIGGER || module == Module.AUTOCLICKER || module == Module.AUTOTOTEM || module == Module.AUTOSHIELD
                || module == Module.PLAYERESP || module == Module.NAMETAGS || module == Module.TRACERS
                || module == Module.REACHDISPLAY
                || module == Module.AUTOPOTION || module == Module.AUTOEAT || module == Module.AIMASSIST
                || module == Module.AUTOMINE || module == Module.ZOOM || module == Module.NAMEPROTECT
                || module == Module.BLOCKESP || module == Module.ELYTRAFLY || module == Module.AUTOCRYSTAL
                || module == Module.ANCHORMACRO || module == Module.CRYSTALOPTIMIZER
                || module == Module.WTAP
                || module == Module.SAFEANCHOR
                || module == Module.STUNSLAM || module == Module.BREACHSWAP
                || module == Module.PEARLCATCH || module == Module.LUNGESWAP
                || module == Module.INVENTORYMANAGER || module == Module.EFFECTSHUD || module == Module.WAYPOINTS
                || module == Module.ANTIAFK || module == Module.DURABILITYALERT
                || module == Module.ARMORMANAGER || module == Module.CHESTSTEALER
                || module == Module.AUTOCRAFT || module == Module.DEATHCOORDS || module == Module.SHULKPREVIEW;
    }

    private boolean hasSettingsPages(Module module) {
        return module == Module.AUTOPOTION || module == Module.INVENTORYMANAGER;
    }

    private void renderPotionSettings(DrawContext c, int mx, int my, int x, int y) {
        if (settingsPage == 0) {
            compactAdjust(c, mx, my, x, y + 54, "Heal", Config.potionHealth + " HP");
            compactAdjust(c, mx, my, x + 148, y + 54, "Delay", Config.potionDelay + "t");
            compactToggle(c, mx, my, x, y + 80, "Auto buffs", Config.potionBuffs);
            String top = Config.potionPriority.isEmpty() ? "none" : shortId(Config.potionPriority.getFirst());
            text(c, "Priority: " + top, x + 148, y + 86, 0xFFFFFFFF);
            settingButton(c, mx, my, x + 264, y + 80, "Next");
            for (int i = 0; i < Config.potionPriority.size(); i++) {
                String effect = Config.potionPriority.get(i);
                int column = i % 2, row = i / 2;
                compactToggle(c, mx, my, x + column * 148, y + 108 + row * 24,
                        shortId(effect), Config.potionEffects.contains(effect));
            }
        } else {
            renderPriorityEditor(c, mx, my, x, y + 54, "Potion effect", Config.potionPriority, potionPriorityIndex);
            c.fill(x, y + 88, x + 218, y + 108, potionIgnoreEditing ? 0xFF24452B : 0xC0111111);
            text(c, "Ignore item: " + potionIgnoreInput + (potionIgnoreEditing ? "_" : ""), x + 4, y + 94, 0xFFFFFFFF);
            smallButton(c, mx, my, x + 224, y + 88, "Add", false);
            text(c, "Ignored potion items", x, y + 117, 0xFF6BFF75);
            int i = 0, shown = 0;
            for (String id : Config.potionIgnore) {
                if (i++ < potionIgnoreScroll) continue;
                if (shown == 6) break;
                int rowY = y + 136 + shown * 22;
                text(c, id, x + 2, rowY + 5, 0xFFCCCCCC);
                smallButton(c, mx, my, x + 270, rowY, "X", false);
                shown++;
            }
            if (Config.potionIgnore.isEmpty()) text(c, "No ignored items", x, y + 139, 0xFFAAAAAA);
        }
    }

    private void renderInventorySettings(DrawContext c, int mx, int my, int x, int y) {
        if (settingsPage == 0) {
            for (int slot = 0; slot < 9; slot++) {
                int rowY = y + 54 + slot * 22;
                String role = Config.inventorySlots.getOrDefault(slot, "none");
                text(c, "Hotbar " + (slot + 1) + ": " + role, x + 4, rowY + 6, 0xFFFFFFFF);
                smallButton(c, mx, my, x + 230, rowY, "<", false);
                smallButton(c, mx, my, x + 262, rowY, ">", false);
            }
        } else {
            renderPriorityEditor(c, mx, my, x, y + 54, "Item priority",
                    Config.inventoryPriority, inventoryPriorityIndex);
            compactToggle(c, mx, my, x, y + 86, "Use main inventory", Config.inventoryUseMainInventory);
            compactToggle(c, mx, my, x + 148, y + 86, "Tool tier", Config.inventorySortToolTier);
            compactToggle(c, mx, my, x, y + 112, "Larger stacks", Config.inventorySortStacks);
            c.fill(x, y + 143, x + 218, y + 163, inventoryIgnoreEditing ? 0xFF24452B : 0xC0111111);
            text(c, "Ignore item: " + inventoryIgnoreInput + (inventoryIgnoreEditing ? "_" : ""), x + 4, y + 149, 0xFFFFFFFF);
            smallButton(c, mx, my, x + 224, y + 143, "Add", false);
            text(c, "Ignored item IDs", x, y + 172, 0xFF6BFF75);
            int i = 0, shown = 0;
            for (String id : Config.inventoryIgnore) {
                if (i++ < inventoryIgnoreScroll) continue;
                if (shown == 4) break;
                int rowY = y + 190 + shown * 22;
                text(c, id, x + 2, rowY + 5, 0xFFCCCCCC);
                smallButton(c, mx, my, x + 270, rowY, "X", false);
                shown++;
            }
            if (Config.inventoryIgnore.isEmpty()) text(c, "No ignored items", x, y + 193, 0xFFAAAAAA);
        }
    }

    private void renderWaypointSettings(DrawContext c, int mx, int my, int x, int y) {
        c.fill(x, y + 52, x + 208, y + 72, waypointNaming ? 0xFF24452B : 0xC0111111);
        text(c, "Name: " + waypointNameInput + (waypointNaming ? "_" : ""), x + 4, y + 58, 0xFFFFFFFF);
        c.fill(x + 220, y + 52, x + 280, y + 72, 0xCC222222);
        text(c, waypointEdit < 0 ? "Add here" : "Save", x + 224, y + 58, 0xFF6BFF75);
        int count = Math.min(7, WaypointManager.ALL.size() - waypointScroll);
        for (int i = 0; i < count; i++) {
            int index = waypointScroll + i, rowY = y + 80 + i * 24;
            WaypointManager.Waypoint point = WaypointManager.ALL.get(index);
            if (point == null) continue;
            c.fill(x, rowY, x + 170, rowY + 20, index == waypointEdit ? 0xFF24452B : 0xC0111111);
            String name = point.name == null ? "Waypoint" : point.name;
            if (name.length() > 20) name = name.substring(0, 17) + "...";
            text(c, name, x + 4, rowY + 6, point.color);
            c.fill(x + 174, rowY, x + 198, rowY + 20, point.color);
            text(c, "C", x + 182, rowY + 6, 0xFF000000);
            smallButton(c, mx, my, x + 202, rowY, point.isVisible() ? "On" : "Off", point.isVisible());
            smallButton(c, mx, my, x + 235, rowY, point.showsDistance() ? "D+" : "D-", point.showsDistance());
            c.fill(x + 276, rowY, x + 296, rowY + 20, 0xCC552222);
            text(c, "X", x + 283, rowY + 6, 0xFFFFFFFF);
        }
        if (waypointScroll > 0 || WaypointManager.ALL.size() > waypointScroll + 7)
            text(c, "Scroll to view more", x, y + 252, 0xFFAAAAAA);
    }

    private void renderPriorityEditor(DrawContext c, int mx, int my, int x, int y, String label,
                                      List<String> values, int selectedIndex) {
        if (values.isEmpty()) return;
        int index = Math.floorMod(selectedIndex, values.size());
        text(c, label + ": " + shortId(values.get(index)), x, y + 6, 0xFFFFFFFF);
        smallButton(c, mx, my, x + 176, y, "<", false);
        smallButton(c, mx, my, x + 208, y, ">", false);
        smallButton(c, mx, my, x + 240, y, "Up", false);
        smallButton(c, mx, my, x + 270, y, "Dn", false);
        text(c, "Higher priority moves first during selection.", x, y + 25, 0xFFAAAAAA);
    }

    private void settingAdjust(DrawContext c, int mx, int my, int x, int y, String label, String value) {
        text(c, label, x, y + 5, 0xFFFFFFFF);
        text(c, value, x + 142, y + 5, 0xFF6BFF75);
        settingButton(c, mx, my, x + 220, y, "-");
        settingButton(c, mx, my, x + 252, y, "+");
    }

    private void settingToggle(DrawContext c, int mx, int my, int x, int y, String label, boolean enabled) {
        text(c, label, x, y + 5, 0xFFFFFFFF);
        settingButton(c, mx, my, x + 220, y, enabled ? "On" : "Off");
    }

    private void compactAdjust(DrawContext c, int mx, int my, int x, int y, String label, String value) {
        text(c, label + ": " + value, x, y + 5, 0xFFFFFFFF);
        settingButton(c, mx, my, x + 90, y, "-");
        settingButton(c, mx, my, x + 118, y, "+");
    }

    private void compactToggle(DrawContext c, int mx, int my, int x, int y, String label, boolean enabled) {
        text(c, label, x, y + 5, 0xFFFFFFFF);
        settingButton(c, mx, my, x + 116, y, enabled ? "On" : "Off");
    }

    private void smallButton(DrawContext c, int mx, int my, int x, int y, String label, boolean enabled) {
        c.fill(x, y, x + 26, y + 20, in(mx, my, x, y, 26, 20)
                ? 0xFF347A39 : enabled ? 0xFF24452B : 0xCC222222);
        text(c, label, x + 3, y + 6, 0xFFFFFFFF);
    }

    private static String shortId(String id) {
        int colon = id.lastIndexOf(':');
        return (colon < 0 ? id : id.substring(colon + 1)).replace('_', ' ');
    }

    private static String effectsPositionX() { return Integer.toString(Config.effectsHudX); }
    private static String effectsPositionY() { return Integer.toString(Config.effectsHudY); }

    private static String colorName(int color) {
        return switch (color & 0x00FFFFFF) {
            case 0x55FFAA -> "mint";
            case 0xFF5555 -> "red";
            case 0xFFAA00 -> "orange";
            case 0x55AAFF -> "blue";
            case 0xFFFF55 -> "yellow";
            case 0xCC77FF -> "purple";
            case 0xFFFFFF -> "white";
            case 0x55FFFF -> "cyan";
            default -> String.format("#%06X", color & 0x00FFFFFF);
        };
    }

    private static int nextHudColor(int current) {
        int[] colors = {0xFF55FFAA, 0xFFFF5555, 0xFFFFAA00, 0xFF55AAFF,
                0xFFFFFF55, 0xFFCC77FF, 0xFFFFFFFF, 0xFF55FFFF};
        for (int i = 0; i < colors.length; i++) if (colors[i] == current)
            return colors[(i + 1) % colors.length];
        return colors[0];
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private void settingButton(DrawContext c, int mx, int my, int x, int y, String label) {
        c.fill(x, y, x + 28, y + 20, in(mx, my, x, y, 28, 20) ? 0xFF347A39 : 0xCC222222);
        text(c, label, x + 8, y + 5, 0xFFFFFFFF);
    }

    private static String keyName(int key) {
        String n = GLFW.glfwGetKeyName(key, 0);
        return n == null ? "#" + key : n.toUpperCase(Locale.ROOT);
    }

    private void renderPicker(DrawContext c, int mx, int my) {
        int x = left() + 92, y = top() + 32;
        List<Block> list = matches();
        scroll = Math.max(0, Math.min(scroll, (list.size() - 1) / 16 - 7));
        c.fill(x, y, x + 320, y + 16, 0xE0000000);
        text(c, "Search: " + search + "_", x + 4, y + 4, 0xFFFFFFFF);
        Set<String> selectedBlocks = settings == Module.AUTOMINE ? Config.mineBlocks : Config.blocks;
        String hover = selectedBlocks.size() + " selected | Esc = back";
        for (int i = scroll * 16; i < Math.min(list.size(), (scroll + 8) * 16); i++) {
            Block b = list.get(i);
            int n = i - scroll * 16, bx = x + (n % 16) * 20, by = y + 20 + (n / 16) * 20;
            boolean on = selectedBlocks.contains(Registries.BLOCK.getId(b).toString());
            c.fill(bx, by, bx + 19, by + 19, on ? 0xFF2E9E3A : 0xC0222222);
            ItemStack icon = new ItemStack(b.asItem() != Items.AIR ? b.asItem()
                    : b == net.minecraft.block.Blocks.LAVA ? Items.LAVA_BUCKET
                    : b == net.minecraft.block.Blocks.WATER ? Items.WATER_BUCKET : Items.BARRIER);
            c.drawItem(icon, bx + 1, by + 1);
            if (in(mx, my, bx, by, 19, 19)) hover = b.getName().getString();
        }
        text(c, hover, x, y + 184, 0xFF6BFF75);
    }

    private void face(DrawContext c, int x, int y) {
        c.fill(x, y, x + 16, y + 16, 0xFF3BD64A);
        c.fill(x + 2, y + 4, x + 6, y + 8, 0xFF000000);
        c.fill(x + 10, y + 4, x + 14, y + 8, 0xFF000000);
        c.fill(x + 6, y + 8, x + 10, y + 13, 0xFF000000);
        c.fill(x + 4, y + 10, x + 12, y + 16, 0xFF000000);
        c.fill(x + 6, y + 14, x + 10, y + 16, 0xFF3BD64A);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = localX(click.x()), my = localY(click.y());
        int button = click.button(), x = left(), y = top();
        if (settings != null && keybindPanel.capturing()) {
            keybindPanel.captureMouse(settings, button);
            return true;
        }
        if (settings == Module.AUTOCLICKER && autoClickerPanel.capturing()) {
            autoClickerPanel.captureMouse(button);
            return true;
        }
        if (Config.guiSounds)
            MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK, 1f));
        if (in(mx, my, x + W - 320, y + 4, 56, 18)) {
            if (button == 1) Config.guiSounds = !Config.guiSounds;
            else if (button == 2) MinecraftClient.getInstance().setScreen(new ModuleDependencyScreen(this));
            else MinecraftClient.getInstance().setScreen(new ModulePanelsScreen(this));
            Config.save();
            return true;
        }
        if (in(mx, my, x + 3, y + 2, W - 266, 23)) {
            draggingPanel = true;
            return true;
        }
        if (in(mx, my, x + W - 12, y + panelHeight() - 12, 12, 12)) {
            resizingPanel = true;
            return true;
        }
        if (in(mx, my, x + W - 166, y + 4, 50, 18)) {
            MinecraftClient.getInstance().setScreen(new HudEditorScreen(this));
            return true;
        }
        if (in(mx, my, x + W - 112, y + 4, 50, 18)) {
            MinecraftClient.getInstance().setScreen(new KeybindEditorScreen(this));
            return true;
        }
        if (in(mx, my, x + 28, y + 5, 110, 19)) {
            Config.guiAccentColor = Config.guiAccentColor == 0xFF3BD64A ? 0xFF55AAFF
                    : Config.guiAccentColor == 0xFF55AAFF ? 0xFFFF55AA : 0xFF3BD64A;
            Config.save();
            return true;
        }
        if (in(mx, my, x + 4, y + 184, 82, 20)) {
            favoritesTab = true;
            recentTab = false;
            moduleScroll = 0;
            return true;
        }
        if (in(mx, my, x + 4, y + 206, 82, 20)) {
            recentTab = true;
            favoritesTab = false;
            moduleScroll = 0;
            return true;
        }
        if (in(mx, my, x + 4, y + 230, 82, 20)) {
            settings = null;
            profileScreen = false;
            picking = naming = false;
            favoritesTab = recentTab = false;
            MinecraftClient.getInstance().setScreen(new FriendsScreen(this));
            return true;
        }
        int ty = y + 30;
        for (Module.Category cat : orderedCategories()) {
            if (in(mx, my, x + 4, ty, 82, 22)) {
                if (button == 1 || button == 2) {
                    int index = Config.categoryOrder.indexOf(cat.title);
                    int next = clamp(index + (button == 1 ? -1 : 1), 0, Config.categoryOrder.size() - 1);
                    if (index >= 0) Collections.swap(Config.categoryOrder, index, next);
                    Config.save();
                    return true;
                }
                tab = cat;
                categoryAnimationAt = System.currentTimeMillis();
                favoritesTab = recentTab = false;
                picking = naming = false;
                settings = null;
                moduleScroll = 0;
                searchFocused = waypointNaming = false;
                profileScreen = false;
                waypointEdit = -1;
                waypointNameInput = "";
                settingsPage = 0;
                inventoryIgnoreEditing = potionIgnoreEditing = false;
                profileNameFocused = moduleProfileNameFocused = false;
                return true;
            }
            ty += 25;
        }
        if (in(mx, my, x + W - 58, y + 4, 53, 18)) {
            if (button == 1) {
                MinecraftClient.getInstance().setScreen(new QuickProfilesScreen(this));
            } else {
                profileScreen = !profileScreen;
                profileNameFocused = false;
            }
            return true;
        }
        if (in(mx, my, x + W - 258, y + 4, 42, 18)) {
            if (button == 1) Config.guiBlurIntensity = Config.guiBlurIntensity >= 1f
                    ? 0.2f : Math.min(1f, Config.guiBlurIntensity + 0.2f);
            else Config.guiBlur = !Config.guiBlur;
            Config.save();
            return true;
        }
        if (in(mx, my, x + W - 214, y + 4, 40, 18)) {
            Config.resetGuiLayout();
            return true;
        }
        if (profileScreen) {
            int sx = x + 96, sy = y + 36;
            if (in(mx, my, sx, y + H - 30, 96, 20)) {
                profileScreen = false;
                profileNameFocused = false;
                return true;
            }
            if (in(mx, my, sx, sy + 24, 150, 20)) {
                profileNameFocused = true;
                return true;
            }
            profileNameFocused = false;
            if (in(mx, my, sx + 154, sy + 24, 62, 20)) {
                try {
                    Config.saveProfile(profileName);
                    selectedProfile = profileName.trim();
                    profileMessage = "Saved " + selectedProfile;
                    profileName = "";
                } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) { profileError(e); }
                return true;
            }
            if (in(mx, my, sx + 220, sy + 24, 48, 20)) {
                try {
                    Config.saveGuiProfile(profileName);
                    profileMessage = "Saved GUI profile " + profileName.trim();
                } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) { profileError(e); }
                return true;
            }
            if (in(mx, my, sx + 272, sy + 24, 48, 20)) {
                try {
                    Config.loadGuiProfile(profileName);
                    profileMessage = "Loaded GUI profile " + profileName.trim();
                } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) { profileError(e); }
                return true;
            }
            if (in(mx, my, sx, sy + 50, 96, 20)) {
                if (resetAllArmed) {
                    Config.resetAll();
                    resetAllArmed = false;
                    settingsPage = waypointScroll = inventoryIgnoreScroll = potionIgnoreScroll = 0;
                    inventoryIgnoreEditing = potionIgnoreEditing = false;
                    profileMessage = "All settings reset.";
                } else {
                    resetAllArmed = true;
                    profileMessage = "Click Reset all again to confirm.";
                }
                return true;
            }
            if (in(mx, my, sx + 108, sy + 50, 82, 20)) {
                if (resetCategoryArmed) {
                    Config.resetCategory(tab);
                    resetCategoryArmed = false;
                    profileMessage = "Reset " + tab.title + " settings.";
                } else {
                    resetCategoryArmed = true;
                    profileMessage = "Click again to reset " + tab.title + ".";
                }
                return true;
            }
            if (in(mx, my, sx + 194, sy + 50, 38, 20)) {
                if (button == 1) {
                    try {
                        List<String> differences = Config.compareWithExport();
                        profileMessage = differences.isEmpty() ? "Export matches current config."
                                : "Changed fields: " + String.join(", ", differences.subList(0,
                                Math.min(4, differences.size())));
                    } catch (IOException | com.google.gson.JsonParseException e) { profileError(e); }
                } else {
                    try {
                        Config.exportConfig();
                        profileMessage = "Exported to " + Config.exportFile().getFileName();
                    } catch (IOException e) { profileError(e); }
                }
                return true;
            }
            if (in(mx, my, sx + 236, sy + 50, 38, 20)) {
                try {
                    Config.importConfig();
                    profileMessage = "Imported configuration.";
                } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) { profileError(e); }
                return true;
            }
            if (in(mx, my, sx + 278, sy + 50, 46, 20)) {
                try {
                    Config.restoreLatestBackup();
                    profileMessage = "Restored latest backup.";
                } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) { profileError(e); }
                return true;
            }
            List<String> profiles = readProfiles();
            for (int i = 0; i < Math.min(5, profiles.size()); i++) {
                String name = profiles.get(i);
                int rowY = sy + 78 + i * 24;
                if (in(mx, my, sx, rowY, 126, 20)) {
                    if (button == 1) {
                        try {
                            Config.setStartupProfile(name.equals(Config.startupProfile) ? "" : name);
                            profileMessage = Config.startupProfile.isEmpty()
                                    ? "Startup profile cleared." : "Startup profile set: " + name;
                        } catch (IOException | IllegalArgumentException e) { profileError(e); }
                    } else {
                        selectedProfile = name;
                        profileName = name;
                        profileMessage = "";
                    }
                    return true;
                }
                if (in(mx, my, sx + 132, rowY, 46, 20)) {
                    try {
                            if (name.equals(selectedProfile) && profileMessage.startsWith("Preview:")) {
                                Config.loadProfile(name);
                                profileMessage = "Loaded " + name;
                            } else {
                                selectedProfile = name;
                                List<String> changes = Config.previewProfile(name);
                                profileMessage = changes.isEmpty() ? "Preview: no changes."
                                        : "Preview: " + String.join(", ", changes.subList(0,
                                                Math.min(3, changes.size()))) + "; click Load again.";
                            }
                    } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) { profileError(e); }
                    return true;
                }
                if (in(mx, my, sx + 182, rowY, 56, 20)) {
                    if (selectedProfile.isEmpty()) selectedProfile = name;
                    try {
                        Config.renameProfile(name, profileName);
                        selectedProfile = profileName.trim();
                        profileMessage = "Renamed to " + selectedProfile;
                    } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) { profileError(e); }
                    return true;
                }
                if (in(mx, my, sx + 242, rowY, 46, 20)) {
                    try {
                        Config.deleteProfile(name);
                        if (name.equals(selectedProfile)) selectedProfile = "";
                        profileMessage = "Deleted " + name;
                    } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) { profileError(e); }
                    return true;
                }
            }
            return true;
        }
        if (picking) {
            List<Block> list = matches();
            Set<String> selectedBlocks = settings == Module.AUTOMINE ? Config.mineBlocks : Config.blocks;
            for (int i = scroll * 16; i < Math.min(list.size(), (scroll + 8) * 16); i++) {
                int n = i - scroll * 16;
                if (in(mx, my, x + 92 + (n % 16) * 20, y + 52 + (n / 16) * 20, 19, 19)) {
                    String id = Registries.BLOCK.getId(list.get(i)).toString();
                    if (!selectedBlocks.remove(id)) selectedBlocks.add(id);
                    if (settings == Module.BLOCKESP) Esp.reset();
                    Config.save();
                }
            }
            return true;
        }
        if (naming) return true;
        if (settings != null) {
            int sx = x + 96, sy = y + 38;
            int settingsBackY = y + panelHeight() - 30;
            if (settings != Module.SELFDESTRUCT && in(mx, my, sx + 190, sy - 4, 126, 16)) {
                keybindView = !keybindView;
                keybindPanel.close();
                return true;
            }
            if (keybindView && in(mx, my, sx, sy + 40, 320, 100)) {
                keybindPanel.click(settings, mx, my, button);
                return true;
            }
            if (in(mx, my, sx, settingsBackY, 96, 20)) {
                settings = null;
                keybindView = false;
                keybindPanel.close();
                moduleProfileNameFocused = false;
                waypointNaming = false;
                waypointEdit = -1;
                waypointNameInput = "";
                selfDestructArmed = false;
                inventoryIgnoreEditing = potionIgnoreEditing = false;
                return true;
            }
            int moduleProfileY = top() + panelHeight() - 50;
            if (in(mx, my, sx, moduleProfileY, 116, 17)) {
                moduleProfileNameFocused = true;
                return true;
            }
            if (in(mx, my, sx + 120, moduleProfileY, 48, 17)) {
                moduleProfileNameFocused = false;
                try {
                    Config.saveModuleProfile(settings, moduleProfileName);
                    settingsMessage = "Saved module profile.";
                } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) {
                    settingsMessage = "Error: " + e.getMessage();
                    Creeper.LOGGER.warn("Could not save module profile", e);
                }
                return true;
            }
            if (in(mx, my, sx + 172, moduleProfileY, 48, 17)) {
                moduleProfileNameFocused = false;
                try {
                    Config.loadModuleProfile(settings, moduleProfileName);
                    settingsMessage = "Loaded module profile.";
                } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) {
                    settingsMessage = "Error: " + e.getMessage();
                    Creeper.LOGGER.warn("Could not load module profile", e);
                }
                return true;
            }
            if (in(mx, my, sx + 224, moduleProfileY, 48, 17)) {
                moduleProfileNameFocused = false;
                try {
                    Config.deleteModuleProfile(settings, moduleProfileName);
                    settingsMessage = "Deleted module profile.";
                } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) {
                    settingsMessage = "Error: " + e.getMessage();
                    Creeper.LOGGER.warn("Could not delete module profile", e);
                }
                return true;
            }
            if (hasSettingsPages(settings) && in(mx, my, sx + 112, settingsBackY, 90, 20)) {
                settingsPage = 1 - settingsPage;
                inventoryIgnoreEditing = potionIgnoreEditing = false;
                settingsMessage = "";
                return true;
            }
            if (hasResettableSettings(settings) && in(mx, my, sx + 210, settingsBackY, 80, 20)) {
                Config.resetModule(settings);
                settingsPage = 0;
                waypointScroll = inventoryIgnoreScroll = potionIgnoreScroll = 0;
                inventoryIgnoreEditing = potionIgnoreEditing = false;
                settingsMessage = "Settings reset.";
                return true;
            }
            moduleProfileNameFocused = false;
            inventoryIgnoreEditing = potionIgnoreEditing = false;
            waypointNaming = false;
            if (handleExtendedSettingsClick(mx, my, button, sx, sy)) return true;
            if (settings == Module.MACETRIGGER && settingAdjustDirection(mx, my, sx, sy + 54) != 0) {
                Config.maceTriggerRange = clamp(Config.maceTriggerRange + settingAdjustDirection(mx, my, sx, sy + 54) * 0.5f, 1f, 6f);
                Config.save();
            } else if (settings == Module.TRIGGER && in(mx, my, sx, sy + 54, 280, 20)) {
                Config.playersOnly = !Config.playersOnly;
                Config.save();
            } else if (settings == Module.PLAYERESP && in(mx, my, sx, sy + 54, 280, 20)) {
                Config.playerEspShowFriends = !Config.playerEspShowFriends;
                Config.save();
            } else if (settings == Module.NAMETAGS && in(mx, my, sx, sy + 54, 280, 20)) {
                Config.nametagsShowFriends = !Config.nametagsShowFriends;
                Config.save();
            } else if (settings == Module.TRACERS && in(mx, my, sx, sy + 54, 280, 20)) {
                Config.tracersShowFriends = !Config.tracersShowFriends;
                Config.save();
            } else if (settings == Module.REACHDISPLAY && in(mx, my, sx, sy + 54, 280, 20)) {
                Config.reachDisplayShowFriends = !Config.reachDisplayShowFriends;
                Config.save();
            } else if (settings == Module.AUTOTOTEM && in(mx, my, sx + 220, sy + 54, 60, 20)) {
                Config.totemHealth = Math.max(1, Math.min(20, Config.totemHealth + (mx < sx + 252 ? -1 : 1)));
                Config.save();
            } else if (settings == Module.AUTOTOTEM && in(mx, my, sx + 220, sy + 80, 60, 20)) {
                Config.autoTotemSwapDelayMs = clamp(Config.autoTotemSwapDelayMs
                        + (mx < sx + 252 ? -1000 : 1000), 0, 10000);
                Config.save();
            } else if (settings == Module.AUTOTOTEM && in(mx, my, sx + 220, sy + 106, 60, 20)) {
                Config.autoTotemSwapDelayMs = clamp(Config.autoTotemSwapDelayMs
                        + (mx < sx + 252 ? -100 : 100), 0, 10000);
                Config.save();
            } else if (settings == Module.AUTOSHIELD && in(mx, my, sx + 220, sy + 54, 60, 20)) {
                Config.shieldHealth = Math.max(1, Math.min(20, Config.shieldHealth + (mx < sx + 252 ? -1 : 1)));
                Config.save();
            } else if (settings == Module.AUTOSHIELD && in(mx, my, sx + 220, sy + 80, 60, 20)) {
                Config.shieldRange = Math.max(1f, Math.min(8f, Config.shieldRange + (mx < sx + 252 ? -0.5f : 0.5f)));
                Config.save();
            } else if (settings == Module.AUTOPOTION && in(mx, my, sx + 220, sy + 54, 60, 20)) {
                Config.potionHealth = Math.max(1, Math.min(20, Config.potionHealth + (mx < sx + 252 ? -1 : 1)));
                Config.save();
            } else if (settings == Module.AUTOPOTION && in(mx, my, sx, sy + 80, 280, 20)) {
                Config.potionBuffs = !Config.potionBuffs;
                Config.save();
            } else if (settings == Module.ANTIAFK && in(mx, my, sx + 220, sy + 54, 60, 20)) {
                Config.antiAfkInterval = clamp(Config.antiAfkInterval
                        + (mx < sx + 252 ? -20 : 20), 40, 1200);
                Config.save();
            } else if (settings == Module.DURABILITYALERT && in(mx, my, sx + 220, sy + 54, 60, 20)) {
                Config.durabilityAlertPercent = clamp(Config.durabilityAlertPercent
                        + (mx < sx + 252 ? -5 : 5), 1, 80);
                Config.save();
            } else if (settings == Module.ELYTRAFLY && in(mx, my, sx + 220, sy + 54, 60, 20)) {
                Config.elytraSpeed = Math.max(0.05f, Math.min(1f, Config.elytraSpeed + (mx < sx + 252 ? -0.05f : 0.05f)));
                Config.save();
            } else if (settings == Module.AUTOEAT && in(mx, my, sx + 220, sy + 54, 60, 20)) {
                Config.eatHunger = Math.max(1, Math.min(20, Config.eatHunger + (mx < sx + 252 ? -1 : 1)));
                Config.save();
            } else if (settings == Module.AIMASSIST && in(mx, my, sx + 220, sy + 44, 60, 20)) {
                Config.aimRange = Math.max(1f, Math.min(8f, Config.aimRange + (mx < sx + 252 ? -0.5f : 0.5f)));
                Config.save();
            } else if (settings == Module.AIMASSIST && in(mx, my, sx + 220, sy + 68, 60, 20)) {
                Config.aimFov = Math.max(5, Math.min(180, Config.aimFov + (mx < sx + 252 ? -5 : 5)));
                Config.save();
            } else if (settings == Module.AIMASSIST && in(mx, my, sx + 220, sy + 92, 60, 20)) {
                Config.aimStrength = Math.max(1, Math.min(100, Config.aimStrength + (mx < sx + 252 ? -5 : 5)));
                Config.save();
            } else if (settings == Module.AIMASSIST && in(mx, my, sx + 220, sy + 116, 60, 20)) {
                Config.aimPriority = Config.aimPriority.equals("nearest") ? "lowest_health" : "nearest";
                Config.save();
            } else if (settings == Module.AIMASSIST && in(mx, my, sx, sy + 140, 280, 20)) {
                Config.aimPlayersOnly = !Config.aimPlayersOnly;
                Config.save();
            } else if (settings == Module.AUTOMINE && in(mx, my, sx, sy + 54, 280, 34)) {
                picking = true;
                search = "";
                scroll = 0;
            } else if (settings == Module.AUTOMINE && in(mx, my, sx + 220, sy + 100, 60, 20)) {
                Config.mineRange = Math.max(1f, Math.min(6f, Config.mineRange + (mx < sx + 252 ? -0.5f : 0.5f)));
                Config.save();
            } else if (settings == Module.ZOOM && in(mx, my, sx + 220, sy + 54, 60, 20)) {
                Config.zoomMultiplier = Math.max(2, Math.min(8, Config.zoomMultiplier + (mx < sx + 252 ? -1 : 1)));
                Config.save();
            } else if (settings == Module.NAMEPROTECT && in(mx, my, sx, sy + 54, 280, 34)) {
                naming = true;
            } else if (settings == Module.BLOCKESP && in(mx, my, sx, sy + 54, 280, 34)) {
                picking = true;
                search = "";
                scroll = 0;
            } else if (settings == Module.SELFDESTRUCT && in(mx, my, sx, sy + 112, 176, 24)) {
                if (selfDestructArmed) {
                    SelfDestruct.execute(MinecraftClient.getInstance());
                    selfDestructArmed = false;
                } else {
                    selfDestructArmed = true;
                }
            }
            return true;
        }
        if (in(mx, my, x + 92, y + 30, W - 100, 17)) {
            searchFocused = true;
            profileNameFocused = moduleProfileNameFocused = false;
            return true;
        }
        searchFocused = false;
        profileNameFocused = moduleProfileNameFocused = false;
        List<Module> mods = visibleModules();
        for (int i = 0; i < mods.size(); i++) {
            Module m = mods.get(i);
            int visible = i - moduleScroll;
            if (visible < 0 || visible >= 8
                    || !in(mx, my, x + 92 + (visible % 2) * 163, y + 52 + (visible / 2) * 38, 159, 34)) continue;
            if (m == Module.SELFDESTRUCT) {
                settings = m;
                selfDestructArmed = false;
                settingsPage = 0;
            } else if (button == 0 && in(mx, my, x + 92 + (visible % 2) * 163 + 136,
                    y + 52 + (visible / 2) * 38 + 15, 22, 17)) {
                m.favorite = !m.favorite;
                if (m.favorite) Config.favorites.add(m.name); else Config.favorites.remove(m.name);
                Config.save();
            } else if (button == 0) { m.toggle(); recordRecent(m); }
            else if (button == 2) { binding = m; recordRecent(m); }
            else if (button == 1) {
                recordRecent(m);
                settings = m;
                keybindView = false;
                keybindPanel.close();
                settingsPage = 0;
                settingsMessage = "";
                inventoryIgnoreEditing = potionIgnoreEditing = false;
            }
        }
        return true;
    }

    private void recordRecent(Module module) {
        Config.recentModules.remove(module.name);
        Config.recentModules.add(0, module.name);
        while (Config.recentModules.size() > 8) Config.recentModules.removeLast();
        Config.save();
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (settings == Module.AUTOCLICKER && autoClickerPanel.drag(localX(click.x()))) return true;
        if (draggingPanel) {
            Config.guiOffsetX = clamp(Config.guiOffsetX + (int) Math.round(deltaX), -800, 800);
            Config.guiOffsetY = clamp(Config.guiOffsetY + (int) Math.round(deltaY), -500, 500);
            return true;
        }
        if (resizingPanel) {
            Config.guiScale = clamp(Config.guiScale + (float) (deltaX + deltaY) * 0.003f, 0.65f, 1.5f);
            return true;
        }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        autoClickerPanel.release();
        boolean wasDragging = draggingPanel || resizingPanel;
        draggingPanel = resizingPanel = false;
        if (wasDragging) Config.save();
        return wasDragging || super.mouseReleased(click);
    }

    private boolean handleExtendedSettingsClick(double mx, double my, int button, int x, int y) {
        if (settings == Module.AUTOCLICKER) {
            autoClickerPanel.click(mx, my, button);
            return true;
        }
        if (button != 0)
            return settings == Module.AUTOCRYSTAL || settings == Module.ANCHORMACRO
                    || settings == Module.CRYSTALOPTIMIZER || settings == Module.WTAP
                    || settings == Module.SAFEANCHOR
                    || settings == Module.AUTOPOTION
                    || settings == Module.INVENTORYMANAGER || settings == Module.EFFECTSHUD
                    || settings == Module.WAYPOINTS || settings == Module.STUNSLAM
                    || settings == Module.BREACHSWAP || settings == Module.PEARLCATCH
                    || settings == Module.LUNGESWAP;
        if (settings == Module.AUTOCRYSTAL) {
            int direction = compactAdjustDirection(mx, my, x, y + 54);
            if (direction != 0) Config.crystalRange = clamp(Config.crystalRange + direction * 0.5f, 2f, 8f);
            if (compactAdjustDirection(mx, my, x + 148, y + 54) != 0)
                Config.crystalMinDamage = clamp(Config.crystalMinDamage
                        + compactAdjustDirection(mx, my, x + 148, y + 54) * 0.5f, 0, 20);
            if (compactAdjustDirection(mx, my, x, y + 80) != 0)
                Config.crystalMaxSelfDamage = clamp(Config.crystalMaxSelfDamage
                        + compactAdjustDirection(mx, my, x, y + 80) * 0.5f, 0.5f, 20);
            if (compactAdjustDirection(mx, my, x + 148, y + 80) != 0)
                Config.crystalDelay = clamp(Config.crystalDelay
                        + compactAdjustDirection(mx, my, x + 148, y + 80), 1, 20);
            if (in(mx, my, x + 220, y + 104, 28, 20))
                Config.crystalTargetPriority = Config.crystalTargetPriority.equals("nearest")
                        ? "lowest_health" : "nearest";
            if (compactToggleClicked(mx, my, x, y + 132)) Config.crystalPlace = !Config.crystalPlace;
            if (compactToggleClicked(mx, my, x + 148, y + 132)) Config.crystalBreak = !Config.crystalBreak;
            Config.save();
            return true;
        }
        if (settings == Module.ANCHORMACRO) {
            int direction = settingAdjustDirection(mx, my, x, y + 54);
            if (direction != 0) Config.anchorMacroDelay = clamp(Config.anchorMacroDelay + direction, 0, 20);
            Config.save();
            return true;
        }
        if (settings == Module.CRYSTALOPTIMIZER) {
            int direction = settingAdjustDirection(mx, my, x, y + 54);
            if (direction != 0)
                Config.crystalOptimizerTickReduction = clamp(Config.crystalOptimizerTickReduction + direction, 0, 4);
            Config.save();
            return true;
        }
        if (settings == Module.WTAP) {
            int direction = settingAdjustDirection(mx, my, x, y + 54);
            if (direction != 0)
                Config.wTapReleaseDelayMs = clamp(Config.wTapReleaseDelayMs + direction * 10, 0, 500);
            direction = settingAdjustDirection(mx, my, x, y + 80);
            if (direction != 0)
                Config.wTapRepressDelayMs = clamp(Config.wTapRepressDelayMs + direction * 10, 0, 500);
            if (compactToggleClicked(mx, my, x, y + 106))
                Config.wTapOnlyWhileSprinting = !Config.wTapOnlyWhileSprinting;
            if (compactToggleClicked(mx, my, x + 148, y + 106))
                Config.wTapRequireForwardMovement = !Config.wTapRequireForwardMovement;
            Config.save();
            return true;
        }
        if (settings == Module.SAFEANCHOR) {
            int direction = settingAdjustDirection(mx, my, x, y + 54);
            if (direction != 0)
                Config.safeAnchorPlacementDelayMs = clamp(Config.safeAnchorPlacementDelayMs
                        + direction * 10, 0, 500);
            direction = settingAdjustDirection(mx, my, x, y + 80);
            if (direction != 0)
                Config.safeAnchorFillDelayMs = clamp(Config.safeAnchorFillDelayMs
                        + direction * 10, 0, 500);
            direction = settingAdjustDirection(mx, my, x, y + 106);
            if (direction != 0)
                Config.safeAnchorDetonationDelayMs = clamp(Config.safeAnchorDetonationDelayMs
                        + direction * 10, 0, 500);
            direction = settingAdjustDirection(mx, my, x, y + 132);
            if (direction != 0)
                Config.safeAnchorPlacementRange = clamp(Config.safeAnchorPlacementRange
                        + direction * 0.5f, 2f, 6f);
            if (compactToggleClicked(mx, my, x, y + 158))
                Config.safeAnchorAutoSwitch = !Config.safeAnchorAutoSwitch;
            if (compactToggleClicked(mx, my, x + 148, y + 158))
                Config.safeAnchorRestoreSlot = !Config.safeAnchorRestoreSlot;
            if (compactToggleClicked(mx, my, x, y + 184))
                Config.safeAnchorRequireCharged = !Config.safeAnchorRequireCharged;
            if (compactToggleClicked(mx, my, x + 148, y + 184))
                Config.safeAnchorSafetyCheck = !Config.safeAnchorSafetyCheck;
            Config.save();
            return true;
        }
        if (settings == Module.STUNSLAM) {
            int direction = settingAdjustDirection(mx, my, x, y + 54);
            if (direction != 0)
                Config.stunSlamMinFall = clamp(Config.stunSlamMinFall + direction, 1f, 20f);
            direction = settingAdjustDirection(mx, my, x, y + 80);
            if (direction != 0)
                Config.stunSlamSwapBackAfterMs = clamp(Config.stunSlamSwapBackAfterMs + direction * 50, 100, 1000);
            direction = settingAdjustDirection(mx, my, x, y + 106);
            if (direction != 0)
                Config.stunSlamMaceHitDelayMs = clamp(Config.stunSlamMaceHitDelayMs + direction * 25, 0, 500);
            Config.save();
            return true;
        }
        if (settings == Module.BREACHSWAP) {
            int direction = compactAdjustDirection(mx, my, x, y + 54);
            if (direction != 0) Config.breachSwapRange = clamp(Config.breachSwapRange + direction * 0.5f, 2f, 6f);
            direction = compactAdjustDirection(mx, my, x + 148, y + 54);
            if (direction != 0) Config.breachSwapTimeout = clamp(Config.breachSwapTimeout + direction * 5, 10, 100);
            if (compactToggleClicked(mx, my, x, y + 114)) BreachDebug.enabled = !BreachDebug.enabled;
            direction = compactAdjustDirection(mx, my, x + 148, y + 114);
            if (direction != 0) BreachDebug.delayTicks = clamp(BreachDebug.delayTicks + direction * 5, 0, 40);
            Config.save();
            return true;
        }
        if (settings == Module.PEARLCATCH) {
            int direction = compactAdjustDirection(mx, my, x, y + 54);
            if (direction != 0) Config.pearlCatchDelay = clamp(Config.pearlCatchDelay + direction, 1, 10);
            if (in(mx, my, x + 220, y + 78, 28, 20))
                Config.pearlCatchMode = Config.pearlCatchMode.equals("up") ? "diagonal" : "up";
            Config.save();
            return true;
        }
        if (settings == Module.LUNGESWAP) {
            int direction = compactAdjustDirection(mx, my, x, y + 54);
            if (direction != 0) Config.lungeSwapRange = clamp(Config.lungeSwapRange + direction * 0.5f, 2f, 6f);
            direction = compactAdjustDirection(mx, my, x + 148, y + 54);
            if (direction != 0) Config.lungeSwapDelayMs = clamp(Config.lungeSwapDelayMs + direction * 50, 0, 500);
            Config.save();
            return true;
        }
        if (settings == Module.EFFECTSHUD) {
            int direction = compactAdjustDirection(mx, my, x, y + 54);
            if (direction != 0) Config.effectsHudX = clamp(Config.effectsHudX + direction * 5, 0, 10000);
            direction = compactAdjustDirection(mx, my, x + 148, y + 54);
            if (direction != 0) Config.effectsHudY = clamp(Config.effectsHudY + direction * 5, 0, 10000);
            direction = compactAdjustDirection(mx, my, x, y + 80);
            if (direction != 0) Config.effectsHudScale = clamp(Config.effectsHudScale + direction * 0.1f, 0.5f, 3f);
            direction = compactAdjustDirection(mx, my, x + 148, y + 80);
            if (direction != 0) Config.effectsHudTextSize = clamp(Config.effectsHudTextSize + direction, 8, 24);
            if (compactToggleClicked(mx, my, x, y + 106))
                Config.effectsHudBackground = !Config.effectsHudBackground;
            if (compactToggleClicked(mx, my, x + 148, y + 106))
                Config.effectsHudShowDuration = !Config.effectsHudShowDuration;
            if (in(mx, my, x + 116, y + 136, 28, 20)) Config.effectsHudColor = nextHudColor(Config.effectsHudColor);
            if (in(mx, my, x + 264, y + 136, 28, 20))
                Config.effectsHudSort = switch (Config.effectsHudSort) {
                    case "name" -> "duration";
                    case "duration" -> "amplifier";
                    default -> "name";
                };
            Config.save();
            return true;
        }
        if (settings == Module.ARMORMANAGER) {
            int direction = compactAdjustDirection(mx, my, x, y + 54);
            if (direction != 0) Config.armorManagerMinDurability = clamp(
                    Config.armorManagerMinDurability + direction * 5, 0, 100);
            direction = compactAdjustDirection(mx, my, x + 148, y + 54);
            if (direction != 0) Config.armorManagerDelay = clamp(Config.armorManagerDelay + direction, 1, 40);
            Config.save();
            return true;
        }
        if (settings == Module.CHESTSTEALER) {
            int direction = compactAdjustDirection(mx, my, x, y + 54);
            if (direction != 0) Config.chestStealerDelay = clamp(Config.chestStealerDelay + direction, 1, 40);
            if (compactToggleClicked(mx, my, x + 148, y + 54))
                Config.chestStealerValuablesOnly = !Config.chestStealerValuablesOnly;
            Config.save();
            return true;
        }
        if (settings == Module.AUTOCRAFT) {
            int direction = compactAdjustDirection(mx, my, x, y + 54);
            if (direction != 0) Config.autoCraftDelay = clamp(Config.autoCraftDelay + direction, 1, 40);
            Config.save();
            return true;
        }
        if (settings == Module.DEATHCOORDS) {
            if (in(mx, my, x + 220, y + 94, 28, 20)) {
                Config.deathCoordinates.clear();
                Config.save();
            }
            return true;
        }
        if (settings == Module.SHULKPREVIEW) {
            if (in(mx, my, x + 220, y + 54, 60, 20))
                Config.shulkerPreviewLines = clamp(Config.shulkerPreviewLines + (mx < x + 252 ? -1 : 1), 1, 16);
            Config.save();
            return true;
        }
        if (settings == Module.AUTOPOTION) {
            if (settingsPage == 0) {
                int direction = compactAdjustDirection(mx, my, x, y + 54);
                if (direction != 0) Config.potionHealth = clamp(Config.potionHealth + direction, 1, 20);
                direction = compactAdjustDirection(mx, my, x + 148, y + 54);
                if (direction != 0) Config.potionDelay = clamp(Config.potionDelay + direction * 5, 1, 200);
                if (compactToggleClicked(mx, my, x, y + 80)) Config.potionBuffs = !Config.potionBuffs;
                if (in(mx, my, x + 264, y + 80, 28, 20) && !Config.potionPriority.isEmpty()) {
                    String first = Config.potionPriority.removeFirst();
                    Config.potionPriority.add(first);
                }
                for (int i = 0; i < Config.potionPriority.size(); i++) {
                    int column = i % 2, row = i / 2;
                    if (!compactToggleClicked(mx, my, x + column * 148, y + 108 + row * 24)) continue;
                    String effect = Config.potionPriority.get(i);
                    if (!Config.potionEffects.remove(effect)) Config.potionEffects.add(effect);
                    Config.save();
                    return true;
                }
            } else {
                int priorityAction = priorityAction(mx, my, x, y + 54);
                if (priorityAction != 0 && !Config.potionPriority.isEmpty()) {
                    potionPriorityIndex = movePriority(Config.potionPriority, potionPriorityIndex, priorityAction);
                } else if (in(mx, my, x, y + 88, 218, 20)) {
                    potionIgnoreEditing = true;
                    inventoryIgnoreEditing = false;
                } else if (in(mx, my, x + 224, y + 88, 26, 20)) {
                    if (addIgnoredItem(Config.potionIgnore, potionIgnoreInput)) {
                        potionIgnoreInput = "";
                        potionIgnoreEditing = false;
                    }
                } else {
                    int row = (int) ((my - (y + 136)) / 22);
                    int index = potionIgnoreScroll + row;
                    if (row >= 0 && row < 6 && in(mx, my, x + 270, y + 136 + row * 22, 26, 20)) {
                        removeIgnoredItem(Config.potionIgnore, index);
                    }
                }
            }
            Config.save();
            return true;
        }
        if (settings == Module.INVENTORYMANAGER) {
            if (settingsPage == 0) {
                int slot = (int) ((my - (y + 54)) / 22);
                if (slot < 0 || slot >= 9 || !in(mx, my, x, y + 54 + slot * 22, 296, 20)) return false;
                List<String> roles = Config.INVENTORY_ROLES;
                String current = Config.inventorySlots.getOrDefault(slot, "none");
                int index = Math.max(0, roles.indexOf(current));
                int direction = in(mx, my, x + 230, y + 54 + slot * 22, 26, 20) ? -1 : 1;
                Config.inventorySlots.put(slot, roles.get(Math.floorMod(index + direction, roles.size())));
            } else {
                int priorityAction = priorityAction(mx, my, x, y + 54);
                if (priorityAction != 0 && !Config.inventoryPriority.isEmpty()) {
                    inventoryPriorityIndex = movePriority(Config.inventoryPriority, inventoryPriorityIndex, priorityAction);
                } else if (compactToggleClicked(mx, my, x, y + 86)) {
                    Config.inventoryUseMainInventory = !Config.inventoryUseMainInventory;
                } else if (compactToggleClicked(mx, my, x + 148, y + 86)) {
                    Config.inventorySortToolTier = !Config.inventorySortToolTier;
                } else if (compactToggleClicked(mx, my, x, y + 112)) {
                    Config.inventorySortStacks = !Config.inventorySortStacks;
                } else if (in(mx, my, x, y + 143, 218, 20)) {
                    inventoryIgnoreEditing = true;
                    potionIgnoreEditing = false;
                } else if (in(mx, my, x + 224, y + 143, 26, 20)) {
                    if (addIgnoredItem(Config.inventoryIgnore, inventoryIgnoreInput)) {
                        inventoryIgnoreInput = "";
                        inventoryIgnoreEditing = false;
                    }
                } else {
                    int row = (int) ((my - (y + 190)) / 22);
                    int index = inventoryIgnoreScroll + row;
                    if (row >= 0 && row < 4 && in(mx, my, x + 270, y + 190 + row * 22, 26, 20))
                        removeIgnoredItem(Config.inventoryIgnore, index);
                    else return false;
                }
            }
            Config.save();
            return true;
        }
        if (settings == Module.WAYPOINTS) {
            if (in(mx, my, x, y + 52, 208, 20)) {
                waypointNaming = true;
                return true;
            }
            if (in(mx, my, x + 220, y + 52, 60, 20)) {
                saveWaypointName();
                return true;
            }
            for (int i = 0; i < Math.min(7, WaypointManager.ALL.size() - waypointScroll); i++) {
                int index = waypointScroll + i, rowY = y + 80 + i * 24;
                if (in(mx, my, x + 174, rowY, 24, 20)) WaypointManager.cycleColor(index);
                else if (in(mx, my, x + 202, rowY, 26, 20)) WaypointManager.toggleVisibility(index);
                else if (in(mx, my, x + 235, rowY, 26, 20)) WaypointManager.toggleDistance(index);
                else if (in(mx, my, x + 276, rowY, 20, 20)) {
                    WaypointManager.remove(index);
                    if (waypointEdit == index) waypointEdit = -1;
                    waypointScroll = Math.min(waypointScroll, Math.max(0, WaypointManager.ALL.size() - 7));
                } else if (in(mx, my, x, rowY, 170, 20)) {
                    WaypointManager.Waypoint point = WaypointManager.ALL.get(index);
                    if (point == null) continue;
                    waypointEdit = index;
                    waypointNameInput = point.name == null ? "" : point.name;
                } else continue;
                return true;
            }
            return false;
        }
        return false;
    }

    private int compactAdjustDirection(double mx, double my, int x, int y) {
        if (in(mx, my, x + 90, y, 28, 20)) return -1;
        if (in(mx, my, x + 118, y, 28, 20)) return 1;
        return 0;
    }

    private int settingAdjustDirection(double mx, double my, int x, int y) {
        if (in(mx, my, x + 220, y, 28, 20)) return -1;
        if (in(mx, my, x + 252, y, 28, 20)) return 1;
        return 0;
    }

    private boolean compactToggleClicked(double mx, double my, int x, int y) {
        return in(mx, my, x + 116, y, 28, 20);
    }

    private int priorityAction(double mx, double my, int x, int y) {
        if (in(mx, my, x + 176, y, 26, 20)) return -1;
        if (in(mx, my, x + 208, y, 26, 20)) return 1;
        if (in(mx, my, x + 240, y, 26, 20)) return -2;
        if (in(mx, my, x + 270, y, 26, 20)) return 2;
        return 0;
    }

    private int movePriority(List<String> values, int selected, int action) {
        int index = Math.floorMod(selected, values.size());
        if (action == -1 || action == 1) return Math.floorMod(index + action, values.size());
        int target = index + (action == -2 ? -1 : 1);
        if (target >= 0 && target < values.size()) {
            java.util.Collections.swap(values, index, target);
            index = target;
        }
        return index;
    }

    private boolean addIgnoredItem(Set<String> ignored, String input) {
        String id = input.trim().toLowerCase(Locale.ROOT);
        if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
            settingsMessage = "Error: enter a namespaced item ID.";
            return false;
        }
        ignored.add(id);
        settingsMessage = "Added " + id;
        return true;
    }

    private void removeIgnoredItem(Set<String> ignored, int index) {
        if (index < 0 || index >= ignored.size()) return;
        String id = ignored.stream().sorted().toList().get(index);
        ignored.remove(id);
        potionIgnoreScroll = Math.min(potionIgnoreScroll, Math.max(0, Config.potionIgnore.size() - 6));
        inventoryIgnoreScroll = Math.min(inventoryIgnoreScroll, Math.max(0, Config.inventoryIgnore.size() - 4));
        settingsMessage = "Removed " + id;
    }

    private void saveWaypointName() {
        if (waypointNameInput.isBlank()) {
            settingsMessage = "Error: enter a waypoint name.";
            return;
        }
        if (waypointEdit < 0) WaypointManager.add(MinecraftClient.getInstance(), waypointNameInput);
        else WaypointManager.rename(waypointEdit, waypointNameInput);
        waypointNameInput = "";
        waypointEdit = -1;
        waypointNaming = false;
        settingsMessage = "Waypoint saved.";
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (picking) scroll -= (int) Math.signum(vertical);
        else if (settings == null) {
            int maxScroll = Math.max(0, visibleModules().size() - 8);
            moduleScroll = clamp(moduleScroll - (int) Math.signum(vertical) * 2, 0, maxScroll);
        }
        else if (settings == Module.WAYPOINTS)
            waypointScroll = Math.max(0, Math.min(Math.max(0, WaypointManager.ALL.size() - 7),
                    waypointScroll - (int) Math.signum(vertical)));
        else if (settings == Module.AUTOPOTION && settingsPage == 1)
            potionIgnoreScroll = Math.max(0, Math.min(Math.max(0, Config.potionIgnore.size() - 6),
                    potionIgnoreScroll - (int) Math.signum(vertical)));
        else if (settings == Module.INVENTORYMANAGER && settingsPage == 1)
            inventoryIgnoreScroll = Math.max(0, Math.min(Math.max(0, Config.inventoryIgnore.size() - 4),
                    inventoryIgnoreScroll - (int) Math.signum(vertical)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (settings != null && keybindPanel.capturing()) {
            keybindPanel.captureKey(settings, key);
            return true;
        }
        if (settings == Module.AUTOCLICKER && autoClickerPanel.capturing()) {
            autoClickerPanel.captureKey(key);
            return true;
        }
        if (binding != null) {
            int assigned = key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_DELETE
                    || key == GLFW.GLFW_KEY_RIGHT_SHIFT ? -1 : key;
            Module target = binding;
            binding = null;
            if (key == GLFW.GLFW_KEY_DELETE) ModuleKeybinds.clear(target);
            else if (assigned >= 0 && ModuleKeybinds.conflicts(target, assigned, -1).isEmpty()
                    && ModuleKeybinds.vanillaControl(assigned, -1) == null) ModuleKeybinds.set(target, assigned, -1);
            else if (assigned >= 0) {
                // show the reason on the module's Keybind view
                settings = target;
                settingsPage = 0;
                keybindView = true;
                keybindPanel.assign(target, assigned, -1);
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) { close(); return true; }
        if (profileScreen && key == GLFW.GLFW_KEY_ESCAPE) {
            if (profileNameFocused) profileNameFocused = false;
            else profileScreen = false;
            return true;
        }
        if (profileNameFocused) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !profileName.isEmpty())
                profileName = profileName.substring(0, profileName.length() - 1);
            else if (key == GLFW.GLFW_KEY_ENTER) {
                try {
                    Config.saveProfile(profileName);
                    selectedProfile = profileName.trim();
                    profileMessage = "Saved " + selectedProfile;
                    profileName = "";
                } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) { profileError(e); }
            }
            return true;
        }
        if (moduleProfileNameFocused) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !moduleProfileName.isEmpty())
                moduleProfileName = moduleProfileName.substring(0, moduleProfileName.length() - 1);
            else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_ESCAPE)
                moduleProfileNameFocused = false;
            return true;
        }
        if (inventoryIgnoreEditing || potionIgnoreEditing) {
            String ignoreInput = inventoryIgnoreEditing ? inventoryIgnoreInput : potionIgnoreInput;
            if (key == GLFW.GLFW_KEY_BACKSPACE && !ignoreInput.isEmpty()) {
                ignoreInput = ignoreInput.substring(0, ignoreInput.length() - 1);
                if (inventoryIgnoreEditing) inventoryIgnoreInput = ignoreInput;
                else potionIgnoreInput = ignoreInput;
            } else if (key == GLFW.GLFW_KEY_ENTER) {
                Set<String> ignored = inventoryIgnoreEditing ? Config.inventoryIgnore : Config.potionIgnore;
                if (addIgnoredItem(ignored, ignoreInput)) {
                    if (inventoryIgnoreEditing) { inventoryIgnoreInput = ""; inventoryIgnoreEditing = false; }
                    else { potionIgnoreInput = ""; potionIgnoreEditing = false; }
                    Config.save();
                }
            } else if (key == GLFW.GLFW_KEY_ESCAPE) {
                inventoryIgnoreEditing = potionIgnoreEditing = false;
            }
            return true;
        }
        if (waypointNaming) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !waypointNameInput.isEmpty())
                waypointNameInput = waypointNameInput.substring(0, waypointNameInput.length() - 1);
            else if (key == GLFW.GLFW_KEY_ENTER) saveWaypointName();
            else if (key == GLFW.GLFW_KEY_ESCAPE) waypointNaming = false;
            return true;
        }
        if (searchFocused) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !moduleSearch.isEmpty())
                moduleSearch = moduleSearch.substring(0, moduleSearch.length() - 1);
            else if (key == GLFW.GLFW_KEY_ESCAPE) searchFocused = false;
            return true;
        }
        if (settings != null && key == GLFW.GLFW_KEY_ESCAPE) {
            settings = null;
            keybindView = false;
            keybindPanel.close();
            picking = naming = false;
            waypointNaming = false;
            waypointEdit = -1;
            waypointNameInput = "";
            inventoryIgnoreEditing = potionIgnoreEditing = false;
            settingsPage = 0;
            return true;
        }
        if (picking || naming) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (picking && !search.isEmpty()) search = search.substring(0, search.length() - 1);
                if (naming && !Config.fakeName.isEmpty()) Config.fakeName = Config.fakeName.substring(0, Config.fakeName.length() - 1);
            }
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) {
                picking = naming = false;
                settings = null;
                Config.save();
            }
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        int ch = input.codepoint();
        if (ch < 32 || ch == 167) return false;
        if (picking) { search += Character.toString(ch); scroll = 0; }
        if (naming && Config.fakeName.length() < 24) Config.fakeName += Character.toString(ch);
        if (waypointNaming && waypointNameInput.length() < 32)
            waypointNameInput += Character.toString(ch);
        if (profileNameFocused && profileName.length() < 32 && Character.toString(ch).matches("[A-Za-z0-9 _-]"))
            profileName += Character.toString(ch);
        if (moduleProfileNameFocused && moduleProfileName.length() < 32
                && Character.toString(ch).matches("[A-Za-z0-9 _-]"))
            moduleProfileName += Character.toString(ch);
        if (inventoryIgnoreEditing && inventoryIgnoreInput.length() < 128)
            inventoryIgnoreInput += Character.toString(ch);
        if (potionIgnoreEditing && potionIgnoreInput.length() < 128)
            potionIgnoreInput += Character.toString(ch);
        if (searchFocused) {
            moduleSearch += Character.toString(ch);
            moduleScroll = 0;
        }
        return true;
    }

    @Override public void close() {
        Config.save();
        MinecraftClient.getInstance().setScreen(parent);
    }
}
