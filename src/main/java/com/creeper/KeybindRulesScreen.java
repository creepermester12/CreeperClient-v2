package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.List;
import java.util.Locale;

public final class KeybindRulesScreen extends Screen {
    private enum Page { GROUPS, SEQUENCES, MACROS }
    private final Screen parent;
    private Page page = Page.GROUPS;
    private int selected = -1, moduleCursor;
    private boolean captureInput, captureSequence, captureEmergency, nameFocused;
    private String name = "", message = "";

    public KeybindRulesScreen(Screen parent) {
        super(Text.literal("CreeperClient Keybind Rules"));
        this.parent = parent;
    }

    @Override public boolean shouldPause() { return false; }

    private int left() { return (width - 540) / 2; }
    private int top() { return (height - 330) / 2; }

    private void label(DrawContext context, String value, int x, int y, int color) {
        FontManager.drawTextWithShadow(context, value, x, y, color, FontManager.Scope.GUI);
    }

    private void button(DrawContext context, int mx, int my, int x, int y, int w, String value) {
        context.fill(x, y, x + w, y + 20, mx >= x && mx < x + w && my >= y && my < y + 20
                ? 0xFF347A39 : 0xCC222222);
        label(context, value, x + 5, y + 6, 0xFFFFFFFF);
    }

    private int count() {
        return switch (page) {
            case GROUPS -> KeybindManager.GROUPS.size();
            case SEQUENCES -> KeybindManager.SEQUENCES.size();
            case MACROS -> KeybindManager.MACROS.size();
        };
    }

    private String entryName(int index) {
        return switch (page) {
            case GROUPS -> KeybindManager.GROUPS.get(index).name;
            case SEQUENCES -> KeybindManager.SEQUENCES.get(index).name;
            case MACROS -> KeybindManager.MACROS.get(index).name;
        };
    }

    @Override
    public void render(DrawContext context, int mx, int my, float delta) {
        context.fill(0, 0, width, height, 0xB0000000);
        int x = left(), y = top();
        context.fill(x - 2, y - 2, x + 544, y + 334, 0xFF3BD64A);
        context.fill(x, y, x + 540, y + 330, 0xFF15191A);
        context.fill(x, y, x + 540, y + 26, 0xFF263A2A);
        label(context, "Keybind Rules", x + 10, y + 9, 0xFF6BFF75);
        button(context, mx, my, x + 191, y + 4, 72, "Groups");
        button(context, mx, my, x + 267, y + 4, 86, "Sequences");
        button(context, mx, my, x + 357, y + 4, 72, "Macros");
        button(context, mx, my, x + 434, y + 4, 98, "Emergency key");

        int listX = x + 10, listY = y + 38;
        for (int i = 0; i < Math.min(9, count()); i++) {
            int rowY = listY + i * 24;
            context.fill(listX, rowY, listX + 182, rowY + 21,
                    selected == i ? 0xFF24452B : 0xCC222222);
            label(context, truncate(entryName(i), 24), listX + 5, rowY + 7, 0xFFFFFFFF);
        }
        button(context, mx, my, listX, y + 268, 82, "Add");
        button(context, mx, my, listX + 88, y + 268, 94, "Remove");
        label(context, "Actions replay only module toggles; no raw game input is synthesized.",
                x + 10, y + 302, 0xFFAAAAAA);

        int rightX = x + 208, rightY = y + 42;
        label(context, selected < 0 || selected >= count() ? "Select or add an entry" : "Selected settings",
                rightX, rightY, 0xFF6BFF75);
        if (selected >= 0 && selected < count()) renderSelected(context, mx, my, rightX, rightY + 16);
        String emergencyName = KeybindManager.emergencyKey < 0 ? "Unassigned"
                : KeybindManager.emergencyKey == GLFW.GLFW_KEY_RIGHT_SHIFT ? "Reserved" : "#" + KeybindManager.emergencyKey;
        label(context, "Emergency: " + modifiers(KeybindManager.emergencyModifiers) + emergencyName
                        + (captureEmergency ? " | press key" : ""),
                rightX, y + 300, 0xFFFFFFFF);
        label(context, message, rightX, y + 280,
                message.startsWith("Conflict") ? 0xFFFF7777 : 0xFFAAAAAA);
    }

