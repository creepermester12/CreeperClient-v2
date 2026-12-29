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
import java.util.Locale;

public final class KeybindEditorScreen extends Screen {
    private static final int WIDTH = 520, HEIGHT = 350;
    private final Screen parent;
    private int selected = -1, scroll;
    private String search = "", profileName = "", message = "";
    private boolean searchFocused, profileFocused, captureKeyboard, captureMouse;

    public KeybindEditorScreen(Screen parent) {
        super(Text.literal("CreeperClient Keybinds"));
        this.parent = parent;
    }

    private int left() { return (width - WIDTH) / 2; }
    private int top() { return (height - HEIGHT) / 2; }

    @Override public boolean shouldPause() { return false; }

    private void label(DrawContext context, String value, int x, int y, int color) {
        FontManager.drawTextWithShadow(context, value, x, y, color, FontManager.Scope.GUI);
    }

    private void button(DrawContext context, int mx, int my, int x, int y, int w, String value) {
        context.fill(x, y, x + w, y + 19, mx >= x && mx < x + w && my >= y && my < y + 19
                ? 0xFF347A39 : 0xCC222222);
        label(context, value, x + 5, y + 6, 0xFFFFFFFF);
    }

    private List<KeybindManager.Binding> filtered() {
        String query = search.toLowerCase(Locale.ROOT);
        return KeybindManager.BINDINGS.stream().filter(binding ->
                query.isEmpty() || String.valueOf(binding.module).toLowerCase(Locale.ROOT).contains(query)
                        || binding.combinationName().toLowerCase(Locale.ROOT).contains(query)
                        || binding.activation.toLowerCase(Locale.ROOT).contains(query)).toList();
    }

