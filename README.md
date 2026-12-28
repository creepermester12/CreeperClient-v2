# CreeperClient

A client-side Fabric utility mod for Minecraft 1.21.11.

## License

CreeperClient is proprietary and All Rights Reserved. The project files and binaries may not be copied, modified, reused, redistributed, published, or sold without the copyright holder's prior explicit written permission. See [LICENSE](LICENSE). Third-party software and materials remain under their respective licenses.

## Controls

- Press **Right Shift** to open or close the click GUI.
- Select **Friends** in the ClickGUI sidebar to add, remove, search, and view saved friends. The list shows online status when the current connection exposes the player list; clearing everyone requires a second confirmation click.
- Use `/creeper friend add <username>`, `/creeper friend remove <username>`, `/creeper friend list`, and `/creeper friend clear` to manage friends from chat.
- Left-click a module card to toggle it.
- Middle-click a module card to set its legacy single-key Toggle binding. Use **Keys** for the full keybind editor.
- Right-click a module card to open its settings. Use the arrows to adjust numeric values, and press Escape or **Back** to return.
- Use the **Page** button in AutoPotion and InventoryManager settings to switch between configuration pages. Ignore lists accept namespaced IDs such as `minecraft:diamond`.
- In **BlockESP** settings, click the selector to search and select block types; in **NameProtect** settings, click the name field to edit the replacement.
- Use **Profiles** in the GUI header to create, load, rename, and delete named configuration profiles. Saving refuses to overwrite an existing profile.
- Right-click **Profiles** for quick Survival, Combat, and Building presets. Click a preset once to preview its module changes and again to apply it. Custom profile saves include module states, keybinds, GUI settings, and HUD layouts; custom loads also require a preview click.
- Middle-click **Panels** to open the module dependency manager. Add required or incompatible module rules; dependency cycles are rejected, conflicts are blocked, and required dependencies can be enabled after confirmation.
- Toggle **gui** in Render to show or hide the active-module list on the HUD.
- Hold **C** to zoom while Zoom is enabled.
- **Keys** opens the binding editor: add multiple keyboard/mouse bindings, assign CTRL/SHIFT/ALT combinations, choose Toggle/Hold/DoubleTap/Press, configure delay, search, edit/remove/reset bindings, and save/load named keybind profiles. Exact modifier matches are used; Right Shift is reserved. Conflicts are shown but can be intentionally retained by adding a second binding.
- **Keybind Rules** configures gameplay contexts and conditions, module groups, permitted multi-press sequences, module-toggle macro recording/replay, cooldowns, and the emergency disable binding. Macros record/replay module state changes only; they do not synthesize arbitrary keyboard or mouse input.
- Bindings listen only in-world with no screen open. They do not consume key or mouse events, so Minecraft controls still receive input; chat and other screens are excluded.
- Drag the ClickGUI header to move it and its lower-right corner to resize. **Blur** toggles vanilla screen blur; right-click its control to adjust intensity. **Panels** opens independently draggable category windows; **Reset** restores the GUI layout and panel positions. Right-click a category to move it earlier and middle-click to move it later. Click the title to cycle accent colors.
- **HUD** opens the editor with live previews, drag positioning, snap-to-grid, per-element scale/text-size/color/background/visibility controls, individual resets, and named HUD profiles.
- In the HUD editor, click **Fonts** to load a local `.ttf` or `.otf` path, preview it, set independent GUI/HUD sizes, or restore Minecraft's default font. Chosen files are copied into `config/creeperclient-fonts`; missing or invalid files fall back to Minecraft's font.
- **Profiles** provides full-config export/import and latest-backup restore. Export creates `config/creeperclient-export.json` only if it does not already exist; import reads that file.
- Client commands are available under `/creeper`: module toggle/state/settings, profile list/save/load/quick, config save/export, waypoint list/add/delete, active modules, client info, and dependency manager. Brigadier supplies argument validation and suggestions; the client-only `creeper` namespace avoids replacing vanilla commands.

## Modules

### Combat

- **Triggerbot** attacks a living entity under the crosshair when the attack cooldown is ready. Its right-click option restricts it to players.
- **AutoTool** selects the hotbar tool with the best mining speed for the targeted block.
- **AutoTotem** equips an inventory totem in the offhand when health reaches the configurable threshold.
- **AutoShield** uses an offhand shield when health is low or a nearby entity is actively targeting you.
- **AutoPotion** selects usable healing or buff potions from the inventory using configured effect priorities, health threshold, delay, selected effects, and ignored item IDs.
- **AutoCrystal** places and breaks end crystals when the configured target-damage minimum and self-damage maximum pass its vanilla damage estimate. Range, delay, target priority, placement, and breaking are configurable.
- **Stun Slam** observes an eligible vanilla axe attack through Fabric's entity-attack callback. On the next client tick it verifies the attack reset the vanilla cooldown, validates the target and hotbar mace, and selects the mace. It performs one follow-up as soon as the vanilla mace cooldown is ready, without waiting for shield-state changes, then restores the original slot after the configured delay. Its only settings are fall distance (1–20, default 3) and swap-back delay in milliseconds (50–1000, default 150).
- **Breach Swap** starts on a fresh eligible sword/axe attack only when a Breach mace is in the hotbar. It keeps the mace selected while its vanilla cooldown recharges, sends one attack, then restores the prior slot. Range and timeout are configurable; without a valid mace it leaves the normal attack path alone.
- **AimAssist** smoothly adjusts aim toward visible targets and supports range, FOV, strength, target priority, and player-only settings.