    private void renderSelected(DrawContext context, int mx, int my, int x, int y) {
        switch (page) {
            case GROUPS -> {
                KeybindManager.ModuleGroup group = KeybindManager.GROUPS.get(selected);
                button(context, mx, my, x, y, 170, "Name: " + group.name + (nameFocused ? "_" : ""));
                button(context, mx, my, x + 176, y, 150,
                        captureInput ? "Press key or mouse..." : "Key: " + inputName(group.key, group.mouse, group.modifiers));
                Module target = moduleAtCursor();
                button(context, mx, my, x, y + 27, 154, "Module: " + target.name);
                button(context, mx, my, x + 160, y + 27, 166,
                        group.modules.contains(target.name) ? "Remove from group" : "Add to group");
                button(context, mx, my, x, y + 54, 84, "Delay -");
                label(context, group.delayTicks + " ticks", x + 90, y + 60, 0xFFFFFFFF);
                button(context, mx, my, x + 160, y + 54, 84, "Delay +");
                label(context, "Members: " + String.join(", ", group.modules), x, y + 87, 0xFFCCCCCC);
                showConflict(context, x, y + 110, group.key, group.mouse, group.modifiers, "Group " + group.name);
            }
            case SEQUENCES -> {
                KeybindManager.Sequence sequence = KeybindManager.SEQUENCES.get(selected);
                Module target = KeybindManager.findModule(sequence.module);
                button(context, mx, my, x, y, 170, "Name: " + sequence.name + (nameFocused ? "_" : ""));
                button(context, mx, my, x + 176, y, 150,
                        captureSequence ? "Type 2-8 keys..." : "Capture sequence");
                button(context, mx, my, x, y + 27, 170,
                        "Target: " + (target == null ? "None" : target.name));
                button(context, mx, my, x + 176, y + 27, 150, "Clear steps");
                label(context, "Steps (" + sequence.steps.size() + "): "
                                + sequence.steps.stream().map(step -> inputName(step.key, step.mouse, step.modifiers))
                                .reduce((a, b) -> a + " > " + b).orElse("none"),
                        x, y + 60, 0xFFFFFFFF);
                button(context, mx, my, x, y + 82, 84, "Window -");
                label(context, sequence.windowMillis + " ms", x + 90, y + 88, 0xFFFFFFFF);
                button(context, mx, my, x + 160, y + 82, 84, "Window +");
                button(context, mx, my, x, y + 109, 84, "Cooldown -");
                label(context, sequence.delayTicks + " ticks", x + 90, y + 115, 0xFFFFFFFF);
                button(context, mx, my, x + 160, y + 109, 84, "Cooldown +");
                showConflict(context, x, y + 140, sequence.steps.isEmpty() ? -1 : sequence.steps.getFirst().key,
                        sequence.steps.isEmpty() ? -1 : sequence.steps.getFirst().mouse,
                        sequence.steps.isEmpty() ? 0 : sequence.steps.getFirst().modifiers,
                        "Sequence " + sequence.name);
            }
            case MACROS -> {
                KeybindManager.Macro macro = KeybindManager.MACROS.get(selected);
                button(context, mx, my, x, y, 170, "Name: " + macro.name + (nameFocused ? "_" : ""));
                button(context, mx, my, x + 176, y, 150,
                        captureInput ? "Press key or mouse..." : "Key: " + inputName(macro.key, macro.mouse, macro.modifiers));
                button(context, mx, my, x, y + 27, 154,
                        KeybindManager.recordingMacro != null
                                && KeybindManager.recordingMacro.equals(macro.name) ? "Stop recording" : "Record actions");
                button(context, mx, my, x + 160, y + 27, 166, "Clear actions");
                label(context, "Recorded actions: " + macro.actions.size() + "/64", x, y + 60, 0xFFFFFFFF);
                label(context, "Action replay is limited to module enable/disable states.", x, y + 85, 0xFFAAAAAA);
                for (int i = 0; i < Math.min(5, macro.actions.size()); i++) {
                    var action = macro.actions.get(i);
                    label(context, (action.enabled ? "Enable " : "Disable ") + action.module
                                    + " after " + action.delayTicks + " ticks",
                            x, y + 105 + i * 17, 0xFFCCCCCC);
                }
                showConflict(context, x, y + 195, macro.key, macro.mouse, macro.modifiers, "Macro " + macro.name);
            }
        }
    }

