package com.creeper.mixin;

import com.creeper.Module;
import com.creeper.WTap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public class KeyboardInputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void freezeBody(CallbackInfo ci) {
        if (!Module.FREECAM.enabled) return;
        playerInput = PlayerInput.DEFAULT;
        movementVector = Vec2f.ZERO;
        return;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void applyWTap(CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        playerInput = WTap.applyInput(mc, playerInput);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void safeWalk(CallbackInfo ci) {
        if (!Module.SAFEWALK.enabled) return;
        var mc = MinecraftClient.getInstance();
        var player = mc.player;
        if (player == null || mc.world == null || !player.isOnGround()
                || movementVector.lengthSquared() < 0.001f) return;

        double yaw = Math.toRadians(player.getYaw());
        double dx = movementVector.x * Math.cos(yaw) - movementVector.y * Math.sin(yaw);
        double dz = movementVector.y * Math.cos(yaw) + movementVector.x * Math.sin(yaw);
        BlockPos support = BlockPos.ofFloored(player.getX() + dx, player.getY() - 0.5, player.getZ() + dz);
        if (mc.world.getBlockState(support).isAir()) movementVector = Vec2f.ZERO;
    }
}
