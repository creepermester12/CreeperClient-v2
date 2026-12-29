package com.creeper;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;

public final class SelfDestruct {
    private SelfDestruct() {}

    public static void execute(MinecraftClient mc) {
        for (Module module : Module.ALL) {
            if (module == Module.FREECAM && module.enabled) Freecam.set(false);
            if (module == Module.FULLBRIGHT && module.enabled) CreeperClient.clearNightVision();
            module.enabled = false;
        }
        Esp.reset();
        Config.save();
        mc.setScreen(null);

        try {
            Path jar = ownModJar();
            if (jar == null) {
                notify(mc, "CreeperClient disabled. Its own mod jar was not found in the mods folder; remove it manually.");
                return;
            }
            try {
                Files.deleteIfExists(jar);
                notify(mc, "CreeperClient disabled and its jar was removed immediately.");
            } catch (IOException | SecurityException locked) {
                notify(mc, "CreeperClient is disabled immediately, but Windows has the loaded jar locked. No terminal or background waiter was started; remove the jar from the mods folder after closing Minecraft.");
            }
        } catch (IOException | SecurityException e) {
            Creeper.LOGGER.error("CreeperClient was disabled, but its jar could not be removed", e);
            notify(mc, "CreeperClient disabled, but jar removal failed: " + e.getMessage());
        }
    }

    private static Path ownModJar() throws IOException {
        var container = FabricLoader.getInstance().getModContainer(Creeper.MOD_ID);
        if (container.isEmpty()) return null;
        Path mods = FabricLoader.getInstance().getGameDir().resolve("mods").toAbsolutePath().normalize();
        for (Path origin : container.get().getOrigin().getPaths()) {
            Path candidate = origin.toAbsolutePath().normalize();
            if (candidate.getFileName() == null || candidate.getParent() == null) continue;
            String fileName = candidate.getFileName().toString().toLowerCase(Locale.ROOT);
            if (candidate.getParent().equals(mods) && fileName.startsWith("creeper")
                    && fileName.endsWith(".jar") && Files.isRegularFile(candidate, LinkOption.NOFOLLOW_LINKS)
                    && !Files.isSymbolicLink(candidate)) return candidate;
        }
        return null;
    }

    private static void notify(MinecraftClient mc, String message) {
        Creeper.LOGGER.info(message);
        if (mc.player != null) mc.player.sendMessage(Text.literal(message), false);
    }
}