    private void showConflict(DrawContext context, int x, int y, int key, int mouse,
                             int modifiers, String ownLabel) {
        if (key < 0 && mouse < 0) return;
        KeybindManager.Binding candidate = new KeybindManager.Binding("Rules", key);
        candidate.mouse = mouse;
        candidate.modifiers = modifiers;
        List<String> conflicts = KeybindManager.conflictDescriptions(candidate, -1).stream()
                .filter(value -> !value.equals(ownLabel)).toList();
        if (!conflicts.isEmpty()) label(context, "Conflict: " + truncate(String.join(", ", conflicts), 38),
                x, y, 0xFFFF7777);
    }

    private Module moduleAtCursor() {
        List<Module> modules = Module.ALL.stream().filter(module -> module != Module.SELFDESTRUCT).toList();
        return modules.get(Math.floorMod(moduleCursor, modules.size()));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int mx = (int) click.x(), my = (int) click.y(), x = left(), y = top();
        if (captureEmergency) return true;
        if (captureInput) {
            int modifiers = KeybindManager.modifierMask(MinecraftClient.getInstance().getWindow().getHandle());
            if (page == Page.GROUPS && selected >= 0 && selected < KeybindManager.GROUPS.size()) {
                var group = KeybindManager.GROUPS.get(selected);
                group.key = -1; group.mouse = click.button(); group.modifiers = modifiers;
            } else if (page == Page.MACROS && selected >= 0 && selected < KeybindManager.MACROS.size()) {
                var macro = KeybindManager.MACROS.get(selected);
                macro.key = -1; macro.mouse = click.button(); macro.modifiers = modifiers;
            }
            captureInput = false;
            saveAndCheck();
            return true;
        }
        if (captureSequence) {
            if (selected >= 0 && selected < KeybindManager.SEQUENCES.size()) {
                var sequence = KeybindManager.SEQUENCES.get(selected);
                if (sequence.steps.size() < 8) sequence.steps.add(new KeybindManager.KeyStep(-1, click.button(),
                        KeybindManager.modifierMask(MinecraftClient.getInstance().getWindow().getHandle())));
                saveAndCheck();
            }
            return true;
        }
        if (inside(mx, my, x + 191, y + 4, 72, 20)) page = Page.GROUPS;
        else if (inside(mx, my, x + 267, y + 4, 86, 20)) page = Page.SEQUENCES;
        else if (inside(mx, my, x + 357, y + 4, 72, 20)) page = Page.MACROS;
        else if (inside(mx, my, x + 434, y + 4, 98, 20)) {
            captureEmergency = true;
            return true;
        } else if (inside(mx, my, x + 10, y + 268, 82, 20)) addEntry();
        else if (inside(mx, my, x + 98, y + 268, 94, 20)) removeEntry();
        else {
            for (int i = 0; i < Math.min(9, count()); i++)
                if (inside(mx, my, x + 10, y + 38 + i * 24, 182, 21)) {
                    selected = i;
                    nameFocused = false;
                    return true;
                }
            if (selected < 0 || selected >= count()) return true;
            clickSelected(mx, my, x + 208, y + 58);
        }
        Config.save();
        return true;
    }