### Render

- **PlayerESP**, **Nametags**, and **Tracers** show player outlines, health/distance/held-item labels, and direction lines. Each has its own **Show friends** setting; recognized friends are highlighted green and named with a `[Friend]` tag. **ReachDisplay** can independently hide its distance readout when the crosshair is on a friend.
- **ItemESP** highlights dropped items.
- **EffectsHUD** shows sorted active potion effects with configurable position, scale, text size, background, color, and duration display.
- **ArmorHUD**, **DurabilityAlert**, **TotemCounter**, **PingDisplay**, **CPSDisplay**, **Keystrokes**, **ReachDisplay**, **InventoryHUD**, **SessionInfo**, and **ServerInfo** provide player and session readouts.
- **KeybindHUD** lists enabled modules and their key combinations.
- **KeybindVisualizer** shows currently held keys and recognized combinations.
- **PerformanceMonitor** displays FPS, smoothed frame time, process RAM/CPU, active module count, nearby loaded entities, dimension, and connection state. It uses the HUD editor's position, color, opacity, and background settings; metrics are sampled at one-second intervals.
- **StorageESP** highlights loaded inventory blocks and storage vehicles, including chests, shulker boxes, barrels, and storage minecarts.
- **BlockESP** searches the block registry so any available block type can be selected.
- **Fullbright**, **Zoom**, and **Info** provide night vision, a C-key zoom, and an FPS/coordinates readout.
- **gui** controls the active-module HUD list.

### Player

- **Freecam** moves the camera while freezing normal player movement.
- **AutoSprint**, **AutoRespawn**, and **NameProtect** provide sprinting, instant respawn, and a configurable local username replacement.
- **AutoEat** eats food from your inventory when hunger reaches its configurable threshold.
- **Parkour**, **SafeWalk**, and **SprintReset** provide obstacle jumping, edge protection, and a brief sprint reset while attacking.

### Movement

- **ElytraFly** adds a small configurable steering assist during normal elytra gliding; it does not bypass server movement checks.
- **Pearl Catch** detects a right-clicked ender pearl, waits the configured number of ticks, then aims and uses a hotbar wind charge toward the newly spawned owned pearl. The Up and Diagonal modes bias the impact point.
- **Lunge Swap** uses a hotbar Lunge-enchanted spear for a player attack while holding a sword or axe. It respects vanilla cooldowns and does not bypass server-enforced cooldowns.

### World

- **Waypoints** saves editable named locations per dimension, with per-waypoint colors, visibility, and distance labels.
- **AutoMine** mines selected blocks within its configured range.

### Misc

- **SelfDestruct** requires two clicks in its settings, disables all modules, saves the config, and attempts to remove only the verified CreeperClient jar from the current `mods` folder. If Windows has the jar locked, it opens a visible, time-limited removal window. It does not delete other mods, logs, profiles, or user files.
- **InventoryManager** assigns item roles to each hotbar slot, orders role priorities, optionally prefers higher-tier tools/larger stacks, and supports ignored item IDs while the player inventory screen is open.
- **ArmorManager** equips armor only into empty armor slots. **ChestStealer** loots supported containers opened by the player with a configurable delay and optional valuables filter. **AutoCraft** takes the selected result from an open vanilla crafting screen.
- **DeathCoordinates** records player death locations for display. **ShulkerPreview** lists contents of a held shulker box, and **EnchantmentHelper** displays enchantments on the held item.
- **Notifications** displays short local module and durability notices.
- **ChatTweaks** suppresses identical repeated chat lines locally for three seconds; it does not change messages sent to the server.
- **AutoGG** sends a configured plain chat message after a configured phrase appears in multiplayer chat. It is opt-in and rate-limited to one message per ten seconds.
- **AntiAFK** periodically hops only while stationary in singleplayer; it does not run on multiplayer servers.

### Search and settings

The GUI has Combat, Movement, Render, Player, World, and Misc categories, plus Favorites and Recent. Type in **Search modules** to filter modules and common setting names across categories. Right-click **AimAssist** to adjust range, field of view, strength, target priority, and player filtering; right-click **AutoMine** to choose blocks and mining range. Module descriptions are shown on cards. Numeric options have individual reset buttons, and Profiles includes confirmed category and reset-all actions.

