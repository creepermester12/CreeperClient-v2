package com.creeper;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.text.Text;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

public final class ClientCommands {
    private static final SuggestionProvider<FabricClientCommandSource> MODULE_SUGGESTIONS =
            (context, builder) -> {
                String query = builder.getRemaining().toLowerCase(Locale.ROOT);
                Module.ALL.stream().filter(module -> module != Module.SELFDESTRUCT)
                        .map(module -> module.name).filter(name -> name.toLowerCase(Locale.ROOT).startsWith(query))
                        .forEach(builder::suggest);
                return builder.buildFuture();
            };
    private static final SuggestionProvider<FabricClientCommandSource> PROFILE_SUGGESTIONS =
            (context, builder) -> {
                try {
                    Config.profiles().stream().filter(name -> name.startsWith(builder.getRemaining()))
                            .forEach(builder::suggest);
                } catch (IOException e) {
                    Creeper.LOGGER.warn("Could not suggest configuration profiles", e);
                }
                return builder.buildFuture();
            };
    private static final SuggestionProvider<FabricClientCommandSource> QUICK_PROFILE_SUGGESTIONS =
            (context, builder) -> {
                Config.quickProfiles().stream().filter(name -> name.toLowerCase(Locale.ROOT)
                        .startsWith(builder.getRemainingLowerCase())).forEach(builder::suggest);
                return builder.buildFuture();
            };
    private static final SuggestionProvider<FabricClientCommandSource> WAYPOINT_SUGGESTIONS =
            (context, builder) -> {
                WaypointManager.ALL.stream().map(point -> point.name).filter(name -> name != null
                        && name.toLowerCase(Locale.ROOT).startsWith(builder.getRemainingLowerCase()))
                        .forEach(builder::suggest);
                return builder.buildFuture();
            };
    private static final SuggestionProvider<FabricClientCommandSource> FRIEND_SUGGESTIONS =
            (context, builder) -> {
                String query = builder.getRemaining().toLowerCase(Locale.ROOT);
                FriendsManager.list().stream().map(friend -> friend.username)
                        .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(query))
                        .forEach(builder::suggest);
                return builder.buildFuture();
            };
    private static final SuggestionProvider<FabricClientCommandSource> SETTING_SUGGESTIONS =
            (context, builder) -> {
                List.of("totemHealth", "potionHealth", "potionDelay", "crystalRange", "crystalMinDamage",
                        "crystalMaxSelfDamage", "crystalDelay", "aimRange", "aimFov", "aimStrength",
                        "mineRange", "zoomMultiplier", "fakeName", "durabilityAlertPercent",
                        "effectsHudTextSize", "playersOnly", "potionBuffs", "crystalPlace", "crystalBreak",
                        "aimPlayersOnly", "inventoryUseMainInventory", "inventorySortToolTier",
                        "inventorySortStacks", "chestStealerValuablesOnly", "effectsHudBackground",
                        "effectsHudShowDuration")
                        .stream()
                        .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(
                                builder.getRemainingLowerCase())).forEach(builder::suggest);
                return builder.buildFuture();
            };

    private ClientCommands() {}

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher,
                                net.minecraft.command.CommandRegistryAccess registryAccess) {
        dispatcher.register(ClientCommandManager.literal("creeper")
                .then(ClientCommandManager.literal("module")
                        .then(ClientCommandManager.argument("name", StringArgumentType.word())
                                .suggests(MODULE_SUGGESTIONS)
                                .then(ClientCommandManager.literal("toggle")
                                        .executes(context -> setModule(context.getSource(),
                                                StringArgumentType.getString(context, "name"), null)))
                                .then(ClientCommandManager.argument("state", StringArgumentType.word())
                                        .suggests((context, builder) -> {
                                            List.of("on", "off").forEach(value -> builder.suggest(value));
                                            return builder.buildFuture();
                                        })
                                        .executes(context -> setModule(context.getSource(),
                                                StringArgumentType.getString(context, "name"),
                                                StringArgumentType.getString(context, "state"))))
                                .then(ClientCommandManager.literal("setting")
                                        .then(ClientCommandManager.argument("setting", StringArgumentType.word())
                                                .suggests(SETTING_SUGGESTIONS)
                                                .then(ClientCommandManager.argument("value",
                                                                StringArgumentType.greedyString())
                                                        .executes(context -> setSetting(context.getSource(),
                                                                StringArgumentType.getString(context, "name"),
                                                                StringArgumentType.getString(context, "setting"),
                                                                StringArgumentType.getString(context, "value"))))))))
                .then(ClientCommandManager.literal("modules").executes(context -> listModules(context.getSource())))
                .then(ClientCommandManager.literal("info").executes(context -> info(context.getSource())))
                .then(ClientCommandManager.literal("save").executes(context -> save(context.getSource())))
                .then(ClientCommandManager.literal("export").executes(context -> export(context.getSource())))
                .then(ClientCommandManager.literal("friend")
                        .then(ClientCommandManager.literal("add")
                                .then(ClientCommandManager.argument("username", StringArgumentType.word())
                                        .executes(context -> addFriend(context.getSource(),
                                                StringArgumentType.getString(context, "username")))))
                        .then(ClientCommandManager.literal("remove")
                                .then(ClientCommandManager.argument("username", StringArgumentType.word())
                                        .suggests(FRIEND_SUGGESTIONS)
                                        .executes(context -> removeFriend(context.getSource(),
                                                StringArgumentType.getString(context, "username")))))
                        .then(ClientCommandManager.literal("list")
                                .executes(context -> listFriends(context.getSource())))
                        .then(ClientCommandManager.literal("clear")
                                .executes(context -> clearFriends(context.getSource()))))
                .then(ClientCommandManager.literal("profile")
                        .then(ClientCommandManager.literal("list").executes(context -> listProfiles(context.getSource())))
                        .then(ClientCommandManager.literal("save")
                                .then(ClientCommandManager.argument("name", StringArgumentType.greedyString())
                                        .executes(context -> saveProfile(context.getSource(),
                                                StringArgumentType.getString(context, "name")))))
                        .then(ClientCommandManager.literal("load")
                                .then(ClientCommandManager.argument("name", StringArgumentType.greedyString())
                                        .suggests(PROFILE_SUGGESTIONS)
                                        .executes(context -> loadProfile(context.getSource(),
                                                StringArgumentType.getString(context, "name")))))
                        .then(ClientCommandManager.literal("quick")
                                .then(ClientCommandManager.argument("name", StringArgumentType.word())
                                        .suggests(QUICK_PROFILE_SUGGESTIONS)
                                        .executes(context -> quickProfile(context.getSource(),
                                                StringArgumentType.getString(context, "name"))))))
                .then(ClientCommandManager.literal("waypoint")
                        .then(ClientCommandManager.literal("list").executes(context -> listWaypoints(context.getSource())))
                        .then(ClientCommandManager.literal("add")
                                .then(ClientCommandManager.argument("name", StringArgumentType.greedyString())
                                        .executes(context -> addWaypoint(context.getSource(),
                                                StringArgumentType.getString(context, "name")))))
                        .then(ClientCommandManager.literal("delete")
                                .then(ClientCommandManager.argument("name", StringArgumentType.greedyString())
                                        .suggests(WAYPOINT_SUGGESTIONS)
                                        .executes(context -> deleteWaypoint(context.getSource(),
                                                StringArgumentType.getString(context, "name"))))))
                .then(ClientCommandManager.literal("dependencies").executes(context -> {
                    var client = context.getSource().getClient();
                    client.setScreen(new ModuleDependencyScreen(client.currentScreen));
                    context.getSource().sendFeedback(Text.literal("Opened module dependency manager."));
                    return 1;
                }))
                .executes(context -> help(context.getSource())));
    }

    private static int help(FabricClientCommandSource source) {
        source.sendFeedback(Text.literal("/creeper module <name> toggle|on|off"));
        source.sendFeedback(Text.literal("/creeper module <name> setting <setting> <value>"));
        source.sendFeedback(Text.literal("/creeper friend add|remove|list|clear"));
        source.sendFeedback(Text.literal("/creeper profile list|save|load|quick; /creeper waypoint list|add|delete"));
        source.sendFeedback(Text.literal("/creeper save|export|modules|info|dependencies"));
        return 1;
    }

    private static int addFriend(FabricClientCommandSource source, String username) {
        if (!FriendsManager.isValidUsername(username)) {
            source.sendError(Text.literal("Minecraft usernames must be 3-16 letters, numbers, or underscores."));
            return 0;
        }
        try {
            if (!FriendsManager.add(username)) {
                source.sendError(Text.literal(username + " is already in your friends list."));
                return 0;
            }
            source.sendFeedback(Text.literal("Added " + username + " to your friends list."));
            return 1;
        } catch (IOException | IllegalArgumentException e) {
            source.sendError(Text.literal("Could not add friend: " + e.getMessage()));
            Creeper.LOGGER.warn("Could not add friend from command", e);
            return 0;
        }
    }

    private static int removeFriend(FabricClientCommandSource source, String username) {
        if (!FriendsManager.isValidUsername(username)) {
            source.sendError(Text.literal("Minecraft usernames must be 3-16 letters, numbers, or underscores."));
            return 0;
        }
        try {
            if (!FriendsManager.remove(username)) {
                source.sendError(Text.literal("No friend named " + username + " was found."));
                return 0;
            }
            source.sendFeedback(Text.literal("Removed " + username + " from your friends list."));
            return 1;
        } catch (IOException e) {
            source.sendError(Text.literal("Could not save friend removal: " + e.getMessage()));
            Creeper.LOGGER.warn("Could not remove friend from command", e);
            return 0;
        }
    }

    private static int listFriends(FabricClientCommandSource source) {
        List<FriendsManager.Friend> friends = FriendsManager.list();
        if (friends.isEmpty()) {
            source.sendFeedback(Text.literal("Your friends list is empty."));
            return 1;
        }
        source.sendFeedback(Text.literal("Friends (" + friends.size() + "):"));
        for (FriendsManager.Friend friend : friends) {
            String status = switch (FriendsManager.onlineStatus(friend)) {
                case ONLINE -> "Online";
                case OFFLINE -> "Offline";
                case UNKNOWN -> "Status unavailable";
            };
            source.sendFeedback(Text.literal(friend.username + " - " + status));
        }
        return 1;
    }

    private static int clearFriends(FabricClientCommandSource source) {
        try {
            if (!FriendsManager.clear()) {
                source.sendFeedback(Text.literal("Your friends list is already empty."));
                return 1;
            }
            source.sendFeedback(Text.literal("Cleared your friends list."));
            return 1;
        } catch (IOException e) {
            source.sendError(Text.literal("Could not save cleared friends list: " + e.getMessage()));
            Creeper.LOGGER.warn("Could not clear friends from command", e);
            return 0;
        }
    }

    private static int setModule(FabricClientCommandSource source, String name, String requestedState) {
        Module module = KeybindManager.findModule(name);
        if (module == null || module == Module.SELFDESTRUCT) {
            source.sendError(Text.literal("Unknown or restricted module: " + name));
            return 0;
        }
        boolean enabled;
        if (requestedState == null) enabled = !module.enabled;
        else if (requestedState.equalsIgnoreCase("on") || requestedState.equalsIgnoreCase("true")) enabled = true;
        else if (requestedState.equalsIgnoreCase("off") || requestedState.equalsIgnoreCase("false")) enabled = false;
        else {
            source.sendError(Text.literal("State must be on, off, or toggle."));
            return 0;
        }
        boolean previous = module.enabled;
        module.setEnabled(enabled);
        if (module.enabled != enabled && module.enabled == previous) {
            source.sendError(Text.literal("Module change was blocked by dependency or conflict rules."));
            return 0;
        }
        try {
            Config.saveOrThrow();
        } catch (IOException e) {
            source.sendError(Text.literal("Module changed, but configuration save failed: " + e.getMessage()));
            Creeper.LOGGER.warn("Could not persist module state from command", e);
            return 0;
        }
        source.sendFeedback(Text.literal(module.name + (module.enabled ? " enabled." : " disabled.")));
        return 1;
    }

    private static int setSetting(FabricClientCommandSource source, String moduleName, String field, String value) {
        Module module = KeybindManager.findModule(moduleName);
        if (module == null || module == Module.SELFDESTRUCT) {
            source.sendError(Text.literal("Unknown or restricted module: " + moduleName));
            return 0;
        }
        String key = field.toLowerCase(Locale.ROOT);
        try {
            switch (key) {
                case "totemhealth" -> {
                    requireModule(module, Module.AUTOTOTEM);
                    Config.totemHealth = integer(value, 1, 20);
                }
                case "potionhealth" -> {
                    requireModule(module, Module.AUTOPOTION);
                    Config.potionHealth = integer(value, 1, 20);
                }
                case "potiondelay" -> {
                    requireModule(module, Module.AUTOPOTION);
                    Config.potionDelay = integer(value, 1, 200);
                }
                case "crystalrange" -> {
                    requireModule(module, Module.AUTOCRYSTAL);
                    Config.crystalRange = decimal(value, 2, 8);
                }
                case "crystalmindamage" -> {
                    requireModule(module, Module.AUTOCRYSTAL);
                    Config.crystalMinDamage = decimal(value, 0, 20);
                }
                case "crystalmaxselfdamage" -> {
                    requireModule(module, Module.AUTOCRYSTAL);
                    Config.crystalMaxSelfDamage = decimal(value, 0.5f, 20);
                }
                case "crystaldelay" -> {
                    requireModule(module, Module.AUTOCRYSTAL);
                    Config.crystalDelay = integer(value, 1, 20);
                }
                case "aimrange" -> {
                    requireModule(module, Module.AIMASSIST);
                    Config.aimRange = decimal(value, 1, 8);
                }
                case "aimfov" -> {
                    requireModule(module, Module.AIMASSIST);
                    Config.aimFov = integer(value, 5, 180);
                }
                case "aimstrength" -> {
                    requireModule(module, Module.AIMASSIST);
                    Config.aimStrength = integer(value, 1, 100);
                }
                case "minerange" -> {
                    requireModule(module, Module.AUTOMINE);
                    Config.mineRange = decimal(value, 1, 6);
                }
                case "zoommultiplier" -> {
                    requireModule(module, Module.ZOOM);
                    Config.zoomMultiplier = integer(value, 2, 8);
                }
                case "fakename" -> {
                    requireModule(module, Module.NAMEPROTECT);
                    if (value.isBlank() || value.length() > 32 || value.codePoints().anyMatch(Character::isISOControl))
                        throw new IllegalArgumentException("Replacement name must be 1-32 printable characters.");
                    Config.fakeName = value;
                }
                case "durabilityalertpercent" -> {
                    requireModule(module, Module.DURABILITYALERT);
                    Config.durabilityAlertPercent = integer(value, 1, 80);
                }
                case "effectshudtextsize" -> {
                    requireModule(module, Module.EFFECTSHUD);
                    Config.effectsHudTextSize = integer(value, 8, 24);
                }
                case "playersonly" -> {
                    requireModule(module, Module.TRIGGER);
                    Config.playersOnly = bool(value);
                }
                case "potionbuffs" -> {
                    requireModule(module, Module.AUTOPOTION);
                    Config.potionBuffs = bool(value);
                }
                case "crystalplace" -> {
                    requireModule(module, Module.AUTOCRYSTAL);
                    Config.crystalPlace = bool(value);
                }
                case "crystalbreak" -> {
                    requireModule(module, Module.AUTOCRYSTAL);
                    Config.crystalBreak = bool(value);
                }
                case "aimplayersonly" -> {
                    requireModule(module, Module.AIMASSIST);
                    Config.aimPlayersOnly = bool(value);
                }
                case "inventoryusemaininventory" -> {
                    requireModule(module, Module.INVENTORYMANAGER);
                    Config.inventoryUseMainInventory = bool(value);
                }
                case "inventorysorttooltier" -> {
                    requireModule(module, Module.INVENTORYMANAGER);
                    Config.inventorySortToolTier = bool(value);
                }
                case "inventorysortstacks" -> {
                    requireModule(module, Module.INVENTORYMANAGER);
                    Config.inventorySortStacks = bool(value);
                }
                case "cheststealervaluablesonly" -> {
                    requireModule(module, Module.CHESTSTEALER);
                    Config.chestStealerValuablesOnly = bool(value);
                }
                case "effectshudbackground" -> {
                    requireModule(module, Module.EFFECTSHUD);
                    Config.effectsHudBackground = bool(value);
                }
                case "effectshudshowduration" -> {
                    requireModule(module, Module.EFFECTSHUD);
                    Config.effectsHudShowDuration = bool(value);
                }
                default -> {
                    source.sendError(Text.literal("Unknown or unsupported setting: " + field));
                    return 0;
                }
            }
        } catch (IllegalArgumentException e) {
            source.sendError(Text.literal(e.getMessage()));
            return 0;
        }
        try {
            Config.saveOrThrow();
        } catch (IOException e) {
            source.sendError(Text.literal("Setting changed, but configuration save failed: " + e.getMessage()));
            Creeper.LOGGER.warn("Could not persist module setting from command", e);
            return 0;
        }
        source.sendFeedback(Text.literal(module.name + " setting " + field + " updated."));
        return 1;
    }

    private static void requireModule(Module actual, Module expected) {
        if (actual != expected)
            throw new IllegalArgumentException(expected.name + " owns that setting, not " + actual.name + ".");
    }

    private static int integer(String value, int min, int max) {
        int parsed;
        try {
            parsed = Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Enter a whole number from " + min + " to " + max + ".");
        }
        if (parsed < min || parsed > max)
            throw new IllegalArgumentException("Value must be from " + min + " to " + max + ".");
        return parsed;
    }

    private static float decimal(String value, float min, float max) {
        float parsed;
        try {
            parsed = Float.parseFloat(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Enter a number from " + min + " to " + max + ".");
        }
        if (!Float.isFinite(parsed) || parsed < min || parsed > max)
            throw new IllegalArgumentException("Value must be from " + min + " to " + max + ".");
        return parsed;
    }

    private static boolean bool(String value) {
        if (value.equalsIgnoreCase("true") || value.equalsIgnoreCase("on")) return true;
        if (value.equalsIgnoreCase("false") || value.equalsIgnoreCase("off")) return false;
        throw new IllegalArgumentException("Enter true/on or false/off.");
    }

    private static int listModules(FabricClientCommandSource source) {
        String modules = Module.ALL.stream().filter(module -> module.enabled && module != Module.SELFDESTRUCT)
                .map(module -> module.name).sorted().reduce((first, second) -> first + ", " + second).orElse("none");
        source.sendFeedback(Text.literal("Active modules: " + modules));
        return 1;
    }

    private static int info(FabricClientCommandSource source) {
        String location = source.getWorld() == null ? "menu"
                : source.getWorld().getRegistryKey().getValue().toString();
        String version = FabricLoader.getInstance().getModContainer(Creeper.MOD_ID)
                .map(container -> container.getMetadata().getVersion().getFriendlyString()).orElse("unknown");
        source.sendFeedback(Text.literal("CreeperClient " + version + " | Minecraft 1.21.11 | " + location));
        return 1;
    }

    private static int save(FabricClientCommandSource source) {
        try {
            Config.saveOrThrow();
            source.sendFeedback(Text.literal("CreeperClient configuration saved."));
            return 1;
        } catch (IOException e) {
            source.sendError(Text.literal("Configuration save failed: " + e.getMessage()));
            Creeper.LOGGER.warn("Could not save config from command", e);
            return 0;
        }
    }

    private static int export(FabricClientCommandSource source) {
        try {
            var file = Config.exportConfig();
            source.sendFeedback(Text.literal("Configuration exported to " + file.getFileName() + "."));
            return 1;
        } catch (IOException e) {
            source.sendError(Text.literal("Export failed: " + e.getMessage()));
            Creeper.LOGGER.warn("Could not export configuration from command", e);
            return 0;
        }
    }

    private static int listProfiles(FabricClientCommandSource source) {
        try {
            source.sendFeedback(Text.literal("Profiles: " + String.join(", ", Config.profiles())));
            return 1;
        } catch (IOException e) {
            source.sendError(Text.literal("Could not list profiles: " + e.getMessage()));
            Creeper.LOGGER.warn("Could not list profiles from command", e);
            return 0;
        }
    }

    private static int saveProfile(FabricClientCommandSource source, String name) {
        try {
            Config.saveProfile(name);
            source.sendFeedback(Text.literal("Saved profile " + name + "."));
            return 1;
        } catch (IOException | IllegalArgumentException e) {
            source.sendError(Text.literal("Profile save failed: " + e.getMessage()));
            Creeper.LOGGER.warn("Could not save profile from command", e);
            return 0;
        }
    }

    private static int loadProfile(FabricClientCommandSource source, String name) {
        try {
            Config.loadProfile(name);
            source.sendFeedback(Text.literal("Loaded profile " + name + "."));
            return 1;
        } catch (IOException | IllegalArgumentException | com.google.gson.JsonParseException e) {
            source.sendError(Text.literal("Profile load failed: " + e.getMessage()));
            Creeper.LOGGER.warn("Could not load profile from command", e);
            return 0;
        }
    }

    private static int quickProfile(FabricClientCommandSource source, String name) {
        try {
            Config.applyQuickProfile(name);
            source.sendFeedback(Text.literal("Applied " + name + " quick profile."));
            return 1;
        } catch (IOException | IllegalArgumentException e) {
            source.sendError(Text.literal("Quick profile failed: " + e.getMessage()));
            Creeper.LOGGER.warn("Could not apply quick profile from command", e);
            return 0;
        }
    }

    private static int listWaypoints(FabricClientCommandSource source) {
        if (WaypointManager.ALL.isEmpty()) {
            source.sendFeedback(Text.literal("No saved waypoints."));
            return 1;
        }
        for (WaypointManager.Waypoint waypoint : WaypointManager.ALL)
            source.sendFeedback(Text.literal(waypoint.name + " [" + waypoint.dimension + "] "
                    + Math.round(waypoint.x) + " " + Math.round(waypoint.y) + " " + Math.round(waypoint.z)));
        return 1;
    }

    private static int addWaypoint(FabricClientCommandSource source, String name) {
        if (source.getPlayer() == null || source.getWorld() == null) {
            source.sendError(Text.literal("Waypoints can only be added while in a world."));
            return 0;
        }
        if (name.isBlank() || name.length() > 32 || name.codePoints().anyMatch(Character::isISOControl)) {
            source.sendError(Text.literal("Waypoint names must be 1-32 printable characters."));
            return 0;
        }
        WaypointManager.add(source.getClient(), name);
        try {
            Config.saveOrThrow();
        } catch (IOException e) {
            source.sendError(Text.literal("Waypoint added, but saving failed: " + e.getMessage()));
            Creeper.LOGGER.warn("Could not save waypoint from command", e);
            return 0;
        }
        source.sendFeedback(Text.literal("Added waypoint " + name.trim() + "."));
        return 1;
    }

    private static int deleteWaypoint(FabricClientCommandSource source, String name) {
        int index = -1;
        for (int i = 0; i < WaypointManager.ALL.size(); i++) {
            if (WaypointManager.ALL.get(i).name.equalsIgnoreCase(name.trim())) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            source.sendError(Text.literal("No waypoint named " + name + "."));
            return 0;
        }
        WaypointManager.remove(index);
        try {
            Config.saveOrThrow();
        } catch (IOException e) {
            source.sendError(Text.literal("Waypoint deleted, but saving failed: " + e.getMessage()));
            Creeper.LOGGER.warn("Could not save waypoint deletion from command", e);
            return 0;
        }
        source.sendFeedback(Text.literal("Deleted waypoint " + name + "."));
        return 1;
    }
}
