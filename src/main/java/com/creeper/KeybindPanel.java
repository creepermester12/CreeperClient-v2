package com.creeper;

import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** The "Keybind" view shared by every module's settings. Coordinates are ClickGui-local. */
final class KeybindPanel {
    private final AutoClickerPanel.Painter painter;
    private int x, y;
    private boolean capturing;
    private String message = "";
    private int pendingKey = -1, pendingMouse = -1;

    KeybindPanel(AutoClickerPanel.Painter painter) { this.painter = painter; }

    boolean capturing() { return capturing; }

    void close() {
        capturing = false;
        message = "";
        pendingKey = pendingMouse = -1;
    }

    private void button(DrawContext c, int dx, int dy, int w, String label) {
        c.fill(x + dx, y + dy, x + dx + w, y + dy + 16, 0xF0333333);
        painter.text(c, label, x + dx + 5, y + dy + 4, 0xFFFFFFFF);
    }

    void render(DrawContext c, Module module, int left, int top) {
        x = left;
        y = top;
        KeybindManager.Binding binding = ModuleKeybinds.primary(module);
        String key = capturing ? "Press a key..." : binding == null ? "Unassigned" : binding.combinationName();
        String mode = binding == null ? "-" : KeybindManager.normalizedMode(binding.activation);
        painter.text(c, "Key", x, y + 4, 0xFFFFFFFF);
        button(c, 60, 0, 150, key);
        button(c, 216, 0, 50, "Clear");
        painter.text(c, "Mode", x, y + 26, 0xFFFFFFFF);
        button(c, 60, 22, 150, mode);
        String info = message;
        if (info.isEmpty() && capturing) info = "Esc cancels, Delete clears. Middle/side buttons work.";
        if (info.isEmpty() && binding != null) {
            List<String> shared = ModuleKeybinds.conflicts(module, binding.key, binding.mouse);
            if (!shared.isEmpty()) info = "Also used by " + shared.getFirst();
        }
        painter.text(c, info, x, y + 48, 0xFFFFAA55);
        painter.text(c, "Hold: on only while the key is down.", x, y + 64, 0xFFAAAAAA);
        if (ModuleKeybinds.count(module) > 1)
            painter.text(c, "More bindings exist in the keybind editor.", x, y + 78, 0xFFAAAAAA);
    }

    void click(Module module, double mx, double my, int mouseButton) {
        if (mouseButton != 0) return;
        double dx = mx - x, dy = my - y;
        if (dy >= 0 && dy < 16 && dx >= 60 && dx < 210) {
            capturing = true;
            message = "";
        } else if (dy >= 0 && dy < 16 && dx >= 216 && dx < 266) {
            ModuleKeybinds.clear(module);
            close();
        } else if (dy >= 22 && dy < 38 && dx >= 60 && dx < 210) ModuleKeybinds.toggleMode(module);
    }

    void captureKey(Module module, int key) {
        if (key == GLFW.GLFW_KEY_ESCAPE) close();
        else if (key == GLFW.GLFW_KEY_DELETE) {
            ModuleKeybinds.clear(module);
            close();
        } else assign(module, key, -1);
    }

    void captureMouse(Module module, int button) {
        if (button < 2) close(); // left and right click stay free for the game
        else assign(module, -1, button);
    }

    /** Assigns unless another module owns the input; a Minecraft control needs a second press. */
    void assign(Module module, int key, int mouse) {
        List<String> used = ModuleKeybinds.conflicts(module, key, mouse);
        if (!used.isEmpty()) {
            capturing = false;
            message = "Not set: used by " + used.getFirst();
            return;
        }
        String vanilla = ModuleKeybinds.vanillaControl(key, mouse);
        if (vanilla != null && (pendingKey != key || pendingMouse != mouse)) {
            pendingKey = key;
            pendingMouse = mouse;
            capturing = true;
            message = "Minecraft uses it (" + vanilla + "). Press again.";
            return;
        }
        ModuleKeybinds.set(module, key, mouse);
        close();
    }
}