Right-click settings are available for Triggerbot, AutoTotem, AutoShield, AutoPotion, AutoCrystal, Stun Slam, Breach Swap, Pearl Catch, Lunge Swap, AutoEat, AimAssist, AutoMine, ElytraFly, EffectsHUD, InventoryManager, ArmorManager, ChestStealer, AutoCraft, ShulkerPreview, Zoom, Waypoints, AutoGG, AntiAFK, DurabilityAlert, and SelfDestruct. Settings and waypoint edits are saved to the CreeperClient config file. Per-module profiles are available from each module's settings page. Named GUI profiles also preserve panel positions and appearance settings.

ESP features operate on client-loaded chunks/entities. BlockESP keeps a bounded set of nearby matches to avoid excessive rendering work; it does not reveal unloaded chunks. NameProtect changes text on your client only. AimAssist, mining, item use, and movement inputs are sent through normal gameplay actions and can be visible to servers; there is no anti-cheat bypass or claim of undetectability.

Friends are stored in the main CreeperClient configuration, so normal saves, backups, and config export/import include them. Existing configuration files migrate without discarding data. Named module-combination profiles intentionally exclude friends, and switching profiles preserves the current friend list. Player matching uses UUIDs when known and falls back to case-insensitive profile usernames for friends added while offline. Triggerbot, AimAssist, AutoCrystal, and AutoShield ignore friends; AutoCrystal also avoids crystal detonations when a friend is within its conservative blast-radius safety check.

**Limitations:** AutoCrystal estimates damage using the client-loaded world and vanilla explosion, armor, protection enchantment, and Resistance formulas. Server-side plugins/mods, latency, and later player movement can make actual damage differ, so its limits are predictive rather than a server guarantee. AutoCrystal only uses normal client interaction packets; it does not bypass server rules. Stun Slam treats a local vanilla cooldown reset as evidence that the initial attack was not canceled by a client callback; it cannot prove the server applied damage. The mace strike still obeys vanilla cooldown and requires enough falling time; a bounded internal timeout cancels the sequence if the strike cannot be issued. Breach Swap holds the mace only until its configured timeout and sends the attack before restoring the previous slot, but server processing and cooldown rules remain authoritative. Pearl Catch's wind-charge impact and resulting pearl trajectory depend on server projectile physics and latency; it is not guaranteed to produce a teleport. Lunge Swap deliberately respects the spear's vanilla cooldown and does not implement the requested cooldown bypass. InventoryManager only sorts while the player inventory screen is open. Potion choices are limited to the supported status effects listed in its settings. Custom font rendering uses a local ASCII glyph atlas; unsupported characters render as `?`, and Java may reject some OpenType files. The performance dashboard's entity number counts nearby loaded entities, not the exact set rendered by the GPU. The separate draggable panels are category windows, not individual module-card windows. Current modules have no hard-coded required dependencies because they operate independently; users can define dependency rules, while Freecam has built-in conflicts with movement/targeting modules.

Configuration files use schema version 8; older configs migrate safely, including the previous Stun Slam swap-back tick value, which is converted to milliseconds. Older single-key configs migrate to Toggle bindings. Automatic backups are kept in `config/creeperclient-backups` (up to five, at most one every five minutes). Full, GUI, HUD, keybind, and module profiles are stored separately under `config/creeperclient-*-profiles`. Existing export/profile files are never overwritten.

**Crash diagnosis:** Three Minecraft 1.21.11 crash reports from the Modrinth `1.21.11` instance show the same `ArrayIndexOutOfBoundsException` in `ClickGui.renderCards`. Scrolling upward at the start of the module list made the scroll offset negative; rendering only capped its upper bound and indexed the module list with that negative value. The input and render paths now clamp the offset to the visible range. The 19:53 report still shows the old exception, but that JVM had started before the fixed JAR was installed. At 20:04, a separate test crash reported `ZipFile invalid LOC header` while loading `NotificationManager`; the mod JAR had been overwritten while that JVM was running. This was caused by the test procedure and is not evidence of a source-code defect. I should not have replaced the live JAR. The JVM shut down and saved the world; the on-disk JAR was subsequently verified as a valid ZIP. Never replace the installed JAR while Minecraft is running. The latest 20:05 launch entered the existing world; the log through 20:08 shows repeated pause/save messages and no new CreeperClient exception. The log contains no CreeperClient Mixin failure. Iris/YACL missing-refmap warnings and Sodium GPU workarounds are present, but are unrelated to either reported stack trace.

**Verification:** The latest release `build` succeeded, and Gradle `test` reports `NO-SOURCE` (no automated tests ran). The workspace release JAR includes the font, dependency, profile, dashboard, command, crash-fix, and Friends system changes. Its Fabric metadata, mixin configuration, and required friend-related class entries were verified. The previous Minecraft JVM exited with a normal world/server shutdown, but the Friends build has not been installed or launched in-game. GUI/command add and remove, restart persistence, case-insensitive matching, combat filtering, visual settings, import/export, and long-list scrolling therefore remain unverified at runtime. No automated test sources exist, and no in-game Friends test was performed.

## Build

Use Java 25 to run Gradle with the current Fabric Loom snapshot, then run `gradlew build` (Windows: `gradlew.bat build`). The mod is compiled for Java 21, and the resulting jar is written to `build/libs`.