    @Override
    public void render(DrawContext context, int mx, int my, float delta) {
        context.fill(0, 0, width, height, 0xB0000000);
        int x = left(), y = top();
        context.fill(x - 2, y - 2, x + WIDTH + 2, y + HEIGHT + 2, 0xFF3BD64A);
        context.fill(x, y, x + WIDTH, y + HEIGHT, 0xFF15191A);
        context.fill(x, y, x + WIDTH, y + 26, 0xFF263A2A);
        label(context, "Keybind Manager", x + 10, y + 9, 0xFF6BFF75);
        label(context, "Gameplay context and conditions are available.", x + 160, y + 9, 0xFFBBBBBB);
        button(context, mx, my, x + WIDTH - 62, y + 4, 54, "Rules");

        int listX = x + 10, listY = y + 38;
        context.fill(listX, listY, listX + 194, listY + 20, searchFocused ? 0xFF24452B : 0xFF101010);
        label(context, "Search: " + search + (searchFocused ? "_" : ""), listX + 5, listY + 6, 0xFFFFFFFF);
        button(context, mx, my, listX + 148, listY + 24, 44, "Add");
        List<KeybindManager.Binding> bindings = filtered();
        int maxScroll = Math.max(0, bindings.size() - 8);
        scroll = Math.min(scroll, maxScroll);
        for (int i = scroll; i < Math.min(bindings.size(), scroll + 8); i++) {
            KeybindManager.Binding binding = bindings.get(i);
            int rowY = listY + 49 + (i - scroll) * 25;
            context.fill(listX, rowY, listX + 194, rowY + 22,
                    i == selected ? 0xFF24452B : 0xCC222222);
            String line = binding.module + "  " + binding.combinationName();
            label(context, truncate(line, 28), listX + 5, rowY + 7, 0xFFFFFFFF);
        }
        label(context, "Profiles:", listX, y + 270, 0xFF6BFF75);
        context.fill(listX + 52, y + 265, listX + 155, y + 285, profileFocused ? 0xFF24452B : 0xFF101010);
        label(context, profileName + (profileFocused ? "_" : ""), listX + 56, y + 271, 0xFFFFFFFF);
        button(context, mx, my, listX + 158, y + 265, 35, "Save");
        button(context, mx, my, listX + 158, y + 287, 35, "Load");

        int editX = x + 220, editY = y + 42;
        label(context, selectedBinding() == null ? "Select a binding" : "Binding settings", editX, editY, 0xFF6BFF75);
        KeybindManager.Binding current = selectedBinding();
        if (current != null) {
            button(context, mx, my, editX, editY + 17, 130,
                    "Module: " + truncate(current.module, 12));
            button(context, mx, my, editX + 137, editY + 17, 130,
                    (captureKeyboard || captureMouse) ? "Press key or mouse..." : current.combinationName());
            button(context, mx, my, editX, editY + 42, 78, "Keyboard");
            button(context, mx, my, editX + 82, editY + 42, 78, "Mouse");
            button(context, mx, my, editX + 164, editY + 42, 103, "Clear key");

            label(context, "Modifiers (exact match):", editX, editY + 73, 0xFFFFFFFF);
            button(context, mx, my, editX, editY + 88, 68, modifierLabel(current, KeybindManager.CTRL, "CTRL"));
            button(context, mx, my, editX + 72, editY + 88, 68, modifierLabel(current, KeybindManager.SHIFT, "SHIFT"));
            button(context, mx, my, editX + 144, editY + 88, 68, modifierLabel(current, KeybindManager.ALT, "ALT"));

            button(context, mx, my, editX, editY + 119, 115, "Mode: " + current.activation);
            button(context, mx, my, editX + 122, editY + 119, 32, "-");
            button(context, mx, my, editX + 158, editY + 119, 32, "+");
            label(context, "Delay: " + current.delayTicks + " ticks", editX + 198, editY + 125, 0xFFFFFFFF);
            List<String> conflicts = KeybindManager.conflictDescriptions(current,
                    KeybindManager.BINDINGS.indexOf(current));
            if (!conflicts.isEmpty())
                label(context, "Conflict: " + truncate(String.join(", ", conflicts), 38),
                        editX, editY + 153, 0xFFFF7777);
            else label(context, "No binding conflicts.", editX, editY + 153, 0xFFAAAAAA);
            label(context, "DoubleTap window: 350 ms | Right Shift reserved for GUI", editX, editY + 174, 0xFFAAAAAA);
            button(context, mx, my, editX, editY + 195, 128, "Context: " + current.context);
            button(context, mx, my, editX + 136, editY + 195, 130, "If: " + current.condition);
            button(context, mx, my, editX, editY + 220, 58, "Value -");
            label(context, "Threshold: " + current.conditionValue, editX + 66, editY + 226, 0xFFFFFFFF);
            button(context, mx, my, editX + 194, editY + 220, 72, "Value +");
            button(context, mx, my, editX, y + HEIGHT - 31, 95, "Reset binding");
            button(context, mx, my, editX + 103, y + HEIGHT - 31, 80, "Remove");
            button(context, mx, my, editX + 191, y + HEIGHT - 31, 76, "Reset all");
        } else {
            button(context, mx, my, editX, y + HEIGHT - 31, 150, "Reset all bindings");
        }
        label(context, message, x + 220, y + HEIGHT - 19,
                message.startsWith("Error") ? 0xFFFF7777 : 0xFFAAAAAA);
    }

    private static String modifierLabel(KeybindManager.Binding binding, int bit, String label) {
        return ((binding.modifiers & bit) != 0 ? "[x] " : "[ ] ") + label;
    }