    private void clickSelected(int mx, int my, int x, int y) {
        if (page == Page.GROUPS) {
            var group = KeybindManager.GROUPS.get(selected);
            if (inside(mx, my, x, y, 170, 20)) { name = group.name; nameFocused = true; }
            else if (inside(mx, my, x + 176, y, 150, 20)) captureInput = true;
            else if (inside(mx, my, x, y + 27, 154, 20))
                moduleCursor = (moduleCursor + 1) % Module.ALL.size();
            else if (inside(mx, my, x + 160, y + 27, 166, 20)) {
                String module = moduleAtCursor().name;
                if (!group.modules.remove(module)) group.modules.add(module);
            } else if (inside(mx, my, x, y + 54, 84, 20)) group.delayTicks = Math.max(0, group.delayTicks - 1);
            else if (inside(mx, my, x + 160, y + 54, 84, 20)) group.delayTicks = Math.min(200, group.delayTicks + 1);
        } else if (page == Page.SEQUENCES) {
            var sequence = KeybindManager.SEQUENCES.get(selected);
            if (inside(mx, my, x, y, 170, 20)) { name = sequence.name; nameFocused = true; }
            else if (inside(mx, my, x + 176, y, 150, 20)) captureSequence = true;
            else if (inside(mx, my, x, y + 27, 170, 20)) {
                List<Module> modules = Module.ALL.stream().filter(module -> module != Module.SELFDESTRUCT).toList();
                int index = modules.indexOf(KeybindManager.findModule(sequence.module));
                sequence.module = modules.get(Math.floorMod(index + 1, modules.size())).name;
            } else if (inside(mx, my, x + 176, y + 27, 150, 20)) sequence.steps.clear();
            else if (inside(mx, my, x, y + 82, 84, 20)) sequence.windowMillis = Math.max(100, sequence.windowMillis - 100);
            else if (inside(mx, my, x + 160, y + 82, 84, 20)) sequence.windowMillis = Math.min(5000, sequence.windowMillis + 100);
            else if (inside(mx, my, x, y + 109, 84, 20)) sequence.delayTicks = Math.max(0, sequence.delayTicks - 1);
            else if (inside(mx, my, x + 160, y + 109, 84, 20)) sequence.delayTicks = Math.min(200, sequence.delayTicks + 1);
        } else {
            var macro = KeybindManager.MACROS.get(selected);
            if (inside(mx, my, x, y, 170, 20)) { name = macro.name; nameFocused = true; }
            else if (inside(mx, my, x + 176, y, 150, 20)) captureInput = true;
            else if (inside(mx, my, x, y + 27, 154, 20)) {
                if (macro.name.equals(KeybindManager.recordingMacro)) KeybindManager.recordingMacro = null;
                else {
                    macro.actions.clear();
                    KeybindManager.recordingMacro = macro.name;
                    Config.save();
                    MinecraftClient.getInstance().setScreen(null);
                    return;
                }
            } else if (inside(mx, my, x + 160, y + 27, 166, 20)) macro.actions.clear();
        }
        saveAndCheck();
    }

    private void addEntry() {
        selected = count();
        nameFocused = false;
        switch (page) {
            case GROUPS -> {
                var group = new KeybindManager.ModuleGroup("Group " + (selected + 1));
                group.modules.add(moduleAtCursor().name);
                KeybindManager.GROUPS.add(group);
            }
            case SEQUENCES -> {
                var sequence = new KeybindManager.Sequence();
                sequence.name = "Sequence " + (selected + 1);
                sequence.module = moduleAtCursor().name;
                KeybindManager.SEQUENCES.add(sequence);
            }
            case MACROS -> {
                var macro = new KeybindManager.Macro();
                macro.name = "Macro " + (selected + 1);
                KeybindManager.MACROS.add(macro);
            }
        }
    }

    private void removeEntry() {
        if (selected < 0 || selected >= count()) return;
        switch (page) {
            case GROUPS -> KeybindManager.GROUPS.remove(selected);
            case SEQUENCES -> KeybindManager.SEQUENCES.remove(selected);
            case MACROS -> {
                var macro = KeybindManager.MACROS.remove(selected);
                if (macro.name.equals(KeybindManager.recordingMacro)) KeybindManager.recordingMacro = null;
            }
        }
        selected = -1;
    }

    private void saveAndCheck() {
        if (page == Page.GROUPS && selected >= 0 && selected < KeybindManager.GROUPS.size()) {
            var group = KeybindManager.GROUPS.get(selected);
            message = conflictMessage(group.key, group.mouse, group.modifiers, "Group " + group.name);
        } else if (page == Page.MACROS && selected >= 0 && selected < KeybindManager.MACROS.size()) {
            var macro = KeybindManager.MACROS.get(selected);
            message = conflictMessage(macro.key, macro.mouse, macro.modifiers, "Macro " + macro.name);
        } else message = "";
        Config.save();
    }

