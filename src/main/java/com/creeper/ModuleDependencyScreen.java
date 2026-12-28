package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.io.IOException;
import java.util.List;

public final class ModuleDependencyScreen extends Screen {
    private final Screen parent;
    private final List<Module> modules = Module.ALL.stream()
            .filter(module -> module != Module.SELFDESTRUCT).toList();
    private int selectedIndex, targetIndex = 1;
    private boolean conflictMode, confirmEnable;
    private String message = "";

    public ModuleDependencyScreen(Screen parent) {
        super(Text.literal("CreeperClient Module Dependencies"));
        this.parent = parent;
    }

    @Override public boolean shouldPause() { return false; }

    private Module selected() {
        return modules.get(Math.floorMod(selectedIndex, modules.size()));
    }

    private Module target() {
        return modules.get(Math.floorMod(targetIndex, modules.size()));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xAA000000);
        int x = width / 2 - 170, y = height / 2 - 119;
        context.fill(x, y, x + 340, y + 238, 0xE0101514);
        context.fill(x, y, x + 340, y + 23, 0xFF263A2A);
        label(context, "Module dependency manager", x + 10, y + 7, Config.guiAccentColor);

        label(context, "Module", x + 12, y + 39, 0xFFCCCCCC);
        button(context, mouseX, mouseY, x + 84, y + 32, 24, "<");
        label(context, selected().name, x + 116, y + 39, selected().color);
        button(context, mouseX, mouseY, x + 288, y + 32, 24, ">");

        label(context, "Target", x + 12, y + 67, 0xFFCCCCCC);
        button(context, mouseX, mouseY, x + 84, y + 60, 24, "<");
        label(context, target().name, x + 116, y + 67, target().color);
        button(context, mouseX, mouseY, x + 288, y + 60, 24, ">");

        button(context, mouseX, mouseY, x + 12, y + 91, 140,
                conflictMode ? "Rule: Incompatible" : "Rule: Depends on");
        button(context, mouseX, mouseY, x + 160, y + 91, 76, "Add");
        button(context, mouseX, mouseY, x + 244, y + 91, 84, "Remove");
        label(context, "Requires: " + truncate(String.join(", ",
                ModuleDependencyManager.dependencies(selected())), 41), x + 12, y + 123, 0xFFAAAAAA);
        label(context, "Incompatible: " + truncate(String.join(", ",
                ModuleDependencyManager.incompatibilities(selected())), 36), x + 12, y + 143, 0xFFFFAA77);

        List<String> missing = ModuleDependencyManager.missingDependencies(selected());
        String enableLabel = confirmEnable ? "Confirm enable with dependencies"
                : missing.isEmpty() ? "Enable selected" : "Preview dependency enable";
        button(context, mouseX, mouseY, x + 12, y + 171, 196, enableLabel);
        button(context, mouseX, mouseY, x + 244, y + 203, 84, "Back");
        label(context, truncate(message, 50), x + 12, y + 199,
                message.startsWith("Error") ? 0xFFFF7777 : 0xFFAAAAAA);
    }

    private void label(DrawContext context, String text, int x, int y, int color) {
        FontManager.drawTextWithShadow(context, text, x, y, color, FontManager.Scope.GUI);
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, Math.max(1, max - 3)) + "...";
    }

    private void button(DrawContext context, int mouseX, int mouseY, int x, int y, int width, String text) {
        boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 20;
        context.fill(x, y, x + width, y + 20, hover ? 0xFF347A39 : 0xCC222222);
        label(context, text, x + 5, y + 6, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int x = width / 2 - 170, y = height / 2 - 119;
        int mx = (int) click.x(), my = (int) click.y();
        if (inside(mx, my, x + 84, y + 32, 24, 20)) {
            selectedIndex = Math.floorMod(selectedIndex - 1, modules.size());
            confirmEnable = false;
            return true;
        }
        if (inside(mx, my, x + 288, y + 32, 24, 20)) {
            selectedIndex = Math.floorMod(selectedIndex + 1, modules.size());
            confirmEnable = false;
            return true;
        }
        if (inside(mx, my, x + 84, y + 60, 24, 20)) {
            targetIndex = Math.floorMod(targetIndex - 1, modules.size());
            return true;
        }
        if (inside(mx, my, x + 288, y + 60, 24, 20)) {
            targetIndex = Math.floorMod(targetIndex + 1, modules.size());
            return true;
        }
        if (inside(mx, my, x + 12, y + 91, 140, 20)) {
            conflictMode = !conflictMode;
            message = "";
            return true;
        }
        if (inside(mx, my, x + 160, y + 91, 76, 20)) {
            try {
                if (conflictMode) ModuleDependencyManager.addIncompatibility(selected().name, target().name);
                else ModuleDependencyManager.addDependency(selected().name, target().name);
                Config.saveOrThrow();
                message = conflictMode ? "Incompatibility rule saved." : "Dependency rule saved.";
            } catch (IllegalArgumentException e) {
                message = "Error: " + e.getMessage();
            } catch (IOException e) {
                message = "Error: could not save rule: " + e.getMessage();
                Creeper.LOGGER.warn("Could not persist module dependency rule", e);
            }
            return true;
        }
        if (inside(mx, my, x + 244, y + 91, 84, 20)) {
            if (conflictMode) ModuleDependencyManager.removeIncompatibility(selected(), target());
            else ModuleDependencyManager.removeDependency(selected(), target());
            try {
                Config.saveOrThrow();
                message = "Rule removed.";
            } catch (IOException e) {
                message = "Error: could not save rule removal: " + e.getMessage();
                Creeper.LOGGER.warn("Could not persist module dependency rule removal", e);
            }
            return true;
        }
        if (inside(mx, my, x + 12, y + 171, 196, 20)) {
            List<String> missing = ModuleDependencyManager.missingDependencies(selected());
            if (!missing.isEmpty() && !confirmEnable) {
                confirmEnable = true;
                message = "Will enable: " + String.join(", ", missing);
            } else {
                confirmEnable = false;
                try {
                    message = ModuleDependencyManager.enableWithDependencies(selected())
                            ? "Dependency activation completed." : "Error: see chat for blocked dependencies.";
                } catch (IOException | IllegalArgumentException e) {
                    message = "Error: " + e.getMessage();
                    Creeper.LOGGER.warn("Could not enable module dependencies", e);
                }
            }
            return true;
        }
        if (inside(mx, my, x + 244, y + 203, 84, 20)) {
            close();
            return true;
        }
        return true;
    }

    private static boolean inside(int mx, int my, int x, int y, int width, int height) {
        return mx >= x && mx < x + width && my >= y && my < y + height;
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyInput input) {
        if (input.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }
}
