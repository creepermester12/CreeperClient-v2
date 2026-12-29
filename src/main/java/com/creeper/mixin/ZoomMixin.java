package com.creeper.mixin;

import com.creeper.Config;
import com.creeper.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class ZoomMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void zoom(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (Module.ZOOM.enabled && mc.currentScreen == null && InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_C))
            cir.setReturnValue(cir.getReturnValueF() / Config.zoomMultiplier);
    }
}
