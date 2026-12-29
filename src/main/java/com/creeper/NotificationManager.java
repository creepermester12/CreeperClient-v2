package com.creeper;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public final class NotificationManager {
    public record Notice(String text, int color, long createdAt) {}
    private static final ArrayDeque<Notice> notices = new ArrayDeque<>();

    private NotificationManager() {}

    public static void add(String text, int color) {
        if (!Module.NOTIFICATIONS.enabled) return;
        notices.addLast(new Notice(text, color, System.currentTimeMillis()));
        while (notices.size() > 5) notices.removeFirst();
    }

    public static List<Notice> current() {
        long now = System.currentTimeMillis();
        notices.removeIf(notice -> now - notice.createdAt() > 3500);
        return new ArrayList<>(notices);
    }

    public static void clear() {
        notices.clear();
    }
}
