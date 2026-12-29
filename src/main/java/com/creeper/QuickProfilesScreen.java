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

public final class QuickProfilesScreen extends Screen {
    private final Screen parent;
    private String name = "", selectedPreset = "", selectedProfile = "", message = "";
    private boolean nameFocused;
    private List<String> profileNames = List.of();
    private List<String> previewLines = List.of();

    public QuickProfilesScreen(Screen parent) {
        super(Text.literal("CreeperClient Quick Profiles"));
        this.parent = parent;
        refreshProfiles();
    }

    @Override public boolean shouldPause() { return false; }

    private void refreshProfiles() {
        try {
            profileNames = Config.profiles();
        } catch (IOException e) {
            profileNames = List.of();
            message = "Error: " + e.getMessage();
            Creeper.LOGGER.warn("Could not list configuration profiles", e);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xAA000000);
        int x = width / 2 - 190, y = height / 2 - 160;
        context.fill(x, y, x + 380, y + 320, 0xE0101514);
        context.fill(x, y, x + 380, y + 23, 0xFF263A2A);
        label(context, "Quick profiles", x + 10, y + 7, Config.guiAccentColor);
        label(context, "Custom saves include module, keybind, GUI and HUD state.", x + 12, y + 24, 0xFFAAAAAA);
        String[] presets = {"Survival", "Combat", "Building"};
        for (int i = 0; i < presets.length; i++) {
            String preset = presets[i];
            button(context, mouseX, mouseY, x + 12 + i * 120, y + 32, 112, 21,
                    selectedPreset.equals(preset) ? "Apply " + preset : preset);
        }
        label(context, previewLines.isEmpty() ? "Click once to preview; click again to apply."
                : truncate(previewLines.get(0), 55), x + 12, y + 59, 0xFFAAAAAA);
        if (previewLines.size() > 1)
            label(context, truncate(previewLines.get(1), 55), x + 12, y + 77, 0xFFAAAAAA);
        label(context, truncate(message, 55), x + 12, y + 96,
                message.startsWith("Error") ? 0xFFFF7777 : 0xFFAAAAAA);

        label(context, "Save current full configuration:", x + 12, y + 116, 0xFFCCCCCC);
        context.fill(x + 12, y + 129, x + 245, y + 150, nameFocused ? 0xFF24452B : 0xC0111111);
        label(context, "Name: " + name + (nameFocused ? "_" : ""), x + 17, y + 135, 0xFFFFFFFF);
        button(context, mouseX, mouseY, x + 253, y + 129, 115, 21, "Save new");

        label(context, "Saved profiles (select to preview, select again to apply):", x + 12, y + 160,
                0xFFCCCCCC);
        for (int i = 0; i < Math.min(4, profileNames.size()); i++) {
            String profile = profileNames.get(i);
            int rowY = y + 176 + i * 20;
            button(context, mouseX, mouseY, x + 12, rowY, 356, 18,
                    (profile.equals(selectedProfile) ? "* " : "") + profile);
        }
        button(context, mouseX, mouseY, x + 284, y + 291, 84, 20, "Back");
    }

    private void label(DrawContext context, String value, int x, int y, int color) {
        FontManager.drawTextWithShadow(context, value, x, y, color, FontManager.Scope.GUI);
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, Math.max(1, max - 3)) + "...";
    }

    private void button(DrawContext context, int mouseX, int mouseY, int x, int y, int w, int h, String value) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        context.fill(x, y, x + w, y + h, hover ? 0xFF347A39 : 0xCC222222);
        label(context, truncate(value, Math.max(5, w / 6)), x + 5, y + Math.max(3, (h - 8) / 2),
                0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int x = width / 2 - 190, y = height / 2 - 160;
        int mx = (int) click.x(), my = (int) click.y();
        for (int i = 0; i < Config.quickProfiles().size(); i++) {
            String preset = Config.quickProfiles().get(i);
            if (!inside(mx, my, x + 12 + i * 120, y + 32, 112, 21)) continue;
            nameFocused = false;
            selectedProfile = "";
            try {
                if (preset.equals(selectedPreset)) {
                    Config.applyQuickProfile(preset);
                    message = preset + " profile applied.";
                    selectedPreset = "";
                    previewLines = List.of();
                } else {
                    selectedPreset = preset;
                    previewLines = Config.previewQuickProfile(preset);
                    message = "";
                }
            } catch (IOException | IllegalArgumentException e) {
                message = "Error: " + e.getMessage();
                Creeper.LOGGER.warn("Could not apply quick profile {}", preset, e);
            }
            return true;
        }
        if (inside(mx, my, x + 12, y + 129, 233, 21)) {
            nameFocused = true;
            return true;
        }
        nameFocused = false;
        if (inside(mx, my, x + 253, y + 129, 115, 21)) {
            try {
                Config.saveProfile(name);
                message = "Saved full profile " + name.trim() + ".";
                name = "";
                refreshProfiles();
            } catch (IOException | IllegalArgumentException e) {
                message = "Error: " + e.getMessage();
                Creeper.LOGGER.warn("Could not save quick configuration profile", e);
            }
            return true;
        }
        for (int i = 0; i < Math.min(4, profileNames.size()); i++) {
            String profile = profileNames.get(i);
            int rowY = y + 176 + i * 20;
            if (!inside(mx, my, x + 12, rowY, 356, 18)) continue;
            selectedPreset = "";
            try {
                if (profile.equals(selectedProfile)) {
                    Config.loadProfile(profile);
                    message = "Loaded profile " + profile + ".";
                    selectedProfile = "";
                    previewLines = List.of();
                } else {
                    selectedProfile = profile;
                    List<String> changes = Config.previewProfile(profile);
                    previewLines = changes.isEmpty() ? List.of("Profile matches current settings.")
                            : List.of("Changed fields: " + String.join(", ",
                                    changes.subList(0, Math.min(5, changes.size()))));
                    message = "";
                }
            } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) {
                message = "Error: " + e.getMessage();
                Creeper.LOGGER.warn("Could not load configuration profile {}", profile, e);
            }
            return true;
        }
        if (inside(mx, my, x + 284, y + 291, 84, 20)) {
            close();
            return true;
        }
        return true;
    }

    private static boolean inside(int mx, int my, int x, int y, int width, int height) {
        return mx >= x && mx < x + width && my >= y && my < y + height;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (nameFocused) {
            if (input.key() == GLFW.GLFW_KEY_BACKSPACE && !name.isEmpty())
                name = name.substring(0, name.offsetByCodePoints(name.length(), -1));
            else if (input.key() == GLFW.GLFW_KEY_ENTER) nameFocused = false;
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        int codepoint = input.codepoint();
        if (!nameFocused || name.codePointCount(0, name.length()) >= 32
                || !Character.toString(codepoint).matches("[A-Za-z0-9 _-]")) return false;
        name += Character.toString(codepoint);
        return true;
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }
}
