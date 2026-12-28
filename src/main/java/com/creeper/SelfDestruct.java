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
import java.util.UUID;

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
                Files.delete(jar);
                notify(mc, "CreeperClient disabled and its jar was removed.");
            } catch (IOException locked) {
                scheduleRemoval(jar);
                notify(mc, "CreeperClient disabled. A visible removal window will delete its jar after Minecraft closes.");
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

    private static void scheduleRemoval(Path jar) throws IOException {
        String target = jar.toString().replace("%", "%%");
        Path script = FabricLoader.getInstance().getConfigDir()
                .resolve("creeperclient-remove-" + UUID.randomUUID() + ".cmd");
        String body = "@echo off\r\n"
                + "echo CreeperClient removal is waiting for Minecraft to close.\r\n"
                + "set attempts=0\r\n"
                + ":retry\r\n"
                + "del /f /q \"" + target + "\" >nul 2>&1\r\n"
                + "if not exist \"" + target + "\" goto success\r\n"
                + "set /a attempts+=1\r\n"
                + "if %attempts% GEQ 30 goto failure\r\n"
                + "timeout /t 2 /nobreak >nul\r\n"
                + "goto retry\r\n"
                + ":success\r\n"
                + "echo CreeperClient jar removed. You must reinstall it and relaunch Minecraft to use it again.\r\n"
                + "del \"%~f0\"\r\n"
                + "exit /b 0\r\n";
        body += ":failure\r\n"
                + "echo Could not remove the CreeperClient jar. Close Minecraft and remove it manually from the mods folder.\r\n"
                + "pause\r\n";
        Files.writeString(script, body);
        String command = "start \"CreeperClient removal\" cmd.exe /k \"" + script + "\"";
        new ProcessBuilder("cmd.exe", "/c", command).start();
    }

    private static void notify(MinecraftClient mc, String message) {
        Creeper.LOGGER.info(message);
        if (mc.player != null) mc.player.sendMessage(Text.literal(message), false);
    }
}
