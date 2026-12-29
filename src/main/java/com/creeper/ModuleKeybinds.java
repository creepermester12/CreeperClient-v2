package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** One place to read and change a module's keybind, on top of KeybindManager. */
final class ModuleKeybinds {
    private ModuleKeybinds() {}

    static KeybindManager.Binding primary(Module module) {
        return KeybindManager.BINDINGS.stream().filter(b -> module.name.equals(b.module)).findFirst().orElse(null);
    }

    static String label(Module module) {
        KeybindManager.Binding b = primary(module);
        return b == null || (b.key < 0 && b.mouse < 0) ? "" : b.combinationName();
    }

    static int count(Module module) {
        return (int) KeybindManager.BINDINGS.stream().filter(b -> module.name.equals(b.module)).count();
    }

    /** Other CreeperClient features already using this input. */
    static List<String> conflicts(Module self, int key, int mouse) {
        KeybindManager.Binding candidate = new KeybindManager.Binding(self.name, key);
        candidate.mouse = mouse;
        List<String> found = new ArrayList<>(KeybindManager.conflictDescriptions(candidate, -1));
        found.removeIf(self.name::equals);
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) found.add("the ClickGUI");
        if (key == GLFW.GLFW_KEY_C && self != Module.ZOOM) found.add("Zoom");
        return found;
    }

    /** Name of the Minecraft control on this input, or null. */
    static String vanillaControl(int key, int mouse) {
        InputUtil.Key input = mouse >= 0 ? InputUtil.Type.MOUSE.createFromCode(mouse)
                : InputUtil.Type.KEYSYM.createFromCode(key);
        for (KeyBinding control : MinecraftClient.getInstance().options.allKeys)
            if (control.getBoundKeyTranslationKey().equals(input.getTranslationKey()))
                return Text.translatable(control.getId()).getString();
        return null;
    }

    static void set(Module module, int key, int mouse) {
        KeybindManager.Binding binding = primary(module);
        if (binding == null) {
            binding = new KeybindManager.Binding(module.name, key);
            KeybindManager.BINDINGS.add(binding);
        }
        binding.key = mouse >= 0 ? -1 : key;
        binding.mouse = mouse;
        binding.modifiers = 0;
        changed();
    }

    static void clear(Module module) {
        KeybindManager.Binding binding = primary(module);
        if (binding != null) KeybindManager.BINDINGS.remove(binding);
        changed();
    }

    static void toggleMode(Module module) {
        KeybindManager.Binding binding = primary(module);
        if (binding == null) return;
        binding.activation = KeybindManager.normalizedMode(binding.activation).equals("Hold") ? "Toggle" : "Hold";
        changed();
    }

    private static void changed() {
        KeybindManager.syncLegacyKeys();
        KeybindManager.resetTransientState();
        Config.save();
    }
}
