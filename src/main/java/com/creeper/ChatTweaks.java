package com.creeper;

import net.minecraft.client.MinecraftClient;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ChatTweaks {
    private static final Map<String, Long> recentMessages = new LinkedHashMap<>();
    private ChatTweaks() {}

    public static boolean process(String message) {
        long now = System.currentTimeMillis();
        if (!Module.CHATTWEAKS.enabled) return false;
        recentMessages.entrySet().removeIf(entry -> now - entry.getValue() > 3_000);
        Long previous = recentMessages.put(message, now);
        while (recentMessages.size() > 64)
            recentMessages.remove(recentMessages.keySet().iterator().next());
        return previous != null && now - previous <= 3_000;
    }
}
