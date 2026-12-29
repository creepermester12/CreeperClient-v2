package com.creeper;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

public final class FontManager {
    public enum Scope { GUI, HUD }

    private static final int CELL_SIZE = 32;
    private static final int COLUMNS = 16;
    private static final int ROWS = 6;
    private static final int ATLAS_WIDTH = CELL_SIZE * COLUMNS;
    private static final int ATLAS_HEIGHT = CELL_SIZE * ROWS;
    private static final int FONT_RENDER_SIZE = 24;
    private static final long MAX_FONT_BYTES = 32L * 1024 * 1024;
    private static final Path FONT_DIRECTORY = net.fabricmc.loader.api.FabricLoader.getInstance()
            .getConfigDir().resolve("creeperclient-fonts");
    private static final State GUI = new State(Creeper.id("font/gui"));
    private static final State HUD = new State(Creeper.id("font/hud"));

    private FontManager() {}

    private static final class State {
        final Identifier texture;
        String loadedPath;
        Font font;
        int[] advances;
        boolean atlasReady;

        State(Identifier texture) {
            this.texture = texture;
        }
    }

    public static void initialize() {
        loadSaved(Scope.GUI);
        loadSaved(Scope.HUD);
    }

    private static State state(Scope scope) {
        return scope == Scope.GUI ? GUI : HUD;
    }

    private static String configuredPath(Scope scope) {
        return scope == Scope.GUI ? Config.guiFontPath : Config.hudFontPath;
    }

    private static int configuredSize(Scope scope) {
        return scope == Scope.GUI ? Config.guiFontSize : Config.hudFontSize;
    }

    public static int size(Scope scope) {
        return configuredSize(scope);
    }

    public static boolean usesCustomFont(Scope scope) {
        return !configuredPath(scope).isBlank();
    }

    public static String loadFromFile(Scope scope, String selectedPath) throws IOException, FontFormatException {
        if (selectedPath == null || selectedPath.isBlank())
            throw new IllegalArgumentException("Enter a local .ttf or .otf font file path.");
        Path source = Path.of(selectedPath.trim()).toAbsolutePath().normalize();
        if (!Files.isRegularFile(source))
            throw new IOException("Font file does not exist or is not a regular file.");
        long size = Files.size(source);
        if (size <= 0 || size > MAX_FONT_BYTES)
            throw new IOException("Font file must be between 1 byte and 32 MB.");
        String extension = extension(source);
        if (!extension.equals("ttf") && !extension.equals("otf"))
            throw new IOException("Only TTF and OTF font files are supported.");

        Font parsed = parseFont(source);
        String hash = sha256(source);
        Files.createDirectories(FONT_DIRECTORY);
        Path stored = FONT_DIRECTORY.resolve(scope.name().toLowerCase(Locale.ROOT) + "-" + hash + "." + extension);
        if (!Files.exists(stored)) Files.copy(source, stored);
        String previousPath = configuredPath(scope);
        activate(scope, stored, parsed);
        try {
            Config.saveOrThrow();
        } catch (IOException e) {
            setConfiguredPath(scope, previousPath);
            throw e;
        }
        return stored.toString();
    }

    public static void useDefault(Scope scope) throws IOException {
        String previousPath = configuredPath(scope);
        setConfiguredPath(scope, "");
        State state = state(scope);
        state.loadedPath = "";
        state.font = null;
        state.advances = null;
        state.atlasReady = false;
        try {
            Config.saveOrThrow();
        } catch (IOException e) {
            setConfiguredPath(scope, previousPath);
            state.loadedPath = null;
            throw e;
        }
    }

    public static void adjustSize(Scope scope, int delta) throws IOException {
        int previous = configuredSize(scope);
        int size = Math.max(8, Math.min(32, previous + delta));
        if (scope == Scope.GUI) Config.guiFontSize = size;
        else Config.hudFontSize = size;
        try {
            Config.saveOrThrow();
        } catch (IOException e) {
            if (scope == Scope.GUI) Config.guiFontSize = previous;
            else Config.hudFontSize = previous;
            throw e;
        }
    }

    private static void loadSaved(Scope scope) {
        String path = configuredPath(scope);
        if (path == null || path.isBlank()) return;
        try {
            Path file = Path.of(path).toAbsolutePath().normalize();
            activate(scope, file, parseFont(file));
        } catch (IOException | FontFormatException | IllegalArgumentException e) {
            Creeper.LOGGER.warn("Could not load saved {} font; using the Minecraft font.", scope, e);
            State state = state(scope);
            state.loadedPath = path;
            state.font = null;
            state.advances = null;
            state.atlasReady = false;
        }
    }

    private static void activate(Scope scope, Path file, Font font) {
        State state = state(scope);
        state.loadedPath = file.toString();
        state.font = font.deriveFont((float) FONT_RENDER_SIZE);
        state.advances = null;
        state.atlasReady = false;
        setConfiguredPath(scope, file.toString());
    }

    private static void setConfiguredPath(Scope scope, String path) {
        if (scope == Scope.GUI) Config.guiFontPath = path;
        else Config.hudFontPath = path;
    }

    private static Font parseFont(Path file) throws IOException, FontFormatException {
        if (!Files.isRegularFile(file) || Files.size(file) <= 0 || Files.size(file) > MAX_FONT_BYTES)
            throw new IOException("Font file is missing, empty, or larger than 32 MB.");
        String extension = extension(file);
        if (!extension.equals("ttf") && !extension.equals("otf"))
            throw new IOException("Only TTF and OTF font files are supported.");
        try (InputStream input = Files.newInputStream(file)) {
            return Font.createFont(Font.TRUETYPE_FONT, input);
        }
    }

