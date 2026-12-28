package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.network.PlayerListEntry;

import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

public final class FriendsManager {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final Map<String, Friend> FRIENDS_BY_NAME = new LinkedHashMap<>();
    private static final Map<UUID, Friend> FRIENDS_BY_ID = new HashMap<>();
    private static int identityRefreshTicks;
    private static int revision;
    private static boolean identityDirty;

    public enum OnlineStatus { ONLINE, OFFLINE, UNKNOWN }

    public static final class Friend {
        public String username;
        public String uuid;

        public Friend() {}

        private Friend(String username, String uuid) {
            this.username = username;
            this.uuid = uuid;
        }

        private Friend copy() {
            return new Friend(username, uuid);
        }
    }

    private FriendsManager() {}

    public static boolean isValidUsername(String username) {
        return username != null && USERNAME_PATTERN.matcher(username.trim()).matches();
    }

    public static List<Friend> list() {
        return FRIENDS_BY_NAME.values().stream().map(Friend::copy).toList();
    }

    public static int size() {
        return FRIENDS_BY_NAME.size();
    }

    public static int revision() {
        return revision;
    }

    public static boolean add(String username) throws IOException {
        String name = username == null ? "" : username.trim();
        if (!isValidUsername(name)) throw new IllegalArgumentException("Minecraft usernames must be 3-16 letters, numbers, or underscores.");
        String key = key(name);
        if (FRIENDS_BY_NAME.containsKey(key)) return false;

        Friend friend = new Friend(name, onlineUuid(name));
        FRIENDS_BY_NAME.put(key, friend);
        indexUuid(friend);
        revision++;
        try {
            Config.saveOrThrow();
            identityDirty = false;
        } catch (IOException e) {
            FRIENDS_BY_NAME.remove(key);
            rebuildUuidIndex();
            revision++;
            throw e;
        }
        return true;
    }

    public static boolean remove(String username) throws IOException {
        Map<String, Friend> previous = new LinkedHashMap<>(FRIENDS_BY_NAME);
        Friend removed = FRIENDS_BY_NAME.remove(key(username));
        if (removed == null) return false;
        rebuildUuidIndex();
        revision++;
        try {
            Config.saveOrThrow();
            identityDirty = false;
        } catch (IOException e) {
            FRIENDS_BY_NAME.clear();
            FRIENDS_BY_NAME.putAll(previous);
            rebuildUuidIndex();
            revision++;
            throw e;
        }
        return true;
    }

    public static boolean clear() throws IOException {
        if (FRIENDS_BY_NAME.isEmpty()) return false;
        Map<String, Friend> previous = new LinkedHashMap<>(FRIENDS_BY_NAME);
        FRIENDS_BY_NAME.clear();
        FRIENDS_BY_ID.clear();
        revision++;
        try {
            Config.saveOrThrow();
            identityDirty = false;
        } catch (IOException e) {
            FRIENDS_BY_NAME.putAll(previous);
            rebuildUuidIndex();
            revision++;
            throw e;
        }
        return true;
    }

    public static boolean isFriend(PlayerEntity player) {
        if (player == null) return false;
        UUID id = player.getUuid();
        if (FRIENDS_BY_ID.containsKey(id)) return true;

        String profileName = player.getGameProfile().name();
        Friend friend = FRIENDS_BY_NAME.get(key(profileName));
        if (friend == null || (friend.uuid != null && !friend.uuid.equals(id.toString()))) return false;
        if (friend.uuid == null) {
            friend.uuid = id.toString();
            FRIENDS_BY_ID.put(id, friend);
            identityDirty = true;
            revision++;
        }
        return true;
    }

    public static OnlineStatus onlineStatus(Friend friend) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (friend == null || client.getNetworkHandler() == null) return OnlineStatus.UNKNOWN;
        UUID id = parseUuid(friend.uuid);
        String usernameKey = key(friend.username);
        for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
            var profile = entry.getProfile();
            if (id != null ? id.equals(profile.id()) : usernameKey.equals(key(profile.name())))
                return OnlineStatus.ONLINE;
        }
        return OnlineStatus.OFFLINE;
    }

    public static void replaceFromConfig(Collection<Friend> saved) {
        FRIENDS_BY_NAME.clear();
        FRIENDS_BY_ID.clear();
        if (saved != null) {
            for (Friend entry : saved) {
                if (entry == null || !isValidUsername(entry.username)) continue;
                String name = entry.username.trim();
                String key = key(name);
                Friend existing = FRIENDS_BY_NAME.get(key);
                String uuid = parseUuid(entry.uuid) == null ? null : UUID.fromString(entry.uuid).toString();
                if (existing == null) FRIENDS_BY_NAME.put(key, new Friend(name, uuid));
                else if (existing.uuid == null && uuid != null) existing.uuid = uuid;
            }
        }
        rebuildUuidIndex();
        identityRefreshTicks = 0;
        identityDirty = false;
        revision++;
    }

    public static void tick(MinecraftClient client) {
        if (++identityRefreshTicks < 40) return;
        identityRefreshTicks = 0;
        if (client.getNetworkHandler() != null) {
            for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
                var profile = entry.getProfile();
                Friend friend = FRIENDS_BY_NAME.get(key(profile.name()));
                if (friend != null && friend.uuid == null && profile.id() != null) {
                    friend.uuid = profile.id().toString();
                    FRIENDS_BY_ID.put(profile.id(), friend);
                    identityDirty = true;
                    revision++;
                }
            }
        }
        if (identityDirty) {
            try {
                Config.saveOrThrow();
                identityDirty = false;
            } catch (IOException e) {
                Creeper.LOGGER.warn("Could not persist resolved friend identities", e);
            }
        }
    }

    private static String onlineUuid(String username) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getNetworkHandler() == null) return null;
        String wanted = key(username);
        for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
            var profile = entry.getProfile();
            if (wanted.equals(key(profile.name())) && profile.id() != null)
                return profile.id().toString();
        }
        return null;
    }

    private static void indexUuid(Friend friend) {
        UUID id = parseUuid(friend.uuid);
        if (id != null) FRIENDS_BY_ID.put(id, friend);
    }

    private static void rebuildUuidIndex() {
        FRIENDS_BY_ID.clear();
        FRIENDS_BY_NAME.values().forEach(FriendsManager::indexUuid);
    }

    private static UUID parseUuid(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String key(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }
}
