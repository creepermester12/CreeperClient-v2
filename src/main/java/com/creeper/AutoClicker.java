package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.registry.Registries;
import net.minecraft.util.hit.HitResult;
import org.lwjgl.glfw.GLFW;

import java.util.Random;

/**
 * Queues presses on the vanilla attack/use keys at the start of a tick. Minecraft then handles
 * them like real clicks, so cooldowns and the other modules' attack hooks still apply.
 */
final class AutoClicker {
    private static final ClickScheduler LEFT = new ClickScheduler(), RIGHT = new ClickScheduler();
    private static final Random RANDOM = new Random();

    private AutoClicker() {}

    static void reset() {
        LEFT.reset();
        RIGHT.reset();
    }

    static void tick(MinecraftClient mc) {
        if (!Module.AUTOCLICKER.enabled || mc.player == null || mc.world == null) {
            reset();
            return;
        }
        AutoClickerSettings s = Config.autoClicker;
        long window = mc.getWindow().getHandle();
        boolean screen = mc.currentScreen != null || mc.getOverlay() != null || Module.FREECAM.enabled
                || !mc.player.isAlive() || mc.player.isSpectator();
        boolean focused = mc.isWindowFocused();
        boolean holdDown = s.holdMouse >= 0
                ? GLFW.glfwGetMouseButton(window, s.holdMouse) == GLFW.GLFW_PRESS
                : s.holdKey >= 0 && GLFW.glfwGetKey(window, s.holdKey) == GLFW.GLFW_PRESS;
        long now = System.nanoTime();

        boolean left = ClickScheduler.allowed(s, true, true, screen, focused, holdDown, s.left,
                GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS)
                // leave block mining alone: repeated clicks would restart it
                && (mc.crosshairTarget == null || mc.crosshairTarget.getType() != HitResult.Type.BLOCK)
                && (!s.weaponsOnly || holdingWeapon(mc));
        press(mc.options.attackKey, LEFT, left, now, s);

        boolean right = ClickScheduler.allowed(s, true, true, screen, focused, holdDown, s.right,
                GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS);
        press(mc.options.useKey, RIGHT, right, now, s);
    }

    private static void press(KeyBinding key, ClickScheduler scheduler, boolean active, long now,
                              AutoClickerSettings s) {
        if (!active || key.isUnbound()) {
            scheduler.reset();
            return;
        }
        int clicks = scheduler.due(now, s, RANDOM);
        if (clicks == 0) return;
        InputUtil.Key bound = InputUtil.fromTranslationKey(key.getBoundKeyTranslationKey());
        for (int i = 0; i < clicks; i++) KeyBinding.onKeyPressed(bound);
    }

    private static boolean holdingWeapon(MinecraftClient mc) {
        String path = Registries.ITEM.getId(mc.player.getMainHandStack().getItem()).getPath();
        return path.endsWith("_sword") || path.endsWith("_axe") || path.endsWith("_spear")
                || path.equals("mace") || path.equals("trident");
    }
}
