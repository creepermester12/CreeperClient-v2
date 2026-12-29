package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.util.hit.EntityHitResult;
import java.lang.management.ManagementFactory;
import java.util.*;

public final class HudRenderer {
    private static final Deque<Long> clicks = new ArrayDeque<>();
    private static long sessionStart;
    private static int lastDurabilityNotice = Integer.MIN_VALUE;
    private static int performanceTicks;
    private static long lastFrameNanos;
    private static double frameTimeMillis;
    private static double processCpuPercent = -1;
    private static long usedMemoryMb, maxMemoryMb;
    private static int entityCount, activeModuleCount, sampledFps;
    private static String dimension = "Menu", connection = "Offline";

    private HudRenderer() {}

    public static List<String> elementIds() {
        return List.of("Info", "EffectsHUD", "ActiveModules", "ArmorHUD", "DurabilityAlert",
                "TotemCounter", "PingDisplay", "CPSDisplay", "Keystrokes", "ReachDisplay",
                "InventoryHUD", "SessionInfo", "ServerInfo", "KeybindHUD", "Notifications",
                "KeybindVisualizer", "ShulkerPreview", "EnchantmentHelper", "PerformanceMonitor",
                "DeathCoordinates");
    }

    public static void tick(MinecraftClient client) {
        long now = System.currentTimeMillis();
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000) clicks.removeFirst();
        if (++performanceTicks >= 20) {
            performanceTicks = 0;
            samplePerformance(client);
        }
        if (client.player == null || client.world == null) {
            sessionStart = 0;
            lastDurabilityNotice = Integer.MIN_VALUE;
            return;
        }
        if (sessionStart == 0) sessionStart = now;
        if (!Module.DURABILITYALERT.enabled) {
            lastDurabilityNotice = Integer.MIN_VALUE;
            return;
        }
        int lowest = 101;
        for (EquipmentSlot equipmentSlot : List.of(EquipmentSlot.FEET, EquipmentSlot.LEGS,
                EquipmentSlot.CHEST, EquipmentSlot.HEAD)) {
            ItemStack stack = client.player.getEquippedStack(equipmentSlot);
            if (!stack.isEmpty() && stack.isDamageable()) {
                int percent = 100 - Math.round(stack.getDamage() * 100f / stack.getMaxDamage());
                lowest = Math.min(lowest, percent);
            }
        }
        if (lowest <= Config.durabilityAlertPercent && lowest != lastDurabilityNotice) {
            NotificationManager.add("Armor durability: " + lowest + "%", Module.DURABILITYALERT.color);
            lastDurabilityNotice = lowest;
        } else if (lowest > Config.durabilityAlertPercent) lastDurabilityNotice = Integer.MIN_VALUE;
    }

    private static void samplePerformance(MinecraftClient client) {
        Runtime runtime = Runtime.getRuntime();
        usedMemoryMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
        maxMemoryMb = runtime.maxMemory() / (1024 * 1024);
        sampledFps = client.getCurrentFps();
        activeModuleCount = (int) Module.ALL.stream().filter(module -> module.enabled).count();
        if (client.player != null && client.world != null) {
            entityCount = client.world.getEntitiesByClass(Entity.class,
                    client.player.getBoundingBox().expand(128), entity -> !entity.isRemoved()).size();
            dimension = client.world.getRegistryKey().getValue().toString();
            connection = client.isInSingleplayer() ? "Singleplayer"
                    : client.getNetworkHandler() != null ? "Multiplayer" : "Disconnected";
        } else {
            entityCount = 0;
            dimension = "Menu";
            connection = "Offline";
        }
        var operatingSystem = ManagementFactory.getOperatingSystemMXBean();
        if (operatingSystem instanceof com.sun.management.OperatingSystemMXBean processBean) {
            double load = processBean.getProcessCpuLoad();
            processCpuPercent = Double.isFinite(load) && load >= 0 ? load * 100 : -1;
        } else processCpuPercent = -1;
    }

    public static void resetSession() {
        sessionStart = 0;
        clicks.clear();
        lastDurabilityNotice = Integer.MIN_VALUE;
    }

    public static void recordMouseClick(int button, int action) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (action == org.lwjgl.glfw.GLFW.GLFW_PRESS && client.currentScreen == null
                && client.player != null && (button == org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT
                || button == org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT)) {
            clicks.addLast(System.currentTimeMillis());
            while (clicks.size() > 64) clicks.removeFirst();
        }
    }

    public static void render(DrawContext context, boolean preview) {
        MinecraftClient client = MinecraftClient.getInstance();
        PlayerEntity player = client.player;
        if (player == null || (client.options.hudHidden && !preview)) return;
        updateFrameTime();
        if (shown(Module.INFO, preview)) {
            Config.HudSettings settings = Config.getHudSettings("Info");
            drawLines(context, "Info", settings, List.of(String.format(Locale.ROOT,
                    "FPS %d  XYZ %.1f %.1f %.1f", client.getCurrentFps(), player.getX(), player.getY(), player.getZ())),
                    preview);
        }
        if (shown(Module.EFFECTSHUD, preview)) renderEffects(context, client, preview);
        if (shown(Module.ARMORHUD, preview)) renderArmor(context, client, preview);
        if (shown(Module.DURABILITYALERT, preview)) {
            int remaining = lowestArmorDurability(player);
            String value = remaining < 0 ? "Armor durability: --" : "Lowest armor: " + remaining + "%";
            drawLines(context, "DurabilityAlert", Config.getHudSettings("DurabilityAlert"),
                    List.of(value), preview);
        }
        if (shown(Module.TOTEMCOUNTER, preview)) {
            int count = countItem(player, Items.TOTEM_OF_UNDYING);
            drawLines(context, "TotemCounter", Config.getHudSettings("TotemCounter"),
                    List.of("Totems: " + count), preview);
        }
        if (shown(Module.PINGDISPLAY, preview)) {
            var network = client.getNetworkHandler();
            var entry = network == null ? null : network.getPlayerListEntry(player.getUuid());
            drawLines(context, "PingDisplay", Config.getHudSettings("PingDisplay"),
                    List.of(entry == null ? "Ping: --" : "Ping: " + entry.getLatency() + " ms"),
                    preview);
        }
        if (shown(Module.CPSDISPLAY, preview)) {
            drawLines(context, "CPSDisplay", Config.getHudSettings("CPSDisplay"),
                    List.of("CPS: " + clicks.size()), preview);
        }
        if (shown(Module.KEYSTROKES, preview)) {
            drawLines(context, "Keystrokes", Config.getHudSettings("Keystrokes"), List.of(
                    keyState(client.options.forwardKey.isPressed(), "W") + " "
                            + keyState(client.options.leftKey.isPressed(), "A") + " "
                            + keyState(client.options.backKey.isPressed(), "S") + " "
                            + keyState(client.options.rightKey.isPressed(), "D") + " "
                            + keyState(client.options.jumpKey.isPressed(), "J")),
                    preview);
        }
        if (shown(Module.REACHDISPLAY, preview)) {
            boolean hiddenFriend = client.crosshairTarget instanceof EntityHitResult hit
                    && hit.getEntity() instanceof PlayerEntity target && FriendsManager.isFriend(target)
                    && !Config.reachDisplayShowFriends;
            String value = client.crosshairTarget instanceof EntityHitResult hit && !hiddenFriend
                    ? String.format(Locale.ROOT, "Reach: %.2f", player.distanceTo(hit.getEntity())) : "Reach: --";
            drawLines(context, "ReachDisplay", Config.getHudSettings("ReachDisplay"),
                    List.of(value), preview);
        }
        if (shown(Module.INVENTORYHUD, preview)) renderInventory(context, client, preview);
        if (shown(Module.SESSIONINFO, preview)) {
            long seconds = sessionStart == 0 ? 0 : Math.max(0, (System.currentTimeMillis() - sessionStart) / 1000);
            drawLines(context, "SessionInfo", Config.getHudSettings("SessionInfo"),
                    List.of(String.format(Locale.ROOT, "Session: %d:%02d:%02d", seconds / 3600,
                            seconds / 60 % 60, seconds % 60)), preview);
        }
        if (shown(Module.SERVERINFO, preview)) {
            var server = client.getCurrentServerEntry();
            String address = client.isInSingleplayer() ? "Singleplayer"
                    : server == null ? "Server: --" : server.address;
            drawLines(context, "ServerInfo", Config.getHudSettings("ServerInfo"),
                    List.of(address), preview);
        }
        if (shown(Module.GUI, preview)) renderActiveModules(context, client, preview);
        if (shown(Module.KEYBINDHUD, preview)) renderKeybinds(context, client, preview);
        if (shown(Module.KEYBINDVISUALIZER, preview)) {
            List<String> inputs = KeybindManager.activeInputs(client);
            if (inputs.isEmpty() && preview) inputs = List.of("CTRL + G", "W", "SPACE");
            drawLines(context, "KeybindVisualizer", Config.getHudSettings("KeybindVisualizer"),
                    inputs.stream().map(value -> "Key: " + value).toList(), preview);
        }
        if (shown(Module.SHULKPREVIEW, preview)) renderShulkerPreview(context, client, preview);
        if (shown(Module.ENCHANTMENTHELPER, preview)) renderEnchantments(context, client, preview);
        if (shown(Module.PERFORMANCEMONITOR, preview)) {
            drawLines(context, "PerformanceMonitor", Config.getHudSettings("PerformanceMonitor"),
                    performanceLines(), preview);
        }
        if (shown(Module.DEATHCOORDS, preview)) {
            DeathCoordinates.Marker marker = Config.deathCoordinates.isEmpty()
                    ? null : Config.deathCoordinates.getLast();
            List<String> lines = marker == null
                    ? preview ? List.of("No saved death coordinates") : List.of()
                    : List.of("Death: " + marker.dimension, marker.x + " " + marker.y + " " + marker.z);
            drawLines(context, "DeathCoordinates", Config.getHudSettings("DeathCoordinates"), lines, preview);
        }
        if (shown(Module.NOTIFICATIONS, preview)) renderNotifications(context, client, preview);
    }

    private static void updateFrameTime() {
        long now = System.nanoTime();
        if (lastFrameNanos != 0) {
            double current = (now - lastFrameNanos) / 1_000_000.0;
            if (Double.isFinite(current) && current > 0 && current < 1000)
                frameTimeMillis = frameTimeMillis == 0 ? current : frameTimeMillis * 0.9 + current * 0.1;
        }
        lastFrameNanos = now;
    }

    private static List<String> performanceLines() {
        String cpu = processCpuPercent < 0 ? "--" : String.format(Locale.ROOT, "%.0f%%", processCpuPercent);
        return List.of(
                "FPS: " + sampledFps + " | Frame: " + String.format(Locale.ROOT, "%.1f ms", frameTimeMillis),
                "RAM: " + usedMemoryMb + "/" + maxMemoryMb + " MB | CPU: " + cpu,
                "Modules: " + activeModuleCount + " | Entities: " + entityCount,
                "Dimension: " + dimension,
                "Connection: " + connection);
    }

    private static void renderShulkerPreview(DrawContext context, MinecraftClient client, boolean preview) {
        ItemStack stack = UtilityModules.previewStack(client);
        ContainerComponent contents = stack.get(DataComponentTypes.CONTAINER);
        List<String> lines = new ArrayList<>();
        if (contents != null) {
            contents.streamNonEmpty().limit(Config.shulkerPreviewLines).forEach(item ->
                    lines.add(item.getName().getString() + " x" + item.getCount()));
        }
        if (lines.isEmpty() && preview) lines.add("Hold a filled shulker box");
        drawLines(context, "ShulkerPreview", Config.getHudSettings("ShulkerPreview"), lines, preview);
    }

    private static void renderEnchantments(DrawContext context, MinecraftClient client, boolean preview) {
        ItemStack stack = client.player == null ? ItemStack.EMPTY : client.player.getMainHandStack();
        List<String> lines = new ArrayList<>();
        var enchantments = stack.get(DataComponentTypes.ENCHANTMENTS);
        if (enchantments == null) enchantments = stack.get(DataComponentTypes.STORED_ENCHANTMENTS);
        if (enchantments != null) for (var entry : enchantments.getEnchantmentEntries()) {
            String name = net.minecraft.enchantment.Enchantment.getName(entry.getKey(), entry.getIntValue()).getString();
            lines.add(name + " " + entry.getIntValue());
        }
        if (lines.isEmpty() && preview) lines.add("Hold an enchanted item");
        drawLines(context, "EnchantmentHelper", Config.getHudSettings("EnchantmentHelper"), lines, preview);
    }

    private static boolean shown(Module module, boolean preview) {
        return preview || module.enabled;
    }

    private static void renderEffects(DrawContext context, MinecraftClient client, boolean preview) {
        List<StatusEffectInstance> effects = new ArrayList<>(client.player.getStatusEffects());
        Comparator<StatusEffectInstance> order = switch (Config.effectsHudSort) {
            case "duration" -> Comparator.<StatusEffectInstance>comparingInt(effect ->
                    effect.getDuration() < 0 ? Integer.MAX_VALUE : effect.getDuration()).reversed();
            case "amplifier" -> Comparator.comparingInt(StatusEffectInstance::getAmplifier).reversed();
            default -> Comparator.comparing(effect -> effect.getEffectType().value().getName().getString(),
                    String.CASE_INSENSITIVE_ORDER);
        };
        effects.sort(order);
        List<String> lines = new ArrayList<>();
        for (StatusEffectInstance effect : effects) {
            String name = effect.getEffectType().value().getName().getString();
            if (effect.getAmplifier() > 0) name += " " + (effect.getAmplifier() + 1);
            if (Config.effectsHudShowDuration) {
                int ticks = effect.getDuration();
                name += "  " + (ticks < 0 ? "infinite" : String.format(Locale.ROOT, "%d:%02d",
                        ticks / 1200, (ticks / 20) % 60));
            }
            lines.add(name);
        }
        if (lines.isEmpty() && preview) lines.add("Effects HUD");
        Config.HudSettings settings = Config.getHudSettings("EffectsHUD");
        settings.x = Config.effectsHudX;
        settings.y = Config.effectsHudY;
        settings.scale = Config.effectsHudScale;
        settings.textSize = Config.effectsHudTextSize;
        settings.color = Config.effectsHudColor;
        settings.background = Config.effectsHudBackground;
        drawLines(context, "EffectsHUD", settings, lines, preview);
    }

    private static void renderArmor(DrawContext context, MinecraftClient client, boolean preview) {
        Config.HudSettings settings = Config.getHudSettings("ArmorHUD");
        int x = settings.x, y = settings.y;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(x, y);
        context.getMatrices().scale(settings.scale * settings.textSize / 11f,
                settings.scale * settings.textSize / 11f);
        int slot = 0;
        for (EquipmentSlot equipmentSlot : List.of(EquipmentSlot.FEET, EquipmentSlot.LEGS,
                EquipmentSlot.CHEST, EquipmentSlot.HEAD)) {
            ItemStack stack = client.player.getEquippedStack(equipmentSlot);
            int drawX = slot++ * 20;
            if (settings.background) fillStyled(context, drawX, 0, 19, 19,
                    withOpacity(settings.color, settings.opacity * 0.28f),
                    withOpacity(settings.secondaryColor, settings.opacity * 0.28f),
                    settings.gradient, settings.rounded);
            if (!stack.isEmpty()) {
                context.drawItem(stack, drawX + 1, 1);
                if (stack.isDamageable()) {
                    int percent = Math.max(0, 100 - Math.round(stack.getDamage() * 100f / stack.getMaxDamage()));
                    FontManager.drawTextWithShadow(context, percent + "%", drawX, 20,
                            withOpacity(percent <= Config.durabilityAlertPercent
                                    ? 0xFFFF5555 : settings.color, settings.opacity), FontManager.Scope.HUD);
                }
            } else if (preview) {
                context.drawItem(new ItemStack(Items.IRON_CHESTPLATE), drawX + 1, 1);
            }
        }
        context.getMatrices().popMatrix();
    }

    private static void renderInventory(DrawContext context, MinecraftClient client, boolean preview) {
        Config.HudSettings settings = Config.getHudSettings("InventoryHUD");
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(settings.x, settings.y);
        context.getMatrices().scale(settings.scale * settings.textSize / 11f,
                settings.scale * settings.textSize / 11f);
        if (settings.background) fillStyled(context, 0, 0, 182, 24,
                withOpacity(settings.color, settings.opacity * 0.28f),
                withOpacity(settings.secondaryColor, settings.opacity * 0.28f),
                settings.gradient, settings.rounded);
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = client.player.getInventory().getStack(slot);
            if (!stack.isEmpty()) context.drawItem(stack, slot * 20 + 2, 3);
            else if (preview && slot == 0) context.drawItem(new ItemStack(Items.DIAMOND), 2, 3);
        }
        context.getMatrices().popMatrix();
    }

    private static void renderActiveModules(DrawContext context, MinecraftClient client, boolean preview) {
        List<Module> active = Module.ALL.stream().filter(module -> module.enabled
                        && module != Module.GUI && module != Module.SELFDESTRUCT)
                .sorted(Comparator.comparingInt(module -> -FontManager.textWidth(
                        client, module.name, FontManager.Scope.HUD))).toList();
        Config.HudSettings settings = Config.getHudSettings("ActiveModules");
        int width = active.stream().mapToInt(module ->
                FontManager.textWidth(client, module.name, FontManager.Scope.HUD)).max().orElse(0);
        int x = settings.x < 0 ? client.getWindow().getScaledWidth() - width - 8 : settings.x;
        int y = settings.y;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(x, y);
        context.getMatrices().scale(settings.scale * settings.textSize / 11f,
                settings.scale * settings.textSize / 11f);
        if (settings.background && !active.isEmpty())
            fillStyled(context, 0, 0, width + 8, active.size() * 12,
                    withOpacity(settings.color, settings.opacity * 0.35f),
                    withOpacity(settings.secondaryColor, settings.opacity * 0.35f),
                    settings.gradient, settings.rounded);
        for (int i = 0; i < active.size(); i++) {
            Module module = active.get(i);
            int lineY = i * 12;
            context.fill(width + 6, lineY - 2, width + 8, lineY + 10,
                    withOpacity(module.color, settings.opacity));
            FontManager.drawTextWithShadow(context, module.name,
                    width - FontManager.textWidth(client, module.name, FontManager.Scope.HUD), lineY,
                    withOpacity(module.color, settings.opacity), FontManager.Scope.HUD);
        }
        if (active.isEmpty() && preview)
            FontManager.drawTextWithShadow(context, "Active modules", 4, 2,
                    Config.guiAccentColor, FontManager.Scope.HUD);
        context.getMatrices().popMatrix();
    }

    private static void renderKeybinds(DrawContext context, MinecraftClient client, boolean preview) {
        List<String> lines = KeybindManager.BINDINGS.stream().filter(binding -> {
            Module module = KeybindManager.findModule(binding.module);
            return module != null && module.enabled;
        }).map(binding -> binding.module + " [" + binding.combinationName() + "]").toList();
        if (lines.isEmpty() && preview) lines = List.of("Keybind HUD");
        drawLines(context, "KeybindHUD", Config.getHudSettings("KeybindHUD"), lines,
                preview);
    }

    private static void renderNotifications(DrawContext context, MinecraftClient client, boolean preview) {
        List<NotificationManager.Notice> notices = NotificationManager.current();
        List<String> lines = notices.stream().map(NotificationManager.Notice::text).toList();
        if (lines.isEmpty() && preview) lines = List.of("Notifications");
        drawLines(context, "Notifications", Config.getHudSettings("Notifications"), lines,
                preview);
    }

    private static void drawLines(DrawContext context, String id, Config.HudSettings settings,
                                  List<String> lines, boolean preview) {
        if (lines.isEmpty()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        float scale = settings.scale * settings.textSize / 11f;
        int textWidth = lines.stream().mapToInt(line ->
                FontManager.textWidth(client, line, FontManager.Scope.HUD)).max().orElse(0);
        int drawX = settings.x < 0 ? client.getWindow().getScaledWidth() - textWidth - 8 : settings.x;
        int drawY = settings.y;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(drawX, drawY);
        context.getMatrices().scale(scale, scale);
        boolean background = id.equals("EffectsHUD") ? Config.effectsHudBackground : settings.background;
        float opacity = settings.opacity;
        if (!preview && settings.animation.equals("Fade"))
            opacity *= 0.65f + 0.35f * (0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 400.0));
        if (!preview && settings.animation.equals("Slide"))
            context.getMatrices().translate(3f * (float) Math.sin(System.currentTimeMillis() / 600.0), 0);
        if (background && !lines.isEmpty()) {
            int backgroundTop = withOpacity(settings.color, opacity * 0.28f);
            int backgroundBottom = withOpacity(settings.secondaryColor, opacity * 0.28f);
            fillStyled(context, 0, 0, textWidth + 8, lines.size() * 10 + 2,
                    backgroundTop, backgroundBottom, settings.gradient, settings.rounded);
        }
        for (int i = 0; i < lines.size(); i++)
            FontManager.drawTextWithShadow(context, lines.get(i), 4, 2 + i * 10,
                    withOpacity(settings.color, opacity), FontManager.Scope.HUD);
        if (preview) context.fill(-2, -2, textWidth + 10, lines.size() * 10 + 4, 0x3377FF77);
        context.getMatrices().popMatrix();
    }

    private static int withOpacity(int color, float opacity) {
        int alpha = Math.round(((color >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, opacity)));
        return alpha << 24 | (color & 0x00FFFFFF);
    }

    private static void fillStyled(DrawContext context, int x, int y, int width, int height,
                                   int topColor, int bottomColor, boolean gradient, boolean rounded) {
        if (!rounded) {
            if (gradient) context.fillGradient(x, y, x + width, y + height, topColor, bottomColor);
            else context.fill(x, y, x + width, y + height, topColor);
            return;
        }
        int radius = Math.min(5, Math.min(width / 2, height / 2));
        for (int row = 0; row < height; row++) {
            int edgeDepth = Math.min(row, height - 1 - row);
            int inset = edgeDepth >= radius ? 0 : (int) Math.ceil(radius
                    - Math.sqrt(Math.max(0, radius * radius - (radius - edgeDepth) * (radius - edgeDepth))));
            int color = gradient ? blend(topColor, bottomColor, height <= 1 ? 0 : row / (float) (height - 1))
                    : topColor;
            context.fill(x + inset, y + row, x + width - inset, y + row + 1, color);
        }
    }

    private static int blend(int from, int to, float amount) {
        int a = Math.round(((from >>> 24) & 0xFF) * (1 - amount) + ((to >>> 24) & 0xFF) * amount);
        int r = Math.round(((from >>> 16) & 0xFF) * (1 - amount) + ((to >>> 16) & 0xFF) * amount);
        int g = Math.round(((from >>> 8) & 0xFF) * (1 - amount) + ((to >>> 8) & 0xFF) * amount);
        int b = Math.round((from & 0xFF) * (1 - amount) + (to & 0xFF) * amount);
        return a << 24 | r << 16 | g << 8 | b;
    }

    private static int countItem(PlayerEntity player, net.minecraft.item.Item item) {
        int count = 0;
        for (ItemStack stack : player.getInventory().getMainStacks())
            if (stack.isOf(item)) count += stack.getCount();
        if (player.getOffHandStack().isOf(item)) count += player.getOffHandStack().getCount();
        return count;
    }

    private static int lowestArmorDurability(PlayerEntity player) {
        int lowest = 101;
        for (EquipmentSlot equipmentSlot : List.of(EquipmentSlot.FEET, EquipmentSlot.LEGS,
                EquipmentSlot.CHEST, EquipmentSlot.HEAD)) {
            ItemStack stack = player.getEquippedStack(equipmentSlot);
            if (!stack.isEmpty() && stack.isDamageable())
                lowest = Math.min(lowest, Math.max(0,
                        100 - Math.round(stack.getDamage() * 100f / stack.getMaxDamage())));
        }
        return lowest == 101 ? -1 : lowest;
    }

    private static String keyState(boolean pressed, String key) {
        return pressed ? "[" + key + "]" : " " + key + " ";
    }
}
