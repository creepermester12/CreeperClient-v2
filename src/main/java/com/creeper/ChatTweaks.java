package com.creeper;

import net.minecraft.client.MinecraftClient;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class ChatTweaks {
    private static final Map<String, Long> recentMessages = new LinkedHashMap<>();
    private static long lastAutoGg;

    private ChatTweaks() {}

    public static boolean process(String message) {
        MinecraftClient client = MinecraftClient.getInstance();
        long now = System.currentTimeMillis();
        String trigger = Config.autoGgPhrase.trim();
        if (Module.AUTOGG.enabled && !trigger.isEmpty() && !client.isInSingleplayer()
                && client.getNetworkHandler() != null
                && message.toLowerCase(Locale.ROOT).contains(trigger.toLowerCase(Locale.ROOT))
                && now - lastAutoGg >= 10_000) {
            client.getNetworkHandler().sendChatMessage(Config.autoGgMessage);
            lastAutoGg = now;
        }

        if (!Module.CHATTWEAKS.enabled) return false;
        recentMessages.entrySet().removeIf(entry -> now - entry.getValue() > 3_000);
        Long previous = recentMessages.put(message, now);
        while (recentMessages.size() > 64)
            recentMessages.remove(recentMessages.keySet().iterator().next());
        return previous != null && now - previous <= 3_000;
    }
}