    private String conflictMessage(int key, int mouse, int modifiers, String own) {
        if (key < 0 && mouse < 0) return "";
        KeybindManager.Binding candidate = new KeybindManager.Binding("Rules", key);
        candidate.mouse = mouse; candidate.modifiers = modifiers;
        List<String> conflicts = KeybindManager.conflictDescriptions(candidate, -1).stream()
                .filter(value -> !value.equals(own)).toList();
        return conflicts.isEmpty() ? "" : "Conflict: " + String.join(", ", conflicts);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (captureSequence && (input.key() == GLFW.GLFW_KEY_ESCAPE || input.key() == GLFW.GLFW_KEY_ENTER)) {
            captureSequence = false;
            Config.save();
            return true;
        }
        if (captureEmergency || captureInput || captureSequence) {
            int key = input.key();
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                captureEmergency = captureInput = captureSequence = false;
                return true;
            }
            if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
                message = "Right Shift is reserved.";
                return true;
            }
            if (key == GLFW.GLFW_KEY_LEFT_SHIFT || key == GLFW.GLFW_KEY_LEFT_CONTROL
                    || key == GLFW.GLFW_KEY_RIGHT_CONTROL || key == GLFW.GLFW_KEY_LEFT_ALT
                    || key == GLFW.GLFW_KEY_RIGHT_ALT) return true;
            int modifiers = KeybindManager.modifierMask(MinecraftClient.getInstance().getWindow().getHandle());
            if (captureEmergency) {
                KeybindManager.emergencyKey = key == GLFW.GLFW_KEY_DELETE ? -1 : key;
                KeybindManager.emergencyModifiers = modifiers;
                captureEmergency = false;
                message = conflictMessage(KeybindManager.emergencyKey, -1,
                        KeybindManager.emergencyModifiers, "Emergency disable");
                Config.save();
                return true;
            } else if (page == Page.GROUPS && selected >= 0 && selected < KeybindManager.GROUPS.size()) {
                var group = KeybindManager.GROUPS.get(selected);
                group.key = key; group.mouse = -1; group.modifiers = modifiers;
                captureInput = false;
            } else if (page == Page.MACROS && selected >= 0 && selected < KeybindManager.MACROS.size()) {
                var macro = KeybindManager.MACROS.get(selected);
                macro.key = key; macro.mouse = -1; macro.modifiers = modifiers;
                captureInput = false;
            } else if (captureSequence && selected >= 0 && selected < KeybindManager.SEQUENCES.size()) {
                var sequence = KeybindManager.SEQUENCES.get(selected);
                if (sequence.steps.size() < 8)
                    sequence.steps.add(new KeybindManager.KeyStep(key, -1, modifiers));
            }
            saveAndCheck();
            return true;
        }
        if (nameFocused) {
            if (input.key() == GLFW.GLFW_KEY_BACKSPACE && !name.isEmpty())
                name = name.substring(0, name.length() - 1);
            else if (input.key() == GLFW.GLFW_KEY_ENTER) commitName();
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (!nameFocused || name.length() >= 32) return nameFocused;
        String value = Character.toString(input.codepoint());
        if (value.matches("[A-Za-z0-9 _-]")) name += value;
        return true;
    }

    private void commitName() {
        if (selected < 0 || selected >= count() || !name.matches("[A-Za-z0-9 _-]{1,32}")) {
            nameFocused = false;
            return;
        }
        for (int index = 0; index < count(); index++) {
            if (index != selected && entryName(index).equals(name)) {
                message = "Name already in use.";
                nameFocused = false;
                return;
            }
        }
        switch (page) {
            case GROUPS -> KeybindManager.GROUPS.get(selected).name = name;
            case SEQUENCES -> KeybindManager.SEQUENCES.get(selected).name = name;
            case MACROS -> KeybindManager.MACROS.get(selected).name = name;
        }
        nameFocused = false;
        saveAndCheck();
    }

    private static String inputName(int key, int mouse, int modifiers) {
        String input = mouse >= 0 ? "Mouse " + (mouse + 1) : key < 0 ? "Unassigned" : "#" + key;
        return modifiers(modifiers) + input;
    }

    private static String modifiers(int modifiers) {
        StringBuilder name = new StringBuilder();
        if ((modifiers & KeybindManager.CTRL) != 0) name.append("CTRL + ");
        if ((modifiers & KeybindManager.SHIFT) != 0) name.append("SHIFT + ");
        if ((modifiers & KeybindManager.ALT) != 0) name.append("ALT + ");
        return name.toString();
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, Math.max(1, max - 3)) + "...";
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void close() {
        commitName();
        KeybindManager.recordingMacro = null;
        Config.save();
        MinecraftClient.getInstance().setScreen(parent);
    }
}
