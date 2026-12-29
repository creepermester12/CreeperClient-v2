package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class FriendsScreen extends Screen {
    private static final int ROW_HEIGHT = 23;
    private final Screen parent;
    private String usernameInput = "", searchInput = "", message = "";
    private boolean usernameFocused, searchFocused, clearArmed;
    private int scroll;
    private int cachedRevision = -1;
    private String cachedQuery = "";
    private List<FriendsManager.Friend> cachedFriends = List.of();
    private final Map<String, FriendsManager.OnlineStatus> statusCache = new HashMap<>();
    private long statusUpdatedAt;

    public FriendsScreen(Screen parent) {
        super(Text.literal("CreeperClient Friends"));
        this.parent = parent;
    }

    @Override public boolean shouldPause() { return false; }

    private int panelWidth() { return Math.min(420, width - 20); }
    private int panelHeight() { return Math.min(360, height - 20); }
    private int panelX() { return (width - panelWidth()) / 2; }
    private int panelY() { return (height - panelHeight()) / 2; }
    private int listTop() { return panelY() + 102; }
    private int listBottom() { return panelY() + panelHeight() - 58; }
    private int visibleRows() { return Math.max(1, (listBottom() - listTop()) / ROW_HEIGHT); }

    private void guiText(DrawContext context, String value, int x, int y, int color) {
        FontManager.drawTextWithShadow(context, value, x, y, color, FontManager.Scope.GUI);
    }

    private void button(DrawContext context, int mouseX, int mouseY, int x, int y,
                        int buttonWidth, String label, boolean armed) {
        boolean hover = inside(mouseX, mouseY, x, y, buttonWidth, 20);
        context.fill(x, y, x + buttonWidth, y + 20,
                armed ? 0xFF992222 : hover ? 0xFF347A39 : 0xCC222222);
        guiText(context, label, x + 5, y + 6, 0xFFFFFFFF);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xB0000000);
        int x = panelX(), y = panelY(), w = panelWidth(), h = panelHeight();
        context.fill(x - 1, y - 1, x + w + 1, y + h + 1, Config.guiAccentColor);
        context.fill(x, y, x + w, y + h, 0xE0141816);
        context.fill(x, y, x + w, y + 26, 0xFF263A2A);
        guiText(context, "Friends", x + 10, y + 8, Config.guiAccentColor);
        guiText(context, "Saved: " + FriendsManager.size(), x + w - 92, y + 8, 0xFFCCCCCC);

        int inputX = x + 12, inputY = y + 38, addX = x + w - 82;
        context.fill(inputX, inputY, addX - 8, inputY + 22,
                usernameFocused ? 0xFF24452B : 0xC0111111);
        String usernameText = usernameInput.isEmpty()
                ? (usernameFocused ? "_" : "Enter username") : usernameInput + (usernameFocused ? "_" : "");
        guiText(context, usernameText, inputX + 5, inputY + 7,
                usernameInput.isEmpty() ? 0xFF888888 : 0xFFFFFFFF);
        button(context, mouseX, mouseY, addX, inputY + 1, 70, "Add Friend", false);

        int searchY = y + 70;
        context.fill(inputX, searchY, x + w - 12, searchY + 22,
                searchFocused ? 0xFF24452B : 0xC0111111);
        guiText(context, "Search: " + searchInput + (searchFocused ? "_" : ""),
                inputX + 5, searchY + 7, 0xFFCCCCCC);

        List<FriendsManager.Friend> friends = filteredFriends();
        int maxScroll = Math.max(0, friends.size() - visibleRows());
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        refreshVisibleStatuses(friends);
        for (int row = 0; row < Math.min(visibleRows(), friends.size() - scroll); row++) {
            FriendsManager.Friend friend = friends.get(row + scroll);
            int rowY = listTop() + row * ROW_HEIGHT;
            context.fill(inputX, rowY, x + w - 12, rowY + ROW_HEIGHT - 2, 0xAA222222);
            guiText(context, friend.username, inputX + 7, rowY + 6, 0xFF6BFF75);
            FriendsManager.OnlineStatus status = statusCache.getOrDefault(
                    friend.username.toLowerCase(Locale.ROOT), FriendsManager.OnlineStatus.UNKNOWN);
            int statusColor = switch (status) {
                case ONLINE -> 0xFF55FF77;
                case OFFLINE -> 0xFFAAAAAA;
                case UNKNOWN -> 0xFFFFCC66;
            };
            String statusText = switch (status) {
                case ONLINE -> "Online";
                case OFFLINE -> "Offline";
                case UNKNOWN -> "Unknown";
            };
            guiText(context, statusText, x + w - 139, rowY + 6, statusColor);
            button(context, mouseX, mouseY, x + w - 82, rowY + 1, 70, "Remove", false);
        }
        if (friends.isEmpty())
            guiText(context, searchInput.isEmpty() ? "No saved friends yet." : "No matching friends.",
                    inputX + 4, listTop() + 8, 0xFFAAAAAA);

        if (!message.isEmpty())
            guiText(context, message, inputX, y + h - 48,
                    message.startsWith("Error") ? 0xFFFF7777 : 0xFFAAAAAA);
        button(context, mouseX, mouseY, inputX, y + h - 28, 104,
                clearArmed ? "Confirm clear?" : "Clear all", clearArmed);
        button(context, mouseX, mouseY, x + w - 82, y + h - 28, 70, "Back", false);
    }

    private List<FriendsManager.Friend> filteredFriends() {
        String query = searchInput.toLowerCase(Locale.ROOT);
        int currentRevision = FriendsManager.revision();
        if (cachedRevision != currentRevision || !cachedQuery.equals(query)) {
            cachedFriends = FriendsManager.list().stream()
                    .filter(friend -> friend.username.toLowerCase(Locale.ROOT).contains(query))
                    .toList();
            cachedQuery = query;
            cachedRevision = currentRevision;
            statusCache.clear();
            statusUpdatedAt = 0;
        }
        return cachedFriends;
    }

    private void refreshVisibleStatuses(List<FriendsManager.Friend> friends) {
        long now = System.currentTimeMillis();
        if (now - statusUpdatedAt < 1000) return;
        statusCache.clear();
        int end = Math.min(friends.size(), scroll + visibleRows());
        for (int i = scroll; i < end; i++) {
            FriendsManager.Friend friend = friends.get(i);
            statusCache.put(friend.username.toLowerCase(Locale.ROOT), FriendsManager.onlineStatus(friend));
        }
        statusUpdatedAt = now;
    }

    private void addFriend() {
        try {
            if (!FriendsManager.add(usernameInput)) {
                message = "That username is already in your friends list.";
                return;
            }
            message = "Added " + usernameInput.trim() + ".";
            usernameInput = "";
            clearArmed = false;
            scroll = 0;
        } catch (IllegalArgumentException | IOException e) {
            message = "Error: " + e.getMessage();
            Creeper.LOGGER.warn("Could not add friend from GUI", e);
        }
    }

    private void removeFriend(String username) {
        try {
            if (FriendsManager.remove(username)) message = "Removed " + username + ".";
            else message = "That friend is no longer in the list.";
            clearArmed = false;
        } catch (IOException e) {
            message = "Error: could not save friend removal.";
            Creeper.LOGGER.warn("Could not remove friend from GUI", e);
        }
    }

    private void clearFriends() {
        if (!clearArmed) {
            clearArmed = true;
            message = "Click again to remove every saved friend.";
            return;
        }
        try {
            if (FriendsManager.clear()) message = "Removed all friends.";
            else message = "There are no saved friends to remove.";
            scroll = 0;
        } catch (IOException e) {
            message = "Error: could not save friend list.";
            Creeper.LOGGER.warn("Could not clear friends from GUI", e);
        } finally {
            clearArmed = false;
        }
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int mx = (int) click.x(), my = (int) click.y();
        int x = panelX(), y = panelY(), w = panelWidth(), h = panelHeight();
        int inputX = x + 12, inputY = y + 38, addX = x + w - 82;
        int searchY = y + 70;
        if (inside(mx, my, x + w - 82, y + h - 28, 70, 20)) {
            close();
            return true;
        }
        if (inside(mx, my, inputX, inputY, addX - inputX - 8, 22)) {
            usernameFocused = true;
            searchFocused = false;
            clearArmed = false;
            return true;
        }
        if (inside(mx, my, addX, inputY, 70, 22)) {
            usernameFocused = searchFocused = false;
            addFriend();
            return true;
        }
        if (inside(mx, my, inputX, searchY, w - 24, 22)) {
            searchFocused = true;
            usernameFocused = false;
            clearArmed = false;
            return true;
        }
        if (inside(mx, my, inputX, y + h - 28, 104, 20)) {
            usernameFocused = searchFocused = false;
            clearFriends();
            return true;
        }
        List<FriendsManager.Friend> friends = filteredFriends();
        for (int row = 0; row < Math.min(visibleRows(), friends.size() - scroll); row++) {
            int rowY = listTop() + row * ROW_HEIGHT;
            if (inside(mx, my, x + w - 82, rowY, 70, ROW_HEIGHT - 2)) {
                removeFriend(friends.get(row + scroll).username);
                return true;
            }
        }
        usernameFocused = searchFocused = false;
        clearArmed = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (mouseX >= panelX() + 8 && mouseX < panelX() + panelWidth() - 8
                && mouseY >= listTop() && mouseY < listBottom()) {
            int maxScroll = Math.max(0, filteredFriends().size() - visibleRows());
            scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.signum(vertical) * 2));
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (usernameFocused || searchFocused) {
            String value = usernameFocused ? usernameInput : searchInput;
            if (key == GLFW.GLFW_KEY_BACKSPACE && !value.isEmpty()) {
                value = value.substring(0, value.offsetByCodePoints(value.length(), -1));
                if (usernameFocused) usernameInput = value; else searchInput = value;
                scroll = 0;
            } else if (key == GLFW.GLFW_KEY_ENTER) {
                if (usernameFocused) addFriend();
                else searchFocused = false;
            } else if (key == GLFW.GLFW_KEY_ESCAPE) {
                usernameFocused = searchFocused = false;
            } else if (key == GLFW.GLFW_KEY_TAB) {
                usernameFocused = !usernameFocused;
                searchFocused = !searchFocused;
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        int codepoint = input.codepoint();
        if (Character.isISOControl(codepoint)) return false;
        if (usernameFocused) {
            if (usernameInput.length() < 16 && Character.toString(codepoint).matches("[A-Za-z0-9_]"))
                usernameInput += Character.toString(codepoint);
            return true;
        }
        if (searchFocused && searchInput.codePointCount(0, searchInput.length()) < 32) {
            searchInput += Character.toString(codepoint);
            scroll = 0;
            return true;
        }
        return false;
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }
}
