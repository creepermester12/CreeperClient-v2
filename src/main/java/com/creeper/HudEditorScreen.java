package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.io.IOException;
import java.util.List;

public final class HudEditorScreen extends Screen {
    private final Screen parent;
    private int selected, scroll;
    private boolean dragging, snapToGrid = true, profileFocused;
    private double lastMouseX, lastMouseY;
    private String profileName = "", message = "";

    public HudEditorScreen(Screen parent) {
        super(Text.literal("CreeperClient HUD Editor"));
        this.parent = parent;
    }

    @Override public boolean shouldPause() { return false; }

    private static Module moduleFor(String id) {
        return switch (id) {
            case "Info" -> Module.INFO;
            case "EffectsHUD" -> Module.EFFECTSHUD;
            case "ActiveModules" -> Module.GUI;
            case "ArmorHUD" -> Module.ARMORHUD;
            case "DurabilityAlert" -> Module.DURABILITYALERT;
            case "TotemCounter" -> Module.TOTEMCOUNTER;
            case "PingDisplay" -> Module.PINGDISPLAY;
            case "CPSDisplay" -> Module.CPSDISPLAY;
            case "Keystrokes" -> Module.KEYSTROKES;
            case "ReachDisplay" -> Module.REACHDISPLAY;
            case "InventoryHUD" -> Module.INVENTORYHUD;
            case "SessionInfo" -> Module.SESSIONINFO;
            case "ServerInfo" -> Module.SERVERINFO;
            case "KeybindHUD" -> Module.KEYBINDHUD;
            case "Notifications" -> Module.NOTIFICATIONS;
            case "KeybindVisualizer" -> Module.KEYBINDVISUALIZER;
            case "ShulkerPreview" -> Module.SHULKPREVIEW;
            case "EnchantmentHelper" -> Module.ENCHANTMENTHELPER;
            case "PerformanceMonitor" -> Module.PERFORMANCEMONITOR;
            case "DeathCoordinates" -> Module.DEATHCOORDS;
            default -> null;
        };
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xAA000000);
        HudRenderer.render(context, true);
        int x = width - 260, y = 14;
        context.fill(x, y, x + 246, y + height - 28, 0xE0101514);
        context.fill(x, y, x + 246, y + 24, 0xFF263A2A);
        guiText(context, "HUD Editor", x + 8, y + 8, Config.guiAccentColor);
        List<String> elements = HudRenderer.elementIds();
        int rowHeight = 17, visibleRows = Math.max(1, (height - 165) / rowHeight);
        scroll = Math.min(scroll, Math.max(0, elements.size() - visibleRows));
        for (int i = scroll; i < Math.min(elements.size(), scroll + visibleRows); i++) {
            String id = elements.get(i);
            int rowY = y + 31 + (i - scroll) * rowHeight;
            Module module = moduleFor(id);
            context.fill(x + 5, rowY, x + 239, rowY + 15, i == selected ? 0xFF24452B : 0xAA222222);
            guiText(context, id, x + 10, rowY + 4, 0xFFFFFFFF);
            guiText(context, module != null && module.enabled ? "On" : "Off",
                    x + 202, rowY + 4, module != null && module.enabled ? 0xFF6BFF75 : 0xFF888888);
        }
        String id = elements.get(selected);
        Config.HudSettings settings = Config.getHudSettings(id);
        int controlY = y + height - 146;
        guiText(context, id + " | pos " + settings.x + ", " + settings.y,
                x + 8, controlY, 0xFFFFFFFF);
        button(context, mouseX, mouseY, x + 6, controlY + 13, 72, "Toggle");
        button(context, mouseX, mouseY, x + 82, controlY + 13, 62, "Scale -");
        button(context, mouseX, mouseY, x + 148, controlY + 13, 62, "Scale +");
        button(context, mouseX, mouseY, x + 6, controlY + 36, 72, "Color 1");
        button(context, mouseX, mouseY, x + 82, controlY + 36, 62, "BG " + (settings.background ? "On" : "Off"));
        button(context, mouseX, mouseY, x + 148, controlY + 36, 62, "Text size");
        button(context, mouseX, mouseY, x + 6, controlY + 59, 72, "Reset");
        button(context, mouseX, mouseY, x + 82, controlY + 59, 62, "Gradient");
        button(context, mouseX, mouseY, x + 148, controlY + 59, 62, "Rounded");
        button(context, mouseX, mouseY, x + 6, controlY + 82, 72,
                Math.round(settings.opacity * 100) + "% opacity");
        button(context, mouseX, mouseY, x + 82, controlY + 82, 62, "Anim " + settings.animation);
        button(context, mouseX, mouseY, x + 148, controlY + 82, 62, "Snap " + (snapToGrid ? "On" : "Off"));
        guiText(context, "Profile: " + profileName + (profileFocused ? "_" : ""),
                x + 8, y + height - 18, 0xFFBBBBBB);

