package com.creeper;

import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

/** Settings page of the Auto Clicker module inside ClickGui. Coordinates are ClickGui-local. */
final class AutoClickerPanel {
    interface Painter { void text(DrawContext c, String s, int x, int y, int color); }

    private static final String[] TABS = {"Clicks", "Conditions", "Keys"};
    private static final String[] MODES = {"Fixed", "Random"};
    private static final int ROW = 18, WIDTH = 300, BAR_X = 120, BAR_W = 130;

    private final Painter painter;
    private int tab, x, y, dragging = -1;
    private boolean dropdown;
    private int capturing; // 0 none, 2 hold key (the on/off key is set in the shared Keybind view)
    private String message = "";

    AutoClickerPanel(Painter painter) { this.painter = painter; }

    boolean capturing() { return capturing != 0; }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int rowY(int row) { return y + 20 + row * ROW; }

    void render(DrawContext c, int mx, int my, int left, int top) {
        x = left;
        y = top;
        AutoClickerSettings s = Config.autoClicker;
        for (int i = 0; i < TABS.length; i++) {
            c.fill(x + i * 78, y, x + i * 78 + 74, y + 15, i == tab ? 0xFF2E7D32 : 0xC0222222);
            painter.text(c, TABS[i], x + i * 78 + 6, y + 4, 0xFFFFFFFF);
        }
        String help = message;
        if (tab == 0) {
            painter.text(c, "CPS mode", x, rowY(0) + 4, 0xFFFFFFFF);
            button(c, BAR_X, 0, MODES[s.randomCps ? 1 : 0] + " v");
            slider(c, 1, "Fixed CPS", s.fixedCps, 1, 40, "", !s.randomCps);
            slider(c, 2, "Minimum CPS", s.minCps, 1, 40, "", s.randomCps);
            slider(c, 3, "Maximum CPS", s.maxCps, 1, 40, "", s.randomCps);
            slider(c, 4, "Click delay", s.delayMs, 0, 500, " ms", true);
            slider(c, 5, "Random delay", s.randomDelayMs, 0, 500, " ms", true);
            String[] tips = {"Fixed rate, or random between min and max.", "Used in Fixed mode.",
                    "Lowest random rate.", "Highest random rate.",
                    "Extra pause after every click (lowers CPS).", "Adds 0 to this much pause per click."};
            for (int i = 0; i < tips.length; i++) if (in(mx, my, x, rowY(i), WIDTH, ROW)) help = tips[i];
        } else if (tab == 1) {
            String[] names = {"Left click", "Right click", "Only while holding", "Weapons only", "Need window focus"};
            boolean[] values = {s.left, s.right, s.requireMouse, s.weaponsOnly, s.requireFocus};
            String[] tips = {"Auto attack. Pauses while aiming at a block.", "Auto use of the held item.",
                    "Hold that mouse button to auto click it.", "Left click only with a melee weapon.",
                    "Stop when Minecraft is not focused."};
            for (int i = 0; i < names.length; i++) {
                toggle(c, i, names[i], values[i]);
                if (in(mx, my, x, rowY(i), WIDTH, ROW)) help = tips[i];
            }
        } else {
            toggle(c, 0, "Enabled", Module.AUTOCLICKER.enabled);
            painter.text(c, "Module key: use Keybind above", x, rowY(1) + 4, 0xFFAAAAAA);
            painter.text(c, "Hold key", x, rowY(2) + 4, 0xFFFFFFFF);
            button(c, BAR_X, 2, capturing == 2 ? "Press a key..." : holdName());
            if (in(mx, my, x, rowY(2), WIDTH, ROW)) help = "If set, clicks only while this is held.";
            if (capturing != 0) help = "Esc cancels, Delete clears. Middle/side buttons work.";
        }
        painter.text(c, help, x, rowY(6) + 2, help == message ? 0xFFFFAA55 : 0xFFAAAAAA);
        if (dropdown && tab == 0) // drawn last so it covers the rows below
            for (int i = 0; i < MODES.length; i++) button(c, BAR_X, i + 1, MODES[i]);
    }

    private void button(DrawContext c, int dx, int row, String label) {
        c.fill(x + dx, rowY(row), x + dx + BAR_W, rowY(row) + 16, 0xF0333333);
        painter.text(c, label, x + dx + 5, rowY(row) + 4, 0xFFFFFFFF);
    }

    private void toggle(DrawContext c, int row, String label, boolean on) {
        int bx = x + BAR_X, by = rowY(row) + 3;
        painter.text(c, label, x, rowY(row) + 4, 0xFFFFFFFF);
        c.fill(bx, by, bx + 22, by + 10, on ? 0xFF3BD64A : 0xFF555555);
        c.fill(bx + (on ? 13 : 1), by + 1, bx + (on ? 21 : 9), by + 9, 0xFFFFFFFF);
    }

