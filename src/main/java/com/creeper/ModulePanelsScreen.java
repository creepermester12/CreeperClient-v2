package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class ModulePanelsScreen extends Screen {
    private static final int PANEL_WIDTH = 176, PANEL_HEIGHT = 148, HEADER_HEIGHT = 20, ROW_HEIGHT = 18;
    private final Screen parent;
    private final Map<Module.Category, Integer> scrollOffsets = new EnumMap<>(Module.Category.class);
    private Module.Category dragging;
    private double dragOffsetX, dragOffsetY;

    public ModulePanelsScreen(Screen parent) {
        super(Text.literal("CreeperClient Module Panels"));
        this.parent = parent;
    }

    @Override public boolean shouldPause() { return false; }

    private Config.PanelPosition position(Module.Category category) {
        return Config.modulePanelPositions.computeIfAbsent(category.title, title -> {
            int columns = Math.max(1, Math.min(3, width / (PANEL_WIDTH + 12)));
            int index = category.ordinal();
            return new Config.PanelPosition(8 + index % columns * (PANEL_WIDTH + 10),
                    34 + index / columns * (PANEL_HEIGHT + 2));
        });
    }

    private List<Module> modules(Module.Category category) {
        return Module.ALL.stream().filter(module -> module.cat == category).toList();
    }

    private void guiText(DrawContext context, String value, int x, int y, int color) {
        FontManager.drawTextWithShadow(context, value, x, y, color, FontManager.Scope.GUI);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xB0000000);
        context.fill(8, 8, 150, 29, 0xFF17201B);
        guiText(context, "Module Panels", 14, 15, Config.guiAccentColor);
        context.fill(width - 120, 8, width - 62, 29, 0xCC222222);
        guiText(context, "Reset", width - 106, 15, 0xFFFFFFFF);
        context.fill(width - 56, 8, width - 8, 29, 0xCC222222);
        guiText(context, "Back", width - 46, 15, 0xFFFFFFFF);

        for (Module.Category category : Module.Category.values()) {
            Config.PanelPosition point = position(category);
            int x = point.x, y = point.y;
            context.fill(x - 1, y - 1, x + PANEL_WIDTH + 1, y + PANEL_HEIGHT + 1, Config.guiAccentColor);
            context.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, 0xE0141816);
            context.fill(x, y, x + PANEL_WIDTH, y + HEADER_HEIGHT, 0xFF263A2A);
            context.drawItem(new ItemStack(category.icon), x + 4, y + 2);
            guiText(context, category.title, x + 24, y + 6, 0xFFFFFFFF);
            List<Module> modules = modules(category);
            int maxScroll = Math.max(0, modules.size() - 6);
            int scroll = Math.max(0, Math.min(scrollOffsets.getOrDefault(category, 0), maxScroll));
            scrollOffsets.put(category, scroll);
            for (int row = 0; row < Math.min(6, modules.size() - scroll); row++) {
                Module module = modules.get(row + scroll);
                int rowY = y + HEADER_HEIGHT + row * ROW_HEIGHT;
                context.fill(x + 3, rowY + 1, x + PANEL_WIDTH - 3, rowY + ROW_HEIGHT - 1,
                        module.enabled ? 0xFF24452B : 0xAA222222);
                guiText(context, module.name, x + 8, rowY + 5,
                        module.enabled ? module.color : 0xFFDDDDDD);
                guiText(context, module.enabled ? "ON" : "OFF",
                        x + PANEL_WIDTH - 31, rowY + 5, module.enabled ? 0xFF6BFF75 : 0xFF888888);
            }
            if (modules.size() > 6)
                guiText(context, (scroll + 1) + "-" + Math.min(scroll + 6, modules.size())
                        + "/" + modules.size(), x + PANEL_WIDTH - 45, y + PANEL_HEIGHT - 10, 0xFFAAAAAA);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int mx = (int) click.x(), my = (int) click.y();
        if (mx >= width - 56 && mx < width - 8 && my >= 8 && my < 29) {
            close();
            return true;
        }
        if (mx >= width - 120 && mx < width - 62 && my >= 8 && my < 29) {
            Config.modulePanelPositions.clear();
            Config.save();
            return true;
        }
        for (Module.Category category : Module.Category.values()) {
            Config.PanelPosition point = position(category);
            if (mx >= point.x && mx < point.x + PANEL_WIDTH
                    && my >= point.y && my < point.y + HEADER_HEIGHT) {
                dragging = category;
                dragOffsetX = mx - point.x;
                dragOffsetY = my - point.y;
                return true;
            }
            List<Module> modules = modules(category);
            int scroll = scrollOffsets.getOrDefault(category, 0);
            for (int row = 0; row < Math.min(6, modules.size() - scroll); row++) {
                int rowY = point.y + HEADER_HEIGHT + row * ROW_HEIGHT;
                if (mx < point.x + 3 || mx >= point.x + PANEL_WIDTH - 3
                        || my < rowY || my >= rowY + ROW_HEIGHT) continue;
                Module module = modules.get(row + scroll);
                if (click.button() == 1) {
                    MinecraftClient.getInstance().setScreen(ClickGui.settingsScreen(module, this));
                } else if (click.button() == 0) {
                    module.toggle();
                    Config.recentModules.remove(module.name);
                    Config.recentModules.add(0, module.name);
                    while (Config.recentModules.size() > 8) Config.recentModules.removeLast();
                    Config.save();
                }
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (dragging == null) return super.mouseDragged(click, deltaX, deltaY);
        Config.PanelPosition point = position(dragging);
        point.x = Math.max(0, Math.min(width - PANEL_WIDTH, (int) Math.round(click.x() - dragOffsetX)));
        point.y = Math.max(32, Math.min(height - PANEL_HEIGHT, (int) Math.round(click.y() - dragOffsetY)));
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging == null) return super.mouseReleased(click);
        dragging = null;
        Config.save();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        for (Module.Category category : Module.Category.values()) {
            Config.PanelPosition point = position(category);
            if (mouseX < point.x || mouseX >= point.x + PANEL_WIDTH
                    || mouseY < point.y || mouseY >= point.y + PANEL_HEIGHT) continue;
            int maxScroll = Math.max(0, modules(category).size() - 6);
            scrollOffsets.put(category, Math.max(0, Math.min(maxScroll,
                    scrollOffsets.getOrDefault(category, 0) - (int) Math.signum(vertical))));
            return true;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        Config.save();
        MinecraftClient.getInstance().setScreen(parent);
    }
}