    private KeybindManager.Binding selectedBinding() {
        return selected >= 0 && selected < KeybindManager.BINDINGS.size()
                ? KeybindManager.BINDINGS.get(selected) : null;
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, Math.max(1, max - 3)) + "...";
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        int x = left(), y = top(), listX = x + 10, listY = y + 38;
        if (inside(mx, my, x + WIDTH - 62, y + 4, 54, 19)) {
            MinecraftClient.getInstance().setScreen(new KeybindRulesScreen(this));
            return true;
        }
        if (captureMouse) {
            KeybindManager.Binding current = selectedBinding();
            if (current != null) {
                current.key = -1;
                current.mouse = click.button();
                current.modifiers = KeybindManager.modifierMask(MinecraftClient.getInstance().getWindow().getHandle());
                saveAndCheckConflict();
            }
            captureMouse = false;
            return true;
        }
        if (inside(mx, my, left() + 62, top() + 265, 93, 20)) {
            profileFocused = true;
            searchFocused = false;
            return true;
        }
        profileFocused = false;
        if (inside(mx, my, left() + 168, top() + 265, 35, 19)) {
            saveProfile();
            return true;
        }
        if (inside(mx, my, left() + 168, top() + 287, 35, 19)) {
            try {
                Config.loadKeybindProfile(profileName);
                message = "Loaded keybind profile.";
            } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) {
                message = "Error: " + e.getMessage();
                Creeper.LOGGER.warn("Could not load keybind profile", e);
            }
            return true;
        }
        if (mx >= listX && mx < listX + 194 && my >= listY && my < listY + 20) {
            searchFocused = true;
            return true;
        }
        searchFocused = false;
        if (inside(mx, my, listX + 148, listY + 24, 44, 19)) {
            Module module = Module.ALL.stream().filter(m -> m != Module.SELFDESTRUCT).findFirst().orElse(Module.GUI);
            KeybindManager.Binding binding = new KeybindManager.Binding(module.name, -1);
            KeybindManager.BINDINGS.add(binding);
            selected = KeybindManager.BINDINGS.size() - 1;
            Config.save();
            return true;
        }
        List<KeybindManager.Binding> bindings = filtered();
        for (int i = scroll; i < Math.min(bindings.size(), scroll + 8); i++) {
            if (inside(mx, my, listX, listY + 49 + (i - scroll) * 25, 194, 22)) {
                selected = KeybindManager.BINDINGS.indexOf(bindings.get(i));
                profileFocused = false;
                return true;
            }
        }
        KeybindManager.Binding current = selectedBinding();
        if (current == null) {
            if (inside(mx, my, x + 220, y + HEIGHT - 31, 150, 19)) clearAll();
            return true;
        }
        int editX = x + 220, editY = y + 42;
        if (inside(mx, my, editX, editY + 17, 130, 19)) {
            List<Module> modules = Module.ALL.stream().filter(m -> m != Module.SELFDESTRUCT).toList();
            int index = modules.indexOf(KeybindManager.findModule(current.module));
            current.module = modules.get(Math.floorMod(index + 1, modules.size())).name;
        } else if (inside(mx, my, editX + 137, editY + 17, 130, 19)) {
            captureKeyboard = true;
            captureMouse = false;
        } else if (inside(mx, my, editX, editY + 42, 78, 19)) {
            captureKeyboard = true;
            captureMouse = false;
        } else if (inside(mx, my, editX + 82, editY + 42, 78, 19)) {
            captureMouse = true;
            captureKeyboard = false;
        } else if (inside(mx, my, editX + 164, editY + 42, 103, 19)) {
            current.key = current.mouse = -1;
            current.modifiers = 0;
        } else if (inside(mx, my, editX, editY + 88, 68, 19)) current.modifiers ^= KeybindManager.CTRL;
        else if (inside(mx, my, editX + 72, editY + 88, 68, 19)) current.modifiers ^= KeybindManager.SHIFT;
        else if (inside(mx, my, editX + 144, editY + 88, 68, 19)) current.modifiers ^= KeybindManager.ALT;
        else if (inside(mx, my, editX, editY + 119, 115, 19)) {
            List<String> modes = List.of("Toggle", "Hold", "DoubleTap", "Press");
            current.activation = modes.get((modes.indexOf(KeybindManager.normalizedMode(current.activation)) + 1) % modes.size());
        } else if (inside(mx, my, editX + 122, editY + 119, 32, 19))
            current.delayTicks = Math.max(0, current.delayTicks - 1);
        else if (inside(mx, my, editX + 158, editY + 119, 32, 19))
            current.delayTicks = Math.min(200, current.delayTicks + 1);
        else if (inside(mx, my, editX, editY + 195, 128, 19)) {
            List<String> contexts = List.of("Any", "Singleplayer", "Multiplayer",
                    "overworld", "the_nether", "the_end");
            current.context = contexts.get((contexts.indexOf(current.context) + 1) % contexts.size());
        } else if (inside(mx, my, editX + 136, editY + 195, 130, 19)) {
            List<String> conditions = List.of("Always", "HealthBelow", "HungerBelow",
                    "OnGround", "Moving", "UsingItem");
            current.condition = conditions.get((conditions.indexOf(current.condition) + 1) % conditions.size());
        } else if (inside(mx, my, editX, editY + 220, 58, 19))
            current.conditionValue = Math.max(1, current.conditionValue - 1);
        else if (inside(mx, my, editX + 194, editY + 220, 72, 19))
            current.conditionValue = Math.min(20, current.conditionValue + 1);
        else if (inside(mx, my, editX, y + HEIGHT - 31, 95, 19)) {
            current.key = current.mouse = -1;
            current.modifiers = 0;
            current.delayTicks = 0;
            current.activation = "Toggle";
        } else if (inside(mx, my, editX + 103, y + HEIGHT - 31, 80, 19)) {
            KeybindManager.BINDINGS.remove(current);
            selected = -1;
        } else if (inside(mx, my, editX + 191, y + HEIGHT - 31, 76, 19)) clearAll();
        else return true;
        saveAndCheckConflict();
        return true;
    }

    private void saveAndCheckConflict() {
        KeybindManager.resetTransientState();
        KeybindManager.syncLegacyKeys();
        List<String> collisions = selectedBinding() == null ? List.of()
                : KeybindManager.conflictDescriptions(selectedBinding(), selected);
        message = collisions.isEmpty() ? "" : "Conflict configured intentionally; both bindings will activate.";
        Config.save();
    }

    private void clearAll() {
        KeybindManager.BINDINGS.clear();
        KeybindManager.syncLegacyKeys();
        selected = -1;
        message = "All keybinds cleared.";
        Config.save();
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        scroll = Math.max(0, Math.min(Math.max(0, filtered().size() - 8),
                scroll - (int) Math.signum(vertical)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (captureKeyboard) {
            captureKeyboard = false;
            KeybindManager.Binding current = selectedBinding();
            if (current == null) return true;
            if (key == GLFW.GLFW_KEY_ESCAPE) return true;
            if (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) {
                current.key = current.mouse = -1;
                current.modifiers = 0;
            } else if (key != GLFW.GLFW_KEY_RIGHT_SHIFT && key != GLFW.GLFW_KEY_LEFT_SHIFT
                    && key != GLFW.GLFW_KEY_LEFT_CONTROL && key != GLFW.GLFW_KEY_RIGHT_CONTROL
                    && key != GLFW.GLFW_KEY_LEFT_ALT && key != GLFW.GLFW_KEY_RIGHT_ALT) {
                current.key = key;
                current.mouse = -1;
                current.modifiers = KeybindManager.modifierMask(
                        MinecraftClient.getInstance().getWindow().getHandle());
            }
            saveAndCheckConflict();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            captureMouse = false;
            close();
            return true;
        }
        if (searchFocused || profileFocused) {
            String value = searchFocused ? search : profileName;
            if (key == GLFW.GLFW_KEY_BACKSPACE && !value.isEmpty()) value = value.substring(0, value.length() - 1);
            else if (key == GLFW.GLFW_KEY_ENTER) {
                if (profileFocused) saveProfile();
                else searchFocused = false;
            }
            if (searchFocused) search = value;
            else profileName = value;
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        int codepoint = input.codepoint();
        if (codepoint < 32) return false;
        if (searchFocused && search.length() < 48) search += Character.toString(codepoint);
        if (profileFocused && profileName.length() < 32
                && Character.toString(codepoint).matches("[A-Za-z0-9 _-]"))
            profileName += Character.toString(codepoint);
        if (profileFocused) return true;
        return searchFocused || profileFocused;
    }

    private void saveProfile() {
        try {
            Config.saveKeybindProfile(profileName);
            message = "Saved keybind profile.";
        } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) {
            message = "Error: " + e.getMessage();
            Creeper.LOGGER.warn("Could not save keybind profile", e);
        }
    }

    @Override
    public void close() {
        Config.save();
        MinecraftClient.getInstance().setScreen(parent);
    }
}