    private void slider(DrawContext c, int row, String label, int value, int min, int max, String unit,
                        boolean active) {
        int color = active ? 0xFFFFFFFF : 0xFF777777, by = rowY(row) + 7;
        painter.text(c, label, x, rowY(row) + 4, color);
        int fill = (value - min) * BAR_W / (max - min);
        c.fill(x + BAR_X, by, x + BAR_X + BAR_W, by + 3, 0xFF444444);
        c.fill(x + BAR_X, by, x + BAR_X + fill, by + 3, active ? 0xFF3BD64A : 0xFF666666);
        c.fill(x + BAR_X + fill - 2, by - 3, x + BAR_X + fill + 2, by + 6, color);
        painter.text(c, value + unit, x + BAR_X + BAR_W + 8, rowY(row) + 4, color);
    }

    private void setSlider(int row, double mx) {
        AutoClickerSettings s = Config.autoClicker;
        double part = Math.max(0, Math.min(1, (mx - x - BAR_X) / BAR_W));
        int cps = 1 + (int) Math.round(part * 39), ms = (int) Math.round(part * 100) * 5;
        switch (row) {
            case 1 -> s.fixedCps = cps;
            case 2 -> { s.minCps = cps; s.maxCps = Math.max(s.maxCps, cps); }
            case 3 -> { s.maxCps = cps; s.minCps = Math.min(s.minCps, cps); }
            case 4 -> s.delayMs = ms;
            default -> s.randomDelayMs = ms;
        }
        s.sanitize();
    }

    void click(double mx, double my, int button) {
        if (button != 0) return;
        AutoClickerSettings s = Config.autoClicker;
        if (dropdown) {
            for (int i = 0; i < MODES.length; i++)
                if (in(mx, my, x + BAR_X, rowY(i + 1), BAR_W, ROW)) s.randomCps = i == 1;
            dropdown = false;
            Config.save();
            return;
        }
        for (int i = 0; i < TABS.length; i++)
            if (in(mx, my, x + i * 78, y, 74, 15)) {
                tab = i;
                message = "";
                return;
            }
        for (int row = 0; row < 6; row++) {
            if (!in(mx, my, x + BAR_X - 3, rowY(row), BAR_W + 6, ROW - 1)) continue;
            if (tab == 0 && row == 0) dropdown = true;
            else if (tab == 0) { dragging = row; setSlider(row, mx); return; }
            else if (tab == 1) {
                if (row == 0) s.left = !s.left;
                else if (row == 1) s.right = !s.right;
                else if (row == 2) s.requireMouse = !s.requireMouse;
                else if (row == 3) s.weaponsOnly = !s.weaponsOnly;
                else if (row == 4) s.requireFocus = !s.requireFocus;
                Config.save();
            } else if (row == 0) Module.AUTOCLICKER.toggle();
            else if (row == 2) { capturing = row; message = ""; }
        }
    }

    boolean drag(double mx) {
        if (dragging < 0) return false;
        setSlider(dragging, mx);
        return true;
    }

    void release() {
        if (dragging < 0) return;
        dragging = -1;
        Config.save();
    }

    void captureKey(int key) {
        if (key == GLFW.GLFW_KEY_ESCAPE) capturing = 0;
        else if (key == GLFW.GLFW_KEY_DELETE) assign(-1, -1);
        else assign(key, -1);
    }

    void captureMouse(int button) {
        if (button < 2) capturing = 0; // left and right are the buttons being clicked
        else assign(-1, button);
    }

    private void assign(int key, int mouse) {
        capturing = 0;
        message = "";
        if (key >= 0 || mouse >= 0) {
            List<String> conflicts = ModuleKeybinds.conflicts(Module.AUTOCLICKER, key, mouse);
            conflicts.remove("AutoClicker hold");
            KeybindManager.Binding own = ModuleKeybinds.primary(Module.AUTOCLICKER);
            if (own != null && own.key == key && own.mouse == mouse) conflicts.add("its module key");
            if (!conflicts.isEmpty()) {
                message = "Already used by " + conflicts.getFirst();
                return;
            }
        }
        Config.autoClicker.holdKey = key;
        Config.autoClicker.holdMouse = mouse;
        Config.save();
    }

    private static String holdName() {
        AutoClickerSettings s = Config.autoClicker;
        KeybindManager.Binding name = new KeybindManager.Binding(Module.AUTOCLICKER.name, s.holdKey);
        name.mouse = s.holdMouse;
        return name.inputName().toUpperCase(Locale.ROOT);
    }
}
