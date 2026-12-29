package com.creeper;

import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public final class KeybindManager {
    public static final int CTRL = 1, SHIFT = 2, ALT = 4;
    public static final List<Binding> BINDINGS = new ArrayList<>();
    public static final List<ModuleGroup> GROUPS = new ArrayList<>();
    public static final List<Sequence> SEQUENCES = new ArrayList<>();
    public static final List<Macro> MACROS = new ArrayList<>();
    public static int emergencyKey = -1, emergencyModifiers;
    public static String recordingMacro;
    private static final Map<Module, Boolean> pressRestore = new IdentityHashMap<>();
    private static final Set<Module> heldModules = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<Module> holdBoundModules = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final List<ScheduledAction> scheduledActions = new ArrayList<>();
    private static boolean emergencyWasDown;
    private static int actionTick;

    public static final class Binding {
        public String module;
        public int key = -1, mouse = -1, modifiers, delayTicks;
        public String activation = "Toggle";
        public String context = "Any";
        public String condition = "Always";
        public int conditionValue = 10;
        public transient boolean wasDown;
        public transient boolean holdArmed;
        public transient long lastTap;
        public transient int cooldown;

        public Binding() {}

        public Binding(String module, int key) {
            this.module = module;
            this.key = key;
        }

        public Binding copy() {
            Binding copy = new Binding(module, key);
            copy.mouse = mouse;
            copy.modifiers = modifiers;
            copy.delayTicks = delayTicks;
            copy.activation = activation;
            copy.context = context;
            copy.condition = condition;
            copy.conditionValue = conditionValue;
            return copy;
        }

        public String inputName() {
            return mouse >= 0 ? "Mouse " + (mouse + 1) : key < 0 ? "Unassigned" : keyName(key);
        }

        public String combinationName() {
            StringBuilder value = new StringBuilder();
            if ((modifiers & CTRL) != 0) value.append("CTRL + ");
            if ((modifiers & SHIFT) != 0) value.append("SHIFT + ");
            if ((modifiers & ALT) != 0) value.append("ALT + ");
            return value.append(inputName()).toString();
        }
    }

    public static final class ModuleGroup {
        public String name = "Group";
        public int key = -1, mouse = -1, modifiers, delayTicks;
        public final List<String> modules = new ArrayList<>();
        public transient boolean wasDown;
        public transient int cooldown;

        public ModuleGroup() {}
        public ModuleGroup(String name) { this.name = name; }
    }

    public static final class KeyStep {
        public int key = -1, mouse = -1, modifiers;
        public transient boolean wasDown;
        public KeyStep() {}
        public KeyStep(int key, int mouse, int modifiers) {
            this.key = key;
            this.mouse = mouse;
            this.modifiers = modifiers;
        }
    }

    public static final class Sequence {
        public String name = "Sequence", module;
        public int windowMillis = 700, delayTicks;
        public final List<KeyStep> steps = new ArrayList<>();
        public transient int progress, cooldown;
        public transient long lastStepAt;
        public Sequence() {}
    }

    public static final class MacroAction {
        public String module;
        public boolean enabled;
        public int delayTicks;
        public MacroAction() {}
        public MacroAction(String module, boolean enabled, int delayTicks) {
            this.module = module;
            this.enabled = enabled;
            this.delayTicks = delayTicks;
        }
    }

    public static final class Macro {
        public String name = "Macro";
        public int key = -1, mouse = -1, modifiers, delayTicks;
        public final List<MacroAction> actions = new ArrayList<>();
        public transient boolean wasDown;
        public transient int cooldown;
        public Macro() {}
    }

    private record ScheduledAction(int dueTick, String module, boolean enabled) {}

    private KeybindManager() {}

    public static void tick(MinecraftClient client) {
        for (var entry : pressRestore.entrySet()) entry.getKey().setEnabled(entry.getValue(), false);
        pressRestore.clear();
        heldModules.clear();
        holdBoundModules.clear();

        boolean hasWorld = client.player != null && client.world != null && client.getWindow() != null;
        boolean acceptingInput = hasWorld && client.currentScreen == null;
        if (!hasWorld) {
            resetInputEdges();
            scheduledActions.clear();
            return;
        }
        long window = client.getWindow().getHandle();
        long now = System.currentTimeMillis();
        actionTick++;

        boolean emergencyDown = acceptingInput && emergencyKey >= 0
                && keyDown(window, emergencyKey) && modifierMask(window) == emergencyModifiers;
        if (emergencyDown && !emergencyWasDown) {
            for (Module module : Module.ALL)
                if (module != Module.SELFDESTRUCT) module.setEnabled(false, false);
            resetTransientState();
            Config.save();
            emergencyWasDown = true;
            return;
        }
        emergencyWasDown = emergencyDown;

        runScheduledActions();
        processSequences(client, window, acceptingInput, now);

        for (Binding binding : BINDINGS) {
            if (binding.cooldown > 0) binding.cooldown--;
            Module module = findModule(binding.module);
            if (module == null || module == Module.SELFDESTRUCT) continue;
            boolean physicalDown = acceptingInput && isDown(window, binding)
                    && (modifiersIgnored(binding) || modifiersMatch(window, binding.modifiers));
            boolean down = physicalDown && contextMatches(client, binding.context)
                    && conditionMatches(client, binding.condition, binding.conditionValue);
            boolean pressed = down && !binding.wasDown;
            // Toggle keys remember the raw state, so a key held while closing chat does not fire.
            binding.wasDown = normalizedMode(binding.activation).equals("Hold") ? physicalDown : isDown(window, binding);

            String mode = normalizedMode(binding.activation);
            if (mode.equals("Hold")) {
                holdBoundModules.add(module);
                if (!down) {
                    binding.cooldown = 0;
                    binding.holdArmed = false;
                } else if (pressed) {
                    binding.holdArmed = true;
                    if (binding.delayTicks > 0) binding.cooldown = binding.delayTicks;
                }
                if (down && binding.holdArmed && binding.cooldown == 0) heldModules.add(module);
                continue;
            }
            if (!pressed || binding.cooldown > 0) continue;
            switch (mode) {
                case "DoubleTap" -> {
                    if (now - binding.lastTap <= 350L && binding.lastTap != 0) {
                        toggleFromInput(module);
                        binding.lastTap = 0;
                        binding.cooldown = binding.delayTicks;
                    } else binding.lastTap = now;
                }
                case "Press" -> {
                    pressRestore.putIfAbsent(module, module.enabled);
                    module.setEnabled(true, false);
                    binding.cooldown = binding.delayTicks;
                }
                default -> {
                    toggleFromInput(module);
                    binding.cooldown = binding.delayTicks;
                }
            }
        }

        for (Module module : holdBoundModules)
            if (module.enabled != heldModules.contains(module))
                module.setEnabled(heldModules.contains(module), false);
        processGroups(client, window, acceptingInput);
        processMacros(client, window, acceptingInput);
    }

    private static void processSequences(MinecraftClient client, long window, boolean acceptingInput, long now) {
        for (Sequence sequence : SEQUENCES) {
            if (sequence.cooldown > 0) sequence.cooldown--;
            if (sequence.steps.isEmpty() || sequence.cooldown > 0
                    || !contextMatches(client, "Any")) continue;
            if (sequence.progress > 0 && now - sequence.lastStepAt > sequence.windowMillis)
                sequence.progress = 0;
            boolean advanced = false;
            for (KeyStep step : sequence.steps) {
                boolean physicalDown = acceptingInput && isDown(window, step.key, step.mouse)
                        && modifierMask(window) == step.modifiers;
                boolean pressed = physicalDown && !step.wasDown;
                step.wasDown = physicalDown;
                if (!pressed) continue;
                KeyStep expected = sequence.steps.get(sequence.progress);
                if (matches(expected, step)) {
                    sequence.progress++;
                    sequence.lastStepAt = now;
                    advanced = true;
                } else if (matches(sequence.steps.getFirst(), step)) {
                    sequence.progress = 1;
                    sequence.lastStepAt = now;
                    advanced = true;
                } else sequence.progress = 0;
                if (sequence.progress >= sequence.steps.size()) {
                    Module module = findModule(sequence.module);
                    if (module != null && module != Module.SELFDESTRUCT) toggleFromInput(module);
                    sequence.progress = 0;
                    sequence.cooldown = sequence.delayTicks;
                }
                break;
            }
            if (!acceptingInput) sequence.steps.forEach(step -> step.wasDown = false);
            if (!advanced && sequence.progress == 0) sequence.lastStepAt = 0;
        }
    }

    private static boolean matches(KeyStep first, KeyStep second) {
        return first.key == second.key && first.mouse == second.mouse
                && first.modifiers == second.modifiers;
    }

    private static void processGroups(MinecraftClient client, long window, boolean acceptingInput) {
        for (ModuleGroup group : GROUPS) {
            if (group.cooldown > 0) group.cooldown--;
            boolean down = acceptingInput && isDown(window, group.key, group.mouse)
                    && modifierMask(window) == group.modifiers && contextMatches(client, "Any");
            boolean pressed = down && !group.wasDown;
            group.wasDown = down;
            if (!pressed || group.cooldown > 0) continue;
            List<Module> modules = group.modules.stream().map(KeybindManager::findModule)
                    .filter(Objects::nonNull).filter(module -> module != Module.SELFDESTRUCT).toList();
            if (modules.isEmpty()) continue;
            boolean enable = modules.stream().anyMatch(module -> !module.enabled);
            for (Module module : modules) {
                module.setEnabled(enable, false);
                recordAction(module);
            }
            group.cooldown = group.delayTicks;
            Config.save();
        }
    }

    private static void processMacros(MinecraftClient client, long window, boolean acceptingInput) {
        for (Macro macro : MACROS) {
            if (macro.cooldown > 0) macro.cooldown--;
            boolean down = acceptingInput && isDown(window, macro.key, macro.mouse)
                    && modifierMask(window) == macro.modifiers && contextMatches(client, "Any");
            boolean pressed = down && !macro.wasDown;
            macro.wasDown = down;
            if (!pressed || macro.cooldown > 0 || macro.actions.isEmpty()) continue;
            int due = actionTick;
            for (MacroAction action : macro.actions) {
                due += Math.max(0, action.delayTicks);
                if (findModule(action.module) != null && !action.module.equals(Module.SELFDESTRUCT.name))
                    scheduledActions.add(new ScheduledAction(due, action.module, action.enabled));
            }
            macro.cooldown = macro.delayTicks;
        }
    }

    private static void runScheduledActions() {
        boolean changed = false;
        for (Iterator<ScheduledAction> iterator = scheduledActions.iterator(); iterator.hasNext();) {
            ScheduledAction action = iterator.next();
            if (action.dueTick() > actionTick) continue;
            Module module = findModule(action.module());
            if (module != null && module != Module.SELFDESTRUCT && module.enabled != action.enabled()) {
                module.setEnabled(action.enabled(), false);
                changed = true;
            }
            iterator.remove();
        }
        if (changed) Config.save();
    }

    private static void toggleFromInput(Module module) {
        module.setEnabled(!module.enabled, false);
        recordAction(module);
        Config.save();
    }

    private static void recordAction(Module module) {
        if (recordingMacro != null) {
            Macro macro = MACROS.stream().filter(entry -> entry.name.equals(recordingMacro)).findFirst().orElse(null);
            if (macro != null && macro.actions.size() < 64)
                macro.actions.add(new MacroAction(module.name, module.enabled,
                        macro.actions.isEmpty() ? 0 : 5));
        }
    }

    private static boolean contextMatches(MinecraftClient client, String context) {
        if (context == null || context.equals("Any") || context.equals("InGame")) return true;
        if (context.equals("Singleplayer")) return client.isInSingleplayer();
        if (context.equals("Multiplayer")) return !client.isInSingleplayer();
        if (client.world == null) return false;
        return client.world.getRegistryKey().getValue().getPath().equalsIgnoreCase(context);
    }

    private static boolean conditionMatches(MinecraftClient client, String condition, int value) {
        if (condition == null || condition.equals("Always")) return true;
        if (client.player == null) return false;
        return switch (condition) {
            case "HealthBelow" -> client.player.getHealth() <= value;
            case "HungerBelow" -> client.player.getHungerManager().getFoodLevel() <= value;
            case "OnGround" -> client.player.isOnGround();
            case "Moving" -> client.player.getVelocity().horizontalLengthSquared() > 0.0025;
            case "UsingItem" -> client.player.isUsingItem();
            default -> true;
        };
    }

    private static void resetInputEdges() {
        BINDINGS.forEach(binding -> binding.wasDown = false);
        GROUPS.forEach(group -> group.wasDown = false);
        MACROS.forEach(macro -> macro.wasDown = false);
        SEQUENCES.forEach(sequence -> sequence.steps.forEach(step -> step.wasDown = false));
        emergencyWasDown = false;
    }

    public static void resetTransientState() {
        for (Module module : Module.ALL) {
            boolean hasHoldBinding = BINDINGS.stream().anyMatch(binding ->
                    Objects.equals(binding.module, module.name) && normalizedMode(binding.activation).equals("Hold"));
            if (hasHoldBinding) module.setEnabled(false, false);
        }
        BINDINGS.forEach(binding -> {
            binding.wasDown = false;
            binding.holdArmed = false;
            binding.lastTap = 0;
            binding.cooldown = 0;
        });
        GROUPS.forEach(group -> { group.wasDown = false; group.cooldown = 0; });
        SEQUENCES.forEach(sequence -> {
            sequence.progress = 0; sequence.cooldown = 0; sequence.lastStepAt = 0;
            sequence.steps.forEach(step -> step.wasDown = false);
        });
        MACROS.forEach(macro -> { macro.wasDown = false; macro.cooldown = 0; });
        scheduledActions.clear();
        emergencyWasDown = false;
        pressRestore.clear();
        heldModules.clear();
        holdBoundModules.clear();
    }

    public static List<String> conflictDescriptions(Binding candidate, int ignoredIndex) {
        List<String> conflicts = conflicts(candidate, ignoredIndex).stream()
                .map(binding -> binding.module).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        for (ModuleGroup group : GROUPS)
            if (sameInput(candidate.key, candidate.mouse, candidate.modifiers,
                    group.key, group.mouse, group.modifiers)) conflicts.add("Group " + group.name);
        for (Macro macro : MACROS)
            if (sameInput(candidate.key, candidate.mouse, candidate.modifiers,
                    macro.key, macro.mouse, macro.modifiers)) conflicts.add("Macro " + macro.name);
        if (sameInput(candidate.key, candidate.mouse, candidate.modifiers,
                emergencyKey, -1, emergencyModifiers)) conflicts.add("Emergency disable");
        for (Sequence sequence : SEQUENCES) if (!sequence.steps.isEmpty()) {
            KeyStep first = sequence.steps.getFirst();
            if (sameInput(candidate.key, candidate.mouse, candidate.modifiers,
                    first.key, first.mouse, first.modifiers)) conflicts.add("Sequence " + sequence.name);
        }
        AutoClickerSettings clicker = Config.autoClicker;
        if (sameInput(candidate.key, candidate.mouse, candidate.modifiers,
                clicker.holdKey, clicker.holdMouse, 0)) conflicts.add("AutoClicker hold");
        return conflicts;
    }

    public static List<String> activeInputs(MinecraftClient client) {
        if (client == null || client.player == null || client.currentScreen != null
                || client.getWindow() == null) return List.of();
        long window = client.getWindow().getHandle();
        int modifiers = modifierMask(window);
        Set<String> active = new LinkedHashSet<>();
        for (Binding binding : BINDINGS)
            if (isDown(window, binding) && binding.modifiers == modifiers)
                active.add(binding.combinationName());
        for (ModuleGroup group : GROUPS)
            if (isDown(window, group.key, group.mouse) && group.modifiers == modifiers)
                active.add(group.name + " [" + inputName(group.key, group.mouse, group.modifiers) + "]");
        for (Macro macro : MACROS)
            if (isDown(window, macro.key, macro.mouse) && macro.modifiers == modifiers)
                active.add(macro.name + " [" + inputName(macro.key, macro.mouse, macro.modifiers) + "]");
        if (active.isEmpty()) return List.of();
        return active.stream().limit(8).toList();
    }

    private static String inputName(int key, int mouse, int modifiers) {
        String input = mouse >= 0 ? "Mouse " + (mouse + 1) : key < 0 ? "Unassigned" : keyName(key);
        StringBuilder result = new StringBuilder();
        if ((modifiers & CTRL) != 0) result.append("CTRL + ");
        if ((modifiers & SHIFT) != 0) result.append("SHIFT + ");
        if ((modifiers & ALT) != 0) result.append("ALT + ");
        return result.append(input).toString();
    }

    private static boolean sameInput(int keyA, int mouseA, int modifiersA,
                                     int keyB, int mouseB, int modifiersB) {
        if (keyA < 0 && mouseA < 0 || keyB < 0 && mouseB < 0 || modifiersA != modifiersB) return false;
        return (keyA >= 0 && keyB == keyA && mouseB < 0)
                || (mouseA >= 0 && mouseB == mouseA);
    }

    public static Module findModule(String name) {
        if (name == null) return null;
        return Module.ALL.stream().filter(module -> module.name.equals(name)).findFirst().orElse(null);
    }

    public static List<Binding> conflicts(Binding candidate, int ignoredIndex) {
        List<Binding> conflicts = new ArrayList<>();
        for (int i = 0; i < BINDINGS.size(); i++) {
            Binding current = BINDINGS.get(i);
            if (i == ignoredIndex || current.modifiers != candidate.modifiers) continue;
            boolean sameKey = candidate.key >= 0 && candidate.mouse < 0
                    && current.key == candidate.key && current.mouse < 0;
            boolean sameMouse = candidate.mouse >= 0 && current.mouse == candidate.mouse;
            if (sameKey || sameMouse) conflicts.add(current);
        }
        return conflicts;
    }

    public static int modifierMask(long window) {
        int mask = 0;
        if (keyDown(window, GLFW.GLFW_KEY_LEFT_CONTROL) || keyDown(window, GLFW.GLFW_KEY_RIGHT_CONTROL)) mask |= CTRL;
        if (keyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT) || keyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT)) mask |= SHIFT;
        if (keyDown(window, GLFW.GLFW_KEY_LEFT_ALT) || keyDown(window, GLFW.GLFW_KEY_RIGHT_ALT)) mask |= ALT;
        return mask;
    }

    public static String normalizedMode(String mode) {
        return List.of("Toggle", "Hold", "DoubleTap", "Press").contains(mode) ? mode : "Toggle";
    }

    public static void syncLegacyKeys() {
        for (Module module : Module.ALL) module.key = -1;
        for (Binding binding : BINDINGS) {
            Module module = findModule(binding.module);
            if (module != null && module.key == -1 && binding.key >= 0 && binding.mouse < 0
                    && binding.modifiers == 0 && normalizedMode(binding.activation).equals("Toggle"))
                module.key = binding.key;
        }
    }

    /** Sprint and sneak must not release a plain Hold key; a modifier used as the key itself must work. */
    private static boolean modifiersIgnored(Binding binding) {
        return binding.modifiers == 0 && (normalizedMode(binding.activation).equals("Hold")
                || binding.key >= GLFW.GLFW_KEY_LEFT_SHIFT && binding.key <= GLFW.GLFW_KEY_RIGHT_SUPER);
    }

    private static boolean modifiersMatch(long window, int expected) {
        return modifierMask(window) == expected;
    }

    private static boolean isDown(long window, Binding binding) {
        return isDown(window, binding.key, binding.mouse);
    }

    private static boolean isDown(long window, int key, int mouse) {
        if (mouse >= 0)
            return mouse <= GLFW.GLFW_MOUSE_BUTTON_LAST
                    && GLFW.glfwGetMouseButton(window, mouse) == GLFW.GLFW_PRESS;
        if (key < 0 || key > GLFW.GLFW_KEY_LAST || key == GLFW.GLFW_KEY_RIGHT_SHIFT) return false;
        return keyDown(window, key);
    }

    private static boolean keyDown(long window, int key) {
        return GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
    }

    private static String keyName(int key) {
        String name = GLFW.glfwGetKeyName(key, 0);
        if (name != null) return name.toUpperCase(Locale.ROOT);
        return switch (key) {
            case GLFW.GLFW_KEY_SPACE -> "SPACE";
            case GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL -> "CTRL";
            case GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT -> "SHIFT";
            case GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT -> "ALT";
            default -> "KEY " + key;
        };
    }
}
