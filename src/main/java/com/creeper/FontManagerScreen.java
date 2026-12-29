package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.awt.FontFormatException;
import java.io.IOException;

public final class FontManagerScreen extends Screen {
    private final Screen parent;
    private FontManager.Scope scope = FontManager.Scope.GUI;
    private String path = "";
    private String message = "";
    private boolean pathFocused;

    public FontManagerScreen(Screen parent) {
        super(Text.literal("CreeperClient Fonts"));
        this.parent = parent;
    }

    @Override public boolean shouldPause() { return false; }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xAA000000);
        int x = width / 2 - 150, y = height / 2 - 96;
        context.fill(x, y, x + 300, y + 192, 0xE0101514);
        context.fill(x, y, x + 300, y + 22, 0xFF263A2A);
        guiText(context, "Custom font manager", x + 8, y + 7, Config.guiAccentColor);
        button(context, mouseX, mouseY, x + 12, y + 32, 132,
                scope == FontManager.Scope.GUI ? "GUI font *" : "GUI font");
        button(context, mouseX, mouseY, x + 156, y + 32, 132,
                scope == FontManager.Scope.HUD ? "HUD font *" : "HUD font");

        int fontSize = FontManager.size(scope);
        guiText(context, "Size: " + fontSize, x + 16, y + 63, 0xFFFFFFFF);
        button(context, mouseX, mouseY, x + 108, y + 57, 38, "-");
        button(context, mouseX, mouseY, x + 152, y + 57, 38, "+");
        guiText(context, "Local TTF / OTF path:", x + 12, y + 87, 0xFFCCCCCC);
        context.fill(x + 12, y + 101, x + 288, y + 123, pathFocused ? 0xFF24452B : 0xC0111111);
        String configured = scope == FontManager.Scope.GUI ? Config.guiFontPath : Config.hudFontPath;
        String fieldText = path.isEmpty() ? configured : path;
        guiText(context, truncate(fieldText, 43) + (pathFocused ? "_" : ""),
                x + 17, y + 108, 0xFFFFFFFF);

        button(context, mouseX, mouseY, x + 12, y + 132, 112, "Load font");
        button(context, mouseX, mouseY, x + 132, y + 132, 112, "Use default");
        button(context, mouseX, mouseY, x + 248, y + 132, 40, "Back");
        String preview = "CreeperClient 0123456789";
        FontManager.drawTextWithShadow(context, preview, x + 12, y + 158,
                Config.guiAccentColor, scope);
        guiText(context, truncate(message, 48), x + 12, y + 178,
                message.startsWith("Error") ? 0xFFFF7777 : 0xFFAAAAAA);
    }

    private void guiText(DrawContext context, String text, int x, int y, int color) {
        FontManager.drawTextWithShadow(context, text, x, y, color, FontManager.Scope.GUI);
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, Math.max(1, max - 3)) + "...";
    }

    private void button(DrawContext context, int mouseX, int mouseY, int x, int y, int width, String label) {
        boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 20;
        context.fill(x, y, x + width, y + 20, hover ? 0xFF347A39 : 0xCC222222);
        guiText(context, label, x + 5, y + 6, 0xFFFFFFFF);
    }

    private void loadFont() {
        try {
            String saved = FontManager.loadFromFile(scope, path);
            path = saved;
            pathFocused = false;
            message = "Loaded and copied font to CreeperClient config.";
        } catch (IOException | FontFormatException | IllegalArgumentException e) {
            message = "Error: " + e.getMessage();
            Creeper.LOGGER.warn("Could not load selected {} font", scope, e);
        }
    }

    private void adjustSize(int delta) {
        try {
            FontManager.adjustSize(scope, delta);
        } catch (IOException e) {
            message = "Error: could not save font size: " + e.getMessage();
            Creeper.LOGGER.warn("Could not save custom font size", e);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int x = width / 2 - 150, y = height / 2 - 96;
        int mx = (int) click.x(), my = (int) click.y();
        if (inside(mx, my, x + 12, y + 32, 132, 20)) {
            scope = FontManager.Scope.GUI;
            pathFocused = false;
            return true;
        }
        if (inside(mx, my, x + 156, y + 32, 132, 20)) {
            scope = FontManager.Scope.HUD;
            pathFocused = false;
            return true;
        }
        if (inside(mx, my, x + 108, y + 57, 38, 20)) {
            adjustSize(-1);
            return true;
        }
        if (inside(mx, my, x + 152, y + 57, 38, 20)) {
            adjustSize(1);
            return true;
        }
        if (inside(mx, my, x + 12, y + 101, 276, 22)) {
            pathFocused = true;
            path = "";
            return true;
        }
        pathFocused = false;
        if (inside(mx, my, x + 12, y + 132, 112, 20)) {
            loadFont();
            return true;
        }
        if (inside(mx, my, x + 132, y + 132, 112, 20)) {
            try {
                FontManager.useDefault(scope);
                path = "";
                message = "Using Minecraft's default font.";
            } catch (IOException e) {
                message = "Error: could not reset font: " + e.getMessage();
                Creeper.LOGGER.warn("Could not reset custom font", e);
            }
            return true;
        }
        if (inside(mx, my, x + 248, y + 132, 40, 20)) {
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
        if (pathFocused) {
            if (input.key() == GLFW.GLFW_KEY_BACKSPACE && !path.isEmpty())
                path = path.substring(0, path.offsetByCodePoints(path.length(), -1));
            else if (input.key() == GLFW.GLFW_KEY_ENTER) loadFont();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        int codepoint = input.codepoint();
        if (!pathFocused || Character.isISOControl(codepoint) || path.codePointCount(0, path.length()) >= 512)
            return false;
        path += Character.toString(codepoint);
        return true;
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }
}