        int px = x + 72;
        button(context, mouseX, mouseY, px, 17, 76, "Save HUD");
        button(context, mouseX, mouseY, px + 82, 17, 92, "Load HUD");
        guiText(context, "Drag corner of ClickGUI to resize it.",
                px, 42, 0xFFAAAAAA);
        guiText(context, message, px, 66,
                message.startsWith("Error") ? 0xFFFF7777 : 0xFFAAAAAA);
        guiText(context, "Fonts: custom GUI/HUD fonts (click to edit)",
                px, 90, 0xFFAAAAAA);
    }

    private void guiText(DrawContext context, String text, int x, int y, int color) {
        FontManager.drawTextWithShadow(context, text, x, y, color, FontManager.Scope.GUI);
    }

    private void button(DrawContext context, int mx, int my, int x, int y, int w, String label) {
        context.fill(x, y, x + w, y + 19, mx >= x && mx < x + w && my >= y && my < y + 19
                ? 0xFF347A39 : 0xCC222222);
        guiText(context, label, x + 4, y + 6, 0xFFFFFFFF);
    }

    private int[] bounds(String id) {
        Config.HudSettings settings = Config.getHudSettings(id);
        int x = settings.x;
        int y = settings.y;
        if (x < 0) x = width - 190;
        int w = switch (id) {
            case "ArmorHUD" -> 84;
            case "InventoryHUD" -> 184;
            case "ActiveModules" -> 170;
            default -> 150;
        };
        int h = id.equals("ArmorHUD") || id.equals("InventoryHUD") ? 32 : 24;
        return new int[]{x, y, w, h};
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int mx = (int) click.x(), my = (int) click.y();
        if (!inside(mx, my, width - 252, height - 19, 230, 18)) profileFocused = false;
        List<String> elements = HudRenderer.elementIds();
        String id = elements.get(selected);
        int panelX = width - 260, panelY = 14, rowHeight = 17;
        int visibleRows = Math.max(1, (height - 165) / rowHeight);
        for (int i = scroll; i < Math.min(elements.size(), scroll + visibleRows); i++) {
            int rowY = panelY + 31 + (i - scroll) * rowHeight;
            if (mx >= panelX + 5 && mx < panelX + 239 && my >= rowY && my < rowY + 15) {
                selected = i;
                return true;
            }
        }
        int controlY = panelY + height - 146;
        if (inside(mx, my, panelX, 14, 246, height - 28)) {
            Config.HudSettings settings = Config.getHudSettings(id);
            Module module = moduleFor(id);
            if (inside(mx, my, panelX + 6, controlY + 13, 72, 19) && module != null) {
                module.toggle();
                return true;
            }
            if (inside(mx, my, panelX + 82, controlY + 13, 62, 19))
                settings.scale = Math.max(0.5f, settings.scale - 0.1f);
            else if (inside(mx, my, panelX + 148, controlY + 13, 62, 19))
                settings.scale = Math.min(3f, settings.scale + 0.1f);
            else if (inside(mx, my, panelX + 6, controlY + 36, 72, 19)) {
                if (click.button() == 1) settings.secondaryColor = nextColor(settings.secondaryColor);
                else settings.color = nextColor(settings.color);
            }
            else if (inside(mx, my, panelX + 82, controlY + 36, 62, 19))
                settings.background = !settings.background;
            else if (inside(mx, my, panelX + 148, controlY + 36, 62, 19))
                settings.textSize = settings.textSize >= 20 ? 8 : settings.textSize + 2;
            else if (inside(mx, my, panelX + 6, controlY + 59, 72, 19)) {
                settings.x = defaultX(id);
                settings.y = defaultY(id);
                settings.scale = 1f;
                settings.color = module == null ? 0xFFFFFFFF : module.color;
                settings.secondaryColor = settings.color;
                settings.background = true;
                settings.opacity = 1f;
                settings.gradient = false;
                settings.rounded = false;
                settings.animation = "None";
                settings.textSize = 11;
            } else if (inside(mx, my, panelX + 82, controlY + 59, 62, 19))
                settings.gradient = !settings.gradient;
            else if (inside(mx, my, panelX + 148, controlY + 59, 62, 19))
                settings.rounded = !settings.rounded;
            else if (inside(mx, my, panelX + 6, controlY + 82, 72, 19))
                settings.opacity = settings.opacity <= 0.3f ? 1f : settings.opacity - 0.25f;
            else if (inside(mx, my, panelX + 82, controlY + 82, 62, 19)) {
                List<String> animations = List.of("None", "Fade", "Slide");
                settings.animation = animations.get((animations.indexOf(settings.animation) + 1) % animations.size());
            } else if (inside(mx, my, panelX + 148, controlY + 82, 62, 19))
                snapToGrid = !snapToGrid;
            else if (inside(mx, my, panelX + 72, 17, 76, 19)) {
                try {
                    Config.saveHudProfile(profileName);
                    message = "HUD profile saved.";
                } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) {
                    message = "Error: " + e.getMessage();
                    Creeper.LOGGER.warn("Could not save HUD profile", e);
                }
            } else if (inside(mx, my, panelX + 154, 17, 92, 19)) {
                try {
                    Config.loadHudProfile(profileName);
                    message = "HUD profile loaded.";
                } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) {
                    message = "Error: " + e.getMessage();
                    Creeper.LOGGER.warn("Could not load HUD profile", e);
                }
            } else if (inside(mx, my, panelX + 72, 90, 174, 16)) {
                MinecraftClient.getInstance().setScreen(new FontManagerScreen(this));
                return true;
            } else if (inside(mx, my, panelX + 8, height - 19, 230, 18)) profileFocused = true;
            else return true;
            syncEffectsSettings(id, settings);
            Config.save();
            return true;
        }
        int[] box = bounds(id);
        if (mx >= box[0] - 3 && mx <= box[0] + box[2] && my >= box[1] - 3 && my <= box[1] + box[3]) {
            dragging = true;
            lastMouseX = mx;
            lastMouseY = my;
            return true;
        }
        return true;
    }

    private static void syncEffectsSettings(String id, Config.HudSettings settings) {
        if (!id.equals("EffectsHUD")) return;
        Config.effectsHudX = settings.x;
        Config.effectsHudY = settings.y;
        Config.effectsHudScale = settings.scale;
        Config.effectsHudColor = settings.color;
        Config.effectsHudTextSize = settings.textSize;
        Config.effectsHudBackground = settings.background;
    }

    private static int defaultX(String id) {
        return switch (id) {
            case "EffectsHUD" -> 4;
            case "ActiveModules" -> -1;
            case "ArmorHUD" -> 4;
            case "InventoryHUD" -> 4;
            default -> 4;
        };
    }

    private static int defaultY(String id) {
        int index = HudRenderer.elementIds().indexOf(id);
        return Math.max(4, index * 24 + 4);
    }

    private static int nextColor(int current) {
        int[] colors = {0xFF55FFAA, 0xFFFF5555, 0xFFFFAA00, 0xFF55AAFF,
                0xFFFFFF55, 0xFFCC77FF, 0xFFFFFFFF, 0xFF55FFFF};
        for (int i = 0; i < colors.length; i++) if (colors[i] == current)
            return colors[(i + 1) % colors.length];
        return colors[0];
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (!dragging) return super.mouseDragged(click, dx, dy);
        String id = HudRenderer.elementIds().get(selected);
        Config.HudSettings settings = Config.getHudSettings(id);
        int[] box = bounds(id);
        int elementWidth = Math.round(box[2] * settings.scale);
        settings.x = Math.max(0, Math.min(width - elementWidth, box[0] + (int) Math.round(dx)));
        settings.y = Math.max(0, box[1] + (int) Math.round(dy));
        if (snapToGrid) {
            settings.x = Math.round(settings.x / 4f) * 4;
            settings.y = Math.round(settings.y / 4f) * 4;
        }
        if (id.equals("EffectsHUD")) {
            syncEffectsSettings(id, settings);
        }
        lastMouseX += dx;
        lastMouseY += dy;
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging) {
            dragging = false;
            Config.save();
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (profileFocused) {
            if (input.key() == GLFW.GLFW_KEY_BACKSPACE && !profileName.isEmpty())
                profileName = profileName.substring(0, profileName.length() - 1);
            else if (input.key() == GLFW.GLFW_KEY_ENTER) profileFocused = false;
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        int codepoint = input.codepoint();
        if (profileFocused && profileName.length() < 32 && Character.toString(codepoint).matches("[A-Za-z0-9 _-]")) {
            profileName += Character.toString(codepoint);
            return true;
        }
        return false;
    }

    @Override
    public void close() {
        Config.save();
        MinecraftClient.getInstance().setScreen(parent);
    }
}