    private static String extension(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String sha256(Path file) throws IOException {
        try {
            return java.util.HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable.", e);
        }
    }

    public static int textWidth(MinecraftClient client, String text, Scope scope) {
        State state = readyState(client, scope);
        if (state == null) return client.textRenderer.getWidth(text);
        int width = 0;
        for (int i = 0; i < text.length(); i++) {
            int index = glyphIndex(text.charAt(i));
            width += Math.max(1, Math.round(state.advances[index] * configuredSize(scope)
                    / (float) FONT_RENDER_SIZE));
        }
        return width;
    }

    public static void drawTextWithShadow(DrawContext context, String text, int x, int y, int color,
                                          Scope scope) {
        MinecraftClient client = MinecraftClient.getInstance();
        State state = readyState(client, scope);
        if (state == null) {
            context.drawTextWithShadow(client.textRenderer, text, x, y, color);
            return;
        }
        int cursorX = x;
        float scale = configuredSize(scope) / (float) FONT_RENDER_SIZE;
        int alpha = (color >>> 24) & 0xFF;
        int shadow = (Math.round(alpha * 0.4f) << 24);
        for (int i = 0; i < text.length(); i++) {
            int index = glyphIndex(text.charAt(i));
            int advance = state.advances[index];
            if (text.charAt(i) != ' ') {
                int sourceX = index % COLUMNS * CELL_SIZE;
                int sourceY = index / COLUMNS * CELL_SIZE + 2;
                int drawWidth = Math.max(1, Math.round(advance * scale));
                int drawHeight = Math.max(1, Math.round(28 * scale));
                int sourceWidth = Math.min(CELL_SIZE, advance + 2);
                drawGlyph(context, state.texture, sourceX, sourceY, cursorX + 1, y + 1,
                        drawWidth, drawHeight, sourceWidth, shadow);
                drawGlyph(context, state.texture, sourceX, sourceY, cursorX, y,
                        drawWidth, drawHeight, sourceWidth, color);
            }
            cursorX += Math.max(1, Math.round(advance * scale));
        }
    }

    private static void drawGlyph(DrawContext context, Identifier texture, int sourceX, int sourceY,
                                  int x, int y, int width, int height, int sourceWidth, int color) {
        context.drawTexture(RenderPipelines.GUI_TEXTURED, texture, x, y,
                sourceX, sourceY, width, height, sourceWidth, 28,
                ATLAS_WIDTH, ATLAS_HEIGHT, color);
    }

    private static int glyphIndex(char value) {
        return value >= 32 && value <= 126 ? value - 32 : '?' - 32;
    }

    private static State readyState(MinecraftClient client, Scope scope) {
        State state = state(scope);
        String path = configuredPath(scope);
        if (path == null || path.isBlank()) return null;
        if (!path.equals(state.loadedPath)) {
            try {
                Path file = Path.of(path).toAbsolutePath().normalize();
                activate(scope, file, parseFont(file));
            } catch (IOException | FontFormatException | IllegalArgumentException e) {
                state.loadedPath = path;
                state.font = null;
                state.advances = null;
                state.atlasReady = false;
                Creeper.LOGGER.warn("Could not reload {} font; using the Minecraft font.", scope, e);
                return null;
            }
        }
        if (state.font == null) return null;
        if (!state.atlasReady) {
            NativeImage image = null;
            try {
                image = createAtlas(state);
                client.getTextureManager().destroyTexture(state.texture);
                client.getTextureManager().registerTexture(state.texture,
                        new NativeImageBackedTexture(() -> "CreeperClient " + scope + " font", image));
                state.atlasReady = true;
            } catch (RuntimeException e) {
                if (image != null) image.close();
                state.font = null;
                state.advances = null;
                Creeper.LOGGER.warn("Could not create {} font texture; using the Minecraft font.", scope, e);
                return null;
            }
        }
        return state;
    }

    private static NativeImage createAtlas(State state) {
        BufferedImage buffered = new BufferedImage(ATLAS_WIDTH, ATLAS_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = buffered.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setFont(state.font);
            graphics.setColor(java.awt.Color.WHITE);
            var metrics = graphics.getFontMetrics();
            state.advances = new int[95];
            for (int index = 0; index < state.advances.length; index++) {
                char character = (char) (index + 32);
                int x = index % COLUMNS * CELL_SIZE;
                int y = index / COLUMNS * CELL_SIZE;
                state.advances[index] = Math.max(1, Math.min(CELL_SIZE, metrics.charWidth(character)));
                if (character != ' ') graphics.drawString(String.valueOf(character), x + 1, y + metrics.getAscent());
            }
        } finally {
            graphics.dispose();
        }
        NativeImage image = new NativeImage(NativeImage.Format.RGBA, ATLAS_WIDTH, ATLAS_HEIGHT, false);
        for (int y = 0; y < ATLAS_HEIGHT; y++)
            for (int x = 0; x < ATLAS_WIDTH; x++)
                image.setColorArgb(x, y, buffered.getRGB(x, y));
        return image;
    }

    public static void close(MinecraftClient client) {
        client.getTextureManager().destroyTexture(GUI.texture);
        client.getTextureManager().destroyTexture(HUD.texture);
        GUI.atlasReady = false;
        HUD.atlasReady = false;
    }
}
