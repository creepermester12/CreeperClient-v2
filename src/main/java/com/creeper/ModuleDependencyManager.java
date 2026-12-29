package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ModuleDependencyManager {
    private static boolean applying;

    static {
        resetDefaults();
    }

    private ModuleDependencyManager() {}

    public static List<String> dependencies(Module module) {
        return module == null ? List.of() : Config.moduleDependencies
                .getOrDefault(module.name, Set.of()).stream().sorted().toList();
    }

    public static List<String> incompatibilities(Module module) {
        return module == null ? List.of() : Config.moduleConflicts
                .getOrDefault(module.name, Set.of()).stream().sorted().toList();
    }

    public static void load(Map<String, List<String>> dependencies,
                            Map<String, List<String>> conflicts) {
        if (dependencies == null && conflicts == null) {
            resetDefaults();
            return;
        }
        Config.moduleDependencies.clear();
        Config.moduleConflicts.clear();
        if (dependencies != null) dependencies.forEach((module, required) -> {
            if (required != null) for (String target : required) {
                try {
                    addDependency(module, target);
                } catch (IllegalArgumentException e) {
                    Creeper.LOGGER.warn("Ignoring invalid module dependency {} -> {}", module, target, e);
                }
            }
        });
        if (conflicts != null) conflicts.forEach((module, targets) -> {
            if (targets != null) for (String target : targets) {
                try {
                    addIncompatibility(module, target);
                } catch (IllegalArgumentException e) {
                    Creeper.LOGGER.warn("Ignoring invalid module incompatibility {} <-> {}", module, target, e);
                }
            }
        });
    }

    public static void resetDefaults() {
        Config.moduleDependencies.clear();
        Config.moduleConflicts.clear();
        addDefaultConflict(Module.FREECAM, Module.AUTOCRYSTAL);
        addDefaultConflict(Module.FREECAM, Module.AUTOMINE);
        addDefaultConflict(Module.FREECAM, Module.AIMASSIST);
        addDefaultConflict(Module.FREECAM, Module.ELYTRAFLY);
    }

    private static void addDefaultConflict(Module first, Module second) {
        Config.moduleConflicts.computeIfAbsent(first.name, ignored -> new LinkedHashSet<>()).add(second.name);
        Config.moduleConflicts.computeIfAbsent(second.name, ignored -> new LinkedHashSet<>()).add(first.name);
    }

    public static void addDependency(String moduleName, String requiredName) {
        Module module = requireModule(moduleName);
        Module required = requireModule(requiredName);
        if (module == required) throw new IllegalArgumentException("A module cannot depend on itself.");
        if (incompatibilities(module).contains(required.name))
            throw new IllegalArgumentException("These modules are already marked incompatible.");
        if (module.enabled && !required.enabled)
            throw new IllegalArgumentException("Disable the module before adding a new required dependency.");
        if (reaches(required.name, module.name, new HashSet<>()))
            throw new IllegalArgumentException("That dependency would create a circular dependency.");
        Config.moduleDependencies.computeIfAbsent(module.name, ignored -> new LinkedHashSet<>()).add(required.name);
    }

    public static void addIncompatibility(String firstName, String secondName) {
        Module first = requireModule(firstName);
        Module second = requireModule(secondName);
        if (first == second) throw new IllegalArgumentException("A module cannot conflict with itself.");
        if (reaches(first.name, second.name, new HashSet<>())
                || reaches(second.name, first.name, new HashSet<>()))
            throw new IllegalArgumentException("A required dependency cannot also be incompatible.");
        if (first.enabled && second.enabled)
            throw new IllegalArgumentException("Disable one module before marking the pair incompatible.");
        Config.moduleConflicts.computeIfAbsent(first.name, ignored -> new LinkedHashSet<>()).add(second.name);
        Config.moduleConflicts.computeIfAbsent(second.name, ignored -> new LinkedHashSet<>()).add(first.name);
    }

    public static void removeDependency(Module module, Module required) {
        if (module == null || required == null) return;
        Set<String> values = Config.moduleDependencies.get(module.name);
        if (values != null) {
            values.remove(required.name);
            if (values.isEmpty()) Config.moduleDependencies.remove(module.name);
        }
    }

    public static void removeIncompatibility(Module first, Module second) {
        if (first == null || second == null) return;
        removeRelation(Config.moduleConflicts, first.name, second.name);
        removeRelation(Config.moduleConflicts, second.name, first.name);
    }

    private static void removeRelation(Map<String, Set<String>> map, String source, String target) {
        Set<String> values = map.get(source);
        if (values != null) {
            values.remove(target);
            if (values.isEmpty()) map.remove(source);
        }
    }

    private static Module requireModule(String name) {
        Module module = KeybindManager.findModule(name);
        if (module == null || module == Module.SELFDESTRUCT)
            throw new IllegalArgumentException("Unknown or restricted module: " + name);
        return module;
    }

    private static boolean reaches(String start, String target, Set<String> visited) {
        if (!visited.add(start)) return false;
        for (String required : Config.moduleDependencies.getOrDefault(start, Set.of())) {
            if (required.equals(target) || reaches(required, target, visited)) return true;
        }
        return false;
    }

    public static boolean allowEnable(Module module) {
        if (applying) return true;
        List<String> blockedBy = blockingModules(module);
        if (!blockedBy.isEmpty()) {
            report(module.name + " cannot be enabled while incompatible module(s) are active: "
                    + String.join(", ", blockedBy));
            return false;
        }
        List<String> missing = dependencyClosure(module).stream()
                .filter(name -> !name.equals(module.name))
                .filter(name -> {
                    Module required = KeybindManager.findModule(name);
                    return required == null || !required.enabled;
                }).toList();
        if (!missing.isEmpty()) {
            report(module.name + " requires " + String.join(", ", missing)
                    + ". Confirm dependency activation in the Dependencies screen.");
            return false;
        }
        return true;
    }

    public static boolean allowDisable(Module module) {
        if (applying) return true;
        List<String> activeDependents = Module.ALL.stream()
                .filter(candidate -> candidate != module && candidate.enabled)
                .filter(candidate -> dependencyClosure(candidate).contains(module.name))
                .map(candidate -> candidate.name).toList();
        if (activeDependents.isEmpty()) return true;
        report(module.name + " is required by active module(s): " + String.join(", ", activeDependents));
        return false;
    }

    public static boolean enableWithDependencies(Module module) throws IOException {
        if (module == null || module == Module.SELFDESTRUCT) return false;
        List<String> closure = dependencyClosure(module);
        if (closure.isEmpty()) {
            report("Cannot enable " + module.name + " because its dependencies contain a cycle.");
            return false;
        }
        Set<String> previous = new HashSet<>();
        for (Module candidate : Module.ALL)
            if (candidate.enabled && candidate != Module.SELFDESTRUCT) previous.add(candidate.name);
        Set<String> enabling = new HashSet<>(closure);
        for (String name : closure) {
            Module candidate = KeybindManager.findModule(name);
            if (candidate == null || candidate == Module.SELFDESTRUCT) {
                report("Cannot enable " + module.name + ": dependency " + name + " is unavailable.");
                return false;
            }
            for (String conflict : incompatibilities(candidate)) {
                Module other = KeybindManager.findModule(conflict);
                if (other != null && (other.enabled && !enabling.contains(conflict)
                        || enabling.contains(conflict))) {
                    report("Cannot enable dependency set: " + candidate.name + " conflicts with " + conflict + ".");
                    return false;
                }
            }
        }
        try {
            applying = true;
            try {
                for (String name : closure) {
                    Module candidate = KeybindManager.findModule(name);
                    if (!candidate.enabled) candidate.setEnabled(true, false);
                }
            } finally {
                applying = false;
            }
            Config.saveOrThrow();
        } catch (IOException | RuntimeException e) {
            applyModuleSet(previous);
            throw e;
        }
        return true;
    }

    public static List<String> missingDependencies(Module module) {
        if (module == null) return List.of();
        return dependencyClosure(module).stream().filter(name -> !name.equals(module.name))
                .filter(name -> {
                    Module required = KeybindManager.findModule(name);
                    return required == null || !required.enabled;
                }).toList();
    }

    public static Set<String> expandModuleSet(Set<String> requested) {
        Set<String> expanded = new LinkedHashSet<>();
        for (String name : requested) {
            Module module = requireModule(name);
            List<String> closure = dependencyClosure(module);
            if (closure.isEmpty())
                throw new IllegalArgumentException("Cannot build a profile with a circular dependency.");
            expanded.addAll(closure);
        }
        for (String name : expanded) {
            for (String conflict : incompatibilities(KeybindManager.findModule(name))) {
                if (expanded.contains(conflict))
                    throw new IllegalArgumentException(name + " conflicts with " + conflict + ".");
            }
        }
        return expanded;
    }

    public static void applyModuleSet(Set<String> requested) {
        Set<String> expanded = expandModuleSet(requested);
        applying = true;
        try {
            for (Module module : Module.ALL)
                if (module != Module.SELFDESTRUCT && module.enabled && !expanded.contains(module.name))
                    module.setEnabled(false, false);
            for (String name : expanded) {
                Module module = KeybindManager.findModule(name);
                if (module != null && !module.enabled) module.setEnabled(true, false);
            }
            Module.SELFDESTRUCT.enabled = false;
        } finally {
            applying = false;
        }
    }

    public static void reconcileLoadedState() {
        applying = true;
        try {
            for (Module module : Module.ALL) {
                if (!module.enabled || module == Module.SELFDESTRUCT) continue;
                List<String> missing = dependencyClosure(module).stream()
                        .filter(name -> !name.equals(module.name))
                        .filter(name -> {
                            Module required = KeybindManager.findModule(name);
                            return required == null || !required.enabled;
                        }).toList();
                List<String> conflicts = blockingModules(module);
                if (!missing.isEmpty() || !conflicts.isEmpty()) {
                    module.setEnabled(false, false);
                    Creeper.LOGGER.warn("Disabled {} from configuration because its dependency/conflict rules are not satisfied.",
                            module.name);
                }
            }
        } finally {
            applying = false;
        }
    }

    private static List<String> blockingModules(Module module) {
        if (module == null) return List.of();
        return incompatibilities(module).stream().filter(name -> {
            Module conflict = KeybindManager.findModule(name);
            return conflict != null && conflict.enabled;
        }).toList();
    }

    private static List<String> dependencyClosure(Module module) {
        if (module == null) return List.of();
        List<String> ordered = new ArrayList<>();
        if (!collectDependencies(module.name, new HashSet<>(), new HashSet<>(), ordered)) return List.of();
        return ordered;
    }

    private static boolean collectDependencies(String name, Set<String> visiting, Set<String> visited,
                                               List<String> ordered) {
        if (visited.contains(name)) return true;
        if (!visiting.add(name)) return false;
        for (String dependency : Config.moduleDependencies.getOrDefault(name, Set.of()))
            if (!collectDependencies(dependency, visiting, visited, ordered)) return false;
        visiting.remove(name);
        visited.add(name);
        ordered.add(name);
        return true;
    }

    private static void report(String message) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.inGameHud != null)
            client.inGameHud.getChatHud().addMessage(Text.literal("[CreeperClient] " + message));
        Creeper.LOGGER.warn(message);
    }
}
