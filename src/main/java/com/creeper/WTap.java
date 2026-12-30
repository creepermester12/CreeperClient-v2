package com.creeper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.PlayerInput;

public final class WTap {
    private enum Phase { INACTIVE, RELEASE, REPRESS }

    private static Phase phase = Phase.INACTIVE;
    private static long phaseEndsAt;
    private static boolean wasSprinting;
    private static boolean physicalForwardHeld;

    private WTap() {}

    public static void onSuccessfulMeleeHit(MinecraftClient mc, ClientPlayerEntity player, Entity target) {
        if (!Module.WTAP.enabled || phase != Phase.INACTIVE || mc.currentScreen != null
                || mc.world == null || !(target instanceof LivingEntity living)
                || !living.isAlive() || living.isRemoved() || living == player
                || player.isSpectator() || player.isUsingItem()) return;
        if (Config.wTapOnlyWhileSprinting && !player.isSprinting()) return;
        if (Config.wTapRequireForwardMovement && !mc.options.forwardKey.isPressed()) return;

        wasSprinting = player.isSprinting();
        physicalForwardHeld = mc.options.forwardKey.isPressed();
        if (!physicalForwardHeld) return;
        phase = Phase.RELEASE;
        phaseEndsAt = System.nanoTime() + msToNanos(Config.wTapReleaseDelayMs);
    }

    public static PlayerInput applyInput(MinecraftClient mc, PlayerInput input) {
        if (!Module.WTAP.enabled || phase == Phase.INACTIVE || mc.player == null) return input;
        boolean nowPressed = mc.options.forwardKey.isPressed();
        if (!physicalForwardHeld) physicalForwardHeld = nowPressed;
        if (!nowPressed) {
            reset();
            return input;
        }

        long now = System.nanoTime();
        if (phase == Phase.RELEASE && now >= phaseEndsAt) {
            phase = Config.wTapRepressDelayMs > 0 ? Phase.REPRESS : Phase.INACTIVE;
            phaseEndsAt = now + msToNanos(Config.wTapRepressDelayMs);
            if (phase == Phase.INACTIVE) restoreSprint(mc);
        } else if (phase == Phase.REPRESS && now >= phaseEndsAt) {
            restoreSprint(mc);
            reset();
            return input;
        }

        if (phase == Phase.RELEASE || phase == Phase.REPRESS) {
            return new PlayerInput(false, input.backward(), input.left(), input.right(),
                    input.jump(), input.sneak(), input.sprint());
        }
        return input;
    }

    public static void tick(MinecraftClient mc) {
        if (!Module.WTAP.enabled || mc.player == null || mc.world == null
                || mc.currentScreen != null || mc.player.isDead()) {
            reset();
            return;
        }
        if (phase != Phase.INACTIVE && !mc.options.forwardKey.isPressed()) reset();
    }

    public static void reset() {
        phase = Phase.INACTIVE;
        phaseEndsAt = 0;
        wasSprinting = false;
        physicalForwardHeld = false;
    }

    private static void restoreSprint(MinecraftClient mc) {
        if (wasSprinting && mc.player != null && mc.options.forwardKey.isPressed())
            mc.player.setSprinting(true);
    }

    private static long msToNanos(int milliseconds) {
        return (long) milliseconds * 1_000_000L;
    }
}
